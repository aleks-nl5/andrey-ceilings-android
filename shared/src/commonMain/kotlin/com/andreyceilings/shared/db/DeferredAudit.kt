package com.andreyceilings.shared.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.coroutines.asFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.andreyceilings.shared.estimate.FrozenEstimateIntegrityViolation
import com.andreyceilings.shared.estimate.UnsupportedFrozenEstimateCurrency
import com.andreyceilings.shared.estimate.UnsupportedFrozenEstimateFormat
import com.andreyceilings.shared.estimate.InvalidFrozenEstimateDrawing
import com.andreyceilings.shared.estimate.checkFrozen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.yield
import org.kotlincrypto.hash.sha2.SHA256
import kotlin.time.TimeSource

private const val AUDIT_POLICY = 2L
private const val AUDIT_INTERVAL_MS = 7 * 24 * 60 * 60 * 1000L
private const val PROJECT_DONE = 3L
private const val GLOBAL_RELATIONS = 3L
private const val GLOBAL_PROJECTS = 4L
private const val GLOBAL_DONE = 5L

enum class DeferredAuditPhase { PENDING, RUNNING, PAUSED, COMPLETE, DAMAGED, UNRESOLVED, UNAVAILABLE }

data class DeferredAuditStatus(
    val phase: DeferredAuditPhase = DeferredAuditPhase.PENDING,
    val lastSuccess: Long? = null,
    val restricted: Boolean = false,
) {
    fun delayUntilDue(now: Long): Long = if (phase == DeferredAuditPhase.COMPLETE)
        (AUDIT_INTERVAL_MS - (now - (lastSuccess ?: now))).coerceIn(0, AUDIT_INTERVAL_MS) else 0
}

/** The session owns the lease. Direct user transactions never wait on this mutex. */
internal class SessionDatabaseWork {
    val unit = Mutex()
    val urgent = MutableStateFlow(false)
}

class DeferredAudit internal constructor(
    private val driver: SqlDriver,
    private val database: PrototypeDatabase,
    private val work: SessionDatabaseWork,
    private val now: () -> Long,
    private val closed: () -> Boolean,
) {
    private val generations = AuditGenerations(database)
    private val queries = database.deferredAuditQueries
    private val checks = FrozenAuditChecks(driver, PriceCatalogSchema.version)
    private val runner = Mutex()
    private val state = MutableStateFlow(DeferredAuditStatus())
    val status = state.asStateFlow()

    fun readStatus(): DeferredAuditStatus = database.transactionWithResult {
        val stamp = generations.global()
        val record = queries.readRun().executeAsOneOrNull()?.takeIf { sameDatabase(it, stamp) }
        val valid = record?.takeIf(::validRun)
        val phase = when {
            record?.restricted == 1L -> DeferredAuditPhase.DAMAGED
            record?.restricted == 2L -> DeferredAuditPhase.UNRESOLVED
            queries.hasPendingEvidence().executeAsOne() -> DeferredAuditPhase.PENDING
            valid?.phase == GLOBAL_DONE -> DeferredAuditPhase.COMPLETE
            else -> DeferredAuditPhase.PENDING
        }
        DeferredAuditStatus(phase, valid?.lastSuccess, (record?.restricted ?: 0) != 0L)
    }.also { if (!closed() && (it.restricted || state.value.phase != DeferredAuditPhase.RUNNING)) state.value = it }

    /** An unreadable admission status must never be interpreted as an unrestricted database. */
    fun readStatusForAdmission(): DeferredAuditStatus = try {
        readStatus()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        DeferredAuditStatus(DeferredAuditPhase.UNAVAILABLE, restricted = true).also { state.value = it }
    }

    fun isRestricted(): Boolean = queries.isRestricted().executeAsOne()

    fun observeFinanceRestriction(): Flow<Boolean> = queries.isFinanceBlocked().asFlow().map { it.executeAsOne() }

    /** One scheduler or manual caller owns the run. Each transaction covers at most one validation unit. */
    suspend fun resume(manual: Boolean = false, allowed: () -> Boolean = { true }): DeferredAuditStatus {
        if (closed() || !runner.tryLock()) return status.value
        try {
            // An unreadable admission is not a merely interrupted audit.
            val initial = readStatusForAdmission()
            if (initial.phase == DeferredAuditPhase.UNAVAILABLE) return initial
            if (!manual && (initial.restricted || initial.delayUntilDue(now()) > 0)) return initial
            state.value = initial.copy(phase = DeferredAuditPhase.RUNNING)
            val slice = TimeSource.Monotonic.markNow()
            // The budget is cooperative. A SQLite operation or document validation may exceed it.
            val budget = if (work.urgent.value) 50 else 80
            var startNew = manual && initial.phase == DeferredAuditPhase.COMPLETE
            val caller = currentCoroutineContext()
            do {
                currentCoroutineContext().ensureActive()
                if (closed() || !allowed()) return publishPhase(DeferredAuditPhase.PAUSED)
                val result = work.unit.withLock {
                    caller.ensureActive()
                    // The lease may have been held by finance/backup while the
                    // user started interacting, the device locked, or restore retired us.
                    if (closed() || !allowed()) return publishPhase(DeferredAuditPhase.PAUSED)
                    runUnit(startNew) { caller.ensureActive() }
                }
                if (result != null) return result.also { state.value = it }
                startNew = false
                yield()
            } while (slice.elapsedNow().inWholeMilliseconds < budget)
            return publishPhase(DeferredAuditPhase.PENDING)
        } catch (cancelled: CancellationException) {
            publishPhase(DeferredAuditPhase.PAUSED)
            throw cancelled
        } catch (_: UnsupportedFrozenEstimateFormat) {
            return publishPhase(DeferredAuditPhase.UNRESOLVED)
        } catch (_: UnsupportedFrozenEstimateCurrency) {
            return publishPhase(DeferredAuditPhase.UNRESOLVED)
        } catch (_: InvalidFrozenEstimateDrawing) {
            return publishPhase(DeferredAuditPhase.UNRESOLVED)
        } catch (_: Exception) {
            return publishPhase(DeferredAuditPhase.UNAVAILABLE)
        } finally { runner.unlock() }
    }

    private fun publishPhase(phase: DeferredAuditPhase) = state.value.copy(phase = phase).also { state.value = it }

    private fun runUnit(startNew: Boolean, ensureActive: () -> Unit): DeferredAuditStatus? = database.transactionWithResult<DeferredAuditStatus?> {
        if (closed()) return@transactionWithResult state.value.copy(phase = DeferredAuditPhase.PAUSED)
        val stamp = generations.global()
        val prior = queries.readRun().executeAsOneOrNull()?.takeIf { sameDatabase(it, stamp) }
        var run = prior?.takeIf(::validRun)
        if (run == null || startNew || run.phase == GLOBAL_DONE) {
            queries.clearProjects()
            run = newRun(stamp, run?.lastSuccess, prior?.restricted ?: 0)
        } else if (run.generation != stamp.auditGeneration) {
            run = newRun(stamp, run.lastSuccess, run.restricted)
        }
        try {
            when (run.phase) {
                0L -> nextGlobalKey(run, queries.nextAsset(run.cursor).executeAsOneOrNull()) { checks.issuer.loadAsset(it) }
                1L -> nextGlobalKey(run, queries.nextSnapshot(run.cursor).executeAsOneOrNull()) { checks.issuer.snapshot(it) }
                2L -> nextGlobalKey(run, queries.nextReservation(run.cursor).executeAsOneOrNull()) { checks.verifyReservation(it) }
                GLOBAL_RELATIONS -> {
                    val step = run.cursor.toIntOrNull()?.takeIf { it in checks.globalChecks.indices } ?: 0
                    checks.globalChecks[step]()
                    if (step + 1 == checks.globalChecks.size) write(run.copy(phase = GLOBAL_PROJECTS, cursor = ""))
                    else write(run.copy(cursor = (step + 1).toString()))
                }
                GLOBAL_PROJECTS -> {
                    // Projects include retired ones. Global FK verification handles missing owners
                    // and orphan rows, including tables outside the finance generation namespace.
                    // The run cursor is the last completed project ID. A tracked
                    // generation change resets the global cursor and rechecks each
                    // project's stamped proof. No all-project scan for every document.
                    val after = run.cursor.toLongOrNull() ?: 0L
                    val row = queries.readNextProject(after).executeAsOneOrNull()
                    if (row != null) {
                        val generation = row.generation
                        checkFrozen(row.id > after && generation != null && generation in 0..stamp.auditGeneration)
                        val identity = ProjectGenerationStamp(stamp.databaseIdentity, stamp.replacementEpoch,
                            row.id, row.uuid, stamp.financeGeneration, requireNotNull(generation))
                        val progress = ProjectProgress(row.phase ?: 0, row.cursor.orEmpty())
                        val current = if (progress.phase in 0..PROJECT_DONE &&
                            row.proof == projectProof(identity, progress.phase, progress.cursor)) progress else ProjectProgress()
                        if (current.phase == PROJECT_DONE) write(run.copy(cursor = row.id.toString()))
                        else {
                            projectUnit(identity, current)
                            write(run)
                        }
                    } else {
                        // A write upgrade that loses its SQLite snapshot must fail,
                        // not admit stale coverage. Claim the writer only at completion;
                        // ordinary validation and checkpoint writes share one transaction.
                        database.auditGenerationQueries.claimPublication()
                        check(generations.global() == stamp) { "Audit scope changed before completion" }
                        val completeCoverage = queries.readProjects().executeAsList().all { current ->
                            val generation = current.generation
                            checkFrozen(current.id > 0 && generation != null && generation in 0..stamp.auditGeneration)
                            val identity = ProjectGenerationStamp(stamp.databaseIdentity, stamp.replacementEpoch,
                                current.id, current.uuid, stamp.financeGeneration, requireNotNull(generation))
                            current.phase == PROJECT_DONE &&
                                current.proof == projectProof(identity, PROJECT_DONE, current.cursor.orEmpty())
                        }
                        if (!completeCoverage) {
                            write(run.copy(cursor = ""))
                            return@transactionWithResult null
                        }
                        checks.foreignKeys()
                        ensureActive()
                        if (closed()) throw CancellationException("Audit session retired")
                        val completed = now()
                        queries.clearEvidence()
                        write(run.copy(phase = GLOBAL_DONE, cursor = "", lastSuccess = completed, restricted = 0))
                        return@transactionWithResult DeferredAuditStatus(DeferredAuditPhase.COMPLETE, completed)
                    }
                }
                else -> error("Invalid audit phase")
            }
            ensureActive()
            if (closed()) throw CancellationException("Audit session retired")
            null
        } catch (_: FrozenEstimateIntegrityViolation) {
            ensureActive()
            recordRestriction(run, 1)
        } catch (_: UnsupportedFrozenEstimateFormat) {
            recordRestriction(run, 2)
        } catch (_: UnsupportedFrozenEstimateCurrency) {
            recordRestriction(run, 2)
        } catch (_: InvalidFrozenEstimateDrawing) {
            recordRestriction(run, 2)
        }
    }

    private fun recordRestriction(run: Audit_v34_run, reason: Long): DeferredAuditStatus {
        queries.clearProjects()
        database.auditGenerationQueries.invalidateIntegrityEvidence()
        database.auditGenerationQueries.clearFinanceSummaries()
        val restriction = if (run.restricted == 1L) 1 else reason
        write(newRun(generations.global(), run.lastSuccess, restriction))
        val phase = if (restriction == 1L) DeferredAuditPhase.DAMAGED else DeferredAuditPhase.UNRESOLVED
        return DeferredAuditStatus(phase, run.lastSuccess, restricted = true)
    }

    private data class ProjectProgress(val phase: Long = 0, val cursor: String = "")

    private fun projectUnit(stamp: ProjectGenerationStamp, progress: ProjectProgress) {
        val (phase, cursor) = progress
        val key = when (phase) {
            0L -> queries.nextIndividualRoot(stamp.projectId, cursor).executeAsOneOrNull()
            1L -> queries.nextIndividualRevision(stamp.projectId, cursor).executeAsOneOrNull()
            else -> queries.nextConsolidated(stamp.projectId, cursor).executeAsOneOrNull()
        }
        val next = if (key == null) ProjectProgress(phase + 1) else {
            if (phase == 2L) checks.verifyConsolidated(key)
            else {
                checks.verifyIndividuals(checks.frozenTables[phase.toInt()], key, checks::verifyReservation)
                // An incident from an exact read requires the exact-read invariants,
                // not merely the historical synchronous-audit subset, before clearance.
                if (queries.hasPendingEvidence().executeAsOne()) {
                    val repository = com.andreyceilings.shared.estimate.ImmutableEstimateRepository(database)
                    val revision = com.andreyceilings.shared.estimate.requireFrozen(repository.revision(key))
                    com.andreyceilings.shared.estimate.requireFrozen(repository.individualForAudit(revision.seriesUuid, key, includeDeleted = true))
                }
            }
            ProjectProgress(phase, key)
        }
        queries.writeProject(stamp.projectId, next.phase, next.cursor, projectProof(stamp, next.phase, next.cursor))
    }

    private fun nextGlobalKey(run: Audit_v34_run, key: String?, verify: (String) -> Unit) {
        if (key == null) write(run.copy(phase = run.phase + 1, cursor = ""))
        else {
            verify(key)
            write(run.copy(cursor = key))
        }
    }

    private fun sameDatabase(row: Audit_v34_run, stamp: AuditGenerationStamp) =
        row.databaseIdentity == stamp.databaseIdentity && row.replacementEpoch == stamp.replacementEpoch

    private fun validRun(row: Audit_v34_run) = row.policy == AUDIT_POLICY && row.generation >= 0 &&
        row.phase in 0..GLOBAL_DONE && row.proof == runProof(row) &&
        (row.lastSuccess == null || row.lastSuccess > 0) && (row.phase != GLOBAL_DONE || row.lastSuccess != null)

    private fun newRun(stamp: AuditGenerationStamp, lastSuccess: Long?, restricted: Long) = Audit_v34_run(1,
        stamp.databaseIdentity, stamp.replacementEpoch, AUDIT_POLICY, stamp.auditGeneration, 0, "", lastSuccess,
        restricted, "")

    private fun write(row: Audit_v34_run) = queries.writeRun(row.databaseIdentity, row.replacementEpoch, row.policy,
        row.generation, row.phase, row.cursor, row.lastSuccess, row.restricted, runProof(row))
}

private fun runProof(row: Audit_v34_run) = auditProof(row.databaseIdentity, row.replacementEpoch, row.policy,
    row.generation, row.phase, row.cursor, row.lastSuccess, row.restricted)

private fun projectProof(stamp: ProjectGenerationStamp, phase: Long, cursor: String) = auditProof(
    stamp.databaseIdentity, stamp.replacementEpoch, AUDIT_POLICY, stamp.projectId, stamp.projectUuid,
    stamp.financeGeneration, stamp.projectGeneration, phase, cursor)

private fun auditProof(vararg parts: Any?) = SHA256().digest(parts.joinToString("") {
    val part = it?.toString().orEmpty()
    "${part.length}:$part"
}.encodeToByteArray()).toHexString()

internal fun PrototypeDatabase.requireIntegrityAdmission() = checkFrozen(!deferredAuditQueries.isRestricted().executeAsOne())

/** Only typed persisted-data validation evidence; never generic SQL/IO/cancellation errors. */
private fun integrityEvidenceReason(failure: Throwable): Long? = when (failure) {
    is FrozenEstimateIntegrityViolation -> 1L
    is UnsupportedFrozenEstimateFormat, is UnsupportedFrozenEstimateCurrency, is InvalidFrozenEstimateDrawing -> 2L
    else -> null
}

/** Invalidate derived results immediately, without declaring unrelated documents damaged.
 * The bounded audit owns the eventual global restriction/clearance decision.
 */
fun recordLiveIntegrityEvidence(database: PrototypeDatabase, failure: Throwable): Boolean {
    val reason = integrityEvidenceReason(failure) ?: return false
    database.transaction {
        if (database.deferredAuditQueries.isRestricted().executeAsOne()) return@transaction
        val stamp = AuditGenerations(database).global()
        database.auditGenerationQueries.invalidateIntegrityEvidence()
        database.auditGenerationQueries.clearFinanceSummaries()
        database.deferredAuditQueries.writeEvidence(stamp.databaseIdentity, stamp.replacementEpoch, reason)
    }
    return true
}

/** Register recheck on both transaction outcomes. Only record a failure that
 * remains after commit/rollback, not temporary inconsistent writer state.
 */
internal fun <T> PrototypeDatabase.observeIntegrityRead(recheck: (() -> T)? = null, read: () -> T): T = transactionWithResult {
    requireIntegrityAdmission()
    try {
        read()
    } catch (failure: Exception) {
        if (integrityEvidenceReason(failure) != null) {
            val observed = AuditGenerations(this@observeIntegrityRead).global()
            val confirm: () -> Unit = {
                this@observeIntegrityRead.transaction {
                    val current = AuditGenerations(this@observeIntegrityRead).global()
                    if (current.databaseIdentity == observed.databaseIdentity &&
                        current.replacementEpoch == observed.replacementEpoch &&
                        !this@observeIntegrityRead.deferredAuditQueries.isRestricted().executeAsOne()) {
                        try {
                            (recheck ?: read)()
                        } catch (persisted: Exception) {
                            if (integrityEvidenceReason(persisted) != null)
                                recordLiveIntegrityEvidence(this@observeIntegrityRead, persisted)
                            else throw persisted
                        }
                    }
                }
            }
            afterCommit(confirm)
            afterRollback(confirm)
        }
        throw failure
    }
}
