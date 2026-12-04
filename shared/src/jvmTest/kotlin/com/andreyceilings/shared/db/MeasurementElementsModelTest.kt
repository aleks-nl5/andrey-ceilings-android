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
            val p = ProjectRepository(db).createReturningId(null, "P3B race", createdAt = 1)
            val id = MeasurementRepository(db).createReturningId(p, "Kitchen", createdAt = 2)
            val route = ElementRoute(p, id, checkNotNull(MeasurementRepository(db).find(id)).uuid)
            val store = MeasurementElementsStore(db, { 3 }, Dispatchers.Unconfined)
            try {
                val model = store.model(route)
                withTimeout(10_000) { model.state.first { it is MeasurementElementsState.Loaded } }
                val catalog = withTimeout(10_000) { model.catalog.first { it is ElementCatalogState.Loaded } } as ElementCatalogState.Loaded
                val selected = catalog.items.first { it.code == "light.spot" }
                model.add(); model.choose(ElementEditorAction.CREATE_CATALOG); model.select(selected); model.update { it.copy(businessRole = com.andreyceilings.shared.livepricing.BusinessRole.ADDITIONAL_WORK) }
                val uuid = checkNotNull(model.editor.value).draft.uuid
                val prices = PriceRepository(db); val item = prices.all().single { it.uuid == selected.uuid }
                prices.updateConfigured(item, item.groupUuid, "Renamed while picking", item.unit,
                    com.andreyceilings.shared.prices.QuantityMode.MANUAL, com.andreyceilings.shared.prices.PlacementKind.POINT, item.price, 4)
                model.save()
                withTimeout(10_000) { model.editor.first { it?.error != null } }
                assertEquals(uuid, model.editor.value?.draft?.uuid)
                assertNull(MeasurementElementRepository(db).find(uuid))
                assertEquals(selected, model.editor.value?.draft?.selection)
                prices.delete(item.id)
                model.save(); withTimeout(10_000) { model.editor.first { it?.error != null && !it.saving } }
                assertNull(MeasurementElementRepository(db).find(uuid))
                model.requestDismiss(); model.discardAndExit()
                val repo = MeasurementElementRepository(db)
                val wish = repo.createWish(route.measurementUuid, "Stale delete", 4)
                model.open(wish, ElementEditorAction.DELETE)
                val newer = repo.edit(wish.version, "New note", wish.approval, wish.quantity, 5)
                model.save(); withTimeout(10_000) { model.editor.first { it?.conflict == true } }
                assertEquals(newer, repo.find(wish.uuid))
                assertNotNull(model.editor.value?.error)
            } finally { store.close() }
        }
    }

    @Test fun concurrentPlacementChangeRequiresExplicitReselectionForCreateAndLink(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver)
            val db = PrototypeDatabase(driver)
            val project = ProjectRepository(db).createReturningId(null, "P3B placement", createdAt = 1)
            val measurement = MeasurementRepository(db).createReturningId(project, "Kitchen", createdAt = 2)
            val route = ElementRoute(project, measurement, checkNotNull(MeasurementRepository(db).find(measurement)).uuid)
            val repo = MeasurementElementRepository(db)
            val prices = PriceRepository(db)
            val store = MeasurementElementsStore(db, { 5 }, Dispatchers.Unconfined)
            try {
                val model = store.model(route)
                withTimeout(10_000) { model.state.first { it is MeasurementElementsState.Loaded } }
                val catalog = withTimeout(10_000) { model.catalog.first { it is ElementCatalogState.Loaded } } as ElementCatalogState.Loaded
                val selected = catalog.items.first { it.code == "light.spot" }
                val before = prices.all().single { it.uuid == selected.uuid }
                val replacement = if (selected.placementKind == com.andreyceilings.shared.prices.PlacementKind.NONE)
                    com.andreyceilings.shared.prices.PlacementKind.POINT else com.andreyceilings.shared.prices.PlacementKind.NONE

                model.add(); model.choose(ElementEditorAction.CREATE_CATALOG); model.select(selected); model.update { it.copy(businessRole = com.andreyceilings.shared.livepricing.BusinessRole.ADDITIONAL_WORK) }
                val newUuid = checkNotNull(model.editor.value).draft.uuid
                prices.updateConfigured(before, before.groupUuid, before.title, before.unit, selected.mode,
                    replacement, before.price, 4)
                model.save()
                withTimeout(10_000) { model.editor.first { it?.error != null && !it.saving } }
                assertNull(repo.find(newUuid), "A changed placement snapshot must not be silently accepted")
                assertEquals(selected, model.editor.value?.draft?.selection)

                val updated = withTimeout(10_000) {
                    model.catalog.first { state -> state is ElementCatalogState.Loaded &&
                        state.items.any { it.uuid == selected.uuid && it.placementKind == replacement } }
                } as ElementCatalogState.Loaded
                val refreshed = updated.items.single { it.uuid == selected.uuid }
                model.select(refreshed); model.save()
                withTimeout(10_000) { model.editor.first { it == null } }
                val created = checkNotNull(repo.find(newUuid))
                assertEquals(replacement, (created.source as ElementSource.CatalogSelection).placementKind)

                val wish = repo.createWish(route.measurementUuid, "Unlinked wish", 6)
                withTimeout(10_000) { model.state.first { it is MeasurementElementsState.Loaded && it.items.size == 2 } }
                model.open(wish, ElementEditorAction.LINK); model.select(selected); model.update { it.copy(businessRole = com.andreyceilings.shared.livepricing.BusinessRole.ADDITIONAL_WORK) }
                model.save()
                withTimeout(10_000) { model.editor.first { it?.error != null && !it.saving } }
                assertEquals(wish, repo.find(wish.uuid))
                model.select(refreshed); model.save()
                withTimeout(10_000) { model.editor.first { it == null } }
                assertEquals(replacement, (checkNotNull(repo.find(wish.uuid)).source as ElementSource.CatalogSelection).placementKind)
            } finally { store.close() }
        }
    }

    @Test fun desktopSessionShutdownDrainsInFlightWriteBeforeDriverClose(): Unit = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver)
            val db = PrototypeDatabase(driver)
            val (p, id) = workspace(db)
            val entered = CountDownLatch(1)
            val release = CountDownLatch(1)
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
                try { runBlocking { store.closeAndAwaitPointReads() } }
                catch (failure: Throwable) { error.set(failure) }
                finally { finished.countDown() }
            }
            try {
                assertTrue(entered.await(10, TimeUnit.SECONDS))
                closer.start()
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
