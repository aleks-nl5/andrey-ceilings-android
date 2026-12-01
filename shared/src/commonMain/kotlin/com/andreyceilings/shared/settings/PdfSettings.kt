package com.andreyceilings.shared.settings

import com.andreyceilings.shared.measurement.measurementFieldFocusModifier
import com.andreyceilings.shared.theme.LocalPaletteEnvironment
import com.andreyceilings.shared.ui.ContextFeedbackIcon
import com.andreyceilings.shared.ui.ContextFeedbackKind
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.estimate.*
import com.andreyceilings.shared.measurement.DrawingPoint
import com.andreyceilings.shared.measurement.MeasurementDrawingContour
import com.andreyceilings.shared.money.LocalBaseEstimateCurrency
import com.andreyceilings.shared.money.LocalEstimateMoneyFormat
import com.andreyceilings.shared.resources.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

internal val LocalPdfDefaults = staticCompositionLocalOf { PdfDefaults() }

@Composable
internal fun PdfSettings(store: DocumentSettingsStore?, onEdit: (Boolean, Boolean) -> Unit) {
    LoadDocumentEditor(store, {
        val session = checkNotNull(store)
        session.preferences.load().pdf to session.profiles.current().documentIssuer()
    }) { (defaults, issuer) -> PdfForm(checkNotNull(store), defaults, issuer, onEdit) }
}

@Composable
private fun PdfForm(store: DocumentSettingsStore, initial: PdfDefaults, issuer: DocumentIssuer,
    onEdit: (Boolean, Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    var saved by store.drafts.state("pdf.saved") { initial }
    var draft by store.drafts.state("pdf.draft") { initial }
    var accent by store.drafts.state("pdf.accent") { initial.accentHex() }
    var busy by remember { mutableStateOf(false) }
    var failed by store.drafts.state("pdf.failed") { false }
    var consolidated by store.drafts.state("pdf.consolidated") { false }
    var fullPreview by store.drafts.state("pdf.fullPreview") { false }
    val custom = draft.accentMode == PdfAccentMode.CUSTOM
    val dirty = saved != draft || (custom && accent != draft.accentHex())
    val validAccent = !custom || (accent.length == 6 && accent.toIntOrNull(16) == draft.accentRgb)
    SideEffect { onEdit(dirty, busy) }
    DisposableEffect(Unit) { onDispose { onEdit(false, false) } }

    SettingsCard {
        PdfAppearanceEditor(draft, accent, !busy, onAccent = {
            accent = it.uppercase()
            if (it.length == 6) it.toIntOrNull(16)?.let { color -> draft = draft.copy(accentRgb = color) }
        }, onChange = { draft = it })
    }
    SettingsCard(Res.string.p8b_pdf_terms_defaults) {
        EstimateDocumentSection.entries.filter { it.editable }.forEach { section ->
            key(section) {
                val term = draft.term(section)
                EditorToggle(section.label, term.enabled, !busy) {
                    draft = draft.withTerm(section, term.copy(enabled = it))
                }
                OutlinedTextField(term.text, { value ->
                    if (value.length <= PDF_TERM_MAX_LENGTH) draft = draft.withTerm(section, term.copy(text = value))
                }, Modifier.fillMaxWidth().then(measurementFieldFocusModifier()), enabled = !busy && term.enabled,
                    label = { Text(stringResource(section.label)) }, minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            }
        }
    }
    SettingsCard(Res.string.p8b_pdf_settings_preview) {
        EditorToggle(Res.string.p8b_consolidated, consolidated, !busy) { consolidated = it }
        PdfDemo(draft, issuer, consolidated, fullPreview, { fullPreview = false }) { fullPreview = true }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = {
            draft = PdfDefaults()
            accent = draft.accentHex()
        }, enabled = !busy && (draft != PdfDefaults() || !validAccent)) {
            Text(stringResource(Res.string.p8b_pdf_reset))
        }
        Button(onClick = {
            busy = true
            failed = false
            scope.launch {
                try {
                    runEditorAction({
                        check(store.write { store.preferences.savePdf(saved, draft) })
                        saved = draft
                    }) { failed = true }
                } finally { busy = false }
            }
        }, enabled = !busy && dirty && validAccent) { Text(stringResource(Res.string.oc_save)) }
    }
    if (failed) SettingsStatus(stringResource(Res.string.p8b_save_failed))
}

@Composable
internal fun PdfAppearanceEditor(pdf: PdfDefaults, accent: String, enabled: Boolean,
    onAccent: (String) -> Unit, onChange: (PdfDefaults) -> Unit) {
    SettingsChoiceField(pdf.language, listOf("uk"), Res.string.p8b_pdf_language,
        label = { stringResource(Res.string.language_ukrainian) }, enabled = enabled) { onChange(pdf.copy(language = it)) }
    EditorToggle(Res.string.p8b_logo, pdf.logo, enabled) { onChange(pdf.copy(logo = it)) }
    if (pdf.logo) {
        SettingsChoiceField(pdf.logoAlignment, PdfLogoAlignment.entries, Res.string.p8b_pdf_alignment,
            label = { stringResource(when (it) {
                PdfLogoAlignment.LEFT -> Res.string.p8b_left
                PdfLogoAlignment.CENTER -> Res.string.p8b_center
                PdfLogoAlignment.RIGHT -> Res.string.p8b_right
                PdfLogoAlignment.BETWEEN -> Res.string.p8b_pdf_logo_between
            }) }, enabled = enabled) { onChange(pdf.copy(logoAlignment = it)) }
        SettingsChoiceField(pdf.logoSize, PdfLogoSize.entries, Res.string.p8b_pdf_logo_size,
            label = { stringResource(when (it) {
                PdfLogoSize.SMALL -> Res.string.p8b_small
                PdfLogoSize.MEDIUM -> Res.string.p8b_medium
                PdfLogoSize.LARGE -> Res.string.p8b_large
            }) }, enabled = enabled) { onChange(pdf.copy(logoSize = it)) }
    }
    EditorToggle(Res.string.p8b_pdf_person, pdf.person, enabled) { onChange(pdf.copy(person = it)) }
    EditorToggle(Res.string.p8b_company, pdf.company, enabled) { onChange(pdf.copy(company = it)) }
    EditorToggle(Res.string.p8b_pdf_contacts, pdf.contacts, enabled) { onChange(pdf.copy(contacts = it)) }
    EditorToggle(Res.string.p8b_pdf_legal, pdf.legal, enabled) { onChange(pdf.copy(legal = it)) }
    EditorToggle(Res.string.p8b_pdf_bank, pdf.bank, enabled) { onChange(pdf.copy(bank = it)) }
    EditorToggle(Res.string.p8b_signature, pdf.signature, enabled) { onChange(pdf.copy(signature = it)) }
    SettingsChoiceField(pdf.branding, PdfBrandingMode.entries, Res.string.p8b_pdf_branding,
        label = { stringResource(when (it) {
            PdfBrandingMode.OFF -> Res.string.p8b_pdf_brand_off
            PdfBrandingMode.MINIMAL -> Res.string.p8b_pdf_brand_minimal
            PdfBrandingMode.FIRM -> Res.string.p8b_pdf_brand_firm
        }) }, enabled = enabled) { onChange(pdf.copy(branding = it)) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.weight(1f)) {
    SettingsChoiceField(pdf.accentMode, PdfAccentMode.entries, Res.string.p8b_pdf_color_mode,
        label = { stringResource(when (it) {
            PdfAccentMode.PALETTE -> Res.string.p8b_pdf_palette_mode
            PdfAccentMode.CUSTOM -> Res.string.p8b_pdf_custom_mode
            PdfAccentMode.MONOCHROME -> Res.string.p8b_monochrome
        }) }, enabled = enabled) { onChange(pdf.withAccentMode(it)) }
    }
    val help = stringResource(if (pdf.accentMode == PdfAccentMode.PALETTE) Res.string.p8b_pdf_palette_help else Res.string.p8b_pdf_custom_help)
    ContextFeedbackIcon(help, help, ContextFeedbackKind.HELP)
    }
    if (pdf.accentMode == PdfAccentMode.CUSTOM) {
        PdfAccentSwatches(pdf.accentRgb, enabled) { onAccent(it.toString(16).uppercase().padStart(6, '0')) }
        val invalid = accent.length != 6
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(accent, { input ->
            if (input.length <= 6 && input.all { it in '0'..'9' || it.lowercaseChar() in 'a'..'f' }) onAccent(input)
        }, Modifier.weight(1f).then(measurementFieldFocusModifier()), enabled = enabled, singleLine = true, isError = invalid,
            label = { Text(stringResource(Res.string.p8b_pdf_accent)) })
        val message = stringResource(Res.string.p8b_pdf_accent_invalid)
        ContextFeedbackIcon(message, message, if (invalid) ContextFeedbackKind.ERROR else ContextFeedbackKind.HELP)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PdfAccentSwatches(selected: Int, enabled: Boolean, onSelect: (Int) -> Unit) {
    val themeAccent = PdfDefaults().resolvedPalette(LocalPaletteEnvironment.current).accentRgb
    val choices = (listOf(0x23577d, 0x2d302e, 0xa77732, 0x24654e, 0x923b40, 0x535078, themeAccent)).distinct()
    Text(stringResource(Res.string.p8b_pdf_color_choices), style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { rgb ->
            val color = Color(0xff000000L or rgb.toLong())
            val description = stringResource(Res.string.p8b_pdf_color_choice, rgb.toString(16).uppercase().padStart(6, '0'))
            Box(Modifier.size(48.dp)
                .selectable(selected = rgb == selected, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(rgb) })
                .semantics { contentDescription = description },
                contentAlignment = Alignment.Center) {
                Box(Modifier.size(34.dp).background(color, CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape), contentAlignment = Alignment.Center) {
                    if (rgb == selected) Icon(Icons.Default.Check, null,
                        tint = if (color.luminance() > 0.4f) Color.Black else Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

internal fun PdfDefaults.accentHex() = accentRgb.toString(16).uppercase().padStart(6, '0')

@Composable
internal fun individualPdfLabels() = IndividualPdfLabels(
    stringResource(Res.string.p8b_pdf_work_heading), stringResource(Res.string.p6b_project),
    stringResource(Res.string.p8b_pdf_address), stringResource(Res.string.p8b_pdf_room),
    stringResource(Res.string.p8b_pdf_date), stringResource(Res.string.p8b_pdf_complete),
    stringResource(Res.string.p8b_pdf_partial), stringResource(Res.string.p8b_pdf_subtotal),
    stringResource(Res.string.p5d_discount), stringResource(Res.string.p8b_pdf_payable),
    stringResource(Res.string.p8b_pdf_omissions), listOf(stringResource(Res.string.p8b_pdf_position),
        stringResource(Res.string.p8b_pdf_unit), stringResource(Res.string.p8b_pdf_quantity)),
    stringResource(Res.string.p8b_pdf_area), stringResource(Res.string.p8b_pdf_perimeter),
    stringResource(Res.string.p8b_pdf_rounded_area), stringResource(Res.string.p8b_pdf_page),
    EstimateDocumentSection.entries.associateWith { stringResource(it.label) },
    brandText = stringResource(Res.string.p8b_pdf_brand_text),
    brandSlogan = stringResource(Res.string.p8b_pdf_brand_slogan),
    categorySubtotal = stringResource(Res.string.p8b_pdf_category_subtotal),
    summaryRoom = stringResource(Res.string.p8b_pdf_summary_room),
    summaryArea = stringResource(Res.string.p8b_pdf_summary_area),
)

@Composable
private fun PdfDemo(defaults: PdfDefaults, issuer: DocumentIssuer, consolidated: Boolean,
    fullscreen: Boolean, close: () -> Unit, open: () -> Unit) {
    val title = stringResource(Res.string.p8b_demo)
    val room = stringResource(Res.string.p8b_demo_room)
    val material = stringResource(Res.string.p8b_demo_material)
    val unit = stringResource(Res.string.p8b_square_meter)
    val currency = LocalBaseEstimateCurrency.current
    val document = remember(title, room, material, unit, currency, issuer) {
        val contour = MeasurementDrawingContour(listOf(DrawingPoint(0.0, 0.0), DrawingPoint(4000.0, 0.0),
            DrawingPoint(4000.0, 3550.0), DrawingPoint(0.0, 3550.0)), listOf("4,00", "3,55", "4,00", "3,55"), historical = false, measuredSides = true)
        val drawing = FrozenEstimateDocument.Drawing(contour, emptyList(), emptyList(), emptyList())
        FrozenEstimateDocument.demo(title, room, material, unit, currency, issuer, drawing)
    }
    val consolidatedDocument = remember(document) {
        ConsolidatedEstimateDocument(title, null, List(4) { ConsolidatedEstimateDocument.Section(document, null) },
            document.amounts.finalCents * 4, title = title, currency = currency, issuer = issuer)
    }
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val renderMutex = remember { Mutex() }
    val labels = ConsolidatedPdfLabels(title, stringResource(Res.string.p5d_revision_heading),
        stringResource(Res.string.p6b_project), stringResource(Res.string.p6b_address),
        stringResource(Res.string.p6b_subtotal), stringResource(Res.string.p6b_payable), stringResource(Res.string.p6b_discount))
    val options = DocumentPresentationOptions(listOf(EstimateDocumentSection.ROOM, EstimateDocumentSection.DRAWING),
        moneyColumnLabels = documentMoneyColumnLabels(), pdf = defaults.resolvedPalette(LocalPaletteEnvironment.current), previewOnly = true,
        documentLabels = individualPdfLabels(), moneyFormat = LocalEstimateMoneyFormat.current).withDefaultTerms()
    suspend fun pages() = renderMutex.withLock {
        withContext(Dispatchers.Default) {
            if (consolidated) layoutConsolidatedEstimateDocument(consolidatedDocument, options, measurer, labels)
            else layoutEstimateDocument(document, options, measurer)
        }
    }
    val thumbnail = key(options, document, consolidated) {
        val rendered by produceState<EstimateDocumentPages?>(null) {
            delay(200)
            runEditorAction({ value = pages() }) { value = null }
        }
        rendered
    }
    Box(Modifier.widthIn(max = 210.dp).fillMaxWidth().aspectRatio(595f / 842f), contentAlignment = Alignment.Center) {
        val rendered = thumbnail
        if (rendered != null) Canvas(Modifier.matchParentSize().clickable(onClick = open)) { rendered.drawPage(this, 0) }
        else CircularProgressIndicator()
    }
    TextButton(onClick = open, enabled = thumbnail != null) { Text(stringResource(Res.string.p8b_pdf_preview)) }
    if (fullscreen) EstimateDocumentPreviewDialog(load = { pages() }, layout = { it, _, _ -> it },
        onClose = close, allowPresentationEditing = false, presentationDefaults = defaults, demo = true)
}
