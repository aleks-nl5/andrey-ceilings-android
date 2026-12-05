package com.andreyceilings.shared.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.measurement.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.*

class MeasurementCreateStoreTest {
    @Test fun exitGuardKeepsSlowAtomicSaveVisibleAndDeliversItsOneResult(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PrototypeDatabase.Schema.create(driver)
            MeasurementCreateNavigationProof.run(driver)
            MeasurementCreateNavigationProof.run(driver, global = true)
        }
    }

    @Test fun sharedCreationProofCoversShapesPrecisionReturningIdFlowAndFailurePaths(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PrototypeDatabase.Schema.create(driver)
            MeasurementCreatePersistenceProof.run(PrototypeDatabase(driver))
        }
    }

    @Test fun unavailableDatabaseDoesNotReportSuccessAndRollsBackFailedInsert(): Unit = runBlocking {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        PrototypeDatabase.Schema.create(driver)
        val db = PrototypeDatabase(driver)
        val project = ProjectRepository(db).createReturningId(null, "P", createdAt = 1)
        val store = MeasurementEditStore(db) { 2 }
        val draft = MeasurementCreateFixtures.draft(project, "polygon", MeasurementPrecision.ONE_MILLIMETER)
        // An actual SQLite insert failure after the parent check leaves no partial row.
        driver.execute(null, "CREATE TRIGGER reject_measurement BEFORE INSERT ON room_measurements BEGIN SELECT RAISE(ABORT, 'test write failure'); END", 0)
        val failed = MeasurementEditModel(store, MeasurementEditDocument(0L, 0L, draft))
        assertFalse(failed.saveInWorkspace())
        assertNull(failed.state.value.createdId)
        assertFalse(failed.state.value.saving)
        assertEquals(MeasurementEditProblem.REJECTED, failed.state.value.problem)
        assertEquals(draft, failed.state.value.draft)
        assertTrue(MeasurementRepository(db).all().isEmpty())
        driver.execute(null, "DROP TRIGGER reject_measurement", 0)
        assertTrue(failed.saveInWorkspace(), failed.state.value.error)
        assertNotNull(failed.state.value.createdId)
        failed.delivered()
        assertEquals(1, MeasurementRepository(db).all().size)
        driver.close()
        val newDraft = MeasurementCreateFixtures.draft(project, "rectangle", MeasurementPrecision.ONE_MILLIMETER)
        val unavailable = MeasurementEditModel(store, MeasurementEditDocument(0L, 0L, newDraft))
        assertFalse(unavailable.saveInWorkspace())
        assertNull(unavailable.state.value.createdId)
        assertNotNull(unavailable.state.value.problem)
        assertEquals(newDraft, unavailable.state.value.draft)
        assertEquals(MeasurementCreateParent.Unavailable, store.observeCreateParent(project).first { it !is MeasurementCreateParent.Loading })
        val locked = MeasurementEditModel(null, MeasurementEditDocument(0L, 0L, newDraft))
        assertFalse(locked.saveInWorkspace())
        assertNull(locked.state.value.createdId)
        assertFalse(locked.state.value.saving)
        assertEquals(newDraft, locked.state.value.draft)
    }
}
