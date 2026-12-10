package com.andreyceilings.app.calendar

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.NotificationChannel
import com.andreyceilings.app.R
import com.andreyceilings.shared.localization.appLanguageContext
import android.content.Context
import android.os.Build
import com.andreyceilings.shared.calendar.WorkOccurrenceKey
import kotlinx.datetime.LocalDate
import java.util.UUID

internal class CalendarDeviceState(context: Context, fileName: String = "calendar_integration_device") {
    private val prefs = context.getSharedPreferences(fileName, Context.MODE_PRIVATE)
    val generation: String get() = synchronized(lock) {
        prefs.getString("generation", null) ?: UUID.randomUUID().toString().also {
            check(prefs.edit().putString("generation", it).commit())
        }
    }
    val paused: Boolean get() = prefs.getBoolean("restore_pending", false)
    val remindersRequested: Boolean get() = prefs.getBoolean("reminders_requested", false)
    // Device-local UI history only; this does not assert permission or delivery.
    val notificationPromptAttempted: Boolean get() = prefs.getBoolean("notification_prompt_attempted", false)
    fun recordNotificationPromptAttempt() {
        prefs.edit().putBoolean("notification_prompt_attempted", true).apply()
    }
    val syncFailure: com.andreyceilings.shared.calendar.CalendarSyncFailure? get() =
        prefs.getString("sync_failure", null)?.let { value ->
            com.andreyceilings.shared.calendar.CalendarSyncFailure.entries.firstOrNull { it.name == value }
        }

    fun recordSyncFailure(reason: com.andreyceilings.shared.calendar.CalendarSyncFailure?, expectedGeneration: String): Boolean = synchronized(lock) {
        if (generation != expectedGeneration) return@synchronized false
        val edit = prefs.edit()
        if (reason == null) edit.remove("sync_failure") else edit.putString("sync_failure", reason.name)
        check(edit.commit())
        true
    }

    /** User explicitly abandons sync bookkeeping. Never touch provider rows here. */
    fun beginDetachCalendarSync(rules: Set<String>) = synchronized(lock) {
        // Journal the disable and abandon every outstanding local operation in one
        // commit. A crash before the DB commit cannot allow a queued provider delete.
        check(prefs.edit().remove("destination").remove("previous_destination")
            .putStringSet("left_events", leaving + exports)
            .putStringSet("suspended_rules", rules)
            .putString("sync_transition", SyncTransition.DISABLE.name)
            .remove("sync_suspended").remove("manual_after_disable").remove("activated_legacy_rules")
            .remove("pending_inserts").remove("remove_queue").remove("remove_pending")
            .remove("leave_pending").remove("sync_failure").commit())
    }

    val hasPendingSyncCleanup: Boolean get() = previousDestination != null ||
        values("remove_queue").isNotEmpty() || values("remove_pending").isNotEmpty() ||
        (pendingInserts - leftPending).isNotEmpty()
    val hasBatchedSchedule get() = prefs.contains("exact_wakeups")
    val alarmKeys: Set<String> get() = values("alarms")
    val scheduledBoot: Int get() = prefs.getInt("scheduled_boot", -1)
    val overflow: Set<String> get() = values("overflow")
    val delivered: Set<String> get() = values("delivered")
    val visible: Set<String> get() = values("visible")
    val snoozes: Set<String> get() = values("snoozes")
    val busyCalendars: Set<String> get() = values("busy_calendars")
    val destination: String? get() = prefs.getString("destination", null)
    val previousDestination: String? get() = prefs.getString("previous_destination", null)
    val leaving: Set<String> get() = values("left_events")
    val exports: Set<String> get() = values("exports")
    val calendarOwner: String get() = synchronized(lock) {
        prefs.getString("owner", null) ?: UUID.randomUUID().toString().also {
            check(prefs.edit().putString("owner", it).commit())
        }
    }

    fun pauseForRestore() = synchronized(lock) {
        check(prefs.edit().putString("generation", UUID.randomUUID().toString())
            .putBoolean("restore_pending", true).remove("snoozes").remove("delivered")
            .remove("sync_transition").commit())
    }

    fun resumeAfterRestore() = synchronized(lock) {
        check(prefs.edit().putBoolean("restore_pending", false).commit())
    }

    fun requestReminders() { check(prefs.edit().putBoolean("reminders_requested", true).commit()) }

    fun values(key: String): Set<String> = prefs.getStringSet(key, emptySet()).orEmpty().toSet()

    fun save(key: String, values: Set<String>) { check(prefs.edit().putStringSet(key, values.toSet()).commit()) }

    fun recordDelivery(visible: Set<String>, delivered: Set<String>, overflow: Set<String> = this.overflow) {
        check(prefs.edit().putStringSet("visible", visible).putStringSet("delivered", delivered)
            .putStringSet("overflow", overflow).commit())
    }

    fun recordSchedule(alerts: Set<String>, wakeups: Set<String>, boot: Int = -1) {
        check(prefs.edit().putStringSet("alarms", alerts).putStringSet("exact_wakeups", wakeups)
            .putInt("scheduled_boot", boot).commit())
    }

    fun changeDestination(identity: String, move: Boolean) {
        val current = destination
        if (identity == current) return
        val edit = prefs.edit().putString("destination", identity)
        if (move && current != null) {
            edit.putString("previous_destination", current)
        } else {
            val previous = listOfNotNull(current, previousDestination).toSet()
            edit.remove("previous_destination").putStringSet("left_events", leaving + exports.filter {
                it.substringBefore('|') in previous && it !in values("remove_queue")
            }).putStringSet("leave_pending", leftPending + pendingInserts.filter {
                it.substringBefore('|') in previous && it !in values("remove_pending")
            })
        }
        check(edit.commit())
    }

    val suspendedRules get() = values("suspended_rules")

    fun replaceSuspendedRules(rules: Set<String>) {
        check(prefs.edit().putStringSet("suspended_rules", rules)
            .remove("sync_suspended").remove("manual_after_disable").remove("activated_legacy_rules").commit())
    }

    fun activateRule(token: String) = synchronized(lock) {
        if (values("sync_suspended").isNotEmpty()) {
            save("activated_legacy_rules", values("activated_legacy_rules") + token)
        } else {
            val suspended = suspendedRules
            if (token in suspended) replaceSuspendedRules(suspended - token)
        }
    }

    val syncTransition get() = prefs.getString("sync_transition", null)?.let(SyncTransition::valueOf)

    fun beginSyncEnable() {
        check(prefs.edit().putString("sync_transition", SyncTransition.ENABLE.name).commit())
    }

    fun finishSyncTransition(transition: SyncTransition) {
        val edit = prefs.edit().remove("sync_transition")
        if (transition == SyncTransition.ENABLE) {
            edit.remove("suspended_rules").remove("sync_suspended")
                .remove("manual_after_disable").remove("activated_legacy_rules")
        }
        check(edit.commit())
    }

    fun suspendSync(managed: Set<String>, rules: Set<String>, remove: Boolean) {
        val pending = pendingInserts.filterTo(mutableSetOf()) { "/managed/" in it }
        val edit = prefs.edit().putStringSet("suspended_rules", rules)
            .putString("sync_transition", SyncTransition.DISABLE.name)
            .remove("sync_suspended").remove("manual_after_disable").remove("activated_legacy_rules")
        if (remove) edit.putStringSet("remove_queue", values("remove_queue") + managed)
            .putStringSet("remove_pending", values("remove_pending") + pending)
        else edit.putStringSet("left_events", leaving + managed)
            .putStringSet("leave_pending", values("leave_pending") + (pending - values("remove_pending")))
        check(edit.commit())
    }

    val leftPending get() = values("leave_pending")
    val pendingInserts get() = values("pending_inserts")

    fun finishInsert(token: String, mapping: String?, replacedMapping: String? = null) {
        val leave = values("leave_pending")
        val remove = values("remove_pending")
        val edit = prefs.edit().putStringSet("pending_inserts", pendingInserts - token)
            .putStringSet("leave_pending", leave - token).putStringSet("remove_pending", remove - token)
        if (mapping != null) {
            edit.putStringSet("exports", exports - listOfNotNull(replacedMapping).toSet() + mapping)
            if (token in remove) edit.putStringSet("remove_queue", values("remove_queue") + mapping)
            else if (token in leave) edit.putStringSet("left_events", leaving + mapping)
        }
        check(edit.commit())
    }

    fun finishMove() { check(prefs.edit().remove("previous_destination").commit()) }

    companion object {
        private val lock = Any()
    }
}

internal enum class SyncTransition(val enabled: Boolean) { ENABLE(true), DISABLE(false) }

internal fun canScheduleCalendarAlarms(context: Context): Boolean =
    Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

internal const val CALENDAR_REMINDER_CHANNEL = "calendar_work_reminders"

/** Provision on explicit setup and before any kind of reminder is posted.
 * Keep the existing channel ID and its OS/user-controlled importance and vibration. */
internal fun ensureCalendarReminderChannel(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java)
    val label = context.appLanguageContext().getString(R.string.p7b_notification_channel)
    val existing = manager.getNotificationChannel(CALENDAR_REMINDER_CHANNEL)
    if (existing == null) {
        manager.createNotificationChannel(NotificationChannel(
            CALENDAR_REMINDER_CHANNEL, label, NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { enableVibration(true) })
    } else if (existing.name.toString() != label) {
        existing.name = label
        manager.createNotificationChannel(existing)
    }
}

internal fun canPostCalendarNotifications(context: Context): Boolean =
    context.getSystemService(NotificationManager::class.java).let { notifications ->
        notifications.areNotificationsEnabled() &&
            notifications.getNotificationChannel(CALENDAR_REMINDER_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

internal fun WorkOccurrenceKey.deviceKey() = "$rootUuid/$originalDate"

internal fun parseWorkDeviceKey(value: String): WorkOccurrenceKey? {
    val parts = value.split('/')
    if (parts.size != 2) return null
    return runCatching {
        WorkOccurrenceKey(UUID.fromString(parts[0]).toString(), LocalDate.parse(parts[1]))
    }.getOrNull()
}
