package com.andreyceilings.shared.calendar

import app.cash.sqldelight.coroutines.asFlow
import com.andreyceilings.shared.db.PrototypeDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

sealed interface CalendarRead<out T> {
    data object Loading : CalendarRead<Nothing>
    data class Ready<T>(val value: T) : CalendarRead<T>
    data class Unavailable<T>(val previous: T? = null) : CalendarRead<T>
}

data class CalendarFormOptions(
    val settings: CalendarSettings, val types: List<CalendarWorkType>,
    val projects: List<CalendarOption>, val clients: List<CalendarOption>,
)
data class CalendarOption(val uuid: String, val name: String, val clientUuid: String? = null)

class CalendarStore(
    private val database: PrototypeDatabase,
    private val clock: Clock = Clock.System,
    private val physicalLease: ((() -> Unit) -> Unit)? = null,
    private val onCalendarSettingsSaved: () -> Unit = {},
) {
    internal val editorDrafts = com.andreyceilings.shared.settings.SettingsDraftMemory()
    private val editorRouteBacking = androidx.compose.runtime.mutableStateOf<CalendarEditorRoute?>(null)
    val editorRouteState: androidx.compose.runtime.MutableState<CalendarEditorRoute?> =
        object : androidx.compose.runtime.MutableState<CalendarEditorRoute?> by editorRouteBacking {
            override var value: CalendarEditorRoute?
                get() = editorRouteBacking.value
                set(value) {
                    if (editorRouteBacking.value != value) editorDrafts.clear()
                    editorRouteBacking.value = value
                }
        }
    val projectCalendarRoute = androidx.compose.runtime.mutableStateOf<String?>(null)
    internal val settingsDrafts = com.andreyceilings.shared.settings.SettingsDraftMemory()
    fun discardSettingsDrafts() = settingsDrafts.clear()
    private val repository = CalendarRepository(database, clock)
    private val integrations = CalendarIntegrationRepository(database)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val admitted = Mutex()
    private val closed = MutableStateFlow(false)
    private val changes = MutableStateFlow(0L)
    private val periods = MutableStateFlow<Map<PeriodKey, CachedPeriod>>(emptyMap())
    private val upcomingRefresh = MutableStateFlow(0L)
    private val upcomingCache = MutableStateFlow<Map<UpcomingKey, CachedUpcoming>>(emptyMap())
    private val optionsCache = MutableStateFlow<CalendarFormOptions?>(null)
    private data class UpcomingKey(val since: LocalDate, val projectUuid: String?, val limit: Int, val typeCode: String?,
        val includeOngoing: Boolean)
    private data class CachedUpcoming(val revision: Long, val refresh: Long, val works: List<CalendarWork>,
        val validUntil: kotlin.time.Instant?)
    private data class PeriodKey(val range: WorkDateRange, val zone: TimeZone)
    private data class CachedPeriod(val revision: Long, val works: List<CalendarWork>)

    init {
        scope.launch {
            database.workCalendarQueries.observeCalendar().asFlow().catch { changes.update { it + 1 } }.collect {
                changes.update { it + 1 }
            }
        }
    }

    val integrationChanges: Flow<Unit> = flow {
        // A Compose collector can outlive its old encrypted session during restore.
        // Do not subscribe at all when collection starts after session closure.
        if (closed.value) return@flow
        emitAll(kotlinx.coroutines.flow.merge(
            changes.map { Unit },
            database.calendarIntegrationsQueries.observeIntegrations().asFlow()
                .catch { failure ->
                    // close() marks the session closed before cancelling its scope and
                    // before Android closes the driver. A listener already waiting for
                    // the physical read lease can still be rejected after cancellation.
                    // Only that retired-session failure is benign; live-session errors
                    // and cancellation must remain visible.
                    if (!closed.value || failure is CancellationException || failure !is IllegalStateException) {
                        throw failure
                    }
                }
                .map { Unit },
        ).takeWhile { !closed.value })
        // SQLDelight asFlow registers and removes listeners in its collection
        // context. Those operations can wait for Android's exclusive restore
        // lease even though the actual snapshot query already runs off Main.
    }.flowOn(Dispatchers.Default)

    fun observeIntegrationChanges(onChange: suspend () -> Unit) {
        scope.launch { integrationChanges.collect { onChange() } }
    }

    suspend fun integrationSnapshot() = access { IntegrationAccess().snapshot() }

    suspend fun adoptSyncRuleIntents(legacySuspended: Set<CalendarSyncRule>) = access {
        integrations.adoptSyncRuleIntents(legacySuspended)
    }

    suspend fun integrationPlan(from: LocalDate, through: LocalDate, zone: TimeZone, includeLead: Boolean) =
        access { IntegrationAccess().plan(from, through, zone, includeLead) }

    suspend fun saveIntegrationSettings(settings: CalendarIntegrationSettings) = access { integrations.save(settings) }

    suspend fun updateIntegrationSettings(update: (CalendarIntegrationSettings) -> CalendarIntegrationSettings) = access {
        database.transaction {
            database.workCalendarQueries.claimCalendarWrite()
            integrations.save(update(integrations.snapshot().settings))
        }
    }

    suspend fun saveTypeIntegration(code: String, defaults: CalendarTypeIntegration) = access {
        integrations.saveType(code, defaults)
    }

    suspend fun setManagedExport(key: WorkOccurrenceKey, version: Long) =
        access { IntegrationAccess().setManagedExport(key, version) }

    /**
     * The platform must already hold its exclusive database fence for this synchronous block.
     * Taking the coroutine admission mutex here would invert the lock order with ordinary saves.
     */
    fun <T> atIntegrationBoundary(block: IntegrationAccess.() -> T): T {
        check(!closed.value)
        return IntegrationAccess().block()
    }

    inner class IntegrationAccess internal constructor() {
        fun snapshot() = integrations.snapshot()
        fun exact(key: WorkOccurrenceKey) = repository.exact(key)
        fun types() = repository.types()
        fun saveSettings(settings: CalendarIntegrationSettings) = integrations.save(settings)
        fun adoptSyncRuleIntents(legacySuspended: Set<CalendarSyncRule>) = integrations.adoptSyncRuleIntents(legacySuspended)
        fun applySyncTransition(enabled: Boolean) = integrations.applySyncTransition(enabled)

        fun plan(from: LocalDate, through: LocalDate, zone: TimeZone, includeLead: Boolean) =
            database.transactionWithResult {
                val snapshot = integrations.snapshot()
                val range = WorkDateRange(from, if (includeLead) through.shift(snapshot.maximumLeadDays) else through)
                CalendarIntegrationPlan(snapshot, repository.integrationWorks(range, zone), repository.types())
            }

        fun setManagedExport(key: WorkOccurrenceKey, version: Long) = database.transactionWithResult {
            database.workCalendarQueries.claimCalendarWrite()
            val current = repository.exact(key)
            if (current?.version != version || !current.draft.status.active) return@transactionWithResult false
            integrations.saveWork(key, CalendarEditScope.OCCURRENCE,
                CalendarWorkIntegration(syncMode = CalendarSyncMode.ON))
            true
        }
    }

    fun cached(range: WorkDateRange, zone: TimeZone): List<CalendarWork>? = periods.value[PeriodKey(range, zone)]?.works.takeUnless { closed.value }

    fun period(range: WorkDateRange, zone: TimeZone): Flow<CalendarRead<List<CalendarWork>>> = observe(cached(range, zone)) {
        fill(PeriodKey(range, zone), changes.value)
    }

    /** The caller owns speculative work. A destination change cancels waiting
     * work; a synchronous SQLite read already in flight may finish, but an
     * obsolete period is not published and no additional read is started.
     * Release calendar admission between the two independent projections.
     */
    suspend fun warmCurrentPeriod(mode: CalendarDisplayMode, systemFirstDay: DayOfWeek = DayOfWeek.MONDAY) {
        delay(400)
        val caller = currentCoroutineContext()
        try {
            val key = access {
                caller.ensureActive()
                val settings = repository.settings()
                val today = clock.now().toLocalDateTime(settings.zone).date
                fillUpcoming(UpcomingKey(today, null, 12, null, includeOngoing = true))
                PeriodKey(periodOf(today, mode, settings.firstWeekday ?: systemFirstDay), settings.zone)
            }
            yield()
            prefetchPeriod(key)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* The foreground flow reports actual errors. */ }
    }

    /** At most one adjacent pair per caller, after the visible period settles.
     * The UI effect cancels this delay/queue when its inputs change.
     */
    internal suspend fun prefetchAdjacent(previous: WorkDateRange, next: WorkDateRange, zone: TimeZone) {
        delay(300)
        try {
            prefetchPeriod(PeriodKey(previous, zone))
            yield()
            prefetchPeriod(PeriodKey(next, zone))
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* Foreground read exposes failures independently. */ }
    }

    private suspend fun prefetchPeriod(key: PeriodKey) {
        val caller = currentCoroutineContext()
        access {
            caller.ensureActive()
            fill(key, changes.value) {
                caller.ensureActive()
                check(!closed.value)
            }
        }
    }

    private fun fill(key: PeriodKey, revision: Long, beforePublish: () -> Unit = {}): List<CalendarWork> {
        periods.value[key]?.takeIf { it.revision == revision }?.let { return it.works }
        val result = repository.period(key.range, key.zone)
        beforePublish()
        periods.update { current ->
            (current.toList().filter { it.first != key }.takeLast(7) + (key to CachedPeriod(revision, result))).toMap()
        }
        return result
    }

    fun cachedOptions(): CalendarFormOptions? = optionsCache.value.takeUnless { closed.value }

    fun options(): Flow<CalendarRead<CalendarFormOptions>> = observe(cachedOptions()) {
        database.transactionWithResult {
            val clients = database.businessSchemaQueries.selectClients().executeAsList()
            val clientIds = clients.associate { it.id to it.uuid }
            CalendarFormOptions(repository.settings(), repository.types(),
                database.businessSchemaQueries.selectProjects().executeAsList().map { CalendarOption(it.uuid, it.title, it.clientId?.let(clientIds::get)) },
                clients.map { CalendarOption(it.uuid, it.name) })
        }.also { optionsCache.value = it }
    }

    fun cachedUpcoming(since: LocalDate, projectUuid: String? = null, limit: Int = 4,
        typeCode: String? = null, includeOngoing: Boolean = false): List<CalendarWork>? =
        upcomingCache.value[UpcomingKey(since, projectUuid, limit, typeCode, includeOngoing)]?.works.takeUnless { closed.value }

    fun upcoming(since: LocalDate, projectUuid: String? = null, limit: Int = 4,
        typeCode: String? = null, includeOngoing: Boolean = false): Flow<CalendarRead<List<CalendarWork>>> {
        val key = UpcomingKey(since, projectUuid, limit, typeCode, includeOngoing)
        return observe(cachedUpcoming(since, projectUuid, limit, typeCode, includeOngoing),
            combine(changes, upcomingRefresh) { revision, refresh -> revision to refresh }) {
            fillUpcoming(key)
        }
    }

    private fun fillUpcoming(key: UpcomingKey): List<CalendarWork> {
        val revision = changes.value
        val refresh = upcomingRefresh.value
        val now = clock.now()
        return upcomingCache.value[key]?.takeIf {
            it.revision == revision && it.refresh == refresh &&
                it.works.all { work -> work.upcoming(now) } &&
                it.validUntil?.let { end -> end > now } != false
        }?.works ?: repository.upcoming(key.since, key.projectUuid, key.limit, key.typeCode, key.includeOngoing).also { works ->
            val validUntil = works.mapNotNull { if (key.includeOngoing) it.nextDashboardBoundary(now) else it.nextBoundary(now) }.minOrNull()
            upcomingCache.update { current ->
                val projection = key to CachedUpcoming(revision, refresh, works, validUntil)
                // A dashboard projection contains every item in the ordinary chronological
                // limit too. Warm that cache without another DB read.
                val additions = if (key.includeOngoing) {
                    val limited = works.take(key.limit)
                    listOf(projection, key.copy(includeOngoing = false) to CachedUpcoming(revision, refresh,
                        limited, limited.mapNotNull { it.nextBoundary(now) }.minOrNull()))
                } else listOf(projection)
                val keys = additions.mapTo(mutableSetOf()) { it.first }
                (current.toList().filter { it.first !in keys }.takeLast(16 - additions.size) + additions).toMap()
            }
        }
    }

    // Actual schedule boundaries or explicit dashboard activation, not periodic UI ticks,
    // trigger a fresh upcoming projection.
    fun refreshUpcoming() { if (!closed.value) upcomingRefresh.update { it + 1 } }

    fun activeInstallation(projectUuid: String): Flow<CalendarRead<Boolean>> =
        observe(trigger = combine(changes, upcomingRefresh) { revision, refresh -> revision to refresh }) {
            repository.hasActiveInstallation(projectUuid)
        }

    fun search(text: String, horizonDays: Int): Flow<CalendarRead<List<CalendarWork>>> = observe {
        repository.search(text, horizonDays)
    }

    suspend fun linkedContact(projectUuid: String?, clientUuid: String?): WorkContact = access {
        database.transactionWithResult {
            val project = projectUuid?.let { database.workCalendarQueries.selectCalendarDirectProject(it).executeAsOneOrNull() }
            val client = if (clientUuid != null) {
                database.workCalendarQueries.selectCalendarDirectClient(clientUuid).executeAsOneOrNull()
            } else {
                project?.clientId?.let { database.businessSchemaQueries.selectClientById(it).executeAsOneOrNull() }
            }
            WorkContact(project?.address, client?.name, client?.phone, client?.email)
        }
    }

    internal suspend fun projectTarget(uuid: String): com.andreyceilings.shared.registry.GlobalRegistryTarget.Project? = access {
        database.workCalendarQueries.selectCalendarDirectProject(uuid).executeAsOneOrNull()?.let {
            com.andreyceilings.shared.registry.GlobalRegistryTarget.Project(it.id)
        }
    }

    internal suspend fun clientTarget(projectUuid: String?, clientUuid: String?): com.andreyceilings.shared.registry.GlobalRegistryTarget.Client? = access {
        database.transactionWithResult {
            val client = if (clientUuid != null) database.workCalendarQueries.selectCalendarDirectClient(clientUuid).executeAsOneOrNull()
                else projectUuid?.let { database.workCalendarQueries.selectCalendarDirectProject(it).executeAsOneOrNull()?.clientId }
                    ?.let { database.businessSchemaQueries.selectClientById(it).executeAsOneOrNull() }
            client?.let { com.andreyceilings.shared.registry.GlobalRegistryTarget.Client(it.id) }
        }
    }

    internal suspend fun ceilingTarget(uuid: String): com.andreyceilings.shared.registry.GlobalRegistryTarget.Ceiling? = access {
        database.workCalendarQueries.selectCalendarCeiling(uuid).executeAsOneOrNull()?.let {
            com.andreyceilings.shared.registry.GlobalRegistryTarget.Ceiling(it.projectId, it.id)
        }
    }

    internal suspend fun createClient(registry: com.andreyceilings.shared.objects.ObjectsClientsStore,
        draft: com.andreyceilings.shared.objects.ClientDraft): CalendarOption = access {
        val id = registry.saveClient(null, draft)
        val client = database.businessSchemaQueries.selectClientById(id).executeAsOne()
        CalendarOption(client.uuid, client.name)
    }

    internal suspend fun createProject(registry: com.andreyceilings.shared.objects.ObjectsClientsStore,
        draft: com.andreyceilings.shared.objects.ProjectDraft): CalendarOption = access {
        val id = registry.saveProject(null, draft)
        val project = database.businessSchemaQueries.selectProjectById(id).executeAsOne()
        val clientUuid = project.clientId?.let { database.businessSchemaQueries.selectClientById(it).executeAsOneOrNull()?.uuid }
        CalendarOption(project.uuid, project.title, clientUuid)
    }

    suspend fun ceilings(projectUuid: String): List<WorkCeiling> = access {
        val project = database.workCalendarQueries.selectCalendarDirectProject(projectUuid).executeAsOneOrNull()
        if (project == null) emptyList() else database.businessSchemaQueries.selectMeasurementsForProject(project.id)
            .executeAsList().map { WorkCeiling(it.uuid, it.name) }
    }

    suspend fun externalProposal(command: CalendarSave) = access { repository.externalProposal(command) }
    suspend fun previewConflicts(command: CalendarSave) = access { repository.previewConflicts(command) }
    suspend fun exact(key: WorkOccurrenceKey) = access { repository.exact(key) }
    suspend fun save(command: CalendarSave, confirmation: CalendarConflictConfirmation? = null,
        onSyncActivation: ((CalendarSyncRule) -> Unit)? = null): CalendarSaveResult = access {
        val result = repository.save(command, confirmation)
        if (result is CalendarSaveResult.Saved && command.integration?.syncMode == CalendarSyncMode.ON) {
            val following = command.target == null || command.scope == CalendarEditScope.THIS_AND_FOLLOWING
            // The business transaction has committed. Its physical lease still orders the device choice
            // against global disable. Device failures must not turn a committed work into a failed Save.
            runCatching { onSyncActivation?.invoke(CalendarSyncRule(result.key, following, CalendarSyncMode.ON)) }
        }
        result
    }
    suspend fun delete(key: WorkOccurrenceKey, version: Long, scope: CalendarEditScope) =
        access { repository.delete(key, version, scope) }
    suspend fun cancelFollowing(key: WorkOccurrenceKey, version: Long) = access { repository.cancelFollowing(key, version) }
    suspend fun saveSettings(settings: CalendarSettings) = access {
        repository.saveSettings(settings)
        onCalendarSettingsSaved()
    }
    suspend fun saveType(type: CalendarWorkType) = access { repository.saveType(type) }
    suspend fun deleteType(code: String) = access { repository.deleteType(code) }

    private fun <T> observe(previous: T? = null, trigger: Flow<*> = changes, read: () -> T): Flow<CalendarRead<T>> {
        var last = previous
        return trigger.map {
            var result: CalendarRead<T> = CalendarRead.Unavailable(last.takeUnless { closed.value })
            for (attempt in 0..2) {
                if (closed.value) { result = CalendarRead.Unavailable(); break }
                try {
                    val value = access(read)
                    last = value
                    result = CalendarRead.Ready(value)
                    break
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    result = CalendarRead.Unavailable(last.takeUnless { closed.value })
                    if (attempt < 2 && !closed.value) delay(150L * (attempt + 1))
                }
            }
            result
        }
    }

    private suspend fun <T> access(block: () -> T): T = withContext(Dispatchers.Default) {
        admitted.withLock {
            check(!closed.value)
            val lease = physicalLease
            if (lease == null) block() else {
                var result: Result<T>? = null
                lease {
                    check(!closed.value)
                    result = runCatching(block)
                }
                checkNotNull(result).getOrThrow()
            }
        }
    }

    /** Android calls this with the exclusive physical restore gate held. */
    fun close() {
        closed.value = true
        scope.cancel()
        periods.value = emptyMap()
        upcomingCache.value = emptyMap()
        optionsCache.value = null
        changes.update { it + 1 }
    }

    suspend fun closeAndAwait() {
        close()
        admitted.withLock {
            periods.value = emptyMap()
            upcomingCache.value = emptyMap()
            optionsCache.value = null
        }
    }
}
