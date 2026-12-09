package com.andreyceilings.app

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreyceilings.app.calendar.CalendarReminderRuntime
import com.andreyceilings.app.calendar.OPEN_REMINDER_CALENDAR
import com.andreyceilings.app.data.db.CeilingsDatabase
import com.andreyceilings.shared.calendar.WorkOccurrenceKey
import com.andreyceilings.shared.navigation.AppNavigationState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Activity-owned route state, independent of temporary database startup state.
 * Notification validation lives in the ViewModel rather than a cancellable
 * composition effect: rotation cannot drop a just-consumed notification. */
internal class MainNavigationSession : ViewModel() {
    val state = mutableStateOf(AppNavigationState())
    private var initialized = false
    sealed interface CalendarTarget {
        data class Work(val key: WorkOccurrenceKey) : CalendarTarget
        data object Calendar : CalendarTarget
    }
    val calendar = StartupNotificationMailbox<CeilingsDatabase, Intent, CalendarTarget> { a, b -> a.filterEquals(b) }
    private var validating: Job? = null
    private var validatingIntent: Intent? = null
    private var validatingSession: CeilingsDatabase? = null

    fun queueCalendarIntent(intent: Intent) {
        calendar.enqueue(Intent(intent))
    }

    fun bindCalendarSession(database: CeilingsDatabase?, replacement: Boolean = false) {
        calendar.bind(database, replacement)
        if (replacement || validatingSession !== database) {
            validating?.cancel()
            validating = null
            validatingIntent = null
            validatingSession = null
        }
    }

    fun validateCalendarIntent(context: Context, database: CeilingsDatabase, intent: Intent) {
        if (!calendar.owns(database, intent)) return
        if (validating?.isActive == true && validatingSession === database && validatingIntent === intent) return
        validating?.cancel()
        validatingIntent = intent
        validatingSession = database
        val app = context.applicationContext
        validating = viewModelScope.launch {
            val result: CalendarTarget? = try {
                withContext(Dispatchers.IO) {
                    if (intent.action == OPEN_REMINDER_CALENDAR) {
                        if (CalendarReminderRuntime.openOverflow(app, intent, database)) CalendarTarget.Calendar else null
                    } else {
                        // Only the Activity's open action is admitted here, not an external effect.
                        if (intent.data?.pathSegments?.lastOrNull() != "open") null
                        else CalendarReminderRuntime.open(app, intent, database)?.let { CalendarTarget.Work(it) }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            if (CeilingsDatabase.isCurrentSession(database)) calendar.complete(database, intent, result)
            else calendar.complete(database, intent, null)
        }
    }

    fun restoreOnce(snapshot: List<String>?) {
        if (initialized) return
        initialized = true
        if (snapshot != null) {
            state.value = AppNavigationState.restore(snapshot).restoreCeilingWorkspace()
        }
    }
}
