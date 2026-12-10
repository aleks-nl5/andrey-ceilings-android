package com.andreyceilings.app.data.backup

import android.content.Context

enum class BackupSchedule(val label: String) {
    DAILY("Щодня"),
    WEEKLY("Щотижня"),
    MONTHLY("Щомісяця")
}

/** Persists which automatic backup triggers are enabled on this installation. */
object AutomaticBackupSettings {
    private const val PREFS = "automatic_backup_modes_v1"
    private const val KEY_SCHEDULE = "schedule"
    private const val KEY_PERIODIC = "periodic_enabled"
    private const val KEY_BACKGROUND = "background_enabled"
    private const val LEGACY_KEY_DATABASE_CHANGE = "database_change_enabled"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun schedule(context: Context): BackupSchedule =
        runCatching { BackupSchedule.valueOf(prefs(context).getString(KEY_SCHEDULE, BackupSchedule.DAILY.name)!!) }
            .getOrDefault(BackupSchedule.DAILY)

    fun setSchedule(context: Context, schedule: BackupSchedule) {
        prefs(context).edit().putString(KEY_SCHEDULE, schedule.name).apply()
    }

    fun periodicEnabled(context: Context) = prefs(context).getBoolean(KEY_PERIODIC, false)
    fun backgroundEnabled(context: Context) = prefs(context).getBoolean(KEY_BACKGROUND, false)

    fun setPeriodicEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_PERIODIC, enabled).apply()
        if (!enabled) automaticBackupPublication.invalidateTrigger(AutomaticBackupTrigger.PERIODIC)
    }

    fun setBackgroundEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BACKGROUND, enabled).apply()
        if (!enabled) automaticBackupPublication.invalidateTrigger(AutomaticBackupTrigger.BACKGROUND)
    }

    /** Disable both triggers atomically before asynchronous file cleanup. */
    fun disableBoth(context: Context) {
        prefs(context).edit().putBoolean(KEY_PERIODIC, false).putBoolean(KEY_BACKGROUND, false).apply()
    }

    /** Remove only the retired trigger preference, without touching backup files or credentials. */
    fun removeLegacyDatabaseChangeMode(context: Context) {
        val preferences = prefs(context)
        if (preferences.contains(LEGACY_KEY_DATABASE_CHANGE)) {
            preferences.edit().remove(LEGACY_KEY_DATABASE_CHANGE).apply()
        }
    }

    internal fun triggerEnabled(context: Context, trigger: AutomaticBackupTrigger): Boolean =
        trigger.enabled(periodicEnabled(context), backgroundEnabled(context))

    fun anyEnabled(context: Context) =
        periodicEnabled(context) || backgroundEnabled(context)
}
