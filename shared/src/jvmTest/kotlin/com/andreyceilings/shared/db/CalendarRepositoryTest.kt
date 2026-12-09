package com.andreyceilings.shared.db

import app.cash.sqldelight.Query
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.andreyceilings.shared.calendar.*
import com.andreyceilings.shared.objects.ObjectsClientsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.withTimeout
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Instant

class CalendarRepositoryTest {
    private val today = LocalDate(2026, 11, 27)
    private val zone = TimeZone.UTC
    private val clock = object : Clock { override fun now() = Instant.parse("2026-11-27T08:00:00Z") }

    @Test fun overnightWorkPersistsAndConflictsOnNextDay() = fixture { _, calendar ->
        val schedule = WorkSchedule(WorkTimeMode.TIMED, zone, listOf(WorkDay(0, LocalTime(23, 0), LocalTime(1, 0))))
        val key = saved(calendar.save(CalendarSave(draft(timed = true).copy(schedule = schedule))))
        assertEquals(schedule, assertNotNull(calendar.exact(key)).draft.schedule)
        assertTrue(calendar.period(WorkDateRange(today.shift(1), today.shift(1)), zone).any { it.key == key })
        val overlapping = draft(timed = true).copy(date = today.shift(1), schedule =
            WorkSchedule(WorkTimeMode.TIMED, zone, listOf(WorkDay(0, LocalTime(0, 0), LocalTime(2, 0)))))
        assertIs<CalendarSaveResult.Conflicts>(calendar.save(CalendarSave(overlapping)))
    }

    @Test fun integrationObserverCanFinishWhenListenerRegistrationRacesSessionClose() = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver)
            val entered = CountDownLatch(1)
            val release = CountDownLatch(1)
            val guarded = object : SqlDriver by driver {
                override fun addListener(vararg queryKeys: String, listener: Query.Listener) {
                    if ("calendar_integration_settings" in queryKeys) {
                        // Model a listener waiting on Android's exclusive restore fence.
                        entered.countDown()
                        check(release.await(5, TimeUnit.SECONDS)) { "Listener was not released" }
                        error("Retired driver rejected listener registration")
                    }
                    driver.addListener(*queryKeys, listener = listener)
                }
            }
            val store = CalendarStore(PrototypeDatabase(guarded), clock)
            try {
                val collecting = async(Dispatchers.Default) { store.integrationChanges.toList() }
                try {
                    assertTrue(entered.await(5, TimeUnit.SECONDS), "Integration listener did not start")
                    store.close()
                } finally {
                    release.countDown()
                }
                withTimeout(5_000) { collecting.await() }
                // A late collector must complete without touching the old driver.
                assertEquals(emptyList<Unit>(), withTimeout(5_000) { store.integrationChanges.toList() })
            } finally {
                release.countDown()
                store.closeAndAwait()
            }
        }
        Unit
    }

    @Test fun exactMovedBeyondSearchHorizonAndStaleFormCannotReviveTombstone() = fixture { _, calendar ->
        val first = saved(calendar.save(CalendarSave(draft(recurrence = WorkRecurrence(today, WorkFrequency.WEEKLY)))))
        val second = WorkOccurrenceKey(first.rootUuid, today.shift(7))
        val work = assertNotNull(calendar.exact(second))
        val moved = today.shift(400)
        val command = CalendarSave(work.draft.copy(date = moved, title = "Moved work"), second, work.version)
        assertEquals(second, saved(calendar.save(command)))
        assertTrue(calendar.period(WorkDateRange(second.originalDate, second.originalDate), zone).isEmpty())
        assertEquals(second, calendar.period(WorkDateRange(moved, moved), zone).first { it.draft.title == "Moved work" }.key)
        assertEquals(second, calendar.search("moved").single().key)
        val current = assertNotNull(calendar.exact(second))
        assertTrue(calendar.delete(second, current.version, CalendarEditScope.OCCURRENCE))
        assertNull(calendar.exact(second))
        assertEquals(CalendarSaveResult.Stale, calendar.save(command))
    }

    @Test fun integrationWindowIncludesLeadDaysAndExactMovedExceptions() = fixture { db, calendar ->
        val start = today.shift(30)
        val first = saved(calendar.save(CalendarSave(draft(timed = true).copy(date = start,
            recurrence = WorkRecurrence(start, WorkFrequency.WEEKLY)))))
        val futureKey = WorkOccurrenceKey(first.rootUuid, start.shift(7))
        val occurrence = assertNotNull(calendar.exact(futureKey))
        val special = ReminderRule(ReminderDay.FIRST, 5, 0)
        saved(calendar.save(CalendarSave(occurrence.draft.copy(date = today.shift(10)), futureKey, occurrence.version,
            integration = CalendarWorkIntegration(ReminderMode.REPLACE, setOf(special)))))
        val standalone = saved(calendar.save(CalendarSave(draft().copy(date = today.shift(300)))))
        val store = CalendarStore(db, clock)
        try {
            val plan = runBlocking { store.integrationPlan(today, today.shift(7), zone, includeLead = true) }
            assertEquals(setOf(futureKey, standalone), plan.works.map { it.work.key }.toSet())
            val moved = plan.works.single { it.work.key == futureKey }
            assertFalse(moved.standalone)
            assertEquals(Instant.parse("2026-12-02T09:00:00Z"),
                calendarReminders(moved.work, plan.snapshot.rules(moved.work)).single().trigger)
            assertTrue(plan.works.single { it.work.key == standalone }.standalone)
        } finally {
            runBlocking { store.closeAndAwait() }
        }
    }

    @Test fun forwardSplitInheritsFieldsAndKeepsTerminalHistory() = fixture { _, calendar ->
        val rule = WorkRecurrence(today, WorkFrequency.DAILY, count = 5)
        val first = saved(calendar.save(CalendarSave(draft(recurrence = rule))))
        fun key(offset: Int) = WorkOccurrenceKey(first.rootUuid, today.shift(offset))
        val future = assertNotNull(calendar.exact(key(3)))
        saved(calendar.save(CalendarSave(future.draft.copy(notes = "personal"), future.key, future.version)))
        val past = assertNotNull(calendar.exact(key(1)))
        saved(calendar.save(CalendarSave(past.draft.copy(status = WorkStatus.COMPLETED), past.key, past.version)))
        val split = assertNotNull(calendar.exact(key(2)))
        saved(calendar.save(CalendarSave(split.draft.copy(title = "New series", recurrence = null),
            split.key, split.version, CalendarEditScope.THIS_AND_FOLLOWING)))
        assertEquals("Service visit", calendar.exact(first)?.draft?.title)
        assertEquals("Service visit", calendar.exact(past.key)?.draft?.title)
        assertEquals(WorkStatus.COMPLETED, calendar.exact(past.key)?.draft?.status)
        assertEquals("New series", calendar.exact(future.key)?.draft?.title)
        assertEquals("personal", calendar.exact(future.key)?.draft?.notes)
        assertNull(calendar.exact(key(5)))
    }

    @Test fun earlierSeriesMoveKeepsBothSlotsAndTheirExactRoutes() = fixture { _, calendar ->
        val first = saved(calendar.save(CalendarSave(draft(recurrence = WorkRecurrence(today, WorkFrequency.DAILY)))))
        val future = WorkOccurrenceKey(first.rootUuid, today.shift(2))
        val before = assertNotNull(calendar.exact(future))
        val move = CalendarSave(before.draft.copy(date = today, recurrence = null, title = "Shifted series"),
            future, before.version, CalendarEditScope.THIS_AND_FOLLOWING)
        assertEquals(future, saved(calendar.save(move)))
        val sameDay = calendar.period(WorkDateRange(today, today), zone)
        assertEquals(setOf(first, future), sameDay.map { it.key }.toSet())
        assertEquals("Service visit", calendar.exact(first)?.draft?.title)
        assertEquals("Shifted series", calendar.exact(future)?.draft?.title)
        assertEquals(today.shift(1), calendar.exact(WorkOccurrenceKey(first.rootUuid, today.shift(3)))?.draft?.date)
    }

    @Test fun incompatibleForwardRuleRetainsChangedWorkAndNeverRevivesATombstone() = fixture { _, calendar ->
        val first = saved(calendar.save(CalendarSave(draft(recurrence = WorkRecurrence(today, WorkFrequency.DAILY)))))
        fun key(offset: Int) = WorkOccurrenceKey(first.rootUuid, today.shift(offset))
        val original = assertNotNull(calendar.exact(key(3)))
        saved(calendar.save(CalendarSave(original.draft.copy(title = "Exception retained"), original.key, original.version)))
        val deleted = assertNotNull(calendar.exact(key(4)))
        assertTrue(calendar.delete(deleted.key, deleted.version, CalendarEditScope.OCCURRENCE))
        val changed = assertNotNull(calendar.exact(key(1)))
        val weekly = WorkRecurrence(changed.draft.date, WorkFrequency.WEEKLY)
        val result = assertIs<CalendarSaveResult.Saved>(calendar.save(CalendarSave(
            changed.draft.copy(recurrence = weekly), changed.key, changed.version, CalendarEditScope.THIS_AND_FOLLOWING)))
        assertEquals(1, result.detached)
        assertEquals("Exception retained", calendar.exact(original.key)?.draft?.title)
        assertNull(calendar.exact(original.key)?.draft?.recurrence)
        assertNull(calendar.exact(deleted.key))
        assertEquals(original.key, calendar.search("Exception retained").single().key)
    }

    @Test fun conflictsAreTimeBoundAndConfirmationRechecksFreshIntervals() = fixture { _, calendar ->
        val original = draft(timed = true)
        val key = saved(calendar.save(CalendarSave(original)))
        val command = CalendarSave(draft(timed = true).copy(title = "Another visit"))
        val first = assertIs<CalendarSaveResult.Conflicts>(calendar.save(command))
        assertEquals(1, first.confirmation.conflicts.size)
        val existing = assertNotNull(calendar.exact(key))
        val changed = original.copy(schedule = WorkSchedule(WorkTimeMode.TIMED, zone,
            listOf(WorkDay(0, LocalTime(9, 15), LocalTime(11, 0)))))
        saved(calendar.save(CalendarSave(changed, key, existing.version)))
        val refreshed = assertIs<CalendarSaveResult.Conflicts>(calendar.save(command, first.confirmation))
        assertNotEquals(first.confirmation, refreshed.confirmation)
        saved(calendar.save(command, refreshed.confirmation))
        val dateOnly = assertIs<CalendarSaveResult.Saved>(calendar.save(CalendarSave(draft())))
        assertNotNull(calendar.exact(dateOnly.key))
    }

    @Test fun conflictPreviewUsesRemappedPersonalHoursAfterForwardMove() = fixture { _, calendar ->
        val first = saved(calendar.save(CalendarSave(draft(timed = true,
            recurrence = WorkRecurrence(today, WorkFrequency.DAILY)))))
        val custom = assertNotNull(calendar.exact(WorkOccurrenceKey(first.rootUuid, today.shift(2))))
        val afternoon = WorkSchedule(WorkTimeMode.TIMED, zone, listOf(WorkDay(0, LocalTime(15, 0), LocalTime(16, 0))))
        saved(calendar.save(CalendarSave(custom.draft.copy(schedule = afternoon), custom.key, custom.version)))
        val other = saved(calendar.save(CalendarSave(draft(timed = true).copy(date = today.shift(3), schedule = afternoon))))
        val boundary = assertNotNull(calendar.exact(WorkOccurrenceKey(first.rootUuid, today.shift(1))))
        val shift = CalendarSave(boundary.draft.copy(date = today.shift(2), recurrence = null),
            boundary.key, boundary.version, CalendarEditScope.THIS_AND_FOLLOWING)
        val preview = assertNotNull(calendar.previewConflicts(shift))
        assertEquals(1, preview.count)
        val warning = assertIs<CalendarSaveResult.Conflicts>(calendar.save(shift))
        assertEquals(custom.key, warning.confirmation.conflicts.single().proposed)
        assertEquals(other, warning.confirmation.conflicts.single().other)
        saved(calendar.save(shift, warning.confirmation))
        assertEquals(today.shift(3), calendar.exact(custom.key)?.draft?.date)
    }

    @Test fun terminalSeriesContactsDoNotInheritPreviouslyAbsentLiveFields() = fixture { db, calendar ->
        val clients = ClientRepository(db)
        val projects = ProjectRepository(db)
        val projectId = projects.createReturningId(null, "Original site", createdAt = 1)
        val projectUuid = assertNotNull(projects.find(projectId)).uuid
        val first = saved(calendar.save(CalendarSave(draft(recurrence = WorkRecurrence(today, WorkFrequency.DAILY))
            .copy(projectUuid = projectUuid))))
        fun occurrence(offset: Int) = assertNotNull(calendar.exact(WorkOccurrenceKey(first.rootUuid, today.shift(offset))))
        val completed = occurrence(0)
        saved(calendar.save(CalendarSave(completed.draft.copy(status = WorkStatus.COMPLETED), completed.key, completed.version)))
        val cancelled = occurrence(1)
        saved(calendar.save(CalendarSave(cancelled.draft.copy(status = WorkStatus.CANCELLED), cancelled.key, cancelled.version)))
        val clientId = clients.createReturningId("New client", phone = "555", email = "new@example.com", createdAt = 2)
        projects.update(projectId, clientId, "Renamed site", "New address", "measurement", "", 3)
        for (history in listOf(occurrence(0), occurrence(1))) {
            assertEquals("Original site", history.projectLabel)
            assertNull(history.contact.name)
            assertNull(history.contact.phone)
            assertNull(history.contact.email)
            assertEquals("", history.contact.address)
        }
        assertEquals("555", occurrence(2).contact.phone)
        assertEquals("New address", occurrence(2).contact.address)
        val historical = calendar.period(WorkDateRange(today, today.shift(2)), zone)
        assertNull(historical.single { it.key == completed.key }.contact.phone)
        assertNull(historical.single { it.key == cancelled.key }.contact.phone)
    }

    @Test fun forwardEditChecksPersistedExceptionBeyondOrdinaryConflictHorizon() = fixture { _, calendar ->
        fun schedule(start: Int, end: Int) = WorkSchedule(WorkTimeMode.TIMED, zone,
            listOf(WorkDay(0, LocalTime(start, 0), LocalTime(end, 0))))
        val first = saved(calendar.save(CalendarSave(draft(timed = true, recurrence = WorkRecurrence(today, WorkFrequency.DAILY)))))
        val personal = assertNotNull(calendar.exact(WorkOccurrenceKey(first.rootUuid, today.shift(120))))
        val movedDate = today.shift(150)
        saved(calendar.save(CalendarSave(personal.draft.copy(date = movedDate, schedule = schedule(15, 16)),
            personal.key, personal.version)))
        val other = saved(calendar.save(CalendarSave(draft(timed = true).copy(date = movedDate, schedule = schedule(16, 17)))))
        val boundary = assertNotNull(calendar.exact(WorkOccurrenceKey(first.rootUuid, today.shift(1))))
        val command = CalendarSave(boundary.draft.copy(schedule = schedule(9, 11), recurrence = null),
            boundary.key, boundary.version, CalendarEditScope.THIS_AND_FOLLOWING)
        val preview = assertNotNull(calendar.previewConflicts(command))
        assertEquals(1, preview.count)
        assertEquals(today.shift(90), preview.checkedThrough)
        val warning = assertIs<CalendarSaveResult.Conflicts>(calendar.save(command))
        assertEquals(personal.key, warning.confirmation.conflicts.single().proposed)
        assertEquals(other, warning.confirmation.conflicts.single().other)
        assertEquals(schedule(15, 16), calendar.exact(personal.key)?.draft?.schedule)
        saved(calendar.save(command, warning.confirmation))
        assertEquals(movedDate, calendar.exact(personal.key)?.draft?.date)
        assertEquals(schedule(15, 17), calendar.exact(personal.key)?.draft?.schedule)
    }

    @Test fun linkedDeletionNeedsFreshConfirmationAndKeepsHistory() = fixture { db, calendar ->
        val client = ClientRepository(db)
        val clientId = client.createReturningId("Client contact", phone = "555", createdAt = 12)
        val clientUuid = assertNotNull(client.find(clientId)).uuid
        val projects = ProjectRepository(db)
        val projectId = projects.createReturningId(null, "Site", "Site address", createdAt = 13)
        val projectUuid = assertNotNull(projects.find(projectId)).uuid
        val measurements = MeasurementRepository(db)
        val ceilingId = measurements.createReturningId(projectId, "Ceiling", createdAt = 14)
        val ceilingUuid = assertNotNull(measurements.find(ceilingId)).uuid
        val standalone = saved(calendar.save(CalendarSave(draft().copy(clientUuid = clientUuid))))
        val installation = saved(calendar.save(CalendarSave(draft(recurrence = WorkRecurrence(today, WorkFrequency.DAILY))
            .copy(projectUuid = projectUuid, typeCode = "INSTALL", ceilings = listOf(WorkCeiling(ceilingUuid, "")), explicitCeilings = true))))
        val objects = ObjectsClientsStore(db) { clock.now().toEpochMilliseconds() }
        assertFailsWith<IllegalStateException> { objects.deleteProject(projectId) }
        val ceiling = assertFailsWith<CalendarDeletionConfirmationRequired> { measurements.delete(ceilingId) }.impact
        val beforeRemoval = assertNotNull(calendar.exact(installation))
        saved(calendar.save(CalendarSave(beforeRemoval.draft.copy(title = "Updated installation"), installation, beforeRemoval.version)))
        val refreshed = assertFailsWith<CalendarDeletionConfirmationRequired> { measurements.delete(ceilingId, ceiling) }.impact
        assertNotEquals(ceiling, refreshed)
        assertNotNull(measurements.find(ceilingId))
        measurements.delete(ceilingId, refreshed)
        val linked = assertNotNull(calendar.exact(installation))
        assertTrue(linked.draft.ceilings.single().removed)
        assertTrue(linked.draft.explicitCeilings)
        val removeClient = assertFailsWith<CalendarDeletionConfirmationRequired> { client.delete(clientId) }.impact
        client.delete(clientId, removeClient)
        assertEquals("555", calendar.exact(standalone)?.contact?.phone)
        assertEquals(clientUuid, calendar.exact(standalone)?.draft?.clientUuid)
        val removeProject = assertFailsWith<CalendarDeletionConfirmationRequired> { objects.deleteProject(projectId) }.impact
        objects.deleteProject(projectId, removeProject)
        val cancelled = assertNotNull(calendar.exact(installation))
        assertEquals("Site", cancelled.projectLabel)
        assertEquals(WorkStatus.CANCELLED, cancelled.draft.status)
        assertNull(calendar.exact(WorkOccurrenceKey(installation.rootUuid, today.shift(20))))
    }

    @Test fun confirmingAnExactCompletedInstallationUpdatesOnlyProjectWorkStage() = fixture { db, calendar ->
        val projects = ProjectRepository(db, clock)
        val projectId = projects.createReturningId(null, "Install location", createdAt = 33)
        projects.updatePaymentStatus(projectId, "partial", updatedAt = 34)
        val uuid = assertNotNull(projects.find(projectId)).uuid
        val command = CalendarSave(draft().copy(projectUuid = uuid, typeCode = "INSTALL"))
        val key = saved(calendar.save(command))
        val objects = ObjectsClientsStore(db) { clock.now().toEpochMilliseconds() }
        runBlocking {
            assertFalse(objects.completeCalendarProject(uuid, key))
            val fresh = assertNotNull(calendar.exact(key))
            val result = assertIs<CalendarSaveResult.Saved>(calendar.save(CalendarSave(
                fresh.draft.copy(status = WorkStatus.COMPLETED), key, fresh.version)))
            assertTrue(result.installationCompleted)
            assertEquals("measurement", projects.find(projectId)?.status)
            assertTrue(objects.completeCalendarProject(uuid, key))
            assertEquals("completed", projects.find(projectId)?.status)
            assertEquals("partial", projects.find(projectId)?.paymentStatus)
        }
    }

    @Test fun pastSeriesBoundaryCannotRewriteOtherPastOccurrences() = fixture { _, calendar ->
        val start = today.shift(-4)
        val first = saved(calendar.save(CalendarSave(draft(recurrence = WorkRecurrence(start, WorkFrequency.DAILY)).copy(date = start))))
        val source = assertNotNull(calendar.exact(first))
        val following = CalendarSave(source.draft.copy(title = "Changed past", recurrence = null),
            source.key, source.version, CalendarEditScope.THIS_AND_FOLLOWING)
        assertNull(calendar.previewConflicts(following))
        assertFailsWith<IllegalArgumentException> { calendar.save(following) }
        assertFalse(calendar.cancelFollowing(source.key, source.version))
        assertFalse(calendar.delete(source.key, source.version, CalendarEditScope.THIS_AND_FOLLOWING))
        saved(calendar.save(following.copy(scope = CalendarEditScope.OCCURRENCE)))
        assertEquals("Changed past", calendar.exact(first)?.draft?.title)
        assertEquals("Service visit", calendar.exact(WorkOccurrenceKey(first.rootUuid, start.shift(1)))?.draft?.title)
        assertEquals("Service visit", calendar.exact(WorkOccurrenceKey(first.rootUuid, today))?.draft?.title)
    }

    @Test fun forwardEditsInheritDurationAndPreserveExplicitStartEvenAfterCoincidence() = fixture { _, calendar ->
        fun schedule(start: Int, end: Int) = WorkSchedule(WorkTimeMode.TIMED, zone,
            listOf(WorkDay(0, LocalTime(start, 0), LocalTime(end, 0))))
        val first = saved(calendar.save(CalendarSave(draft(timed = true, recurrence = WorkRecurrence(today, WorkFrequency.DAILY)))))
        fun occurrence(offset: Int) = assertNotNull(calendar.exact(WorkOccurrenceKey(first.rootUuid, today.shift(offset))))
        val personal = occurrence(5)
        saved(calendar.save(CalendarSave(personal.draft.copy(schedule = schedule(15, 16)), personal.key, personal.version)))
        fun change(offset: Int, schedule: WorkSchedule) {
            val boundary = occurrence(offset)
            saved(calendar.save(CalendarSave(boundary.draft.copy(schedule = schedule, recurrence = null),
                boundary.key, boundary.version, CalendarEditScope.THIS_AND_FOLLOWING)))
        }
        change(1, schedule(9, 11))
        assertEquals(schedule(15, 17), occurrence(5).draft.schedule)
        change(2, schedule(15, 17))
        assertEquals(schedule(15, 17), occurrence(5).draft.schedule)
        change(3, schedule(12, 15))
        assertEquals(schedule(15, 18), occurrence(5).draft.schedule)
    }

    @Test fun forwardEditsInheritStartWhenOnlyDurationWasOverridden() = fixture { _, calendar ->
        fun schedule(start: Int, end: Int) = WorkSchedule(WorkTimeMode.TIMED, zone,
            listOf(WorkDay(0, LocalTime(start, 0), LocalTime(end, 0))))
        val first = saved(calendar.save(CalendarSave(draft(timed = true, recurrence = WorkRecurrence(today, WorkFrequency.DAILY)))))
        val key = WorkOccurrenceKey(first.rootUuid, today.shift(3))
        val personal = assertNotNull(calendar.exact(key))
        saved(calendar.save(CalendarSave(personal.draft.copy(schedule = schedule(9, 12)), key, personal.version)))
        val boundary = assertNotNull(calendar.exact(WorkOccurrenceKey(first.rootUuid, today.shift(1))))
        saved(calendar.save(CalendarSave(boundary.draft.copy(schedule = schedule(10, 11), recurrence = null),
            boundary.key, boundary.version, CalendarEditScope.THIS_AND_FOLLOWING)))
        assertEquals(schedule(10, 13), calendar.exact(key)?.draft?.schedule)
    }

    @Test fun multidayExceptionOnlyOverridesTheIndividuallyEditedDay() = fixture { _, calendar ->
        fun schedule(firstStart: Int, firstEnd: Int, secondStart: Int, secondEnd: Int) =
            WorkSchedule(WorkTimeMode.TIMED, zone, listOf(
                WorkDay(0, LocalTime(firstStart, 0), LocalTime(firstEnd, 0)),
                WorkDay(1, LocalTime(secondStart, 0), LocalTime(secondEnd, 0))))
        val first = saved(calendar.save(CalendarSave(draft(recurrence = WorkRecurrence(today, WorkFrequency.WEEKLY))
            .copy(schedule = schedule(9, 10, 11, 12)))))
        val key = WorkOccurrenceKey(first.rootUuid, today.shift(14))
        val personal = assertNotNull(calendar.exact(key))
        saved(calendar.save(CalendarSave(personal.draft.copy(schedule = schedule(15, 16, 11, 12)), key, personal.version)))
        val boundary = assertNotNull(calendar.exact(WorkOccurrenceKey(first.rootUuid, today.shift(7))))
        saved(calendar.save(CalendarSave(boundary.draft.copy(schedule = schedule(9, 11, 12, 14), recurrence = null),
            boundary.key, boundary.version, CalendarEditScope.THIS_AND_FOLLOWING)))
        assertEquals(schedule(15, 17, 12, 14), calendar.exact(key)?.draft?.schedule)
    }

    @Test fun deletingSeriesProjectDoesNotCancelRelinkedOccurrence() = fixture { db, calendar ->
        val projects = ProjectRepository(db, clock)
        val a = projects.createReturningId(null, "Project A", "Address A", createdAt = 12)
        val b = projects.createReturningId(null, "Project B", "Address B", createdAt = 13)
        val aUuid = assertNotNull(projects.find(a)).uuid
        val bUuid = assertNotNull(projects.find(b)).uuid
        val first = saved(calendar.save(CalendarSave(draft(recurrence = WorkRecurrence(today, WorkFrequency.DAILY))
            .copy(projectUuid = aUuid, typeCode = "INSTALL"))))
        val key = WorkOccurrenceKey(first.rootUuid, today.shift(40))
        val personal = assertNotNull(calendar.exact(key))
        saved(calendar.save(CalendarSave(personal.draft.copy(projectUuid = bUuid), key, personal.version)))
        assertEquals(key, calendar.upcoming(today, bUuid, 1).single().key)
        projects.delete(a, assertNotNull(calendar.projectDeletionImpact(aUuid)))
        val retained = assertNotNull(calendar.exact(key))
        assertEquals(bUuid, retained.draft.projectUuid)
        assertEquals("Address B", retained.contact.address)
        assertEquals(WorkStatus.PLANNED, retained.draft.status)
        assertNull(retained.draft.recurrence)
        assertEquals(key, calendar.upcoming(today, bUuid, 1).single().key)
        assertEquals(WorkStatus.CANCELLED, calendar.exact(first)?.draft?.status)
        assertNull(calendar.exact(WorkOccurrenceKey(first.rootUuid, today.shift(41))))
    }

    @Test fun expiredFiniteInstallationDoesNotSuppressScheduleAction() = fixture { db, calendar ->
        val projects = ProjectRepository(db, clock)
        val id = projects.createReturningId(null, "Site", createdAt = 12)
        val uuid = assertNotNull(projects.find(id)).uuid
        val start = today.shift(-7)
        saved(calendar.save(CalendarSave(draft(recurrence = WorkRecurrence(start, WorkFrequency.DAILY, count = 2))
            .copy(date = start, typeCode = "INSTALL", projectUuid = uuid))))
        assertFalse(calendar.hasActiveInstallation(uuid))
        val future = saved(calendar.save(CalendarSave(draft().copy(date = today.shift(2), typeCode = "INSTALL", projectUuid = uuid))))
        assertTrue(calendar.hasActiveInstallation(uuid))
        val work = assertNotNull(calendar.exact(future))
        saved(calendar.save(CalendarSave(work.draft.copy(status = WorkStatus.COMPLETED), future, work.version)))
        assertFalse(calendar.hasActiveInstallation(uuid))
    }

    @Test fun dashboardUpcomingKeepsOverlappingWorksAndFutureQueueSeparately() = fixture { _, calendar ->
        val active = (0..13).map { minute ->
            val command = CalendarSave(draft(timed = true).copy(title = "Active $minute",
                schedule = WorkSchedule(WorkTimeMode.TIMED, zone,
                    listOf(WorkDay(0, LocalTime(7, minute), LocalTime(9, 0))))))
            val result = calendar.save(command)
            if (result is CalendarSaveResult.Conflicts) saved(calendar.save(command, result.confirmation))
            else saved(result)
        }
        val future = saved(calendar.save(CalendarSave(draft(timed = true))))
        val dashboard = calendar.upcoming(today, null, 1, includeOngoing = true)
        assertEquals(active + future, dashboard.map { it.key })
        assertEquals(active.first(), calendar.upcoming(today, null, 1).single().key)
        val newest = dashboard.first { it.key == active.last() }
        assertEquals(Instant.parse("2026-11-27T09:00:00Z"), newest.nextDashboardBoundary(clock.now()))
        assertEquals(Instant.parse("2026-11-27T09:00:00Z"),
            dashboard.last().nextDashboardBoundary(clock.now()))
    }

    @Test fun upcomingOrdersByNextWorkingDayBeforeApplyingLimit() = fixture { _, calendar ->
        val multiday = saved(calendar.save(CalendarSave(draft().copy(date = today.shift(-2),
            schedule = WorkSchedule(WorkTimeMode.DATE_ONLY, zone, listOf(WorkDay(0), WorkDay(4)))))))
        val nearer = saved(calendar.save(CalendarSave(draft().copy(date = today.shift(1)))))
        assertEquals(nearer, calendar.upcoming(today, null, 1).single().key)
        assertEquals(listOf(nearer, multiday), calendar.upcoming(today, null, 2).map { it.key })
    }

    @Test fun obsoleteCalendarPrefetchIsCancelledBeforeReadingNeighbours() = fixture { db, _ ->
        runBlocking {
            val store = CalendarStore(db, clock)
            val previous = WorkDateRange(today.shift(-7), today.shift(-1))
            val next = WorkDateRange(today.shift(1), today.shift(7))
            try {
                val obsolete = async(start = CoroutineStart.UNDISPATCHED) {
                    store.prefetchAdjacent(previous, next, zone)
                }
                obsolete.cancelAndJoin()
                assertNull(store.cached(previous, zone))
                assertNull(store.cached(next, zone))
                val current = WorkDateRange(today.shift(8), today.shift(14))
                withTimeout(5_000) { store.prefetchAdjacent(next, current, zone) }
                assertNull(store.cached(previous, zone))
                assertNotNull(store.cached(next, zone))
                assertNotNull(store.cached(current, zone))
            } finally { store.closeAndAwait() }
            assertNull(store.cached(next, zone))
        }
    }

    @Test fun sessionCacheClearsWhenClosedAndFindsDistantWork() = fixture { db, calendar ->
        val future = today.shift(620)
        val key = saved(calendar.save(CalendarSave(draft().copy(date = future))))
        assertEquals(key, calendar.upcoming(today, null, 4).single().key)
        runBlocking {
            val store = CalendarStore(db, clock)
            val range = WorkDateRange(future, future)
            assertEquals(key, assertIs<CalendarRead.Ready<List<CalendarWork>>>(store.period(range, zone).first()).value.single().key)
            assertNotNull(store.cached(range, zone))
            assertEquals(key, assertIs<CalendarRead.Ready<List<CalendarWork>>>(store.upcoming(today).first()).value.single().key)
            assertEquals(key, store.cachedUpcoming(today)?.single()?.key)
            assertIs<CalendarRead.Ready<CalendarFormOptions>>(store.options().first())
            assertNotNull(store.cachedOptions())
            store.closeAndAwait()
            assertNull(store.cached(range, zone))
            assertNull(store.cachedUpcoming(today))
            assertNull(store.cachedOptions())
            assertNull(assertIs<CalendarRead.Unavailable<List<CalendarWork>>>(store.period(range, zone).first()).previous)
        }
    }

    @Test fun calendarCreatesRealRegistryRecordsAndResolvesExactLinks() = fixture { db, _ ->
        runBlocking {
            val registry = ObjectsClientsStore(db) { clock.now().toEpochMilliseconds() }
            val store = registry.calendar
            try {
                val client = store.createClient(registry, com.andreyceilings.shared.objects.ClientDraft("New client", "123456"))
                val clientTarget = assertNotNull(store.clientTarget(null, client.uuid))
                val project = store.createProject(registry, com.andreyceilings.shared.objects.ProjectDraft("New site", clientTarget.id))
                assertEquals(client.uuid, project.clientUuid)
                val projectTarget = assertNotNull(store.projectTarget(project.uuid))
                assertEquals(project.uuid, registry.calendarProjectUuid(projectTarget.id))
                assertEquals(clientTarget, store.clientTarget(project.uuid, null))
                val options = assertIs<CalendarRead.Ready<CalendarFormOptions>>(store.options().first()).value
                assertTrue(options.projects.any { it.uuid == project.uuid && it.clientUuid == client.uuid })
                assertTrue(options.clients.any { it.uuid == client.uuid })
                val key = saved(store.save(CalendarSave(draft().copy(projectUuid = project.uuid, typeCode = "INSTALL"))))
                val work = assertNotNull(store.exact(key))
                assertEquals("New client", work.contact.name)
                assertNull(work.draft.clientUuid)
                val other = store.createClient(registry, com.andreyceilings.shared.objects.ClientDraft("Other client", "654321"))
                saved(store.save(CalendarSave(work.draft.copy(clientUuid = other.uuid), key, work.version)))
                assertEquals("Other client", store.exact(key)?.contact?.name)
                assertEquals(clientTarget, store.clientTarget(project.uuid, null))
            } finally { store.closeAndAwait(); registry.closeAndAwaitProjectReads() }
        }
    }

    @Test fun archivedCustomTypeRetainsHistoryAndRejectsNewAssignments() = fixture { _, calendar ->
        val type = CalendarWorkType("custom-test", "Custom work", 0x123456, "other", 45, false)
        calendar.saveType(type)
        val key = saved(calendar.save(CalendarSave(draft().copy(typeCode = type.code))))
        calendar.saveType(type.copy(archived = true))
        assertTrue(calendar.types().single { it.code == type.code }.archived)
        val historical = assertNotNull(calendar.exact(key))
        assertEquals(type.code, historical.draft.typeCode)
        assertFailsWith<IllegalArgumentException> { calendar.save(CalendarSave(draft().copy(typeCode = type.code))) }
        saved(calendar.save(CalendarSave(historical.draft.copy(notes = "Updated"), key, historical.version)))
        calendar.saveType(type.copy(archived = false))
        assertFalse(calendar.types().single { it.code == type.code }.archived)
        saved(calendar.save(CalendarSave(draft().copy(typeCode = type.code, date = today.shift(1)))))
    }

    @Test fun deleteCustomTypeRemovesUnusedAndHidesReferencedTypes() = fixture { db, calendar ->
        val free = CalendarWorkType("free-test", "Unused", 0x123456, "other", 45, false)
        val used = free.copy(code = "used-test", label = "Used")
        calendar.saveType(free)
        calendar.saveType(used)
        val integrations = CalendarIntegrationRepository(db)
        val defaults = CalendarTypeIntegration(setOf(ReminderRule(ReminderDay.FIRST, 0, 15)))
        integrations.saveType(free.code, defaults)
        integrations.saveType(used.code, defaults)
        assertFalse(calendar.deleteType("MEASURE"))
        assertTrue(calendar.deleteType(free.code))
        assertFalse(calendar.types().any { it.code == free.code })
        assertFalse(integrations.snapshot().types.containsKey(free.code))
        assertFalse(calendar.deleteType(free.code))

        val key = saved(calendar.save(CalendarSave(draft(recurrence = WorkRecurrence(today, WorkFrequency.WEEKLY)).copy(typeCode = used.code))))
        val deletedOnly = free.copy(code = "deleted-only", label = "Deleted work")
        calendar.saveType(deletedOnly)
        val deletedKey = saved(calendar.save(CalendarSave(draft().copy(typeCode = deletedOnly.code))))
        val deletedWork = assertNotNull(calendar.exact(deletedKey))
        assertTrue(calendar.delete(deletedKey, deletedWork.version, CalendarEditScope.OCCURRENCE))
        assertTrue(calendar.deleteType(deletedOnly.code))
        assertEquals(deletedOnly.copy(archived = true), calendar.types().single { it.code == deletedOnly.code })
        assertNull(calendar.exact(deletedKey))

        assertTrue(calendar.deleteType(used.code))
        assertEquals(used.copy(archived = true), calendar.types().single { it.code == used.code })
        assertEquals(defaults, integrations.snapshot().types[used.code])
        assertEquals(used.code, calendar.exact(key)?.draft?.typeCode)
        assertEquals(used.code, calendar.exact(WorkOccurrenceKey(key.rootUuid, today.shift(7)))?.draft?.typeCode)
        assertFailsWith<IllegalArgumentException> {
            calendar.save(CalendarSave(draft().copy(typeCode = used.code, date = today.shift(2))))
        }
        val work = assertNotNull(calendar.exact(key))
        assertTrue(calendar.delete(key, work.version, CalendarEditScope.OCCURRENCE))
        assertTrue(calendar.deleteType(used.code))
        assertEquals(defaults, integrations.snapshot().types[used.code])

    }

    private fun fixture(assertions: (PrototypeDatabase, CalendarRepository) -> Unit) {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            driver.execute(null, "PRAGMA foreign_keys = ON", 0)
            PriceCatalogSchema.create(driver)
            val db = PrototypeDatabase(driver)
            assertions(db, CalendarRepository(db, clock) { zone })
        }
    }

    private fun draft(timed: Boolean = false, recurrence: WorkRecurrence? = null) = CalendarWorkDraft(
        today,
        if (timed) WorkSchedule(WorkTimeMode.TIMED, zone, listOf(WorkDay(0, LocalTime(9, 0), LocalTime(10, 0))))
        else WorkSchedule(WorkTimeMode.DATE_ONLY, zone, listOf(WorkDay(0))),
        "Service visit", "MEASURE", recurrence = recurrence
    )

    private fun saved(result: CalendarSaveResult) = assertIs<CalendarSaveResult.Saved>(result).key
}
