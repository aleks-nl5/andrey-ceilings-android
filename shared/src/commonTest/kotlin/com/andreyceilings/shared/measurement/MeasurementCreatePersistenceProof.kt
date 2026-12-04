package com.andreyceilings.shared.measurement

import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.db.*
import com.andreyceilings.shared.navigation.*
import com.andreyceilings.shared.objects.ObjectsClientsStore
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlin.test.*

/** Runs against both real Windows JDBC SQLCipher and iOS Simulator SQLCipher. */
object MeasurementCreatePersistenceProof {
    suspend fun run(database: PrototypeDatabase): Long = coroutineScope {
        val projects = ProjectRepository(database)
        val measurements = MeasurementRepository(database)
        val parent = projects.createReturningId(null, "CMP create parent", createdAt = 100)
        val sibling = projects.createReturningId(null, "Other parent", createdAt = 101)
        val store = MeasurementEditStore(database) { 200 }
        fun editor(draft: MeasurementCreateDraft) = MeasurementEditModel(store, MeasurementEditDocument(0L, 0L, draft))
        val objects = ObjectsClientsStore(database) { 201 }
        val counts = Channel<Int>(Channel.UNLIMITED)
        val observer = launch { objects.observeProjectDetails(parent).collect { counts.send(it.measurements.size) } }
        suspend fun awaitCount(expected: Int) = withTimeout(10_000) {
            while (counts.receive() != expected) { /* SQLDelight may conflate intermediate notifications. */ }
        }
        try {
            awaitCount(0)
            var count = 0
            for (precision in MeasurementPrecision.entries) for (shape in listOf("rectangle", "l_shaped", "polygon")) {
                val draft = MeasurementCreateFixtures.draft(parent, shape, precision)
                val model = editor(draft)
                coroutineScope { repeat(8) { launch { model.saveInWorkspace() } } }
                val id = assertNotNull(model.state.value.createdId, model.state.value.error)
                assertTrue(model.state.value.saved)
                assertFalse(model.saveInWorkspace())
                assertEquals(id, model.state.value.createdId)
                assertEquals(++count, measurements.forProject(parent).size)
                awaitCount(count)
                val row = assertNotNull(measurements.find(id))
                assertEquals(parent, row.projectId)
                assertEquals(draft.name.trim(), row.name)
                assertEquals("Примітки", row.notes)
                assertEquals(200L, row.createdAt)
                assertTrue(row.updatedAt > row.createdAt, "Creation includes a committed workspace operation")
                assertTrue(Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}").matches(row.uuid))
                assertEquals(validateMeasurementCreate(draft).geometry, MeasurementGeometryCodec.read(row.drawingJson))
                val live = assertIs<com.andreyceilings.shared.livepricing.PricingReadResult.Loaded>(
                    com.andreyceilings.shared.livepricing.LivePricingReader(database).read(parent, row.uuid))
                assertEquals(live.source.geometry.vertices.size, live.source.walls.size)
                assertFalse(live.buildPreview().fatalProblems.any { it.code == com.andreyceilings.shared.livepricing.PricingProblemCode.INVALID_SOURCE })
                val snapshot = model.snapshot()
                model.delivered()
                val afterProcessRestore = assertNotNull(MeasurementEditModel.restore(
                    MeasurementEditStore(database) { 999 }, snapshot, parent, 0L))
                assertNull(afterProcessRestore.state.value.createdId)
                afterProcessRestore.reconcile() // Read the committed operation; never replay Save.
                assertEquals(id, afterProcessRestore.state.value.createdId, afterProcessRestore.state.value.error)
                assertTrue(afterProcessRestore.state.value.saved)
                assertFalse(afterProcessRestore.saveInWorkspace())
                afterProcessRestore.delivered()
                assertEquals(count, measurements.forProject(parent).size)
                assertEquals(row, measurements.find(id), "Receipt recovery cannot mutate the committed row")
                val changedRestored = editor(draft.copy(name = "Changed after restore"))
                assertFalse(changedRestored.saveInWorkspace())
                assertNull(changedRestored.state.value.createdId)
                assertTrue(changedRestored.state.value.conflict, changedRestored.state.value.error)
                assertEquals(row, measurements.find(id))
                val route = AppNavigationState().selectTab(AppRoute.OBJECTS).openProject(parent).createMeasurement(parent)
                    .measurementCreatedInEditor(parent, id)
                assertEquals(MeasurementEdit(parent, id), route.measurementEdit)
                assertNull(route.measurementCreate)
                assertEquals(parent, route.back().projectDetails?.projectId)
                val details = assertIs<MeasurementDetailsState.Loaded>(MeasurementDetailsStore(database)
                    .observe(parent, id).first { it !is MeasurementDetailsState.Loading })
                assertEquals(shape, details.data.shape)
            }
            assertTrue(measurements.forProject(sibling).isEmpty())
            val valid = MeasurementCreateFixtures.draft(parent, "polygon", MeasurementPrecision.ONE_MILLIMETER)
            val invalid = editor(valid.reduce(MeasurementCreateIntent.SideLength(0, "")))
            assertFalse(invalid.saveInWorkspace())
            assertNull(invalid.state.value.createdId)
            val cancelled = editor(valid)
            cancelled.accept(MeasurementCreateIntent.Name("Unsaved draft"))
            var exited = false
            cancelled.requestExit { exited = true }
            assertTrue(cancelled.state.value.exitRequested)
            assertFalse(exited)
            cancelled.discardAndExit()
            assertTrue(exited)
            assertEquals(valid, cancelled.state.value.draft)
            assertNull(cancelled.state.value.createdId)
            val restored = assertNotNull(MeasurementEditModel.restore(store, editor(valid).snapshot(), parent, 0L))
            restored.reconcile()
            assertNull(restored.state.value.createdId)
            assertFalse(restored.state.value.saving)
            assertEquals(valid, restored.state.value.draft)
            assertEquals(count, measurements.forProject(parent).size, "Restore and Cancel never write")
            val deleted = projects.createReturningId(null, "Deleted before Save", createdAt = 300)
            val missing = editor(valid.copy(projectId = deleted))
            projects.delete(deleted)
            assertFalse(missing.saveInWorkspace())
            assertNull(missing.state.value.createdId)
            assertNotNull(missing.state.value.problem)
            assertEquals(MeasurementCreateParent.Missing, store.observeCreateParent(deleted).first { it !is MeasurementCreateParent.Loading })
            assertTrue(measurements.forProject(deleted).isEmpty())
            assertEquals(count, measurements.forProject(parent).size)
            parent
        } finally { observer.cancel(); counts.close() }
    }
}
