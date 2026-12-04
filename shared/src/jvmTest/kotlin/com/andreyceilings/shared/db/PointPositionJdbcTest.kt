package com.andreyceilings.shared.db

import app.cash.sqldelight.db.*
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.andreyceilings.shared.measurement.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import java.io.File
import java.nio.file.Files
import java.util.concurrent.*
import kotlin.test.*

class PointPositionJdbcTest {
    @Test fun editorCloseDrainsAcceptedReadAndRejectsLateReads(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { raw ->
            PriceCatalogSchema.create(raw)
            val fixture = PointPlacementProof.fixture(PrototypeDatabase(raw))
            val entered = CountDownLatch(1); val release = CountDownLatch(1)
            val reads = java.util.concurrent.atomic.AtomicInteger()
            val driver = object : SqlDriver by raw {
                override fun <R> executeQuery(identifier: Int?, sql: String, mapper: (SqlCursor) -> QueryResult<R>,
                    parameters: Int, binders: (SqlPreparedStatement.() -> Unit)?): QueryResult<R> {
                    if (sql.contains("m.uuid AS measurementUuid")) {
                        reads.incrementAndGet(); entered.countDown()
                        check(release.await(10, TimeUnit.SECONDS))
                    }
                    return raw.executeQuery(identifier, sql, mapper, parameters, binders)
                }
            }
            val store = MeasurementEditStore(PrototypeDatabase(driver)) { 20 }
            val document = store.load(fixture.project, fixture.id)
            val collector = launch(Dispatchers.Default) { store.observePoints(document).collect {} }
            try {
                assertTrue(entered.await(10, TimeUnit.SECONDS))
                val closing = async(Dispatchers.Default) { store.closeAndAwaitPointReads() }
                delay(200)
                assertFalse(closing.isCompleted)
                release.countDown(); withTimeout(10_000) { closing.await() }
                assertEquals(PointOverlayState.Unavailable, store.observePoints(document).first())
                assertEquals(1, reads.get())
            } finally { release.countDown(); collector.cancelAndJoin(); store.closeAndAwaitPointReads() }
        }
    }
    @Test fun acceptedMoveDrainsBeforeSessionCloseAndOldModelCannotWrite(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver); val db = PrototypeDatabase(driver)
            val f = PointPlacementProof.fixture(db)
            val repo = PointPlacementRepository(db)
            val point = repo.addPoint(f.element.version, f.contourVersion, 1000, 1000, 10)
            val entered = CountDownLatch(1)
            val release = CountDownLatch(1)
            val finished = CountDownLatch(1)
            val closingStarted = CountDownLatch(1)
            val failure = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)
            val store = MeasurementEditStore(db) {
                entered.countDown()
                check(release.await(15, TimeUnit.SECONDS))
                20L
            }
            val model = MeasurementEditModel(store, store.load(f.project, f.id))
            model.selectPoint(point.uuid)
            model.beginPointDrag(point.uuid)
            model.previewPointDrag(1800.0, 1500.0)
            model.finishPointDrag()
            assertTrue(model.state.value.dirty)
            assertEquals(PointPositionMm(1800, 1500), model.displayPoints().single().let { PointPositionMm(it.xMm, it.yMm) })
            assertEquals(point, repo.find(point.uuid), "Drag must remain local until Save")
            val save = async(start = CoroutineStart.UNDISPATCHED) { model.saveInWorkspace() }
            val closer = Thread {
                try {
                    runBlocking {
                        store.closePointReads()
                        closingStarted.countDown()
                        store.closeAndAwaitPointReads()
                    }
                } catch (error: Throwable) { failure.set(error) }
                finally { finished.countDown() }
            }
            try {
                assertTrue(entered.await(10, TimeUnit.SECONDS))
                assertTrue(model.state.value.saving)
                assertFalse(model.saveInWorkspace())
                model.beginPointDrag(point.uuid)
                assertNull(model.state.value.drag)
                assertEquals(point, repo.find(point.uuid))
                closer.start()
                assertTrue(closingStarted.await(10, TimeUnit.SECONDS))
                assertFalse(finished.await(200, TimeUnit.MILLISECONDS))
                release.countDown()
                assertTrue(finished.await(10, TimeUnit.SECONDS))
                failure.get()?.let { throw AssertionError("Move close-drain failed", it) }
                assertTrue(withTimeout(10_000) { save.await() }, model.state.value.error)
                val moved = assertNotNull(repo.find(point.uuid))
                assertEquals(PointPositionMm(1800, 1500), PointPositionMm(moved.xMm, moved.yMm))
                assertEquals(PointPrecision.APPROXIMATE, moved.precision)
                assertEquals(1000L, MeasurementElementRepository(db).find(f.element.uuid)?.placedQuantityMilli)
                assertEquals(PointOverlayState.Unavailable, model.observePoints().first())
                model.selectPoint(point.uuid)
                model.beginPointDrag(point.uuid)
                model.previewPointDrag(2000.0, 2000.0)
                model.finishPointDrag()
                assertFalse(model.saveInWorkspace(), "Closed session cannot commit staged changes")
                assertEquals(moved, repo.find(point.uuid))
            } finally {
                release.countDown()
                closer.join(10_000)
                store.closeAndAwaitPointReads()
            }
        }
    }
    @Test fun sharedMoveAndEditorReadOnlyContracts(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver); driver.execute(null, "PRAGMA foreign_keys=ON", 0)
            PointPositionProof.run(driver)
        }
    }
    @Test fun currentPointMoveDeleteRace() = runBlocking {
        PointPositionFileProof.run { JdbcSqliteDriver("jdbc:sqlite:${it.absolutePath}") }
    }

    // Archived pre-v21 upgrade proof.
    @kotlin.test.Ignore
    @Test fun v8RollbackReopenAndConcurrentMoveDelete() = runBlocking {
        PointPositionFileProof.run(historical = true) { JdbcSqliteDriver("jdbc:sqlite:${it.absolutePath}") }
    }

    @Test fun sessionMoveUndoRedoDirtyBackAndStaleHistory(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver); val db = PrototypeDatabase(driver)
            val f = PointPlacementProof.fixture(db)
            val repo = PointPlacementRepository(db)
            val p = repo.addPoint(f.element.version, f.contourVersion, 1000, 1000, 10)
            var now = 20L
            val store = MeasurementEditStore(db) { now++ }
            val model = MeasurementEditModel(store, store.load(f.project, f.id))
            fun position() = model.displayPoints().single().let { PointPositionMm(it.xMm, it.yMm) }
            fun drag(x: Double, y: Double) {
                model.selectPoint(p.uuid)
                model.beginPointDrag(p.uuid)
                model.previewPointDrag(x, y)
                model.finishPointDrag()
            }
            try {
                model.selectPoint(p.uuid)
                model.beginPointDrag(p.uuid)
                model.previewPointDrag(1800.0, 1300.0)
                assertEquals(p, repo.find(p.uuid))
                model.cancelPointDrag()
                assertEquals(PointPositionMm(1000, 1000), position())
                assertFalse(model.state.value.dirty)
                drag(1800.0, 1300.0)
                assertEquals(PointPositionMm(1800, 1300), position())
                assertTrue(model.state.value.canUndo)
                assertEquals(p, repo.find(p.uuid))
                model.undo()
                assertEquals(PointPositionMm(1000, 1000), position())
                assertTrue(model.state.value.canRedo)
                assertFalse(model.state.value.dirty)
                model.redo()
                assertEquals(PointPositionMm(1800, 1300), position())
                assertTrue(model.state.value.canUndo)
                assertEquals(p, repo.find(p.uuid))

                model.selectPoint(p.uuid)
                model.openWorkspaceCoordinates(WorkspaceCoordinatesKind.POINT)
                model.changeWorkspaceCoordinate(0, "2,")
                model.changeWorkspaceCoordinate(1, "1.5")
                val incomplete = assertNotNull(model.state.value.coordinates)
                assertEquals("2,", incomplete.values[0])
                assertNull(incomplete.millimetres())
                assertFalse(model.canSaveMountingDraft())
                model.applyWorkspaceCoordinates()
                assertEquals(incomplete, model.state.value.coordinates)
                var exited = false
                model.requestExit { exited = true }
                assertFalse(exited)
                assertTrue(model.state.value.exitRequested)
                model.continueEditing()
                assertFalse(model.state.value.exitRequested)
                assertEquals(incomplete, model.state.value.coordinates)
                model.changeWorkspaceCoordinate(0, "2,5")
                model.applyWorkspaceCoordinates()
                assertNull(model.state.value.coordinates)
                assertEquals(PointPositionMm(2500, 1500), position())
                // Free Cartesian edits are approximate. Only measured mounting anchors are exact.
                assertEquals(PointPrecision.APPROXIMATE, model.displayPoints().single().precision)
                assertEquals(p, repo.find(p.uuid))
                model.openMounting()
                val anchor = WallAnchor(WallAnchor.Kind.ALONG_INWARD, model.draftWalls().first().uuid, null, 2500, 1500)
                model.stagePoint(p.uuid, PointMountingEdit(anchor = anchor))
                assertEquals(PointPrecision.EXACT, model.displayPoints().single().precision)
                assertEquals(anchor, model.displayPoints().single().mounting.anchor)
                assertTrue(model.saveInWorkspace(), model.state.value.error)
                val measured = assertNotNull(repo.find(p.uuid))
                assertEquals(PointPrecision.EXACT, measured.precision)
                assertEquals(anchor, measured.mounting.anchor)
                assertFalse(model.state.value.canUndo)
                assertFalse(model.state.value.canRedo)

                drag(2500.1, 1500.1)
                assertEquals(PointPositionMm(2500, 1500), position())
                assertEquals(PointPrecision.APPROXIMATE, model.displayPoints().single().precision)
                assertEquals(measured, repo.find(p.uuid))
                assertTrue(model.saveInWorkspace(), model.state.value.error)
                val live = assertNotNull(repo.find(p.uuid))
                assertEquals(PointPrecision.APPROXIMATE, live.precision)
                assertEquals(2500L, live.xMm)
                assertNull(live.mounting.anchor)

                // A competing move invalidates the baseline, not the user's local draft.
                drag(2400.0, 1400.0)
                val pending = model.state.value.pointEdits
                val element = assertNotNull(MeasurementElementRepository(db).find(f.element.uuid))
                val contour = assertNotNull(MeasurementRepository(db).find(f.id)).updatedAt
                repo.movePoint(element.version, live, contour, 2600, 1600, PointPrecision.EXACT, 30)
                val newer = assertNotNull(repo.find(p.uuid))
                assertFalse(model.saveInWorkspace())
                assertEquals(MeasurementEditProblem.CONFLICT, model.state.value.problem)
                assertTrue(model.state.value.conflict)
                assertEquals(pending, model.state.value.pointEdits)
                assertEquals(newer, repo.find(p.uuid))
                model.undo()
                model.redo()
                assertEquals(newer, repo.find(p.uuid), "Local history cannot overwrite a concurrent move")
                assertFalse(model.saveInWorkspace())
                model.reload()
                assertFalse(model.state.value.conflict)
                assertFalse(model.state.value.dirty)
                assertFalse(model.state.value.canUndo)
                assertFalse(model.state.value.canRedo)
                assertEquals(PointPositionMm(2600, 1600), position())
                model.undo()
                model.redo()
                assertEquals(newer, repo.find(p.uuid))
                assertEquals(1000L, MeasurementElementRepository(db).find(f.element.uuid)?.placedQuantityMilli)
            } finally { store.closeAndAwaitPointReads() }
        }
    }

}

object PointPositionFileProof {
    suspend fun run(historical: Boolean = false, open: (File) -> SqlDriver) {
        if (historical) {
        for (populated in listOf(false, true)) {
            val file = Files.createTempFile("point-v8-", ".db").toFile()
            try {
                PointPositionMigrationProof.lifecycle(PriceCatalogSchema, populated) { schema ->
                    val driver = open(file)
                    try {
                        driver.execute(null, "PRAGMA busy_timeout=15000", 0)
                        if (schema === PriceCatalogSchema) openDesktopPriceCatalog(driver, true)
                        else PrototypeDatabase(driver).transaction {
                            val old = PriceNameUniquenessProof.scalar(driver, "PRAGMA user_version")
                            if (old == 0L) schema.create(driver) else if (old < schema.version) schema.migrate(driver, old, schema.version)
                            driver.execute(null, "PRAGMA user_version=${schema.version}", 0)
                        }
                        driver
                    } catch (failure: Throwable) { driver.close(); throw failure }
                }
            } finally { file.delete() }
        }
        return
        }
        val file = Files.createTempFile("point-move-race-", ".db").toFile()
        val pool = Executors.newFixedThreadPool(2)
        try {
            val f = open(file).use { driver -> openDesktopPriceCatalog(driver, false); PointPlacementProof.fixture(PrototypeDatabase(driver)) }
            val point = open(file).use { PointPlacementRepository(PrototypeDatabase(it)).addPoint(f.element.version, f.contourVersion, 1000, 1000, 10) }
            fun current() = open(file).use { MeasurementElementRepository(PrototypeDatabase(it)).find(f.element.uuid)!! }
            fun race(left: (PrototypeDatabase) -> Any, right: (PrototypeDatabase) -> Any): List<Result<Any>> {
                val ready = CountDownLatch(2); val start = CountDownLatch(1)
                val futures = listOf(left, right).map { action -> pool.submit<Result<Any>> {
                    open(file).use { driver ->
                        driver.execute(null, "PRAGMA busy_timeout=15000", 0)
                        ready.countDown(); check(start.await(20, TimeUnit.SECONDS))
                        runCatching { action(PrototypeDatabase(driver)) }
                    }
                } }
                assertTrue(ready.await(20, TimeUnit.SECONDS)); start.countDown()
                return futures.map { it.get(30, TimeUnit.SECONDS) }
            }
            val element = current()
            val results = race(
                { PointPlacementRepository(it).movePoint(element.version, point, f.contourVersion, 1500, 1500, PointPrecision.EXACT, 20, "same-move") },
                { PointPlacementRepository(it).movePoint(element.version, point, f.contourVersion, 1500, 1500, PointPrecision.EXACT, 20, "same-move") })
            assertTrue(results.all { it.isSuccess }); assertEquals(results[0].getOrThrow(), results[1].getOrThrow())
            val moved = (results[0].getOrThrow() as PointMoveResult).point
            val next = current()
            val deletes = race(
                { PointPlacementRepository(it).movePoint(next.version, moved, f.contourVersion, 1800, 1500, PointPrecision.APPROXIMATE, 30) },
                { PointPlacementRepository(it).removePoint(next.version, moved, 30) })
            assertEquals(1, deletes.count { it.isSuccess })
            assertIs<PointPlacementFailure.StaleVersion>(deletes.single { it.isFailure }.exceptionOrNull())
            open(file).use { driver ->
                val db = PrototypeDatabase(driver); openDesktopPriceCatalog(driver, true)
                val points = PointPlacementRepository(db).forMeasurement(f.element.measurementUuid)
                assertEquals(points.size * 1000L, current().placedQuantityMilli)
                verifyPointPlacementStructure(driver)
            }
        } finally { pool.shutdownNow(); pool.awaitTermination(30, TimeUnit.SECONDS); file.delete() }
    }
}
