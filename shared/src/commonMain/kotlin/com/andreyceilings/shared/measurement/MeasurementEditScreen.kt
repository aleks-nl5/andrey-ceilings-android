package com.andreyceilings.shared.measurement

import com.andreyceilings.shared.localization.LocalRegionalFormat
import com.andreyceilings.shared.adaptive.AdaptiveLayoutPolicy
import com.andreyceilings.shared.adaptive.ADAPTIVE_PANE_MOTION_MILLIS
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import com.andreyceilings.shared.adaptive.AdaptivePaneResizeHandle
import com.andreyceilings.shared.adaptive.LocalEditorPanePreferenceActions
import com.andreyceilings.shared.adaptive.LocalWorkspacePreferences
import com.andreyceilings.shared.adaptive.LocalWorkspaceSplitAllowed
import com.andreyceilings.shared.adaptive.LocalWorkspaceSpacing
import com.andreyceilings.shared.adaptive.WorkspaceSpacing
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.ui.unit.LayoutDirection
import com.andreyceilings.shared.adaptive.WorkspaceSection
import com.andreyceilings.shared.adaptive.rememberAdaptivePaneSizing
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Keyboard
import com.andreyceilings.shared.input.MeasurementInputFocus
import com.andreyceilings.shared.input.imeMotionInsets
import com.andreyceilings.shared.input.imeLerp
import com.andreyceilings.shared.input.LocalMeasurementInputFocus
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.calculation.*
import com.andreyceilings.shared.input.CompactOutlinedStringField
import com.andreyceilings.shared.estimate.FrozenPolygonGeometry
import com.andreyceilings.shared.estimate.SavedIndividualQuote
import com.andreyceilings.shared.livepricing.*
import com.andreyceilings.shared.resources.*
import org.jetbrains.compose.resources.stringResource
import com.andreyceilings.shared.ui.CeilingsWorkspaceScaffold
import com.andreyceilings.shared.ui.CeilingsFab
import com.andreyceilings.shared.ui.CeilingsFabProfile
import com.andreyceilings.shared.ui.ceilingsFloatingOutlineAlpha
import com.andreyceilings.shared.theme.ceilingsStatusColors
import kotlinx.coroutines.*

private enum class MeasurementSheet { CLOSED, COMPACT, EXPANDED }



private const val SheetMotionMillis = 240
private val WorkspacePanelShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)

private enum class MeasurementEditContext { CONTOUR, ELEMENTS, COST, QUOTES }

internal val LocalMeasurementEditorLifecycleObserver =
    staticCompositionLocalOf<((String, Boolean) -> Unit)?> { null }

private fun MeasurementEditContext.tabIcon(): ImageVector = when (this) {
    MeasurementEditContext.CONTOUR -> Icons.Default.CropSquare
    MeasurementEditContext.ELEMENTS -> Icons.Default.Category
    MeasurementEditContext.COST -> Icons.Default.Payments
    MeasurementEditContext.QUOTES -> Icons.Default.ReceiptLong
}

@Composable
private fun MeasurementEditContext.displayLabel(): String = stringResource(when (this) {
    MeasurementEditContext.CONTOUR -> Res.string.p5b_context_contour
    MeasurementEditContext.ELEMENTS -> Res.string.p5b_context_elements
    MeasurementEditContext.COST -> Res.string.p5b_context_cost
    MeasurementEditContext.QUOTES -> Res.string.p5d_quotes
})

@Composable
fun MeasurementEditScreen(
    projectId: Long, measurementId: Long, store: MeasurementEditStore?,
    contentPadding: PaddingValues, systemTopInset: Dp, onBack: () -> Unit,
    navigationGuard: MeasurementCreateNavigationGuard?, quoteStore: MeasurementElementsStore? = null,
) = ExistingMeasurementEditEntry(projectId, measurementId, store, contentPadding, systemTopInset, onBack,
    navigationGuard, quoteStore, active = true, ownsEntry = null)

@Composable
internal fun ExistingMeasurementEditEntry(
    projectId: Long, measurementId: Long, store: MeasurementEditStore?,
    contentPadding: PaddingValues, systemTopInset: Dp, onBack: () -> Unit,
    navigationGuard: MeasurementCreateNavigationGuard?, quoteStore: MeasurementElementsStore?,
    active: Boolean, ownsEntry: (() -> Boolean)?,
) {
    val editorPadding = measurementEditorPadding(contentPadding, systemTopInset)
    // Do not consume restored form state against Android's temporary null session
    // during Activity startup. The unlocked-session store can reattach a pending write.
    if (store == null) {
        if (!active) return
        Column(Modifier.fillMaxSize().padding(editorPadding)) {
            Text(stringResource(Res.string.p5c_database_unavailable), color = MaterialTheme.colorScheme.onSurface)
            TextButton(onClick = onBack) { Text(stringResource(Res.string.p5c_back)) }
        }
        return
    }
    key(projectId, measurementId) {
        val saver = remember(store) { Saver<MeasurementEditModel?, String>(save = { it?.snapshot() },
            restore = { MeasurementEditModel.restore(store, it, projectId, measurementId) }) }
        var model by rememberSaveable(store, stateSaver = saver) { mutableStateOf<MeasurementEditModel?>(null) }
        var unavailable by remember(store) { mutableStateOf(false) }
        LaunchedEffect(store, active) {
            if (active && ownsEntry?.invoke() != false && model == null) try {
                val document = withContext(Dispatchers.Default) { checkNotNull(store).load(projectId, measurementId) }
                if (ownsEntry?.invoke() == false) return@LaunchedEffect
                model = MeasurementEditModel(store, document).also {editor ->
                    navigationGuard?.requestedLinePlacement?.takeIf {it.first==document.draft.recordUuid}?.let {editor.beginLine(it.second)}
                    navigationGuard?.requestedLinePlacement=null
                    navigationGuard?.requestedAreaPlacement?.takeIf {it.first==document.draft.recordUuid}?.let {editor.beginArea(AreaRole.GENERAL_AREA,it.second)}
                    navigationGuard?.requestedAreaPlacement=null
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Incompatible or missing geometry cannot open a live workspace.
                unavailable = true
            }
        }
        val editor = model
        if (editor == null) {
            if (active) Column(Modifier.fillMaxSize().padding(editorPadding)) {
                Text(stringResource(if (unavailable) Res.string.p6a_workspace_unavailable else Res.string.p6a_workspace_loading),
                    color = MaterialTheme.colorScheme.onSurface)
                TextButton(onClick = onBack) { Text(stringResource(Res.string.p5c_back)) }
            }
        } else MeasurementEditContent(editor, contentPadding, systemTopInset, onBack, navigationGuard,
            imeInsets = null, onCreated = null, creationParent = null, quoteStore = quoteStore,
            active = active, ownsEntry = ownsEntry)
    }
}

@Composable
fun MeasurementEditScreen(
    model: MeasurementEditModel, contentPadding: PaddingValues = PaddingValues(16.dp),
    systemTopInset: Dp = 0.dp, onBack: () -> Unit,
    navigationGuard: MeasurementCreateNavigationGuard? = null,
    imeInsets: WindowInsets? = null,
    onCreated: ((Long) -> Unit)? = null,
    creationParent: MeasurementCreateParent? = null,
    quoteStore: MeasurementElementsStore? = null,
) = MeasurementEditContent(model, contentPadding, systemTopInset, onBack, navigationGuard, imeInsets,
    onCreated, creationParent, quoteStore, active = true, ownsEntry = null)

@Composable
internal fun MeasurementEditContent(
    model: MeasurementEditModel, contentPadding: PaddingValues,
    systemTopInset: Dp, onBack: () -> Unit,
    navigationGuard: MeasurementCreateNavigationGuard?, imeInsets: WindowInsets?,
    onCreated: ((Long) -> Unit)?, creationParent: MeasurementCreateParent?,
    quoteStore: MeasurementElementsStore?, active: Boolean, ownsEntry: (() -> Boolean)?,
) {
    fun ownsEditor() = active && ownsEntry?.invoke() != false
    val state by key(model) {
        produceState(model.state.value, active) {
            if (active && ownsEditor()) model.state.collect { value = it }
        }
    }
    val validation = remember(state.draft) { validateMeasurementCreate(state.draft) }
    val overlay = key(model, state.original) {
        val initial = if (state.creating) PointOverlayState.Loaded(emptyList(), null) else PointOverlayState.Loading
        produceState<PointOverlayState>(initial, active) {
            if (active && ownsEditor()) model.observePoints().collect { value = it }
        }.value
    }
    if (active) LaunchedEffect(overlay,state.original) {
        if (!ownsEditor()) return@LaunchedEffect
        val incoming=(overlay as? PointOverlayState.Loaded)?.points
        if(incoming!=null && !state.saving && !state.saved && !state.checking && !state.uncertain && (incoming.map {it.uuid}.toSet()!=state.original.placements.points.map {it.uuid}.toSet() ||
            incoming.any { p -> state.original.placements.points.any { it.uuid==p.uuid && p.updatedAt>it.updatedAt } })) model.markPointsChanged()
    }
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val measurementUuid = state.original.draft.recordUuid
    // Only the fresh creation route gets one initial focus attempt; saveable state
    // prevents another keyboard opening after restoration or panel re-entry.
    var initialLengthFocusHandled by rememberSaveable(measurementUuid) {
        mutableStateOf(!state.creating || state.dirty || creationParent == null)
    }
    var fullscreen by rememberSaveable(measurementUuid) { mutableStateOf(navigationGuard?.fullscreen?.value == true) }
    val draft = state.draft
    val pricingBasis by key(model, draft.projectId, measurementUuid, state.creating) {
        produceState<DraftPricingBasis?>(null, active) {
            if (active && ownsEditor()) {
                model.observeDraftPricingBasis(draft.projectId, measurementUuid, state.creating).collect { value = it }
            }
        }
    }
    val draftPricingCache = remember(model) { DraftPricingProjectionCache(model) }
    // Even unavailable projections should not be recalculated on unrelated IME/layout recompositions.
    val rememberedPricing = remember(model, state, pricingBasis) {
        draftPricingCache.project(state, pricingBasis)
    }
    val draftPricing = if (pricingBasis != null && state !== model.state.value)
        DraftPricingResult.Unavailable(PricingProblemCode.STALE_SOURCE) else rememberedPricing
    val sideIds = (draft.outline as? MeasurementOutlineDraft.Orthogonal)?.sides?.map { it.inputId }
    var selected by rememberSaveable(measurementUuid, draft.shape, sideIds) {
        mutableStateOf<Int?>(null)
    }
    var normalContext by rememberSaveable(measurementUuid) { mutableStateOf(
        if (state.lineElementUuid != null || state.area.tool != null) MeasurementEditContext.ELEMENTS
        else MeasurementEditContext.CONTOUR
    ) }
    var fullscreenContext by rememberSaveable(measurementUuid) { mutableStateOf(MeasurementEditContext.CONTOUR) }
    var sheet by rememberSaveable(measurementUuid) { mutableStateOf(MeasurementSheet.CLOSED) }
    var lastOpenSheet by rememberSaveable(measurementUuid) { mutableStateOf(MeasurementSheet.COMPACT) }
    if (active) SideEffect { if (ownsEditor() && sheet != MeasurementSheet.CLOSED) lastOpenSheet = sheet }
    var lastDrawingContext by rememberSaveable(measurementUuid) { mutableStateOf(MeasurementEditContext.CONTOUR) }
    val context = if (fullscreen) fullscreenContext else normalContext
    val lifecycleObserver = LocalMeasurementEditorLifecycleObserver.current
    if (lifecycleObserver != null) DisposableEffect(model, lifecycleObserver) {
        lifecycleObserver(model.token, true)
        onDispose { lifecycleObserver(model.token, false) }
    }
    val quotes = remember(model, quoteStore) { WorkspaceQuoteSession() }
    val sourceStale = (draftPricing as? DraftPricingResult.Unavailable)?.reason == PricingProblemCode.STALE_SOURCE
    val quotePresenter = quotes.presenter
    if (active && quotePresenter != null && quoteStore != null && !state.creating) {
        val route = ElementRoute(draft.projectId, state.original.measurementId, measurementUuid)
        val current = !sourceStale && !state.dirty && !state.conflict && !state.uncertain && !state.saving &&
            quotes.measurementVersion == state.original.updatedAt
        ObserveWorkspaceQuotePricing(quoteStore, quotePresenter, route, current)
    }
    val visibleQuote = quotes.opened?.takeIf { context == MeasurementEditContext.QUOTES && (!fullscreen || sheet != MeasurementSheet.CLOSED) }
    val frozenGeometry = remember(visibleQuote?.revisionUuid) {
        visibleQuote?.let { MeasurementGeometryCodec.read(it.frozen.source.drawingJson) }
    }
    val expandedQuote = context == MeasurementEditContext.QUOTES && quotes.expanded
    var pendingQuoteExit by remember(quotes) { mutableStateOf<(() -> Unit)?>(null) }
    val quoteRouteExit = remember(quotes) {
        { proceed: () -> Unit ->
            if (ownsEntry != null && quotes.listBusy) true
            else if (quotes.presenter?.hasUserChanges == true) {
                if (pendingQuoteExit == null) pendingQuoteExit = proceed
                true
            } else false
        }
    }
    val handleQuoteBack by rememberUpdatedState<() -> Boolean>({
        when {
            ownsEntry != null && quotes.listBusy -> true
            context != MeasurementEditContext.QUOTES -> false
            quotes.presenter?.saveState?.value?.saving == true -> true
            quotes.presenter != null -> {
                if (quotes.presenter?.hasUserChanges == true) {
                    quotes.discardPending = true
                } else quotes.closeDraft(quoteStore)
                true
            }
            context == MeasurementEditContext.QUOTES && quotes.opened != null -> { quotes.closeView(); true }
            else -> false
        }
    })
    if (active) DisposableEffect(quotes) {
        onDispose {
            if (quotes.presenter?.saveState?.value?.saving != true) quotes.closeDraft(quoteStore)
        }
    }
    var statusDetails by rememberSaveable(measurementUuid) { mutableStateOf(false) }
    var saveBlockOpen by remember { mutableStateOf(false) }
    var shapePickerOpen by remember { mutableStateOf(false) }
    var pendingShape by rememberSaveable(measurementUuid) { mutableStateOf<String?>(null) }
    fun applyShape(shape: String) {
        if (!ownsEditor()) return
        focus.clearFocus()
        model.accept(MeasurementCreateIntent.Shape(shape))
        selected = null
        pendingShape = null
    }
    val panelState = rememberSaveableStateHolder()
    val normalContourScroll = rememberScrollState()
    val fullscreenContourScroll = rememberScrollState()
    val contourScroll = if (fullscreen) fullscreenContourScroll else normalContourScroll
    var reloadConfirm by remember { mutableStateOf(false) }
    var lineSnapEnabled by rememberSaveable(measurementUuid) { mutableStateOf(true) }
    var showAdd by rememberSaveable(measurementUuid) { mutableStateOf(false) }
    var catalogSubpageBack by remember(measurementUuid) { mutableStateOf<(() -> Unit)?>(null) }
    val currentCatalogSubpageBack by rememberUpdatedState(catalogSubpageBack)
    val currentEditorState by rememberUpdatedState(state)
    var materialPicker by rememberSaveable(measurementUuid) { mutableStateOf<com.andreyceilings.shared.livepricing.BusinessRole?>(null) }
    var selectedWork by rememberSaveable(measurementUuid) { mutableStateOf<String?>(null) }
    val currentSelectedWork by rememberUpdatedState(selectedWork)
    var highlightedWorkId by remember(measurementUuid) { mutableStateOf<String?>(null) }
    // Only a drawing-origin selection may request relocation; tapping a row
    // within the Elements list must never move that list.
    var drawingRelocationTarget by remember(measurementUuid) { mutableStateOf<String?>(null) }
    var drawingSelectionRequest by remember(measurementUuid) { mutableIntStateOf(0) }
    if (active) LaunchedEffect(highlightedWorkId) {
        if (highlightedWorkId != null) {
            delay(1800)
            highlightedWorkId = null
        }
    }
    fun dismissCatalog() {
        showAdd = false
        catalogSubpageBack = null
        materialPicker = null
        focus.clearFocus()
    }
    val pointToolActive by rememberUpdatedState(state.pointElementUuid != null)
    val lineToolActive by rememberUpdatedState(state.lineElementUuid != null)
    val areaToolActive by rememberUpdatedState(state.area.tool != null)
    val currentFocus by rememberUpdatedState(focus)
    fun closeSheet() {
        currentFocus.clearFocus()
        sheet = MeasurementSheet.CLOSED
    }
    fun exitFullscreen() {
        closeSheet()
        model.cancelPointDrag(); model.cancelLineDrag(); model.cancelAreaDrag()
        fullscreen = false
        navigationGuard?.fullscreen?.value = false
    }
    val surfaceBack = remember(model, measurementUuid, navigationGuard) {
        {
            when {
                handleQuoteBack() -> true
                showAdd && currentCatalogSubpageBack != null -> {
                    currentCatalogSubpageBack?.invoke()
                    true
                }
                showAdd -> { dismissCatalog(); true }
                pointToolActive || lineToolActive || areaToolActive -> { model.cancelPlacement(); true }
                currentEditorState.lineProperties != null -> { model.dismissLineProperties(); true }
                currentEditorState.area.properties != null -> { model.dismissAreaProperties(); true }
                currentEditorState.mountingInput != null -> { model.dismissMounting(); true }
                currentSelectedWork != null -> {
                    selectedWork = null
                    model.clearDrawingSelection()
                    true
                }
                currentEditorState.selectedPointUuid != null ||
                    currentEditorState.selectedLineUuid != null ||
                    currentEditorState.area.selected != null -> {
                    model.clearDrawingSelection()
                    true
                }
                !fullscreen -> false
                sheet != MeasurementSheet.CLOSED -> { closeSheet(); true }
                else -> { exitFullscreen(); true }
            }
        }
    }
    var quoteStartPending by remember { mutableStateOf<(() -> Unit)?>(null) }
    var quoteStarting by remember { mutableStateOf(false) }
    // Conservative predictive Back visual eligibility, not another exit policy. Keep the
    // normal surfaceBack/quoteRouteExit/model.requestExit path authoritative.
    val surfaceQuiescent =
        !fullscreen && !showAdd &&
            !pointToolActive && !lineToolActive && !areaToolActive &&
            currentEditorState.lineProperties == null && currentEditorState.area.properties == null &&
            currentEditorState.mountingInput == null && currentSelectedWork == null &&
            currentEditorState.selectedPointUuid == null && currentEditorState.selectedLineUuid == null &&
            currentEditorState.area.selected == null && quotes.presenter == null && quotes.opened == null &&
            !quotes.expanded && !quotes.listBusy &&
            pendingQuoteExit == null && quoteStartPending == null && !quoteStarting &&
            !statusDetails && !saveBlockOpen && !shapePickerOpen && pendingShape == null && !reloadConfirm
    // Expand ordinary outgoing continuity independently of predictive eligibility.
    val contourCanPreview = context == MeasurementEditContext.CONTOUR && surfaceQuiescent
    val surfaceCanRetire = surfaceQuiescent
    val surfaceCanPreview by rememberUpdatedState(contourCanPreview)
    if (active) DisposableEffect(model, navigationGuard, quoteRouteExit) {
        val attached = ownsEditor()
        if (attached) {
            navigationGuard?.bindEdit(model)
            navigationGuard?.bindSurface(surfaceBack) { ownsEditor() && surfaceCanPreview }
            navigationGuard?.bindQuoteExit(quoteRouteExit)
        }
        onDispose {
            if (attached) {
                model.cancelPointDrag()
                model.cancelLineDrag()
                model.cancelAreaDrag()
                navigationGuard?.unbindEdit(model)
                navigationGuard?.unbindSurface(surfaceBack)
                navigationGuard?.unbindQuoteExit(quoteRouteExit)
            }
        }
    }
    if (active) SideEffect { if (ownsEditor()) navigationGuard?.fullscreen?.value = fullscreen }
    if (active) LaunchedEffect(model) { if (ownsEditor()) model.reconcile(keepEditing = true) }
    val currentOnCreated by rememberUpdatedState(onCreated)
    if (active) LaunchedEffect(model, state.saved) {
        if (!ownsEditor()) return@LaunchedEffect
        if (state.saved && state.creating) {
            state.createdId?.let { currentOnCreated?.invoke(it) }
            model.delivered()
        } else if (state.saved) model.resumeDetailsAfterSave()
    }
    if (active) LaunchedEffect(model, state.exitReady) { if (ownsEditor()) model.deliverPendingExit() }
    var savedFeedback by remember(model) { mutableStateOf(false) }
    if (active) LaunchedEffect(state.original.updatedAt, state.workspaceSaveConfirmed) {
        savedFeedback = state.workspaceSaveConfirmed
        if (savedFeedback) {
            delay(2200)
            savedFeedback = false
        }
    }
    // Retain quiescent panels, including the saved quote list. Active quote
    // sessions, tools and dialogs still require their own inert retirement path.
    if (!active && !surfaceCanRetire) return

    val quoteSaving = active && quotes.presenter?.saveState?.collectAsState()?.value?.saving == true
    val canLeaveSurface = active && !quoteSaving && (ownsEntry == null || !quotes.listBusy) && !state.saving && !state.checking && !state.saved && !state.exitReady
    val enabled = canLeaveSurface && !state.uncertain
    val saveConfirmed = savedFeedback && !state.dirty && !state.saving
    val parentReady = creationParent == null || creationParent is MeasurementCreateParent.Active
    val canSave = parentReady && canLeaveSurface && validation.canSave && model.canSaveMountingDraft() &&
        !state.conflict && overlay is PointOverlayState.Loaded
    val saveBlockedReason = if (!state.dirty || canSave) null else when {
        state.conflict -> stringResource(Res.string.p5b_save_conflict)
        creationParent == MeasurementCreateParent.Loading -> stringResource(Res.string.p5c_parent_loading)
        !parentReady -> stringResource(Res.string.p5c_parent_unavailable)
        validation.nameMissing -> stringResource(Res.string.p5c_name_required)
        !validation.canSave -> stringResource(Res.string.p5b_save_invalid_contour)
        state.lineProperties?.dirty == true -> {
            val input = state.lineProperties
            val line = model.displayLines().find { it.uuid == input?.uuid }
            if (input != null && line != null && model.linePropertiesCandidate(line, input) == null)
                stringResource(Res.string.p5b_save_line_invalid)
            else stringResource(Res.string.p5b_save_apply_fields)
        }
        state.area.properties?.dirty == true -> {
            val input = state.area.properties
            val area = model.displayAreas().find { it.uuid == input?.uuid }
            if (input != null && area != null && model.areaPropertiesCandidate(area, input) == null)
                stringResource(Res.string.p5b_save_area_invalid)
            else stringResource(Res.string.p5b_save_apply_fields)
        }
        state.mountingInput?.dirty == true || state.coordinates?.dirty == true ->
            stringResource(Res.string.p5b_save_apply_fields)
        state.lineStart != null || state.linePreview != null ||
            (state.area.tool != null && (state.area.vertices.isNotEmpty() || state.area.diameter.isNotBlank())) ->
                stringResource(Res.string.p5b_save_finish_placement)
        overlay !is PointOverlayState.Loaded -> stringResource(Res.string.p5b_save_wait_points)
        !model.canSaveMountingDraft() -> model.lineCapacityProblem()?.displayText()
            ?: model.areaCapacityProblem()?.displayText()
            ?: stringResource(Res.string.p5b_save_check_elements)
        else -> null
    }
    fun canStartEditorAction() = ownsEditor() && (ownsEntry == null || !quotes.listBusy)
    fun save(exit: Boolean = false) {
        if (!canStartEditorAction()) return
        focus.clearFocus(); model.commitInput()
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (exit) model.saveAndExit() else model.saveInWorkspace()
        }
    }
    fun openContext(mode: MeasurementEditContext, extent: MeasurementSheet = MeasurementSheet.COMPACT) {
        if (!canStartEditorAction()) return
        if (mode == MeasurementEditContext.CONTOUR || mode == MeasurementEditContext.ELEMENTS) lastDrawingContext = mode
        if (fullscreen) {
            if (fullscreenContext != mode) focus.clearFocus()
            fullscreenContext = mode
            if (sheet != MeasurementSheet.EXPANDED || extent == MeasurementSheet.EXPANDED) sheet = extent
        } else {
            normalContext = mode
        }
    }
    var quoteSeriesBlocked by remember { mutableStateOf(false) }
    var quoteActionError by remember { mutableStateOf(false) }
    fun prepareQuote(opened: SavedIndividualQuote?, refresh: Boolean = false) {
        if (!canStartEditorAction() || quoteStore == null || quoteStarting || model.promptForDirtyElementBeforeNavigation()) return
        val current = model.state.value
        val needsSave = current.creating || current.dirty || current.uncertain
        val proceed: () -> Unit = proceed@{
            if (!canStartEditorAction() || quoteStarting) return@proceed
            quoteStarting = true
            quoteActionError = false
            quoteSeriesBlocked = false
            focus.clearFocus()
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    val saved = if (needsSave) model.saveInWorkspace(forQuote = true) else true
                    if (!needsSave && sourceStale && !current.conflict) model.reloadDrawing()
                    if (!ownsEditor()) return@launch
                    val committed = model.state.value
                    if (!saved || committed.creating || committed.dirty || committed.conflict || committed.uncertain) {
                        quoteActionError = true
                        return@launch
                    }
                    if (!refresh) {
                        val seriesIds = if (opened == null) quoteStore.individualSeriesForCeiling(
                            committed.draft.projectId, committed.draft.recordUuid) else listOf(opened.seriesUuid)
                        if (!ownsEditor()) return@launch
                        if (seriesIds.size > 1) {
                            quoteSeriesBlocked = true
                            return@launch
                        }
                        val base = seriesIds.singleOrNull()?.let { id ->
                            quoteStore.prepareRevision(id, opened?.revisionUuid, allowDeletedSeries = opened == null)?.first ?: run {
                                quoteSeriesBlocked = opened == null
                                quoteActionError = opened != null
                                return@launch
                            }
                        }
                        if (!ownsEditor()) return@launch
                        quotes.presenter = quoteStore.newQuote(committed.draft.recordUuid, base, opened)
                        quotes.opened = null
                    }
                    quotes.measurementVersion = committed.original.updatedAt
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    quoteActionError = true
                } finally {
                    quoteStarting = false
                }
            }
        }
        if (needsSave) quoteStartPending = proceed else proceed()
    }
    fun trySelectSide(side: Int): Boolean {
        if (!ownsEditor() || !enabled || model.promptForDirtyElementBeforeNavigation()) return false
        selected = side
        selectedWork = null
        highlightedWorkId = null
        drawingRelocationTarget = null
        model.clearDrawingSelection()
        return true
    }
    fun selectSideFromField(side: Int) {
        trySelectSide(side)
    }
    fun select(side: Int) {
        if (!trySelectSide(side)) return
        if (!fullscreen) {
            openContext(MeasurementEditContext.CONTOUR)
            scope.launch { contourScroll.scrollTo(0) }
        }
    }
    fun showElements() = openContext(MeasurementEditContext.ELEMENTS)
    fun selectElement(uuid: String, select: (String) -> Unit) {
        if (!ownsEditor() || !enabled || model.promptForDirtyElementBeforeNavigation()) return
        select(uuid)
        if (showAdd) dismissCatalog()
        val placedWork = (model.displayPoints().firstOrNull { it.uuid == uuid }?.elementUuid
            ?: model.displayLines().firstOrNull { it.uuid == uuid }?.elementUuid
            ?: model.displayAreas().firstOrNull { it.uuid == uuid }?.elementUuid)
            ?.takeIf { id -> model.workspaceWorks().any { it.uuid == id } }
        selectedWork = placedWork
        highlightedWorkId = placedWork
        drawingRelocationTarget = placedWork ?: uuid
        drawingSelectionRequest++
        selected = null
        // In fullscreen, the double-tap callback (onOpenSelection) owns the sheet.
        // A single selection or a drag must never expand it.
        if (!fullscreen) showElements()
    }

    val expandPanelLabel = stringResource(Res.string.measurement_expand_panel)
    val panelOpenLabel = stringResource(Res.string.measurement_panel_open)
    val panelClosedLabel = stringResource(Res.string.measurement_panel_closed)
    val panelFullLabel = stringResource(Res.string.measurement_panel_full)
    val panelCompactLabel = stringResource(Res.string.measurement_panel_compact)
    val selectedFeature = state.selectedPointUuid ?: state.selectedLineUuid ?: state.area.selected
    val activeElementControls = selectedFeature ?: state.pointElementUuid ?: state.lineElementUuid ?: state.area.tool?.name
    val geometry = validation.geometry
    val diagnostic = remember(draft.outline, validation.geometry) {
        if (geometry == null) contourWorkspacePreview(draft) else null
    }
    val issues = validation.contourIssues
    val contourError = issues.any { it.code != MeasurementContourIssueCode.MISSING }
    val problemWalls = remember(draft.outline, issues) { draft.problemWalls(issues) }
    val contourDescription = if (diagnostic == null) null else stringResource(
        if (contourError) Res.string.p5c_contour_invalid else Res.string.p5c_contour_incomplete)
    val problem = state.problem
    val status = when {
        state.checking -> stringResource(Res.string.measurement_checking)
        problem != null -> problem.displayText()
        state.uncertain -> stringResource(Res.string.measurement_save_uncertain)
        state.conflict -> stringResource(Res.string.measurement_conflict)
        overlay is PointOverlayState.Missing -> stringResource(Res.string.measurement_missing)
        overlay is PointOverlayState.Unavailable -> stringResource(Res.string.measurement_marks_unavailable)
        overlay is PointOverlayState.Loading -> stringResource(Res.string.measurement_marks_loading)
        else -> null
    }
    val statusIsProblem = state.error != null || state.uncertain || state.conflict ||
        overlay is PointOverlayState.Missing || overlay is PointOverlayState.Unavailable
    val editorPadding = measurementEditorPadding(contentPadding, systemTopInset)
    val tabRowHeight = 48.dp
    val imeMotion = imeMotionInsets(if (active) imeInsets else WindowInsets(0, 0, 0, 0))
    val keyboard = imeMotion.current
    val imeDensity = LocalDensity.current
    val inputFocus = remember(imeInsets) { MeasurementInputFocus(imeInsets) }
    fun BoxWithConstraintsScope.bodyHeight(headerHeight: Dp) = (maxHeight - headerHeight).coerceAtLeast(0.dp)
    fun BoxWithConstraintsScope.inlineKeyboardPanel() = keyboard.getBottom(imeDensity) > 0 && maxWidth >= 480.dp && maxHeight < 140.dp

    // Keep navigation pinned during typing. Only the very short landscape
    // IME layout prioritizes the focused field and the two essential FABs.
    fun BoxWithConstraintsScope.normalTabsVisible() = !fullscreen && !inlineKeyboardPanel()

    fun BoxWithConstraintsScope.normalPanelHeight(headerHeight: Dp): Dp {
        val bodyHeight = bodyHeight(headerHeight)
        return when {
            inlineKeyboardPanel() -> maxHeight
            expandedQuote -> bodyHeight
            else -> {
                val ime = imeMotion.sample(imeDensity)
                val safeBottom = editorPadding.calculateBottomPadding()
                val (hiddenHeight, shownHeight) = ime.availableHeights(maxHeight, safeBottom, imeDensity)
                val hiddenBody = (hiddenHeight - headerHeight).coerceAtLeast(0.dp)
                val shownBody = (shownHeight - headerHeight).coerceAtLeast(0.dp)
                imeLerp(
                    (hiddenBody * 0.60f).coerceAtMost((hiddenBody - 64.dp).coerceAtLeast(0.dp)),
                    maxOf(shownBody * 0.50f,
                        minOf(192.dp + tabRowHeight, shownBody * 0.75f),
                        minOf(tabRowHeight + 88.dp, shownBody)),
                    ime.layoutFraction(safeBottom, imeDensity)
                ).coerceIn(0.dp, bodyHeight)
            }
        }
    }

    val paneActions = LocalEditorPanePreferenceActions.current
    val workspacePreferences = LocalWorkspacePreferences.current
    val sideAllowed = LocalWorkspaceSplitAllowed.current && paneActions != null
    val panelSection = WorkspaceSection.CEILING_EDITOR
    val collapsePreferred = panelSection in workspacePreferences.collapsedPanes
    val sideDirection = LocalLayoutDirection.current
    var shortcutsOpen by remember { mutableStateOf(false) }
    // A parameter or quote editor must never disappear because of an old
    // collapsed preference. Keep its original owner and present the panel.
    val panelRequired = showAdd || activeElementControls != null ||
        state.lineProperties != null || state.area.properties != null ||
        state.mountingInput != null || state.coordinates != null ||
        quotes.presenter != null || quotes.opened != null ||
        context == MeasurementEditContext.QUOTES || state.creating && !initialLengthFocusHandled
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val availableWidth = (maxWidth - editorPadding.calculateStartPadding(sideDirection) -
        editorPadding.calculateEndPadding(sideDirection)).value.toInt()
    val sideMode = AdaptiveLayoutPolicy.editorSidePaneEligible(availableWidth, sideAllowed, fullscreen, expandedQuote)
    val sideVisible = AdaptiveLayoutPolicy.editorSidePaneVisible(sideMode, collapsePreferred, panelRequired)
    // Keep the full pane measured during the reversible slide. Only explicit
    // collapse/required-panel state drives the fraction; manual resizing and
    // window/IME remeasurement do not animate width or create a new editor.
    val sizing = rememberAdaptivePaneSizing(panelSection, availableWidth, allowed = sideMode,
        preferences = workspacePreferences.withPaneCollapsed(panelSection, false))
    val paneWidth = sizing.widthDp
    val sideGap = AdaptiveLayoutPolicy.PANE_DIVIDER_DP.dp
    val paneFraction by animateFloatAsState(
        targetValue = if (collapsePreferred && !panelRequired) 0f else 1f,
        animationSpec = tween(ADAPTIVE_PANE_MOTION_MILLIS),
    )
    val reserveWidth = if (paneWidth != null) (paneWidth.dp + sideGap) * paneFraction else 0.dp
    val canChangePanel = canLeaveSurface && ownsEditor() && !state.exitRequested &&
        !quoteStarting && pendingQuoteExit == null && quoteStartPending == null
    fun updatePaneWidth(width: Int?) {
        if (sideVisible && canChangePanel && ownsEditor() && model.state.value.let { !it.saving && !it.checking && !it.exitRequested })
            paneActions?.changeWidth?.invoke(width)
    }
    fun toggleSidePanel() {
        if (!canChangePanel || !ownsEditor() || panelRequired) return
        if (model.promptForDirtyElementBeforeNavigation()) return
        focus.clearFocus()
        paneActions?.changeCollapsed?.invoke(!collapsePreferred)
    }
    CeilingsWorkspaceScaffold(
        safePadding = editorPadding,
        keyboard = keyboard,
        fullscreen = fullscreen,
        clipOverlay = sideMode,
        header = {
            val inlineKeyboardPanel = inlineKeyboardPanel()
            Column(Modifier.fillMaxWidth().testTag("measurement-edit-header")) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MeasurementEditorFab(
                        label = stringResource(Res.string.p5c_back),
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        enabled = canLeaveSurface,
                        modifier = Modifier.testTag("measurement-edit-back")
                    ) {
                        if (ownsEditor() && !surfaceBack()) {
                            if (navigationGuard != null) onBack()
                            else if (!quoteRouteExit { model.requestExit(onBack) }) model.requestExit(onBack)
                        }
                    }
                    if (inlineKeyboardPanel) Spacer(Modifier.weight(1f)) else Column(Modifier.weight(1f)) {
                        Text(draft.name.ifBlank { stringResource(Res.string.p5c_ceiling) }, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                    }
                    if (!inlineKeyboardPanel) {
                        if (sideMode) {
                            MeasurementIconAction(
                                stringResource(if (sideVisible) Res.string.adaptive_hide_editor_pane else Res.string.adaptive_show_editor_pane),
                                if (sideVisible != (sideDirection == LayoutDirection.Rtl)) Icons.Default.KeyboardArrowRight else Icons.Default.KeyboardArrowLeft,
                                canChangePanel && !panelRequired,
                            ) { toggleSidePanel() }
                            MeasurementIconAction(stringResource(Res.string.adaptive_editor_shortcuts), Icons.Default.Keyboard,
                                canChangePanel) { if (ownsEditor()) shortcutsOpen = true }
                        }
                        MeasurementIconAction(stringResource(Res.string.measurement_undo), Icons.AutoMirrored.Filled.Undo, enabled && state.canUndo) {
                            if (ownsEditor()) {
                                focus.clearFocus()
                                model.undo()
                            }
                        }
                        MeasurementIconAction(stringResource(Res.string.measurement_redo), Icons.AutoMirrored.Filled.Redo, enabled && state.canRedo) {
                            if (ownsEditor()) {
                                focus.clearFocus()
                                model.redo()
                            }
                        }
                        MeasurementIconAction(
                            if (fullscreen) stringResource(Res.string.measurement_exit_fullscreen) else stringResource(Res.string.measurement_fullscreen),
                            if (fullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                            canLeaveSurface
                        ) {
                            if (!ownsEditor() || model.promptForDirtyElementBeforeNavigation()) return@MeasurementIconAction
                            if (fullscreen) exitFullscreen() else {
                                focus.clearFocus()
                                fullscreenContext = when (normalContext) {
                                    MeasurementEditContext.CONTOUR, MeasurementEditContext.ELEMENTS -> normalContext
                                    else -> lastDrawingContext
                                }
                                sheet = MeasurementSheet.CLOSED
                                fullscreen = true
                            }
                        }
                    }
                    val showContourIssues = contourDescription != null && !state.conflict && parentReady
                    val feedback = if (showContourIssues) contourDescription else saveBlockedReason
                    if (active) LaunchedEffect(feedback, issues, context) { saveBlockOpen = false }
                    if (feedback != null && enabled) {
                        val explanations = if (showContourIssues) issues.map { it.displayMessage(draft) }.distinct()
                        else listOf(feedback)
                        val warningInk = ceilingsStatusColors(MaterialTheme.colorScheme.surface.luminance() < 0.5f).warning
                        MeasurementValidationFeedback(
                            label = if (showContourIssues) feedback else stringResource(Res.string.p5b_save_show_reason),
                            messages = explanations, expanded = saveBlockOpen, onExpanded = { if (ownsEditor()) saveBlockOpen = it },
                            tint = if (showContourIssues && !contourError) warningInk else MaterialTheme.colorScheme.error
                        )
                    }
                    val savingLabel = stringResource(Res.string.p5b_saving_measurement)
                    val savedLabel = stringResource(Res.string.p5b_saved_measurement)
                    val dirtyLabel = stringResource(Res.string.p5b_unsaved_measurement)
                    val cleanLabel = stringResource(Res.string.p5b_clean_measurement)
                    MeasurementEditorFab(
                        label = stringResource(Res.string.p5b_save_measurement),
                        icon = if (saveConfirmed) Icons.Default.Check else Icons.Default.Save,
                        // If the draft is dirty, Save stays tappable so it can explain a
                        // validation blocker. A blocked tap MUST NOT write anything.
                        enabled = enabled && state.dirty,
                        confirmed = saveConfirmed,
                        modifier = Modifier.testTag("measurement-edit-save").semantics {
                            stateDescription = when {
                                state.saving -> savingLabel
                                saveConfirmed -> savedLabel
                                saveBlockedReason != null -> saveBlockedReason
                                state.dirty -> dirtyLabel
                                else -> cleanLabel
                            }
                            liveRegion = LiveRegionMode.Polite
                        },
                        onClick = { if (ownsEditor()) { if (canSave) save() else saveBlockOpen = true } }
                    )
                }
                val live = (draftPricing as? DraftPricingResult.Loaded)?.preview
                val catalogCurrency = when (val basis = pricingBasis) {
                    is DraftPricingBasis.Created -> basis.catalog.currency
                    is DraftPricingBasis.Saved -> basis.read.catalog.currency
                    else -> com.andreyceilings.shared.money.LocalBaseEstimateCurrency.current
                }
                MeasurementGeometrySummary(frozenGeometry ?: validation.geometry,
                    if (visibleQuote != null) visibleQuote.frozen.amounts.finalCents else live?.bucketAmount(PricingBucket.CONFIRMED),
                    visibleQuote == null && live?.let {
                        it.mandatoryProblems.isNotEmpty() || it.unresolvedItems.any { row -> row.bucket == PricingBucket.CONFIRMED }
                    } == true,
                    historical = visibleQuote != null,
                    currency = visibleQuote?.frozen?.currency ?: catalogCurrency)

            }
        },
        overlay = { headerHeight ->
            val inlineKeyboardPanel = inlineKeyboardPanel()
            if (status != null && (!inlineKeyboardPanel || statusIsProblem)) {
                val position = if (inlineKeyboardPanel) Modifier.align(Alignment.TopEnd).padding(end = 56.dp)
                else Modifier.align(Alignment.TopStart).padding(top = headerHeight)
                Box(position) {
                    val critical = state.conflict || state.uncertain || state.saveFailed
                    Row(
                        modifier = if (critical) Modifier.background(
                            MaterialTheme.colorScheme.errorContainer, CircleShape).padding(end = 8.dp) else Modifier,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MeasurementIconAction(stringResource(Res.string.measurement_show_message), Icons.Default.Info,
                            enabled = active,
                            modifier = Modifier.testTag("measurement-edit-status").semantics {
                                stateDescription = status
                                liveRegion = LiveRegionMode.Polite
                            },
                            tint = if (statusIsProblem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        ) { if (ownsEditor()) statusDetails = true }
                        if (critical) Text(stringResource(when {
                            state.conflict -> Res.string.p5c_save_conflict
                            state.uncertain -> Res.string.p5c_save_uncertain
                            else -> Res.string.p5c_save_failed
                        }), color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.labelMedium, maxLines = 2)
                    }
                }
            }
            val normalPanelHeight = normalPanelHeight(headerHeight)
            val ime = imeMotion.sample(imeDensity)
            val keyboardEngaged = ime.engaged
            val chromeFraction = 1f - ime.openFraction
            // Keep tabs and their camera-fit boundary EXACTLY where they were.
            // Only the scrolling panel grows beneath the transparent OS navigation
            // bar when the keyboard is hidden; the last item gets safe scroll padding.
            val normalNavigationUnderlay =
                if (!fullscreen && !sideMode) editorPadding.calculateBottomPadding() * chromeFraction else 0.dp
            val bodyHeight = bodyHeight(headerHeight)
            val visibleSheet = if (sheet == MeasurementSheet.CLOSED) lastOpenSheet else sheet
            val closedImeSheetHeight = (bodyHeight - 104.dp).coerceAtLeast(0.dp)
            val hiddenImeSheetHeight = if (expandedQuote || visibleSheet == MeasurementSheet.EXPANDED)
                closedImeSheetHeight else minOf(closedImeSheetHeight, maxHeight * 0.32f)
            val sheetMaxHeight = if (inlineKeyboardPanel) maxHeight
                else imeLerp(hiddenImeSheetHeight, bodyHeight, ime.openFraction)
            val contextPanel: @Composable (Modifier) -> Unit = { panelModifier ->
                val type = MaterialTheme.typography
                MaterialTheme(typography = type.copy(
                    bodyMedium = type.bodyMedium.copy(fontSize = type.bodyMedium.fontSize * 1.07f),
                    bodySmall = type.bodySmall.copy(fontSize = type.bodySmall.fontSize * 1.07f),
                    labelSmall = type.labelSmall.copy(fontSize = type.labelSmall.fontSize * 1.07f)
                )) {
                panelState.SaveableStateProvider(
                    "$measurementUuid:$fullscreen:${context.name}"
                ) {
                    if (context == MeasurementEditContext.QUOTES) {
                        Column(panelModifier) {
                            if (quoteActionError) Text(stringResource(Res.string.p5d_measurement_required),
                                color = MaterialTheme.colorScheme.error)
                            if (quoteSeriesBlocked) Text(stringResource(Res.string.p5d_series_blocked),
                                color = MaterialTheme.colorScheme.error)
                            if (quoteStarting) LinearProgressIndicator(Modifier.fillMaxWidth())
                            WorkspaceQuotes(quoteStore, quotes, state, Modifier.weight(1f, fill = false),
                                normalNavigationUnderlay, currentSource = !sourceStale, pricingBasis = pricingBasis,
                                onStart = { prepareQuote(it) }, onRefresh = { prepareQuote(null, refresh = true) },
                                surfaceActive = active, ownsInput = ::ownsEditor, protectListExit = ownsEntry != null)
                        }
                        return@SaveableStateProvider
                    }
                    if (context == MeasurementEditContext.COST) {
                        WorkspaceLiveCost(draftPricing, panelModifier, normalNavigationUnderlay,
                            surfaceActive = active, ownsInput = ::ownsEditor) cost@{ id ->
                            if (!ownsEditor()) return@cost false
                            val work = model.workspaceWorks().any { it.uuid == id }
                            val material = listOf(BusinessRole.CANVAS, BusinessRole.PRIMARY_PROFILE)
                                .any { role -> model.materials(role).any { it.uuid == id } }
                            if ((!work && !material) || model.promptForDirtyElementBeforeNavigation()) false
                            else {
                                dismissCatalog()
                                model.cancelPlacement()
                                model.clearDrawingSelection()
                                selected = null
                                selectedWork = if (work) id else null
                                highlightedWorkId = id
                                drawingRelocationTarget = id
                                drawingSelectionRequest++
                                showElements()
                                true
                            }
                        }
                        return@SaveableStateProvider
                    }
                    val scroll = if (context == MeasurementEditContext.CONTOUR) contourScroll else rememberScrollState()
                    val activePlacementTool = state.pointElementUuid
                        ?: state.lineElementUuid ?: state.area.tool?.name
                    var lastPlacementTool by rememberSaveable {
                        mutableStateOf(activePlacementTool)
                    }
                    if (active) LaunchedEffect(context, activePlacementTool) {
                        // An actual new placement tool belongs at the top. Selection
                        // changes (from either the drawing or the list) do not.
                        if (context == MeasurementEditContext.ELEMENTS &&
                            activePlacementTool != null && activePlacementTool != lastPlacementTool
                        ) scroll.scrollTo(0)
                        lastPlacementTool = activePlacementTool
                    }
                    CompositionLocalProvider(LocalMeasurementInputFocus provides inputFocus) {
                        val elementsContext = context == MeasurementEditContext.ELEMENTS
                        val panelTag = Modifier.testTag("measurement-edit-context-panel")
                        Column(panelModifier.fillMaxWidth().then(if (elementsContext) panelTag else Modifier)) {
                            if (context == MeasurementEditContext.ELEMENTS) WorkspaceElementsHeader(
                                canvas = model.materials(com.andreyceilings.shared.livepricing.BusinessRole.CANVAS),
                                profile = model.materials(com.andreyceilings.shared.livepricing.BusinessRole.PRIMARY_PROFILE),
                                activeRole = if (showAdd) materialPicker else null,
                                highlightedUuid = highlightedWorkId,
                                enabled = enabled && overlay is PointOverlayState.Loaded &&
                                    (state.creating || validation.geometry != null),
                                onMaterial = { role ->
                                    if (ownsEditor() && !model.promptForDirtyElementBeforeNavigation()) {
                                        focus.clearFocus()
                                        materialPicker = role
                                        showAdd = true
                                        if (fullscreen) sheet = MeasurementSheet.EXPANDED
                                        scope.launch { scroll.scrollTo(0) }
                                    }
                                },
                                onAdd = {
                                    if (ownsEditor() && !model.promptForDirtyElementBeforeNavigation()) {
                                        focus.clearFocus()
                                        materialPicker = null
                                        showAdd = true
                                        if (fullscreen) sheet = MeasurementSheet.EXPANDED
                                        scope.launch { scroll.scrollTo(0) }
                                    }
                                }
                            )
                            val scrollBounds = if (!elementsContext && !fullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
                            Column(scrollBounds.then(if (elementsContext) Modifier else panelTag)
                                .verticalScroll(scroll, enabled = active)
                                .then(if (elementsContext) Modifier.testTag("p5b-elements-scroll") else Modifier)
                                .padding(start = 10.dp, end = 10.dp, top = if (context == MeasurementEditContext.CONTOUR) 14.dp else 6.dp,
                                    bottom = 12.dp + normalNavigationUnderlay),
                                verticalArrangement = Arrangement.spacedBy(if (sideMode && LocalWorkspaceSpacing.current == WorkspaceSpacing.COMPACT) 6.dp else 8.dp)) {
                            when (context) {
                                MeasurementEditContext.CONTOUR -> {
                                    MeasurementShapePicker(
                                        draft.shape, enabled && active, showDialogs = active,
                                        onDialogVisibilityChanged = { if (ownsEditor()) {
                                            shapePickerOpen = it
                                            if (it) initialLengthFocusHandled = true
                                        } },
                                    ) { shape ->
                                        if (ownsEditor() && shape != draft.shape && !model.promptForDirtyElementBeforeNavigation()) {
                                            if (draft.outline.hasEnteredDimensions()) pendingShape = shape
                                            else applyShape(shape)
                                        }
                                    }
                                    val nameFocus = remember { FocusRequester() }
                                    val notesFocus = remember { FocusRequester() }
                                    val firstLengthFocus = remember { FocusRequester() }
                                    MeasurementSelectedFields(model, draft, selected, validation, enabled && active, ::selectSideFromField,
                                        followingField = nameFocus, showDialogs = active, ownsEditor = ::ownsEditor,
                                        firstField = firstLengthFocus,
                                        onFieldFocused = { initialLengthFocusHandled = true })
                                    val initialFocusEligible = active && enabled && parentReady && state.creating &&
                                        !fullscreen && !shapePickerOpen && !state.dirty &&
                                        draft.outline !is MeasurementOutlineDraft.Captured
                                    LaunchedEffect(model, initialFocusEligible, draft.shape) {
                                        if (initialFocusEligible && !initialLengthFocusHandled) {
                                            try {
                                                // Allow the ordinary entry motion (300 ms) and field layout to settle.
                                                delay(320)
                                                withFrameNanos { }
                                                if (!initialLengthFocusHandled && ownsEditor() &&
                                                    model.state.value.creating && !model.state.value.dirty) {
                                                    initialLengthFocusHandled = true
                                                    firstLengthFocus.requestFocus()
                                                }
                                            } finally {
                                                // Never reopen the IME after leaving or cancelling this attempt.
                                                initialLengthFocusHandled = true
                                            }
                                        }
                                    }
                                    CompactOutlinedStringField(draft.name,
                                        { if (ownsEditor()) model.accept(MeasurementCreateIntent.Name(it), grouped = true) },
                                        label = stringResource(Res.string.p5b_measurement_name),
                                        enabled = enabled && active,
                                        modifier = Modifier.fillMaxWidth()
                                            .testTag("measurement-edit-contour-name").focusRequester(nameFocus)
                                            .onFocusChanged { if (ownsEditor()) {
                                                if (it.isFocused) {
                                                    initialLengthFocusHandled = true
                                                    model.beginInput()
                                                } else model.commitInput()
                                            } },
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                        keyboardActions = KeyboardActions(onNext = { if (ownsEditor()) notesFocus.requestFocus() }),
                                        isError = validation.nameMissing)
                                    CompactOutlinedStringField(draft.notes,
                                        { if (ownsEditor()) model.accept(MeasurementCreateIntent.Notes(it), grouped = true) },
                                        label = stringResource(Res.string.p5b_measurement_notes),
                                        enabled = enabled && active, maxLines = 3,
                                        modifier = Modifier.fillMaxWidth()
                                            .testTag("measurement-edit-contour-notes").focusRequester(notesFocus)
                                            .onFocusChanged { if (ownsEditor()) {
                                                if (it.isFocused) {
                                                    initialLengthFocusHandled = true
                                                    model.beginInput()
                                                } else model.commitInput()
                                            } })
                                }
                                MeasurementEditContext.ELEMENTS -> {
                                    val canEdit = enabled && validation.geometry != null && overlay is PointOverlayState.Loaded
                                    if (showAdd) WorkspaceCatalogSearch(model, materialPicker, ::dismissCatalog,
                                        onNestedBackChange = { catalogSubpageBack = it },
                                        onExistingWork = { workId ->
                                            if (!model.promptForDirtyElementBeforeNavigation()) {
                                                model.clearDrawingSelection()
                                                selectedWork = workId
                                                highlightedWorkId = workId
                                                dismissCatalog()
                                            }
                                        }
                                    ) {
                                        selected = null
                                        selectedWork = null
                                        model.clearDrawingSelection()
                                        dismissCatalog()
                                    } else {
                                        WorkspacePlacementTools(model, state, canEdit, lineSnapEnabled) { lineSnapEnabled = it }
                                        // Free obstacles/holes are NOT paid catalog work. They
                                        // must still be selectable in the same Elements list.
                                        val standaloneArea = model.displayAreas().firstOrNull {
                                            it.uuid == state.area.selected && it.elementUuid == null
                                        }
                                        val standaloneEditorOpen = standaloneArea != null && (
                                            state.area.properties?.uuid == standaloneArea.uuid ||
                                            (state.area.mountingIndex != null && state.mountingInput != null)
                                        )
                                        // A single tap shows/highlights the row; only an explicit
                                        // settings action or fullscreen double-tap opens the editor.
                                        if (selectedWork == null && (standaloneArea == null || standaloneEditorOpen))
                                            WorkspaceGeometryPanel(model, state, canEdit, lineSnapEnabled) { lineSnapEnabled = it }
                                        if (activeElementControls == null ||
                                            (selectedFeature != null && selectedWork != null) ||
                                            (standaloneArea != null && !standaloneEditorOpen)) {
                                            WorkspaceWorkList(
                                                model, canEdit, selectedWork, highlightedWorkId,
                                                drawingRelocationTarget, drawingSelectionRequest, normalNavigationUnderlay,
                                                surfaceActive = active, ownsInput = ::ownsEditor,
                                                onSelect = { work ->
                                                    if (ownsEditor() && !model.promptForDirtyElementBeforeNavigation()) {
                                                        // List-origin tap: preserve the exact scroll position.
                                                        drawingRelocationTarget = null
                                                        highlightedWorkId = null
                                                        model.clearDrawingSelection()
                                                        selectedWork = work
                                                    }
                                                },
                                                onOpenGeometry = {
                                                    if (ownsEditor()) {
                                                        selectedWork = null
                                                        scope.launch { scroll.animateScrollTo(0) }
                                                    }
                                                }
                                            )
                                            WorkspaceStandaloneAreaList(
                                                model, canEdit, state.area.selected,
                                                drawingRelocationTarget, drawingSelectionRequest, normalNavigationUnderlay,
                                                surfaceActive = active, ownsInput = ::ownsEditor,
                                                onSelect = { id ->
                                                    if (ownsEditor() && !model.promptForDirtyElementBeforeNavigation()) {
                                                        // A note tapped within the list should only highlight;
                                                        // never auto-scroll or return to the beginning.
                                                        drawingRelocationTarget = null
                                                        if (id == null) model.clearDrawingSelection()
                                                        else model.selectArea(id)
                                                        selectedWork = null
                                                        highlightedWorkId = null
                                                    }
                                                },
                                                onOpenGeometry = { id ->
                                                    if (ownsEditor() && !model.promptForDirtyElementBeforeNavigation()) {
                                                        drawingRelocationTarget = null
                                                        model.selectArea(id)
                                                        model.openAreaProperties()
                                                        selectedWork = null
                                                        scope.launch { scroll.animateScrollTo(0) }
                                                    }
                                                },
                                                onDelete = { id ->
                                                    if (ownsEditor() && !model.promptForDirtyElementBeforeNavigation()) {
                                                        drawingRelocationTarget = null
                                                        model.selectArea(id)
                                                        model.deleteArea() // Draft + Undo; SQL only on global Save.
                                                        selectedWork = null
                                                        highlightedWorkId = null
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                                MeasurementEditContext.COST, MeasurementEditContext.QUOTES -> Unit
                            }
                            }
                        }
                    }
                }
                }
            }
            val showNormalTabs = normalTabsVisible()
            if (!sideMode || paneWidth != null && paneFraction > 0f) Column((if (sideMode && paneWidth != null)
                Modifier.align(Alignment.TopEnd).width(paneWidth.dp).fillMaxHeight().padding(top = headerHeight)
                    .graphicsLayer {
                        val sign = if (sideDirection == LayoutDirection.Rtl) -1f else 1f
                        translationX = sign * (paneWidth.dp + sideGap).toPx() * (1f - paneFraction)
                    }
                    .then(if (sideVisible) Modifier else Modifier.clearAndSetSemantics {}
                        .focusProperties { canFocus = false }
                        .onPreviewKeyEvent { true }
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                            }
                        })
                    .testTag("measurement-edit-side-panel")
                else Modifier.align(Alignment.BottomCenter).fillMaxWidth()).then(
                if (fullscreen || sideMode) Modifier else Modifier
                    .height(normalPanelHeight + normalNavigationUnderlay)
                    .offset(y = normalNavigationUnderlay)
                    .testTag("measurement-edit-normal-panel")
            ).then(if (inlineKeyboardPanel && !sideMode) Modifier.padding(start = 60.dp,
                end = if (statusIsProblem) 112.dp else 60.dp) else Modifier)) {
                if (sideMode && paneWidth != null) Row(
                    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                ) {
                    AdaptivePaneResizeHandle(panelSection, sizing.contentWidthDp, paneWidth,
                        onPreviewWidth = sizing.preview, onCommitWidth = ::updatePaneWidth,
                        onReset = { updatePaneWidth(null) }, enabled = canChangePanel)
                    Text(context.displayLabel(), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = { updatePaneWidth(null) }, enabled = canChangePanel,
                        modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Refresh, stringResource(Res.string.adaptive_pane_reset))
                    }
                }
                if (showNormalTabs) Row(
                    Modifier.fillMaxWidth().testTag("measurement-edit-tab-row"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MeasurementEditContext.entries.forEach { mode ->
                        val active = context == mode
                        val label = mode.displayLabel()
                        Surface(
                            modifier = (if (sideMode || active) Modifier.weight(1f) else Modifier.width(48.dp))
                                .height(tabRowHeight).padding(vertical = if (sideMode) 0.dp else 4.dp)
                                .testTag("measurement-edit-context-${mode.name.lowercase()}"),
                            color = if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                Modifier.fillMaxSize().selectable(active, enabled = canLeaveSurface && ownsEditor(), role = Role.Tab) {
                                    if (ownsEditor() && !active && !model.promptForDirtyElementBeforeNavigation()) {
                                        focus.clearFocus()
                                        openContext(mode)
                                    }
                                },
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(mode.tabIcon(), contentDescription = if (active && !sideMode) null else label, modifier = Modifier.size(18.dp))
                                if (active && !sideMode) Text(label, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                AnimatedVisibility(visible = fullscreen,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 }) {
                    if (fullscreen) ImeChromeSlot(CeilingsFabProfile.COMPACT.touchSize, chromeFraction, !keyboardEngaged) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                        for (mode in listOf(MeasurementEditContext.CONTOUR, MeasurementEditContext.ELEMENTS)) {
                            val expanded = sheet != MeasurementSheet.CLOSED && context == mode
                            MeasurementEditorFab(
                                label = mode.displayLabel(),
                                icon = mode.tabIcon(),
                                enabled = canLeaveSurface && !keyboardEngaged,
                                modifier = Modifier.testTag("measurement-edit-context-${mode.name.lowercase()}")
                                    .measurementSheetDrag(
                                        onUp = { if (!imeMotion.sample(imeDensity).engaged) openContext(mode, MeasurementSheet.EXPANDED) },
                                        onDown = { if (!imeMotion.sample(imeDensity).engaged) closeSheet() })
                                    .semantics {
                                        stateDescription = if (expanded) panelOpenLabel else panelClosedLabel
                                        customActions = listOf(CustomAccessibilityAction(expandPanelLabel) {
                                            if (imeMotion.sample(imeDensity).engaged) false
                                            else { openContext(mode, MeasurementSheet.EXPANDED); true }
                                        })
                                    }
                            ) {
                                if (!imeMotion.sample(imeDensity).engaged) {
                                    if (expanded) closeSheet() else openContext(mode)
                                }
                            }
                        }
                    }
                    }
                }
                if (!fullscreen) {
                    Surface(Modifier.fillMaxWidth().weight(1f).testTag("measurement-edit-panel-surface"), shape = WorkspacePanelShape,
                        color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        contextPanel(Modifier.fillMaxSize())
                    }
                } else AnimatedVisibility(
                    visible = sheet != MeasurementSheet.CLOSED,
                    enter = expandVertically(tween(SheetMotionMillis), expandFrom = Alignment.Bottom),
                    exit = shrinkVertically(tween(SheetMotionMillis), shrinkTowards = Alignment.Bottom)
                ) {
                    Column(Modifier.fillMaxWidth().then(
                        if (keyboardEngaged) Modifier else Modifier.animateContentSize(
                            animationSpec = tween(SheetMotionMillis), alignment = Alignment.BottomCenter)
                    )) {
                        ImeChromeSlot(48.dp, chromeFraction, !keyboardEngaged) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                IconButton(
                                    onClick = { if (!imeMotion.sample(imeDensity).engaged) closeSheet() },
                                    enabled = !keyboardEngaged,
                                    modifier = Modifier.size(48.dp).testTag("measurement-edit-sheet-handle")
                                        .measurementSheetDrag(
                                            onUp = { if (!imeMotion.sample(imeDensity).engaged) sheet = MeasurementSheet.EXPANDED },
                                            onDown = { if (!imeMotion.sample(imeDensity).engaged) closeSheet() }
                                        )
                                        .semantics {
                                            stateDescription = if (visibleSheet == MeasurementSheet.EXPANDED) panelFullLabel else panelCompactLabel
                                            customActions = listOf(CustomAccessibilityAction(expandPanelLabel) {
                                                if (imeMotion.sample(imeDensity).engaged) false
                                                else { sheet = MeasurementSheet.EXPANDED; true }
                                            })
                                        },
                                    colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                                ) {
                                    Box(Modifier.size(40.dp, 24.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
                                        contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = stringResource(Res.string.measurement_close_panel),
                                            modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                        Surface(Modifier.fillMaxWidth(), shape = WorkspacePanelShape,
                            color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
                            contextPanel(Modifier.heightIn(max = sheetMaxHeight))
                        }
                    }
                }
            }
        }
    ) { headerHeight ->
        val normalPanelHeight = normalPanelHeight(headerHeight)
        val ime = imeMotion.sample(imeDensity)
        val inlineKeyboardPanel = inlineKeyboardPanel()
        val tabBleed = if (!sideMode && normalTabsVisible()) minOf(tabRowHeight, normalPanelHeight) else 0.dp
        val headerBleed = if (!fullscreen && !inlineKeyboardPanel) headerHeight else 0.dp
        Column(Modifier.fillMaxSize().padding(end = reserveWidth)) {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                if (!expandedQuote) {
                    if (frozenGeometry != null && visibleQuote != null) {
                        val source = visibleQuote.frozen.source
                        key(visibleQuote.revisionUuid) {
                            val historyLabel = stringResource(Res.string.p5d_frozen_drawing)
                            MeasurementDrawing(MeasurementGeometryView.Captured(frozenGeometry),
                                modifier = Modifier.fillMaxSize().semantics { contentDescription = historyLabel },
                                interactive = true, inputEnabled = active, ownsInput = ::ownsEditor,
                                fillAvailableHeight = true, showSideLegend = false, workspaceOrientation = true,
                                retainCameraOnResize = true, pointPlacements = source.points,
                                linePlacements = source.lines, areaFeatures = source.areas)
                        }
                    } else panelState.SaveableStateProvider("$measurementUuid:live-drawing") {
                        MeasurementDrawing(geometry?.let { MeasurementGeometryView.Captured(it) } ?: MeasurementGeometryView.Unavailable,
                            diagnosticContour = diagnostic, diagnosticDescription = contourDescription,
                            problemWalls = problemWalls, workspaceOrientation = true,
                            modifier = Modifier.fillMaxSize(), interactive = true, inputEnabled = active,
                            ownsInput = ::ownsEditor,
                            fillAvailableHeight = true, showSideLegend = false,
                            retainCameraOnResize = true, autoRefitUnadjustedOnResize = true,
                            autoFitOnFullscreenChange = true,
                            desktopShortcuts = true,
                            onShortcut = { shortcut ->
                                if (!ownsEditor() || !canLeaveSurface) false else when (shortcut) {
                                    DrawingShortcut.SAVE -> {
                                        if (enabled && state.dirty) { if (canSave) save() else saveBlockOpen = true }
                                        true
                                    }
                                    DrawingShortcut.UNDO -> { if (enabled && state.canUndo) { focus.clearFocus(); model.undo() }; true }
                                    DrawingShortcut.REDO -> { if (enabled && state.canRedo) { focus.clearFocus(); model.redo() }; true }
                                }
                            },
                            verticalViewControls = ime.openFraction < 1f, showWorkspaceGrid = true,
                            viewControlsFraction = 1f - ime.openFraction,
                            viewControlsEnabled = !ime.engaged,
                            // The Spacer below already reserves the panel EXCEPT its
                            // overlaid tab row. Canvas therefore ends at the tab row's
                            // BOTTOM, not its visible TOP. Keep Canvas full sized for the
                            // grid/gestures, but exclude the measured tab-row height from
                            // camera fit, hit testing and viewport controls. Do NOT
                            // subtract normalPanelHeight a second time.
                            viewportPadding = PaddingValues(
                                top = headerBleed,
                                bottom = if (fullscreen) editorPadding.calculateBottomPadding() else tabBleed
                            ),
                            onOpenSelection = if (fullscreen || sideMode) { wall ->
                                if (enabled) {
                                    if (wall) {
                                        if (selected != null && !model.promptForDirtyElementBeforeNavigation()) {
                                            if (sideMode && collapsePreferred) paneActions?.changeCollapsed?.invoke(false)
                                            openContext(MeasurementEditContext.CONTOUR)
                                            scope.launch { contourScroll.scrollTo(0) }
                                        }
                                    } else {
                                        // A double-tap enters the actual geometry editor.
                                        // Single tap only selects/highlights and never expands.
                                        if (!model.promptForDirtyElementBeforeNavigation()) {
                                            when {
                                                state.selectedPointUuid != null -> model.openMounting()
                                                state.selectedLineUuid != null -> model.openLineProperties()
                                                state.area.selected != null -> model.openAreaProperties()
                                            }
                                            selectedWork = null
                                            showElements()
                                        }
                                    }
                                }
                            } else null,
                            fitTop = if (fullscreen) headerHeight else 0.dp,
                            fitBottom = if (fullscreen) 56.dp else 0.dp,
                            cameraFitReady = active && !ime.engaged &&
                                overlay !is PointOverlayState.Loading && !state.checking,
                            selectedSide = selected, onSelectSide = ::select, fullscreen = fullscreen,
                            onEmptyTap = {
                                if (ownsEditor() && enabled && !model.promptForDirtyElementBeforeNavigation()) {
                                    selected = null
                                    selectedWork = null
                                    model.clearDrawingSelection()
                                    if (fullscreen && sheet != MeasurementSheet.CLOSED) closeSheet()
                                }
                            },
                            pointPlacements = if (overlay is PointOverlayState.Loaded && geometry != null) model.displayPoints() else emptyList(), fitPointPlacements = true,
                            selectedPointUuid=state.selectedPointUuid,onSelectPoint = { selectElement(it, model::selectPoint) },
                            placementMode = enabled && geometry != null && state.pointElementUuid != null,
                            workspacePointPlacement = true,
                            relatedElementUuid = selectedWork,
                            onBeginLineHandleDrag = { id, handle -> if (ownsEditor()) model.beginLineHandleDrag(id, handle) },
                            onBeginAreaHandleDrag = { id, vertex -> if (ownsEditor()) model.beginAreaHandleDrag(id, vertex) },
                            onPlacePoint = { x, y ->
                                if (ownsEditor() && model.placeWorkspacePoint(x, y)) {
                                    selected = null
                                    showElements()
                                }
                            },
                            pointEditingEnabled=enabled && overlay is PointOverlayState.Loaded && validation.geometry!=null,editPointsInFullscreen=true,
                            pointDrag=state.drag,onBeginPointDrag={ id -> if (ownsEditor()) model.beginPointDrag(id) },onPreviewPointDrag={ x, y -> if (ownsEditor()) model.previewPointDrag(x, y) },
                            onFinishPointDrag={ if (ownsEditor()) model.finishPointDrag() },onCancelPointDrag={ if (ownsEditor()) model.cancelPointDrag() },
                            mountingDimensions=if(geometry==null) emptyList() else mountingDimensions(model.displayPoints().find { it.uuid==state.selectedPointUuid },geometry,model.draftWalls())+
                                model.displayLines().find {it.uuid==state.selectedLineUuid}?.takeUnless {it.unresolved}?.let {line ->
                                    mountingDimensions(line.endpoint(true),geometry,model.draftWalls())+mountingDimensions(line.endpoint(false),geometry,model.draftWalls())
                                }.orEmpty()+model.displayAreas().find {it.uuid==state.area.selected}?.takeUnless {it.unresolved}?.let {a ->
                                    mountingDimensions(a.point(state.area.mountingIndex ?: state.area.moveVertex ?: 0),geometry,model.draftWalls())
                                }.orEmpty(),
                            areaFeatures=if (geometry == null) emptyList() else model.displayAreas() +
                                listOfNotNull(model.areaCreationShape()?.let { shape ->
                                    AreaFeature("area-preview", state.draft.recordUuid, shape, state.original.updatedAt, 0, 0, role = state.area.role)
                                }),
                            selectedAreaUuid=state.area.selected,areaPlacementMode=enabled && geometry!=null && state.area.tool!=null,onAreaTap={ x, y -> if (ownsEditor()) model.areaTap(x, y) },onSelectArea = { selectElement(it, model::selectArea) },
                            areaEditingEnabled=enabled && validation.geometry!=null,areaDrag=state.area.drag,areaCreationPoints=state.area.vertices,
                            onBeginAreaDrag={ id -> if (ownsEditor()) model.beginAreaDrag(id) },onPreviewAreaDrag={ x, y -> if (ownsEditor()) model.previewAreaDrag(x, y) },onFinishAreaDrag={ if (ownsEditor()) model.finishAreaDrag() },onCancelAreaDrag={ if (ownsEditor()) model.cancelAreaDrag() },
                            linePlacements=if (geometry == null) emptyList() else model.displayLines() + listOfNotNull(state.linePreview),selectedLineUuid=state.selectedLineUuid,
                            linePlacementMode=enabled && geometry!=null && state.lineElementUuid!=null,onLineTap={ x, y -> if (ownsEditor()) model.lineTap(x, y) },onSelectLine = { selectElement(it, model::selectLine) },
                            lineCreationKey = state.lineElementUuid,
                            lineSnapEnabled = lineSnapEnabled,
                            onFinishLineCreation = { start, end ->
                                (ownsEditor() && model.finishWorkspaceLine(start, end)).also { completed ->
                                    if (completed) {
                                        selected = null
                                        showElements()
                                    }
                                }
                            },
                            lineStartPoint=state.lineStart,lineEditingEnabled=enabled && validation.geometry!=null,lineDrag=state.lineDrag,onBeginLineDrag={ id -> if (ownsEditor()) model.beginLineDrag(id) },
                            onPreviewLineDrag={ x, y -> if (ownsEditor()) model.previewLineDrag(x, y) },onFinishLineDrag={ if (ownsEditor()) model.finishLineDrag() },onCancelLineDrag={ if (ownsEditor()) model.cancelLineDrag() },
                            mountingWallOrdinals=if(validation.geometry==null) emptyList() else model.displayPoints().find { it.uuid==state.selectedPointUuid }?.mounting?.anchor?.let { a ->
                                model.draftWalls().filter { it.uuid==a.firstWall || it.uuid==a.secondWall }.map { it.ordinal } }.orEmpty())
                    }
                }
            }
            if (!fullscreen && !sideMode) Spacer(Modifier.height(normalPanelHeight - tabBleed))
        }
    }
    }
    if (!active) return
    if (shortcutsOpen) AlertDialog(
        onDismissRequest = { shortcutsOpen = false },
        title = { Text(stringResource(Res.string.adaptive_editor_shortcuts)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(Res.string.adaptive_editor_shortcuts_hint))
                Text(stringResource(Res.string.adaptive_editor_shortcuts_camera))
                Text(stringResource(Res.string.adaptive_editor_shortcuts_edit))
            }
        },
        confirmButton = { TextButton(onClick = { shortcutsOpen = false }) {
            Text(stringResource(Res.string.oc_close))
        } },
    )
    // Confirmation belongs to the entire workspace, not to a selected row.
    // A hidden/unmounted editor must never make a dirty draft impossible to dismiss.
    val lineDismiss = state.linePropertiesDismiss && state.lineProperties != null
    val areaDismiss = state.area.dismissProperties && state.area.properties != null
    if (lineDismiss || areaDismiss) AlertDialog(
        onDismissRequest = {
            if (ownsEditor()) {
                if (lineDismiss) model.continueLineProperties() else model.continueAreaProperties()
            }
        },
        title = { Text(stringResource(Res.string.p5b_discard_parameters_title)) },
        text = { Text(stringResource(Res.string.p5b_discard_parameters_message)) },
        confirmButton = {
            TextButton(onClick = {
                if (ownsEditor()) {
                    if (lineDismiss) model.continueLineProperties() else model.continueAreaProperties()
                }
            }) { Text(stringResource(Res.string.p5b_discard_parameters_continue)) }
        },
        dismissButton = {
            TextButton(onClick = {
                if (ownsEditor()) {
                    if (lineDismiss) model.discardLineProperties() else model.discardAreaProperties()
                }
            }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text(stringResource(Res.string.p5b_discard_parameters_confirm))
            }
        }
    )

    quoteStartPending?.let { proceed ->
        AlertDialog(onDismissRequest = { quoteStartPending = null },
            title = { Text(stringResource(Res.string.p5d_save_measurement)) },
            text = { Text(stringResource(Res.string.p5d_measurement_required)) },
            dismissButton = { TextButton(onClick = { quoteStartPending = null }) { Text(stringResource(Res.string.p5d_cancel)) } },
            confirmButton = { TextButton(onClick = { quoteStartPending = null; proceed() }) {
                Text(stringResource(Res.string.p5d_save_continue))
            } })
    }
    pendingShape?.let { shape ->
        AlertDialog(
            onDismissRequest = { pendingShape = null },
            title = { Text(stringResource(Res.string.p5c_reset_dimensions_title)) },
            text = { Text(stringResource(Res.string.p5c_reset_dimensions_message)) },
            dismissButton = {
                TextButton(onClick = { applyShape(shape) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text(stringResource(Res.string.p5c_reset_dimensions))
                }
            },
            confirmButton = {
                TextButton(onClick = { pendingShape = null }) {
                    Text(stringResource(Res.string.p5c_cancel))
                }
            }
        )
    }
    if (statusDetails && status != null) {
        AlertDialog(
            onDismissRequest = { statusDetails = false },
            title = { Text(stringResource(Res.string.measurement_status)) },
            text = { Text(status, Modifier.verticalScroll(rememberScrollState()).testTag("measurement-edit-status-details")) },
            confirmButton = { TextButton(onClick = { statusDetails = false }) { Text(stringResource(Res.string.oc_close)) } },
            dismissButton = {
                FlowRow {
                    if (state.uncertain) TextButton(onClick = { statusDetails = false; save(exit = state.exitRequested) }) {
                        Text(stringResource(Res.string.measurement_retry_same_save))
                    }
                    if (state.uncertain || state.conflict) TextButton(onClick = { statusDetails = false; reloadConfirm = true }) {
                        Text(stringResource(Res.string.measurement_reload_record))
                    }
                }
            }
        )
    }

    pendingQuoteExit?.let { proceed ->
        AlertDialog(
            onDismissRequest = { pendingQuoteExit = null },
            title = { Text(stringResource(Res.string.p5d_discard_title)) },
            dismissButton = {
                TextButton(onClick = {
                    pendingQuoteExit = null
                    proceed()
                    // Keep the quote until this route actually leaves, including when measurement exit is cancelled.
                }) { Text(stringResource(Res.string.p5d_discard), color = MaterialTheme.colorScheme.error) }
            },
            confirmButton = {
                TextButton(onClick = { pendingQuoteExit = null }) { Text(stringResource(Res.string.p5d_cancel)) }
            }
        )
    }

    if (state.exitRequested) AlertDialog(onDismissRequest = { if (ownsEditor()) model.continueEditing() },
        title = { Text(stringResource(Res.string.p5b_exit_title), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(state.problem?.displayText() ?: stringResource(if (canSave) Res.string.p5b_exit_question
                    else Res.string.p5b_exit_blocked), style = MaterialTheme.typography.bodyMedium)
                if (!canSave && saveBlockedReason != null)
                    Text(saveBlockedReason, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = { save(exit = true) }, enabled = canSave,
                modifier = Modifier.testTag("measurement-exit-save")) {
                Text(stringResource(Res.string.p5b_exit_save))
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { if (ownsEditor()) model.discardAndExit() },
                    modifier = Modifier.testTag("measurement-exit-discard"),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text(stringResource(Res.string.p5b_exit_discard))
                }
                TextButton(onClick = { if (ownsEditor()) model.continueEditing() },
                    modifier = Modifier.testTag("measurement-exit-continue")) {
                    Text(stringResource(Res.string.p5b_exit_continue))
                }
            }
        })
    if (reloadConfirm) AlertDialog(onDismissRequest = { reloadConfirm = false }, title = { Text(stringResource(Res.string.measurement_reload_title)) },
        text = { Text(stringResource(Res.string.measurement_reload_body)) },
        confirmButton = {
            TextButton(onClick = {
                if (ownsEditor()) {
                    reloadConfirm = false
                    scope.launch { if (ownsEditor()) model.reload() }
                }
            }) { Text(stringResource(Res.string.work_reload)) }
        },
        dismissButton = { TextButton(onClick = { reloadConfirm = false }) { Text(stringResource(Res.string.price_continue_edit)) } })
}

@Composable
private fun Modifier.measurementSheetDrag(onUp: () -> Unit, onDown: () -> Unit): Modifier {
    val expand by rememberUpdatedState(onUp)
    val close by rememberUpdatedState(onDown)
    return pointerInput(Unit) {
        var travel = 0f
        detectVerticalDragGestures(
            onDragStart = { travel = 0f },
            onDragEnd = {
                if (travel <= -24.dp.toPx()) expand()
                if (travel >= 24.dp.toPx()) close()
            }
        ) { change, delta ->
            change.consume()
            travel += delta
        }
    }
}

@Composable
private fun measurementEditorPadding(contentPadding: PaddingValues, systemTopInset: Dp): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = contentPadding.calculateStartPadding(direction),
        top = maxOf(contentPadding.calculateTopPadding(), systemTopInset),
        end = contentPadding.calculateEndPadding(direction),
        bottom = contentPadding.calculateBottomPadding()
    )
}

/** Reserve only the system-driven visible portion; no separate IME tween. */
@Composable
private fun ImeChromeSlot(fullHeight: Dp, fraction: Float, interactive: Boolean, content: @Composable () -> Unit) {
    if (fraction <= 0f) return
    Box(Modifier.fillMaxWidth().height(fullHeight * fraction).clipToBounds(),
        contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().requiredHeight(fullHeight).alpha(fraction)
            .then(if (interactive) Modifier else Modifier.clearAndSetSemantics {}),
            contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun MeasurementEditorFab(label: String, icon: ImageVector, enabled: Boolean, modifier: Modifier,
    confirmed: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.4f
    val background = when {
        !enabled -> scheme.surfaceVariant
        dark -> scheme.surfaceContainerHigh
        else -> Color.White
    }
    CeilingsFab(
        onClick = onClick, actionLabel = label, profile = CeilingsFabProfile.COMPACT,
        actionModifier = modifier, enabled = enabled,
        containerColor = background, outlineAlpha = ceilingsFloatingOutlineAlpha(dark)
    ) {
        val tint = when {
            confirmed -> scheme.primary
            enabled -> scheme.onSurface
            else -> scheme.onSurface.copy(alpha = 0.38f)
        }
        Icon(icon, contentDescription = null, modifier = Modifier.size(23.dp), tint = tint)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MeasurementIconAction(label: String, icon: ImageVector, enabled: Boolean = true,
    zoomDisc: Boolean = false, modifier: Modifier = Modifier, tint: Color = Color.Unspecified, onClick: () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState()
    ) {
        val scheme = MaterialTheme.colorScheme
        IconButton(onClick = onClick, enabled = enabled,
            modifier = modifier.size(48.dp).semantics { contentDescription = label }
                .then(if (zoomDisc) Modifier.testTag("measurement-edit-zoom-target") else Modifier),
            colors = IconButtonDefaults.iconButtonColors(contentColor = if (tint == Color.Unspecified) scheme.onSurface else tint,
                disabledContentColor = scheme.onSurface.copy(alpha = 0.38f))) {
            if (zoomDisc) Box(
                Modifier.size(36.dp).background(scheme.surface.copy(alpha = 0.90f), CircleShape)
                    .testTag("measurement-edit-zoom-disc"),
                contentAlignment = Alignment.Center
            ) { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) }
            else Icon(icon, contentDescription = null)
        }
    }
}

@Composable
private fun MeasurementDisclosure(
    label: String,
    expanded: Boolean,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val disclosureState = stringResource(if (expanded) Res.string.p8a_expanded else Res.string.p8a_collapsed)
    TextButton(onClick, modifier.heightIn(min = 48.dp).semantics {
        stateDescription = disclosureState
    }, enabled = enabled) {
        Text(label)
        Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = null, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun MeasurementSelectedFields(
    model: MeasurementEditModel,
    draft: MeasurementCreateDraft,
    selected: Int?,
    validation: MeasurementCreateValidation,
    enabled: Boolean,
    selectSideFromField: (Int) -> Unit,
    followingField: FocusRequester?,
    showDialogs: Boolean,
    ownsEditor: () -> Boolean,
    firstField: FocusRequester,
    onFieldFocused: () -> Unit,
) {
    val errors = validation.contourIssues.filter { it.code != MeasurementContourIssueCode.MISSING }
        .flatMap { it.fields }.toSet()
    fun fieldError(key: String) = if (key in errors) key else null
    var showRelation by rememberSaveable { mutableStateOf(false) }
    var topology by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val density = LocalDensity.current
    val inputFocus: (Boolean) -> Unit = { focused ->
        if (ownsEditor()) {
            if (focused) { onFieldFocused(); model.commitInput(); model.beginInput() } else model.commitInput()
        }
    }
    selected?.let { side ->
        val label = validation.geometry?.let { measurementDrawingContour(MeasurementGeometryView.Captured(it)) }
            ?.namedSideLabels?.getOrNull(side)
        val dependent = draft.shape == "l_shaped" && measurementWallParameter(draft.shape, side) == null
        if (label != null || dependent) Row(verticalAlignment = Alignment.CenterVertically) {
            label?.let {
                Text(drawingLengthLabel(it, LocalRegionalFormat.current, stringResource(Res.string.unit_meter)),
                    style = MaterialTheme.typography.titleSmall)
            }
            if (dependent) MeasurementIconAction(stringResource(Res.string.measurement_side_formula), Icons.Default.Info, enabled = showDialogs) { if (ownsEditor()) showRelation = true }
        }
        if (dependent) {
            if (showDialogs && showRelation) AlertDialog(onDismissRequest = { showRelation = false },
                title = { Text(stringResource(Res.string.measurement_dependent_sides)) },
                text = { Text(measurementWallRelationResource(side)?.let { stringResource(it) }.orEmpty()) },
                confirmButton = { TextButton(onClick = { showRelation = false }) { Text(stringResource(Res.string.oc_close)) } })
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth < 240.dp || density.fontScale >= 1.45f) 1 else 2
        when (val outline = draft.outline) {
            is MeasurementOutlineDraft.Captured -> Column {
                Text(stringResource(Res.string.measurement_vertices_only), style = MaterialTheme.typography.bodySmall)
                TextButton(enabled = enabled, onClick = { if (ownsEditor()) model.accept(MeasurementCreateIntent.ReplaceCapturedWithSides) }) {
                    Text(stringResource(Res.string.measurement_enter_measured_sides))
                }
            }
            is MeasurementOutlineDraft.Template -> {
                val keys = CeilingShapeTemplates.template(outline.shape)!!.parameterKeys
                val requesters = remember(keys, firstField) { List(keys.size) { if (it == 0) firstField else FocusRequester() } }
                MeasurementDimensionRows(keys.size, columns) { index, cell ->
                    val key = keys[index]
                    val wall = measurementTemplateWallLabel(outline.shape, key)
                    MeasurementLengthField(outline.fields.getValue(key), stringResource(Res.string.p5c_wall_metres, wall), fieldError(key), enabled,
                        modifier = cell.focusRequester(requesters[index]),
                        onNext = (requesters.getOrNull(index + 1) ?: followingField)?.let { next -> { if (ownsEditor()) next.requestFocus() } },
                        selected = selected != null && key in measurementWallParameters(draft.shape, selected),
                        onFocus = { focused ->
                            inputFocus(focused)
                            if (focused) selectSideFromField(selected?.takeIf { key in measurementWallParameters(draft.shape, it) }
                                ?: measurementParameterWall(draft.shape, key))
                        }, onChange = { if (ownsEditor()) model.accept(MeasurementCreateIntent.Dimension(key, it), grouped = true) })
                }
            }
            is MeasurementOutlineDraft.Orthogonal -> {
                val labels = measurementSideLabels(outline.sides.size)
                val ids = outline.sides.map { it.inputId }
                val requesters = remember(ids, firstField) { List(ids.size) { if (it == 0) firstField else FocusRequester() } }
                MeasurementDimensionRows(outline.sides.size, columns) { i, cell ->
                    val side = outline.sides[i]
                    key(side.inputId) {
                        MeasurementLengthField(side.length, stringResource(Res.string.p5c_wall_metres, labels[i]), fieldError(side.inputId), enabled,
                                modifier = cell.focusRequester(requesters[i]),
                            onNext = (requesters.getOrNull(i + 1) ?: followingField)?.let { next -> { if (ownsEditor()) next.requestFocus() } },
                            selected = selected == i, onFocus = { focused ->
                                inputFocus(focused)
                                if (focused) selectSideFromField(i)
                            },
                            onChange = { if (ownsEditor()) model.accept(MeasurementCreateIntent.SideLength(i, it), grouped = true) })
                    }
                }
            }
        }
    }
    val outline = draft.outline as? MeasurementOutlineDraft.Orthogonal
    if (outline != null) {
        MeasurementDisclosure(stringResource(Res.string.measurement_advanced), topology, enabled = showDialogs) { if (ownsEditor()) topology = !topology }
        if (topology) {
            val labels = measurementSideLabels(outline.sides.size)
            outline.sides.forEachIndexed { i, side ->
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(labels[i], style = MaterialTheme.typography.titleSmall)
                    OrthogonalTurn.entries.forEach { turn ->
                        FilterChip(side.turn == turn, onClick = {
                            if (ownsEditor()) {
                                focus.clearFocus()
                                model.accept(MeasurementCreateIntent.SideTurn(i, turn))
                            }
                        }, enabled = enabled, label = { Text(if (turn == OrthogonalTurn.LEFT) "↶ 90°" else "↷ 90°") })
                    }
                    TextButton(onClick = {
                        if (ownsEditor()) {
                            focus.clearFocus()
                            model.accept(MeasurementCreateIntent.RemoveSide(i))
                        }
                    }, enabled = enabled && outline.sides.size > 4) { Text(stringResource(Res.string.measurement_delete_side, labels[i])) }
                }
            }
            TextButton(onClick = {
                if (ownsEditor()) {
                    focus.clearFocus()
                    model.accept(MeasurementCreateIntent.AddSide)
                }
            }, enabled = enabled && outline.sides.size < CeilingPolygonCalculator.MAX_VERTICES) { Text(stringResource(Res.string.quick_add_wall)) }
        }
    }
}

@Composable
private fun MeasurementDimensionRows(count: Int, columns: Int, field: @Composable (Int, Modifier) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (start in 0 until count step columns) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (index in start until start + columns) {
                    val cell = Modifier.weight(1f)
                    if (index < count) field(index, cell) else Spacer(cell)
                }
            }
        }
    }
}

@Composable
private fun MeasurementGeometrySummary(
    geometry: FrozenPolygonGeometry?,
    cents: Long?,
    incomplete: Boolean,
    historical: Boolean,
    currency: String,
) {
    val region = LocalRegionalFormat.current
    val area = geometry?.let { region.decimal(formatMeasurementAreaCompact(it.areaSquareMeters)) }.orEmpty()
    val perimeter = geometry?.let { region.decimal(formatMeasurementLengthCompact(it.perimeterMeters)) }.orEmpty()
    val areaValue = if (geometry == null) stringResource(Res.string.p5b_live_area_unavailable)
        else stringResource(Res.string.p5b_live_area_value, area)
    val perimeterValue = if (geometry == null) stringResource(Res.string.p5b_live_perimeter_unavailable)
        else stringResource(Res.string.p5b_live_perimeter_value, perimeter)
    val color = if (geometry == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth().offset(y = (-7).dp).padding(horizontal = 12.dp, vertical = 1.dp)
            .testTag("measurement-live-geometry"),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MeasurementGeometryMetric(Icons.Default.CropSquare, areaValue, stringResource(
            if (geometry == null) Res.string.p5b_live_area_invalid_label else Res.string.p5b_live_area_label, areaValue),
            color, "measurement-live-area")
        MeasurementGeometryMetric(Icons.Default.Straighten, perimeterValue, stringResource(
            if (geometry == null) Res.string.p5b_live_perimeter_invalid_label else Res.string.p5b_live_perimeter_label, perimeterValue),
            color, "measurement-live-perimeter")
        val value = cents?.let { com.andreyceilings.shared.money.displayMoney(it, currency) } ?: stringResource(Res.string.p5d_unknown)
        val costLabel = when {
            historical -> stringResource(Res.string.p5d_frozen_total, value)
            cents == null -> stringResource(Res.string.p5d_amount_unavailable)
            else -> stringResource(Res.string.p5d_confirmed_amount, value)
        }
        val description = if (incomplete && cents != null)
            "$costLabel. ${stringResource(Res.string.p5d_amount_incomplete)}" else costLabel
        MeasurementGeometryMetric(if (historical) Icons.Default.History else Icons.Default.Payments,
            if (incomplete && cents != null) "$value*" else value, description,
            if (cents == null || incomplete) MaterialTheme.colorScheme.onSurfaceVariant else color, "measurement-live-amount")

    }
}

@Composable
private fun RowScope.MeasurementGeometryMetric(
    icon: ImageVector, value: String, label: String, color: Color, tag: String
) {
    Row(
        Modifier.weight(1f, fill = false).testTag(tag).clearAndSetSemantics {
            contentDescription = label
            liveRegion = LiveRegionMode.Polite
        },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = color)
        Text(value, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}
