package com.andreyceilings.shared.navigation

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import kotlinx.serialization.Serializable

/**
 * N0 experiment only. Snapshot tokens are the existing route-ID-only contract.
 * No draft, business payload, credentials, or one-shot commands belong in a key.
 * This is not a new navigation policy or the final entry identity design.
 */
@Serializable
internal data class Nav3ProbeKey(val routeIds: List<String>) : NavKey

/**
 * Derive a candidate parent chain through the existing Back policy, not a second
 * mutable stack. Refuse non-round-tripping states or cycles, rather than invent
 * a parent. The bound is an experiment safety limit, not a production route cap.
 */
internal fun nav3ProbeKeys(
    state: AppNavigationState,
    available: Set<AppRoute> = AppRoute.entries.toSet()
): List<Nav3ProbeKey>? {
    if (available.isEmpty()) return null
    var cursor = state.copy(pendingQuickCreate = null)
    val reversed = mutableListOf<Nav3ProbeKey>()
    val seen = mutableSetOf<Nav3ProbeKey>()
    repeat(64) {
        if (cursor.current !in available) return null
        // The outer restore preserves a calendar return token verbatim. Validate
        // its embedded origin independently so a malformed origin cannot turn
        // into an unrelated but apparently valid previous entry.
        cursor.calendarLinkReturn?.let { link ->
            val origin = AppNavigationState.restore(link.origin, available)
            if (origin.current !in available || origin.snapshot() != link.origin) return null
        }
        val key = Nav3ProbeKey(cursor.snapshot())
        if (AppNavigationState.restore(key.routeIds, available) != cursor || !seen.add(key)) return null
        reversed += key
        val parent = cursor.back(available)
        if (parent == cursor) return reversed.asReversed().toList()
        cursor = parent
    }
    return null
}

/**
 * Compile-only Nav3 adapter, intentionally not mounted in Android/Desktop hosts.
 * The caller must own Back guarding and the actual screen/effect lifecycle.
 * No independent push/pop or automatic restoration is introduced here.
 */
@Composable
internal fun Nav3CompileProbe(
    keys: List<Nav3ProbeKey>,
    onGuardedBack: () -> Unit,
    content: @Composable (Nav3ProbeKey) -> Unit
) {
    NavDisplay(
        backStack = keys,
        onBack = onGuardedBack,
        entryProvider = { key -> NavEntry(key) { content(key) } }
    )
}
