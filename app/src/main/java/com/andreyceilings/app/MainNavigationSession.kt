package com.andreyceilings.app

import android.content.Intent
import androidx.compose.runtime.mutableStateOf
import com.andreyceilings.shared.calendar.WorkOccurrenceKey
import androidx.lifecycle.ViewModel
import com.andreyceilings.shared.navigation.AppNavigationState

/** Activity-owned route state, independent of temporary database startup state. */
internal class MainNavigationSession : ViewModel() {
    val state = mutableStateOf(AppNavigationState())
    private var initialized = false
    val pendingCalendarIntent = mutableStateOf<Intent?>(null)
    val notificationWork = mutableStateOf<WorkOccurrenceKey?>(null)
    val notificationCalendar = mutableStateOf(false)

    fun queueCalendarIntent(intent: Intent) {
        if (pendingCalendarIntent.value?.filterEquals(intent) == true) return
        pendingCalendarIntent.value = Intent(intent)
    }

    fun consumeCalendarIntent(intent: Intent) {
        if (pendingCalendarIntent.value === intent) pendingCalendarIntent.value = null
    }

    fun restoreOnce(snapshot: List<String>?) {
        if (initialized) return
        initialized = true
        if (snapshot != null) {
            state.value = AppNavigationState.restore(snapshot).restoreCeilingWorkspace()
        }
    }
}
