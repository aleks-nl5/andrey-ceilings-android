package com.andreyceilings.shared.db

import app.cash.sqldelight.db.AfterVersion
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.andreyceilings.shared.estimate.EstimateWorkflowStatus
import com.andreyceilings.shared.estimate.FrozenEstimateIntegrityViolation
import com.andreyceilings.shared.estimate.ImmutableEstimateRepository
import com.andreyceilings.shared.objects.ObjectsClientsStore
import java.nio.file.Files
import java.sql.DriverManager
import java.util.Properties
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DeferredAuditTest {
    @Test
    fun populatedV33UpgradeKeepsIdentityAndFrozenRows() = withDatabase { driver, db ->
        removeAuditGenerationSchema(driver)
        PriceCatalogSchema.migrate(driver, 31, 33)
        sql(driver, "PRAGMA user_version = 33")
        val repo = ImmutableEstimateRepository(db)
        val fixture = MeasurementPricingFixture.seed(db)
        // The old-schema fixture predates the live admission query. Seed through current DDL,
        // then reconstruct the previous service schema below in the populated test.
        openDesktopPriceCatalog(driver, true)
        val issued = repo.saveIndividual(FrozenIndividualEstimateProof.command(db, fixture), 2026, 600)
        val frozen = assertNotNull(repo.exactIndividual(issued.seriesUuid, issued.initialRevisionUuid))
        sql(driver, "DROP TABLE audit_v35_evidence")
        sql(driver, "DROP INDEX audit_v34_consolidated_cursor")
        sql(driver, "DROP TABLE audit_v34_project")
        sql(driver, "DROP TABLE audit_v34_run")
        sql(driver, "PRAGMA user_version = 33")
        val stamp = AuditGenerations(db).global()
        PriceCatalogSchema.verifyStructure(driver, 33)
        assertFailsWith<IllegalStateException> {
            PriceCatalogSchema.migrate(driver, 33, 34, AfterVersion(33) { error("Rollback v34") })
        }
        PriceCatalogSchema.verifyStructure(driver, 33)
        openDesktopPriceCatalog(driver, true)
        assertEquals(35L, scalar(driver, "PRAGMA user_version"))
        PriceCatalogSchema.verifyStructure(driver)
        assertEquals(stamp, AuditGenerations(db).global())
        assertEquals(frozen, repo.exactIndividual(issued.seriesUuid, issued.initialRevisionUuid))
    }

    @Test
    fun v34UpgradeAddsEvidenceStateWithoutResettingIdentity() = withDatabase { driver, db ->
        sql(driver, "DROP TABLE audit_v35_evidence")
        sql(driver, "PRAGMA user_version = 34")
        PriceCatalogSchema.verifyStructure(driver, 34)
        val before = AuditGenerations(db).global()
        assertFailsWith<IllegalStateException> {
            PriceCatalogSchema.migrate(driver, 34, 35, AfterVersion(34) { error("Rollback v35") })
        }
        PriceCatalogSchema.verifyStructure(driver, 34)
        openDesktopPriceCatalog(driver, true)
        assertEquals(35L, scalar(driver, "PRAGMA user_version"))
        PriceCatalogSchema.verifyStructure(driver)
        assertEquals(before, AuditGenerations(db).global())
        assertFalse(db.deferredAuditQueries.hasPendingEvidence().executeAsOne())
    }

    @Test
    fun unreadableAdmissionIsNotUnrestrictedAndTechnicalFailureIsNotDamage() = withDatabase { driver, db ->
        val audit = engine(driver, db)
        assertFalse(recordLiveIntegrityEvidence(db, IllegalStateException("Technical failure")))
        assertFalse(db.deferredAuditQueries.hasPendingEvidence().executeAsOne())
        sql(driver, "DROP TABLE audit_v35_evidence")
        val result = audit.readStatusForAdmission()
        assertEquals(DeferredAuditPhase.UNAVAILABLE, result.phase)
        assertTrue(result.restricted)
        assertEquals(result, audit.status.value)
    }

    @Test
    fun resumesBetweenUnitsAndRejectsMalformedOrReplacedCompletion() = runBlocking {
        withDatabase { driver, db ->
            val fixture = MeasurementPricingFixture.seed(db)
            val repo = ImmutableEstimateRepository(db)
            val issued = repo.saveIndividual(FrozenIndividualEstimateProof.command(db, fixture), 2026, 600)
            assertTrue(repo.deleteIndividualSeries(issued.seriesUuid, mapOf(issued.initialRevisionUuid to 1), 700))
            verifyFrozenEstimateContents(driver)
            val first = engine(driver, db)
            repeat(2) {
                var remainingChecks = 2
                val paused = first.resume { (remainingChecks-- > 0) }.phase
                assertTrue(paused == DeferredAuditPhase.PAUSED || paused == DeferredAuditPhase.PENDING)
            }
            assertEquals(2L, scalar(driver, "SELECT phase FROM audit_v34_run"))
            assertNull(first.readStatus().lastSuccess)

            val resumed = engine(driver, db)
            assertEquals(DeferredAuditPhase.COMPLETE, finish(resumed).phase)
            val success = assertNotNull(resumed.readStatus().lastSuccess)
            assertEquals(7 * 24 * 60 * 60 * 1000L, resumed.readStatus().delayUntilDue(success))
            sql(driver, "UPDATE audit_v34_run SET proof = 'tampered'")
            assertEquals(DeferredAuditPhase.PENDING, resumed.readStatus().phase)
            assertEquals(DeferredAuditPhase.COMPLETE, finish(resumed).phase)
            rotateRestoredAuditEpoch(driver)
            assertNull(resumed.readStatus().lastSuccess)
            assertEquals(DeferredAuditPhase.PENDING, resumed.readStatus().phase)
        }
    }

    @Test
    fun confirmedNontrackedForeignKeyDamageEvictsFinanceAndBlocksDocumentAccessUntilRevalidated() = runBlocking {
        withConcurrentDatabase { driver, db, url ->
            val fixture = MeasurementPricingFixture.seed(db)
            val repo = ImmutableEstimateRepository(db)
            val issued = repo.saveIndividual(FrozenIndividualEstimateProof.command(db, fixture), 2026, 600)
            assertTrue(repo.setWorkflowStatus(issued.initialRevisionUuid, 1, EstimateWorkflowStatus.APPROVED, 601))
            val warmed = ObjectsClientsStore(db) { 900 }
            val expected = try {
                assertNotNull(withTimeout(5_000) { warmed.observeDashboardFinance().first() })
            } finally {
                // Drain the eager finance observer before injecting corruption into the fixture.
                warmed.closeAndAwaitProjectReads()
            }
            assertEquals(1L, scalar(driver, "SELECT count(*) FROM audit_v33_finance_summary"))
            val stamp = AuditGenerations(db).global()
            // The live price catalog relation is outside frozen finance generation tracking.
            val price = assertNotNull(PriceRepository(db).find(fixture.priceId))
            // Corrupt only the disposable file through one private JDBC connection.
            // Production-like driver connections always enforce foreign keys.
            DriverManager.getConnection(url).use { connection ->
                connection.createStatement().use { statement ->
                    statement.execute("PRAGMA foreign_keys = OFF")
                    statement.executeQuery("PRAGMA foreign_keys").use { rows ->
                        assertTrue(rows.next())
                        assertEquals(0, rows.getInt(1))
                    }
                    assertEquals(1, statement.executeUpdate(
                        "UPDATE price_items SET groupUuid = 'missing' WHERE id = ${fixture.priceId}"
                    ))
                    statement.execute("PRAGMA foreign_keys = ON")
                }
            }
            assertEquals(1L, scalar(driver, "PRAGMA foreign_keys"))
            assertEquals(stamp, AuditGenerations(db).global())
            assertFailsWith<FrozenEstimateIntegrityViolation> { verifyFrozenEstimateContents(driver) }
            val store = ObjectsClientsStore(db) { 900 }
            try {
                // Re-admit the unchanged durable summary before auditing so both RAM
                // and durable cache invalidation are still exercised in this session.
                assertEquals(expected, withTimeout(5_000) { store.observeDashboardFinance().first() })
                assertEquals(1L, scalar(driver, "SELECT count(*) FROM audit_v33_finance_summary"))
                // Use the real store-owned background lease between finance and audit.
                val engine = store.createDeferredAudit(driver)
                val failure = finish(engine)
                assertEquals(DeferredAuditPhase.DAMAGED, failure.phase)
                assertTrue(engine.isRestricted())
                assertEquals(0L, scalar(driver, "SELECT count(*) FROM audit_v33_finance_summary"))
                assertNull(withTimeout(5_000) { store.observeDashboardFinance().first() })
                assertFailsWith<FrozenEstimateIntegrityViolation> { repo.exactIndividual(issued.seriesUuid, issued.initialRevisionUuid) }
                assertFailsWith<FrozenEstimateIntegrityViolation> {
                    repo.setWorkflowStatus(issued.initialRevisionUuid, 2, EstimateWorkflowStatus.SENT, 605)
                }
                assertFailsWith<FrozenEstimateIntegrityViolation> { verifyFrozenEstimateContents(driver) }
                driver.execute(null, "UPDATE price_items SET groupUuid = ? WHERE id = ?", 2) {
                    bindString(0, price.groupUuid)
                    bindLong(1, fixture.priceId)
                }
                assertTrue(engine.isRestricted())
                assertEquals(DeferredAuditPhase.COMPLETE, finish(engine, manual = true).phase)
                assertFalse(engine.isRestricted())
                assertNotNull(repo.exactIndividual(issued.seriesUuid, issued.initialRevisionUuid))
            } finally { store.closeAndAwaitProjectReads() }
        }
    }

    @Test
    fun pointOfUseEvidenceSurvivesRollbackAndInvalidatesFinanceWithoutBlockingValidDocument() = runBlocking {
        withDatabase { driver, db ->
            val fixture = MeasurementPricingFixture.seed(db)
            val repo = ImmutableEstimateRepository(db)
            val issued = repo.saveIndividual(FrozenIndividualEstimateProof.command(db, fixture), 2026, 600)
            val other = MeasurementPricingFixture.seed(db)
            val valid = repo.saveIndividual(FrozenIndividualEstimateProof.command(db, other), 2026, 601)
            sql(driver, "UPDATE estimate_save_receipts SET command = '{}' WHERE revisionUuid = '${issued.initialRevisionUuid}'")
            val damagedStamp = AuditGenerations(db).global()
            assertFailsWith<FrozenEstimateIntegrityViolation> {
                db.transaction { repo.exactIndividual(issued.seriesUuid, issued.initialRevisionUuid) }
            }
            assertTrue(db.deferredAuditQueries.hasPendingEvidence().executeAsOne())
            assertTrue(db.deferredAuditQueries.isFinanceBlocked().executeAsOne())
            assertFalse(db.deferredAuditQueries.isRestricted().executeAsOne())
            assertTrue(AuditGenerations(db).global().financeGeneration > damagedStamp.financeGeneration)
            assertNotNull(repo.exactIndividual(valid.seriesUuid, valid.initialRevisionUuid))
            assertEquals(DeferredAuditPhase.DAMAGED, finish(engine(driver, db)).phase)
        }
    }

    @Test
    fun retiredSessionCannotPublishAnAudit() = runBlocking {
        withDatabase { driver, db ->
            var closed = false
            val audit = DeferredAudit(driver, db, SessionDatabaseWork(), { 9_000L }, { closed })
            audit.resume { closed = true; true }
            assertEquals(0L, scalar(driver, "SELECT count(*) FROM audit_v34_run"))
            assertNull(audit.status.value.lastSuccess)
        }
    }

    @Test
    fun largeProjectContinuesByRevisionKeyAndLocalChangeRetainsIndependentCoverage() = runBlocking {
        withDatabase { driver, db ->
            val repo = ImmutableEstimateRepository(db)
            val first = ProjectRepository(db).createReturningId(null, "Large project", createdAt = 100)
            val second = ProjectRepository(db).createReturningId(null, "Independent", createdAt = 100)
            repeat(12) { index ->
                val fixture = MeasurementPricingFixture.seed(db, projectId = first, roomName = "Room $index")
                val issued = repo.saveIndividual(FrozenIndividualEstimateProof.command(db, fixture), 2026, 600L + index)
                assertTrue(repo.setWorkflowStatus(issued.initialRevisionUuid, 1, EstimateWorkflowStatus.APPROVED, 700L + index))
            }
            val exactReads = AtomicInteger()
            val observed = object : SqlDriver by driver {
                override fun <R> executeQuery(identifier: Int?, sql: String, mapper: (SqlCursor) -> QueryResult<R>,
                    parameters: Int, binders: (SqlPreparedStatement.() -> Unit)?): QueryResult<R> {
                    if ("END AS isActive" in sql) exactReads.incrementAndGet()
                    return driver.executeQuery(identifier, sql, mapper, parameters, binders)
                }
            }
            val dashboard = ObjectsClientsStore(PrototypeDatabase(observed)) { 900 }
            try {
                val cold = assertNotNull(withTimeout(5_000) { dashboard.observeDashboardFinance().first() })
                assertEquals(12, exactReads.get())
                assertEquals(cold, withTimeout(5_000) { dashboard.observeDashboardFinance().first() })
                assertEquals(12, exactReads.get())
            } finally { dashboard.closeAndAwaitProjectReads() }

            val audit = engine(driver, db)
            suspend fun step() {
                var remainingChecks = 2
                audit.resume { (remainingChecks-- > 0) }
            }
            fun covered(id: Long) = scalar(driver, "SELECT count(*) FROM audit_v34_project WHERE projectId = $id AND phase = 3")
            fun cursor(id: Long) = driver.executeQuery(null, "SELECT cursor FROM audit_v34_project WHERE projectId = $id", { c ->
                app.cash.sqldelight.db.QueryResult.Value(if (c.next().value) c.getString(0) else null)
            }, 0).value
            val visited = mutableSetOf<String>()
            for (stepNumber in 0 until 160) {
                if (covered(first) != 0L) break
                step()
                cursor(first)?.takeIf(String::isNotEmpty)?.let(visited::add)
            }
            assertEquals(12, visited.size)
            assertEquals(1L, covered(first))
            assertEquals(0L, covered(second))
            sql(driver, "UPDATE projects SET deletedAt = 999 WHERE id = $second")
            step() // Local mutation resets dependent global checks, not the finished first project.
            assertEquals(1L, covered(first))
            assertEquals(DeferredAuditPhase.COMPLETE, finish(audit).phase)
        }
    }

    private suspend fun finish(audit: DeferredAudit, manual: Boolean = false): DeferredAuditStatus {
        repeat(100) {
            val status = audit.resume(manual)
            if (status.phase !in setOf(DeferredAuditPhase.PENDING, DeferredAuditPhase.PAUSED)) return status
        }
        error("Audit did not finish")
    }

    private fun engine(driver: JdbcSqliteDriver, db: PrototypeDatabase) =
        DeferredAudit(driver, db, SessionDatabaseWork(), { 9_000L }, { false })

    private inline fun withDatabase(block: (JdbcSqliteDriver, PrototypeDatabase) -> Unit) {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            sql(driver, "PRAGMA foreign_keys = ON")
            PriceCatalogSchema.create(driver)
            block(driver, PrototypeDatabase(driver))
        }
    }

    private inline fun withConcurrentDatabase(block: (JdbcSqliteDriver, PrototypeDatabase, String) -> Unit) {
        val directory = Files.createTempDirectory("deferred-audit-test")
        val url = "jdbc:sqlite:${directory.resolve("fixture.db")}"
        try {
            JdbcSqliteDriver(url, Properties().apply {
                setProperty("foreign_keys", "true")
                setProperty("busy_timeout", "5000")
            }).use { driver ->
                driver.executeQuery(null, "PRAGMA journal_mode = WAL", { cursor ->
                    check(cursor.next().value && cursor.getString(0)?.equals("wal", ignoreCase = true) == true)
                    QueryResult.Value(Unit)
                }, 0)
                assertEquals(1L, scalar(driver, "PRAGMA foreign_keys"))
                PriceCatalogSchema.create(driver)
                block(driver, PrototypeDatabase(driver), url)
            }
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    private fun sql(driver: JdbcSqliteDriver, sql: String) { driver.execute(null, sql, 0) }
    private fun scalar(driver: JdbcSqliteDriver, sql: String) = PriceNameUniquenessProof.scalar(driver, sql)
}
