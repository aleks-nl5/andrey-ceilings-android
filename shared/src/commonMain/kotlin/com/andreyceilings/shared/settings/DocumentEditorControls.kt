package com.andreyceilings.shared.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.resources.*
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun <T : Any> LoadDocumentEditor(store: DocumentSettingsStore?, load: () -> T, content: @Composable (T) -> Unit) {
    var attempt by remember(store) { mutableIntStateOf(0) }
    var value by remember(store, attempt) { mutableStateOf<T?>(null) }
    var failed by remember(store, attempt) { mutableStateOf(store == null) }
    LaunchedEffect(store, attempt) {
        if (store != null) runEditorAction({ value = store.read(load) }) { failed = true }
    }
    when {
        failed -> SettingsCard {
            SettingsStatus(stringResource(Res.string.p8b_unavailable))
            if (store != null) TextButton(onClick = { attempt++ }) { Text(stringResource(Res.string.p5d_retry)) }
        }
        value == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
        else -> content(checkNotNull(value))
    }
}

internal suspend fun runEditorAction(action: suspend () -> Unit, onFailure: () -> Unit) {
    try {
        action()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        onFailure()
    }
}

@Composable
internal fun EditorToggle(label: StringResource, checked: Boolean, enabled: Boolean = true, update: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f).padding(end = 8.dp))
        Switch(checked, onCheckedChange = update, enabled = enabled)
    }
}

@Composable
fun DiscardDocumentSettingsDialog(onDiscard: () -> Unit, onContinue: () -> Unit) {
    DocumentDestructiveConfirmation(Res.string.p8b_discard_title, Res.string.p8b_discard, onDiscard, onContinue)
}

@Composable
internal fun DocumentDestructiveConfirmation(
    title: StringResource,
    action: StringResource,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(title)) },
        dismissButton = {
            TextButton(onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text(stringResource(action))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.p5d_cancel)) } })
}
