package com.andreyceilings.shared.measurement

import com.andreyceilings.shared.db.*
import com.andreyceilings.shared.estimate.*
import com.andreyceilings.shared.livepricing.*
import app.cash.sqldelight.coroutines.asFlow
import com.andreyceilings.shared.prices.*
import kotlinx.coroutines.*
import kotlinx.datetime.TimeZone
import com.andreyceilings.shared.resources.Res
import com.andreyceilings.shared.resources.estimate_number_collision_error
import com.andreyceilings.shared.resources.estimate_number_exhausted_error
import com.andreyceilings.shared.resources.estimate_number_policy_error
import org.jetbrains.compose.resources.getString
import kotlinx.coroutines.flow.*
import kotlin.coroutines.CoroutineContext

/** Price-free picker projection. Catalog CRUD and price calculation stay in their existing boundaries. */
data class ElementCatalogItem(val uuid: String, val groupUuid: String, val title: String,
    val code: String, val unit: String, val mode: QuantityMode, val placementKind: PlacementKind)
data class ElementCatalogGroup(val uuid: String, val name: String)
sealed interface ElementCatalogState {
    data object Loading : ElementCatalogState
    data object Unavailable : ElementCatalogState
    data class Loaded(val groups: List<ElementCatalogGroup>, val items: List<ElementCatalogItem>) : ElementCatalogState
}
fun ElementCatalogState.Loaded.filtered(query: String, groupUuid: String?): List<ElementCatalogItem> {
    val term = normalizedNameKey(query)
    return items.filter { (groupUuid == null || it.groupUuid == groupUuid) &&
        (term.isEmpty() || normalizedNameKey(it.title).contains(term) || normalizedNameKey(it.code).contains(term)) }
}

data class ElementRoute(val projectId: Long, val measurementId: Long, val measurementUuid: String)
sealed interface MeasurementElementsState {
    data object Loading : MeasurementElementsState
    data object Unavailable : MeasurementElementsState
    data object Missing : MeasurementElementsState
    data class Loaded(val items: List<MeasurementElement>) : MeasurementElementsState
}

/** One registry per unlocked DB session. Drafts never enter Android saved state or route snapshots. */
class MeasurementElementsStore(private val database: PrototypeDatabase, private val nowMillis: () -> Long,
    private val modelDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate) {
    private val quotePresenters = MutableStateFlow<Set<TransientQuotePresenter>>(emptySet())
    fun newQuote(
        measurementUuid: String, revisionBase: SavedIndividualQuote? = null, carrySource: SavedIndividualQuote? = revisionBase
    ): TransientQuotePresenter = TransientQuotePresenter(measurementUuid, revisionBase = revisionBase,
        revisionCarrySource = carrySource).also { presenter ->
        quotePresenters.update { if (closed) it else it + presenter }
        if (closed) releaseQuote(presenter)
    }
    private val revisionEditors = MutableStateFlow<Map<String, Pair<TransientQuotePresenter, ElementRoute>>>(emptyMap())
    fun retainedRevision(seriesUuid: String): Pair<TransientQuotePresenter, ElementRoute>? = revisionEditors.value[seriesUuid]
    fun revisionQuote(base: SavedIndividualQuote, route: ElementRoute): TransientQuotePresenter {
        retainedRevision(base.seriesUuid)?.let { return it.first }
        val candidate = newQuote(base.frozen.source.measurementUuid, base)
        val registered = revisionEditors.updateAndGet { current ->
            if (closed || base.seriesUuid in current) current else current + (base.seriesUuid to (candidate to route))
        }[base.seriesUuid]?.first
        if (registered !== candidate) releaseQuote(candidate)
        return registered ?: candidate
    }
    fun releaseQuote(presenter: TransientQuotePresenter) {
        quotePresenters.update { it - presenter }
        revisionEditors.update { editors -> editors.filterValues { it.first !== presenter } }
        presenter.close()
    }
    private fun closeQuotes() {
        revisionEditors.value = emptyMap()
        quotePresenters.getAndUpdate { emptySet() }.forEach { it.close() }
    }
    val savingQuote: Boolean get() = quotePresenters.value.any { it.saveState.value.saving }
    private val pricingReader = LivePricingReader(database)
    private val repository = MeasurementElementRepository(database)
    private val points = PointPlacementRepository(database)
    private val measurements = MeasurementRepository(database)
    private val projects = ProjectRepository(database)
    private val prices = PriceCatalogStore(PriceRepository(database), nowMillis)
    private var active: MeasurementElementsModel? = null
    // Registration and shutdown share one atomic state: closing cannot miss a Save
    // that was accepted synchronously but has not reached SQLDelight yet.
    private data class SessionWrites(
        val closed: Boolean = false,
        val pending: Set<CompletableDeferred<Unit>> = emptySet()
    )
    private val lifecycle = MutableStateFlow(SessionWrites())
    private val closed: Boolean get() = lifecycle.value.closed

    private val estimates = ImmutableEstimateRepository(database)

    suspend fun savedQuotes(projectId: Long? = null, measurementUuid: String? = null): List<SavedIndividualQuote> = estimateAccess {
        estimates.frozenIndividuals().filter { (projectId == null || it.projectId == projectId) &&
            (measurementUuid == null || it.measurementUuid == measurementUuid) }.map {
            checkNotNull(estimates.exactIndividual(it.seriesUuid, it.revisionUuid))
        }
    }
    suspend fun savedQuote(seriesUuid: String, revisionUuid: String? = null): SavedIndividualQuote? = estimateAccess {
        val id = revisionUuid ?: estimates.frozenIndividual(seriesUuid)?.revisionUuid ?: return@estimateAccess null
        estimates.exactIndividual(seriesUuid, id)
    }
    internal suspend fun registryQuote(seriesUuid: String, revisionUuid: String, expectedProjectId: Long): SavedIndividualQuote? =
        estimateAccess {
            val saved = estimates.exactIndividual(seriesUuid, revisionUuid) ?: return@estimateAccess null
            val room = measurements.findByUuid(saved.frozen.source.measurementUuid)
            saved.takeIf {
                it.projectId == expectedProjectId && room?.deletedAt == null && room?.projectId == expectedProjectId &&
                    projects.find(expectedProjectId)?.uuid == saved.frozen.source.projectUuid
            }
        }

    internal suspend fun quoteVersionOptions(seriesUuid: String) = estimateAccess {
        database.frozenRevisionQueries.individualVersionOptions(seriesUuid).executeAsList()
    }

    internal suspend fun approvedQuotesForCeiling(projectId: Long, measurementUuid: String) = estimateAccess {
        database.frozenRevisionQueries.approvedIndividualReferences(projectId, measurementUuid).executeAsList().map {
            checkNotNull(estimates.exactIndividual(it.seriesUuid, it.revisionUuid))
        }
    }

    private val issuerProfiles = com.andreyceilings.shared.profile.IssuerProfileRepository(database)

    internal suspend fun estimateDocument(
        seriesUuid: String,
        revisionUuid: String,
        zone: TimeZone = TimeZone.currentSystemDefault()
    ): FrozenEstimateDocument? = estimateAccess {
        val saved = estimates.exactIndividual(seriesUuid, revisionUuid) ?: return@estimateAccess null
        val address = projects.find(saved.projectId)?.takeIf { it.uuid == saved.frozen.source.projectUuid }?.address
        FrozenEstimateDocument.from(saved, address, zone, saved.frozen.issuerDigest?.let { issuerProfiles.snapshot(it).documentIssuer() })
    }

    private val consolidatedComposer = MutableStateFlow<ConsolidatedComposerSession?>(null)
    internal val consolidatedSession = consolidatedComposer.asStateFlow()

    internal fun openConsolidatedComposer(projectId: Long, revisionUuid: String? = null, basedOn: String? = null) {
        if (closed) return
        consolidatedComposer.value = ConsolidatedComposerSession(projectId, revisionUuid, basedOn)
        if (closed) consolidatedComposer.value = null
    }

    internal fun closeConsolidatedComposer(session: ConsolidatedComposerSession) {
        consolidatedComposer.compareAndSet(session, null)
    }

    internal suspend fun consolidatedRooms(projectId: Long): ConsolidatedRoomCatalog =
        consolidatedRead { request ->
            val projectUuid = checkNotNull(projects.find(projectId)).uuid
            val revisionsByRoom = database.consolidatedQuotesQueries.individualOptions(projectId)
                .executeAsList().groupBy { it.measurementUuid }
            val rooms = orderedConsolidatedRooms(projectId).map { room ->
                val candidates = revisionsByRoom[room.uuid].orEmpty()
                val options = candidates.mapNotNull { row ->
                    request.ensureActive()
                    val (saved, _) = readConsolidatedRevision(row.seriesUuid, row.revisionUuid)
                    if (saved == null) return@mapNotNull null
                    val frozen = saved.frozen
                    if (frozen.source.projectUuid != projectUuid || frozen.source.measurementUuid != room.uuid) {
                        return@mapNotNull null
                    }
                    ConsolidatedRevisionOption(
                        ConsolidatedDocumentRef(room.uuid, saved.seriesUuid, saved.revisionUuid, frozen.consolidatedSourceProof()),
                        frozen.publicNumber, saved.versionNumber, frozen.title, saved.status, frozen.amounts.finalCents, frozen.currency
                    )
                }
                ConsolidatedRoomOption(room.uuid, room.name, options, candidates.size != options.size)
            }
            ConsolidatedRoomCatalog(projectUuid, rooms, issuerProfiles.currentDigest())
        }

    /** The active rooms, exact revisions and their receipts are read under one session and transaction. */
    internal suspend fun consolidatedDocument(
        projectId: Long,
        projectUuid: String,
        selection: List<ConsolidatedDocumentRef>,
        zone: TimeZone = TimeZone.currentSystemDefault(),
        preserveSelectionOrder: Boolean = false
    ): ConsolidatedDocumentResult = consolidatedRead { request ->
        fun reject(problem: ConsolidatedDocumentProblem) = ConsolidatedDocumentResult.Rejected(problem)
        if (selection.isEmpty()) return@consolidatedRead reject(ConsolidatedDocumentProblem.EMPTY)
        val refs = selection.associateBy { it.measurementUuid }
        if (refs.size != selection.size || selection.distinctBy { it.revisionUuid }.size != selection.size) {
            return@consolidatedRead reject(ConsolidatedDocumentProblem.DUPLICATE)
        }
        val project = projects.find(projectId)?.takeIf { it.uuid == projectUuid }
            ?: return@consolidatedRead reject(ConsolidatedDocumentProblem.PROJECT_MISSING)
        val rooms = orderedConsolidatedRooms(projectId).filter { it.uuid in refs }
        if (rooms.size != refs.size) {
            val activeIds = rooms.map { it.uuid }.toSet()
            val foreign = (refs.keys - activeIds).any {
                measurements.findByUuid(it)?.let { row -> row.deletedAt == null && row.projectId != projectId } == true
            }
            return@consolidatedRead reject(if (foreign) ConsolidatedDocumentProblem.FOREIGN_REVISION
                else ConsolidatedDocumentProblem.ROOM_MISSING)
        }

        var total = 0L
        var currency: String? = null
        val orderedRooms = if (preserveSelectionOrder) {
            val byUuid = rooms.associateBy { it.uuid }
            selection.map { byUuid.getValue(it.measurementUuid) }
        } else rooms
        val sections = orderedRooms.map { room ->
            request.ensureActive()
            val ref = refs.getValue(room.uuid)
            val (saved, problem) = readConsolidatedRevision(ref.seriesUuid, ref.revisionUuid)
            if (saved == null) return@consolidatedRead reject(problem)
            val frozen = saved.frozen
            if (saved.projectId != projectId || frozen.source.projectUuid != projectUuid ||
                frozen.source.measurementUuid != room.uuid) {
                return@consolidatedRead reject(ConsolidatedDocumentProblem.FOREIGN_REVISION)
            }
            if (frozen.consolidatedSourceProof() != ref.fingerprint) return@consolidatedRead reject(ConsolidatedDocumentProblem.STALE)
            val document = try {
                FrozenEstimateDocument.from(saved, currentAddress = null, zone = zone)
            } catch (_: IllegalArgumentException) {
                return@consolidatedRead reject(ConsolidatedDocumentProblem.INVALID_DRAWING)
            } catch (_: IllegalStateException) {
                return@consolidatedRead reject(ConsolidatedDocumentProblem.INVALID_DRAWING)
            }
            if (currency != null && currency != document.currency)
                return@consolidatedRead reject(ConsolidatedDocumentProblem.CURRENCY)
            currency = document.currency
            total = try {
                PricingMath.add(total, document.amounts.finalCents)
            } catch (_: ArithmeticException) {
                return@consolidatedRead reject(ConsolidatedDocumentProblem.OVERFLOW)
            }
            ConsolidatedEstimateDocument.Section(document, saved.status)
        }
        ConsolidatedDocumentResult.Ready(
            ConsolidatedEstimateDocument(project.title, project.address.takeIf { it.isNotBlank() },
                sections, total, currency = checkNotNull(currency))
        )
    }

    private val consolidated = ConsolidatedEstimateRepository(database)
    private val consolidatedChanges = MutableStateFlow(0L)
    internal val consolidatedRefresh = consolidatedChanges.asStateFlow()

    internal suspend fun consolidatedHead(projectId: Long) = estimateAccess { consolidated.head(projectId) }

    internal suspend fun savedConsolidated(revisionUuid: String, expectedProjectId: Long? = null,
        expectedSeriesUuid: String? = null) = estimateAccess {
        val saved = consolidated.read(revisionUuid) ?: return@estimateAccess null
        if (expectedProjectId != null && projects.find(expectedProjectId)?.uuid != saved.frozen.projectUuid) {
            return@estimateAccess null
        }
        saved.takeIf { expectedSeriesUuid == null || it.frozen.seriesUuid == expectedSeriesUuid }
    }

    internal suspend fun consolidatedDrift(saved: SavedConsolidatedEstimate): Map<String, Boolean?> = estimateAccess {
        if (saved.status != EstimateWorkflowStatus.APPROVED) return@estimateAccess emptyMap()
        saved.individuals.associate { source ->
            val uuid = source.frozen.source.measurementUuid
            val changed = when (val live = pricingReader.readInTransaction(source.projectId, uuid)) {
                is PricingReadResult.Unavailable -> null
                is PricingReadResult.Loaded -> source.frozen.hasPricingDrift(live)
            }
            uuid to changed
        }
    }

    internal suspend fun saveConsolidated(command: ConsolidatedSave): ConsolidatedRevisionIdentity = estimateAccess {
        val now = nowMillis()
        consolidated.save(command, EstimateNumbering.issueDate(now, TimeZone.currentSystemDefault()), now)
    }.also { consolidatedChanges.update { it + 1 } }

    internal suspend fun consolidatedConfirmation(revisionUuid: String, status: EstimateWorkflowStatus) =
        estimateAccess { consolidated.confirmation(revisionUuid, status) }

    internal suspend fun setConsolidatedStatus(confirmation: ConsolidatedStatusConfirmation, revoke: Boolean) =
        estimateAccess { consolidated.changeStatus(confirmation, revoke, nowMillis()) }
            .also { if (it) consolidatedChanges.update { it + 1 } }

    internal suspend fun deleteConsolidated(projectId: Long, expected: Map<String, Long>, entireSeries: Boolean) =
        estimateAccess { consolidated.delete(projectId, expected, entireSeries, nowMillis()) }
            .also { if (it) consolidatedChanges.update { it + 1 } }

    internal suspend fun consolidatedSavedDocument(revisionUuid: String) = estimateAccess {
        val saved = checkNotNull(consolidated.read(revisionUuid))
        saved.document(saved.frozen.issuerDigest?.let { issuerProfiles.snapshot(it).documentIssuer() })
    }

    internal suspend fun verifyConsolidatedExport(revisionUuid: String) = estimateAccess {
        val saved = checkNotNull(consolidated.read(revisionUuid))
        saved.document()
        if (saved.status == EstimateWorkflowStatus.DRAFT) {
            checkNotNull(consolidated.confirmation(revisionUuid, EstimateWorkflowStatus.SENT))
        } else null
    }

    internal fun markConsolidatedShareDispatched(confirmation: ConsolidatedStatusConfirmation, complete: (Boolean) -> Unit) {
        val pending = beginWrite()
        if (pending == null) {
            complete(false)
            return
        }
        CoroutineScope(SupervisorJob() + modelDispatcher).launch(start = CoroutineStart.UNDISPATCHED) {
            val changed = withContext(NonCancellable + Dispatchers.Default) {
                try { consolidated.shareDispatched(confirmation, nowMillis()) }
                catch (_: Exception) { false }
                finally { endWrite(pending) }
            }
            if (changed) consolidatedChanges.update { it + 1 }
            complete(changed)
        }
    }

    internal suspend fun linkedConsolidatedApproval(
        target: SavedIndividualQuote, status: EstimateWorkflowStatus, previous: List<SavedIndividualQuote>
    ): Pair<String, Long>? = estimateAccess {
        val affected = when {
            status == EstimateWorkflowStatus.APPROVED -> previous.singleOrNull { it.revisionUuid != target.revisionUuid }
            target.status == EstimateWorkflowStatus.APPROVED -> target
            else -> null
        } ?: return@estimateAccess null
        database.consolidatedQuotesQueries.coveredApproval(affected.projectId, affected.frozen.source.measurementUuid,
            affected.revisionUuid).executeAsOneOrNull()?.let { it.revisionUuid to it.version }
    }

    private suspend fun <T> consolidatedRead(block: (CoroutineContext) -> T): T {
        val request = currentCoroutineContext()
        return estimateAccess {
            request.ensureActive()
            block(request)
        }
    }

    private fun orderedConsolidatedRooms(projectId: Long) =
        measurements.forProject(projectId).sortedWith(compareByDescending<Room_measurements> { it.createdAt }
            .thenByDescending { it.id })

    private fun readConsolidatedRevision(
        seriesUuid: String, revisionUuid: String
    ):
        Pair<SavedIndividualQuote?, ConsolidatedDocumentProblem> {
        val saved = try {
            estimates.exactIndividual(seriesUuid, revisionUuid)
        } catch (_: UnsupportedFrozenEstimateFormat) {
            return null to ConsolidatedDocumentProblem.UNSUPPORTED_FORMAT
        } catch (_: UnsupportedFrozenEstimateCurrency) {
            return null to ConsolidatedDocumentProblem.CURRENCY
        } catch (_: InvalidFrozenEstimateDrawing) {
            return null to ConsolidatedDocumentProblem.INVALID_DRAWING
        } catch (_: IllegalArgumentException) {
            return null to ConsolidatedDocumentProblem.INVALID_REVISION
        } catch (_: IllegalStateException) {
            return null to ConsolidatedDocumentProblem.INVALID_REVISION
        } catch (_: NoSuchElementException) {
            return null to ConsolidatedDocumentProblem.INVALID_REVISION
        } catch (_: ArithmeticException) {
            return null to ConsolidatedDocumentProblem.INVALID_REVISION
        }
        return saved to ConsolidatedDocumentProblem.REVISION_MISSING
    }

    suspend fun quoteHistory(seriesUuid: String): List<SavedIndividualQuote> = estimateAccess { estimates.individualHistory(seriesUuid) }

    internal suspend fun individualSeriesForCeiling(projectId: Long, measurementUuid: String): List<String> =
        estimateAccess { database.frozenRevisionQueries.selectIndividualSeriesForCeiling(projectId, measurementUuid).executeAsList() }

    /** Read-only admission; opening/cancelling a revision reserves no number and changes no workflow. */
    suspend fun prepareRevision(
        seriesUuid: String, openedRevisionUuid: String? = null, allowDeletedSeries: Boolean = false
    ): Pair<SavedIndividualQuote, ElementRoute>? = estimateAccess {
        if (openedRevisionUuid != null && estimates.exactIndividual(seriesUuid, openedRevisionUuid) == null)
            return@estimateAccess null
        val historical = estimates.revisions(seriesUuid).lastOrNull() ?: return@estimateAccess null
        val latest = estimates.frozenIndividual(seriesUuid)
        val saved = if (latest != null) {
            val active = estimates.exactIndividual(seriesUuid, latest.revisionUuid) ?: return@estimateAccess null
            val head = if (historical.revisionUuid == latest.revisionUuid) null
                else HistoricalRevisionHead(historical.revisionUuid, historical.versionNumber)
            active.copy(historicalHead = head)
        } else {
            if (!allowDeletedSeries || openedRevisionUuid != null) return@estimateAccess null
            val deletedAt = estimates.series(seriesUuid)?.deletedAt ?: return@estimateAccess null
            val base = estimates.historicalIndividual(seriesUuid, historical.revisionUuid) ?: return@estimateAccess null
            if (base.status == null || base.status == EstimateWorkflowStatus.APPROVED) return@estimateAccess null
            base.copy(seriesDeletedAt = deletedAt)
        }
        val m = measurements.findByUuid(saved.frozen.source.measurementUuid) ?: return@estimateAccess null
        if (m.deletedAt != null || m.projectId != saved.projectId || projects.find(m.projectId) == null) return@estimateAccess null
        if (pricingReader.readInTransaction(m.projectId, m.uuid) !is PricingReadResult.Loaded) return@estimateAccess null
        saved to ElementRoute(m.projectId, m.id, m.uuid)
    }
    suspend fun setQuoteStatus(
        revisionUuid: String,
        expectedVersion: Long,
        status: EstimateWorkflowStatus,
        expectedApprovals: Map<String, Long> = emptyMap(),
        expectedConsolidatedApproval: Pair<String, Long>? = null
    ): Boolean = estimateAccess {
        estimates.setWorkflowStatus(revisionUuid, expectedVersion, status, nowMillis(), expectedApprovals, expectedConsolidatedApproval)
    }.also { if (it && expectedConsolidatedApproval != null) consolidatedChanges.update { old -> old + 1 } }
    internal class QuoteShareResult(val revisionUuid: String, val changed: Boolean)
    private val shareResult = MutableStateFlow<QuoteShareResult?>(null)
    internal val quoteShareResult = shareResult.asStateFlow()

    /** Accept the platform callback synchronously. The store drains this write on session shutdown. */
    internal fun markQuoteShareDispatched(quote: SavedIndividualQuote, onComplete: (Boolean) -> Unit = {}) {
        if (quote.status != EstimateWorkflowStatus.DRAFT) {
            onComplete(true)
            return
        }
        fun finish(changed: Boolean) {
            shareResult.value = QuoteShareResult(quote.revisionUuid, changed)
            onComplete(changed)
        }
        val completion = beginWrite()
        if (completion == null) {
            finish(false)
            return
        }
        CoroutineScope(SupervisorJob() + modelDispatcher).launch(start = CoroutineStart.UNDISPATCHED) {
            val changed = withContext(NonCancellable + Dispatchers.Default) {
                try {
                    estimates.setWorkflowStatus(quote.revisionUuid, quote.statusVersion, EstimateWorkflowStatus.SENT, nowMillis())
                } catch (_: Exception) {
                    false
                } finally {
                    endWrite(completion)
                }
            }
            finish(changed)
        }
    }

    suspend fun deleteQuoteRevision(seriesUuid: String, revisionUuid: String, expectedStatusVersion: Long): Boolean =
        estimateAccess { estimates.deleteIndividualRevision(seriesUuid, revisionUuid, expectedStatusVersion, nowMillis()) }

    suspend fun deleteQuoteSeries(seriesUuid: String, expectedActiveVersions: Map<String, Long>): Boolean =
        estimateAccess { estimates.deleteIndividualSeries(seriesUuid, expectedActiveVersions, nowMillis()) }

    suspend fun selectQuoteRevision(seriesUuid: String, revisionUuid: String, expectedVersion: Long): Boolean = estimateAccess {
        estimates.selectRevision(seriesUuid, revisionUuid, expectedVersion, nowMillis())
    }
    private suspend fun <T> estimateAccess(block: () -> T): T {
        val completion = beginWrite() ?: throw IllegalStateException("Database closed")
        return withContext(NonCancellable + Dispatchers.Default) {
            try { database.transactionWithResult { check(!closed); block() } }
            finally { endWrite(completion) }
        }
    }

    /** Session owns the command and delivery, so Activity disposal cannot lose or duplicate a Save. */
    fun submitQuote(presenter: TransientQuotePresenter, projectId: Long) {
        val command = presenter.beginSave(projectId) ?: return
        val completion = beginWrite()
        if (completion == null) { presenter.saveFailed("Захищена база недоступна."); return }
        CoroutineScope(SupervisorJob() + modelDispatcher).launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                val result = withContext(NonCancellable + Dispatchers.Default) {
                    try {
                        database.transactionWithResult {
                            if (closed) throw IndividualEstimateSaveFailure(IndividualEstimateSaveFailure.Reason.UNAVAILABLE)
                            val now = nowMillis()
                            presenter.revisionTarget?.let { estimates.appendIndividual(AppendIndividualRevisionRequest(it, command), now) }
                                ?: estimates.saveIndividual(command, EstimateNumbering.issueDate(now, TimeZone.currentSystemDefault()), now)
                        }
                    } finally { endWrite(completion) }
                }
                presenter.saved(result.seriesUuid, result.initialRevisionUuid)
            } catch (failure: IndividualEstimateSaveFailure) {
                presenter.saveFailed(when (failure.reason) {
                    IndividualEstimateSaveFailure.Reason.STALE_SOURCE, IndividualEstimateSaveFailure.Reason.STALE_CATALOG -> "Замір або прайс змінився. Перевірте оновлений розрахунок."
                    IndividualEstimateSaveFailure.Reason.STALE_REVISION, IndividualEstimateSaveFailure.Reason.STALE_STATUS -> "Версію або статус уже змінено. Відкрийте новий розрахунок із поточної версії."
                    IndividualEstimateSaveFailure.Reason.VERSION_EXHAUSTED -> "Ліміт версій вичерпано."
                    IndividualEstimateSaveFailure.Reason.NUMBER_POLICY -> getString(Res.string.estimate_number_policy_error)
                    IndividualEstimateSaveFailure.Reason.NUMBER_COLLISION -> getString(Res.string.estimate_number_collision_error)
                    IndividualEstimateSaveFailure.Reason.SEQUENCE_EXHAUSTED -> getString(Res.string.estimate_number_exhausted_error)
                    else -> "Кошторис не збережено. Перевірте склад і доступність бази."
                }, failure.reason)
            } catch (_: Exception) { presenter.saveFailed("Не вдалося підтвердити збереження. Повторіть ту саму дію або перевірте список кошторисів.") }
        }
    }

    internal fun beginWrite(): CompletableDeferred<Unit>? {
        val completion = CompletableDeferred<Unit>()
        val registered = lifecycle.updateAndGet { current ->
            if (current.closed) current else current.copy(pending = current.pending + completion)
        }
        return completion.takeIf { it in registered.pending }
    }

    internal fun endWrite(completion: CompletableDeferred<Unit>) {
        // Signal on the SQL worker before any Main-dispatcher continuation.
        completion.complete(Unit)
        lifecycle.update { it.copy(pending = it.pending - completion) }
    }

    private fun stopAcceptingWrites(): List<CompletableDeferred<Unit>> {
        val pending = lifecycle.updateAndGet { it.copy(closed = true) }.pending
        consolidatedComposer.value = null
        return pending.toList()
    }

    fun model(route: ElementRoute): MeasurementElementsModel {
        if (closed) return MeasurementElementsModel(this, route, modelDispatcher).also { it.close() }
        active?.takeIf { it.route == route }?.let { return it }
        active?.close()
        return MeasurementElementsModel(this, route, modelDispatcher).also {
            active = it
            // DB close may run on a platform worker while the UI acquires its route model.
            if (closed) { it.close(); active = null }
        }
    }
    fun close() {
        pricingReader.closeAdmission()
        stopAcceptingWrites()
        closeQuotes()
        active?.close()
        active = null
    }

    /** Desktop must drain scheduled AND active writes before closing its JDBC driver.
     * Android production restores already hold the exclusive ProductionDatabaseGate
     * after SQLDelight transaction leases; never block inside that exclusive gate.
     */
    suspend fun closeAndAwaitWrites() {
        val inFlight = stopAcceptingWrites()
        closeQuotes()
        active?.close()
        active = null
        pricingReader.closeReads()
        inFlight.forEach { it.await() }
    }

    /** Android calls under its exclusive physical DB gate, which already drained outer transactions.
     * Desktop uses closeAndAwaitWrites to drain scheduled work before a reopenable JDBC driver closes.
     */
    suspend fun closePricingReads() {
        close()
        pricingReader.closeReads()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    internal fun observeQuotePricing(route: ElementRoute): Flow<PricingReadResult?> =
        database.livePricingQueries.selectPricingInvalidations().asFlow().transformLatest {
            emit(null)
            val completion = beginWrite()
            if (completion == null) emit(PricingReadResult.Unavailable(PricingProblemCode.DATABASE_UNAVAILABLE))
            else try {
                val result = withContext(Dispatchers.Default) {
                    // Admission to the reader happens AFTER the outer transaction/Android gate lease.
                    // Restore can drain the physical gate then await closeReads without a gate inversion.
                    database.transactionWithResult {
                        if (closed) PricingReadResult.Unavailable(PricingProblemCode.DATABASE_UNAVAILABLE)
                        else pricingReader.read(route.projectId, route.measurementUuid)
                    }
                }
                emit(if (closed) PricingReadResult.Unavailable(PricingProblemCode.DATABASE_UNAVAILABLE) else result)
            } finally { endWrite(completion) }
        }.catch { failure ->
            if (failure is CancellationException) throw failure
            emit(PricingReadResult.Unavailable(PricingProblemCode.DATABASE_UNAVAILABLE))
        }.flowOn(Dispatchers.Default)

    internal fun observePricing(route: ElementRoute): Flow<MeasurementPricingState> = observeQuotePricing(route).map { result ->
        when (result) {
            null -> MeasurementPricingState.Loading
            is PricingReadResult.Loaded -> MeasurementPricingState.Loaded(result.buildPreview(),
                result.source.versions["measurementUpdatedAt"]?.toLongOrNull(),
                result.source.elements.associate { it.uuid to it.updatedAt })
            is PricingReadResult.Unavailable -> MeasurementPricingState.Unavailable(result.problem)
        }
    }

    internal fun observe(route: ElementRoute): Flow<MeasurementElementsState> = combine(
        projects.observeById(route.projectId), measurements.observeById(route.measurementId),
        repository.observeForMeasurement(route.measurementUuid)
    ) { project, measurement, items ->
        if (project == null || measurement == null || measurement.projectId != route.projectId ||
            measurement.uuid != route.measurementUuid) MeasurementElementsState.Missing
        else MeasurementElementsState.Loaded(items)
    }.onStart<MeasurementElementsState> { emit(MeasurementElementsState.Loading) }
        .catch { emit(MeasurementElementsState.Unavailable) }.flowOn(Dispatchers.Default)

    internal fun observeAreas(route:ElementRoute) = combine(projects.observeById(route.projectId),measurements.observeById(route.measurementId),
        AreaFeatureRepository(database).observeForMeasurement(route.measurementUuid)) {project,measurement,areas ->
        if(project==null || measurement?.uuid!=route.measurementUuid || measurement.projectId!=route.projectId)emptyList() else areas
    }.flowOn(Dispatchers.Default)

    internal fun observeLines(route:ElementRoute) = combine(projects.observeById(route.projectId),measurements.observeById(route.measurementId),
        LinePlacementRepository(database).observeForMeasurement(route.measurementUuid)) {project,measurement,lines ->
        if(project==null || measurement?.uuid!=route.measurementUuid || measurement.projectId!=route.projectId) emptyList() else lines
    }.flowOn(Dispatchers.Default)

    internal fun catalog(): Flow<ElementCatalogState> = combine(prices.groups, prices.items) { groups, items ->
        ElementCatalogState.Loaded(groups.map { ElementCatalogGroup(it.uuid, it.name) },
            items.filter { item -> groups.any { it.uuid == item.groupUuid } }.map {
                ElementCatalogItem(it.uuid, it.groupUuid, it.title, it.code, it.unit, it.quantityMode, it.placementKind)
            })
    }.onStart<ElementCatalogState> { emit(ElementCatalogState.Loading) }
        .catch { emit(ElementCatalogState.Unavailable) }.flowOn(Dispatchers.Default)

    internal fun observePoints(route: ElementRoute) = points.observeForMeasurement(route.measurementUuid)

    internal fun savePoint(route: ElementRoute, command: PointCommand): PointMoveResult = database.transactionWithResult {
        database.measurementElementsQueries.claimElementWrite(command.element.uuid)
        checkParent(route)
        if (command.element.measurementUuid != route.measurementUuid) throw PointPlacementFailure.ParentUnavailable()
        val point = when (command) {
            is PointCommand.Add -> points.addPoint(command.element, command.contourUpdatedAt,
                command.xMm, command.yMm, nowMillis(), command.uuid)
            is PointCommand.Remove -> points.removePoint(command.element, command.point, nowMillis())
            is PointCommand.Move -> return@transactionWithResult points.movePoint(command.element, command.point,
                command.contourUpdatedAt, command.xMm, command.yMm, command.precision, nowMillis(), command.uuid)
        }
        PointMoveResult(point, checkNotNull(repository.find(command.element.uuid)))
    }

    internal fun reloadPosition(route: ElementRoute, uuid: String): PointPositionDraft = database.transactionWithResult {
        checkParent(route)
        val point = points.find(uuid)?.takeIf { it.deletedAt == null } ?: throw PointPlacementFailure.StaleVersion()
        val element = reload(route, point.elementUuid)
        val row = checkNotNull(measurements.find(route.measurementId))
        val geometry = (measurementGeometryForViewing(row.shape, row.drawingJson, row.lengthMeters, row.widthMeters)
            as? MeasurementGeometryView.Captured)?.geometry ?: throw PointPlacementFailure.InvalidContour()
        PointPositionDraft(point, element.version, row.updatedAt, geometry).wallRelativeInput()
    }

    internal fun save(route: ElementRoute, draft: ElementEditorDraft): MeasurementElement = database.transactionWithResult {
        // Take the same writer lock before checking the displayed picker metadata. The repository
        // repeats UUID/active checks and CAS in its nested transaction; no schema/API changes.
        database.measurementElementsQueries.claimElementWrite(draft.uuid)
        checkParent(route)
        val original = draft.original
        if (draft.action == ElementEditorAction.LINK ||
            draft.action == ElementEditorAction.CREATE_CATALOG && repository.find(draft.uuid) == null) {
            val selected = draft.selection ?: throw MeasurementElementFailure.InvalidInput()
            val item = database.measurementElementsQueries.selectActiveCatalogItem(selected.uuid).executeAsOneOrNull()
                ?: throw MeasurementElementFailure.CatalogUnavailable()
            if (item.title != selected.title || item.code != selected.code || item.unit != selected.unit ||
                item.quantityMode != selected.mode.value || item.groupUuid != selected.groupUuid ||
                item.placementKind != selected.placementKind.value)
                throw MeasurementElementFailure.CatalogUnavailable()
        }
        when (draft.action) {
            ElementEditorAction.CREATE_WISH -> repository.createWish(route.measurementUuid, draft.label, nowMillis(),
                draft.uuid, draft.note, draft.approval, draft.unit.takeIf { it.isNotBlank() }?.trim(), checkNotNull(draft.quantity()))
            ElementEditorAction.CREATE_CATALOG -> repository.createCatalogSelection(route.measurementUuid,
                checkNotNull(draft.selection).uuid, checkNotNull(draft.quantity()), nowMillis(), draft.uuid, draft.note, draft.approval, draft.businessRole ?: throw MeasurementElementFailure.RoleRequired())
            ElementEditorAction.EDIT -> repository.edit(checkNotNull(original).version, draft.note, draft.approval,
                checkNotNull(draft.quantity()), nowMillis(), draft.unitChange(),
                wishLabel = draft.label.takeIf { original.source == ElementSource.Wish }, businessRole = draft.businessRole)
            ElementEditorAction.LINK -> repository.linkWishToCatalog(checkNotNull(original).version,
                checkNotNull(draft.selection).uuid,
                if (draft.replaceQuantity) LinkQuantity.Replace(checkNotNull(draft.quantity())) else LinkQuantity.Keep, nowMillis(), draft.businessRole ?: throw MeasurementElementFailure.RoleRequired())
            ElementEditorAction.DELETE -> repository.delete(checkNotNull(original).version, nowMillis())
            ElementEditorAction.CHOOSE -> throw MeasurementElementFailure.InvalidInput()
        }
    }
    private fun checkParent(route: ElementRoute) {
        if (closed) throw MeasurementElementFailure.DatabaseUnavailable(IllegalStateException("Session closed"))
        val row = measurements.find(route.measurementId)
        if (projects.find(route.projectId) == null || row?.projectId != route.projectId || row.uuid != route.measurementUuid)
            throw MeasurementElementFailure.ParentUnavailable()
    }
    internal fun reload(route: ElementRoute, uuid: String): MeasurementElement {
        checkParent(route)
        return repository.find(uuid)?.takeIf { it.deletedAt == null && it.measurementUuid == route.measurementUuid }
            ?: throw MeasurementElementFailure.StaleVersion()
    }
}
