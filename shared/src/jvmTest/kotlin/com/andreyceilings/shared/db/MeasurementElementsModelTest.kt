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

class MeasurementElementsModelTest {
    @Test fun pausedWriteSurvivesReattachmentAndBlocksAllExitsAndDuplicateSave(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver)
            val db = PrototypeDatabase(driver)
            val (p, id) = workspace(db)
            val entered = CountDownLatch(1)
            val release = CountDownLatch(1)
            val store = MeasurementEditStore(db) {
                entered.countDown()
                check(release.await(15, TimeUnit.SECONDS))
                3L
            }
            val model = MeasurementEditModel(store, store.load(p, id))
            val guard = MeasurementCreateNavigationGuard().also { it.bindEdit(model) }
            val nav = AppNavigationState().selectTab(AppRoute.OBJECTS).openProject(p)
                .openMeasurement(p, id).editMeasurement(p, id)
            val item = catalogItem(store)
            model.addCatalogWork(item, ElementQuantity.Exact(1000), place = false)
            val draft = model.workspaceWorks().single()
            val repo = MeasurementElementRepository(db)
            assertNull(repo.find(draft.uuid))
            val save = async(start = CoroutineStart.UNDISPATCHED) { model.saveInWorkspace() }
            try {
                assertTrue(entered.await(10, TimeUnit.SECONDS))
                assertTrue(model.state.value.saving)
                guard.unbindEdit(model)
                assertTrue(guard.blocksExit(nav))
                val restored = assertNotNull(MeasurementEditModel.restore(store, model.snapshot(), p, id))
                assertSame(model, restored)
                guard.bindEdit(restored)
                for (destination in listOf(nav.back(), nav.selectTab(AppRoute.PRICES),
                    nav.openMeasurement(p, id + 1), nav.requestQuickCreate(AppQuickCreate.OBJECT))) {
                    assertEquals(nav, guard.transition(nav, destination))
                }
                var closed = false
                guard.requestClose { closed = true }
                assertFalse(closed)
                model.requestExit { closed = true }
                model.discardAndExit()
                assertFalse(closed)
                assertFalse(model.editWorkspaceQuantity(draft.uuid, ElementQuantity.Exact(2000)))
                model.addCatalogWork(item, ElementQuantity.Exact(2000), place = false)
                model.undo()
                assertFalse(model.saveInWorkspace())
                assertEquals(listOf(draft), model.workspaceWorks())
                assertNull(repo.find(draft.uuid))
            } finally { release.countDown() }
            assertTrue(withTimeout(10_000) { save.await() }, model.state.value.error)
            assertEquals(listOf(draft.uuid), repo.active().map { it.uuid })
            assertEquals(draft.quantity, repo.find(draft.uuid)?.quantity)
            assertFalse(model.state.value.dirty)
            assertNull(store.retained(model.token))
            assertEquals(nav.back(), guard.transition(nav, nav.back()))
            // Current workspace keeps uncommitted changes in the editor, not in the database.
            model.addCatalogWork(item, ElementQuantity.Exact(2000), place = false)
            val privateId = model.state.value.additions.elements.keys.single()
            assertTrue(model.state.value.dirty)
            store.closeAndAwaitPointReads()
            assertEquals(PointOverlayState.Unavailable, model.observePoints().first())
            assertFalse(model.saveInWorkspace())
            assertNull(repo.find(privateId))
            val nextSession = MeasurementEditStore(db) { 4L }
            try {
                val reopened = MeasurementEditModel(nextSession, nextSession.load(p, id))
                assertFalse(reopened.state.value.dirty)
                assertEquals(listOf(draft.uuid), reopened.workspaceWorks().map { it.uuid })
            } finally { nextSession.closeAndAwaitPointReads() }
        }
    }

    @Test fun unavailableCreateFreezesPayloadAndRetryReusesCallerUuid(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver)
            val db = PrototypeDatabase(driver)
            val (p, id) = workspace(db)
            var unavailable = true
            val store = MeasurementEditStore(db) {
                if (unavailable) throw IllegalStateException("Sensitive internal database detail")
                3L
            }
            try {
                val model = MeasurementEditModel(store, store.load(p, id))
                val item = catalogItem(store)
                model.addCatalogWork(item, ElementQuantity.Exact(1000), place = false)
                val draft = model.workspaceWorks().single()
                val repo = MeasurementElementRepository(db)
                assertFalse(model.saveInWorkspace())
                assertTrue(model.state.value.uncertain)
                assertEquals(MeasurementEditProblem.SAVE_UNCERTAIN, model.state.value.problem)
                assertFalse(checkNotNull(model.state.value.error).contains("Sensitive"))
                assertNull(repo.find(draft.uuid))
                val retained = assertNotNull(MeasurementEditModel.restore(store, model.snapshot(), p, id))
                assertSame(model, retained)
                assertFalse(model.editWorkspaceQuantity(draft.uuid, ElementQuantity.Exact(2000)))
                model.addCatalogWork(item, ElementQuantity.Exact(2000), place = false)
                assertEquals(listOf(draft), model.workspaceWorks())
                unavailable = false
                assertTrue(model.saveInWorkspace(), model.state.value.error)
                assertFalse(model.state.value.uncertain)
                assertFalse(model.state.value.dirty)
                assertEquals(listOf(draft.uuid), repo.active().map { it.uuid })
                assertEquals(draft.quantity, repo.find(draft.uuid)?.quantity)
            } finally { store.closeAndAwaitPointReads() }
        }
    }

    @Test fun deletedPickerSelectionRetainsDraftAndStaleDeleteCannotRemoveNewerRow(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver)
            val db = PrototypeDatabase(driver)
            val (p, id) = workspace(db)
            val store = MeasurementEditStore(db) { 10L }
            val repo = MeasurementElementRepository(db)
            val prices = PriceRepository(db)
            try {
                val model = MeasurementEditModel(store, store.load(p, id))
                val selected = catalogItem(store)
                val item = prices.all().single { it.uuid == selected.uuid }
                model.addCatalogWork(selected, ElementQuantity.Exact(1000), place = false)
                val pending = model.workspaceWorks().single()
                prices.updateConfigured(item, item.groupUuid, "Renamed while picking", item.unit,
                    selected.mode, selected.placementKind, item.price, 4)
                assertFalse(model.saveInWorkspace())
                assertEquals(MeasurementEditProblem.CONFLICT, model.state.value.problem)
                assertTrue(model.state.value.conflict)
                assertTrue(model.state.value.dirty)
                assertEquals(pending, model.state.value.additions.elements[pending.uuid])
                assertNull(repo.find(pending.uuid))
                // Explicit reload discards the obsolete draft, not an automatic write or reselection.
                model.reload()
                assertFalse(model.state.value.conflict)
                assertTrue(model.workspaceWorks().isEmpty())
                assertNull(repo.find(pending.uuid))
                val refreshed = catalogItem(store)
                model.addCatalogWork(refreshed, ElementQuantity.Exact(1000), place = false)
                val deletedPending = model.workspaceWorks().single()
                prices.delete(item.id)
                assertFalse(model.saveInWorkspace())
                assertTrue(model.state.value.conflict)
                assertEquals(deletedPending, model.state.value.additions.elements[deletedPending.uuid])
                assertNull(repo.find(deletedPending.uuid))
                model.reload()
                assertFalse(model.state.value.dirty)
                assertTrue(model.workspaceWorks().isEmpty())

                // The actual workspace also displays existing legacy wishes as work rows.
                val wish = repo.createWish(model.state.value.draft.recordUuid, "Stale delete", 5)
                model.reload()
                assertEquals(wish, model.workspaceWorks().single())
                model.deleteWorkspaceWork(wish.uuid)
                assertEquals(wish.version, model.state.value.additions.removedWorks[wish.uuid])
                val newer = repo.edit(wish.version, "New note", wish.approval, wish.quantity, 6)
                assertFalse(model.saveInWorkspace())
                assertEquals(MeasurementEditProblem.CONFLICT, model.state.value.problem)
                assertTrue(model.state.value.conflict)
                assertEquals(wish.version, model.state.value.additions.removedWorks[wish.uuid])
                assertEquals(newer, repo.find(wish.uuid))
                model.reload()
                assertEquals(newer, model.workspaceWorks().single())
                assertFalse(model.state.value.dirty)
                assertEquals(newer, repo.find(wish.uuid))
            } finally { store.closeAndAwaitPointReads() }
        }
    }

    @Test fun concurrentPlacementChangeRequiresExplicitReselectionForCreate(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver)
            val db = PrototypeDatabase(driver)
            val (project, measurement) = workspace(db)
            val repo = MeasurementElementRepository(db)
            val prices = PriceRepository(db)
            val store = MeasurementEditStore(db) { 10L }
            try {
                val model = MeasurementEditModel(store, store.load(project, measurement))
                val selected = catalogItem(store)
                val before = prices.all().single { it.uuid == selected.uuid }
                val replacement = com.andreyceilings.shared.prices.PlacementKind.POINT
                assertNotEquals(replacement, selected.placementKind)
                model.addCatalogWork(selected, ElementQuantity.Exact(1000), place = false)
                val pending = model.workspaceWorks().single()
                prices.updateConfigured(before, before.groupUuid, before.title, before.unit, selected.mode,
                    replacement, before.price, 4)
                assertFalse(model.saveInWorkspace())
                assertEquals(MeasurementEditProblem.CONFLICT, model.state.value.problem)
                assertTrue(model.state.value.conflict)
                assertEquals(pending, model.state.value.additions.elements[pending.uuid])
                assertNull(repo.find(pending.uuid), "A changed placement snapshot must not be silently accepted")
                assertFalse(model.saveInWorkspace(), "Conflict must not allow blind retry")
                model.reload()
                assertFalse(model.state.value.conflict)
                assertTrue(model.workspaceWorks().isEmpty())
                val refreshed = catalogItem(store)
                assertEquals(replacement, refreshed.placementKind)
                assertEquals(selected.uuid, refreshed.uuid)
                model.addCatalogWork(refreshed, pending.quantity, place = false)
                val explicit = model.workspaceWorks().single()
                assertNotEquals(pending.uuid, explicit.uuid)
                assertTrue(model.saveInWorkspace(), model.state.value.error)
                assertNull(repo.find(pending.uuid))
                val created = assertNotNull(repo.find(explicit.uuid))
                assertEquals(replacement, (created.source as ElementSource.CatalogSelection).placementKind)
                assertEquals(pending.quantity, created.quantity)
                assertEquals(listOf(explicit.uuid), repo.active().map { it.uuid })
            } finally { store.closeAndAwaitPointReads() }
        }
    }

    // Wish linking is a retained repository operation, not a current picker action.
    // The active workspace's stale picker snapshot is covered by the Create conflict test above.
    @Test fun legacyLinkRepositoryUsesCurrentCatalogAndVersion(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver)
            val db = PrototypeDatabase(driver)
            val (project, measurement) = workspace(db)
            val repo = MeasurementElementRepository(db)
            val prices = PriceRepository(db)
            val editStore = MeasurementEditStore(db) { 10L }
            val selected = try { catalogItem(editStore) } finally { editStore.closeAndAwaitPointReads() }
            val row = assertNotNull(MeasurementRepository(db).find(measurement))
            assertEquals(project, row.projectId)
            val wish = repo.createWish(row.uuid, "Unlinked wish", 3, unit = "шт.", quantity = ElementQuantity.Exact(1000))
            val before = prices.all().single { it.uuid == selected.uuid }
            val replacement = com.andreyceilings.shared.prices.PlacementKind.POINT
            prices.updateConfigured(before, before.groupUuid, before.title, before.unit, selected.mode,
                replacement, before.price, 4)
            val newer = repo.edit(wish.version, "Other writer", wish.approval, wish.quantity, 5)
            val role = com.andreyceilings.shared.livepricing.BusinessRole.ADDITIONAL_WORK
            assertFailsWith<MeasurementElementFailure.StaleVersion> {
                repo.linkWishToCatalog(wish.version, selected.uuid, LinkQuantity.Keep, 6, role)
            }
            assertEquals(newer, repo.find(wish.uuid))
            val saved = repo.linkWishToCatalog(newer.version, selected.uuid, LinkQuantity.Keep, 6, role)
            assertEquals(wish.uuid, saved.uuid)
            assertEquals(replacement, (saved.source as ElementSource.CatalogSelection).placementKind)
            assertEquals(wish.quantity, saved.quantity)
            assertEquals(newer.note, saved.note)
            assertEquals(saved, repo.find(wish.uuid))
            val unlinked = repo.createWish(row.uuid, "Unavailable catalog", 7)
            prices.delete(before.id)
            assertFailsWith<MeasurementElementFailure.CatalogUnavailable> {
                repo.linkWishToCatalog(unlinked.version, selected.uuid, LinkQuantity.Keep, 8, role)
            }
            assertEquals(unlinked, repo.find(unlinked.uuid))
        }
    }

    @Test fun desktopSessionShutdownDrainsInFlightWriteBeforeDriverClose(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver)
            val db = PrototypeDatabase(driver)
            val (p, id) = workspace(db)
            val entered = CountDownLatch(1)
            val release = CountDownLatch(1)
            val closingStarted = CountDownLatch(1)
            val finished = CountDownLatch(1)
            val error = AtomicReference<Throwable?>(null)
            val store = MeasurementEditStore(db) {
                entered.countDown()
                check(release.await(15, TimeUnit.SECONDS))
                3L
            }
            val model = MeasurementEditModel(store, store.load(p, id))
            val item = catalogItem(store)
            model.addCatalogWork(item, ElementQuantity.Exact(1000), place = false)
            val draft = model.workspaceWorks().single()
            val save = async(start = CoroutineStart.UNDISPATCHED) { model.saveInWorkspace() }
            val closer = Thread {
                try { runBlocking {
                    closingStarted.countDown()
                    store.closeAndAwaitPointReads()
                } }
                catch (failure: Throwable) { error.set(failure) }
                finally { finished.countDown() }
            }
            try {
                assertTrue(entered.await(10, TimeUnit.SECONDS))
                closer.start()
                assertTrue(closingStarted.await(10, TimeUnit.SECONDS), "Shutdown thread did not reach the close call")
                assertFalse(finished.await(250, TimeUnit.MILLISECONDS), "Shutdown overtook an in-flight write")
                release.countDown()
                assertTrue(finished.await(10, TimeUnit.SECONDS), "Shutdown did not drain the write")
                error.get()?.let { throw AssertionError("Shutdown failed", it) }
                assertTrue(withTimeout(10_000) { save.await() }, model.state.value.error)
                val repo = MeasurementElementRepository(db)
                val committed = assertNotNull(repo.find(draft.uuid))
                assertEquals(listOf(draft.uuid), repo.active().map { it.uuid })
                assertEquals(PointOverlayState.Unavailable, model.observePoints().first())
                assertFalse(model.saveInWorkspace(), "Closed session must reject a late write")
                assertEquals(committed, repo.find(draft.uuid))
                assertEquals(1, repo.active().size)
            } finally {
                release.countDown()
                closer.join(10_000)
                store.closeAndAwaitPointReads()
            }
        }
    }

    private fun workspace(db: PrototypeDatabase): Pair<Long, Long> {
        val project = ProjectRepository(db).createReturningId(null, "Workspace elements", createdAt = 1)
        val draft = MeasurementCreateFixtures.draft(project, "rectangle",
            com.andreyceilings.shared.calculation.MeasurementPrecision.ONE_CENTIMETER)
        val id = MeasurementCreateStore(db) { 2L }.create(draft)
        val group = PriceGroupRepository(db).create("Workspace test works", 2L)
        PriceRepository(db).createInGroup("p11a.workspace.work", "Workspace test work", group, 10.0, 2L, "шт.",
            com.andreyceilings.shared.prices.QuantityMode.MANUAL, com.andreyceilings.shared.prices.PlacementKind.NONE)
        return project to id
    }

    private suspend fun catalogItem(store: MeasurementEditStore): ElementCatalogItem =
        store.placementCatalog().single { it.code == "p11a.workspace.work" }
}
