package com.andreyceilings.shared.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.andreyceilings.shared.calculator.QuickCalculatorStore
import com.andreyceilings.shared.calculator.QuickCatalogState
import com.andreyceilings.shared.prices.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import java.nio.file.Files
import java.util.Properties
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.*

class PriceCsvPersistenceTest {
    @Test fun priceCatalogReadDistinguishesLoadingEmptyFailureRetryAndCancellation() = runBlocking {
        val groups = flowOf(emptyList<PriceCatalogGroup>())
        val empty = flowOf(emptyList<PriceCatalogItem>())
        assertEquals(listOf(PriceCatalogRead.Loading, PriceCatalogRead.Ready(emptyList(), emptyList())),
            observePriceCatalogRead(empty, groups).toList())
        var fail = true
        val items = flow<List<PriceCatalogItem>> {
            if (fail) throw IllegalStateException("Injected read failure")
            emit(emptyList())
        }
        assertEquals(listOf(PriceCatalogRead.Loading, PriceCatalogRead.Failed),
            observePriceCatalogRead(items, groups).toList())
        fail = false
        assertEquals(listOf(PriceCatalogRead.Loading, PriceCatalogRead.Ready(emptyList(), emptyList())),
            observePriceCatalogRead(items, groups).toList())
        val brokenGroups = flow<List<PriceCatalogGroup>> { throw IllegalStateException("Injected group read failure") }
        assertEquals(listOf(PriceCatalogRead.Loading, PriceCatalogRead.Failed),
            observePriceCatalogRead(empty, brokenGroups).toList())
        val observed = mutableListOf<PriceCatalogRead>()
        val started = CompletableDeferred<Unit>()
        val hanging = flow<List<PriceCatalogItem>> { started.complete(Unit); awaitCancellation() }
        val job = launch { observePriceCatalogRead(hanging, groups).toList(observed) }
        started.await()
        job.cancelAndJoin()
        assertTrue(job.isCancelled)
        assertEquals(listOf<PriceCatalogRead>(PriceCatalogRead.Loading), observed)
    }

    @Test fun priceCatalogReadStartsWithCachedSnapshotAndSurfacesFailure() = runBlocking {
        val cached = PriceCatalogRead.Ready(emptyList(), emptyList())
        val broken = flow<PriceCatalogRead> { throw IllegalStateException("Injected read failure") }
        assertEquals(listOf(cached, PriceCatalogRead.Failed), priceCatalogReadStates(broken) { cached }.toList())
        assertEquals(listOf(cached, cached), priceCatalogReadStates(flowOf(cached)) { cached }.toList())
    }

    @Test fun roundTripRollsBackAndKeepsFrozenContentAndSelections() = runBlocking {
        withCatalogs { first, second -> PriceCsvPersistenceProof.run(first, second) }
    }

    @Test fun cancelledCommitAndConcurrentManualEditAreAtomic() = runBlocking {
        withCatalogs { driver, _ ->
            val db = PrototypeDatabase(driver)
            var afterGroupInsert: (() -> Unit)? = null
            val interruptible = object : SqlDriver by driver {
                override fun <R> executeQuery(
                    identifier: Int?, sql: String, mapper: (SqlCursor) -> QueryResult<R>,
                    parameters: Int, binders: (SqlPreparedStatement.() -> Unit)?
                ): QueryResult<R> = driver.executeQuery(identifier, sql, mapper, parameters, binders).also {
                    if (sql.contains("INSERT INTO price_groups")) afterGroupInsert?.invoke()
                }
            }
            val store = PriceCsvStore(PrototypeDatabase(interruptible), { 900 })
            val source = PRICE_CSV_GOLDEN.encodeToByteArray()
            val plan = store.preview(source, PriceCsvMode.ALL_PARAMETERS)
            val before = store.export(null)
            val cancelled = launch {
                val caller = coroutineContext
                afterGroupInsert = { caller.cancel() }
                store.apply(plan)
            }
            cancelled.join()
            assertTrue(cancelled.isCancelled)
            afterGroupInsert = null
            assertContentEquals(before, store.export(null))
            assertEquals(PriceCsvApplyResult.APPLIED, store.apply(plan))

            val repo = PriceRepository(db)
            val item = repo.all().single { it.code == "profile.demo" }
            val change = PRICE_CSV_GOLDEN.replace(";0,00;", ";17,00;").encodeToByteArray()
            val due = CountDownLatch(1)
            val start = CountDownLatch(1)
            val edited = CountDownLatch(1)
            val racing = PriceCsvStore(db, { 902 }) {
                if (start.count == 0L) {
                    due.countDown()
                    check(edited.await(10, TimeUnit.SECONDS))
                }
                it()
            }
            val racePreview = racing.preview(change, PriceCsvMode.PRICES_ONLY)
            val quick = QuickCalculatorStore(db)
            val subscribed = CompletableDeferred<Unit>()
            val refreshed = async(start = CoroutineStart.UNDISPATCHED) {
                withTimeout(10_000) {
                    quick.observeCatalog().first { state ->
                        if (state !is QuickCatalogState.Ready) return@first false
                        subscribed.complete(Unit)
                        state.catalog.prices.items.any { it.uuid == item.uuid && it.salePrice == 17.0 }
                    }
                }
            }
            withTimeout(10_000) { subscribed.await() }
            start.countDown()
            try {
                val attempt = async { racing.apply(racePreview) }
                withContext(Dispatchers.IO) { check(due.await(10, TimeUnit.SECONDS)) }
                repo.updateSalePrice(item, 12.0, 903)
                edited.countDown()
                assertEquals(PriceCsvApplyResult.STALE, attempt.await())
                val writer = PriceCsvStore(db, { 904 })
                val retry = writer.preview(change, PriceCsvMode.PRICES_ONLY)
                assertEquals(PriceCsvApplyResult.APPLIED, writer.apply(retry))
                assertIs<QuickCatalogState.Ready>(refreshed.await())
            } finally {
                edited.countDown()
                refreshed.cancel()
                quick.retire()
            }
        }
    }

    @Test fun fullMoveDefaultsAndValidSubsetDoNotChangeIdentities() = runBlocking {
        withCatalogs { driver, _ ->
            val db = PrototypeDatabase(driver)
            val store = PriceCsvStore(db, { 100 })
            val fixture = PRICE_CSV_GOLDEN.encodeToByteArray()
            assertEquals(PriceCsvApplyResult.APPLIED, store.apply(store.preview(fixture, PriceCsvMode.ALL_PARAMETERS)))
            val prices = PriceRepository(db)
            val before = prices.all().single { it.code == "profile.demo" }
            val rows = PriceCsvCodec.decode(fixture)
            val target = rows.first()
            val moved = rows.last().cells.toMutableList().apply {
                set(2, target.groupUuid)
                set(3, target.groupName!!)
                set(10, "шт.")
                set(11, "manual")
                set(12, "point")
                set(13, "1.25")
            }
            val bad = moved.toMutableList().apply {
                set(7, newRecordUuid())
                set(8, "invalid.row")
                set(9, "Invalid price")
                set(13, "")
            }
            val defaults = target.cells.toMutableList().apply {
                set(4, "шт.")
                set(6, "point")
            }
            val preview = store.preview(PriceCsvCodec.encode(sequenceOf(bad, moved, defaults)), PriceCsvMode.ALL_PARAMETERS)
            assertEquals(2, preview.counts[PriceCsvStatus.UPDATED])
            assertEquals(1, preview.counts[PriceCsvStatus.REJECTED])
            assertEquals(PriceCsvApplyResult.APPLIED, store.apply(preview))
            val after = assertNotNull(prices.find(before.id))
            assertEquals(before.uuid, after.uuid)
            assertEquals(before.code, after.code)
            assertEquals(target.groupUuid, after.groupUuid)
            assertEquals("manual", after.quantityMode)
            assertEquals("point", after.placementKind)
            assertEquals(1.25, after.price)
            assertEquals("шт.", prices.groups.find(target.groupUuid)?.defaultUnit)
            assertTrue(prices.all().none { it.code == "invalid.row" })
        }
    }

    private suspend fun withCatalogs(block: suspend (JdbcSqliteDriver, JdbcSqliteDriver) -> Unit) {
        val directory = Files.createTempDirectory("price-csv-wal").toFile()
        val properties = Properties().apply {
            setProperty("busy_timeout", "5000")
            setProperty("foreign_keys", "true")
        }
        fun open(name: String) = JdbcSqliteDriver("jdbc:sqlite:${directory.resolve(name)}", properties).also { driver ->
            val journal = driver.executeQuery(null, "PRAGMA journal_mode=WAL", { cursor ->
                check(cursor.next().value)
                QueryResult.Value(cursor.getString(0))
            }, 0).value
            assertEquals("wal", journal)
            PriceCatalogSchema.create(driver)
        }
        try {
            open("source.db").use { first -> open("target.db").use { second -> block(first, second) } }
        } finally {
            directory.deleteRecursively()
        }
    }
}
