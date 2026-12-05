package com.andreyceilings.shared.db

import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.livepricing.BusinessRole
import com.andreyceilings.shared.measurement.*
import com.andreyceilings.shared.prices.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlin.test.*

/** The same active workspace and repository proof on each platform's production SQL driver. */
object MeasurementElementsPresentationProof {
    suspend fun run(db: PrototypeDatabase) {
        val projects = ProjectRepository(db)
        val measurements = MeasurementRepository(db)
        val repo = MeasurementElementRepository(db)
        val prices = PriceRepository(db)
        val groups = PriceGroupRepository(db)
        val suffix = newRecordUuid()
        val p = projects.createReturningId(null, "Workspace $suffix", createdAt = 500)
        val p2 = projects.createReturningId(null, "Other $suffix", createdAt = 500)
        fun room(project: Long, name: String): Long = MeasurementCreateStore(db) { 501L }.create(
            MeasurementCreateDraft(project, MeasurementPrecision.ONE_MILLIMETER, name, "",
                MeasurementOutlineDraft.Template("rectangle", mapOf("length" to "4", "width" to "3")))
        )
        val first = room(p, "Kitchen")
        val sibling = room(p, "Bedroom")
        val legacy = room(p, "Legacy")
        val other = room(p2, "Other")
        val geometry = assertNotNull(measurements.find(first))
        val parent = geometry.uuid
        val emptyGroup = groups.create("Empty $suffix", 501)
        val group = groups.create("Works $suffix", 501)
        fun item(code: String, title: String, unit: String, mode: QuantityMode): String {
            val id = prices.createInGroup("workspace.$code.$suffix", "$title $suffix", group, 77.0, 501,
                unit, mode, PlacementKind.NONE)
            return assertNotNull(prices.find(id)).uuid
        }
        val spotId = item("spot", "Світильники", "шт.", QuantityMode.MANUAL)
        val lengthId = item("length", "Карниз", "м.п.", QuantityMode.ENTERED_LENGTH)
        val canvasId = item("canvas", "Canvas", "м²", QuantityMode.CEILING_AREA)
        val profileId = item("profile", "Profile", "м.п.", QuantityMode.CEILING_PERIMETER)
        var timestamp = 600L
        val store = MeasurementEditStore(db) { timestamp++ }
        try {
            var model = MeasurementEditModel(store, store.load(p, first))
            val catalog = model.placementCatalog()
            assertNotNull(groups.find(emptyGroup))
            assertTrue(catalog.none { it.groupUuid == emptyGroup })
            val spot = catalog.single { it.uuid == spotId }
            val length = catalog.single { it.uuid == lengthId }
            val canvas = catalog.single { it.uuid == canvasId }
            val profile = catalog.single { it.uuid == profileId }
            // The picker is flat now; its name/code normalization is shared with the catalog.
            assertEquals(normalizedNameKey(spot.title), normalizedNameKey(spot.title.uppercase()))
            assertTrue(normalizedNameKey(spot.code).contains(normalizedNameKey("WORKSPACE.SPOT")))
            assertTrue(model.workspaceWorks().isEmpty())

            model.addCatalogWork(spot, ElementQuantity.Unknown, place = false)
            val staged = model.workspaceWorks().single()
            assertNull(repo.find(staged.uuid))
            assertEquals(ElementQuantity.Unknown, staged.quantity)
            var exited = false
            model.requestExit { exited = true }
            assertFalse(exited)
            assertTrue(model.state.value.exitRequested)
            model.continueEditing()
            assertFalse(model.state.value.exitRequested)
            val snapshot = model.snapshot()
            assertNull(MeasurementEditModel.restore(store, snapshot, p, sibling))
            assertNull(MeasurementEditModel.restore(store, snapshot, p2, first))
            model = assertNotNull(MeasurementEditModel.restore(store, snapshot, p, first))
            model.reconcile(keepEditing = true)
            assertFalse(model.state.value.conflict, model.state.value.error)
            assertEquals(staged, model.workspaceWorks().single())
            assertNull(repo.find(staged.uuid), "Reattachment is a read, not a Save")
            assertTrue(model.saveInWorkspace(), model.state.value.error)
            var work = assertNotNull(repo.find(staged.uuid))
            assertEquals(staged.uuid, work.uuid)
            assertEquals(ElementQuantity.Unknown, work.quantity)
            assertFalse(model.state.value.dirty)

            assertFalse(model.editWorkspaceQuantity(work.uuid, ElementQuantity.Exact(2500)))
            assertTrue(model.editWorkspaceQuantity(work.uuid, ElementQuantity.Exact(4000)))
            assertTrue(model.changeWorkspaceApproval(work.uuid, ElementApproval.APPROVED))
            assertEquals(work, repo.find(work.uuid))
            assertTrue(model.saveInWorkspace(), model.state.value.error)
            work = assertNotNull(repo.find(work.uuid))
            assertEquals(ElementQuantity.Exact(4000), work.quantity)
            assertEquals(ElementApproval.APPROVED, work.approval)

            // CAS retains local edits until explicit reload; no partial mutation reaches the DB.
            assertTrue(model.editWorkspaceQuantity(work.uuid, ElementQuantity.Exact(6000)))
            val pending = model.state.value.additions
            val concurrent = repo.edit(work.version, "Other writer", work.approval, ElementQuantity.Exact(5000), timestamp++)
            assertFalse(model.saveInWorkspace())
            assertEquals(MeasurementEditProblem.CONFLICT, model.state.value.problem)
            assertTrue(model.state.value.conflict)
            assertEquals(pending, model.state.value.additions)
            assertEquals(concurrent, repo.find(work.uuid))
            assertFalse(model.saveInWorkspace())
            model.reload()
            assertFalse(model.state.value.conflict)
            assertFalse(model.state.value.dirty)
            assertEquals(concurrent, model.workspaceWorks().single())

            val exactLength = ElementQuantity.Exact(assertNotNull(parseElementMilli("2,5", length.unit)))
            model.addCatalogWork(length, exactLength, place = false)
            assertTrue(model.chooseMaterial(BusinessRole.CANVAS, canvas))
            assertTrue(model.chooseMaterial(BusinessRole.PRIMARY_PROFILE, profile))
            assertEquals(ElementQuantity.CeilingArea, model.materials(BusinessRole.CANVAS).single().quantity)
            assertEquals(ElementQuantity.CeilingPerimeter, model.materials(BusinessRole.PRIMARY_PROFILE).single().quantity)
            // Derived quantities remain available to additional catalog work as well.
            model.addCatalogWork(canvas, canvas.mode.workspaceQuantity(), place = false)
            model.addCatalogWork(profile, profile.mode.workspaceQuantity(), place = false)
            val projected = model.workspaceWorks() + model.materials(BusinessRole.CANVAS) + model.materials(BusinessRole.PRIMARY_PROFILE)
            assertEquals(6, projected.size)
            assertEquals(1, repo.forMeasurement(parent).size)
            assertTrue(model.saveInWorkspace(), model.state.value.error)
            assertEquals(projected.associate { it.uuid to it.quantity }, repo.forMeasurement(parent).associate { it.uuid to it.quantity })
            assertEquals(2, repo.forMeasurement(parent).count { it.quantity == ElementQuantity.CeilingArea })
            assertEquals(2, repo.forMeasurement(parent).count { it.quantity == ElementQuantity.CeilingPerimeter })

            // Wish authoring/linking is no longer a workspace UI action. Preserve its repository
            // contracts independently, on a separate measurement so no active editor is simulated.
            legacyWishContracts(repo, assertNotNull(measurements.find(legacy)).uuid, spot, length)

            val row = prices.all().single { it.uuid == spotId }
            prices.delete(row.id)
            assertTrue(model.placementCatalog().none { it.uuid == spotId })
            model.reload()
            work = model.workspaceWorks().single { it.uuid == staged.uuid }
            assertEquals(CatalogAvailability.DELETED_OR_MISSING, assertIs<ElementSource.CatalogSelection>(work.source).availability)
            assertEquals(spot.title, work.label)
            assertTrue(model.editWorkspaceQuantity(work.uuid, ElementQuantity.Exact(6000)))
            assertEquals(work, repo.find(work.uuid))
            assertTrue(model.saveInWorkspace(), model.state.value.error)
            work = assertNotNull(repo.find(work.uuid))
            assertEquals(spot.title, work.label)
            assertEquals("Other writer", work.note)
            assertEquals(ElementQuantity.Exact(6000), work.quantity)

            model.deleteWorkspaceWork(work.uuid)
            assertTrue(model.workspaceWorks().none { it.uuid == work.uuid })
            assertEquals(work, repo.find(work.uuid))
            assertTrue(model.saveInWorkspace(), model.state.value.error)
            assertNotNull(repo.find(work.uuid)?.deletedAt)
            val after = assertNotNull(measurements.find(first))
            assertEquals(geometry.drawingJson, after.drawingJson, "Element edits never change contour geometry")
            assertEquals(geometry.lengthMeters, after.lengthMeters)
            assertEquals(geometry.widthMeters, after.widthMeters)
            assertEquals(geometry.shape, after.shape)

            val siblingModel = MeasurementEditModel(store, store.load(p, sibling))
            assertTrue(siblingModel.workspaceWorks().isEmpty())
            assertTrue(siblingModel.state.value.original.materialElements.isEmpty())
            val otherModel = MeasurementEditModel(store, store.load(p2, other))
            assertTrue(otherModel.workspaceWorks().isEmpty())
            assertFailsWith<MeasurementEditConflict> { store.load(p2, first) }
            db.businessSchemaQueries.deleteProject(p2) // Reproduce a historical orphan.
            assertEquals(PointOverlayState.Missing, withTimeout(10_000) {
                otherModel.observePoints().first { it !is PointOverlayState.Loading }
            })
            assertFailsWith<MeasurementEditConflict> { store.load(p2, other) }
            otherModel.addCatalogWork(length, exactLength, place = false)
            val orphanDraft = otherModel.workspaceWorks().single()
            assertFalse(otherModel.saveInWorkspace())
            assertNull(repo.find(orphanDraft.uuid))
            assertTrue(repo.forMeasurement(assertNotNull(measurements.find(sibling)).uuid).isEmpty())
            store.closeAndAwaitPointReads()
            assertEquals(PointOverlayState.Unavailable, otherModel.observePoints().first())
            assertFalse(otherModel.saveInWorkspace())
            assertEquals(PointOverlayState.Unavailable, model.observePoints().first())
            assertFalse(model.saveInWorkspace())
        } finally { store.closeAndAwaitPointReads() }

        val reopened = MeasurementEditStore(db) { 900L }
        try {
            val model = MeasurementEditModel(reopened, reopened.load(p, first))
            val actual = model.workspaceWorks() + model.materials(BusinessRole.CANVAS) + model.materials(BusinessRole.PRIMARY_PROFILE)
            assertEquals(repo.forMeasurement(parent).associateBy { it.uuid }, actual.associateBy { it.uuid })
            assertEquals(5, actual.size)
            assertTrue(actual.none { it.uuid == repo.tombstones().first { e -> e.measurementUuid == parent }.uuid })
        } finally { reopened.closeAndAwaitPointReads() }
    }

    private fun legacyWishContracts(
        repo: MeasurementElementRepository,
        parent: String,
        spot: ElementCatalogItem,
        length: ElementCatalogItem
    ) {
        val uuid = newRecordUuid()
        var wish = repo.createWish(parent, "Карниз уточнити", 510, uuid, note = "Private fixture")
        assertEquals(wish, repo.createWish(parent, wish.label, 511, uuid, note = wish.note))
        assertNull(wish.unit)
        assertEquals(ElementQuantity.Unknown, wish.quantity)
        wish = repo.edit(wish.version, wish.note, ElementApproval.APPROVED,
            ElementQuantity.Exact(assertNotNull(parseElementMilli("2,5", "м.п."))), 512,
            wishUnitChange = WishUnitChange.Set("м.п."))
        assertEquals(ElementQuantity.Exact(2500), wish.quantity)
        assertEquals("Private fixture", wish.note)
        wish = repo.edit(wish.version, wish.note, wish.approval, ElementQuantity.Unknown, 513,
            wishUnitChange = WishUnitChange.Clear)
        assertNull(wish.unit)
        wish = repo.edit(wish.version, wish.note, wish.approval, ElementQuantity.Range(4000, 6000), 514,
            wishUnitChange = WishUnitChange.Set("шт."))
        val newer = repo.edit(wish.version, "Other writer", wish.approval, wish.quantity, 515)
        assertFailsWith<MeasurementElementFailure.StaleVersion> {
            repo.edit(wish.version, "Local draft", wish.approval, wish.quantity, 516)
        }
        assertEquals(newer, repo.find(uuid))
        val linked = repo.linkWishToCatalog(newer.version, spot.uuid, LinkQuantity.Keep, 517, BusinessRole.ADDITIONAL_WORK)
        assertEquals(uuid, linked.uuid)
        assertEquals(ElementQuantity.Range(4000, 6000), linked.quantity)
        assertEquals("Other writer", linked.note)
        assertEquals(spot.uuid, assertIs<ElementSource.CatalogSelection>(linked.source).priceItemUuid)

        val incompatible = repo.createWish(parent, "Pieces to length", 518, unit = "шт.", quantity = ElementQuantity.Exact(6000))
        assertFailsWith<MeasurementElementFailure.IncompatibleQuantity> {
            repo.linkWishToCatalog(incompatible.version, length.uuid, LinkQuantity.Keep, 519, BusinessRole.ADDITIONAL_WORK)
        }
        assertEquals(incompatible, repo.find(incompatible.uuid))
        val replaced = repo.linkWishToCatalog(incompatible.version, length.uuid,
            LinkQuantity.Replace(ElementQuantity.Exact(assertNotNull(parseElementMilli("2.5", length.unit)))),
            520, BusinessRole.ADDITIONAL_WORK)
        assertEquals(incompatible.uuid, replaced.uuid)
        assertEquals(ElementQuantity.Exact(2500), replaced.quantity)
        assertEquals(length.uuid, assertIs<ElementSource.CatalogSelection>(replaced.source).priceItemUuid)
    }
}
