package com.andreyceilings.shared.objects

import app.cash.sqldelight.coroutines.asFlow
import com.andreyceilings.shared.db.ActiveFinanceGenerations
import com.andreyceilings.shared.db.AuditGenerations
import com.andreyceilings.shared.db.ProjectGenerationStamp
import com.andreyceilings.shared.db.PrototypeDatabase
import com.andreyceilings.shared.db.SessionDatabaseWork
import com.andreyceilings.shared.livepricing.PricingMath
import com.andreyceilings.shared.livepricing.PricingOverflow
import com.andreyceilings.shared.money.EstimateCurrency
import com.andreyceilings.shared.registry.SessionReadCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.yield
import kotlinx.coroutines.withContext
import org.kotlincrypto.hash.sha2.SHA256

private const val FINANCE_POLICY_VERSION = 1L
private const val FINANCE_RAM_PROJECT_LIMIT = 128

internal class DashboardFinanceCache(
    private val database: PrototypeDatabase,
    private val sessionClosed: StateFlow<Boolean>,
    private val projectRead: Mutex,
    private val work: SessionDatabaseWork = SessionDatabaseWork(),
    private val verifiedAmounts: (Long) -> Map<String, Long>?,
) {
    private val generations = AuditGenerations(database)
    private val queries = database.auditGenerationQueries
    private val job = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val started = MutableStateFlow(false)
    private val visible = MutableStateFlow(0)
    private val requests = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val ram = SessionReadCache<Map<ProjectGenerationStamp, Map<String, Long>>>()
    private val restriction = database.deferredAuditQueries.isFinanceBlocked()
    private val changes = merge(
        database.frozenRevisionQueries.frozenProjectionChanges().asFlow().map { Unit },
        queries.rawFinanceChanges().asFlow().map { Unit },
        restriction.asFlow().map { query ->
            // A transient read failure must not terminate the shared session observer.
            // Unknown is distinct from either known restriction state; refresh still
            // performs the authoritative admission read and fails closed on failure.
            projectRead.withLock {
                if (sessionClosed.value) null else try {
                    query.executeAsOne()
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    null
                }
            }
        }.distinctUntilChanged().map { Unit },
        requests,
    )

    // A single session job keeps warmed summaries current, including when the dashboard is hidden.
    // A new subscriber admits the replay against current stamps before showing it.
    private val results = flow {
        started.first { it }
        emitAll(changes.conflate().map {
            combine(visible, work.urgent) { count, busy -> count > 0 || !busy }.first { it }
            try {
                refreshAmounts()
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                ram.record(null)
                AdmittedTotals(null, null)
            }
        })
    }.catch { failure ->
        if (failure is CancellationException || failure !is Exception) throw failure
        ram.record(null)
        emit(AdmittedTotals(null, null))
    }.shareIn(job, SharingStarted.Eagerly, replay = 1)

    @OptIn(ExperimentalCoroutinesApi::class)
    val amounts: Flow<Map<String, Long>?> = sessionClosed.flatMapLatest { closed ->
        if (closed) flowOf<Map<String, Long>?>(null) else flow<Map<String, Long>?> {
            visible.update { it + 1 }
            started.value = true
            requests.tryEmit(Unit)
            try {
                results.collect { result ->
                    val current: Boolean? = try {
                        withContext<Boolean?>(Dispatchers.Default) {
                            projectRead.withLock<Boolean?> {
                                if (sessionClosed.value) null else database.transactionWithResult<Boolean?> {
                                    if (sessionClosed.value || restriction.executeAsOne()) null
                                    else if (result.scope == null) false else generations.activeFinance() == result.scope
                                }
                            }
                        }
                    } catch (failure: Exception) {
                        if (failure is CancellationException) throw failure
                        // Do not admit a cached amount on an unreadable scope and
                        // do not end this collector; later results can recover.
                        null
                    }
                    if (current != false || result.amounts == null) emit(result.amounts.takeIf { current == true })
                }
            } finally { visible.update { it - 1 } }
        }
    }.distinctUntilChanged()

    fun close() { job.cancel(); ram.close() }

    private data class ProjectAmounts(val totals: Map<String, Long>?, val needsPublication: Boolean)
    private data class AdmittedTotals(val scope: ActiveFinanceGenerations?, val amounts: Map<String, Long>?)
    private data class RefreshPlan(val scope: ActiveFinanceGenerations, val prepared: Map<ProjectGenerationStamp, Map<String, Long>>)

    private suspend fun refreshAmounts(): AdmittedTotals {
        if (projectRead.withLock { sessionClosed.value || restriction.executeAsOne() }) {
            ram.record(null)
            return AdmittedTotals(null, null)
        }
        repeat(3) {
            val plan = admitted {
                val scope = generations.activeFinance()
                val stamps = scope.projects.toHashSet()
                RefreshPlan(scope, ram.value.orEmpty().filterKeys { it in stamps })
            } ?: return AdmittedTotals(null, null)
            val prepared = plan.prepared.toMutableMap()
            for (stamp in plan.scope.projects) {
                if (stamp in prepared) continue
                // Release both the session read lock and the DB transaction between projects.
                yield()
                val project = admitted<ProjectAmounts> {
                    database.transactionWithResult<ProjectAmounts?> {
                        if (generations.project(stamp.projectId) != stamp) null else prepare(stamp)
                    }
                } ?: break
                if (project.needsPublication) {
                    val published = admitted {
                        generations.publishIfCurrent(stamp) {
                            if (!sessionClosed.value && !restriction.executeAsOne()) persist(stamp, project.totals)
                        }
                    }
                    if (published != true) break
                }
                val totals = project.totals ?: break
                prepared[stamp] = totals
            }
            val totals = admitted<AdmittedTotals> {
                database.transactionWithResult<AdmittedTotals?> {
                    if (restriction.executeAsOne()) AdmittedTotals(null, null)
                    else if (generations.activeFinance() != plan.scope) null
                    else AdmittedTotals(plan.scope, if (prepared.size == plan.scope.projects.size) aggregate(prepared.values) else null)
                }
            }
            if (totals != null) {
                ram.record(totals.amounts?.let { prepared.entries.take(FINANCE_RAM_PROJECT_LIMIT).associate { it.toPair() } })
                return if (sessionClosed.value) AdmittedTotals(null, null) else totals
            }
        }
        ram.record(null)
        return AdmittedTotals(null, null)
    }

    private suspend fun <T : Any> admitted(read: () -> T?): T? = work.unit.withLock {
        projectRead.withLock {
            if (sessionClosed.value) null else read().takeUnless { sessionClosed.value }
        }
    }

    private fun prepare(stamp: ProjectGenerationStamp): ProjectAmounts {
        val row = queries.readFinanceSummary(stamp.projectId, stamp.projectUuid, stamp.databaseIdentity,
            stamp.replacementEpoch, stamp.financeGeneration, stamp.projectGeneration, FINANCE_POLICY_VERSION).executeAsOneOrNull()
        if (row != null && row.proof == financeProof(stamp, row.amounts)) {
            decodeFinanceAmounts(row.amounts)?.let { return ProjectAmounts(it, needsPublication = false) }
        }
        return ProjectAmounts(verifiedAmounts(stamp.projectId), needsPublication = true)
    }

    private fun persist(stamp: ProjectGenerationStamp, amounts: Map<String, Long>?) {
        if (amounts == null) {
            queries.deleteFinanceSummary(stamp.projectId)
        } else {
            val encoded = encodeFinanceAmounts(amounts)
            queries.saveFinanceSummary(stamp.projectId, stamp.projectUuid, stamp.databaseIdentity,
                stamp.replacementEpoch, stamp.financeGeneration, stamp.projectGeneration, FINANCE_POLICY_VERSION,
                encoded, financeProof(stamp, encoded))
        }
    }

    private fun aggregate(projects: Collection<Map<String, Long>>): Map<String, Long>? = try {
        val totals = mutableMapOf<String, Long>()
        for (project in projects) for ((currency, cents) in project) {
            totals[currency] = PricingMath.add(totals[currency] ?: 0L, cents)
        }
        totals.entries.sortedBy { it.key }.associate { it.toPair() }
    } catch (_: PricingOverflow) {
        null
    }
}

private fun encodeFinanceAmounts(amounts: Map<String, Long>): String = amounts.entries.sortedBy { it.key }
    .joinToString(",") { (currency, cents) ->
        check(EstimateCurrency.supports(currency) && cents >= 0) { "Invalid verified finance amount" }
        "$currency=$cents"
    }

private fun decodeFinanceAmounts(encoded: String): Map<String, Long>? {
    if (encoded.isEmpty()) return emptyMap()
    val amounts = mutableMapOf<String, Long>()
    var previous = ""
    for (entry in encoded.split(',')) {
        val currency = entry.substringBefore('=')
        val cents = entry.substringAfter('=', "").toLongOrNull() ?: return null
        if (!EstimateCurrency.supports(currency) || currency <= previous || cents < 0) return null
        amounts[currency] = cents
        previous = currency
    }
    return amounts.takeIf { encodeFinanceAmounts(it) == encoded }
}

private fun financeProof(stamp: ProjectGenerationStamp, amounts: String): String {
    val values = listOf(stamp.databaseIdentity, stamp.replacementEpoch, stamp.projectId, stamp.projectUuid,
        stamp.financeGeneration, stamp.projectGeneration, FINANCE_POLICY_VERSION, amounts)
    val canonical = values.joinToString("") { val text = it.toString(); "${text.length}:$text" }
    return SHA256().digest(canonical.encodeToByteArray()).toHexString()
}
