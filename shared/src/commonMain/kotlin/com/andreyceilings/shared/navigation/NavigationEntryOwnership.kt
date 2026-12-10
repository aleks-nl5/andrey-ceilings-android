package com.andreyceilings.shared.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics

/** Single-pane visual role; visibility is not permission to mutate business state. */
internal enum class NavigationEntryRole { FOREGROUND, PREVIEW, OUTGOING }

internal fun <K : Any> navigationEntryRole(keys: List<K>, key: K): NavigationEntryRole =
    when {
        keys.lastOrNull() == key -> NavigationEntryRole.FOREGROUND
        key in keys -> NavigationEntryRole.PREVIEW
        else -> NavigationEntryRole.OUTGOING
    }

/** Recheck the authoritative session route and generation at callback invocation.
 * A null projection means the host/session is no longer eligible. */
internal fun <K : Any> navigationEntryOwnsGeneration(
    keys: List<K>?, currentGeneration: Long, key: K, capturedGeneration: Long,
): Boolean = currentGeneration == capturedGeneration && keys?.lastOrNull() == key

/**
 * Input boundary for inactive navigation entries.
 * This is not a lifecycle, popup or write gate: callers must still guard
 * effects, command consumption, focus/dialog ownership and writes explicitly.
 */
@Composable
internal fun NavigationEntrySurface(role: NavigationEntryRole, content: @Composable () -> Unit) {
    val modifier = if (role == NavigationEntryRole.FOREGROUND) Modifier else Modifier
        .clearAndSetSemantics { }
        .focusProperties { canFocus = false }
        .onPreviewKeyEvent { true }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
        }
    Box(Modifier.fillMaxSize().then(modifier)) { content() }
}
