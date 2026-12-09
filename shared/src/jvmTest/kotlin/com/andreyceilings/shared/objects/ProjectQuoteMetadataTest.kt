package com.andreyceilings.shared.objects

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.andreyceilings.shared.db.FrozenIndividualEstimateProof
import com.andreyceilings.shared.db.FrozenRevisionProof
import com.andreyceilings.shared.db.MeasurementPricingFixture
import com.andreyceilings.shared.db.MeasurementRepository
import com.andreyceilings.shared.estimate.FrozenEstimateIntegrityViolation
import com.andreyceilings.shared.db.ProjectRepository
import com.andreyceilings.shared.db.PrototypeDatabase
import com.andreyceilings.shared.estimate.EstimateWorkflowStatus
import com.andreyceilings.shared.estimate.ImmutableEstimateRepository
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import com.andreyceilings.shared.measurement.CeilingHasApprovedQuote
import com.andreyceilings.shared.measurement.MeasurementsStore
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProjectQuoteMetadataTest {
    @Test
    fun projectInstallationPresentationUsesVerifiedExactProjectAndRetiresWithSession(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PrototypeDatabase.Schema.create(driver)
            val db = PrototypeDatabase(driver)
            // Generated schema alone omits the standard calendar seed rows.
            // Match the production calendar initialization without seeding
            // unrelated catalog entries used by MeasurementPricingFixture.
            db.workCalendarQueries.seedCalendarTypes()
            db.workCalendarQueries.seedCalendarSettings()
            var instant = kotlin.time.Instant.parse("2026-12-08T08:00:00Z")
            val clock = object : kotlin.time.Clock { override fun now(): kotlin.time.Instant = instant }
            val store = ObjectsClientsStore(db) { instant.toEpochMilliseconds() }
            try {
                val fixture = MeasurementPricingFixture.seed(db)
                val other = MeasurementPricingFixture.seed(db)
                val project = assertNotNull(ProjectRepository(db).find(fixture.projectId))
                assertNull(store.cachedProjectCalendarPresentation(fixture.projectId))
                val initial = assertNotNull(store.observeProjectCalendarPresentation(fixture.projectId).first())
                assertEquals(false, initial.showSchedule)
                assertFalse(store.canScheduleProjectInstallation(fixture.projectId, project.uuid))
                assertEquals(initial, store.cachedProjectCalendarPresentation(fixture.projectId))
                assertNull(store.cachedProjectCalendarPresentation(other.projectId))

                val repo = ImmutableEstimateRepository(db)
                val saved = repo.saveIndividual(FrozenIndividualEstimateProof.command(db, fixture), 2026, 600)
                assertTrue(repo.setWorkflowStatus(saved.initialRevisionUuid, 1, EstimateWorkflowStatus.APPROVED, 601))
                val approved = assertNotNull(store.observeProjectCalendarPresentation(fixture.projectId).first())
                assertEquals(true, approved.showSchedule)
                assertTrue(store.canScheduleProjectInstallation(fixture.projectId, project.uuid))
                assertFalse(store.canScheduleProjectInstallation(other.projectId, project.uuid))
                assertFalse(approved.currentAt(approved.validUntil, approved.systemZone))

                // An unreadable approved revision is not a verified absence of approval.
                driver.execute(null, "UPDATE estimate_v1_frozen SET subtotalCents = subtotalCents + 1, totalCents = totalCents + 1 WHERE revisionUuid = ?", 1) {
                    bindString(0, saved.initialRevisionUuid)
                }
                val damaged = assertNotNull(store.observeProjectCalendarPresentation(fixture.projectId).first())
                assertNull(damaged.showSchedule)
                assertTrue(damaged.summary.approvedUnavailable)
                assertNull(store.cachedProjectCalendarPresentation(fixture.projectId))
                assertFalse(store.canScheduleProjectInstallation(fixture.projectId, project.uuid))
                driver.execute(null, "UPDATE estimate_v1_frozen SET subtotalCents = subtotalCents - 1, totalCents = totalCents - 1 WHERE revisionUuid = ?", 1) {
                    bindString(0, saved.initialRevisionUuid)
                }

                val calendar = com.andreyceilings.shared.calendar.CalendarRepository(db, clock)
                val date = kotlinx.datetime.LocalDate(2026, 12, 9)
                val installation = com.andreyceilings.shared.calendar.CalendarWorkDraft(
                    date, com.andreyceilings.shared.calendar.WorkSchedule(
                        com.andreyceilings.shared.calendar.WorkTimeMode.DATE_ONLY,
                        kotlinx.datetime.TimeZone.UTC,
                        listOf(com.andreyceilings.shared.calendar.WorkDay(0))),
                    "Install", "INSTALL", projectUuid = project.uuid)
                val result = calendar.save(com.andreyceilings.shared.calendar.CalendarSave(installation))
                assertTrue(result is com.andreyceilings.shared.calendar.CalendarSaveResult.Saved)
                assertFalse(store.canScheduleProjectInstallation(fixture.projectId, project.uuid))
                assertEquals(false, store.observeProjectCalendarPresentation(fixture.projectId).first()?.showSchedule)
                instant = kotlin.time.Instant.parse("2026-12-11T08:00:00Z")
                assertNull(store.cachedProjectCalendarPresentation(fixture.projectId))
                assertEquals(true, store.observeProjectCalendarPresentation(fixture.projectId).first()?.showSchedule)
                assertTrue(store.canScheduleProjectInstallation(fixture.projectId, project.uuid))
                store.closeAndAwaitProjectReads()
                assertNull(store.cachedProjectCalendarPresentation(fixture.projectId))
                assertNull(store.observeProjectCalendarPresentation(fixture.projectId).first())
                assertFalse(store.canScheduleProjectInstallation(fixture.projectId, project.uuid))
            } finally {
                store.closeAndAwaitProjectReads()
            }
        }
    }


    @Test
    fun verifiedProjectFinanceRefreshesAndScopesCorruptionWithoutAStartupAudit() = runBlocking {
        // File-backed JDBC gives the reactive collector and writer independent
        // connections. The in-memory driver shares one transaction across threads.
        val directory = Files.createTempDirectory("verified-finance-")
        try {
            JdbcSqliteDriver("jdbc:sqlite:${directory.resolve("finance.db")}").use { driver ->
                PrototypeDatabase.Schema.create(driver)
                val db = PrototypeDatabase(driver)
                val store = ObjectsClientsStore(db) { 700 }
                val fixture = MeasurementPricingFixture.seed(db)
                val other = MeasurementPricingFixture.seed(db)
                val ceiling = assertNotNull(MeasurementRepository(db).findByUuid(fixture.measurementUuid)).id
                val repo = ImmutableEstimateRepository(db)
                val updates = Channel<ProjectQuoteSummary?>(Channel.UNLIMITED)
                val collector = launch { store.observeProjectQuoteSummary(fixture.projectId).collect { updates.send(it) } }
                suspend fun next() = assertNotNull(withTimeout(5_000) { updates.receive() })
                try {
                    assertTrue(next().ceilings.isEmpty())
                    val first = repo.saveIndividual(FrozenIndividualEstimateProof.command(db, fixture), 2026, 600)
                    val original = assertNotNull(repo.exactIndividual(first.seriesUuid, first.initialRevisionUuid))
                    assertEquals(CeilingQuoteSummary(original.frozen.amounts.finalCents, EstimateWorkflowStatus.DRAFT),
                        next().ceilings[ceiling])
                    assertTrue(repo.setWorkflowStatus(first.initialRevisionUuid, 1, EstimateWorkflowStatus.APPROVED, 601))
                    assertEquals("APPROVED", db.revisionWorkflowQueries.selectActiveQuoteWorkflow(first.initialRevisionUuid).executeAsOne().status)
                    assertEquals(original.frozen.amounts.finalCents, store.observeProjectQuoteSummary(fixture.projectId).first()?.approvedCents)
                    assertEquals(original.frozen.amounts.finalCents, next().approvedCents)

                    val otherSaved = repo.saveIndividual(FrozenIndividualEstimateProof.command(db, other), 2026, 602)
                    assertTrue(repo.setWorkflowStatus(otherSaved.initialRevisionUuid, 1, EstimateWorkflowStatus.APPROVED, 603))
                    val otherAmount = assertNotNull(repo.exactIndividual(otherSaved.seriesUuid, otherSaved.initialRevisionUuid))
                        .frozen.amounts.finalCents

                    // A normalized amount remains structurally valid, but no longer matches the frozen payload.
                    driver.execute(null, "UPDATE estimate_v1_frozen SET subtotalCents = subtotalCents + 1, totalCents = totalCents + 1 WHERE revisionUuid = ?", 1) {
                        bindString(0, first.initialRevisionUuid)
                    }
                    driver.notifyListeners("estimate_v1_frozen")
                    val damaged = next()
                    assertNull(damaged.approvedCents)
                    assertTrue(damaged.approvedUnavailable)
                    assertEquals(setOf(ceiling), damaged.unavailableCeilings)
                    assertNull(store.uiDashboardFinance().first())
                    assertEquals(otherAmount, store.observeProjectQuoteSummary(other.projectId).first()?.approvedCents)
                    assertFailsWith<FrozenEstimateIntegrityViolation> {
                        repo.setWorkflowStatus(first.initialRevisionUuid, 2, EstimateWorkflowStatus.SENT, 604)
                    }
                    assertEquals("APPROVED", db.revisionWorkflowQueries.selectActiveQuoteWorkflow(first.initialRevisionUuid)
                        .executeAsOne().status)
                    assertNull(store.observeRegistryQuotes().first()!!.single { it.id == first.seriesUuid }.versions.single().amount)

                    driver.execute(null, "UPDATE estimate_v1_frozen SET subtotalCents = subtotalCents - 1, totalCents = totalCents - 1 WHERE revisionUuid = ?", 1) {
                        bindString(0, first.initialRevisionUuid)
                    }
                    driver.notifyListeners("estimate_v1_frozen")
                    assertEquals(original.frozen.amounts.finalCents, next().approvedCents)
                    assertTrue(repo.setWorkflowStatus(first.initialRevisionUuid, 2, EstimateWorkflowStatus.SENT, 605))
                    assertNull(next().approvedCents)

                    val second = repo.appendIndividual(FrozenRevisionProof.request(db, fixture, first.seriesUuid), 606)
                    assertEquals(EstimateWorkflowStatus.DRAFT, next().ceilings[ceiling]?.status)
                    assertTrue(repo.deleteIndividualRevision(second.seriesUuid, second.initialRevisionUuid, 1, 607))
                    assertEquals(EstimateWorkflowStatus.SENT, next().ceilings[ceiling]?.status)
                    assertTrue(repo.deleteIndividualSeries(first.seriesUuid, mapOf(first.initialRevisionUuid to 3L), 608))
                    assertTrue(next().ceilings.isEmpty())
                    store.closeAndAwaitProjectReads()
                    assertNull(withTimeout(5_000) { updates.receive() })
                    assertNull(store.observeProjectQuoteSummary(fixture.projectId).first())
                } finally {
                    collector.cancelAndJoin()
                    store.closeAndAwaitProjectReads()
                }
            }
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun missingWorkflowCannotBeRankedAwayFromApprovedFinanceOrApprovalMutation(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PrototypeDatabase.Schema.create(driver)
            val db = PrototypeDatabase(driver)
            val store = ObjectsClientsStore(db) { 700L }
            try {
                val fixture = MeasurementPricingFixture.seed(db)
                val other = MeasurementPricingFixture.seed(db)
                val repo = ImmutableEstimateRepository(db)
                val first = repo.saveIndividual(FrozenIndividualEstimateProof.command(db, fixture), 2026, 600)
                val second = repo.appendIndividual(FrozenRevisionProof.request(db, fixture, first.seriesUuid), 601)
                assertTrue(repo.setWorkflowStatus(first.initialRevisionUuid, 1, EstimateWorkflowStatus.APPROVED, 602))
                val otherSaved = repo.saveIndividual(FrozenIndividualEstimateProof.command(db, other), 2026, 603)
                assertTrue(repo.setWorkflowStatus(otherSaved.initialRevisionUuid, 1, EstimateWorkflowStatus.APPROVED, 604))
                val otherAmount = assertNotNull(repo.exactIndividual(otherSaved.seriesUuid, otherSaved.initialRevisionUuid))
                    .frozen.amounts.finalCents
                val firstAmount = assertNotNull(repo.exactIndividual(first.seriesUuid, first.initialRevisionUuid)).frozen.amounts.finalCents
                assertEquals(firstAmount, store.observeProjectQuoteSummary(fixture.projectId).first()?.approvedCents)
                // Historical migrations can legitimately preserve an unknown status row.
                driver.execute(null, "UPDATE estimate_revision_workflow SET status = NULL, updatedAt = NULL WHERE revisionUuid = ?", 1) {
                    bindString(0, second.initialRevisionUuid)
                }
                assertEquals(firstAmount, store.observeProjectQuoteSummary(fixture.projectId).first()?.approvedCents)
                // A missing workflow row is different: do not infer it is not approved.
                driver.execute(null, "DELETE FROM estimate_revision_workflow WHERE revisionUuid = ?", 1) {
                    bindString(0, second.initialRevisionUuid)
                }
                val damaged = assertNotNull(store.observeProjectQuoteSummary(fixture.projectId).first())
                assertTrue(damaged.approvedUnavailable)
                assertNull(damaged.approvedCents)
                val ceiling = assertNotNull(MeasurementRepository(db).findByUuid(fixture.measurementUuid)).id
                assertEquals(setOf(ceiling), damaged.unavailableCeilings)
                assertNull(store.uiDashboardFinance().first())
                assertEquals(otherAmount, store.observeProjectQuoteSummary(other.projectId).first()?.approvedCents)
                assertFailsWith<FrozenEstimateIntegrityViolation> {
                    repo.setWorkflowStatus(first.initialRevisionUuid, 2, EstimateWorkflowStatus.SENT, 605)
                }
                assertEquals("APPROVED", db.revisionWorkflowQueries.selectActiveQuoteWorkflow(first.initialRevisionUuid)
                    .executeAsOne().status)
            } finally {
                store.closeAndAwaitProjectReads()
            }
        }
    }

    @Test
    fun deleteCeilingRequiresMatchingOwnerAndUuidAndRejectsApprovedQuote(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PrototypeDatabase.Schema.create(driver)
            val db = PrototypeDatabase(driver)
            val store = ObjectsClientsStore(db) { 700L }
            val fixture = MeasurementPricingFixture.seed(db)
            val project = fixture.projectId
            val other = store.saveProject(null, ProjectDraft("Other"))
            val measurements = MeasurementRepository(db)
            val uuid = fixture.measurementUuid
            val id = assertNotNull(measurements.findByUuid(uuid)).id
            val history = ImmutableEstimateRepository(db)
            val first = history.saveIndividual(FrozenIndividualEstimateProof.command(db, fixture), 2026, 600)
            val revision = first.initialRevisionUuid
            assertTrue(history.setWorkflowStatus(revision, 1, EstimateWorkflowStatus.APPROVED, 601))
            assertFailsWith<CeilingHasApprovedQuote> { store.deleteCeiling(project, id, uuid) }
            assertFailsWith<CeilingHasApprovedQuote> { MeasurementsStore(db).delete(project, id) }
            assertNotNull(measurements.find(id))
            assertTrue(history.setWorkflowStatus(revision, 2, EstimateWorkflowStatus.SENT, 602))
            assertFailsWith<IllegalStateException> { store.deleteCeiling(other, id, uuid) }
            assertFailsWith<IllegalStateException> { store.deleteCeiling(project, id, "wrong-uuid") }
            assertNotNull(measurements.find(id))
            store.deleteCeiling(project, id, uuid)
            assertNull(measurements.find(id))
            assertTrue(measurements.tombstones().any { it.id == id })
            assertTrue(assertNotNull(store.observeProjectQuoteSummary(project).first()).ceilings.isEmpty())
            val before = db.frozenRevisionQueries.selectHistoricalExactRevision(first.seriesUuid, revision).executeAsOne()
            assertFalse(history.setWorkflowStatus(revision, 3, EstimateWorkflowStatus.APPROVED, 603))
            assertEquals(before, db.frozenRevisionQueries.selectHistoricalExactRevision(first.seriesUuid, revision).executeAsOne())
            assertEquals(1, db.revisionWorkflowQueries.selectActiveSeriesWorkflow(first.seriesUuid).executeAsList().size)
            store.closeAndAwaitProjectReads()
        }
    }

    @Test
    fun projectTotalsAreExactAndAmbiguousOrIncompatibleApprovalsAreUnavailable() {
        fun approved(id: Long, cents: Long, currency: String = "UAH") =
            ProjectQuoteCandidate(id, "APPROVED", currency, cents)

        val exact = projectQuoteSummary(listOf(approved(1, Long.MAX_VALUE - 2), approved(2, 2),
            ProjectQuoteCandidate(3, "SENT", "UAH", 22)))
        assertEquals(Long.MAX_VALUE, exact.approvedCents)
        assertFalse(exact.approvedUnavailable)
        assertTrue(exact.hasApprovedQuote)
        assertEquals(22L, exact.ceilings[3]?.finalCents)

        for (candidates in listOf(
            listOf(approved(1, 100), approved(1, 100)),
            listOf(approved(1, Long.MAX_VALUE), approved(2, 1)),
            listOf(approved(1, 100), approved(2, 99, "JPY")),
            listOf(approved(1, -1)),
            listOf(ProjectQuoteCandidate(1, "", "UAH", -1))
        )) {
            val summary = projectQuoteSummary(candidates)
            assertTrue(summary.approvedUnavailable)
            assertNull(summary.approvedCents)
        }

        val mixed = projectQuoteSummary(listOf(approved(1, 100), approved(2, 99, "EUR")))
        assertFalse(mixed.approvedUnavailable)
        assertEquals(mapOf("UAH" to 100L, "EUR" to 99L), mixed.approvedByCurrency)
        assertNull(mixed.approvedCents)

        assertNull(projectQuoteSummary(emptyList()).approvedCents)
        assertFalse(projectQuoteSummary(emptyList()).hasApprovedQuote)
        assertTrue(projectQuoteSummary(listOf(approved(1, -1))).hasApprovedQuote)
        assertFalse(projectQuoteSummary(listOf(ProjectQuoteCandidate(1, "SENT", "UAH", 22))).hasApprovedQuote)
        assertEquals(0L, projectQuoteSummary(listOf(approved(1, 0))).approvedCents)
        assertEquals(setOf(1L), projectQuoteSummary(listOf(approved(1, 1), approved(1, 2))).unavailableCeilings)
    }

}
