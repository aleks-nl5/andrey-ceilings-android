package com.libellaro.app.data.db

import com.libellaro.app.activation.AndroidActivationRuntime
import android.content.Context
import android.app.KeyguardManager
import android.os.UserManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.libellaro.shared.db.DeferredAudit
import com.libellaro.shared.db.DeferredAuditPhase
import com.libellaro.shared.db.DeferredAuditStatus
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal object AndroidDeferredAudit {
    private const val WORK = "libellaro_deferred_integrity_audit"
    private class Session(val database: CeilingsDatabase, val audit: DeferredAudit) {
        val manual = AtomicBoolean()
        val retired = AtomicBoolean()
        val observer = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
    @Volatile private var session: Session? = null
    private val productionSessionRetired = AtomicBoolean()
    fun allowsColdOpen(): Boolean = !productionSessionRetired.get()
    private val lastInteraction = AtomicLong(-1_000)

    fun onInteraction() { lastInteraction.set(SystemClock.uptimeMillis()) }

    // Gate before coordinator monitor, matching restore's lock order. Never
    // register an old handle after the exclusive replacement has completed.
    fun admitted(context: Context, database: CeilingsDatabase, schedule: Boolean = true): DeferredAudit? =
        ProductionDatabaseGate.read { synchronized(this) {
        if (!AndroidActivationRuntime.allowsEntry(context)) return@synchronized null
        if (!CeilingsDatabase.isCurrentSession(database)) return@synchronized null
        session?.takeIf { it.database === database && !it.retired.get() }?.let {
            it.audit.readStatusForAdmission()
            return@synchronized it.audit
        }
        val audit = database.deferredAudit
        val status = audit.readStatusForAdmission()
        session?.observer?.cancel()
        val current = Session(database, audit)
        session = current
        if (schedule) runCatching {
            val delay = deferredAuditContinuation(status, System.currentTimeMillis())
            if (delay != null) enqueue(context, delay, ExistingWorkPolicy.REPLACE)
            else WorkManager.getInstance(context).cancelUniqueWork(WORK)
        }
        current.observer.launch {
            // A first true emission can race initial scheduling; do not require
            // an earlier false emission to accelerate the due date.
            audit.observeFinanceRestriction().distinctUntilChanged()
                .catch { failure ->
                    if (failure is CancellationException) throw failure
                    if (auditFor(database) === audit) audit.readStatusForAdmission()
                }.collect { blocked ->
                    if (auditFor(database) !== audit) return@collect
                    val latest = audit.readStatusForAdmission()
                    // Accelerate a distant due date when direct evidence is found.
                    if (shouldAccelerateDeferredAudit(blocked, latest))
                        scheduleNext(context, database, audit, latest, ExistingWorkPolicy.REPLACE)
                }
        }
        audit
    } }

    fun retired(database: CeilingsDatabase, wasPublished: Boolean) {
        if (wasPublished) productionSessionRetired.set(true)
        // Keep the retired marker so a queued worker cannot reopen this process.
        session?.takeIf { it.database === database }?.let {
            it.retired.set(true)
            it.observer.cancel()
        }
    }

    fun deviceAllowsColdAudit(context: Context): Boolean =
        context.getSystemService(UserManager::class.java)?.isUserUnlocked == true &&
            context.getSystemService(KeyguardManager::class.java)?.isDeviceLocked == false

    fun auditFor(database: CeilingsDatabase?): DeferredAudit? = session?.takeIf {
        it.database === database && !it.retired.get() && CeilingsDatabase.isCurrentSession(it.database) &&
            !it.database.objectsClientsStore.isReadSessionClosed()
    }?.audit

    suspend fun manual(context: Context, database: CeilingsDatabase) = withContext(Dispatchers.IO) {
        if (!AndroidActivationRuntime.allowsEntry(context)) return@withContext
        val current = session?.takeIf { it.database === database } ?: return@withContext
        if (auditFor(database) !== current.audit || !current.manual.compareAndSet(false, true)) return@withContext
        try {
            var status: DeferredAuditStatus
            do {
                if (!AndroidActivationRuntime.allowsEntry(context)) return@withContext
                status = current.audit.resume(manual = true)
                if (status.phase !in setOf(DeferredAuditPhase.PENDING, DeferredAuditPhase.RUNNING)) break
                delay(100)
            } while (auditFor(database) === current.audit)
            scheduleNext(context, database, current.audit, status, ExistingWorkPolicy.REPLACE)
        } finally { current.manual.set(false) }
    }

    suspend fun scheduled(context: Context, attempt: Int): Boolean = withContext(Dispatchers.IO) {
        if (!AndroidActivationRuntime.allowsEntry(context)) return@withContext true
        // A retired session is not reopened in this process. After process death
        // only the existing verified database/key path is eligible, while unlocked.
        if (session == null) {
            if (!allowsColdOpen()) return@withContext true
            if (!deviceAllowsColdAudit(context)) {
                enqueue(context, TimeUnit.MINUTES.toMillis(30), ExistingWorkPolicy.APPEND_OR_REPLACE)
                return@withContext true
            }
            val database = try {
                CeilingsDatabase.openExistingForAudit(context)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return@withContext attempt >= 3
            } ?: return@withContext true
            if (admitted(context.applicationContext, database, schedule = false) == null)
                return@withContext true
        }
        val current = session ?: return@withContext true
        if (auditFor(current.database) !== current.audit) return@withContext true
        var status = current.audit.status.value
        for (slice in 0 until 20) {
            if (!AndroidActivationRuntime.allowsEntry(context)) return@withContext true
            status = current.audit.resume { auditFor(current.database) === current.audit &&
                deviceAllowsColdAudit(context) && !current.database.objectsClientsStore.interactiveDatabaseWorkPending() &&
                SystemClock.uptimeMillis() - lastInteraction.get() >= 500 && !thermalPressure(context) }
            if (status.phase != DeferredAuditPhase.PENDING) break
            delay(100)
        }
        if (auditFor(current.database) !== current.audit || (status.restricted && status.phase != DeferredAuditPhase.UNAVAILABLE)) return@withContext true
        if (status.phase == DeferredAuditPhase.UNAVAILABLE && attempt < 3) return@withContext false
        scheduleNext(context, current.database, current.audit, status, ExistingWorkPolicy.APPEND_OR_REPLACE)
        true
    }

    private fun scheduleNext(context: Context, database: CeilingsDatabase, audit: DeferredAudit,
        status: DeferredAuditStatus, policy: ExistingWorkPolicy) = ProductionDatabaseGate.read {
        synchronized(this) {
            if (auditFor(database) !== audit) return@synchronized
            val delay = deferredAuditContinuation(status, System.currentTimeMillis()) ?: return@synchronized
            enqueue(context, delay, policy)
        }
    }

    private fun enqueue(context: Context, delay: Long, policy: ExistingWorkPolicy) {
        if (!AndroidActivationRuntime.maySchedule()) return
        val request = OneTimeWorkRequestBuilder<DeferredAuditWorker>()
            .setInitialDelay(maxOf(delay, 1_000), TimeUnit.MILLISECONDS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(WORK, policy, request)
    }

    private fun thermalPressure(context: Context): Boolean = Build.VERSION.SDK_INT >= 29 &&
        (context.getSystemService(PowerManager::class.java)?.currentThermalStatus ?: 0) >= PowerManager.THERMAL_STATUS_SEVERE
}

internal fun shouldAccelerateDeferredAudit(blocked: Boolean, status: DeferredAuditStatus): Boolean =
    blocked && !status.restricted && status.phase != DeferredAuditPhase.COMPLETE

internal fun deferredAuditContinuation(status: DeferredAuditStatus, now: Long): Long? {
    if (status.restricted && status.phase != DeferredAuditPhase.UNAVAILABLE) return null
    return when (status.phase) {
        DeferredAuditPhase.COMPLETE -> status.delayUntilDue(now)
        DeferredAuditPhase.RUNNING, DeferredAuditPhase.PENDING -> 1_000L
        DeferredAuditPhase.PAUSED -> 30_000L
        else -> TimeUnit.MINUTES.toMillis(30)
    }
}

class DeferredAuditWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        if (AndroidDeferredAudit.scheduled(applicationContext, runAttemptCount)) Result.success() else Result.retry()
}
