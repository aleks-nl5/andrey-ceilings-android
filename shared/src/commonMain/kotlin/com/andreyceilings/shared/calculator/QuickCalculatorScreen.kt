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
) {
    if (store == null) {
        Text(stringResource(Res.string.p5b_catalog_unavailable), Modifier.padding(padding))
        return
    }
    val draft = store.draft.collectAsState().value
    val catalogState by remember(store) { store.observeCatalog() }.collectAsState(QuickCatalogState.Loading)
    val catalog = (catalogState as? QuickCatalogState.Ready)?.catalog
    // Key the producer so a previously valid value is immediately withdrawn on every edit.
    val result = key(draft, precision, catalog) {
        val calculated by produceState<QuickResult?>(null) {
            value = withContext(Dispatchers.Default) { calculateQuick(draft, precision, catalog?.prices) }
        }
        calculated
    }
    val complete = result?.complete
    var picker by remember { mutableStateOf<Int?>(null) }
    var removing by remember { mutableStateOf<Int?>(null) }
    var reset by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var pdf by remember { mutableStateOf<QuickPdfSnapshot?>(null) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val notices = remember { SnackbarHostState() }
    val changed = stringResource(Res.string.quick_export_changed)
    val copied = stringResource(Res.string.quick_copied)
    val failed = stringResource(Res.string.quick_share_failed)
    val prefs = LocalQuickCalculatorPreferences.current
    val textLabels = quickTextLabels()
    val moneyFormat = LocalEstimateMoneyFormat.current
    val currentPrecision by rememberUpdatedState(precision)
    val currentPrefs by rememberUpdatedState(prefs)
    val hasMenu = menuOpen && complete != null && !exporting
    LaunchedEffect(complete == null) { if (complete == null) menuOpen = false }
    backHandler(hasMenu) { menuOpen = false }

    fun action(action: QuickAction) {
        val snapshot = complete ?: return
        val input = draft
        val prices = catalog?.prices ?: return
        if (exporting) return
        menuOpen = false
        exporting = true
        scope.launch {
            try {
                val preparedPdf = if (action == QuickAction.PDF) store.preparePdf(snapshot, prefs.pdfDrawing, prices) else null
                val fresh = if (action == QuickAction.PDF) preparedPdf != null else store.readCatalog()?.prices == prices
                if (!fresh || store.draft.value != input || precision != currentPrecision ||
                    prefs != currentPrefs) {
                    notices.showSnackbar(changed)
                    return@launch
                }
                when (action) {
                    QuickAction.PDF -> pdf = preparedPdf
                    QuickAction.COPY, QuickAction.SHARE -> {
                        val text = formatQuickText(snapshot, prefs.detailedText, moneyFormat, textLabels)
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
    val bottom = maxOf(ime + 8.dp, navPadding)
    val keyboardSpace = bottom - navPadding
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    val safeEnd = safe.calculateEndPadding(direction)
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
            if (hasMenu) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { menuOpen = false } })
            SnackbarHost(notices, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom + 76.dp))
            BoxWithConstraints(Modifier.fillMaxSize()) {
                QuickShareFab(complete != null, hasMenu, !exporting, darkTheme,
                    availableMenuHeight = (maxHeight - insets.calculateTopPadding() - bottom - 76.dp).coerceAtLeast(0.dp),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 4.dp + safeEnd, bottom = bottom),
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
        Column(
            Modifier.fillMaxSize().padding(bottom = keyboardSpace).verticalScroll(rememberScrollState()).padding(insets)
                .padding(bottom = 70.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.quick_geometry), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { reset = true }) { Text(stringResource(Res.string.quick_reset)) }
            }
            QuickOutline(draft.outline, precision, result?.contour, prefs.screenDrawing) { intent ->
                store.edit { it.copy(outline = it.outline.reduce(intent)) }
            }
            Text(stringResource(Res.string.quick_materials), style = MaterialTheme.typography.titleMedium)
            if (catalogState == QuickCatalogState.Unavailable)
                Text(stringResource(Res.string.p5b_catalog_unavailable), color = MaterialTheme.colorScheme.error)

            val inputs = listOf(draft.canvas, draft.profile) + draft.extras
            inputs.take(2).forEachIndexed { index, selection ->
                QuickItemEditor(selection, result?.rows?.getOrNull(index)?.takeIf { catalog != null },
                    stringResource(if (index == 0) Res.string.quick_canvas else Res.string.quick_profile),
                    canChoose = catalog != null, onChoose = { picker = index },
                    onQuantity = { quantity -> store.edit { it.changeLine(index) { line -> line.copy(quantity = quantity) } } })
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
                        onChoose = { picker = row },
                        onQuantity = { quantity -> store.edit { it.changeLine(row) { line -> line.copy(quantity = quantity) } } },
                        onRemove = { removing = index })
                }
            }

            Text(stringResource(Res.string.quick_result), style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                val currency = catalog?.prices?.currency ?: LocalBaseEstimateCurrency.current
                val currencyLabel = if (moneyFormat.useCode) currency else EstimateCurrency.symbol(currency)
                val label = stringResource(Res.string.p5d_discount)
                DecimalInputField(draft.discount, { value -> store.edit { it.copy(discount = value) } },
                    label, modifier = Modifier.weight(1f), compact = true, isError = result?.discountInvalid == true)
                QuoteDiscountModeButton(draft.discountMode, enabled = true, fixedLabel = currencyLabel) { mode ->
                    store.edit { it.copy(discountMode = mode, discount = "") }
                }
            }
            if (result?.discountInvalid == true) WorkspaceFieldError(stringResource(Res.string.p5d_discount_invalid))
            when {
                result?.overflow == true -> Text(stringResource(Res.string.quick_overflow), color = MaterialTheme.colorScheme.error)
                complete != null -> QuickTotals(complete, details) { details = !details }
                result != null -> Text(stringResource(Res.string.quick_incomplete), style = MaterialTheme.typography.bodyMedium)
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
        store.edit { QuickDraft().let { empty -> if (catalog == null) empty else empty.initialize(catalog.prices) } }
        reset = false
        details = false
        menuOpen = false
    }
    pdf?.let { snapshot ->
        QuickPdfPreview(snapshot, onDismiss = { pdf = null })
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
        is MeasurementOutlineDraft.Template -> outline.fields.forEach { (dimension, value) ->
            MeasurementLengthField(value, quickDimensionLabel(shape, dimension),
                if (value.isNotEmpty() && validation?.contourIssues?.any { dimension in it.fields } == true)
                    stringResource(Res.string.quick_geometry_invalid) else null, true,
                onChange = { onIntent(MeasurementCreateIntent.Dimension(dimension, it)) })
        }
        is MeasurementOutlineDraft.Orthogonal -> {
            val names = measurementSideLabels(outline.sides.size)
            outline.sides.forEachIndexed { index, side ->
                key(side.inputId) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            MeasurementLengthField(side.length, stringResource(Res.string.quick_wall, names[index]),
                                if (side.length.isNotEmpty() && validation?.contourIssues?.any { side.inputId in it.fields } == true)
                                    stringResource(Res.string.quick_geometry_invalid) else null, true,
                                onChange = { onIntent(MeasurementCreateIntent.SideLength(index, it)) })
                        }
                        val left = side.turn == OrthogonalTurn.LEFT
                        IconButton(onClick = {
                            onIntent(MeasurementCreateIntent.SideTurn(index,
                                if (left) OrthogonalTurn.RIGHT else OrthogonalTurn.LEFT))
                        }) {
                            Icon(if (left) Icons.Default.TurnLeft else Icons.Default.TurnRight,
                                stringResource(if (left) Res.string.quick_turn_left else Res.string.quick_turn_right))
                        }
                        if (outline.sides.size > 4) IconButton(onClick = { onIntent(MeasurementCreateIntent.RemoveSide(index)) }) {
                            Icon(Icons.Default.RemoveCircleOutline, stringResource(Res.string.quick_remove_wall))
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
        val labels = quickTextLabels()
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            quickGeometryText(geometry, labels).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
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
    onChoose: () -> Unit,
    onQuantity: (String?) -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    if (roleLabel != null) Text(roleLabel, style = MaterialTheme.typography.labelMedium)
                    Text(result?.line?.item?.title ?: input?.selected?.title ?: stringResource(Res.string.quick_choose),
                        style = MaterialTheme.typography.bodyLarge)
                }
                IconButton(enabled = canChoose, onClick = onChoose) {
                    Icon(if (input == null) Icons.Default.Add else Icons.Default.Edit,
                        stringResource(if (input == null) Res.string.quick_choose else Res.string.quick_replace))
                }
                if (onRemove != null) IconButton(onClick = onRemove) {
                    Icon(Icons.Default.DeleteOutline, stringResource(Res.string.p5b_delete))
                }
            }
            if (input != null) {
                val unit = input.selected.unit
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (input.quantity != null || !input.automatic) {
                        DecimalInputField(input.quantity.orEmpty(), { onQuantity(it) },
                            stringResource(Res.string.quick_quantity, unit),
                            modifier = Modifier.weight(1f), compact = true,
                            isError = result?.problem == QuickLineProblem.INVALID_QUANTITY,
                            allowDecimalSeparator = fractionalBillableQuantity(unit))
                        if (input.automatic) IconButton(onClick = { onQuantity(null) }) {
                            Icon(Icons.Default.RestartAlt, stringResource(Res.string.quick_auto))
                        }
                    } else {
                        Text(result?.line?.let { formatElementMilli(it.quantityMilli) + " " + unit } ?: "—",
                            modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        IconButton(onClick = { onQuantity(result?.line?.let { formatElementMilli(it.quantityMilli) }.orEmpty()) }) {
                            Icon(Icons.Default.Edit, stringResource(Res.string.quick_manual))
                        }
                    }
                }
            }
            result?.problem?.let { problem ->
                if (problem != QuickLineProblem.GEOMETRY || input?.quantity != null)
                    WorkspaceFieldError(stringResource(problem.label()))
            }
            if (result?.priceChanged == true) Text(stringResource(Res.string.quick_price_changed),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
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
private fun QuickTotals(snapshot: QuickCalculation, expanded: Boolean, toggle: () -> Unit) {
    val currency = snapshot.currency
    val labels = quickTextLabels()
    val money = LocalEstimateMoneyFormat.current
    Text(stringResource(Res.string.p5d_subtotal, money.format(snapshot.amounts.subtotalCents, currency)))
    Text(quickDiscountText(snapshot, money, labels))
    Text(stringResource(Res.string.quick_total, money.format(snapshot.amounts.finalCents, currency)),
        style = MaterialTheme.typography.titleLarge)
    TextButton(onClick = toggle) {
        Text(stringResource(Res.string.quick_details))
        Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
    }
    if (expanded) snapshot.lines.forEach { line ->
        Text(line.item.title, style = MaterialTheme.typography.titleSmall)
        Text(quickLineText(line, currency, money, labels), style = MaterialTheme.typography.bodyMedium)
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
