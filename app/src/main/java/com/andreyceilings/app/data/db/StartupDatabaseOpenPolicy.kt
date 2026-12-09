package com.andreyceilings.app.data.db

import com.andreyceilings.shared.db.FrozenEstimateOpenMode

internal enum class StartupDatabaseOpenPurpose(val ordinaryLive: Boolean, val nativeEffect: Boolean = false) {
    VERIFIED(false),
    FOREGROUND(true),
    COLD_AUDIT(true),
    CALENDAR_REMINDER(true, nativeEffect = true),
    SYSTEM_CALENDAR(true, nativeEffect = true),
    AUTOMATIC_BACKUP(true, nativeEffect = true),
}

/** Exceptional/unknown opens are conservative. Driver independently forces
 * full audit on schema creation or migration even if this requests routine. */
internal fun startupFrozenEstimateOpenMode(
    purpose: StartupDatabaseOpenPurpose,
    canonicalExisting: Boolean,
    exceptionalRecovery: Boolean,
): FrozenEstimateOpenMode = if (purpose.ordinaryLive &&
    canonicalExisting && !exceptionalRecovery) FrozenEstimateOpenMode.ROUTINE_EXISTING
else FrozenEstimateOpenMode.FULL
