package com.andreyceilings.shared.calculator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.calculation.CeilingPolygonCalculator
import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.calculation.OrthogonalTurn
import com.andreyceilings.shared.input.DecimalInputField
import com.andreyceilings.shared.livepricing.ActiveCatalogItem
import com.andreyceilings.shared.livepricing.BusinessRole
import com.andreyceilings.shared.livepricing.QuoteDiscountMode
import com.andreyceilings.shared.livepricing.fractionalBillableQuantity
import com.andreyceilings.shared.livepricing.capturedPricingQuantity
import com.andreyceilings.shared.estimate.FrozenPolygonGeometry
import com.andreyceilings.shared.theme.CeilingsEdge
import com.andreyceilings.shared.theme.CeilingsEdgeGradient
import com.andreyceilings.shared.measurement.*
import com.andreyceilings.shared.money.*
import com.andreyceilings.shared.prices.normalizedNameKey
import com.andreyceilings.shared.resources.*
import com.andreyceilings.shared.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private enum class QuickAction { SHARE, COPY, PDF }
private const val ADD_EXTRA = -1
private val QuickCreateFabBottom = 142.dp

/** Scroll-driven handoff to the actual total row, measured in root coordinates. */
internal fun quickTotalDockProgress(anchorTop: Float?, visibleBottom: Float, rowHeight: Float): Float =
    if (anchorTop == null || rowHeight <= 0f || visibleBottom <= 0f) 0f
    else ((visibleBottom - anchorTop) / rowHeight).coerceIn(0f, 1f)

@Composable
fun QuickCalculatorScreen(
    store: QuickCalculatorStore?,
    precision: MeasurementPrecision,
    padding: PaddingValues,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    backHandler: @Composable (Boolean, () -> Unit) -> Unit = { _, _ -> },
    shareText: (String) -> Boolean = { false },
    copyText: (String) -> Boolean = { false },
    headerVisibleFraction: Float = 0f,
    onResetScroll: () -> Unit = {},
) {
    if (store == null) {
        Text(stringResource(Res.string.p5b_catalog_unavailable), Modifier.padding(padding))
        return
    }
    val draft = key(store) { store.draft.collectAsState().value }
    val catalogState = key(store) {
        val flow = remember { store.observeCatalog() }
        flow.collectAsState(QuickCatalogState.Loading).value
    }
    val catalog = (catalogState as? QuickCatalogState.Ready)?.catalog
    // Never use a previous result for export or monetary display during recalculation.
    val result = if (catalogState == QuickCatalogState.Loading) null else key(store, draft, precision, catalog) {
        val calculated by produceState<QuickResult?>(null) {
            value = withContext(Dispatchers.Default) { calculateQuick(draft, precision, catalog?.prices) }
        }
        calculated
    }
    val complete = result?.complete
    // Geometry is still current when only a price, quantity or discount changes.
    // Key by the actual geometry inputs so we never retain an outdated outline.
    var currentContour by remember(store, draft.outline, precision) {
        mutableStateOf<MeasurementCreateValidation?>(null)
    }
    var previouslyComplete by remember(store) { mutableStateOf(false) }
    SideEffect {
        if (result != null) {
            currentContour = result.contour
            previouslyComplete = complete != null
        }
    }
    var picker by remember(store) { mutableStateOf<Int?>(null) }
    var removing by remember(store) { mutableStateOf<Int?>(null) }
    var reset by remember(store) { mutableStateOf(false) }
    var details by remember(store) { mutableStateOf(false) }
    var menuOpen by remember(store) { mutableStateOf(false) }
    var exporting by remember(store) { mutableStateOf(false) }
    var pdf by remember(store) { mutableStateOf<QuickPdfSnapshot?>(null) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val notices = remember { SnackbarHostState() }
    val changed = stringResource(Res.string.quick_export_changed)
    val copied = stringResource(Res.string.quick_copied)
    val failed = stringResource(Res.string.quick_share_failed)
    val preferencesState = LocalQuickCalculatorPreferences.current
    val prefs = (preferencesState as? QuickCalculatorPreferencesState.Ready)?.value
    val textLabels = quickTextLabels()
    val moneyFormat = LocalEstimateMoneyFormat.current
    val currentPrecision by rememberUpdatedState(precision)
    val currentPrefs by rememberUpdatedState(prefs)
    val currentMoneyFormat by rememberUpdatedState(moneyFormat)
    val currentStore by rememberUpdatedState(store)
    val exportReady = complete != null && prefs != null
    // Preserve an already-present FAB during calculation, but disable every action.
    val fabVisible = prefs != null && (complete != null ||
        result == null && previouslyComplete && catalogState != QuickCatalogState.Unavailable)
    val hasMenu = menuOpen && exportReady && !exporting
    LaunchedEffect(exportReady) { if (!exportReady) menuOpen = false }
    backHandler(hasMenu) { menuOpen = false }

    fun action(action: QuickAction) {
        val snapshot = complete ?: return
        val input = draft
        val prices = catalog?.prices ?: return
        val exportPrefs = prefs ?: return
        if (exporting || store.isRetired) return
        menuOpen = false
        exporting = true
        scope.launch {
            try {
                val preparedPdf = if (action == QuickAction.PDF)
                    store.preparePdf(snapshot, prices, exportPrefs, moneyFormat) else null
                val fresh = if (action == QuickAction.PDF) preparedPdf != null
                    else store.canExportText(prices, exportPrefs, moneyFormat)
                if (!fresh || store.isRetired || currentStore !== store || store.draft.value != input ||
                    precision != currentPrecision || exportPrefs != currentPrefs || moneyFormat != currentMoneyFormat) {
                    notices.showSnackbar(changed)
                    return@launch
                }
                when (action) {
                    QuickAction.PDF -> pdf = preparedPdf
                    QuickAction.COPY, QuickAction.SHARE -> {
                        val text = formatQuickText(snapshot, exportPrefs.detailedText, moneyFormat, textLabels)
                        if (action == QuickAction.COPY) {
                            if (copyText(text)) notices.showSnackbar(copied) else notices.showSnackbar(failed)
                        } else if (!shareText(text)) notices.showSnackbar(failed)
                    }
                }
            } finally {
                exporting = false
            }
        }
    }

    val ime = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val navPadding = padding.calculateBottomPadding()
    // Match Objects and Calendar create FAB geometry rather than the navigation padding.
    val bottom = maxOf(ime + 8.dp, QuickCreateFabBottom)
    val keyboardSpace = (ime + 8.dp - navPadding).coerceAtLeast(0.dp)
    val bottomReserve = (bottom + CeilingsFabProfile.CREATE.drawSize + 8.dp -
        navPadding - keyboardSpace).coerceAtLeast(0.dp)
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    val safeStart = safe.calculateStartPadding(direction)
    val safeEnd = safe.calculateEndPadding(direction)
    val safeTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    var headerRowHeight by remember(store) { mutableStateOf(56.dp) }
    var totalAnchorTop by remember(store) { mutableStateOf<Float?>(null) }
    var totalAnchorHeight by remember(store) { mutableFloatStateOf(0f) }
    var viewportBottom by remember(store) { mutableFloatStateOf(0f) }
    val dockProgress by remember(store) {
        derivedStateOf { quickTotalDockProgress(totalAnchorTop, viewportBottom, totalAnchorHeight) }
    }
    val geometry = (result?.contour ?: currentContour)?.geometry
    val contentPadding = PaddingValues(
        start = 16.dp + safe.calculateStartPadding(direction),
        end = 16.dp + safeEnd,
        top = padding.calculateTopPadding(),
        bottom = navPadding,
    )
    CeilingsScreenScaffold(
        modifier = modifier,
        contentPadding = contentPadding,
        windowInsets = WindowInsets(0, 0, 0, 0),
        topGradient = {},
        bottomGradient = false,
        overlay = { insets ->
            val pinnedTop = safeTop + 8.dp + 56.dp * headerVisibleFraction.coerceIn(0f, 1f)
            val rowTop = maxOf(insets.calculateTopPadding() - with(density) { scroll.value.toDp() }, pinnedTop)
            val scrolled = scroll.value > 0 || headerVisibleFraction < 0.99f
            val dock = if (scroll.value == 0) 0f else dockProgress
            Box(Modifier.fillMaxWidth().offset(y = rowTop)) {
                if (scrolled) CeilingsEdgeGradient(CeilingsEdge.TOP,
                    Modifier.fillMaxWidth().height(headerRowHeight + 24.dp))
                CeilingsPinnedContent(interceptInput = scrolled && dock < 1f && geometry != null) {
                    QuickLiveHeader(complete, geometry, 1f - dock, scrolled, darkTheme,
                        modifier = Modifier.fillMaxWidth()
                            .onSizeChanged { headerRowHeight = with(density) { it.height.toDp() } }
                            .padding(start = 16.dp + safeStart, end = 6.dp + safeEnd),
                        onReset = { reset = true })
                }
            }
            if (hasMenu) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { menuOpen = false } })
            SnackbarHost(notices, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom + 76.dp))
            BoxWithConstraints(Modifier.fillMaxSize()) {
                QuickShareFab(fabVisible, hasMenu, exportReady && !exporting, darkTheme,
                    availableMenuHeight = (maxHeight - insets.calculateTopPadding() - bottom - 76.dp).coerceAtLeast(0.dp),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 6.dp + safeEnd, bottom = bottom),
                    onToggle = {
                        if (!hasMenu) {
                            focus.clearFocus()
                            keyboard?.hide()
                        }
                        menuOpen = !hasMenu
                    },
                    onAction = ::action)
            }
        },
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(bottom = keyboardSpace).onGloballyPositioned { coordinates ->
            viewportBottom = coordinates.positionInRoot().y + coordinates.size.height -
                with(density) { navPadding.toPx() }
        }) {
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(insets).padding(bottom = bottomReserve),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // The one live header is drawn in the overlay; reserve its original row.
            Spacer(Modifier.height(headerRowHeight))
            QuickOutline(draft.outline, precision, result?.contour ?: currentContour, prefs?.screenDrawing == true) { intent ->
                store.edit { it.copy(outline = it.outline.reduce(intent)) }
            }
            Text(stringResource(Res.string.quick_materials), style = MaterialTheme.typography.titleMedium)
            if (catalogState == QuickCatalogState.Unavailable)
                Text(stringResource(Res.string.p5b_catalog_unavailable), color = MaterialTheme.colorScheme.error)

            val inputs = listOf(draft.canvas, draft.profile) + draft.extras
            inputs.take(2).forEachIndexed { index, selection ->
                QuickItemEditor(selection, result?.rows?.getOrNull(index)?.takeIf { catalog != null },
                    stringResource(if (index == 0) Res.string.quick_canvas else Res.string.quick_profile),
                    canChoose = catalog != null, geometry = geometry,
                    emptyUnit = stringResource(if (index == 0) Res.string.p8b_square_meter else Res.string.quick_linear_meter),
                    onChoose = { picker = index },
                    onQuantity = { quantity -> store.edit { it.changeLine(index) { line -> line.copy(quantity = quantity) } } },
                    onAcknowledgePrice = { item -> store.edit { it.changeLine(index) { line -> line.acknowledgePrice(item) } } })
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.quick_extras), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                FilledTonalIconButton(enabled = catalog != null, onClick = { picker = ADD_EXTRA }) {
                    Icon(Icons.Default.Add, stringResource(Res.string.quick_add))
                }
            }
            draft.extras.forEachIndexed { index, selection ->
                key(selection.selected.uuid) {
                    val row = index + 2
                    QuickItemEditor(selection, result?.rows?.getOrNull(row)?.takeIf { catalog != null }, null, catalog != null,
                        geometry = geometry, onChoose = { picker = row },
                        onQuantity = { quantity -> store.edit { it.changeLine(row) { line -> line.copy(quantity = quantity) } } },
                        onAcknowledgePrice = { item -> store.edit { it.changeLine(row) { line -> line.acknowledgePrice(item) } } },
                        onRemove = { removing = index })
                }
            }

            Text(stringResource(Res.string.quick_result), style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                val currency = catalog?.prices?.currency ?: LocalBaseEstimateCurrency.current
                val currencyLabel = if (moneyFormat.useCode) currency else EstimateCurrency.symbol(currency)
                val label = stringResource(Res.string.p5d_discount)
                Spacer(Modifier.weight(1f))
                DecimalInputField(draft.discount, { value -> store.edit { it.copy(discount = value) } },
                    label, modifier = Modifier.width(96.dp), compact = true, dense = true,
                    isError = result?.discountInvalid == true)
                QuoteDiscountModeButton(draft.discountMode, enabled = true, fixedLabel = currencyLabel) { mode ->
                    store.edit { it.copy(discountMode = mode, discount = "") }
                }
            }
            if (result?.discountInvalid == true) WorkspaceFieldError(stringResource(Res.string.p5d_discount_invalid))
            QuickTotals(result, inputs, catalog?.prices?.currency, details,
                totalAlpha = if (scroll.value == 0 && scroll.maxValue > 0) 0f else dockProgress,
                totalAnchor = Modifier.onGloballyPositioned { coordinates ->
                    totalAnchorTop = coordinates.positionInRoot().y
                    totalAnchorHeight = coordinates.size.height.toFloat()
                },
                toggle = { details = !details })
            if (complete != null && prefs == null) {
                val label = if (preferencesState == QuickCalculatorPreferencesState.Unavailable)
                    Res.string.quick_export_settings_unavailable else Res.string.quick_export_settings_loading
                Text(stringResource(label), style = MaterialTheme.typography.bodySmall,
                    color = if (preferencesState == QuickCalculatorPreferencesState.Unavailable)
                        MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        }
    }

    picker?.let { index ->
        QuickCatalogPicker(catalog, draft, index, onDismiss = { picker = null }) { selected ->
            store.edit { current ->
                val selections = listOf(current.canvas, current.profile) + current.extras
                if (selections.withIndex().any { it.index != index && it.value?.selected?.uuid == selected.uuid }) current
                else if (index == ADD_EXTRA) current.copy(extras = current.extras + QuickLineInput(selected))
                else {
                    val previous = selections.getOrNull(index)
                    val replacement = QuickLineInput(selected, previous?.quantity?.takeIf { previous.selected.unit == selected.unit })
                    when (index) {
                        0 -> current.copy(canvas = replacement)
                        1 -> current.copy(profile = replacement)
                        else -> current.changeLine(index) { replacement }
                    }
                }
            }
            picker = null
        }
    }
    removing?.let { index ->
        val item = draft.extras.getOrNull(index)
        if (item != null) QuickConfirm(stringResource(Res.string.p5b_delete_work),
            stringResource(Res.string.quick_remove_message, item.selected.title),
            stringResource(Res.string.p5b_delete), onDismiss = { removing = null }) {
            store.edit { current -> current.copy(extras = current.extras.filterIndexed { i, _ -> i != index }) }
            removing = null
        }
    }
    if (reset) QuickConfirm(stringResource(Res.string.quick_reset), stringResource(Res.string.quick_reset_message),
        stringResource(Res.string.quick_reset), onDismiss = { reset = false }) {
        store.edit { QuickDraft() }
        scope.launch {
            scroll.scrollTo(0)
            onResetScroll()
        }
        reset = false
        details = false
        previouslyComplete = false
        menuOpen = false
    }
    pdf?.let { snapshot ->
        QuickPdfPreview(snapshot, onDismiss = { pdf = null })
    }
}

@Composable
private fun QuickLiveHeader(
    complete: QuickCalculation?,
    geometry: FrozenPolygonGeometry?,
    alpha: Float,
    scrolled: Boolean,
    darkTheme: Boolean,
    modifier: Modifier,
    onReset: () -> Unit,
) {
    val money = LocalEstimateMoneyFormat.current
    val resetLabel = stringResource(Res.string.quick_reset)
    Row(modifier.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.weight(1f)) {
            if (complete != null && alpha > 0f) Text(money.format(complete.amounts.finalCents, complete.currency),
                Modifier.alpha(alpha), style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (geometry != null && alpha > 0f) Column(Modifier.alpha(alpha), horizontalAlignment = Alignment.End) {
            Text(stringResource(Res.string.quick_area_value, formatMeasurementArea(geometry.areaSquareMeters)),
                style = MaterialTheme.typography.bodySmall)
            Text(stringResource(Res.string.quick_perimeter_value, formatMeasurementLength(geometry.perimeterMeters)),
                style = MaterialTheme.typography.bodySmall)
        }
        if (scrolled) {
            CeilingsFab(onClick = onReset, actionLabel = resetLabel, profile = CeilingsFabProfile.COMPACT,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                outlineAlpha = ceilingsFloatingOutlineAlpha(darkTheme)) {
                Icon(Icons.Default.CleaningServices, null, tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(23.dp))
            }
        } else IconButton(onClick = onReset, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Default.CleaningServices, resetLabel, modifier = Modifier.size(25.dp))
        }
    }
}

private fun QuickDraft.changeLine(index: Int, change: (QuickLineInput) -> QuickLineInput): QuickDraft = when (index) {
    0 -> copy(canvas = canvas?.let(change))
    1 -> copy(profile = profile?.let(change))
    else -> copy(extras = extras.mapIndexed { i, row -> if (i == index - 2) change(row) else row })
}

@Composable
private fun QuickOutline(
    outline: MeasurementOutlineDraft,
    precision: MeasurementPrecision,
    validation: MeasurementCreateValidation?,
    drawing: Boolean,
    onIntent: (MeasurementCreateIntent) -> Unit,
) {
    val shape = if (outline is MeasurementOutlineDraft.Template) outline.shape else "polygon"
    var pendingShape by remember { mutableStateOf<String?>(null) }
    MeasurementShapePicker(shape, true) {
        if (it != shape && outline.hasEnteredDimensions()) pendingShape = it
        else onIntent(MeasurementCreateIntent.Shape(it))
    }
    when (outline) {
        is MeasurementOutlineDraft.Template -> {
            outline.fields.entries.toList().chunked(2).forEach { fields ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fields.forEach { (dimension, value) ->
                        key(dimension) {
                            MeasurementLengthField(value, quickDimensionLabel(shape, dimension),
                                if (value.isNotEmpty() && validation?.contourIssues?.any { dimension in it.fields } == true)
                                    stringResource(Res.string.quick_geometry_invalid) else null, true,
                                modifier = Modifier.weight(1f),
                                onChange = { onIntent(MeasurementCreateIntent.Dimension(dimension, it)) })
                        }
                    }
                    if (fields.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        is MeasurementOutlineDraft.Orthogonal -> {
            val names = measurementSideLabels(outline.sides.size)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // Keep two columns on normal phones; allow enlarged text / very narrow windows to fit.
                val columns = if (maxWidth < 280.dp || LocalDensity.current.fontScale > 1.4f) 1 else 2
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    outline.sides.withIndex().toList().chunked(columns).forEach { group ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            group.forEach { (index, side) ->
                                key(side.inputId) {
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            MeasurementLengthField(side.length, stringResource(Res.string.quick_wall, names[index]),
                                                if (side.length.isNotEmpty() && validation?.contourIssues?.any { side.inputId in it.fields } == true)
                                                    stringResource(Res.string.quick_geometry_invalid) else null, true,
                                                modifier = Modifier.weight(1f),
                                                onChange = { onIntent(MeasurementCreateIntent.SideLength(index, it)) })
                                            val left = side.turn == OrthogonalTurn.LEFT
                                            IconButton(onClick = {
                                                onIntent(MeasurementCreateIntent.SideTurn(index,
                                                    if (left) OrthogonalTurn.RIGHT else OrthogonalTurn.LEFT))
                                            }, modifier = Modifier.size(40.dp)) {
                                                Icon(if (left) Icons.Default.TurnLeft else Icons.Default.TurnRight,
                                                    stringResource(if (left) Res.string.quick_turn_left else Res.string.quick_turn_right),
                                                    modifier = Modifier.size(21.dp))
                                            }
                                            if (outline.sides.size > 4) IconButton(onClick = {
                                                onIntent(MeasurementCreateIntent.RemoveSide(index))
                                            }, modifier = Modifier.size(36.dp)) {
                                                Icon(Icons.Default.RemoveCircleOutline, stringResource(Res.string.quick_remove_wall),
                                                    modifier = Modifier.size(19.dp))
                                            }
                                        }
                                    }
                                }
                            }
                            if (group.size < columns) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            if (outline.sides.size < CeilingPolygonCalculator.MAX_VERTICES) TextButton(
                onClick = { onIntent(MeasurementCreateIntent.AddSide) }
            ) { Text(stringResource(Res.string.quick_add_wall)) }
        }
        is MeasurementOutlineDraft.Captured -> Unit
    }
    val geometry = validation?.geometry
    if (geometry != null) {
        if (drawing) MeasurementDrawing(MeasurementGeometryView.Captured(geometry),
            modifier = Modifier.fillMaxWidth(), showSideLegend = false)
    } else if (validation != null && outline.hasEnteredDimensions() &&
        validation.contourIssues.any { it.code != MeasurementContourIssueCode.MISSING }) {
        val message = validation.contourIssues.first { it.code != MeasurementContourIssueCode.MISSING }
            .displayMessage(precision)
        WorkspaceFieldError(message)
    }
    pendingShape?.let { next ->
        QuickConfirm(stringResource(Res.string.p5c_reset_dimensions_title), stringResource(Res.string.quick_reset_dimensions),
            stringResource(Res.string.p5c_reset_dimensions), onDismiss = { pendingShape = null }) {
            onIntent(MeasurementCreateIntent.Shape(next))
            pendingShape = null
        }
    }
}

@Composable
private fun quickDimensionLabel(shape: String, key: String): String {
    if (shape == "rectangle") return stringResource(if (key == "length") Res.string.quick_length else Res.string.quick_width)
    val sides = measurementSideLabels(6)
    return when (key) {
        "A" -> stringResource(Res.string.quick_wall, sides[0])
        "B" -> stringResource(Res.string.quick_total_width, sides[1] + " + " + sides[3])
        "C" -> stringResource(Res.string.quick_wall, sides[4])
        else -> stringResource(Res.string.quick_wall, sides[1])
    }
}

@Composable
private fun QuickItemEditor(
    input: QuickLineInput?,
    result: QuickLineResult?,
    roleLabel: String?,
    canChoose: Boolean,
    geometry: FrozenPolygonGeometry?,
    onChoose: () -> Unit,
    onQuantity: (String?) -> Unit,
    onAcknowledgePrice: (ActiveCatalogItem) -> Unit,
    onRemove: (() -> Unit)? = null,
    emptyUnit: String = "",
) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(Modifier.weight(1f)) {
                    if (roleLabel != null) Text(roleLabel, style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = onChoose, enabled = canChoose,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)) {
                            Text(result?.line?.item?.title ?: input?.selected?.title ?: stringResource(Res.string.quick_choose),
                                Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 3,
                                overflow = TextOverflow.Ellipsis)
                            Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.size(18.dp))
                        }
                        if (onRemove != null) IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.DeleteOutline, stringResource(Res.string.p5b_delete),
                                modifier = Modifier.size(20.dp))
                        }
                    }
                }
                if (input != null || emptyUnit.isNotEmpty()) {
                    val unit = input?.selected?.unit ?: emptyUnit
                    val automaticValue = if (input != null && input.automatic && geometry != null)
                        capturedPricingQuantity(input.selected.quantityMode.workspaceQuantity(), geometry)?.let(::formatElementMilli)
                    else null
                    val quantityLabel = stringResource(Res.string.quick_quantity, unit)
                    Column(horizontalAlignment = Alignment.End) {
                        DecimalInputField(input?.quantity ?: automaticValue.orEmpty(), { onQuantity(it) },
                            unit, modifier = Modifier.width(84.dp).semantics { contentDescription = quantityLabel },
                            enabled = input != null, compact = true, dense = true,
                            isError = result?.problem == QuickLineProblem.INVALID_QUANTITY,
                            allowDecimalSeparator = fractionalBillableQuantity(unit))
                        if (input != null && input.automatic && input.quantity != null) IconButton(
                            onClick = { onQuantity(null) }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.RestartAlt, stringResource(Res.string.quick_auto), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            result?.problem?.let { problem ->
                if (input != null && (problem != QuickLineProblem.GEOMETRY || input.quantity != null))
                    WorkspaceFieldError(stringResource(problem.label()))
            }
            val changedItem = result?.line?.item
            if (result?.priceChanged == true && changedItem != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(Res.string.quick_price_changed), Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    IconButton(onClick = { onAcknowledgePrice(changedItem) }) {
                        Icon(Icons.Default.Close, stringResource(Res.string.quick_acknowledge_price))
                    }
                }
            }
        }
    }
}

private fun QuickLineProblem.label(): StringResource = when (this) {
    QuickLineProblem.MISSING -> Res.string.quick_catalog_missing
    QuickLineProblem.CHANGED -> Res.string.quick_catalog_changed
    QuickLineProblem.INVALID_PRICE -> Res.string.quick_price_invalid
    QuickLineProblem.INVALID_QUANTITY -> Res.string.quick_quantity_invalid
    QuickLineProblem.GEOMETRY -> Res.string.quick_geometry_required
    QuickLineProblem.OVERFLOW -> Res.string.quick_overflow
}

@Composable
private fun QuickTotals(
    result: QuickResult?,
    inputs: List<QuickLineInput?>,
    currency: String?,
    expanded: Boolean,
    totalAlpha: Float,
    totalAnchor: Modifier,
    toggle: () -> Unit,
) {
    val snapshot = result?.complete
    val labels = quickTextLabels()
    val money = LocalEstimateMoneyFormat.current
    fun amount(cents: Long?): String =
        if (cents != null && currency != null && EstimateCurrency.supports(currency)) money.format(cents, currency) else "—"
    val subtotalLabel = if (result != null && snapshot == null) Res.string.quick_partial_label else Res.string.quick_subtotal_label
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            QuickMoneyRow(stringResource(subtotalLabel), amount(result?.knownSubtotalCents))
            QuickMoneyRow(stringResource(Res.string.p5d_discount),
                snapshot?.let { quickDiscountText(it, money, labels.copy(discount = "%1\$s")) } ?: "—")
            HorizontalDivider()
            QuickMoneyRow(stringResource(Res.string.quick_total_label), amount(snapshot?.amounts?.finalCents),
                modifier = totalAnchor, prominent = true, valueAlpha = if (snapshot == null) 1f else totalAlpha)
            val status = when {
                result == null -> stringResource(Res.string.quick_calculating)
                result.overflow -> stringResource(Res.string.quick_overflow)
                snapshot == null -> stringResource(Res.string.quick_incomplete)
                else -> null
            }
            if (status != null) Text(status, style = MaterialTheme.typography.bodySmall,
                color = if (result?.overflow == true) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            TextButton(onClick = toggle, modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)) {
                Text(stringResource(Res.string.quick_details), Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Start)
                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
            }
            if (expanded) inputs.forEachIndexed { index, input ->
                val row = result?.rows?.getOrNull(index)
                val line = row?.line
                val title = line?.item?.title ?: input?.selected?.title ?: stringResource(
                    if (index == 0) Res.string.quick_canvas else Res.string.quick_profile)
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (line != null && currency != null && EstimateCurrency.supports(currency)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatElementMilli(line.quantityMilli) + " " + line.item.unit + " × " +
                            money.format(line.priceCents, currency), Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(money.format(line.totalCents, currency), style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.End)
                    }
                } else {
                    val problem = row?.problem
                    Text(if (problem != null) stringResource(problem.label()) else "—",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (problem != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (expanded) Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun QuickMoneyRow(
    label: String, value: String, modifier: Modifier = Modifier,
    prominent: Boolean = false, valueAlpha: Float = 1f,
) {
    val style = if (prominent) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium
    Row(modifier.fillMaxWidth().heightIn(min = if (prominent) 38.dp else 24.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f), style = style)
        Text(value, Modifier.alpha(valueAlpha).then(if (valueAlpha == 0f) Modifier.clearAndSetSemantics {} else Modifier),
            style = style, textAlign = TextAlign.End,
            fontWeight = if (prominent) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickCatalogPicker(
    catalog: QuickCatalog?,
    draft: QuickDraft,
    index: Int,
    onDismiss: () -> Unit,
    onSelect: (ActiveCatalogItem) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    val role = when (index) {
        0 -> BusinessRole.CANVAS
        1 -> BusinessRole.PRIMARY_PROFILE
        else -> null
    }
    val alreadyAdded = (listOf(draft.canvas, draft.profile) + draft.extras)
        .mapIndexedNotNull { i, line -> line?.selected?.uuid?.takeUnless { i == index } }.toSet()
    val term = normalizedNameKey(search)
    val groups = catalog?.groups.orEmpty()
    val filtered = remember(catalog, role, term, alreadyAdded) {
        catalog?.prices?.items.orEmpty().filter {
            (role == null || it.materialRole() == role) && it.uuid !in alreadyAdded &&
                (normalizedNameKey(it.title).contains(term) || normalizedNameKey(it.code).contains(term))
        }.sortedWith(compareBy({ groups[it.groupUuid].orEmpty() }, { normalizedNameKey(it.title) }))
            .groupBy { it.groupUuid }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            singleLine = true, label = { Text(stringResource(Res.string.p5b_catalog_search)) },
            leadingIcon = { Icon(Icons.Default.Search, null) })
        LazyColumn(contentPadding = PaddingValues(16.dp)) {
            if (filtered.isEmpty()) item {
                Text(stringResource(if (catalog == null) Res.string.p5b_catalog_loading else Res.string.p5b_catalog_empty))
            }
            filtered.forEach { (group, entries) ->
                item(key = group) { Text(groups[group].orEmpty(), style = MaterialTheme.typography.titleSmall) }
                items(entries, key = { it.uuid }) { item ->
                    WorkspaceCatalogRow(item.title,
                        stringResource(Res.string.p5b_catalog_metadata, stringResource(placementLabel(item.placementKind)), item.unit),
                        Modifier) { onSelect(item) }
                }
            }
        }
    }
}

@Composable
private fun QuickShareFab(
    valid: Boolean,
    open: Boolean,
    enabled: Boolean,
    darkTheme: Boolean,
    availableMenuHeight: Dp,
    modifier: Modifier,
    onToggle: () -> Unit,
    onAction: (QuickAction) -> Unit,
) {
    val visibility by animateFloatAsState(if (valid) 1f else 0f, tween(190))
    if (visibility <= 0f && !valid) return
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedVisibility(
            visible = open,
            modifier = Modifier.align(Alignment.End),
            enter = expandVertically(tween(190), expandFrom = Alignment.Bottom) + fadeIn(tween(190)),
            exit = shrinkVertically(tween(190), shrinkTowards = Alignment.Bottom) + fadeOut(tween(190)),
        ) {
            Column(Modifier.heightIn(max = availableMenuHeight).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.End) {
                listOf(
                    Triple(QuickAction.SHARE, Res.string.pdf_share, Icons.Default.Share),
                    Triple(QuickAction.COPY, Res.string.quick_copy, Icons.Default.ContentCopy),
                    Triple(QuickAction.PDF, Res.string.quick_pdf, Icons.Default.PictureAsPdf),
                ).forEach { (action, label, icon) ->
                    val title = stringResource(label)
                    Row(Modifier.padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.small) {
                            Text(title, Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelLarge)
                        }
                        CeilingsFab(onClick = { onAction(action) }, actionLabel = title,
                            profile = CeilingsFabProfile.COMPACT, enabled = open && valid && enabled,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            outlineAlpha = ceilingsFloatingOutlineAlpha(darkTheme)) {
                            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
        CeilingsFab(onClick = onToggle, modifier = Modifier.align(Alignment.End).alpha(visibility),
            actionLabel = stringResource(if (open) Res.string.oc_close else Res.string.quick_share_menu),
            enabled = valid && enabled) {
            Icon(if (open) Icons.Default.Close else Icons.Default.Share, null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun QuickConfirm(title: String, message: String, destructive: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(message) },
        dismissButton = { TextButton(onClick = onConfirm) { Text(destructive, color = MaterialTheme.colorScheme.error) } },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.p5b_cancel_placement)) } })
}
