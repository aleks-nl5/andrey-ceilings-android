package com.andreyceilings.shared.prices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.resources.*
import com.andreyceilings.shared.ui.CeilingsPopupMenu
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

interface PriceCsvFiles {
    suspend fun open(): ByteArray?
    suspend fun save(bytes: ByteArray): Boolean
    suspend fun share(bytes: ByteArray, beforeChooser: suspend () -> Unit)
}

private sealed interface CsvDialog {
    data class Busy(val cancellable: Boolean, val mayLeaveFile: Boolean) : CsvDialog
    data class Mode(val bytes: ByteArray) : CsvDialog
    data class Preview(val bytes: ByteArray, val plan: PriceCsvPreview, val stale: Boolean = false) : CsvDialog
    data class Report(val plan: PriceCsvPreview) : CsvDialog
    data object Export : CsvDialog
    data object Help : CsvDialog
    data class Error(val label: StringResource, val row: Int? = null) : CsvDialog
}

@Composable
internal fun PriceCsvActions(
    store: PriceCsvStore,
    files: PriceCsvFiles,
    groups: List<PriceCatalogGroup>,
    enabled: Boolean,
    onOpenMenu: () -> Unit,
    notice: (String) -> Unit,
    ownsEntry: () -> Boolean,
    onCommitBusy: (Boolean) -> Unit,
) {
    var menu by remember(store, files) { mutableStateOf(false) }
    var dialog by remember(store, files) { mutableStateOf<CsvDialog?>(null) }
    val scope = rememberCoroutineScope()
    var activeJob by remember(store, files) { mutableStateOf<Job?>(null) }
    val csvLanguage = if (stringResource(Res.string.price_csv_language) == "en") PriceCsvLanguage.EN else PriceCsvLanguage.UK
    val savedMessage = stringResource(Res.string.price_csv_saved)
    val appliedMessage = stringResource(Res.string.price_csv_applied)

    val cancelledSaveMessage = stringResource(Res.string.price_csv_cancelled_save)

    fun work(
        failure: StringResource,
        cancellable: Boolean = true,
        mayLeaveFile: Boolean = false,
        block: suspend () -> CsvDialog?
    ) {
        if (activeJob != null || dialog is CsvDialog.Busy || !ownsEntry()) return
        if (!cancellable) onCommitBusy(true)
        dialog = CsvDialog.Busy(cancellable, mayLeaveFile)
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val next = try {
                    block()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (invalid: PriceCsvFormatException) {
                    CsvDialog.Error(when (invalid.reason) {
                        PriceCsvFormatError.SIZE, PriceCsvFormatError.CELL -> Res.string.price_csv_size_error
                        PriceCsvFormatError.CATALOG -> Res.string.price_csv_catalog_error
                        PriceCsvFormatError.ENCODING -> Res.string.price_csv_encoding_error
                        PriceCsvFormatError.QUOTING -> Res.string.price_csv_quoting_error
                        PriceCsvFormatError.RECORD -> Res.string.price_csv_record_error
                        else -> Res.string.price_csv_format_error
                    }, invalid.row)
                } catch (_: Exception) {
                    CsvDialog.Error(failure)
                }
                ensureActive()
                dialog = next
            } finally {
                if (!cancellable) onCommitBusy(false)
                // A cancelled, slow provider must never clear a newer operation.
                if (activeJob === coroutineContext[Job]) {
                    activeJob = null
                    if (dialog is CsvDialog.Busy) dialog = null
                }
            }
        }
        activeJob = job
        job.start()
    }

    fun cancelWork(state: CsvDialog.Busy) {
        if (!state.cancellable || dialog !== state) return
        val job = activeJob
        activeJob = null
        dialog = null
        job?.cancel()
        if (state.mayLeaveFile) notice(cancelledSaveMessage)
    }

    fun preview(bytes: ByteArray, mode: PriceCsvMode) {
        work(Res.string.price_csv_db_error) { CsvDialog.Preview(bytes, store.preview(bytes, mode)) }
    }

    Box {
        IconButton(enabled = enabled && dialog == null && activeJob == null, onClick = {
            onOpenMenu()
            menu = true
        }) { Icon(Icons.Default.MoreVert, contentDescription = stringResource(Res.string.price_csv_actions)) }
        CeilingsPopupMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.price_csv_import)) },
                leadingIcon = { Icon(Icons.Default.FileDownload, contentDescription = null) },
                onClick = {
                    menu = false
                    work(Res.string.price_csv_read_error) { files.open()?.let(CsvDialog::Mode) }
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.price_csv_export)) },
                leadingIcon = { Icon(Icons.Default.FileUpload, contentDescription = null) },
                onClick = {
                    menu = false
                    dialog = CsvDialog.Export
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.price_csv_help)) },
                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                onClick = { menu = false; dialog = CsvDialog.Help }
            )
        }
    }

    fun close() { dialog = null }
    when (val state = dialog) {
        null -> Unit
        is CsvDialog.Busy -> AlertDialog(
            onDismissRequest = { cancelWork(state) },
            title = { Text(stringResource(Res.string.price_csv_busy)) },
            text = { CircularProgressIndicator() },
            confirmButton = {
                if (state.cancellable) TextButton(onClick = { cancelWork(state) }) {
                    Text(stringResource(Res.string.price_csv_cancel))
                }
            }
        )
        is CsvDialog.Mode -> AlertDialog(
            onDismissRequest = ::close, title = { Text(stringResource(Res.string.price_csv_mode)) },
            text = {
                Column {
                    TextButton(onClick = { preview(state.bytes, PriceCsvMode.PRICES_ONLY) }) {
                        Text(stringResource(Res.string.price_csv_prices))
                    }
                    TextButton(onClick = { preview(state.bytes, PriceCsvMode.ALL_PARAMETERS) }) {
                        Text(stringResource(Res.string.price_csv_full))
                    }
                }
            },
            confirmButton = { TextButton(onClick = ::close) { Text(stringResource(Res.string.price_csv_cancel)) } }
        )
        is CsvDialog.Preview -> CsvPlanDialog(state.plan, report = false, stale = state.stale, onClose = ::close) {
            if (state.stale) preview(state.bytes, state.plan.mode)
            else work(Res.string.price_csv_db_error, cancellable = false) {
                when (store.apply(state.plan)) {
                    PriceCsvApplyResult.STALE -> state.copy(stale = true)
                    PriceCsvApplyResult.ALREADY_APPLIED -> null
                    PriceCsvApplyResult.APPLIED -> if (state.plan.isPartial) CsvDialog.Report(state.plan) else {
                        notice(appliedMessage)
                        null
                    }
                }
            }
        }
        is CsvDialog.Report -> CsvPlanDialog(state.plan, report = true, onClose = ::close) {}
        is CsvDialog.Error -> AlertDialog(
            onDismissRequest = ::close, title = { Text(stringResource(Res.string.price_csv_error)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(state.label))
                    state.row?.let { Text(stringResource(Res.string.price_csv_error_line, it)) }
                    TextButton(onClick = { dialog = CsvDialog.Help }) { Text(stringResource(Res.string.price_csv_help)) }
                }
            },
            confirmButton = { TextButton(onClick = ::close) { Text(stringResource(Res.string.price_csv_close)) } }
        )
        CsvDialog.Help -> CsvHelpDialog(::close)
        CsvDialog.Export -> CsvExportDialog(groups, ::close) { selected, share ->
            val failure = if (share) Res.string.price_csv_share_error else Res.string.price_csv_write_error
            work(failure, mayLeaveFile = !share) {
                val bytes = store.export(selected, csvLanguage)
                if (share) files.share(bytes) {
                    // Stage the file while progress is visible, then remove the
                    // Compose dialog window before handing off to Android's chooser.
                    // P9 shares from the normal screen without an app modal window.
                    dialog = null
                    withFrameNanos { }
                    withFrameNanos { }
                }
                else if (files.save(bytes)) {
                    // The file adapter may return after cancellation; suppress a stale success.
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    notice(savedMessage)
                }
                null
            }
        }
    }
}

@Composable
private fun CsvHelpDialog(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(Res.string.price_csv_help)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 400.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(listOf(Res.string.price_csv_help_start, Res.string.price_csv_help_example,
                    Res.string.price_csv_help_values, Res.string.price_csv_help_blanks,
                    Res.string.price_csv_help_identity, Res.string.price_csv_help_save)) { label ->
                    Text(stringResource(label))
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(Res.string.price_csv_close)) } }
    )
}

@Composable
private fun CsvExportDialog(
    groups: List<PriceCatalogGroup>, onClose: () -> Unit, onExport: (Set<String>?, Boolean) -> Unit
) {
    var all by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    val activeSelection = selected.intersect(groups.map { it.uuid }.toSet())
    val enabled = all || activeSelection.isNotEmpty()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(Res.string.price_csv_export)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(Res.string.price_csv_privacy))
                CsvCheckbox(stringResource(Res.string.price_csv_all_groups), all) { all = it }
                if (!all) {
                    Text(stringResource(Res.string.price_csv_selected_groups), style = MaterialTheme.typography.labelLarge)
                    LazyColumn(Modifier.heightIn(max = 200.dp)) {
                        items(groups, key = { it.uuid }) { group ->
                            CsvCheckbox(group.name, group.uuid in selected) { checked ->
                                selected = if (checked) selected + group.uuid else selected - group.uuid
                            }
                        }
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(Res.string.price_csv_cancel)) } },
        confirmButton = {
            TextButton(enabled = enabled, onClick = { onExport(activeSelection.takeUnless { all }, true) }) {
                Text(stringResource(Res.string.price_csv_share))
            }
            TextButton(enabled = enabled, onClick = { onExport(activeSelection.takeUnless { all }, false) }) {
                Text(stringResource(Res.string.price_csv_save))
            }
        }
    )
}

@Composable
private fun CsvCheckbox(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Checkbox, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Checkbox(checked, onCheckedChange = null)
        Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CsvPlanDialog(
    plan: PriceCsvPreview, report: Boolean, stale: Boolean = false, onClose: () -> Unit, onApply: () -> Unit
) {
    var expanded by remember(plan) { mutableStateOf(false) }
    var rejectedOnly by remember(plan) { mutableStateOf(false) }
    var page by remember(plan) { mutableStateOf(0) }
    val showApply = !report && (plan.hasWrites || stale)
    val summary = when {
        stale -> Res.string.price_csv_stale
        report -> null
        !plan.hasWrites -> Res.string.price_csv_no_changes
        plan.isPartial -> Res.string.price_csv_partial
        else -> null
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(if (report) Res.string.price_csv_report else Res.string.price_csv_preview)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 400.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(PriceCsvStatus.entries) { status ->
                    Text(stringResource(Res.string.price_csv_count, stringResource(status.label()), plan.counts[status] ?: 0))
                }
                if (summary != null) item { Text(stringResource(summary)) }
                if (plan.isPartial || plan.hasWrites || plan.hasAliases) item {
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(stringResource(if (expanded) Res.string.price_csv_hide_details else Res.string.price_csv_details))
                    }
                }
                if (expanded) {
                    if ((plan.counts[PriceCsvStatus.REJECTED] ?: 0) > 0) item {
                        TextButton(onClick = { rejectedOnly = !rejectedOnly; page = 0 }) {
                            Text(stringResource(if (rejectedOnly) Res.string.price_csv_show_all_details
                                else Res.string.price_csv_show_rejected))
                        }
                    }
                    val pageCount = plan.detailPages.pageCount(rejectedOnly)
                    if (pageCount > 1) {
                        item {
                            Text(stringResource(Res.string.price_csv_page, page + 1, pageCount))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(enabled = page > 0, onClick = { page-- }) {
                                    Text(stringResource(Res.string.price_csv_previous))
                                }
                                TextButton(enabled = page + 1 < pageCount, onClick = { page++ }) {
                                    Text(stringResource(Res.string.price_csv_next))
                                }
                            }
                        }
                    }
                    items(plan.detailPages.page(rejectedOnly, page), key = { it.row }) { decision ->
                        CsvDecisionRow(decision, plan)
                    }
                }
            }
        },
        dismissButton = if (showApply) ({ TextButton(onClick = onClose) { Text(stringResource(Res.string.price_csv_cancel)) } }) else null,
        confirmButton = {
            val label = when {
                !showApply -> Res.string.price_csv_close
                stale -> Res.string.price_csv_refresh
                plan.isPartial -> Res.string.price_csv_apply_valid
                else -> Res.string.price_csv_apply
            }
            TextButton(onClick = if (showApply) onApply else onClose) { Text(stringResource(label)) }
        }
    )
}

@Composable
private fun CsvDecisionRow(decision: CsvDecision, plan: PriceCsvPreview) {
    var open by remember { mutableStateOf(false) }
    if (decision.reason != null) {
        Column {
            Text(stringResource(Res.string.price_csv_row, decision.row, stringResource(decision.status.label())),
                style = MaterialTheme.typography.labelLarge)
            decision.name?.let { Text(it, maxLines = 3, overflow = TextOverflow.Ellipsis) }
            Text(stringResource(decision.reason.label()))
            decision.issue?.let { issue ->
                val language = if (stringResource(Res.string.price_csv_language) == "en") PriceCsvLanguage.EN else PriceCsvLanguage.UK
                Text(stringResource(Res.string.price_csv_error_cell, issue.column.label(language),
                    issue.value.ifEmpty { stringResource(Res.string.price_csv_empty_cell) }))
                val allowed = when (issue.column) {
                    CsvColumn.TYPE -> listOf(CsvKind.GROUP, CsvKind.ITEM).joinToString(" / ") { it.wire(language) }
                    CsvColumn.QUANTITY -> QuantityMode.entries.joinToString(" / ") { it.wire(language) }
                    CsvColumn.PLACEMENT -> PlacementKind.entries.joinToString(" / ") { it.wire(language) }
                    CsvColumn.UNIT -> PriceCatalogRules.standardUnits.joinToString(" / ")
                    else -> null
                }
                allowed?.let { Text(stringResource(Res.string.price_csv_allowed, it)) }
            }
        }
        return
    }
    Column {
        TextButton(onClick = { open = !open }) {
            Text(stringResource(Res.string.price_csv_row, decision.row, stringResource(decision.status.label())))
        }
        decision.renamedGroup?.let { old ->
            val item = decision.change as? CsvChange.Item
            Text(stringResource(Res.string.price_csv_renamed_group, old, item?.let { plan.afterGroupNames[it.after.group] }.orEmpty()))
        }
        if (open) when (val change = decision.change) {
            is CsvChange.Group -> {
                val before = change.before
                val after = change.after
                CsvField(Res.string.price_csv_field_name, before?.name, after.name, show = true)
                CsvField(Res.string.price_csv_field_unit, before?.unit, after.unit)
                CsvField(Res.string.price_csv_field_quantity, before?.let { stringResource(it.quantity.label()) },
                    stringResource(after.quantity.label()))
                CsvField(Res.string.price_csv_field_placement, before?.let { stringResource(it.placement.label()) },
                    stringResource(after.placement.label()))
            }
            is CsvChange.Item -> {
                val before = change.before
                val after = change.after
                CsvField(Res.string.price_csv_field_name, before?.title, after.title, show = true)
                if (plan.mode == PriceCsvMode.ALL_PARAMETERS) {
                    CsvField(Res.string.price_csv_field_group, before?.let { plan.beforeGroupNames[it.group] }, plan.afterGroupNames[after.group])
                    CsvField(Res.string.price_csv_field_unit, before?.unit, after.unit)
                    CsvField(Res.string.price_csv_field_quantity, before?.let { stringResource(it.quantity.label()) },
                        stringResource(after.quantity.label()))
                    CsvField(Res.string.price_csv_field_placement, before?.let { stringResource(it.placement.label()) },
                        stringResource(after.placement.label()))
                }
                CsvField(Res.string.price_csv_field_price, before?.price?.let(PriceCatalogRules::formatSalePrice),
                    PriceCatalogRules.formatSalePrice(after.price))
            }
            null -> Unit
        }
    }
}

@Composable
private fun CsvField(label: StringResource, before: String?, after: String?, show: Boolean = false) {
    if (!show && before == after) return
    val value = when {
        before == null || before == after -> after ?: stringResource(Res.string.price_csv_none)
        else -> stringResource(Res.string.price_csv_old_new, before, after ?: stringResource(Res.string.price_csv_none))
    }
    Text(stringResource(Res.string.price_csv_field, stringResource(label), value),
        maxLines = 4, overflow = TextOverflow.Ellipsis)
}

private fun PriceCsvStatus.label() = when (this) {
    PriceCsvStatus.NEW -> Res.string.price_csv_new
    PriceCsvStatus.UPDATED -> Res.string.price_csv_updated
    PriceCsvStatus.UNCHANGED -> Res.string.price_csv_unchanged
    PriceCsvStatus.SKIPPED -> Res.string.price_csv_skipped
    PriceCsvStatus.REJECTED -> Res.string.price_csv_rejected
}

private fun PriceCsvReason.label() = when (this) {
    PriceCsvReason.INVALID_FIELDS -> Res.string.price_csv_invalid_fields
    PriceCsvReason.INVALID_IDENTITY -> Res.string.price_csv_invalid_identity
    PriceCsvReason.DUPLICATE_SOURCE -> Res.string.price_csv_duplicate_source
    PriceCsvReason.RETIRED_IDENTITY -> Res.string.price_csv_retired_identity
    PriceCsvReason.IDENTITY_CONFLICT -> Res.string.price_csv_identity_conflict
    PriceCsvReason.DUPLICATE_TARGET -> Res.string.price_csv_duplicate_target
    PriceCsvReason.NAME_TAKEN -> Res.string.price_csv_name_taken
    PriceCsvReason.CODE_TAKEN -> Res.string.price_csv_code_taken
    PriceCsvReason.GROUP_REFERENCE -> Res.string.price_csv_group_reference
    PriceCsvReason.INVALID_PRICE -> Res.string.price_csv_invalid_price
    PriceCsvReason.NEW_IN_PRICE_ONLY -> Res.string.price_csv_new_in_price_only
    PriceCsvReason.GROUP_IN_PRICE_ONLY -> Res.string.price_csv_group_in_price_only
    PriceCsvReason.INVALID_TYPE -> Res.string.price_csv_invalid_type
}

private fun QuantityMode.label() = when (this) {
    QuantityMode.MANUAL -> Res.string.price_csv_manual
    QuantityMode.CEILING_AREA -> Res.string.price_csv_area
    QuantityMode.CEILING_PERIMETER -> Res.string.price_csv_perimeter
    QuantityMode.ENTERED_LENGTH -> Res.string.price_csv_length
}

private fun PlacementKind.label() = when (this) {
    PlacementKind.NONE -> Res.string.price_csv_none
    PlacementKind.POINT -> Res.string.price_csv_point
    PlacementKind.LINE -> Res.string.price_csv_line
    PlacementKind.AREA -> Res.string.price_csv_placement_area
}
