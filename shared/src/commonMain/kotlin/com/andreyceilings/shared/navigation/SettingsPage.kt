package com.andreyceilings.shared.navigation

enum class SettingsPage(val parent: SettingsPage? = null) {
    ROOT,
    CALENDAR(ROOT),
    CALENDAR_WORK(CALENDAR),
    CALENDAR_REMINDERS(CALENDAR),
    CALENDAR_SYSTEM(CALENDAR),
    CALCULATIONS(ROOT),
    APPEARANCE(ROOT),
    DASHBOARD(APPEARANCE),
    DATA(ROOT),
    BACKUP(DATA),
    RESTORE(DATA),
    SYSTEM(ROOT),
    DATABASE(SYSTEM),
    DIAGNOSTICS(SYSTEM),
    ABOUT(SYSTEM),
}
