package com.andreyceilings.app.data.db

import com.andreyceilings.shared.db.FrozenEstimateOpenMode
import org.junit.Assert.assertEquals
import org.junit.Test

class StartupDatabaseOpenPolicyTest {
    @Test fun onlyOrdinaryCanonicalForegroundAndAuditWorkerCanDeferHistory() {
        for (purpose in StartupDatabaseOpenPurpose.entries) {
            for (canonical in listOf(false, true)) {
                for (exceptional in listOf(false, true)) {
                    val expected = if (purpose != StartupDatabaseOpenPurpose.VERIFIED && canonical && !exceptional)
                        FrozenEstimateOpenMode.ROUTINE_EXISTING else FrozenEstimateOpenMode.FULL
                    assertEquals(expected, startupFrozenEstimateOpenMode(purpose, canonical, exceptional))
                }
            }
        }
    }
}
