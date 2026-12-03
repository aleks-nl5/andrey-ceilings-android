package com.andreyceilings.app

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import com.andreyceilings.shared.navigation.AppNavigationState

/** Activity-owned route state, independent of temporary database startup state. */
internal class MainNavigationSession : ViewModel() {
    val state = mutableStateOf(AppNavigationState())
    private var initialized = false

    fun restoreOnce(snapshot: List<String>?) {
        if (initialized) return
        initialized = true
        if (snapshot != null) {
            state.value = AppNavigationState.restore(snapshot).restoreCeilingWorkspace()
        }
    }
}
