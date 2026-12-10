package com.andreyceilings.shared.adaptive

import androidx.compose.runtime.compositionLocalOf

/** Read-only projection. Mutations remain in the current screen's guarded callbacks. */
val LocalWorkspacePreferences = compositionLocalOf { WorkspacePreferences.DEFAULT }
val LocalWorkspaceSpacing = compositionLocalOf { WorkspaceSpacing.COMFORTABLE }

/** Stable host height gate, deliberately independent of the IME. */
val LocalWorkspaceSplitAllowed = compositionLocalOf { false }

// Only editor presentation preferences are exposed here. The current editor
// must validate its own route and write state before calling this host adapter.
data class EditorPanePreferenceActions(
    val changeWidth: (Int?) -> Unit,
    val changeCollapsed: (Boolean) -> Unit,
)
val LocalEditorPanePreferenceActions = compositionLocalOf<EditorPanePreferenceActions?> { null }
