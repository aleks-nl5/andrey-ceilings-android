package com.andreyceilings.shared.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.andreyceilings.shared.measurement.*
import com.andreyceilings.shared.navigation.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.*

class PointPlacementSessionTest {
    @Test fun concurrentChangeToUnknownRejectsStagedPlacementAndRequiresReload(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver)
            val db = PrototypeDatabase(driver)
            val f = PointPlacementProof.fixture(db)
            val store = MeasurementEditStore(db) { 20L }
            val repo = MeasurementElementRepository(db)
            val points = PointPlacementRepository(db)
            try {
                val model = MeasurementEditModel(store, store.load(f.project, f.id))
                model.startWorkspacePlacement(f.element)
                assertEquals(f.element.uuid, model.state.value.pointElementUuid)
                val updated = repo.edit(f.element.version, "", f.element.approval, ElementQuantity.Unknown, 10)
                // A tap changes the workspace draft only; it is not an implicit database write.
                assertTrue(model.placeWorkspacePoint(1000, 1000))
                val pending = model.state.value.additions
                assertEquals(1, pending.points.size)
                assertTrue(points.forMeasurement(f.element.measurementUuid).isEmpty())
                assertFalse(model.saveInWorkspace())
                assertEquals(MeasurementEditProblem.CONFLICT, model.state.value.problem)
                assertTrue(model.state.value.conflict)
                assertEquals(pending, model.state.value.additions)
                assertTrue(points.forMeasurement(f.element.measurementUuid).isEmpty())
                assertEquals(updated, repo.find(f.element.uuid))
                assertFalse(model.saveInWorkspace(), "A stale capacity must not be retried blindly")

                model.reload()
                assertFalse(model.state.value.conflict)
                assertFalse(model.state.value.dirty)
                assertNull(model.state.value.pointElementUuid)
                val current = model.pointElements().single()
                assertEquals(ElementQuantity.Unknown, current.quantity)
                assertFalse(model.pointCanBePlaced(current.uuid))
                model.startWorkspacePlacement(current)
                assertNull(model.state.value.pointElementUuid)
                assertFalse(model.placeWorkspacePoint(1200, 1200))
                assertTrue(points.forMeasurement(f.element.measurementUuid).isEmpty())
                assertEquals(updated, repo.find(f.element.uuid))
            } finally { store.closeAndAwaitPointReads() }
        }
    }

    @Test fun acceptedPointWriteDrainsBeforeCloseAndCannotReplayInOldOrDifferentRoute(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver)
            val db = PrototypeDatabase(driver)
            val f = PointPlacementProof.fixture(db)
            val entered = CountDownLatch(1)
            val release = CountDownLatch(1)
            val finished = CountDownLatch(1)
            val closingStarted = CountDownLatch(1)
            val error = AtomicReference<Throwable?>(null)
            val store = MeasurementEditStore(db) {
                entered.countDown()
                check(release.await(15, TimeUnit.SECONDS))
                10L
            }
            val model = MeasurementEditModel(store, store.load(f.project, f.id))
            val points = PointPlacementRepository(db)
            model.startWorkspacePlacement(f.element)
            assertTrue(model.placeWorkspacePoint(1000, 1000))
            val staged = model.state.value.additions.points.values.single()
            assertTrue(points.forMeasurement(f.element.measurementUuid).isEmpty())
            val guard = MeasurementCreateNavigationGuard().also { it.bindEdit(model) }
            val nav = AppNavigationState().selectTab(AppRoute.OBJECTS)
                .openProject(f.project).openMeasurement(f.project, f.id).editMeasurement(f.project, f.id)
            val save = async(start = CoroutineStart.UNDISPATCHED) { model.saveInWorkspace() }
            val closer = Thread {
                try {
                    runBlocking {
                        // Reject new writes before signalling that shutdown has begun.
                        store.closePointReads()
                        closingStarted.countDown()
                        store.closeAndAwaitPointReads()
                    }
                } catch (failure: Throwable) { error.set(failure) }
                finally { finished.countDown() }
            }
            try {
                assertTrue(entered.await(10, TimeUnit.SECONDS))
                assertTrue(model.state.value.saving)
                repeat(10) { assertFalse(model.placeWorkspacePoint(1200, 1200)) }
                assertFalse(model.saveInWorkspace())
                assertEquals(listOf(staged.uuid), model.state.value.additions.points.keys.toList())
                assertTrue(guard.blocksExit(nav))
                assertEquals(nav, guard.transition(nav, nav.back()))
                assertEquals(nav, guard.transition(nav, nav.selectTab(AppRoute.PRICES)))
                val snapshot = model.snapshot()
                assertSame(model, MeasurementEditModel.restore(store, snapshot, f.project, f.id))
                closer.start()
                assertTrue(closingStarted.await(10, TimeUnit.SECONDS))
                assertFalse(finished.await(200, TimeUnit.MILLISECONDS), "Shutdown must drain the accepted workspace Save")
                release.countDown()
                assertTrue(finished.await(10, TimeUnit.SECONDS))
                error.get()?.let { throw AssertionError("Point close drain failed", it) }
                assertTrue(withTimeout(10_000) { save.await() }, model.state.value.error)
                val committed = points.forMeasurement(f.element.measurementUuid).single()
                assertEquals(staged.uuid, committed.uuid)
                assertEquals(PointPositionMm(1000, 1000), PointPositionMm(committed.xMm, committed.yMm))
                assertEquals(1000L, MeasurementElementRepository(db).find(f.element.uuid)?.placedQuantityMilli)
                assertEquals(PointOverlayState.Unavailable, model.observePoints().first())
                assertFalse(model.saveInWorkspace(), "Closed session cannot replay a write")
                val nextStore = MeasurementEditStore(db) { 20L }
                try {
                    val current = nextStore.load(f.project, f.id)
                    assertEquals(listOf(committed), current.placements.points)
                    assertNull(MeasurementEditModel.restore(nextStore, snapshot, f.project, f.id + 1))
                    val wrongParent = ProjectRepository(db).createReturningId(null, "Other parent", createdAt = 11)
                    assertFailsWith<MeasurementEditConflict> { nextStore.load(wrongParent, f.id) }
                    val wrongUuid = current.copy(draft = current.draft.copy(recordUuid = "wrong-old-uuid"))
                    assertEquals(PointOverlayState.Missing, withTimeout(10_000) {
                        nextStore.observePoints(wrongUuid).first { it !is PointOverlayState.Loading }
                    })
                    val recovered = assertNotNull(MeasurementEditModel.restore(nextStore, snapshot, f.project, f.id))
                    recovered.reconcile(keepEditing = true)
                    assertFalse(recovered.state.value.conflict, recovered.state.value.error)
                    assertFalse(recovered.state.value.dirty)
                    assertEquals(listOf(committed), points.forMeasurement(f.element.measurementUuid))
                    assertEquals(1000L, MeasurementElementRepository(db).find(f.element.uuid)?.placedQuantityMilli)
                } finally { nextStore.closeAndAwaitPointReads() }
            } finally {
                release.countDown()
                closer.join(10_000)
                store.closeAndAwaitPointReads()
            }
        }
    }
}
