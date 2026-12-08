package com.andreyceilings.shared.objects

import app.cash.sqldelight.Query
import app.cash.sqldelight.coroutines.asFlow
import com.andreyceilings.shared.db.ClientRepository
import com.andreyceilings.shared.db.MeasurementRepository
import com.andreyceilings.shared.db.ProjectRepository
import com.andreyceilings.shared.db.PrototypeDatabase
import com.andreyceilings.shared.domain.ClientListEntry
import com.andreyceilings.shared.domain.ProjectListEntry
import com.andreyceilings.shared.domain.ProjectPaymentStatus
import com.andreyceilings.shared.domain.ProjectStatusRules
import com.andreyceilings.shared.domain.ProjectWorkStage
import com.andreyceilings.shared.estimate.ConsolidatedEstimateRepository
import com.andreyceilings.shared.estimate.EstimateWorkflowStatus
import com.andreyceilings.shared.estimate.ImmutableEstimateRepository
import com.andreyceilings.shared.estimate.SavedIndividualQuote
import com.andreyceilings.shared.estimate.frozenOrUnavailable
import com.andreyceilings.shared.measurement.MeasurementDrawingContour
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import com.andreyceilings.shared.db.ApprovedFinance
import com.andreyceilings.shared.db.SelectProjectQuoteMetadata
import com.andreyceilings.shared.registry.CeilingFinance
import com.andreyceilings.shared.registry.CeilingQuoteKind
import com.andreyceilings.shared.registry.quoteSeries
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import com.andreyceilings.shared.db.ActiveCeilings
import com.andreyceilings.shared.db.ActiveVersions
import com.andreyceilings.shared.db.DashboardSummary
import com.andreyceilings.shared.registry.SessionReadCache
import com.andreyceilings.shared.registry.RegistryFilter
import com.andreyceilings.shared.registry.RegistrySeries
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.DatePeriod
import kotlin.time.Instant
import com.andreyceilings.shared.calendar.CalendarRepository

data class ObjectsClientsRows(
    val projects: List<ProjectListEntry>,
    val clients: List<ClientListEntry>
)

data class ProjectMeasurement(
    val id: Long, val uuid: String, val name: String,
    val area: Double, val perimeter: Double
)

data class ProjectDetailsData(
    val project: ProjectListEntry?, val measurements: List<ProjectMeasurement>
)

// Presentation only: a snapshot may preserve the exact project's layout on
// return, but never authorizes a calendar action.
internal data class ProjectCalendarPresentation(
    val projectUuid: String,
    val summary: ProjectQuoteSummary,
    val showSchedule: Boolean?,
    val validUntil: Instant,
    val systemZone: TimeZone,
) {
    fun currentAt(now: Instant, zone: TimeZone): Boolean = now < validUntil && zone == systemZone
}

data class ClientDraft(
    val name: String,
    val phone: String = "",
    val email: String = "",
    val notes: String = ""
)

data class ProjectDraft(
    val address: String,
    val clientId: Long? = null,
    val workStatus: String = ProjectWorkStage.MEASUREMENT.wireId,
    val paymentStatus: String = ProjectPaymentStatus.UNPAID.wireId,
    val notes: String = ""
)

internal sealed interface PickerProjectSave {
    data object Idle : PickerProjectSave
    data object Saving : PickerProjectSave
    data object Failed : PickerProjectSave
    data class Saved(val id: Long) : PickerProjectSave
}

/**
 * One SQLDelight + SQLCipher-backed model for Android and Windows CMP hosts.
 * Never cache decrypted client data beyond an unlocked database session.
 * Reuse existing shared repositories, UUIDs, tombstones and estimate history.
 */
class ObjectsClientsStore(
    private val database: PrototypeDatabase,
    private val nowMillis: () -> Long,
    calendarLease: ((() -> Unit) -> Unit)?,
) {
    constructor(database: PrototypeDatabase, nowMillis: () -> Long) : this(database, nowMillis, null)
    private val clock = object : kotlin.time.Clock {
        override fun now() = kotlin.time.Instant.fromEpochMilliseconds(nowMillis())
    }
    private val calendarSession = lazy {
        com.andreyceilings.shared.calendar.CalendarStore(database, clock, calendarLease,
            onCalendarSettingsSaved = { projectCalendarPresentationCache.record(null) })
    }
    val calendar get() = calendarSession.value

    fun closeCalendar() {
        if (calendarSession.isInitialized()) calendar.close()
    }

    suspend fun closeAndAwaitCalendar() {
        if (calendarSession.isInitialized()) calendar.closeAndAwait()
    }

    suspend fun calendarProjectUuid(projectId: Long, retainForPreview: Boolean = false): String? =
        withContext(Dispatchers.Default) {
            val uuid = if (sessionClosed.value) null else projects.find(projectId)?.uuid
            if (retainForPreview) projectCalendarUuidCache.record(uuid?.let { projectId to it })
            uuid
        }

    suspend fun completeCalendarProject(uuid: String, key: com.andreyceilings.shared.calendar.WorkOccurrenceKey): Boolean =
        withContext(Dispatchers.Default) {
            database.transactionWithResult {
                if (sessionClosed.value) return@transactionWithResult false
                database.workCalendarQueries.claimCalendarWrite()
                val work = com.andreyceilings.shared.calendar.CalendarRepository(database, clock).exact(key)
                    ?: return@transactionWithResult false
                if (work.draft.projectUuid != uuid || work.draft.typeCode != "INSTALL" ||
                    work.draft.status != com.andreyceilings.shared.calendar.WorkStatus.COMPLETED) return@transactionWithResult false
                val project = database.workCalendarQueries.selectCalendarDirectProject(uuid).executeAsOneOrNull()
                    ?: return@transactionWithResult false
                projects.updateStatus(project.id, ProjectWorkStage.COMPLETED.wireId, nowMillis())
                true
            }
        }

    private val clients = ClientRepository(database)
    private val projects = ProjectRepository(database, clock)
    private val measurements = MeasurementRepository(database)
    private val estimates = ImmutableEstimateRepository(database)
    private val consolidatedEstimates = ConsolidatedEstimateRepository(database)
    private val sessionClosed = MutableStateFlow(false)
    private val projectRead = Mutex()
    private val backgroundDatabaseWork = com.andreyceilings.shared.db.SessionDatabaseWork()
    private val dashboardFinance = DashboardFinanceCache(database, sessionClosed, projectRead, backgroundDatabaseWork) { projectId ->
        val approvals = database.consolidatedQuotesQueries.approvedFinance(projectId).executeAsList()
        val candidates = estimates.projectQuoteMetadata(projectId, approvedOnly = true).executeAsList()
        val summary = verifiedProjectQuoteSummary(candidates, approvals)
        summary.approvedByCurrency.takeUnless { summary.approvedUnavailable }
    }

    fun createDeferredAudit(driver: app.cash.sqldelight.db.SqlDriver) =
        com.andreyceilings.shared.db.DeferredAudit(driver, database, backgroundDatabaseWork, nowMillis) { sessionClosed.value }

    fun isReadSessionClosed(): Boolean = sessionClosed.value

    suspend fun <T> withBackgroundDatabaseLease(operation: suspend () -> T): T =
        backgroundDatabaseWork.unit.withLock { operation() }

    fun interactiveDatabaseWorkPending(): Boolean = backgroundDatabaseWork.urgent.value

    fun prioritizeInteractiveDatabaseWork(active: Boolean) { backgroundDatabaseWork.urgent.value = active }
    private val contourPreparation = Mutex()
    private val contours = CeilingContourCache(capacity = 160)
    private val objectsCache = SessionReadCache<ObjectsClientsRows>()
    private val projectDetailsCache = SessionReadCache<Pair<Long, ProjectDetailsData>>()
    private val projectFinanceCache = SessionReadCache<Pair<Long, ProjectQuoteSummary>>()
    private val projectCalendarPresentationCache = SessionReadCache<Pair<Long, ProjectCalendarPresentation>>()
    private val projectCalendarUuidCache = SessionReadCache<Pair<Long, String>>()
    private val ceilingCache = SessionReadCache<List<ActiveCeilings>>()
    private val ceilingFinanceCache = SessionReadCache<Map<Long, CeilingFinance>>()
    internal val filteredCeilingCache = SessionReadCache<Pair<RegistryFilter, List<ActiveCeilings>>>()
    private val registryQuoteCache = SessionReadCache<List<RegistrySeries>>()
    internal val filteredQuoteCache = SessionReadCache<Pair<RegistryFilter, List<RegistrySeries>>>()
    // Lazy and bound to this unlocked session, not a process-wide catalog.
    private val priceCatalogSession = lazy {
        com.andreyceilings.shared.prices.PriceCatalogStore(com.andreyceilings.shared.db.PriceRepository(database), nowMillis)
            .also { if (sessionClosed.value) it.closeReads() }
    }
    val priceCatalog get() = priceCatalogSession.value
    private val dashboardCache = SessionReadCache<DashboardSummary>()
    private val quoteCountCache = SessionReadCache<Long>()

    val cachedRows: ObjectsClientsRows? get() = objectsCache.value
    internal fun cachedProjectDetails(projectId: Long) = projectDetailsCache.value?.takeIf { it.first == projectId }?.second
    internal fun cachedProjectFinance(projectId: Long) = projectFinanceCache.value?.takeIf { it.first == projectId }?.second
    internal fun cachedProjectCalendarPresentation(projectId: Long) =
        projectCalendarPresentationCache.value?.takeIf { it.first == projectId }?.second
            ?.takeIf { !sessionClosed.value && it.currentAt(clock.now(), TimeZone.currentSystemDefault()) }
    internal fun cachedProjectCalendarUuid(projectId: Long) =
        projectCalendarUuidCache.value?.takeIf { it.first == projectId }?.second
    internal fun cachedContours(): Map<String, MeasurementDrawingContour?> = contours.snapshot()
    internal fun uiObjectsRows() = objectsCache.observe(activeObjectRows)
    internal fun uiRegistryCeilings() = ceilingCache.observe(observeRegistryCeilings())
    internal fun uiRegistryCeilingFinance() = ceilingFinanceCache.observe(observeRegistryCeilingFinance())
    internal fun uiRegistryQuotes() = registryQuoteCache.observe(observeRegistryQuotes())
    internal fun uiDashboardSummary() = dashboardCache.observe(observeDashboardSummary())
    internal fun uiDashboardQuoteCount() = quoteCountCache.observe(observeDashboardQuoteCount())
    internal fun uiDashboardFinance() = observeDashboardFinance()
    private val pickerSave = MutableStateFlow<PickerProjectSave>(PickerProjectSave.Idle)
    internal val pickerProjectSave: Flow<PickerProjectSave> = pickerSave
    fun pickerProjectCreationPending(): Boolean = when (pickerSave.value) {
        PickerProjectSave.Saving, is PickerProjectSave.Saved -> true
        else -> false
    }

    internal fun clearPickerResult(state: PickerProjectSave) {
        if (state != PickerProjectSave.Saving) pickerSave.compareAndSet(state, PickerProjectSave.Idle)
    }

    internal suspend fun createPickerProject(draft: ProjectDraft) {
        val previous = pickerSave.value
        if ((previous != PickerProjectSave.Idle && previous != PickerProjectSave.Failed) ||
            !pickerSave.compareAndSet(previous, PickerProjectSave.Saving)) return
        withContext(NonCancellable + Dispatchers.Default) {
            val result = projectRead.withLock {
                if (sessionClosed.value) PickerProjectSave.Failed else try {
                    PickerProjectSave.Saved(saveProject(null, draft))
                } catch (_: Exception) {
                    PickerProjectSave.Failed
                }
            }
            pickerSave.compareAndSet(PickerProjectSave.Saving, result)
        }
    }

    suspend fun isActiveProject(projectId: Long): Boolean = withContext(Dispatchers.Default) {
        projectRead.withLock {
            !sessionClosed.value && projects.find(projectId) != null
        }
    }

    /** Android's production driver drains physical reads under its restore gate. */
    fun closeProjectReads() {
        sessionClosed.value = true
        dashboardFinance.close()
        pickerSave.value = PickerProjectSave.Idle
        contours.close()
        objectsCache.close()
        projectDetailsCache.close()
        projectFinanceCache.close()
        projectCalendarPresentationCache.close()
        projectCalendarUuidCache.close()
        ceilingCache.close()
        ceilingFinanceCache.close()
        filteredCeilingCache.close()
        registryQuoteCache.close()
        filteredQuoteCache.close()
        if (priceCatalogSession.isInitialized()) priceCatalog.closeReads()
        dashboardCache.close()
        quoteCountCache.close()
    }

    /** Desktop waits for an admitted query before closing its JDBC driver. */
    suspend fun closeAndAwaitProjectReads() {
        closeProjectReads()
        projectRead.withLock { }
    }

    val measurementEdit = com.andreyceilings.shared.measurement.MeasurementEditStore(database, nowMillis)
    val measurementDetails = com.andreyceilings.shared.measurement.MeasurementDetailsStore(database, nowMillis)

    // Use the same admission/drain gate as the other registry reads. In particular,
    // a collector surviving lock or database replacement must not reopen a JDBC read.
    private val activeObjectRows: Flow<ObjectsClientsRows?> = observeRegistryQueries(
        clients.observeQuery(), projects.observeQuery()
    ) { clientQuery, projectQuery ->
        val clientRecords = clientQuery.executeAsList()
        val projectRecords = projectQuery.executeAsList()
        val activeClients = clientRecords.associateBy { it.id }
        val counts = projectRecords.groupingBy { it.clientId }.eachCount()
        ObjectsClientsRows(
            projects = projectRecords.map { row ->
                ProjectListEntry(
                    id = row.id,
                    title = row.title,
                    address = row.address,
                    clientId = row.clientId,
                    clientName = row.clientId?.let { activeClients[it]?.name }.orEmpty(),
                    workStatus = row.status,
                    paymentStatus = row.paymentStatus,
                    notes = row.notes
                )
            },
            clients = clientRecords.map { row ->
                ClientListEntry(
                    id = row.id,
                    name = row.name,
                    phone = row.phone,
                    email = row.email,
                    notes = row.notes,
                    activeProjectCount = counts[row.id] ?: 0
                )
            }
        )
    }.onEach { objectsCache.record(it) }

    /** UI preserves a failed read instead of presenting it as an empty catalog. */
    fun observeRowsForUi(): Flow<ObjectsClientsRows?> = uiObjectsRows()

    val rows: Flow<ObjectsClientsRows> = activeObjectRows
        .map { it ?: ObjectsClientsRows(emptyList(), emptyList()) }.distinctUntilChanged()

    fun observeProjectDetails(projectId: Long): Flow<ProjectDetailsData> {
        require(projectId > 0)
        val cards = observeProjectQuery(database.businessSchemaQueries.selectProjectCeilingCards(projectId)) {
            executeAsList().map {
                ProjectMeasurement(it.id, it.uuid, it.name, it.areaSquareMeters, it.perimeterMeters)
            }
        }
        return combine(rows, cards) { current, records ->
            ProjectDetailsData(
                current.projects.firstOrNull { it.id == projectId }.takeIf { records != null },
                records.orEmpty()
            )
        }.onEach { projectDetailsCache.record(projectId to it) }
    }

    private fun readProjectQuoteSummary(projectId: Long): ProjectQuoteSummary {
        val approved = database.consolidatedQuotesQueries.approvedFinance(projectId).executeAsList()
        val candidates = estimates.projectQuoteMetadata(projectId).executeAsList()
        return verifiedProjectQuoteSummary(candidates, approved)
    }

    // One transaction establishes exact project identity, verified approval and
    // calendar eligibility. Never use a display-cache hit as proof of absence.
    private suspend fun readProjectCalendarPresentation(projectId: Long): ProjectCalendarPresentation? =
        withContext(Dispatchers.Default) {
            projectRead.withLock {
                if (sessionClosed.value) null else database.transactionWithResult {
                    val uuid = projects.find(projectId)?.uuid ?: return@transactionWithResult null
                    val summary = readProjectQuoteSummary(projectId)
                    val calendarRepository = CalendarRepository(database, clock)
                    val now = clock.now()
                    val systemZone = TimeZone.currentSystemDefault()
                    val zone = calendarRepository.settings().zone
                    val today = now.toLocalDateTime(zone).date
                    val endOfDate = (today + DatePeriod(days = 1)).atStartOfDayIn(zone)
                    val works = if (!summary.approvedUnavailable && summary.hasApprovedQuote)
                        calendarRepository.upcoming(today, uuid, 1, "INSTALL") else emptyList()
                    val show = when {
                        summary.approvedUnavailable -> null
                        !summary.hasApprovedQuote -> false
                        else -> works.none { it.upcoming(now) }
                    }
                    val boundary = works.mapNotNull { it.nextBoundary(now) }.minOrNull()
                    ProjectCalendarPresentation(uuid, summary, show,
                        minOf(endOfDate, boundary ?: endOfDate), systemZone)
                }?.takeUnless { sessionClosed.value }
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    internal fun observeProjectCalendarPresentation(projectId: Long): Flow<ProjectCalendarPresentation?> =
        sessionClosed.flatMapLatest { closed ->
            if (closed) flowOf<ProjectCalendarPresentation?>(null)
            else combine(database.frozenRevisionQueries.frozenProjectionChanges().asFlow(),
                database.workCalendarQueries.observeCalendar().asFlow()) { _, _ -> Unit }
                .flatMapLatest {
                    flow<ProjectCalendarPresentation?> {
                        while (!sessionClosed.value) {
                            val snapshot = readProjectCalendarPresentation(projectId)
                            emit(snapshot)
                            if (snapshot == null) break
                            // Calendar expiry and local date/zone changes revalidate even
                            // without a database notification. No DB polling between boundaries.
                            while (snapshot.currentAt(clock.now(), TimeZone.currentSystemDefault())) delay(30_000)
                        }
                    }
                }
        }.buffer(0).flowOn(Dispatchers.Default).onEach { snapshot ->
            projectCalendarPresentationCache.record(snapshot?.takeIf { it.showSchedule != null }?.let { projectId to it })
            projectFinanceCache.record(snapshot?.summary?.let { projectId to it })
        }.catch { failure ->
            if (failure is CancellationException) throw failure
            projectCalendarPresentationCache.record(null)
            projectFinanceCache.record(null)
            emit(null)
        }

    internal suspend fun canScheduleProjectInstallation(projectId: Long, expectedUuid: String): Boolean =
        try {
            val current = readProjectCalendarPresentation(projectId)
            current != null && current.projectUuid == expectedUuid && current.showSchedule == true &&
                current.currentAt(clock.now(), TimeZone.currentSystemDefault()) && !sessionClosed.value
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }

    internal fun observeProjectQuoteSummary(projectId: Long): Flow<ProjectQuoteSummary?> = observeFrozenProjection {
        readProjectQuoteSummary(projectId)
    }.onEach { result -> projectFinanceCache.record(result?.let { projectId to it }) }
        .catch { failure ->
            if (failure is CancellationException) throw failure
            projectFinanceCache.record(null)
            throw failure
        }

    private fun verifiedProjectQuoteSummary(
        rows: List<SelectProjectQuoteMetadata>, approvals: List<ApprovedFinance>
    ): ProjectQuoteSummary {
        val saved = if (approvals.isEmpty()) null else approvals.singleOrNull()?.let { row ->
            frozenOrUnavailable { consolidatedEstimates.read(row.revisionUuid) }?.takeIf {
                it.status == EstimateWorkflowStatus.APPROVED && it.statusVersion == row.version
            }
        }
        val consolidated = saved?.frozen?.let {
            ApprovedConsolidatedFinance(it.amounts.finalCents, it.members.associate { member ->
                member.ref.measurementUuid to member.ref.revisionUuid
            }, it.draft.discount, true, it.currency)
        } ?: if (approvals.isEmpty()) null else ApprovedConsolidatedFinance(0, emptyMap(), null, false)
        val members = saved?.individuals.orEmpty().associateBy { it.revisionUuid }
        return projectQuoteSummary(rows.map { verifyCandidate(it, members[it.revisionUuid]) }, consolidated)
    }

    private fun verifyCandidate(row: SelectProjectQuoteMetadata, known: SavedIndividualQuote? = null): ProjectQuoteCandidate {
        val saved = if (row.finalCents < 0) null else known
            ?: frozenOrUnavailable { estimates.exactIndividual(row.seriesUuid, row.revisionUuid) }
        val valid = saved != null && saved.seriesUuid == row.seriesUuid && saved.projectId == row.ownerId &&
            saved.frozen.source.measurementUuid == row.ceilingUuid && saved.status?.name == row.workflowStatus &&
            saved.frozen.currency == row.currency && saved.frozen.amounts.finalCents == row.finalCents
        return ProjectQuoteCandidate(row.ceilingId ?: 0L, row.workflowStatus, row.currency,
            if (valid) row.finalCents else -1L, row.ceilingUuid, row.revisionUuid)
    }

    internal fun observeRegistryCeilings() =
        observeProjectQuery(database.registryQueries.activeCeilings()) { executeAsList() }

    internal fun observeRegistryCeilingFinance(): Flow<Map<Long, CeilingFinance>?> = observeFrozenProjection {
        val candidates = estimates.projectQuoteMetadata(null).executeAsList()
            .filter { (it.ceilingId ?: 0L) > 0 }.map { verifyCandidate(it) }
        val summary = projectQuoteSummary(candidates)
        val verified = candidates.filter { it.finalCents >= 0 }.associateBy { it.revisionUuid }
        val presence = database.registryQueries.ceilingQuotePresence().executeAsList().groupBy { it.ceilingId }
        (presence.keys + summary.unavailableCeilings + summary.ceilings.keys).associateWith { ceilingId ->
            val rows = presence[ceilingId].orEmpty()
            val quote = summary.ceilings[ceilingId]
            val numbers = rows.mapNotNull { row ->
                val number = row.publicNumber?.takeIf(String::isNotBlank) ?: return@mapNotNull null
                if (row.revisionUuid in verified) return@mapNotNull number
                val saved = frozenOrUnavailable { estimates.exactIndividual(row.seriesUuid, row.revisionUuid) }
                number.takeIf { saved != null && saved.frozen.publicNumber == number &&
                    (row.hasOther != 0L || saved.status == EstimateWorkflowStatus.REJECTED) }
            }
            val kind = when {
                ceilingId in summary.unavailableCeilings || numbers.size != rows.size ->
                    CeilingQuoteKind.UNAVAILABLE
                quote != null -> CeilingQuoteKind.valueOf(quote.status.name)
                rows.isNotEmpty() && rows.all { it.hasOther == 0L } -> CeilingQuoteKind.REJECTED
                else -> CeilingQuoteKind.UNAVAILABLE
            }
            CeilingFinance(kind, quote.takeUnless { kind == CeilingQuoteKind.UNAVAILABLE },
                if (kind == CeilingQuoteKind.UNAVAILABLE) emptyList() else numbers)
        }
    }

    internal fun observeRegistryQuotes() = observeFrozenProjection {
        val queries = database.registryQueries
        quoteSeries(queries.individualVersions().executeAsList(), queries.consolidatedVersions().executeAsList())
            .map { series ->
                val revisions = series.versions.map { version ->
                    val valid = if (series.consolidated) {
                        val saved = frozenOrUnavailable { consolidatedEstimates.read(version.id) }
                        saved != null && saved.frozen.seriesUuid == series.id &&
                            saved.frozen.publicNumber == series.number && saved.frozen.amounts.finalCents == version.amount &&
                            saved.frozen.version == version.version && saved.frozen.createdAt == version.createdAt &&
                            saved.frozen.draft.title == version.title && saved.status == version.status && saved.frozen.currency == version.currency &&
                            saved.frozen.members.size.toLong() == version.ceilingCount
                    } else {
                        val saved = frozenOrUnavailable { estimates.exactIndividual(series.id, version.id) }
                        saved != null && saved.projectId == series.projectId &&
                            saved.frozen.publicNumber == series.number && saved.frozen.amounts.finalCents == version.amount &&
                            saved.versionNumber == version.version && saved.createdAt == version.createdAt &&
                            saved.frozen.title == version.title && saved.status == version.status && saved.frozen.currency == version.currency
                    }
                    if (valid) version else version.copy(title = null, status = null, amount = null, ceilingCount = null)
                }
                series.copy(number = series.number.takeIf { revisions.any { it.amount != null } }, versions = revisions)
            }
    }

    internal fun observeVisibleCeilingContours(uuids: List<String>, projectId: Long? = null): Flow<Map<String, MeasurementDrawingContour?>?> {
        require(uuids.size <= 40)
        if (uuids.isEmpty()) return flowOf(emptyMap())
        return observeProjectQuery(database.registryQueries.visibleContours(uuids, projectId)) { executeAsList() }
            .map { rows -> rows?.associate { row ->
                val source = CeilingContourSource(row.shape, row.drawingJson, row.lengthMeters, row.widthMeters)
                row.uuid to contourPreparation.withLock { contours.projection(row.uuid, source) }
            } }.flowOn(Dispatchers.Default)
    }

    internal fun observeDashboardSummary() = observeProjectQuery(database.registryQueries.dashboardSummary()) { executeAsOne() }

    internal fun observeDashboardQuoteCount() =
        observeProjectQuery(database.registryQueries.dashboardQuoteCounts()) {
            executeAsOne().let { it.individualCount + it.consolidatedCount }
        }

    internal fun observeDashboardFinance(): Flow<Map<String, Long>?> = dashboardFinance.amounts

    // The subscription includes payload, receipts, memberships and issuer bindings,
    // not just the SQL used to pick winners. Publish only a fresh session snapshot.
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> observeFrozenProjection(read: () -> T): Flow<T?> = sessionClosed.flatMapLatest { closed ->
        if (closed) flowOf(null)
        else database.frozenRevisionQueries.frozenProjectionChanges().asFlow().mapLatest {
            projectRead.withLock {
                if (sessionClosed.value) null else database.transactionWithResult { read() }.takeUnless { sessionClosed.value }
            }
        }
    }.buffer(0).flowOn(Dispatchers.Default).distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <A : Any, B : Any, Result> observeRegistryQueries(
        first: Query<A>, second: Query<B>, read: (Query<A>, Query<B>) -> Result
    ): Flow<Result?> = sessionClosed.flatMapLatest { closed ->
        if (closed) flowOf(null)
        else combine(first.asFlow(), second.asFlow()) { a, b ->
            projectRead.withLock {
                if (sessionClosed.value) null else database.transactionWithResult { read(a, b) }
                    .takeUnless { sessionClosed.value }
            }
        }
    }.flowOn(Dispatchers.Default).distinctUntilChanged()

    internal fun observeConsolidatedVersions(projectId: Long): Flow<List<ActiveVersions>?> = observeFrozenProjection {
        val versions = database.consolidatedQuotesQueries.activeVersions(projectId).executeAsList()
        for (row in versions) {
            val saved = frozenOrUnavailable { consolidatedEstimates.read(row.revisionUuid) }
            if (saved == null || saved.statusVersion != row.version || saved.status.name != row.status ||
                saved.frozen.publicNumber != row.publicNumber || saved.frozen.amounts.finalCents != row.finalCents ||
                saved.frozen.currency != row.currency) return@observeFrozenProjection null
        }
        versions
    }

    internal fun observeCeilingContour(projectId: Long, ceilingUuid: String): Flow<MeasurementDrawingContour?> =
        observeVisibleCeilingContours(listOf(ceilingUuid), projectId).map { it?.get(ceilingUuid) }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <Row : Any, Result> observeProjectQuery(query: Query<Row>, read: Query<Row>.() -> Result): Flow<Result?> =
        sessionClosed.flatMapLatest { closed ->
            if (closed) flowOf(null)
            else query.asFlow().map {
                projectRead.withLock {
                    if (sessionClosed.value) null else it.read().takeUnless { sessionClosed.value }
                }
            }
        }.flowOn(Dispatchers.Default).distinctUntilChanged()

    fun saveClient(id: Long?, draft: ClientDraft): Long {
        val name = draft.name.trim()
        require(name.isNotBlank()) { "Введіть ім'я клієнта." }
        return if (id == null) {
            require(draft.phone.any(Char::isDigit))
            clients.createReturningId(name, draft.phone.trim(), draft.email.trim(),
                draft.notes.trim(), nowMillis())
        } else {
            checkNotNull(clients.find(id)) { "Клієнта не знайдено або його видалено." }
            clients.update(id, name, draft.phone.trim(), draft.email.trim(), draft.notes.trim())
            id
        }
    }

    fun saveProject(id: Long?, draft: ProjectDraft): Long {
        val address = draft.address.trim()
        require(address.isNotBlank()) { "Введіть адресу об'єкта." }
        // Keep the existing SQLDelight 'title' column for estimates, backups,
        // cross-platform compatibility and old revisions. New/edited CMP objects
        // derive it from their address; there is no user-editable title anymore.
        val title = address
        require(ProjectStatusRules.isKnownWorkStage(draft.workStatus)) {
            "Оберіть актуальний етап робіт."
        }
        require(ProjectStatusRules.isKnownPaymentStatus(draft.paymentStatus)) {
            "Невідомий стан оплати."
        }
        return database.transactionWithResult {
            val clientId = draft.clientId?.also {
                checkNotNull(clients.find(it)) { "Вибраного клієнта не знайдено." }
            }
            val time = nowMillis()
            val projectId = if (id == null) {
                projects.createReturningId(clientId, title, address,
                    draft.workStatus, draft.notes.trim(), createdAt = time)
            } else {
                checkNotNull(projects.find(id)) { "Об'єкт не знайдено або його видалено." }
                projects.update(id, clientId, title, address,
                    draft.workStatus, draft.notes.trim(), time)
                id
            }
            // Same transaction: never leave a half-updated work/payment pair.
            projects.updatePaymentStatus(projectId, draft.paymentStatus, time)
            projectId
        }
    }

    /**
     * Inline Project Details actions update exactly one field, not a reconstructed
     * ProjectDraft. Other fields (including the independent payment/work state)
     * stay untouched even if another editor has saved them in the meantime.
     */
    fun updateProjectWorkStage(projectId: Long, workStage: String) {
        require(projectId > 0L)
        require(ProjectStatusRules.isKnownWorkStage(workStage)) { "Невідомий етап робіт." }
        database.transaction {
            val current = checkNotNull(projects.find(projectId)) {
                "Об'єкт не знайдено або його видалено."
            }
            if (current.status != workStage) {
                projects.updateStatus(projectId, workStage, nowMillis())
            }
        }
    }

    fun updateProjectPaymentStatus(projectId: Long, paymentStatus: String) {
        require(projectId > 0L)
        require(ProjectStatusRules.isKnownPaymentStatus(paymentStatus)) { "Невідомий стан оплати." }
        database.transaction {
            val current = checkNotNull(projects.find(projectId)) {
                "Об'єкт не знайдено або його видалено."
            }
            if (current.paymentStatus != paymentStatus) {
                projects.updatePaymentStatus(projectId, paymentStatus, nowMillis())
            }
        }
    }

    fun deleteClient(id: Long, confirmation: com.andreyceilings.shared.calendar.CalendarDeletionImpact? = null) = database.transaction {
        database.workCalendarQueries.claimCalendarWrite()
        checkNotNull(clients.find(id)) { "Клієнта вже немає." }
        clients.delete(id, confirmation)
    }

    suspend fun deleteCeiling(projectId: Long, measurementId: Long, expectedUuid: String,
        confirmation: com.andreyceilings.shared.calendar.CalendarDeletionImpact? = null) {
        check(!sessionClosed.value)
        com.andreyceilings.shared.measurement.MeasurementsStore(database).delete(projectId, measurementId, expectedUuid, confirmation)
    }

    fun deleteProject(id: Long, confirmation: com.andreyceilings.shared.calendar.CalendarDeletionImpact? = null) = database.transaction {
        database.workCalendarQueries.claimCalendarWrite()
        checkNotNull(projects.find(id)) { "Об'єкт уже видалено." }
        projects.delete(id, confirmation)
    }
}
