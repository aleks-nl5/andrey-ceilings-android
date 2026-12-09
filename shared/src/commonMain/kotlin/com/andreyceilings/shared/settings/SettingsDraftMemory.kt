package com.andreyceilings.shared.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf

/** Native dialogs and popup actions must not outlive the foreground Settings page.
 * Outside Settings, shared controls retain their existing behavior. */
internal val LocalSettingsPageActive = staticCompositionLocalOf { true }

/** In-memory UI-only drafts, owned by an unlocked database session, never saved to a Bundle.
 * Access from the composition/UI thread only. Clear on actual navigation or session replacement.
 */
internal class SettingsDraftMemory {
    private val states = mutableMapOf<Any, MutableState<*>>()

    @Suppress("UNCHECKED_CAST")
    fun <T> state(key: Any, initial: () -> T): MutableState<T> =
        states.getOrPut(key) { mutableStateOf(initial()) } as MutableState<T>

    // A retiring page keeps its own state references after clear(). It must not
    // recreate entries in the next page's draft memory during the exit animation.
    @Composable
    fun <T> rememberState(key: Any, initial: () -> T): MutableState<T> =
        remember(this, key) { state(key, initial) }

    fun clear() = states.clear()

    fun clearGroup(prefix: String) {
        states.keys.removeAll { key -> (if (key is Pair<*, *>) key.first else key).toString().startsWith(prefix) }
    }
}
