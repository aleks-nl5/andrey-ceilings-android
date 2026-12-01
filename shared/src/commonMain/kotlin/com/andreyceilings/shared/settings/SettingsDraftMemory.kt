package com.andreyceilings.shared.settings

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf

/** In-memory UI-only drafts, owned by an unlocked database session, never saved to a Bundle.
 * Access from the composition/UI thread only. Clear on actual navigation or session replacement.
 */
internal class SettingsDraftMemory {
    private val states = mutableMapOf<Any, MutableState<*>>()

    @Suppress("UNCHECKED_CAST")
    fun <T> state(key: Any, initial: () -> T): MutableState<T> =
        states.getOrPut(key) { mutableStateOf(initial()) } as MutableState<T>

    fun clear() = states.clear()

    fun clearGroup(prefix: String) {
        states.keys.removeAll { key -> (if (key is Pair<*, *>) key.first else key).toString().startsWith(prefix) }
    }
}
