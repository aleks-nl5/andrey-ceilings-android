package com.andreyceilings.shared.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** A width preview belongs to the layout, not a persisted preference or an editor.
 * A new available width or saved preference discards the old preview. */
internal class AdaptivePaneSizing(
    val contentWidthDp: Int,
    val widthDp: Int?,
    val preview: (Int?) -> Unit,
)

@Composable
internal fun rememberAdaptivePaneSizing(
    section: WorkspaceSection,
    contentWidthDp: Int,
    allowed: Boolean = true,
    preferences: WorkspacePreferences = LocalWorkspacePreferences.current,
): AdaptivePaneSizing {
    val enabled = LocalWorkspaceSplitAllowed.current && allowed
    val stored = if (enabled) preferences.effectivePaneWidth(section, contentWidthDp) else null
    var preview by remember(section, contentWidthDp, stored, enabled) { mutableStateOf<Int?>(null) }
    val width = stored?.let {
        AdaptiveLayoutPolicy.paneWidth(section, contentWidthDp, preview ?: it)
    }
    return AdaptivePaneSizing(contentWidthDp, width) { next -> preview = next }
}
