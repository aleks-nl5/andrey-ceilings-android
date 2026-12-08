package com.andreyceilings.app.data.db

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.andreyceilings.shared.db.DeferredAudit
import com.andreyceilings.shared.db.DeferredAuditPhase
import com.andreyceilings.shared.db.DeferredAuditStatus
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
    }
    @Volatile private var session: Session? = null
    private val lastInteraction = AtomicLong(-1_000)

    fun onInteraction() { lastInteraction.set(SystemClock.uptimeMillis()) }

    @Synchronized
    fun admitted(context: Context, database: CeilingsDatabase): DeferredAudit {
        session?.takeIf { it.database === database }?.let { return it.audit }
        val audit = database.objectsClientsStore.createDeferredAudit(database.driver)
        session = Session(database, audit)
        val status = runCatching { audit.readStatus() }.getOrDefault(DeferredAuditStatus(DeferredAuditPhase.UNAVAILABLE))
        runCatching {
            if (!status.restricted) enqueue(context, status.delayUntilDue(System.currentTimeMillis()), ExistingWorkPolicy.REPLACE)
            else WorkManager.getInstance(context).cancelUniqueWork(WORK)
        }
        return audit
    }

    fun auditFor(database: CeilingsDatabase?): DeferredAudit? = session?.takeIf {
        it.database === database && !it.database.objectsClientsStore.isReadSessionClosed()
    }?.audit

    suspend fun manual(context: Context, database: CeilingsDatabase) = withContext(Dispatchers.IO) {
        val current = session?.takeIf { it.database === database } ?: return@withContext
        if (auditFor(database) !== current.audit || !current.manual.compareAndSet(false, true)) return@withContext
        try {
            var status: DeferredAuditStatus
            do {
                status = current.audit.resume(manual = true)
                if (status.phase !in setOf(DeferredAuditPhase.PENDING, DeferredAuditPhase.RUNNING)) break
                delay(100)
            } while (auditFor(database) === current.audit)
            scheduleNext(context, database, current.audit, status, ExistingWorkPolicy.REPLACE)
        } finally { current.manual.set(false) }
    }

    suspend fun scheduled(context: Context, attempt: Int): Boolean = withContext(Dispatchers.IO) {
        val current = session ?: return@withContext true
        // Continue an admitted session only. A restarted worker cannot open or create a DB.
        if (auditFor(current.database) !== current.audit) return@withContext true
        var status = current.audit.status.value
        for (slice in 0 until 20) {
            status = current.audit.resume { auditFor(current.database) === current.audit &&
                !current.database.objectsClientsStore.interactiveDatabaseWorkPending() &&
                SystemClock.uptimeMillis() - lastInteraction.get() >= 500 && !thermalPressure(context) }
            if (status.phase != DeferredAuditPhase.PENDING) break
            delay(100)
        }
        if (auditFor(current.database) !== current.audit || status.restricted) return@withContext true
        if (status.phase == DeferredAuditPhase.UNAVAILABLE && attempt < 3) return@withContext false
        scheduleNext(context, current.database, current.audit, status, ExistingWorkPolicy.APPEND_OR_REPLACE)
        true
    }

    @Synchronized
    private fun scheduleNext(context: Context, database: CeilingsDatabase, audit: DeferredAudit,
        status: DeferredAuditStatus, policy: ExistingWorkPolicy) {
        if (auditFor(database) !== audit) return
        val delay = deferredAuditContinuation(status, System.currentTimeMillis()) ?: return
        enqueue(context, delay, policy)
    }

    private fun enqueue(context: Context, delay: Long, policy: ExistingWorkPolicy) {
        val request = OneTimeWorkRequestBuilder<DeferredAuditWorker>()
            .setInitialDelay(maxOf(delay, 1_000), TimeUnit.MILLISECONDS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(WORK, policy, request)
    }

    private fun thermalPressure(context: Context): Boolean = Build.VERSION.SDK_INT >= 29 &&
        (context.getSystemService(PowerManager::class.java)?.currentThermalStatus ?: 0) >= PowerManager.THERMAL_STATUS_SEVERE
}

internal fun deferredAuditContinuation(status: DeferredAuditStatus, now: Long): Long? {
    if (status.restricted) return null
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
