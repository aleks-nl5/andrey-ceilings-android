package com.andreyceilings.shared.estimate

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.measurement.MeasurementElementsStore
import com.andreyceilings.shared.measurement.WorkspaceTrash
import com.andreyceilings.shared.money.displayMoney
import com.andreyceilings.shared.measurement.workspaceStatusAppearance
import com.andreyceilings.shared.measurement.workspaceStatusLabel
import com.andreyceilings.shared.objects.ObjectsClientsStore
import com.andreyceilings.shared.resources.*
import com.andreyceilings.shared.ui.ContextFeedbackIcon
import com.andreyceilings.shared.ui.ContextFeedbackKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ProjectConsolidatedEstimates(
    store: ObjectsClientsStore,
    elements: MeasurementElementsStore,
    projectId: Long,
    interactive: Boolean = true,
    nav3Ownership: (() -> Boolean)? = null,
    operationBusy: MutableState<Boolean>? = null,
    operationError: MutableState<Boolean>? = null,
    operationScope: CoroutineScope? = null,
    operationGate: com.andreyceilings.shared.navigation.ProjectOperationGate? = null,
    onOpenRevision: ((String?) -> Unit)? = null,
) {
    val localBusy = remember(store, projectId) { mutableStateOf(false) }
    val localError = remember(store, projectId) { mutableStateOf(false) }
    var busy by (operationBusy ?: localBusy)
    var deleteError by (operationError ?: localError)
    var error by remember(store, projectId) { mutableStateOf(false) }
    fun canInteract() = interactive && !busy && nav3Ownership?.invoke() != false
    var confirming by remember(store, projectId) { mutableStateOf<Map<String, Long>?>(null) }
    fun open(revision: String?) {
        if (!canInteract()) return
        if (onOpenRevision == null) elements.openConsolidatedComposer(projectId, revisionUuid = revision)
        else onOpenRevision(revision)
    }
    val nav3Scene = nav3Ownership != null
    val versions by key(store, projectId) {
        val cached = if (nav3Scene) store.cachedConsolidatedVersions(projectId) else null
        produceState(cached, interactive) {
            if (interactive) {
                store.observeConsolidatedVersions(projectId, retainForPreview = nav3Scene)
                    .catch { error = true }.collect { value = it }
            }
        }
    }
    val localScope = rememberCoroutineScope()
    // Deletion outlives LazyColumn item disposal, not the owning project.
    val scope = operationScope ?: localScope
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.p6b_group), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (error || deleteError) {
                val reason = stringResource(Res.string.p6b_failed)
                ContextFeedbackIcon(reason, reason, ContextFeedbackKind.ERROR)
            }
            IconButton(onClick = { open(null) }, enabled = interactive && !busy) {
                Icon(Icons.Default.Add, stringResource(Res.string.p6b_new))
            }
        }
        val rows = versions.orEmpty()
        if (rows.isNotEmpty()) {
            OutlinedCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(rows.first().publicNumber, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    val protected = rows.any { it.status == EstimateWorkflowStatus.APPROVED.name }
                    if (protected) {
                        val reason = stringResource(Res.string.p5d_delete_protected)
                        ContextFeedbackIcon(reason, reason)
                    }
                    WorkspaceTrash(interactive && !protected && !busy, Res.string.p5d_delete_series) {
                        if (canInteract()) confirming = rows.associate { it.revisionUuid to it.version }
                    }
                }
                rows.forEach { row ->
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = interactive && !busy) {
                        open(row.revisionUuid)
                    }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(Res.string.p5d_version, row.versionNumber), style = MaterialTheme.typography.labelLarge)
                        Text(row.title, Modifier.weight(1f).padding(horizontal = 8.dp),
                            maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                        Text(displayMoney(row.finalCents, row.currency), style = MaterialTheme.typography.labelLarge)
                        val status = EstimateWorkflowStatus.valueOf(row.status)
                        val (icon, tint) = workspaceStatusAppearance(status)
                        Icon(icon, workspaceStatusLabel(status), Modifier.padding(start = 8.dp).size(18.dp), tint = tint)
                    }
                }
            }
        }
    }
    if (interactive) confirming?.let { expected ->
        ConsolidatedDeleteDialog(true, onClose = { confirming = null }) {
            if (!canInteract() || confirming != expected) return@ConsolidatedDeleteDialog
            val token = operationGate?.tryAcquire()
            if (operationGate != null && token == null) return@ConsolidatedDeleteDialog
            confirming = null
            busy = true
            error = false
            deleteError = false
            scope.launch(start = if (token != null) kotlinx.coroutines.CoroutineStart.UNDISPATCHED else kotlinx.coroutines.CoroutineStart.DEFAULT) {
                try {
                    val deleted = elements.deleteConsolidated(projectId, expected, true)
                    // The gate is still held; the result belongs to this project scope.
                    deleteError = !deleted
                }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { deleteError = true }
                finally { busy = false; operationGate?.release(token) }
            }
        }
    }
}
