package com.andreyceilings.shared.settings

import com.andreyceilings.shared.measurement.measurementFieldFocusModifier
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.estimate.*
import com.andreyceilings.shared.profile.IssuerFields
import com.andreyceilings.shared.resources.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

@Composable
internal fun NumberingSettings(store: DocumentSettingsStore?, onEdit: (Boolean, Boolean) -> Unit) {
    LoadDocumentEditor(store, {
        val session = checkNotNull(store)
        session.numbering.load() to session.profiles.currentFields()
    }) { (initial, issuer) ->
        NumberingForm(checkNotNull(store), initial, issuer, onEdit)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NumberingForm(store: DocumentSettingsStore, initial: NumberingEditorState, issuer: IssuerFields, onEdit: (Boolean, Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    val date = remember { EstimateNumbering.issueDate(Clock.System.now().toEpochMilliseconds(), TimeZone.currentSystemDefault()) }
    var saved by remember { mutableStateOf(initial) }
    var policy by remember { mutableStateOf(initial.policy) }
    var options by remember { mutableStateOf(initial.options) }
    var template by remember { mutableStateOf(TextFieldValue(initial.policy.template)) }
    var separate by remember { mutableStateOf(initial.policy.consolidatedTemplate != null) }
    var consolidatedTemplate by remember { mutableStateOf(TextFieldValue(initial.policy.consolidatedTemplate ?: initial.policy.template)) }
    var width by remember { mutableStateOf(initial.policy.sequenceWidth.toString()) }
    var individualFloor by remember { mutableStateOf("") }
    var consolidatedFloor by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Map<EstimateType, List<List<String>>>?>(null) }
    var previewReady by remember { mutableStateOf(false) }
    var minimum by remember { mutableStateOf<Map<EstimateType, Long>?>(null) }
    var validatedCandidate by remember { mutableStateOf<Pair<NumberingEditorState, Map<EstimateType, Long>>?>(null) }
    var presetsOpen by remember { mutableStateOf(false) }

    val candidate = NumberingEditorState(policy.copy(template = template.text,
        consolidatedTemplate = consolidatedTemplate.text.takeIf { separate }, sequenceWidth = width.toIntOrNull() ?: 0), options)
    val floors = buildMap {
        if (individualFloor.isNotEmpty()) put(EstimateType.INDIVIDUAL, individualFloor.toLongOrNull() ?: 0)
        if (policy.mode == EstimateCounterMode.INDEPENDENT && consolidatedFloor.isNotEmpty())
            put(EstimateType.CONSOLIDATED, consolidatedFloor.toLongOrNull() ?: 0)
    }
    val resolvedIndividual = options.individual.resolve(policy.individualPrefix, issuer)
    val resolvedConsolidated = options.consolidated.resolve(policy.consolidatedPrefix, issuer)
    val prefixIssue = when {
        resolvedIndividual == null || resolvedConsolidated == null -> Res.string.p8b_number_missing_initials
        resolvedIndividual.equals(resolvedConsolidated, ignoreCase = true) -> Res.string.p8b_number_duplicate_prefix
        else -> null
    }
    val samePolicyAsSaved = candidate == saved
    val dirty = !samePolicyAsSaved || floors.isNotEmpty()
    SideEffect { onEdit(dirty, busy) }
    DisposableEffect(Unit) { onDispose { onEdit(false, false) } }
    LaunchedEffect(candidate, floors) {
        previewReady = false
        preview = null
        minimum = null
        validatedCandidate = null
        delay(150)
        if (prefixIssue == null) {
            runEditorAction({
                val result = store.read {
                    val min = store.numbering.minimumNext(candidate, date)
                    val examples = if (min != null && floors.all { (type, value) -> value >= min.getValue(type) })
                        store.numbering.preview(candidate, date, floors) else null
                    min to examples
                }
                minimum = result.first
                preview = result.second
                validatedCandidate = candidate to floors
            }) {}
        }
        previewReady = true
    }

    SettingsCard(Res.string.p8b_number_counter_heading) {
        Text(stringResource(Res.string.p8b_number_counter_help), style = MaterialTheme.typography.bodySmall)
        EditorToggle(Res.string.p8b_common_counter, policy.mode == EstimateCounterMode.COMMON, !busy) {
            policy = policy.copy(mode = if (it) EstimateCounterMode.COMMON else EstimateCounterMode.INDEPENDENT)
        }
    }
    SettingsCard(Res.string.p8b_number_prefix_heading) {
        Text(stringResource(Res.string.p8b_number_prefix_help), style = MaterialTheme.typography.bodySmall)
        PrefixEditor(Res.string.p8b_individual_prefix, policy.individualPrefix, options.individual, busy, resolvedIndividual,
            { policy = policy.copy(individualPrefix = it) }, { options = options.copy(individual = it) })
        PrefixEditor(Res.string.p8b_consolidated_prefix, policy.consolidatedPrefix, options.consolidated, busy, resolvedConsolidated,
            { policy = policy.copy(consolidatedPrefix = it) }, { options = options.copy(consolidated = it) })
        prefixIssue?.let { SettingsStatus(stringResource(it)) }
    }
    SettingsCard(Res.string.p8b_number_template_heading) {
        Text(stringResource(Res.string.p8b_number_template_help), style = MaterialTheme.typography.bodySmall)
        Box {
            OutlinedButton(onClick = { presetsOpen = true }, enabled = !busy) { Text(stringResource(Res.string.p8b_preset)) }
            DropdownMenu(presetsOpen, onDismissRequest = { presetsOpen = false }) {
                (listOf(STANDARD_ESTIMATE_TEMPLATE, "{prefix}/{yearShort}/{sequence}",
                    "{year}-{month}-{prefix}-{sequence}") + options.presets).distinct().forEach {
                    DropdownMenuItem(text = { Text(it) }, onClick = {
                        template = TextFieldValue(it, TextRange(it.length))
                        presetsOpen = false
                    })
                }
            }
        }
        TemplateEditor(Res.string.p8b_template, template, busy) { template = it }
        TextButton(enabled = !busy && template.text !in options.presets && options.presets.size < 12 &&
            EstimateNumbering.validatePublic(EstimateNumberPolicy(template = template.text)).isEmpty(),
            onClick = { options = options.copy(presets = options.presets + template.text) }) {
            Text(stringResource(Res.string.p8b_keep_preset))
        }
        EditorToggle(Res.string.p8b_separate_template, separate, !busy) { separate = it }
        if (separate) TemplateEditor(Res.string.p8b_consolidated_template, consolidatedTemplate, busy) { consolidatedTemplate = it }
        NumberingDigits(width, Res.string.p8b_min_width, !busy, 2) { width = it }
    }
    SettingsCard(Res.string.p8b_floor) {
        Text(stringResource(Res.string.p8b_number_floor_help), style = MaterialTheme.typography.bodySmall)
        val currentMinimum = minimum.takeIf { validatedCandidate == (candidate to floors) }
        NumberingDigits(individualFloor, if (policy.mode == EstimateCounterMode.COMMON) Res.string.p8b_common_counter else Res.string.p8b_individual,
            !busy, 19, currentMinimum?.get(EstimateType.INDIVIDUAL)) { individualFloor = it }
        if (policy.mode == EstimateCounterMode.INDEPENDENT)
            NumberingDigits(consolidatedFloor, Res.string.p8b_consolidated, !busy, 19, currentMinimum?.get(EstimateType.CONSOLIDATED)) { consolidatedFloor = it }
    }
    preview?.takeIf { validatedCandidate == (candidate to floors) }?.let { examples ->
        SettingsCard(Res.string.p8b_number_examples) { NumberExamples(examples, 0) }
        SettingsCard(Res.string.p8b_next_year) { NumberExamples(examples, 1) }
    }
    if (previewReady && preview == null && prefixIssue == null && minimum == null) SettingsStatus(stringResource(Res.string.p8b_number_error))
    if (failed) SettingsStatus(stringResource(Res.string.p8b_save_failed))
    Button(enabled = dirty && !busy && preview != null && validatedCandidate == (candidate to floors), onClick = {
        busy = true
        failed = false
        scope.launch {
            try {
                runEditorAction({
                    check(store.write { store.numbering.save(candidate, saved, date, floors) })
                    saved = store.read(store.numbering::load)
                    policy = saved.policy
                    individualFloor = ""
                    consolidatedFloor = ""
                }) { failed = true }
            } finally { busy = false }
        }
    }) { Text(stringResource(Res.string.oc_save)) }
}

@Composable
private fun NumberExamples(examples: Map<EstimateType, List<List<String>>>, year: Int) {
    for (type in EstimateType.entries) {
        Text(stringResource(if (type == EstimateType.INDIVIDUAL) Res.string.p8b_individual else Res.string.p8b_consolidated),
            style = MaterialTheme.typography.labelLarge)
        examples.getValue(type)[year].forEach { Text(it) }
    }
}

@Composable
private fun PrefixEditor(label: StringResource, prefix: String, source: PrefixSource, busy: Boolean, resolved: String?,
    changePrefix: (String) -> Unit, changeSource: (PrefixSource) -> Unit) {
    Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
    EditorToggle(Res.string.p8b_initials, source.useInitials, !busy) { changeSource(source.copy(useInitials = it)) }
    OutlinedTextField(if (source.useInitials) source.extra else prefix, { value ->
        if (source.useInitials && value.length <= 18) changeSource(source.copy(extra = value))
        else if (!source.useInitials && value.length <= 20) changePrefix(value)
    }, Modifier.fillMaxWidth().then(measurementFieldFocusModifier()), label = { Text(stringResource(if (source.useInitials) Res.string.p8b_prefix_extra else label)) },
        enabled = !busy, singleLine = true)
    if (source.useInitials && resolved != null) Text(stringResource(Res.string.p8b_number_resolved_prefix, resolved),
        style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun NumberingDigits(value: String, label: StringResource, enabled: Boolean, limit: Int, minimum: Long? = null, onChange: (String) -> Unit) {
    val invalid = minimum != null && value.isNotEmpty() && (value.toLongOrNull() ?: 0L) < minimum
    OutlinedTextField(value, { if (it.length <= limit && it.all { char -> char in '0'..'9' }) onChange(it) },
        Modifier.fillMaxWidth().then(measurementFieldFocusModifier()), enabled = enabled, singleLine = true, isError = invalid,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), label = { Text(stringResource(label)) },
        supportingText = if (minimum != null) {{ Text(stringResource(if (invalid) Res.string.p8b_number_floor_invalid else Res.string.p8b_number_floor_minimum, minimum)) }} else null)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateEditor(label: StringResource, value: TextFieldValue, busy: Boolean, update: (TextFieldValue) -> Unit) {
    OutlinedTextField(value, { if (it.text.length <= 96) update(it) }, Modifier.fillMaxWidth().then(measurementFieldFocusModifier()),
        enabled = !busy, singleLine = true, label = { Text(stringResource(label)) })
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("prefix" to Res.string.p8b_token_prefix, "year" to Res.string.p8b_token_year,
            "yearShort" to Res.string.p8b_token_short_year, "month" to Res.string.p8b_token_month,
            "day" to Res.string.p8b_token_day, "sequence" to Res.string.p8b_token_sequence).forEach { (token, label) ->
            val insertion = "{$token}"
            TextButton(enabled = !busy && value.text.length - value.selection.length + insertion.length <= 96, onClick = {
                val start = value.selection.min
                val text = value.text.replaceRange(start, value.selection.max, insertion)
                update(TextFieldValue(text, TextRange(start + insertion.length)))
            }) { Text(stringResource(label)) }
        }
    }
}
