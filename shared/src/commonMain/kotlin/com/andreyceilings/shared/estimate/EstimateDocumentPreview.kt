package com.andreyceilings.shared.estimate

import com.andreyceilings.shared.localization.LocalEffectiveAppLanguage
import com.andreyceilings.shared.money.regionalMoneyFormat
import com.andreyceilings.shared.settings.LocalPdfDefaults
import com.andreyceilings.shared.settings.PdfAppearanceEditor
import com.andreyceilings.shared.settings.PdfDefaults
import com.andreyceilings.shared.settings.accentHex
import com.andreyceilings.shared.settings.EditorToggle
import com.andreyceilings.shared.theme.LocalPaletteEnvironment
import com.andreyceilings.shared.input.LocalMeasurementInputFocus
import com.andreyceilings.shared.input.MeasurementInputFocus
import com.andreyceilings.shared.input.formFieldFocusModifier

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Print
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.andreyceilings.shared.measurement.MeasurementElementsStore
import com.andreyceilings.shared.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch

enum class EstimateDocumentAction { SAVE, SHARE, PRINT }

enum class EstimateDocumentExportFailure(internal val label: StringResource) {
    CREATE(Res.string.p8b_pdf_error_export),
    SAVE(Res.string.pdf_save_failed),
    PARTIAL_SAVE(Res.string.pdf_save_partial),
    ALREADY_EXPORTING(Res.string.pdf_finish_save),
}

/** The host owns file permissions and system UI. Completion without a message includes cancellation. */
fun interface EstimateDocumentExporter {
    fun export(pages: EstimateDocumentPages, action: EstimateDocumentAction, onComplete: (EstimateDocumentExportFailure?) -> Unit)

    /** A chooser launch alone is insufficient to report observed selection of a share target. */
    fun exportWithShareConfirmation(
        pages: EstimateDocumentPages, action: EstimateDocumentAction, onComplete: (EstimateDocumentExportFailure?) -> Unit,
        onShareDispatched: () -> Unit
    ) = export(pages, action, onComplete)
}

val LocalEstimateDocumentExporter = staticCompositionLocalOf<EstimateDocumentExporter?> { null }

@Composable
internal fun EstimateDocumentPreview(
    store: MeasurementElementsStore,
    seriesUuid: String,
    revisionUuid: String,
    onClose: () -> Unit
) = key(store, seriesUuid, revisionUuid) {
    var snapshot by remember { mutableStateOf<Pair<SavedIndividualQuote, FrozenEstimateDocument>?>(null) }
    EstimateDocumentPreviewDialog(
        load = {
            checkNotNull(store.individualDocumentSnapshot(seriesUuid, revisionUuid)).also { snapshot = it }.second
        },
        layout = { document, options, measurer -> layoutEstimateDocument(document, options, measurer) },
        onClose = onClose,
        prepareExport = { action ->
            val (expected, document) = checkNotNull(snapshot)
            val verified = store.verifyIndividualExport(expected, document.currentAddress)
            if (action == EstimateDocumentAction.SHARE) {
                { complete -> store.markQuoteShareDispatched(verified, complete) }
            } else null
        }
    )
}

internal class EstimatePreviewLoadFailure(val label: StringResource) : IllegalStateException()

internal fun DocumentPresentationOptions.resolvePreviewPresentation(
    appLanguage: com.andreyceilings.shared.localization.AppLanguage,
    palette: com.andreyceilings.shared.theme.PaletteEnvironment,
    moneyFormat: com.andreyceilings.shared.money.EstimateMoneyFormat,
): DocumentPresentationOptions = copy(
    pdf = pdf.resolvedPalette(palette),
    language = pdf.language.resolve(appLanguage),
    moneyFormat = moneyFormat,
)

internal typealias EstimateShareDispatch = ((Boolean) -> Unit) -> Unit

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T : Any> EstimateDocumentPreviewDialog(
    load: suspend () -> T,
    layout: suspend (T, DocumentPresentationOptions, TextMeasurer) -> EstimateDocumentPages,
    onClose: () -> Unit,
    prepareExport: (suspend (EstimateDocumentAction) -> EstimateShareDispatch?)? = null,
    editRoomSections: Boolean = true,
    allowPresentationEditing: Boolean = true,
    presentationDefaults: PdfDefaults = LocalPdfDefaults.current,
    demo: Boolean = false,
) {
    val exporter = LocalEstimateDocumentExporter.current
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val renderMutex = remember { Mutex() }
    val shareConflict = Res.string.p5d_share_status_conflict
    val readFailed = Res.string.p8b_pdf_error_read
    val exportFailed = Res.string.p8b_pdf_error_export
    val moneyFormat = regionalMoneyFormat()
    val scope = rememberCoroutineScope()
    var document by remember { mutableStateOf<T?>(null) }
    var loading by remember { mutableStateOf(true) }
    var exporting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<StringResource?>(null) }
    var editor by remember { mutableStateOf(false) }
    var zoomed by remember { mutableStateOf(false) }
    val horizontalScroll = rememberScrollState()
    var options by remember {
        mutableStateOf(DocumentPresentationOptions(EstimateDocumentSection.entries.filter {
            if (editRoomSections) it != EstimateDocumentSection.ISSUER && it != EstimateDocumentSection.PHOTOS
            else false
        }, pdf = presentationDefaults).withDefaultTerms())
    }
    LaunchedEffect(Unit) {
        try {
            document = load()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: EstimatePreviewLoadFailure) {
            message = failure.label
        } catch (_: Exception) {
            message = readFailed
        } finally {
            loading = false
        }
    }
    // Key the result to the exact presentation so a previous layout cannot be exported.
    // Pagination and image/text preparation must not block the UI thread.
    val resolvedOptions = options.resolvePreviewPresentation(
        LocalEffectiveAppLanguage.current, LocalPaletteEnvironment.current, moneyFormat
    )
    val rendered = if (editor) null else document?.let { current ->
        key(current, resolvedOptions, measurer) {
            val result by produceState<Result<EstimateDocumentPages>?>(null) {
                try {
                    val presentation = PdfStrings(resolvedOptions.language).presentation(resolvedOptions)
                    value = Result.success(renderMutex.withLock {
                        withContext(Dispatchers.Default) { layout(current, presentation, measurer) }
                    })
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    value = Result.failure(failure)
                }
            }
            result
        }
    }
    val pages = rendered?.getOrNull()
    val rendering = document != null && !editor && rendered == null
    val currentPages by rememberUpdatedState(pages)
    Dialog(
        onDismissRequest = { if (!exporting) { if (editor) editor = false else onClose() } },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(if (editor) Res.string.p8b_pdf else Res.string.p8b_pdf_preview),
                        modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    if (document != null && !editor && allowPresentationEditing) {
                        TextButton(enabled = !exporting, onClick = { editor = true }) { Text(stringResource(Res.string.p8b_pdf_more_options)) }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PdfActionIcon(Icons.AutoMirrored.Filled.ArrowBack,
                        stringResource(if (editor) Res.string.pdf_back_to_preview else Res.string.pdf_back),
                        !exporting) { if (editor) editor = false else onClose() }
                    if (document != null && !editor) {
                        PdfActionIcon(if (zoomed) Icons.Default.ZoomOut else Icons.Default.ZoomIn,
                            stringResource(if (zoomed) Res.string.pdf_fit_width else Res.string.pdf_zoom_in),
                            !exporting) { zoomed = !zoomed }
                    }
                    Spacer(Modifier.weight(1f))
                    if (!editor && pages != null && pages.exportable && exporter != null) {
                        listOf(EstimateDocumentAction.SAVE, EstimateDocumentAction.PRINT, EstimateDocumentAction.SHARE).forEach { action ->
                            val icon = when (action) {
                                EstimateDocumentAction.SAVE -> Icons.Default.Save
                                EstimateDocumentAction.SHARE -> Icons.Default.Share
                                EstimateDocumentAction.PRINT -> Icons.Default.Print
                            }
                            val description = stringResource(when (action) {
                                EstimateDocumentAction.SAVE -> Res.string.pdf_save
                                EstimateDocumentAction.SHARE -> Res.string.pdf_share
                                EstimateDocumentAction.PRINT -> Res.string.pdf_print
                            })
                            PdfActionIcon(icon, description, !exporting, onClick = {
                                exporting = true
                                message = null
                                scope.launch {
                                    try {
                                        check(pages === currentPages && pages.exportable)
                                        val dispatch = prepareExport?.invoke(action)
                                        // Verification can suspend while locale or presentation changes.
                                        check(pages === currentPages)
                                        exporter.exportWithShareConfirmation(pages, action, onComplete = { result ->
                                            if (result != null || message == null) message = result?.label
                                            exporting = false
                                        }, onShareDispatched = {
                                            if (action == EstimateDocumentAction.SHARE) dispatch?.invoke { changed ->
                                                if (!changed) message = shareConflict
                                            }
                                        })
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (failure: EstimatePreviewLoadFailure) {
                                        message = failure.label
                                        exporting = false
                                    } catch (_: Exception) {
                                        message = exportFailed
                                        exporting = false
                                    }
                                }
                            })
                        }
                    }
                }
                if (!editor && document != null && allowPresentationEditing) {
                    EditorToggle(Res.string.p8b_pdf_include_drawing, EstimateDocumentSection.DRAWING !in options.hidden, !exporting) { enabled ->
                        options = options.copy(hidden = if (enabled) options.hidden - EstimateDocumentSection.DRAWING
                            else options.hidden + EstimateDocumentSection.DRAWING)
                    }
                    if (!editRoomSections) EditorToggle(Res.string.p8b_pdf_include_breakdown, options.includeBreakdown, !exporting) {
                        options = options.copy(includeBreakdown = it)
                    }
                }
                if (loading || exporting || rendering) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
                (message ?: readFailed.takeIf { rendered?.isFailure == true })?.let {
                    Text(stringResource(it), Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.error)
                }
                if (editor) {
                    var accent by remember { mutableStateOf(options.pdf.accentHex()) }
                    CompositionLocalProvider(LocalMeasurementInputFocus provides MeasurementInputFocus(null)) {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PdfAppearanceEditor(options.pdf, accent, true, onAccent = {
                            accent = it.uppercase()
                            if (it.length == 6) it.toIntOrNull(16)?.let { rgb ->
                                options = options.copy(pdf = options.pdf.copy(accentRgb = rgb))
                            }
                        }, onChange = { options = options.copy(pdf = it) })
                        EstimateDocumentEditor(options) { options = it }
                    }
                    }
                } else if (pages != null) {
                    if (!pages.exportable && !demo) {
                        WorkspacePdfSaveHelp()
                    } else if (pages.exportable && exporter == null) {
                        Text(stringResource(Res.string.p8b_pdf_android_export),
                            Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall)
                    }
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val pageWidth = if (zoomed) maxOf(maxWidth, 595.dp) else minOf(maxWidth, 595.dp)
                        val viewport = Modifier.fillMaxSize()
                        Box(if (zoomed) viewport.horizontalScroll(horizontalScroll) else viewport,
                            contentAlignment = Alignment.TopCenter) {
                            LazyColumn(Modifier.width(pageWidth).fillMaxHeight(),
                                contentPadding = PaddingValues(vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(pages.count) { index ->
                                    Surface(shadowElevation = 2.dp) {
                                        Canvas(Modifier.fillMaxWidth()
                                            .aspectRatio(EstimateDocumentPages.WIDTH.toFloat() / EstimateDocumentPages.HEIGHT)
                                            .semantics { contentDescription = pages.pageText(index) }) {
                                            pages.drawPage(this, index)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfActionIcon(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(shape = MaterialTheme.shapes.medium, shadowElevation = if (enabled) 3.dp else 0.dp,
        tonalElevation = 2.dp, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(44.dp)) {
            Icon(icon, description)
        }
    }
}

@Composable
private fun WorkspacePdfSaveHelp() {
    val reason = stringResource(Res.string.p6b_save_to_export)
    com.andreyceilings.shared.ui.ContextFeedbackIcon(reason, reason)
}

@Composable
private fun EstimateDocumentEditor(
    options: DocumentPresentationOptions,
    onChange: (DocumentPresentationOptions) -> Unit
) {
    Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(Res.string.p8b_pdf_terms_defaults), style = MaterialTheme.typography.titleMedium)
        val editableOrder = options.order.filter { it.editable }
        editableOrder.forEachIndexed { index, section ->
            key(section) {
                fun move(offset: Int) {
                    val reordered = editableOrder.toMutableList()
                    reordered.removeAt(index)
                    reordered.add(index + offset, section)
                    val order = options.order.filterNot { it.editable } + reordered
                    onChange(options.copy(order = order))
                }
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(stringResource(section.label), style = MaterialTheme.typography.titleMedium)
                        Row {
                            TextButton(enabled = index > 0, onClick = { move(-1) }) { Text(stringResource(Res.string.p8b_move_up)) }
                            TextButton(enabled = index < editableOrder.lastIndex, onClick = { move(1) }) { Text(stringResource(Res.string.p8b_move_down)) }
                            TextButton(onClick = {
                                val hidden = if (section in options.hidden) options.hidden - section else options.hidden + section
                                onChange(options.copy(hidden = hidden))
                            }) { Text(stringResource(if (section in options.hidden) Res.string.p8b_show else Res.string.p8b_hide)) }
                        }
                        if (section.editable && section !in options.hidden) {
                            OutlinedTextField(options.text[section].orEmpty(),
                                onValueChange = { onChange(options.copy(text = options.text + (section to it))) },
                                modifier = Modifier.fillMaxWidth().then(formFieldFocusModifier()), label = { Text(stringResource(section.label)) }, minLines = 2,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                        }
                    }
                }
            }
        }
    }
}
