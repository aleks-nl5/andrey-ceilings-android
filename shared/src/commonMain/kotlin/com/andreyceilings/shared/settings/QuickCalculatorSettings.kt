package com.andreyceilings.shared.settings

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import com.andreyceilings.shared.calculator.QuickCalculatorPreferences
import com.andreyceilings.shared.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun QuickCalculatorSettings(store: DocumentSettingsStore?, onEdit: (Boolean, Boolean) -> Unit) {
    LoadDocumentEditor(store, { checkNotNull(store).calculator.load() }) { initial ->
        QuickCalculatorSettingsForm(checkNotNull(store), initial, onEdit)
    }
}

@Composable
private fun QuickCalculatorSettingsForm(
    store: DocumentSettingsStore,
    initial: QuickCalculatorPreferences,
    onEdit: (Boolean, Boolean) -> Unit,
) {
    var saved by store.drafts.rememberState("calculator.saved") { initial }
    var draft by store.drafts.rememberState("calculator.draft") { initial }
    var failed by store.drafts.rememberState("calculator.failed") { false }
    var busy by remember { mutableStateOf(false) }
    val dirty = saved != draft
    val scope = rememberCoroutineScope()
    SideEffect { onEdit(dirty, busy) }
    DisposableEffect(Unit) { onDispose { onEdit(false, false) } }

    SettingsCard {
        EditorToggle(Res.string.quick_screen_drawing, draft.screenDrawing, !busy) {
            draft = draft.copy(screenDrawing = it)
        }
        EditorToggle(Res.string.quick_pdf_drawing, draft.pdfDrawing, !busy) {
            draft = draft.copy(pdfDrawing = it)
        }
        SettingsChoiceField(draft.detailedText, listOf(true, false), Res.string.quick_text_format,
            label = { stringResource(if (it) Res.string.quick_text_detailed else Res.string.quick_text_short) },
            enabled = !busy) { draft = draft.copy(detailedText = it) }
    }
    Button(enabled = dirty && !busy, onClick = {
        val expected = saved
        val candidate = draft
        failed = false
        busy = true
        scope.launch {
            try {
                runEditorAction({
                    check(store.write { store.calculator.save(expected, candidate) })
                    saved = candidate
                }) { failed = true }
            } finally {
                busy = false
            }
        }
    }) { Text(stringResource(Res.string.oc_save)) }
    if (failed) SettingsStatus(stringResource(Res.string.p8b_save_failed))
}
