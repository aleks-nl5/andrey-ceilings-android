package com.andreyceilings.app.data.db

import com.andreyceilings.shared.db.FrozenEstimateOpenMode
import org.junit.Assert.assertEquals
import org.junit.Test

class StartupDatabaseOpenPolicyTest {
    @Test fun onlyNativeEffectCallersCanUseTheNativeEntryPoint() {
        assertEquals(setOf(
            StartupDatabaseOpenPurpose.CALENDAR_REMINDER,
            StartupDatabaseOpenPurpose.SYSTEM_CALENDAR,
            StartupDatabaseOpenPurpose.AUTOMATIC_BACKUP,
        ), StartupDatabaseOpenPurpose.entries.filter { it.nativeEffect }.toSet())
    }


    @Test fun allOrdinaryLiveOwnersShareAdmissionAndExceptionalOpensStayFull() {
        val ordinary = setOf(
            StartupDatabaseOpenPurpose.FOREGROUND, StartupDatabaseOpenPurpose.COLD_AUDIT,
            StartupDatabaseOpenPurpose.CALENDAR_REMINDER, StartupDatabaseOpenPurpose.SYSTEM_CALENDAR,
            StartupDatabaseOpenPurpose.AUTOMATIC_BACKUP,
        )
        for (purpose in StartupDatabaseOpenPurpose.entries) {
            for (canonical in listOf(false, true)) {
                for (exceptional in listOf(false, true)) {
                    val expected = if (purpose in ordinary && canonical && !exceptional)
                        FrozenEstimateOpenMode.ROUTINE_EXISTING else FrozenEstimateOpenMode.FULL
                    assertEquals(expected, startupFrozenEstimateOpenMode(purpose, canonical, exceptional))
                }
            }
        }
    }
}
