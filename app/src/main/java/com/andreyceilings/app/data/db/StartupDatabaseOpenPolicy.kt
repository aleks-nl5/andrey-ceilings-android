package com.andreyceilings.app.data.db

import com.andreyceilings.shared.db.FrozenEstimateOpenMode

internal enum class StartupDatabaseOpenPurpose { VERIFIED, FOREGROUND, COLD_AUDIT }

/** Exceptional/unknown opens are conservative. Driver independently forces
 * full audit on schema creation or migration even if this requests routine. */
internal fun startupFrozenEstimateOpenMode(
    purpose: StartupDatabaseOpenPurpose,
    canonicalExisting: Boolean,
    exceptionalRecovery: Boolean,
): FrozenEstimateOpenMode = if (purpose != StartupDatabaseOpenPurpose.VERIFIED &&
    canonicalExisting && !exceptionalRecovery) FrozenEstimateOpenMode.ROUTINE_EXISTING
else FrozenEstimateOpenMode.FULL
