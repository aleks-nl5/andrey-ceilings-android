package com.andreyceilings.shared.prices

import com.andreyceilings.shared.localization.displayUnitLabel
import com.andreyceilings.shared.resources.p8b_sale_price

import com.andreyceilings.shared.ui.CeilingsPopupMenu
import com.andreyceilings.shared.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.StringResource
import com.andreyceilings.shared.measurement.placementLabel
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.andreyceilings.shared.localization.LocalRegionalFormat
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.andreyceilings.shared.input.formFieldFocusModifier
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.input.filterNumericEdit

internal data class PriceGroupEditor(
    val original: PriceCatalogGroup? = null,
    val fromItem: Boolean = false,
    val initial: PriceGroupDraft = original?.let(PriceGroupDraft::from) ?: PriceGroupDraft(),
    val draft: PriceGroupDraft = initial
)

private enum class EditorConfirmation { DISCARD, UNIT }

@Composable
internal fun PriceEditorDialog(
    editor: PriceItemEditor,
    groups: List<PriceCatalogGroup>,
    unitOptions: List<String>,
    pending: Boolean,
    databaseAvailable: Boolean,
    error: StringResource?,
    onChange: (PriceItemEditor) -> Unit,
    onDismiss: () -> Unit,
    onNewCategory: () -> Unit,
    onSubmit: () -> Unit
) {
    val draft = editor.draft
    val enabled = databaseAvailable && !pending
    var confirmation by remember { mutableStateOf<EditorConfirmation?>(null) }
    val requestDismiss = {
        if (!pending) {
            if (draft.hasChanges(editor.initial, editor.quick)) confirmation = EditorConfirmation.DISCARD
            else onDismiss()
        }
    }
    when (confirmation) {
        EditorConfirmation.DISCARD -> {
            CatalogConfirmation(stringResource(Res.string.price_discard_title), stringResource(Res.string.price_discard_item_hint),
                stringResource(Res.string.work_discard), onDismiss, { confirmation = null })
            return
        }
        EditorConfirmation.UNIT -> {
            CatalogConfirmation(stringResource(Res.string.price_change_unit_title),
                stringResource(Res.string.price_change_unit_hint),
                stringResource(Res.string.price_confirm_change), { confirmation = null; onSubmit() }, { confirmation = null }, enabled)
            return
        }
        null -> Unit
    }
    var priceFocused by remember { mutableStateOf(false) }
    val region = LocalRegionalFormat.current
    val priceDisplay = if (priceFocused) VisualTransformation.None else VisualTransformation {
        TransformedText(AnnotatedString(region.decimal(it.text)), OffsetMapping.Identity)
    }
    val validation = if (editor.quick) {
        if (PriceCatalogRules.parseSalePrice(draft.salePriceText) == null)
            stringResource(Res.string.price_invalid_amount) else null
    } else draft.validationProblem(groups)?.label()
    val focusRequesters = remember { listOf("title", "unit", "price", "category", "quantity", "placement")
        .associateWith { FocusRequester() } }
    // Restores the last field after a sequential child form/confirmation, without stealing focus on edits.
    LaunchedEffect(Unit) { focusRequesters[editor.focusField]?.requestFocus() }
    fun fieldFocus(field: String) = Modifier.focusRequester(checkNotNull(focusRequesters[field]))
        .onFocusChanged { if (it.isFocused && editor.focusField != field) onChange(editor.copy(focusField = field)) }
    fun change(value: ConfiguredPriceDraft) = onChange(editor.copy(draft = value))
    val group = groups.find { it.uuid == draft.groupUuid }
    // Select the initial amount once; later taps/IME updates keep the user's caret.
    var price by remember { mutableStateOf(TextFieldValue(draft.salePriceText, TextRange(0, draft.salePriceText.length))) }
    AlertDialog(
        onDismissRequest = requestDismiss,
        title = { Text(when {
            editor.quick -> stringResource(Res.string.price_change_amount)
            editor.original == null -> stringResource(Res.string.price_new_item)
            else -> stringResource(Res.string.price_edit_item)
        }) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (editor.quick) Text(editor.original?.title.orEmpty()) else {
                    CatalogChoice(stringResource(Res.string.price_required_category), group?.name ?: if (draft.groupUuid.isBlank()) stringResource(Res.string.price_choose_category) else stringResource(Res.string.price_category_removed),
                        groups, { it.name }, { change(draft.selectGroup(it)) }, enabled, fieldFocus("category"))
                    TextButton(enabled = enabled, onClick = onNewCategory) { Text(stringResource(Res.string.price_new_group_action)) }
                    OutlinedTextField(value = draft.title, onValueChange = { change(draft.copy(title = it)) },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences, imeAction = ImeAction.Next), label = { Text(stringResource(Res.string.price_required_name)) }, singleLine = true, enabled = enabled,
                        isError = error == Res.string.price_duplicate_title || draft.title.isBlank(),
                        modifier = Modifier.fillMaxWidth().then(formFieldFocusModifier()).then(fieldFocus("title")))
                    CatalogUnitField(draft.unit, unitOptions, enabled, fieldFocus("unit")) {
                        change(draft.copy(unit = it, parametersEdited = true))
                    }
                    CatalogChoice(stringResource(Res.string.price_quantity), stringResource(draft.quantityMode.resource), QuantityMode.entries, { stringResource(it.resource) },
                        { change(draft.copy(quantityMode = it, parametersEdited = true)) }, enabled, fieldFocus("quantity"))
                    CatalogChoice(stringResource(Res.string.price_placement), stringResource(placementLabel(draft.placementKind)), PlacementKind.entries, { stringResource(placementLabel(it)) },
                        { change(draft.copy(placementKind = it, parametersEdited = true)) }, enabled, fieldFocus("placement"))
                    if (group != null) TextButton(enabled = enabled,
                        onClick = { change(draft.withDefaults(group)) }) { Text(stringResource(Res.string.price_apply_defaults)) }
                    Text(stringResource(Res.string.price_future_measurements), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedTextField(value = price,
                    onValueChange = { next ->
                        val edited = filterNumericEdit(price, next)
                        val changed = edited.text != price.text
                        price = edited
                        if (changed) change(draft.copy(salePriceText = edited.text))
                    },
                    label = { Text(org.jetbrains.compose.resources.stringResource(com.andreyceilings.shared.resources.Res.string.p8b_sale_price,
                        com.andreyceilings.shared.money.displayCurrencyUnit())) }, singleLine = true, enabled = enabled,
                    isError = PriceCatalogRules.parseSalePrice(draft.salePriceText) == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    visualTransformation = priceDisplay,
                    modifier = Modifier.fillMaxWidth().then(formFieldFocusModifier()).then(fieldFocus("price"))
                        .onFocusChanged { priceFocused = it.isFocused })
                Text(stringResource(Res.string.price_future_estimates), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!databaseAvailable) Text(stringResource(Res.string.price_database_unavailable),
                    color = MaterialTheme.colorScheme.error)
                validation?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { Button(enabled = enabled && validation == null, onClick = {
            if (!editor.quick && editor.original != null && draft.unit.trim() != editor.original.unit)
                confirmation = EditorConfirmation.UNIT
            else onSubmit()
        }) { Text(if (pending) stringResource(Res.string.p5b_saving_measurement) else stringResource(Res.string.oc_save)) } },
        dismissButton = { TextButton(enabled = !pending, onClick = requestDismiss) { Text(stringResource(Res.string.p5d_cancel)) } }
    )
}

@Composable
internal fun PriceGroupsDialog(
    groups: List<PriceCatalogGroup>, enabled: Boolean,
    onDismiss: () -> Unit, onCreate: () -> Unit,
    onEdit: (PriceCatalogGroup) -> Unit, onDelete: (PriceCatalogGroup) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.p8a_price_categories)) },
        text = { LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (groups.isEmpty()) item { Text(stringResource(Res.string.price_groups_empty)) }
            items(groups, key = { it.uuid }) { group ->
                Column(Modifier.fillMaxWidth().padding(top = 5.dp)) {
                    Text(group.name, style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    val unit = group.defaultUnit?.let { displayUnitLabel(it) } ?: stringResource(Res.string.price_manual_unit)
                    val qty = stringResource(group.defaultQuantityMode.resource)
                    val placement = stringResource(placementLabel(group.defaultPlacementKind))
                    Text("$unit · $qty · $placement",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically) {
                        TextButton(enabled = enabled, onClick = { onDelete(group) },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                            Text(stringResource(Res.string.oc_delete))
                        }
                        TextButton(enabled = enabled, onClick = { onEdit(group) }) {
                            Text(stringResource(Res.string.p8a_price_change))
                        }
                    }
                    if (group.uuid != groups.lastOrNull()?.uuid) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        } },
        confirmButton = { Button(enabled = enabled, onClick = onCreate) { Text(stringResource(Res.string.price_new_group_action)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.oc_close)) } }
    )
}

@Composable
internal fun PriceGroupEditorDialog(
    editor: PriceGroupEditor, enabled: Boolean, pending: Boolean, error: StringResource?,
    onChange: (PriceGroupEditor) -> Unit, onDismiss: () -> Unit, onSubmit: () -> Unit
) {
    var confirmDiscard by remember { mutableStateOf(false) }
    val requestDismiss = {
        if (!pending) {
            if (editor.draft != editor.initial) confirmDiscard = true else onDismiss()
        }
    }
    if (confirmDiscard) {
        CatalogConfirmation(stringResource(Res.string.price_discard_title), stringResource(Res.string.price_discard_group_hint), stringResource(Res.string.work_discard),
            onDismiss, { confirmDiscard = false })
        return
    }
    val draft = editor.draft
    val validation = draft.validationProblem()?.label()
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    fun change(value: PriceGroupDraft) = onChange(editor.copy(draft = value))
    AlertDialog(
        onDismissRequest = requestDismiss,
        title = { Text(if (editor.original == null) stringResource(Res.string.price_new_group) else stringResource(Res.string.price_edit_group)) },
        text = { Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = draft.name, onValueChange = { change(draft.copy(name = it)) },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences, imeAction = ImeAction.Next), label = { Text(stringResource(Res.string.price_required_name)) }, singleLine = true, enabled = enabled,
                isError = error == Res.string.price_duplicate_group || draft.name.isBlank(),
                modifier = Modifier.fillMaxWidth().then(formFieldFocusModifier()).focusRequester(focusRequester))
            CatalogUnitField(draft.defaultUnit, PriceCatalogRules.standardUnits, enabled,
                label = stringResource(Res.string.price_default_unit)) { change(draft.copy(defaultUnit = it)) }
            CatalogChoice(stringResource(Res.string.price_default_quantity), stringResource(draft.defaultQuantityMode.resource), QuantityMode.entries, { stringResource(it.resource) },
                { change(draft.copy(defaultQuantityMode = it)) }, enabled)
            CatalogChoice(stringResource(Res.string.price_default_placement), stringResource(placementLabel(draft.defaultPlacementKind)), PlacementKind.entries, { stringResource(placementLabel(it)) },
                { change(draft.copy(defaultPlacementKind = it)) }, enabled)
            Text(stringResource(Res.string.price_defaults_hint),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(Res.string.price_future_measurements), style = MaterialTheme.typography.bodySmall)
            validation?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        } },
        confirmButton = { Button(enabled = enabled && validation == null, onClick = onSubmit) {
            Text(if (pending) stringResource(Res.string.p5b_saving_measurement) else stringResource(Res.string.oc_save))
        } },
        dismissButton = { TextButton(enabled = !pending, onClick = requestDismiss) { Text(stringResource(Res.string.p5d_cancel)) } }
    )
}

@Composable
private fun CatalogUnitField(
    value: String, options: List<String>, enabled: Boolean, modifier: Modifier = Modifier,
    label: String = stringResource(Res.string.price_required_unit), onChange: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedTextField(value = value, onValueChange = onChange, label = { Text(label) },
            singleLine = true, enabled = enabled, modifier = Modifier.fillMaxWidth().then(formFieldFocusModifier()).then(modifier),
            trailingIcon = { IconButton(enabled = enabled, onClick = { expanded = true }) { Icon(Icons.Default.ArrowDropDown, label) } })
        CeilingsPopupMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }) {
            options.forEach { option -> DropdownMenuItem(text = { Text(displayUnitLabel(option)) },
                onClick = { expanded = false; onChange(option) }) }
        }
    }
}

@Composable
private fun <T> CatalogChoice(
    label: String, value: String, options: List<T>, name: @Composable (T) -> String, onSelect: (T) -> Unit,
    enabled: Boolean, modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Box(Modifier.fillMaxWidth()) {
            OutlinedButton(enabled = enabled, onClick = { expanded = true }, modifier = Modifier.fillMaxWidth().then(modifier)) {
                Text(value, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Default.ArrowDropDown, null, Modifier.size(18.dp))
            }
            CeilingsPopupMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }) {
                options.forEach { option -> DropdownMenuItem(text = { Text(name(option)) },
                    onClick = { expanded = false; onSelect(option) }) }
            }
        }
    }
}

@Composable
private fun CatalogConfirmation(
    title: String, text: String, confirm: String, onConfirm: () -> Unit, onCancel: () -> Unit, enabled: Boolean = true
) {
    AlertDialog(onDismissRequest = onCancel, title = { Text(title) }, text = { Text(text) },
        confirmButton = { TextButton(enabled = enabled, onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(Res.string.price_continue_edit)) } })
}

@Composable
private fun CatalogValidation.label(): String = stringResource(catalogValidationResource(this))

internal fun catalogValidationResource(problem: CatalogValidation) = when (problem) {
    CatalogValidation.GROUP_NAME -> Res.string.price_missing_group_name
    CatalogValidation.ITEM_TITLE -> Res.string.price_missing_item_title
    CatalogValidation.GROUP -> Res.string.price_missing_group
    CatalogValidation.GROUP_DELETED -> Res.string.price_group_deleted
    CatalogValidation.UNIT -> Res.string.price_missing_unit
    CatalogValidation.AREA_UNIT -> Res.string.price_expected_area_unit
    CatalogValidation.LENGTH_UNIT -> Res.string.price_expected_length_unit
    CatalogValidation.AMOUNT -> Res.string.price_invalid_amount
}

private val QuantityMode.resource get() = when (this) {
    QuantityMode.MANUAL -> Res.string.price_mode_manual
    QuantityMode.CEILING_AREA -> Res.string.price_mode_area
    QuantityMode.CEILING_PERIMETER -> Res.string.price_mode_perimeter
    QuantityMode.ENTERED_LENGTH -> Res.string.price_mode_length
}
