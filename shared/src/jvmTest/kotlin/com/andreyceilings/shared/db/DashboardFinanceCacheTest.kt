package com.andreyceilings.shared.db

import app.cash.sqldelight.Query
import app.cash.sqldelight.Transacter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.andreyceilings.shared.estimate.EstimateWorkflowStatus.APPROVED
import com.andreyceilings.shared.estimate.ImmutableEstimateRepository
import com.andreyceilings.shared.money.EstimateMoneyFormat
import com.andreyceilings.shared.objects.DashboardFinanceCache
import com.andreyceilings.shared.objects.ObjectsClientsStore
import com.andreyceilings.shared.settings.DocumentPreferencesRepository
import java.nio.file.Files
import java.util.Properties
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DashboardFinanceCacheTest {
    @Test
    fun warmRamAndReopenedDurableCacheAvoidExactReadsAndBadRowsAreRebuilt() = runBlocking {
        val file = Files.createTempFile("dashboard-finance", ".db")
        fun open() = fileDriver(file.toString())
        try {
            val totals = open().use { driver ->
                PriceCatalogSchema.create(driver)
                val db = PrototypeDatabase(driver)
                val first = approve(db, 600)
                val settings = DocumentPreferencesRepository(db)
                assertTrue(settings.saveCurrency(settings.load(), "EUR", EstimateMoneyFormat()))
                val second = approve(db, 700)
                project(db, "Verified empty")
                val expected = mapOf("EUR" to second.cents, "UAH" to first.cents)
                val store = ObjectsClientsStore(db) { 900 }
                try {
                    driver.exactReads.set(0)
                    assertEquals(expected, withTimeout(5_000) { store.observeDashboardFinance().first() })
                    assertEquals(2, driver.exactReads.get())
                    val durableReads = driver.durableReads.get()
                    assertEquals(expected, withTimeout(5_000) { store.observeDashboardFinance().first() })
                    assertEquals(2, driver.exactReads.get())
                    assertEquals(durableReads, driver.durableReads.get())
                    assertEquals(1L, scalar(driver, "SELECT count(*) FROM audit_v33_finance_summary WHERE amounts = ''"))
                } finally { store.closeAndAwaitProjectReads() }
                expected
            }
            open().use { driver ->
                val db = PrototypeDatabase(driver)
                val warm = ObjectsClientsStore(db) { 900 }
                try {
                    assertEquals(totals, withTimeout(5_000) { warm.observeDashboardFinance().first() })
                    assertEquals(0, driver.exactReads.get())
                } finally { warm.closeAndAwaitProjectReads() }

                driver.execute(null, "UPDATE audit_v33_finance_summary SET amounts = 'USD=0' WHERE amounts LIKE 'UAH=%'", 0)
                val repaired = ObjectsClientsStore(db) { 900 }
                try {
                    assertEquals(totals, withTimeout(5_000) { repaired.observeDashboardFinance().first() })
                    assertEquals(1, driver.exactReads.get())
                    assertEquals(0L, scalar(driver, "SELECT count(*) FROM audit_v33_finance_summary WHERE amounts = 'USD=0'"))
                } finally { repaired.closeAndAwaitProjectReads() }

                rotateRestoredAuditEpoch(driver)
                val restored = ObjectsClientsStore(db) { 900 }
                try {
                    assertEquals(totals, withTimeout(5_000) { restored.observeDashboardFinance().first() })
                    assertEquals(3, driver.exactReads.get())
                } finally { restored.closeAndAwaitProjectReads() }
            }
        } finally { Files.deleteIfExists(file) }
    }

    @Test
    fun rawCommitWakesActiveDashboardAndMissingWorkflowClearsCompleteTotals() = runBlocking {
        withDatabase { driver, db ->
            val first = approve(db, 600)
            val second = approve(db, 700)
            val store = ObjectsClientsStore(db) { 900 }
            val updates = Channel<Map<String, Long>?>(Channel.UNLIMITED)
            val collector = launch { store.observeDashboardFinance().collect { updates.send(it) } }
            try {
                driver.exactReads.set(0)
                assertEquals(mapOf("UAH" to first.cents + second.cents), withTimeout(5_000) { updates.receive() })
                assertEquals(2, driver.exactReads.get())
                db.transaction { workflow(driver, first, "SENT") }
                assertEquals(mapOf("UAH" to second.cents), withTimeout(5_000) { updates.receive() })
                assertEquals(2, driver.exactReads.get()) // Withdrawn approval only updates its own empty summary.
                db.transaction { workflow(driver, first, "APPROVED") }
                assertEquals(mapOf("UAH" to first.cents + second.cents), withTimeout(5_000) { updates.receive() })
                assertEquals(3, driver.exactReads.get())
                db.transaction {
                    driver.execute(null, "DELETE FROM estimate_revision_workflow WHERE revisionUuid = ?", 1) {
                        bindString(0, first.revision)
                    }
                }
                assertNull(withTimeout(5_000) { updates.receive() })
                assertEquals(0L, scalar(driver, "SELECT count(*) FROM audit_v33_finance_summary WHERE projectId = ${first.project}"))
            } finally {
                collector.cancelAndJoin()
                store.closeAndAwaitProjectReads()
            }
        }
    }

    @Test
    fun rawStatementNotificationsRunAfterCommitAndSkipRollback() = withDatabase { driver, db ->
        val project = project(db, "Raw changes")
        val signals = AtomicInteger()
        val listener = Query.Listener { signals.incrementAndGet() }
        driver.addListener("audit_v32_change", listener = listener)
        try {
            assertFailsWith<IllegalStateException> {
                db.transaction {
                    driver.execute(null, "UPDATE projects SET title = 'Rolled back' WHERE id = $project", 0)
                    assertEquals(0, signals.get())
                    error("Rollback")
                }
            }
            assertEquals(0, signals.get())
            db.transaction {
                driver.executeQuery(null, "UPDATE projects SET title = 'Committed' WHERE id = $project RETURNING id",
                    { cursor -> QueryResult.Value(cursor.next().value) }, 0)
                assertEquals(0, signals.get())
            }
            assertEquals(1, signals.get())
            assertEquals("Committed", ProjectRepository(db).find(project)?.title)
        } finally { driver.removeListener("audit_v32_change", listener = listener) }
    }

    @Test
    fun coalescedCollectorsKeepCompleteDisplayAcrossGlobalRefreshAndClose() = runBlocking {
        withDatabase { driver, db ->
            project(db, "First")
            project(db, "Second")
            val closed = MutableStateFlow(false)
            val amount = AtomicLong(7)
            val calls = AtomicInteger()
            val hold = AtomicReference<CountDownLatch?>()
            val entered = Channel<Unit>(Channel.UNLIMITED)
            val cache = DashboardFinanceCache(db, closed, Mutex()) {
                calls.incrementAndGet()
                hold.getAndSet(null)?.let { latch ->
                    entered.trySend(Unit)
                    check(latch.await(5, TimeUnit.SECONDS))
                }
                mapOf("UAH" to amount.get())
            }
            val a = async { cache.amounts.first() }
            val b = async { cache.amounts.first() }
            assertEquals(mapOf("UAH" to 14L), withTimeout(5_000) { a.await() })
            assertEquals(mapOf("UAH" to 14L), withTimeout(5_000) { b.await() })
            assertEquals(2, calls.get())

            driver.execute(null, "UPDATE projects SET title = title WHERE id > 0", 0)
            assertEquals(mapOf("UAH" to 14L), withTimeout(5_000) { cache.amounts.first() })
            assertEquals(2, calls.get())
            val updates = Channel<Map<String, Long>?>(Channel.UNLIMITED)
            val collector = launch { cache.amounts.collect { updates.send(it) } }
            val release = CountDownLatch(1)
            try {
                assertEquals(mapOf("UAH" to 14L), withTimeout(5_000) { updates.receive() })
                amount.set(11)
                hold.set(release)
                // Generated issuer writes wake the active collector even without raw notifications.
                db.documentSettingsQueries.insertAsset("a".repeat(64), "image/png", 1, 1, byteArrayOf(0))
                withTimeout(5_000) { entered.receive() }
                assertTrue(updates.tryReceive().isFailure)
                release.countDown()
                assertEquals(mapOf("UAH" to 22L), withTimeout(5_000) { updates.receive() })
                assertEquals(4, calls.get())
                closed.value = true
                cache.close()
                assertNull(withTimeout(5_000) { updates.receive() })
            } finally {
                release.countDown()
                collector.cancelAndJoin()
            }
        }
    }

    @Test
    fun transientRestrictionReadFailureDoesNotEndDashboardUpdates() = runBlocking {
        withDatabase { driver, db ->
            project(db, "Transient restriction read")
            val cache = DashboardFinanceCache(db, MutableStateFlow(false), Mutex()) { mapOf("UAH" to 7L) }
            val updates = Channel<Map<String, Long>?>(Channel.UNLIMITED)
            val collector = launch { cache.amounts.collect { updates.send(it) } }
            try {
                assertEquals(mapOf("UAH" to 7L), withTimeout(5_000) { updates.receive() })
                val stamp = AuditGenerations(db).global()
                driver.failNextRestrictionRead.set(true)
                db.deferredAuditQueries.writeEvidence(stamp.databaseIdentity, stamp.replacementEpoch, 1)
                assertNull(withTimeout(5_000) { updates.receive() })
                assertTrue(!driver.failNextRestrictionRead.get())
                // Clearing the verified incident wakes the same collector, not a new DB session.
                db.deferredAuditQueries.clearEvidence()
                assertEquals(mapOf("UAH" to 7L), withTimeout(5_000) { updates.receive() })
            } finally {
                collector.cancelAndJoin()
                cache.close()
            }
        }
    }

    @Test
    fun rejectsChangeBetweenReadAndPublication() = runBlocking {
        withDatabase { driver, db ->
            val first = project(db, "First")
            val second = project(db, "Second")
            val amount = AtomicLong(5)
            val firstRead = AtomicInteger()
            val closed = MutableStateFlow(false)
            val cache = DashboardFinanceCache(db, closed, Mutex()) { id ->
                val result = mapOf("UAH" to amount.get())
                if (id == first && firstRead.incrementAndGet() == 1) {
                    driver.beforeNextTransaction.set {
                        amount.set(7)
                        db.businessSchemaQueries.deleteProject(second)
                        driver.execute(null, "INSERT INTO issuer_assets VALUES ('${"b".repeat(64)}', 'image/png', 1, 1, X'00')", 0)
                    }
                }
                result
            }
            assertEquals(mapOf("UAH" to 7L), withTimeout(5_000) { cache.amounts.first() })
            assertEquals(2, firstRead.get())
            assertEquals(1L, scalar(driver, "SELECT count(*) FROM audit_v33_finance_summary"))
            assertEquals(1L, scalar(driver, "SELECT count(*) FROM audit_v33_finance_summary WHERE amounts = 'UAH=7'"))
            cache.close()
        }
    }

    @Test
    fun aggregateAdmissionRejectsAnActiveSetThatChangedAfterPublication() = runBlocking {
        withDatabase { driver, db ->
            project(db, "Initially active")
            val cache = DashboardFinanceCache(db, MutableStateFlow(false), Mutex()) { mapOf("UAH" to 5L) }
            driver.afterNextFinanceSave.set {
                driver.beforeNextTransaction.set { project(db, "Added before aggregate admission") }
            }
            assertEquals(mapOf("UAH" to 10L), withTimeout(5_000) { cache.amounts.first() })
            assertEquals(2L, scalar(driver, "SELECT count(*) FROM audit_v33_finance_summary"))
            cache.close()
        }
    }

    @Test
    fun sessionRetiredDuringVerificationCannotPublish() = runBlocking {
        withDatabase { driver, db ->
            project(db, "Retired")
            val closed = MutableStateFlow(false)
            val cache = DashboardFinanceCache(db, closed, Mutex()) {
                closed.value = true
                mapOf("UAH" to 5L)
            }
            assertNull(withTimeout(5_000) { cache.amounts.first() })
            assertEquals(0L, scalar(driver, "SELECT count(*) FROM audit_v33_finance_summary"))
            cache.close()
        }
    }

    private data class Quote(val project: Long, val revision: String, val cents: Long)

    private fun approve(db: PrototypeDatabase, now: Long): Quote {
        val source = MeasurementPricingFixture.seed(db)
        val repo = ImmutableEstimateRepository(db)
        val quote = repo.saveIndividual(FrozenIndividualEstimateProof.command(db, source), 2026, now)
        assertTrue(repo.setWorkflowStatus(quote.initialRevisionUuid, 1, APPROVED, now + 1))
        val cents = requireNotNull(repo.exactIndividual(quote.seriesUuid, quote.initialRevisionUuid)).frozen.amounts.finalCents
        return Quote(source.projectId, quote.initialRevisionUuid, cents)
    }

    private fun project(db: PrototypeDatabase, title: String) = ProjectRepository(db).createReturningId(null, title, createdAt = 500)

    private fun workflow(driver: SqlDriver, quote: Quote, status: String) {
        driver.execute(null, "UPDATE estimate_revision_workflow SET status = ?, version = version + 1 WHERE revisionUuid = ?", 2) {
            bindString(0, status)
            bindString(1, quote.revision)
        }
    }

    private fun scalar(driver: SqlDriver, sql: String) = PriceNameUniquenessProof.scalar(driver, sql)

    // SQLDelight 2.4.1 uses StaticConnectionManager for IN_MEMORY: one shared
    // transaction object, not thread-confined. Finance runs on Default while
    // the test performs independent writes. Use the actual threaded file driver.
    private fun fileDriver(path: String) = ObservedDriver(RawCommitNotifications(
        JdbcSqliteDriver("jdbc:sqlite:$path", Properties().apply {
            setProperty("foreign_keys", "true")
            setProperty("busy_timeout", "5000")
        })
    ))

    private inline fun withDatabase(block: (ObservedDriver, PrototypeDatabase) -> Unit) {
        val directory = Files.createTempDirectory("dashboard-finance-test")
        try {
            fileDriver(directory.resolve("fixture.db").toString()).use { driver ->
                // Persistent file setting; keep per-connection foreign_keys in Properties.
                driver.executeQuery(null, "PRAGMA journal_mode = WAL", { cursor ->
                    check(cursor.next().value && cursor.getString(0)?.equals("wal", ignoreCase = true) == true)
                    QueryResult.Value(Unit)
                }, 0)
                assertEquals(1L, scalar(driver, "PRAGMA foreign_keys"))
                PriceCatalogSchema.create(driver)
                block(driver, PrototypeDatabase(driver))
            }
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    private class ObservedDriver(private val delegate: SqlDriver) : SqlDriver by delegate {
        val exactReads = AtomicInteger()
        val durableReads = AtomicInteger()
        val failNextRestrictionRead = AtomicBoolean(false)
        val beforeNextTransaction = AtomicReference<(() -> Unit)?>()
        val afterNextFinanceSave = AtomicReference<(() -> Unit)?>()

        override fun newTransaction(): QueryResult<Transacter.Transaction> {
            if (delegate.currentTransaction() == null) beforeNextTransaction.getAndSet(null)?.invoke()
            return delegate.newTransaction()
        }

        override fun <R> executeQuery(identifier: Int?, sql: String, mapper: (SqlCursor) -> QueryResult<R>,
            parameters: Int, binders: (SqlPreparedStatement.() -> Unit)?): QueryResult<R> {
            if ("FROM audit_v35_evidence e" in sql && "OR EXISTS" in sql &&
                failNextRestrictionRead.compareAndSet(true, false)) error("Injected transient restriction read failure")
            if ("END AS isActive" in sql) exactReads.incrementAndGet()
            if (sql.startsWith("SELECT amounts, proof FROM audit_v33_finance_summary")) durableReads.incrementAndGet()
            return delegate.executeQuery(identifier, sql, mapper, parameters, binders)
        }

        override fun execute(identifier: Int?, sql: String, parameters: Int,
            binders: (SqlPreparedStatement.() -> Unit)?): QueryResult<Long> =
            delegate.execute(identifier, sql, parameters, binders).also {
                if (sql.startsWith("INSERT INTO audit_v33_finance_summary")) afterNextFinanceSave.getAndSet(null)?.invoke()
            }
    }
}
