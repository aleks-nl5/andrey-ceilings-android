package com.andreyceilings.shared.settings

import com.andreyceilings.shared.input.formFieldFocusModifier
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import com.andreyceilings.shared.ui.ContextFeedbackIcon
import com.andreyceilings.shared.ui.ContextFeedbackKind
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
    var saved by store.drafts.rememberState("numbering.saved") { initial }
    var policy by store.drafts.rememberState("numbering.policy") { initial.policy }
    var options by store.drafts.rememberState("numbering.options") { initial.options }
    var template by store.drafts.rememberState("numbering.template") { TextFieldValue(initial.policy.template) }
    var separate by store.drafts.rememberState("numbering.separate") { initial.policy.consolidatedTemplate != null }
    var consolidatedTemplate by store.drafts.rememberState("numbering.consolidatedTemplate") { TextFieldValue(initial.policy.consolidatedTemplate ?: initial.policy.template) }
    var width by store.drafts.rememberState("numbering.width") { initial.policy.sequenceWidth.toString() }
    var individualFloor by store.drafts.rememberState("numbering.individualFloor") { "" }
    var consolidatedFloor by store.drafts.rememberState("numbering.consolidatedFloor") { "" }
    var busy by remember { mutableStateOf(false) }
    var failed by store.drafts.rememberState("numbering.failed") { false }
    var preview by remember { mutableStateOf<Map<EstimateType, List<List<String>>>?>(null) }
    var previewReady by remember { mutableStateOf(false) }
    var minimum by remember { mutableStateOf<Map<EstimateType, Long>?>(null) }
    var minimumFor by remember { mutableStateOf<NumberingEditorState?>(null) }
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
    fun prefixValid(value: String?) = value != null && EstimateNumbering.validatePublic(EstimateNumberPolicy(prefix = value)).isEmpty()
    val duplicate = resolvedIndividual != null && resolvedIndividual.equals(resolvedConsolidated, ignoreCase = true)
    fun prefixError(value: String?, source: PrefixSource): StringResource? = when {
        value == null -> Res.string.p8b_number_missing_initials
        !prefixValid(value) || source.useInitials && !source.extra.matches(Regex("[\\p{L}\\p{Nd}_-]{0,18}")) -> Res.string.p8b_number_prefix_invalid
        duplicate -> Res.string.p8b_number_duplicate_prefix
        else -> null
    }
    val individualError = prefixError(resolvedIndividual, options.individual)
    val consolidatedError = prefixError(resolvedConsolidated, options.consolidated)
    val prefixIssue = individualError ?: consolidatedError
    fun templateValid(value: String, prefix: String?) = EstimateNumbering.validatePublic(
        EstimateNumberPolicy(template = value, prefix = prefix?.takeIf(::prefixValid) ?: "A")
    ).isEmpty()
    val templateError = !templateValid(template.text, resolvedIndividual) ||
        !separate && !templateValid(template.text, resolvedConsolidated)
    val consolidatedTemplateError = separate && !templateValid(consolidatedTemplate.text, resolvedConsolidated)
    val widthError = (width.toIntOrNull() ?: 0) !in 1..12
    val samePolicyAsSaved = candidate == saved
    val dirty = !samePolicyAsSaved || floors.isNotEmpty()
    SideEffect { onEdit(dirty, busy) }
    DisposableEffect(Unit) { onDispose { onEdit(false, false) } }
    LaunchedEffect(candidate, floors) {
        previewReady = false
        preview = null
        validatedCandidate = null
        delay(150)
        if (prefixIssue == null && !templateError && !consolidatedTemplateError && !widthError) {
            runEditorAction({
                val result = store.read {
                    val min = store.numbering.minimumNext(candidate, date)
                    val examples = if (min != null && floors.all { (type, value) -> value >= min.getValue(type) })
                        store.numbering.preview(candidate, date, floors) else null
                    min to examples
                }
                minimum = result.first
                minimumFor = candidate
                preview = result.second
                validatedCandidate = candidate to floors
            }) {}
        }
        previewReady = true
    }

    SettingsCard(Res.string.p8b_number_counter_heading) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                EditorToggle(Res.string.p8b_common_counter, policy.mode == EstimateCounterMode.COMMON, !busy) {
                    policy = policy.copy(mode = if (it) EstimateCounterMode.COMMON else EstimateCounterMode.INDEPENDENT)
                }
            }
            NumberHelp(stringResource(Res.string.p8b_number_counter_help))
        }
    }
    SettingsCard(Res.string.p8b_number_prefix_heading) {
        PrefixEditor(Res.string.p8b_individual_prefix, policy.individualPrefix, options.individual, busy, resolvedIndividual, individualError,
            { policy = policy.copy(individualPrefix = it) }, { options = options.copy(individual = it) })
        PrefixEditor(Res.string.p8b_consolidated_prefix, policy.consolidatedPrefix, options.consolidated, busy, resolvedConsolidated, consolidatedError,
            { policy = policy.copy(consolidatedPrefix = it) }, { options = options.copy(consolidated = it) })
    }
    SettingsCard(Res.string.p8b_number_template_heading) {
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
        TemplateEditor(Res.string.p8b_template, template, busy, templateError) { template = it }
        TextButton(enabled = !busy && template.text !in options.presets && options.presets.size < 12 &&
            EstimateNumbering.validatePublic(EstimateNumberPolicy(template = template.text)).isEmpty(),
            onClick = { options = options.copy(presets = options.presets + template.text) }) {
            Text(stringResource(Res.string.p8b_keep_preset))
        }
        EditorToggle(Res.string.p8b_separate_template, separate, !busy) { separate = it }
        if (separate) TemplateEditor(Res.string.p8b_consolidated_template, consolidatedTemplate, busy, consolidatedTemplateError) { consolidatedTemplate = it }
        NumberingDigits(width, Res.string.p8b_min_width, !busy, 2, widthField = true) { width = it }
    }
    SettingsCard(Res.string.p8b_floor) {
        val currentMinimum = minimum.takeIf { minimumFor == candidate }
        NumberingDigits(individualFloor, if (policy.mode == EstimateCounterMode.COMMON) Res.string.p8b_common_counter else Res.string.p8b_individual,
            !busy, 19, currentMinimum?.get(EstimateType.INDIVIDUAL)) { individualFloor = it }
        if (policy.mode == EstimateCounterMode.INDEPENDENT)
            NumberingDigits(consolidatedFloor, Res.string.p8b_consolidated, !busy, 19, currentMinimum?.get(EstimateType.CONSOLIDATED)) { consolidatedFloor = it }
    }
    preview?.takeIf { validatedCandidate == (candidate to floors) }?.let { examples ->
        SettingsCard(Res.string.p8b_number_examples) { NumberExamples(examples, 0) }
        SettingsCard(Res.string.p8b_next_year) { NumberExamples(examples, 1) }
    }
    if (previewReady && preview == null && prefixIssue == null && !templateError && !consolidatedTemplateError && !widthError && (minimum == null || minimumFor != candidate))
        NumberHelp(stringResource(Res.string.p8b_number_error), true)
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
private fun NumberHelp(message: String, error: Boolean = false) {
    ContextFeedbackIcon(message, message, if (error) ContextFeedbackKind.ERROR else ContextFeedbackKind.HELP)
}

@Composable
private fun PrefixEditor(label: StringResource, prefix: String, source: PrefixSource, busy: Boolean, resolved: String?,
    error: StringResource?, changePrefix: (String) -> Unit, changeSource: (PrefixSource) -> Unit) {
    EditorToggle(Res.string.p8b_initials, source.useInitials, !busy) {
        val extra = if (!it && !source.extra.matches(Regex("[\\\\p{L}\\\\p{Nd}_-]{0,18}"))) "" else source.extra
        changeSource(source.copy(useInitials = it, extra = extra))
    }
    val help = buildString {
        append(stringResource(Res.string.p8b_number_prefix_help))
        if (source.useInitials) {
            appendLine()
            append(stringResource(Res.string.p8b_prefix_extra))
            if (resolved != null) {
                appendLine()
                append(stringResource(Res.string.p8b_number_resolved_prefix, resolved))
            }
        }
        error?.let { appendLine(); append(stringResource(it)) }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(if (source.useInitials) source.extra else prefix, { value ->
            if (source.useInitials && value.length <= 18) changeSource(source.copy(extra = value))
            else if (!source.useInitials && value.length <= 20) changePrefix(value)
        }, Modifier.weight(1f).then(formFieldFocusModifier()), label = { Text(stringResource(label)) },
            enabled = !busy, singleLine = true, isError = error != null,
            placeholder = if (source.useInitials) {{ Text(stringResource(Res.string.p8b_prefix_extra)) }} else null)
        NumberHelp(help, error != null)
    }
}

@Composable
private fun NumberingDigits(value: String, label: StringResource, enabled: Boolean, limit: Int,
    minimum: Long? = null, widthField: Boolean = false, onChange: (String) -> Unit) {
    val parsed = value.toLongOrNull()
    val invalid = if (widthField) parsed == null || parsed !in 1L..12L
        else value.isNotEmpty() && (parsed == null || parsed <= 0L || minimum != null && parsed < minimum)
    val help = if (widthField) stringResource(Res.string.p8b_number_width_help)
        else listOfNotNull(stringResource(Res.string.p8b_number_floor_help), minimum?.let {
            stringResource(if (invalid) Res.string.p8b_number_floor_invalid else Res.string.p8b_number_floor_minimum, it)
        }).joinToString("\n")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(value, { if (it.length <= limit && it.all { char -> char in '0'..'9' }) onChange(it) },
            Modifier.weight(1f).then(formFieldFocusModifier()), enabled = enabled, singleLine = true, isError = invalid,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), label = { Text(stringResource(label)) })
        NumberHelp(help, invalid)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateEditor(label: StringResource, value: TextFieldValue, busy: Boolean, invalid: Boolean, update: (TextFieldValue) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(value, { if (it.text.length <= 96) update(it) }, Modifier.weight(1f).then(formFieldFocusModifier()),
            enabled = !busy, singleLine = true, isError = invalid, label = { Text(stringResource(label)) })
        NumberHelp(stringResource(if (invalid) Res.string.p8b_number_template_invalid else Res.string.p8b_number_template_help), invalid)
    }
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
