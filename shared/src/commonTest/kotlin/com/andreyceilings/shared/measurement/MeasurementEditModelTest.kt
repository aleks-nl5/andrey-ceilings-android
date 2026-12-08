package com.andreyceilings.shared.measurement

import com.andreyceilings.shared.calculation.*
import com.andreyceilings.shared.navigation.*
import com.andreyceilings.shared.livepricing.*
import kotlin.test.*

class MeasurementEditModelTest {
    private fun original() = MeasurementEditDocument(2, 100,
        MeasurementCreateFixtures.draft(1, "rectangle", MeasurementPrecision.ONE_MILLIMETER))

    @Test fun draftPricingReusesOnlyTransientGestureStateAndRejectsStaleInputs() {
        val model = MeasurementEditModel(null, MeasurementEditDocument(0L, 0L,
            MeasurementCreateDraft(1, MeasurementPrecision.ONE_MILLIMETER, "Preview",
                outline = MeasurementOutlineDraft.Template("rectangle", mapOf("length" to "4", "width" to "3")))))
        val basis = DraftPricingBasis.Created("project", ActiveCatalogSnapshot(emptyList()))
        val cache = DraftPricingProjectionCache(model)
        val before = model.state.value
        val first = assertIs<DraftPricingResult.Loaded>(cache.project(before, basis))
        model.setLineMoveTarget(1)
        model.setAreaMoveVertex(1)
        val gesture = model.state.value
        assertNotSame(before, gesture)
        assertSame(first, cache.project(gesture, basis))
        val direct = assertIs<DraftPricingResult.Loaded>(projectDraftPricing(model, gesture, basis))
        assertEquals(direct.projection, first.projection)
        assertEquals(direct.preview, first.preview)
        assertEquals(DraftPricingResult.Unavailable(PricingProblemCode.STALE_SOURCE), cache.project(before, basis))
        val restored = assertIs<DraftPricingResult.Loaded>(cache.project(gesture, basis))
        assertNotSame(first, restored)
        val nextBasis = basis.copy(catalog = basis.catalog.copy(versionToken = "next"))
        assertNotSame(restored, cache.project(gesture, nextBasis))
        model.accept(MeasurementCreateIntent.Dimension("length", "5"))
        val changed = assertIs<DraftPricingResult.Loaded>(cache.project(model.state.value, nextBasis))
        assertEquals(15.0, changed.projection.geometry.areaSquareMeters)
        model.accept(MeasurementCreateIntent.Dimension("length", ""))
        assertEquals(DraftPricingResult.Unavailable(PricingProblemCode.INVALID_GEOMETRY),
            cache.project(model.state.value, nextBasis))
        assertNull(cache.project(model.state.value, null))
    }

    @Test fun imeMotionFollowsSystemEndpointsWithoutAnotherClock() {
        fun sample(current: Int, source: Int, target: Int) =
            com.andreyceilings.shared.input.ImeMotionSample(current, source, target)
        assertEquals(0f, sample(0, 0, 400).openFraction)
        assertEquals(0.5f, sample(200, 0, 400).openFraction)
        assertEquals(0.5f, sample(200, 400, 0).openFraction)
        assertEquals(1f, sample(400, 0, 400).openFraction)
        assertEquals(1f, sample(300, 400, 300).openFraction)
        assertEquals(0f, sample(0, 0, 0).openFraction)
        assertTrue(sample(0, 400, 0).engaged)
        assertFalse(sample(0, 0, 0).engaged)
        assertTrue(sample(400, 0, 400).settledOpen)
        assertFalse(sample(200, 0, 400).settledOpen)
        assertFalse(sample(0, 400, 0).settledOpen)
        val density = androidx.compose.ui.unit.Density(1f)
        fun dp(value: Float) = androidx.compose.ui.unit.Dp(value)
        // 24px of system navigation inset is already consumed by the scaffold.
        assertEquals(dp(800f) to dp(424f), sample(0, 0, 400).availableHeights(dp(800f), dp(24f), density))
        assertEquals(dp(800f) to dp(424f), sample(212, 0, 400).availableHeights(dp(612f), dp(24f), density))
        assertEquals(dp(800f) to dp(424f), sample(400, 0, 400).availableHeights(dp(424f), dp(24f), density))
        assertEquals(0f, sample(24, 0, 400).layoutFraction(dp(24f), density))
        assertEquals(0.5f, sample(212, 0, 400).layoutFraction(dp(24f), density))
        assertEquals(0.5f, sample(212, 400, 0).layoutFraction(dp(24f), density))
        assertEquals(1f, sample(400, 0, 400).layoutFraction(dp(24f), density))
    }

    @Test fun savedHistoryBudgetStopsEncodingOlderDiscardedEntries() {
        val history = (0 until 100).toList()
        val encoded = mutableListOf<Int>()
        val kept = boundedEditorHistory(history) {
            encoded += it
            it.toString().padEnd(16_000, 'x')
        }
        assertEquals(listOf(99, 98, 97, 96, 95), encoded)
        assertEquals((96..99).map { it.toString().padEnd(16_000, 'x') }, kept)
        assertTrue(boundedEditorHistory(listOf(1, 2)) { "x".repeat(64_001) }.isEmpty())
        assertEquals((10..109).map { it.toString() }, boundedEditorHistory((0..109).toList()) { it.toString() })

        val model = MeasurementEditModel(null, original())
        val notes = (1..12).map { it.toString().padEnd(10_000, 'x') }
        notes.forEach { model.accept(MeasurementCreateIntent.Notes(it)) }
        val restored = assertNotNull(MeasurementEditModel.restore(null, model.snapshot(), 1, 2))
        assertEquals(model.state.value.draft, restored.state.value.draft)
        restored.undo()
        assertEquals(notes[10], restored.state.value.draft.notes)
        restored.redo()
        assertEquals(notes[11], restored.state.value.draft.notes)
    }

    @Test fun legacyRectangleIdentityMatchesPreviousWhitespaceRuleWithoutCopyingCapturedJson() {
        val examples = listOf("", "{}", " { \t } \n", "{", "}{", "{{}}", "{}{}", "{x}",
            """{"x":1}""", "\u2003{\u2003}\u2003", AndroidMeasurementFixtures.rectangleV2,
            "{" + " ".repeat(262_142) + "}")
        for (shape in listOf("rectangle", "polygon")) for (json in examples) {
            val expected = shape == "rectangle" && json.filterNot { it.isWhitespace() } == "{}"
            assertEquals(expected, isHistoricalRectangleDrawing(shape, json))
            val source = com.andreyceilings.shared.objects.CeilingContourSource(shape, json, 5.0, 4.0)
            assertEquals(if (expected) source.copy(drawingJson = "{}") else source.copy(lengthMeters = 0.0, widthMeters = 0.0),
                source.identity())
        }
        assertIs<MeasurementGeometryView.HistoricalRectangle>(measurementGeometryForViewing("rectangle", " { } ", 5.0, 4.0))
        assertIs<MeasurementGeometryView.Captured>(measurementGeometryForViewing("rectangle", AndroidMeasurementFixtures.rectangleV2, 0.0, 0.0))
        assertEquals(MeasurementGeometryView.Unavailable, measurementGeometryForViewing("rectangle", "{bad}", 5.0, 4.0))
    }

    @Test fun textInputIsOneUndoOperationAndBranchingClearsRedo() {
        val model = MeasurementEditModel(null, original())
        val before = model.state.value.draft
        for (value in listOf("", "6", "6,", "6,1")) model.accept(MeasurementCreateIntent.Dimension("length", value), grouped = true)
        model.commitInput()
        model.undo()
        assertEquals(before, model.state.value.draft)
        assertFalse(model.state.value.canUndo)
        model.redo()
        assertEquals("6,1", (model.state.value.draft.outline as MeasurementOutlineDraft.Template).fields["length"])
        model.undo()
        model.accept(MeasurementCreateIntent.Shape("polygon"))
        assertFalse(model.state.value.canRedo)
        model.accept(MeasurementCreateIntent.AddSide)
        assertEquals(5, (model.state.value.draft.outline as MeasurementOutlineDraft.Orthogonal).sides.size)
        model.undo()
        assertEquals(4, (model.state.value.draft.outline as MeasurementOutlineDraft.Orthogonal).sides.size)
        model.undo()
        assertEquals(before, model.state.value.draft)
    }
    @Test fun dirtyNavigationNeedsExplicitChoiceAndRestoreContainsNoWriteCommand() {
        val model = MeasurementEditModel(null, original())
        val route = AppNavigationState().selectTab(AppRoute.OBJECTS).openProject(1).openMeasurement(1, 2).editMeasurement(1, 2)
        val guard = MeasurementCreateNavigationGuard().also { it.bindEdit(model) }
        model.accept(MeasurementCreateIntent.Notes("changed"), grouped = true)
        var target: AppNavigationState? = null
        assertEquals(route, guard.transition(route, route.selectTab(AppRoute.PRICES)) { target = it })
        assertTrue(model.state.value.exitRequested)
        assertNull(target)
        model.continueEditing()
        assertTrue(model.state.value.dirty)
        val restored = assertNotNull(MeasurementEditModel.restore(null, model.snapshot(), 1, 2))
        assertEquals(model.state.value.draft, restored.state.value.draft)
        assertFalse(restored.state.value.saving)
        assertFalse(restored.state.value.saved)
        assertFalse(restored.state.value.exitRequested)
        restored.undo()
        assertEquals(original().draft.copy(recordUuid = restored.state.value.draft.recordUuid), restored.state.value.draft)
        guard.transition(route, route.back()) { target = it }
        model.discardAndExit()
        assertEquals(route.back(), target)
        assertFalse(model.state.value.dirty)
    }
    @Test fun deferredExitCanStillDeliverExactlyOnceToItsOrigin() {
        val model = MeasurementEditModel(null, original())
        val route = AppNavigationState().selectTab(AppRoute.OBJECTS).openProject(1).openCeilingWorkspace(1, 2)
        val guard = MeasurementCreateNavigationGuard().also { it.bindEdit(model) }
        model.accept(MeasurementCreateIntent.Notes("changed"))
        val delivered = mutableListOf<AppNavigationState>()
        assertEquals(route, guard.transition(route, route.back(), { true }, delivered::add))
        model.discardAndExit()
        model.discardAndExit()
        assertEquals(listOf(route.back()), delivered)
    }

    @Test fun staleDeferredExitDoesNotClearTheCurrentEditorBinding() {
        val model = MeasurementEditModel(null, original())
        val route = AppNavigationState().selectTab(AppRoute.OBJECTS).openProject(1).openCeilingWorkspace(1, 2)
        val guard = MeasurementCreateNavigationGuard().also {
            it.bindEdit(model)
            it.bindSurface({ false }, { true })
        }
        model.accept(MeasurementCreateIntent.Notes("changed"))
        var generation = 1
        val originGeneration = generation
        assertEquals(route, guard.transition(route, route.back(), { generation == originGeneration }) {
            fail("A stale confirmation must not navigate")
        })
        generation += 2 // The same route has been left and re-entered.
        val currentEditor = MeasurementEditModel(null, original())
        guard.bindEdit(currentEditor)
        model.discardAndExit()
        assertTrue(guard.canPreviewExistingEditorBack(route))
    }

    @Test fun staleQuoteApprovalDoesNotRequestEditorExit() {
        val model = MeasurementEditModel(null, original())
        val route = AppNavigationState().selectTab(AppRoute.OBJECTS).openProject(1).openCeilingWorkspace(1, 2)
        var quoteApproval: (() -> Unit)? = null
        val guard = MeasurementCreateNavigationGuard().also {
            it.bindEdit(model)
            it.bindQuoteExit { approve -> quoteApproval = approve; true }
        }
        model.accept(MeasurementCreateIntent.Notes("changed"))
        assertEquals(route, guard.transition(route, route.back(), { false }) {
            fail("A stale quote confirmation must not navigate")
        })
        assertNotNull(quoteApproval).invoke()
        assertFalse(model.state.value.exitRequested)
        assertTrue(model.state.value.dirty)
    }

    @Test fun typedEditRoundTripBackReturnsDirectlyToProject() {
        val list = AppNavigationState().selectTab(AppRoute.OBJECTS)
        val project = list.openProject(10)
        val details = project.openMeasurement(10, 20)
        val edit = details.editMeasurement(10, 20)
        assertEquals(project.openCeilingWorkspace(10, 20), edit)
        assertEquals(MeasurementEdit(10, 20), edit.measurementEdit)
        assertNull(edit.measurementDetails)
        val restored = AppNavigationState.restore(edit.snapshot())
        assertEquals(edit, restored)
        assertEquals(project, restored.back())
        assertEquals(project, edit.measurementSaved(10, 20))
        assertEquals(list, edit.back().back())
        assertNull(AppNavigationState.restore(listOf("OBJECTS", "PROJECT_DETAILS:10", "MEASUREMENT_EDIT:11:20")).measurementEdit)
        assertNull(AppNavigationState.restore(listOf("OBJECTS", "PROJECT_DETAILS:10", "MEASUREMENT_EDIT:10:020")).measurementEdit)
    }
    @Test fun decimalMetresAndZoomedScreenLabelsRemainExactAndVisible() {
        val precision = MeasurementPrecision.ONE_MILLIMETER
        assertEquals(2500L, measurementLengthMm("2.5", precision))
        assertEquals(2750L, measurementLengthMm("2,75", precision))
        assertEquals(2125L, measurementLengthMm("2,125", precision))
        val geometry = assertNotNull(validateMeasurementCreate(original().draft).geometry)
        val contour = assertNotNull(measurementDrawingContour(MeasurementGeometryView.Captured(geometry)))
        val labelSizes = List(contour.points.size) { DrawingLabelSize(42f, 14f) }
        val vertexSizes = List(contour.points.size) { DrawingLabelSize(12f, 14f) }
        val fitted = assertNotNull(layoutMeasurementDrawing(contour, 480f, 360f, labelSizes, vertexSizes = vertexSizes))
        val zoomed = fitted.points.map { MeasurementViewport(1.08f, 10f, -5f).transform(it, 480f, 360f) }
        val labels = layoutMeasurementDrawingForProjectedPoints(zoomed, 480f, 360f, labelSizes,
            vertexSizes = vertexSizes)
        assertTrue(labels.labels.isNotEmpty(), "Wall dimensions must remain visible after zoom/pan")
        assertTrue(labels.vertexLabels.isNotEmpty(), "Visible vertex letters must remain visible after zoom/pan")
    }

    @Test fun viewportHitTestingAndTemplateRelationsDoNotChangeWorldGeometry() {
        val points = listOf(DrawingPoint(0.0, 0.0), DrawingPoint(100.0, 0.0), DrawingPoint(100.0, 100.0), DrawingPoint(0.0, 100.0))
        val viewport = MeasurementViewport().move(10f, 20f, 2f)
        val projected = points.map { viewport.transform(it, 100f, 100f) }
        assertEquals(0, measurementWallAt(projected, 60f, -29f, 4f))
        assertNull(measurementWallAt(projected, 60f, 70f, 4f))
        assertEquals(12f, viewport.move(0f, 0f, 100f).zoom)
        assertEquals("C", measurementWallParameter("l_shaped", 4))
        for (side in listOf(2, 3, 5)) assertNull(measurementWallParameter("l_shaped", side))
        assertEquals("length", measurementWallParameter("rectangle", 2))
    }
}
