package com.andreyceilings.shared.calculator

import com.andreyceilings.shared.localization.displayUnitLabel
import com.andreyceilings.shared.adaptive.AdaptiveLayoutPolicy
import com.andreyceilings.shared.adaptive.AdaptivePaneResizeHandle
import com.andreyceilings.shared.adaptive.LocalWorkspaceSpacing
import com.andreyceilings.shared.adaptive.WorkspaceSection
import com.andreyceilings.shared.adaptive.rememberAdaptivePaneSizing
import com.andreyceilings.shared.input.MeasurementInputFocus
import com.andreyceilings.shared.input.imeMotionInsets
import com.andreyceilings.shared.input.imeLerp
import com.andreyceilings.shared.input.LocalMeasurementInputFocus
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andreyceilings.shared.calculation.CeilingPolygonCalculator
import com.andreyceilings.shared.calculation.CeilingShapeTemplates
import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.calculation.OrthogonalTurn
import com.andreyceilings.shared.input.DecimalInputField
import com.andreyceilings.shared.livepricing.ActiveCatalogItem
import com.andreyceilings.shared.livepricing.BusinessRole
import com.andreyceilings.shared.livepricing.QuoteDiscountMode
import com.andreyceilings.shared.livepricing.displayDiscountPercentInput
import com.andreyceilings.shared.livepricing.fractionalBillableQuantity
import com.andreyceilings.shared.livepricing.capturedPricingQuantity
import com.andreyceilings.shared.estimate.FrozenPolygonGeometry
import com.andreyceilings.shared.theme.CeilingsEdge
import com.andreyceilings.shared.theme.CeilingsEdgeGradient
import com.andreyceilings.shared.theme.CeilingsEdgeDefaults
import com.andreyceilings.shared.measurement.*
import com.andreyceilings.shared.money.*
import com.andreyceilings.shared.prices.normalizedNameKey
import com.andreyceilings.shared.resources.*
import com.andreyceilings.shared.ui.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private enum class QuickAction { SHARE, COPY, PDF }
private const val ADD_EXTRA = -1

/** Scroll-driven handoff to the actual total row, measured in root coordinates. */
internal fun quickTotalDockProgress(anchorTop: Float?, visibleBottom: Float, rowHeight: Float): Float =
    if (anchorTop == null || rowHeight <= 0f || visibleBottom <= 0f) 0f
    else ((visibleBottom - anchorTop) / rowHeight).coerceIn(0f, 1f)

internal fun quickQuantityResetVisible(input: QuickLineInput?, materialSlot: Boolean): Boolean =
    materialSlot || input?.supportsAutomaticQuantity(materialSlot = false) == true

/** Do not paint the first FAB until verified, or flash on a temporary refresh. */
internal fun quickShareFabVisible(ready: Boolean, pending: Boolean, previouslyReady: Boolean, unavailable: Boolean): Boolean =
    !unavailable && (ready || pending && previouslyReady)

/** A transient calculation refresh must not restart the empty-title animation. */
internal fun quickHeaderShowsData(complete: Boolean, pending: Boolean, previouslyComplete: Boolean): Boolean =
    complete || pending && previouslyComplete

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
    session: QuickCalculatorSession? = null,
    foreground: Boolean = true,
    ownsEntry: () -> Boolean = { true },
    onPaneWidthChange: ((Int?) -> Unit)? = null,
) {
    if (store == null) {
        Text(stringResource(Res.string.p5b_catalog_unavailable), Modifier.padding(padding))
        return
    }
    // A retained visual entry reads the existing session only; it cannot start
    // another catalog/calculation observer or own a business/UI command.
    val activeSession = session?.takeIf { it.store === store && it.precision == precision }
        ?: (if (foreground) rememberQuickCalculatorSession(store, precision) else null) ?: return
    fun ownsInput() = foreground && ownsEntry() && !store.isRetired
    fun editDraft(change: (QuickDraft) -> QuickDraft) {
        if (ownsInput()) store.edit(change)
    }
    val draft = activeSession.draft.value
    val catalogState = activeSession.catalog.value
    val catalog = (catalogState as? QuickCatalogState.Ready)?.catalog
    // A session result is usable only for these exact inputs, even while the
    // persistent collector is processing an invalidation on another dispatcher.
    val result = activeSession.calculation.value
        ?.takeIf { it.matches(draft, precision, catalogState) }?.result
    val complete = result?.complete
    // Geometry is still current when only a price, quantity or discount changes.
    // Key by the actual geometry inputs so we never retain an outdated outline.
    var currentContour by remember(store, draft.outline, precision) {
        mutableStateOf<MeasurementCreateValidation?>(null)
    }
    var previouslyExportReady by remember(store) { mutableStateOf(false) }
    var previouslyHeaderComplete by remember(store) { mutableStateOf(false) }
    val headerShowsData = quickHeaderShowsData(complete != null, result == null, previouslyHeaderComplete)
    SideEffect {
        if (result != null) {
            currentContour = result.contour
            previouslyHeaderComplete = complete != null
        }
    }
    var picker by remember(store) { mutableStateOf<Int?>(null) }
    var quantityFocus by remember(store) { mutableStateOf<Pair<Int, String>?>(null) }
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
    val changed by rememberUpdatedState(stringResource(Res.string.quick_export_changed))
    val copied by rememberUpdatedState(stringResource(Res.string.quick_copied))
    val failed by rememberUpdatedState(stringResource(Res.string.quick_share_failed))
    val preferencesState = LocalQuickCalculatorPreferences.current
    val prefs = (preferencesState as? QuickCalculatorPreferencesState.Ready)?.value
    val textLabels by rememberUpdatedState(quickTextLabels())
    val unitLabels = complete?.lines.orEmpty().map { it.item.unit }.distinct().associateWith { displayUnitLabel(it) }
    val currentUnitLabels by rememberUpdatedState(unitLabels)
    val savedMoneyFormat = LocalEstimateMoneyFormat.current
    val moneyFormat = regionalMoneyFormat()
    val currentPrecision by rememberUpdatedState(precision)
    val currentPrefs by rememberUpdatedState(prefs)
    val currentMoneyFormat by rememberUpdatedState(moneyFormat)
    val currentStore by rememberUpdatedState(store)
    val exportReady = complete != null && prefs != null
    // The first appearance requires a verified result. A refresh may retain the
    // existing button, but it never enables actions against stale data.
    val exportUnavailable = catalogState == QuickCatalogState.Unavailable ||
        preferencesState == QuickCalculatorPreferencesState.Unavailable
    val exportPending = result == null ||
        (complete != null && preferencesState == QuickCalculatorPreferencesState.Loading)
    val fabVisible = quickShareFabVisible(exportReady, exportPending, previouslyExportReady, exportUnavailable)
    SideEffect {
        if (!exportPending || exportUnavailable) previouslyExportReady = exportReady && !exportUnavailable
    }
    val hasMenu = foreground && menuOpen && exportReady && !exporting
    LaunchedEffect(exportReady) { if (!exportReady) menuOpen = false }
    backHandler(hasMenu) { if (ownsInput()) menuOpen = false }
    LaunchedEffect(foreground) {
        if (!foreground) {
            picker = null
            quantityFocus = null
            removing = null
            reset = false
            menuOpen = false
            pdf = null
        }
    }

    fun action(action: QuickAction) {
        val snapshot = complete ?: return
        val input = draft
        val prices = catalog?.prices ?: return
        val exportPrefs = prefs ?: return
        if (!ownsInput() || exporting) return
        menuOpen = false
        exporting = true
        scope.launch {
            try {
                val preparedPdf = if (action == QuickAction.PDF)
                    store.preparePdf(snapshot, prices, exportPrefs, savedMoneyFormat) else null
                val fresh = if (action == QuickAction.PDF) preparedPdf != null
                    else store.canExportText(prices, exportPrefs, savedMoneyFormat)
                if (!ownsInput()) return@launch
                if (!fresh || store.isRetired || currentStore !== store || store.draft.value != input ||
                    precision != currentPrecision || exportPrefs != currentPrefs || moneyFormat != currentMoneyFormat) {
                    notices.showSnackbar(changed)
                    return@launch
                }
                when (action) {
                    QuickAction.PDF -> pdf = preparedPdf
                    QuickAction.COPY, QuickAction.SHARE -> {
                        val text = formatQuickText(snapshot, exportPrefs.detailedText, moneyFormat, textLabels, currentUnitLabels)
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

    val imeMotion = imeMotionInsets()
    val imeDensity = LocalDensity.current
    val ime = imeMotion.sample(imeDensity)
    val keyboardVisible = ime.engaged
    val hiddenNavPadding = padding.calculateBottomPadding()
    val navPadding = imeLerp(hiddenNavPadding, 0.dp, ime.openFraction)
    val bottom = CeilingsCreateFabBottomInset
    val keyboardSpace = with(imeDensity) { ime.current.toDp() } + 8.dp * ime.openFraction
    val bottomReserve = imeLerp(
        (bottom + CeilingsFabProfile.CREATE.drawSize + 8.dp - hiddenNavPadding).coerceAtLeast(0.dp),
        8.dp, ime.openFraction)
    val inputFocus = remember { MeasurementInputFocus(null) }
    LaunchedEffect(keyboardVisible) { if (keyboardVisible) menuOpen = false }
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    val safeStart = safe.calculateStartPadding(direction)
    val safeEnd = safe.calculateEndPadding(direction)
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    var totalAnchorTop by remember(store) { mutableStateOf<Float?>(null) }
    var totalAnchorHeight by remember(store) { mutableFloatStateOf(0f) }
    var viewportBottom by remember(store) { mutableFloatStateOf(0f) }
    val dockProgress by remember(store) {
        derivedStateOf { quickTotalDockProgress(totalAnchorTop, viewportBottom, totalAnchorHeight) }
    }
    val geometry = (result?.contour ?: currentContour)?.geometry
    val contentPadding = PaddingValues(
        start = 16.dp + safeStart,
        end = 16.dp + safeEnd,
        bottom = navPadding,
    )
    // Same physical-edge gradient and measured header/pinned slots as ObjectsClientsScreen.
    val headerFraction = headerVisibleFraction.coerceIn(0f, 1f)
    // Match the object detail action: compact 56dp draw/touch area at safe top + 8dp
    // when docked. Keep the existing 16dp spacing while the app header is visible.
    val headerSpace = (padding.calculateTopPadding() - 72.dp).coerceAtLeast(0.dp) +
        8.dp + 64.dp * headerFraction
    val systemTopInset = (padding.calculateTopPadding() - 72.dp).coerceAtLeast(0.dp)
    val scrolled = scroll.value > 0 || headerFraction < 0.99f
    val pinnedControlsProgress by animateFloatAsState(
        targetValue = maxOf(1f - headerFraction, if (scrolled) 1f else 0f),
        animationSpec = tween(180),
    )
    val atRestFadeHeight = systemTopInset + (56.dp + CeilingsEdgeDefaults.FadeHeight) * headerFraction
    val dock = if (scroll.value == 0) 0f else dockProgress
    val inputs = listOf(draft.canvas, draft.profile) + draft.extras
    val resultScroll = rememberScrollState()
    val resultExtras: @Composable () -> Unit = {
        if (complete != null && prefs == null) {
            val label = if (preferencesState == QuickCalculatorPreferencesState.Unavailable)
                Res.string.quick_export_settings_unavailable else Res.string.quick_export_settings_loading
            Text(stringResource(label), style = MaterialTheme.typography.bodySmall,
                color = if (preferencesState == QuickCalculatorPreferencesState.Unavailable)
                    MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Drawing is presentation only and follows the financial summary.
        if (prefs?.screenDrawing == true && geometry != null) {
            MeasurementDrawing(MeasurementGeometryView.Captured(geometry),
                modifier = Modifier.fillMaxWidth(), showSideLegend = false, workspaceOrientation = true)
        }
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
    val sizing = rememberAdaptivePaneSizing(
        WorkspaceSection.CALCULATOR,
        (maxWidth - contentPadding.calculateStartPadding(direction) - contentPadding.calculateEndPadding(direction))
            .value.toInt(),
        allowed = onPaneWidthChange != null,
    )
    val paneWidth = sizing.widthDp
    val split = paneWidth != null
    val gap = LocalWorkspaceSpacing.current.gapDp.dp
    LaunchedEffect(split) {
        if (split) {
            totalAnchorTop = null
            totalAnchorHeight = 0f
        }
    }
    CeilingsScreenScaffold(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        windowInsets = WindowInsets(0, 0, 0, 0),
        topGradient = { measuredHeight ->
            CeilingsEdgeGradient(CeilingsEdge.TOP,
                Modifier.fillMaxWidth().height(atRestFadeHeight +
                    (measuredHeight - atRestFadeHeight) * pinnedControlsProgress),
                color = lerp(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.surface,
                    pinnedControlsProgress))
        },
        bottomGradient = false,
        header = { Spacer(Modifier.height(headerSpace)) },
        pinned = {
            QuickLiveHeader(complete, geometry, headerShowsData, if (split) 0f else 1f - dock, scrolled, darkTheme,
                showTotal = !split,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp + safeStart, end = 6.dp + safeEnd),
                onReset = { if (ownsInput()) reset = true })
        },
        overlay = { insets ->
            if (hasMenu) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { menuOpen = false } })
            SnackbarHost(notices, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom + 76.dp))
            BoxWithConstraints(Modifier.fillMaxSize()) {
                QuickShareFab(fabVisible && !keyboardVisible, hasMenu && !keyboardVisible, exportReady && !exporting && !keyboardVisible, darkTheme,
                    availableMenuHeight = (maxHeight - insets.calculateTopPadding() - bottom - 76.dp).coerceAtLeast(0.dp),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = CeilingsCreateFabEndInset, bottom = bottom),
                    onToggle = {
                        if (!ownsInput()) return@QuickShareFab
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
        CompositionLocalProvider(LocalMeasurementInputFocus provides inputFocus) {
        Row(
            Modifier.fillMaxSize().then(if (split) Modifier.padding(
                start = insets.calculateStartPadding(direction), end = insets.calculateEndPadding(direction),
            ) else Modifier),
            horizontalArrangement = Arrangement.spacedBy(if (split) AdaptiveLayoutPolicy.PANE_DIVIDER_DP.dp else 0.dp),
        ) {
            val bodyInsets = if (split) PaddingValues(
                top = insets.calculateTopPadding(), bottom = insets.calculateBottomPadding(),
            ) else insets
            if (paneWidth != null) {
                val changeWidth = checkNotNull(onPaneWidthChange)
                val canResize = ownsInput() && !exporting && picker == null && removing == null && !reset && pdf == null
                Column(
                    Modifier.width(paneWidth.dp).fillMaxHeight().padding(bodyInsets),
                    verticalArrangement = Arrangement.spacedBy(gap),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(Res.string.quick_result), Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = { if (ownsInput()) changeWidth(null) },
                            enabled = canResize, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Refresh, stringResource(Res.string.adaptive_pane_reset))
                        }
                        AdaptivePaneResizeHandle(
                            section = WorkspaceSection.CALCULATOR, contentWidthDp = sizing.contentWidthDp,
                            widthDp = paneWidth, onPreviewWidth = sizing.preview,
                            onCommitWidth = { if (ownsInput()) changeWidth(it) },
                            onReset = { if (ownsInput()) changeWidth(null) }, enabled = canResize,
                        )
                    }
                    // Summary stays above the independently scrollable details.
                    QuickTotalsSummary(result, catalog?.prices?.currency, totalAlpha = 1f, totalAnchor = Modifier)
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(resultScroll)
                            .padding(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        QuickTotalsDetails(result, inputs, catalog?.prices?.currency, details,
                            toggle = { if (ownsInput()) details = !details })
                        resultExtras()
                    }
                }
            }
            key("calculator-inputs") {
        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(scroll).padding(bodyInsets).padding(bottom = bottomReserve),
            verticalArrangement = Arrangement.spacedBy(if (split) gap else 8.dp),
        ) {
            QuickOutline(draft.outline, precision, result?.contour ?: currentContour,
                foreground = foreground, ownsInput = ::ownsInput) { intent ->
                editDraft { it.copy(outline = it.outline.reduce(intent)) }
            }
            Text(stringResource(Res.string.quick_materials), style = MaterialTheme.typography.titleMedium)
            if (catalogState == QuickCatalogState.Unavailable)
                Text(stringResource(Res.string.p5b_catalog_unavailable), color = MaterialTheme.colorScheme.error)

            inputs.take(2).forEachIndexed { index, selection ->
                QuickItemEditor(selection, result?.rows?.getOrNull(index)?.takeIf { catalog != null },
                    stringResource(if (index == 0) Res.string.quick_canvas else Res.string.quick_profile),
                    canChoose = catalog != null, geometry = geometry,
                    requestQuantityFocus = foreground && quantityFocus?.first == index && quantityFocus?.second == selection?.selected?.uuid,
                    onQuantityFocusConsumed = { quantityFocus = null },
                    ownsInput = ::ownsInput,
                    emptyUnit = stringResource(if (index == 0) Res.string.p8b_square_meter else Res.string.quick_linear_meter),
                    onChoose = { if (ownsInput()) { focus.clearFocus(); keyboard?.hide(); picker = index } },
                    onQuantity = { quantity -> editDraft { it.changeLine(index) { line -> line.copy(quantity = quantity) } } },
                    onAcknowledgePrice = { item -> editDraft { it.changeLine(index) { line -> line.acknowledgePrice(item) } } })
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.quick_extras), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                IconButton(enabled = catalog != null, onClick = { if (ownsInput()) { focus.clearFocus(); keyboard?.hide(); picker = ADD_EXTRA } }) {
                    Icon(Icons.Default.Add, stringResource(Res.string.quick_add))
                }
            }
            draft.extras.forEachIndexed { index, selection ->
                key(selection.selected.uuid) {
                    val row = index + 2
                    QuickItemEditor(selection, result?.rows?.getOrNull(row)?.takeIf { catalog != null }, null, catalog != null,
                        geometry = geometry, requestQuantityFocus = foreground && quantityFocus?.first == row && quantityFocus?.second == selection.selected.uuid,
                        onQuantityFocusConsumed = { quantityFocus = null },
                    ownsInput = ::ownsInput,
                        onChoose = { if (ownsInput()) { focus.clearFocus(); keyboard?.hide(); picker = row } },
                        onQuantity = { quantity -> editDraft { it.changeLine(row) { line -> line.copy(quantity = quantity) } } },
                        onAcknowledgePrice = { item -> editDraft { it.changeLine(row) { line -> line.acknowledgePrice(item) } } },
                        onRemove = { if (ownsInput()) removing = index })
                }
            }

            Text(stringResource(if (split) Res.string.p5d_discount else Res.string.quick_result),
                style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                val currency = catalog?.prices?.currency ?: LocalBaseEstimateCurrency.current
                val currencyLabel = if (moneyFormat.useCode) currency else EstimateCurrency.symbol(currency)
                val label = stringResource(Res.string.p5d_discount)
                Spacer(Modifier.weight(1f))
                DecimalInputField(draft.discount, { value -> editDraft { it.copy(discount = value) } },
                    label, modifier = Modifier.width(96.dp), compact = true, dense = true,
                    centerValue = true, selectAllOnFocus = true,
                    isError = result?.discountInvalid == true,
                    formatUnfocusedValue = if (draft.discountMode == QuoteDiscountMode.PERCENT) ::displayDiscountPercentInput else null)
                QuoteDiscountModeButton(draft.discountMode, enabled = true, fixedLabel = currencyLabel) { mode ->
                    editDraft { it.copy(discountMode = mode, discount = "") }
                }
            }
            if (result?.discountInvalid == true) WorkspaceFieldError(stringResource(Res.string.p5d_discount_invalid))
            if (!split) {
                QuickTotals(result, inputs, catalog?.prices?.currency, details,
                    totalAlpha = if (scroll.value == 0 && scroll.maxValue > 0) 0f else dockProgress,
                    totalAnchor = Modifier.onGloballyPositioned { coordinates ->
                        totalAnchorTop = coordinates.positionInRoot().y
                        totalAnchorHeight = coordinates.size.height.toFloat()
                    },
                    toggle = { if (ownsInput()) details = !details })
                resultExtras()
            }
        }
            }
        }
        }
        }
    }
    }

    if (foreground) picker?.let { index ->
        QuickCatalogPicker(catalog, draft, index, onDismiss = { picker = null }) { selected ->
            if (!ownsInput()) return@QuickCatalogPicker
            editDraft { current ->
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
            val selectedIndex = if (index == ADD_EXTRA) store.draft.value.extras.lastIndex + 2 else index
            quantityFocus = selectedIndex to selected.uuid
            picker = null
        }
    }
    if (foreground) removing?.let { index ->
        val item = draft.extras.getOrNull(index)
        if (item != null) QuickConfirm(stringResource(Res.string.p5b_delete_work),
            stringResource(Res.string.quick_remove_message, item.selected.title),
            stringResource(Res.string.p5b_delete), onDismiss = { removing = null }) {
            editDraft { current -> current.copy(extras = current.extras.filterIndexed { i, _ -> i != index }) }
            removing = null
        }
    }
    if (foreground && reset) QuickConfirm(stringResource(Res.string.quick_reset), stringResource(Res.string.quick_reset_message),
        stringResource(Res.string.quick_reset), onDismiss = { reset = false }) {
        if (!ownsInput()) return@QuickConfirm
        focus.clearFocus()
        keyboard?.hide()
        quantityFocus = null
        editDraft { QuickDraft() }
        scope.launch {
            scroll.scrollTo(0)
            resultScroll.scrollTo(0)
            if (ownsInput()) onResetScroll()
        }
        reset = false
        details = false
        previouslyExportReady = false
        previouslyHeaderComplete = false
        menuOpen = false
    }
    if (foreground) pdf?.let { snapshot ->
        QuickPdfPreview(snapshot, onDismiss = { pdf = null })
    }
}

@Composable
private fun QuickLiveHeader(
    complete: QuickCalculation?,
    geometry: FrozenPolygonGeometry?,
    showData: Boolean,
    alpha: Float,
    scrolled: Boolean,
    darkTheme: Boolean,
    modifier: Modifier,
    onReset: () -> Unit,
    showTotal: Boolean = true,
) {
    val money = regionalMoneyFormat()
    val resetLabel = stringResource(Res.string.quick_reset)
    val scheme = MaterialTheme.colorScheme
    val progress by animateFloatAsState(if (scrolled) 1f else 0f, tween(180))
    val touchHeight = CeilingsFabProfile.COMPACT.touchSize
    val dataProgress by animateFloatAsState(
        targetValue = if (showData) 1f else 0f, animationSpec = tween(260))
    // Fade the title out before revealing the amounts; both use the same measured
    // slot, so the reset FAB and the rest of the page do not change positions.
    val titleAlpha = (1f - 2f * dataProgress).coerceIn(0f, 1f)
    val dataAlpha = (2f * dataProgress - 1f).coerceIn(0f, 1f)
    Row(modifier.heightIn(min = touchHeight), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.weight(1f).heightIn(min = touchHeight), contentAlignment = Alignment.CenterStart) {
            if (titleAlpha > 0f) {
                QuickHeaderFittedText(
                    stringResource(Res.string.quick_calculator_ceiling_title),
                    MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    titleAlpha, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            if (dataAlpha > 0f) Row(
                Modifier.fillMaxWidth().alpha(dataAlpha),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    // A previous monetary value is never drawn during recalculation.
                    if (!showTotal) QuickHeaderFittedText(
                        stringResource(Res.string.quick_calculator_ceiling_title),
                        MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        1f, singleLine = true, modifier = Modifier.fillMaxWidth())
                    else if (complete != null && alpha > 0f) QuickHeaderFittedText(
                        money.format(complete.amounts.finalCents, complete.currency),
                        MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                        alpha, singleLine = false, modifier = Modifier.fillMaxWidth())
                }
                // Metrics are independent of the total's bottom-docking crossfade.
                if (geometry != null) Column(
                    Modifier.widthIn(max = 132.dp),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)
                ) {
                    val area = stringResource(Res.string.quick_area_value, money.region.decimal(formatMeasurementAreaCompact(geometry.areaSquareMeters)))
                    val perimeter = stringResource(Res.string.quick_perimeter_value, money.region.decimal(formatMeasurementLengthCompact(geometry.perimeterMeters)))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.CropSquare, stringResource(Res.string.p5b_live_area_label, area),
                            tint = scheme.onSurface, modifier = Modifier.size(18.dp))
                        Text(area, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Straighten, stringResource(Res.string.p5b_live_perimeter_label, perimeter),
                            tint = scheme.onSurface, modifier = Modifier.size(18.dp))
                        Text(perimeter, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
                    }
                }
            }
        }
        // The same mounted compact FAB and tint transition as ProjectDetailsScreen.
        CeilingsFab(onClick = onReset, actionLabel = resetLabel, profile = CeilingsFabProfile.COMPACT,
            progress = progress,
            containerColor = if (darkTheme) scheme.surfaceContainerHigh else Color.White,
            outlineAlpha = ceilingsFloatingOutlineAlpha(darkTheme)) {
            Icon(Icons.Default.RestartAlt, null, tint = lerp(scheme.primary, scheme.onSurface, progress),
                modifier = Modifier.size(23.dp))
        }
    }
}

/** Fit the title/amount without changing the existing header action slot. */
@Composable
private fun QuickHeaderFittedText(
    value: String, base: TextStyle, alpha: Float, singleLine: Boolean, modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.CenterStart) {
        val measurer = rememberTextMeasurer()
        val availableWidth = constraints.maxWidth
        val style = remember(value, availableWidth, base, measurer) {
            (listOf(base.fontSize.value, 26f, 24f, 22f, 20f, 18f, 16f)
                .filter { it <= base.fontSize.value }.distinct()
                .map { base.copy(fontSize = it.sp, lineHeight = (it + 4f).sp) })
                .firstOrNull { candidate ->
                    !measurer.measure(value, candidate, softWrap = false, maxLines = 1,
                        constraints = Constraints(maxWidth = availableWidth)).hasVisualOverflow
                } ?: base.copy(fontSize = 16.sp, lineHeight = 20.sp)
        }
        Text(value, Modifier.alpha(alpha), style = style, color = MaterialTheme.colorScheme.onSurface,
            maxLines = if (singleLine) 1 else 2, overflow = if (singleLine) TextOverflow.Ellipsis else TextOverflow.Clip)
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
    foreground: Boolean,
    ownsInput: () -> Boolean,
    onIntent: (MeasurementCreateIntent) -> Unit,
) {
    val shape = if (outline is MeasurementOutlineDraft.Template) outline.shape else "polygon"
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var pendingShape by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(foreground) { if (!foreground) pendingShape = null }
    MeasurementShapePicker(shape, true) {
        if (!ownsInput()) return@MeasurementShapePicker
        if (it != shape && outline.hasEnteredDimensions()) pendingShape = it
        else onIntent(MeasurementCreateIntent.Shape(it))
    }
    when (outline) {
        is MeasurementOutlineDraft.Template -> {
            val keys = CeilingShapeTemplates.template(outline.shape)!!.parameterKeys
            val requesters = remember(keys) { List(keys.size) { FocusRequester() } }
            keys.withIndex().toList().chunked(2).forEach { fields ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fields.forEach { (index, dimension) ->
                        val value = outline.fields.getValue(dimension)
                        key(dimension) {
                            MeasurementLengthField(value, quickDimensionLabel(shape, dimension),
                                if (value.isNotEmpty() && validation?.contourIssues?.any { dimension in it.fields } == true)
                                    stringResource(Res.string.quick_geometry_invalid) else null, true,
                                modifier = Modifier.weight(1f).focusRequester(requesters[index]),
                                centerValue = true, selectAllOnFocus = true,
                                onNext = { if (ownsInput()) requesters.getOrNull(index + 1)?.requestFocus()
                                    ?: run { focusManager.clearFocus(); keyboard?.hide() } },
                                onChange = { onIntent(MeasurementCreateIntent.Dimension(dimension, it)) })
                        }
                    }
                    if (fields.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        is MeasurementOutlineDraft.Orthogonal -> {
            val names = measurementSideLabels(outline.sides.size)
            val ids = outline.sides.map { it.inputId }
            val requesters = remember(ids) { List(ids.size) { FocusRequester() } }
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
                                                modifier = Modifier.weight(1f).focusRequester(requesters[index]),
                                                centerValue = true, selectAllOnFocus = true,
                                                onNext = { if (ownsInput()) requesters.getOrNull(index + 1)?.requestFocus()
                                                    ?: run { focusManager.clearFocus(); keyboard?.hide() } },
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
    if (validation != null && validation.geometry == null && outline.hasEnteredDimensions() &&
        validation.contourIssues.any { it.code != MeasurementContourIssueCode.MISSING }) {
        val message = validation.contourIssues.first { it.code != MeasurementContourIssueCode.MISSING }
            .displayMessage(precision)
        WorkspaceFieldError(message)
    }
    if (foreground) pendingShape?.let { next ->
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
    requestQuantityFocus: Boolean,
    onQuantityFocusConsumed: () -> Unit,
    onChoose: () -> Unit,
    onQuantity: (String?) -> Unit,
    onAcknowledgePrice: (ActiveCatalogItem) -> Unit,
    onRemove: (() -> Unit)? = null,
    emptyUnit: String = "",
    ownsInput: () -> Boolean,
) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface)) {
        Column(Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val quantityRequester = remember { FocusRequester() }
            val keyboard = LocalSoftwareKeyboardController.current
            LaunchedEffect(requestQuantityFocus, input?.selected?.uuid) {
                if (requestQuantityFocus && input != null) {
                    withFrameNanos { }
                    if (!ownsInput()) return@LaunchedEffect
                    quantityRequester.requestFocus()
                    keyboard?.show()
                    onQuantityFocusConsumed()
                }
            }
            if (roleLabel != null) Text(roleLabel, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface)
            val materialSlot = roleLabel != null
            val supportsAutomaticQuantity = input?.supportsAutomaticQuantity(materialSlot) == true
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                OutlinedButton(onClick = onChoose, enabled = canChoose,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                    contentPadding = PaddingValues(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)) {
                    Text(result?.line?.item?.title ?: input?.selected?.title ?: stringResource(Res.string.quick_choose),
                        Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1,
                        textAlign = TextAlign.Start, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.size(18.dp))
                }
                if (input != null || emptyUnit.isNotEmpty()) {
                    val unit = input?.selected?.unit ?: emptyUnit
                    val automaticValue = if (input != null && supportsAutomaticQuantity && geometry != null)
                        capturedPricingQuantity(input.selected.quantityMode.workspaceQuantity(), geometry)?.let(::formatElementMilli)
                    else null
                    val quantityLabel = stringResource(Res.string.quick_quantity, displayUnitLabel(unit))
                    DecimalInputField(input?.quantity ?: automaticValue.orEmpty(), { onQuantity(it) },
                        displayUnitLabel(unit), modifier = Modifier.width(59.dp)
                            .semantics { contentDescription = quantityLabel },
                        enabled = input != null, compact = true, dense = true,
                        centerValue = true, selectAllOnFocus = true, externalFocusRequester = quantityRequester,
                        compactHorizontalPadding = 4.dp,
                        isError = result?.problem == QuickLineProblem.INVALID_QUANTITY,
                        allowDecimalSeparator = fractionalBillableQuantity(unit))
                }
                // Permanent action slot prevents row movement when automatic quantity is restored.
                if (quickQuantityResetVisible(input, materialSlot)) IconButton(
                    onClick = { onQuantity(null) },
                    enabled = supportsAutomaticQuantity && input?.quantity != null,
                    modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.RestartAlt, stringResource(Res.string.quick_auto), modifier = Modifier.size(20.dp))
                }
                if (onRemove != null) IconButton(onClick = onRemove, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.DeleteOutline, stringResource(Res.string.p5b_delete), modifier = Modifier.size(20.dp))
                }
            }
            result?.problem?.let { problem ->
                // An empty required quantity is already identified by its red field.
                // Keep explanations for other failures (including nonempty invalid quantities).
                val emptyQuantity = problem == QuickLineProblem.INVALID_QUANTITY &&
                    input?.quantity.isNullOrBlank()
                if (input != null && !emptyQuantity &&
                    (problem != QuickLineProblem.GEOMETRY || input.quantity != null))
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
    QuickTotalsDetails(result, inputs, currency, expanded, toggle)
    QuickTotalsSummary(result, currency, totalAlpha, totalAnchor)
}

@Composable
private fun QuickTotalsDetails(
    result: QuickResult?,
    inputs: List<QuickLineInput?>,
    currency: String?,
    expanded: Boolean,
    toggle: () -> Unit,
) {
    val money = regionalMoneyFormat()
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            TextButton(onClick = toggle, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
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
                        Text(displayElementMilli(line.quantityMilli) + " " + displayUnitLabel(line.item.unit) + " × " +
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
private fun QuickTotalsSummary(
    result: QuickResult?,
    currency: String?,
    totalAlpha: Float,
    totalAnchor: Modifier,
) {
    val snapshot = result?.complete
    val labels = quickTextLabels()
    val money = regionalMoneyFormat()
    fun amount(cents: Long?): String =
        if (cents != null && currency != null && EstimateCurrency.supports(currency)) money.format(cents, currency) else "—"
    val subtotalLabel = if (result != null && snapshot == null) Res.string.quick_partial_label else Res.string.quick_subtotal_label
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface)) {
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
            singleLine = true, label = { Text(stringResource(Res.string.p5b_search_short)) },
            leadingIcon = { Icon(Icons.Default.Search, null) })
        LazyColumn(contentPadding = PaddingValues(16.dp)) {
            if (filtered.isEmpty()) item {
                Text(stringResource(if (catalog == null) Res.string.p5b_catalog_loading else Res.string.p5b_catalog_empty))
            }
            filtered.forEach { (group, entries) ->
                item(key = group) { Text(groups[group].orEmpty(), Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center) }
                items(entries, key = { it.uuid }) { item ->
                    WorkspaceCatalogRow(item.title,
                        stringResource(Res.string.p5b_catalog_metadata, stringResource(placementLabel(item.placementKind)), displayUnitLabel(item.unit)),
                        Modifier, largeTitle = true) { onSelect(item) }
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
    // No entry fade: while loading there is nothing to paint. Once verified, the
    // main button appears at its fixed anchor exactly once. Only menu actions animate.
    if (!valid) return
    Box(modifier, contentAlignment = Alignment.BottomEnd) {
        AnimatedVisibility(
            visible = open,
            modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = CeilingsFabProfile.CREATE.drawSize),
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
        CeilingsFab(onClick = onToggle, modifier = Modifier.align(Alignment.BottomEnd),
            actionLabel = stringResource(if (open) Res.string.oc_close else Res.string.quick_share_menu),
            enabled = enabled) {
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
