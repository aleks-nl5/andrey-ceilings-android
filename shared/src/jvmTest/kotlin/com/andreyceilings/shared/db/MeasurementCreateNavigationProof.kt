package com.andreyceilings.shared.db

import app.cash.sqldelight.db.SqlDriver
import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.measurement.*
import com.andreyceilings.shared.navigation.*
import kotlinx.coroutines.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.*

/** Current workspace: pause an accepted Save before entering the database transaction. */
object MeasurementCreateNavigationProof {
    suspend fun run(driver: SqlDriver, global: Boolean = false): Unit = coroutineScope {
        val db = PrototypeDatabase(driver)
        val project = ProjectRepository(db).createReturningId(null, "Navigation parent", createdAt = 1)
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val store = MeasurementEditStore(db) {
            entered.countDown()
            check(release.await(15, TimeUnit.SECONDS)) { "Test did not release accepted write" }
            2L
        }
        val draft = MeasurementCreateFixtures.draft(project, "rectangle", MeasurementPrecision.ONE_CENTIMETER)
        val model = MeasurementEditModel(store, MeasurementEditDocument(0L, 0L, draft))
        val guard = MeasurementCreateNavigationGuard().also { it.bindEdit(model) }
        val parent = if (global) AppNavigationState().requestQuickCreate(AppQuickCreate.MEASUREMENT)
            else AppNavigationState().selectTab(AppRoute.OBJECTS).openProject(project)
        val route = parent.createMeasurement(project)
        assertEquals(MeasurementCreate(project), route.measurementCreate)
        val save = launch(start = CoroutineStart.UNDISPATCHED) { model.saveInWorkspace() }
        var inFlightSnapshot = ""
        try {
            assertTrue(entered.await(10, TimeUnit.SECONDS))
            assertTrue(model.state.value.saving)
            assertTrue(guard.blocksExit(route))
            inFlightSnapshot = model.snapshot()
            val restored = assertNotNull(MeasurementEditModel.restore(store, inFlightSnapshot, project, 0L))
            assertSame(model, restored, "Activity restore must reattach the in-flight Save")
            guard.unbindEdit(model)
            assertTrue(guard.blocksExit(route), "A transient Activity/session loading gap cannot unlock Back")
            guard.bindEdit(restored)
            val attempts = listOf(route.back(), route.selectTab(AppRoute.PRICES),
                route.navigate(AppRoute.DASHBOARD), route.replace(AppRoute.MEASUREMENTS),
                route.openProject(project + 1), route.openMeasurement(project, 999),
                route.requestQuickCreate(AppQuickCreate.OBJECT))
            attempts.forEach { assertEquals(route, guard.transition(route, it)) }
            var closed = false
            guard.requestClose { closed = true }
            assertFalse(closed)
            model.discardAndExit()
            assertTrue(model.state.value.saving)
            assertFalse(model.saveInWorkspace(), "A second tap must not queue another transaction")
        } finally { release.countDown() }
        withTimeout(10_000) { save.join() }
        val id = assertNotNull(model.state.value.createdId, model.state.value.error)
        assertTrue(model.state.value.saved)
        assertTrue(guard.blocksExit(route), "Guard also covers commit to onCreated delivery")
        assertEquals(route, guard.transition(route, route.back()))
        assertEquals(route, guard.transition(route, route.openMeasurement(project, id + 1)))
        val editor = guard.transition(route, route.measurementCreatedInEditor(project, id))
        assertEquals(MeasurementEdit(project, id), editor.measurementEdit)
        assertNull(editor.measurementCreate)
        assertFalse(guard.blocksExit(editor))
        model.delivered()
        assertNull(store.retained(model.token), "Delivered results release their session model")
        assertEquals(editor.back(), guard.transition(editor, editor.back()))
        assertFalse(model.saveInWorkspace())
        val committed = assertNotNull(MeasurementRepository(db).find(id))
        assertEquals(2L, committed.createdAt)
        assertTrue(committed.updatedAt > committed.createdAt)
        val processRestored = assertNotNull(MeasurementEditModel.restore(MeasurementEditStore(db) { 99 },
            inFlightSnapshot, project, 0L))
        processRestored.reconcile()
        assertEquals(id, processRestored.state.value.createdId, processRestored.state.value.error)
        assertTrue(processRestored.state.value.saved, "Restore reads the committed receipt instead of replaying Save")
        processRestored.delivered()
        assertEquals(id, MeasurementRepository(db).forProject(project).single().id)
        assertEquals(committed, MeasurementRepository(db).find(id), "Receipt recovery must not change the stored row")
        guard.unbindEdit(model)

        val failedDraft = MeasurementCreateFixtures.draft(project, "rectangle", MeasurementPrecision.ONE_CENTIMETER)
        val failed = MeasurementEditModel(MeasurementEditStore(db) { 3 }, MeasurementEditDocument(0L, 0L, failedDraft))
        failed.accept(MeasurementCreateIntent.Name("Unsaved navigation draft"))
        guard.bindEdit(failed)
        driver.execute(null, "CREATE TRIGGER reject_navigation_creation BEFORE INSERT ON room_measurements BEGIN SELECT RAISE(ABORT, 'test write failure'); END", 0)
        try {
            assertFalse(failed.saveInWorkspace())
            assertNotNull(failed.state.value.problem)
            assertFalse(guard.blocksExit(route), "A rejected write must not leave the saving guard locked")
            assertEquals(route, guard.transition(route, route.back()))
            assertTrue(failed.state.value.exitRequested, "Dirty draft requires explicit discard")
            failed.continueEditing()
            var approved: AppNavigationState? = null
            assertEquals(route, guard.transition(route, route.selectTab(AppRoute.PRICES)) { approved = it })
            failed.discardAndExit()
            assertEquals(route.selectTab(AppRoute.PRICES), approved)
            assertEquals(id, MeasurementRepository(db).forProject(project).single().id)
        } finally {
            driver.execute(null, "DROP TRIGGER reject_navigation_creation", 0)
            guard.unbindEdit(failed)
        }
    }
}
