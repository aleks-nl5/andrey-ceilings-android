package com.andreyceilings.app.data.backup

import java.util.Date
import org.junit.Assert.*
import org.junit.Test

class BackupFileNamesTest {
    @Test fun manualAndAutomaticNamesAreDistinct() {
        val date = Date(1700000000000L)
        val manual = BackupFileNames.manual(date)
        val auto = BackupFileNames.automatic(date)
        assertTrue(manual.matches(Regex("Libellaro_\\d{8}_\\d{6}\\.lbrb")))
        assertTrue(auto.matches(Regex("Libellaro_auto_\\d{8}_\\d{6}\\.lbrb")))
        assertNull(BackupFileNames.automaticStamp(manual))
        assertNull(BackupFileNames.automaticStamp(BackupFileNames.partial()))
        assertNotNull(BackupFileNames.automaticStamp(auto))
        assertNull(BackupFileNames.automaticStamp("stelapro-portable-backup.stpb"))
        assertNull(BackupFileNames.automaticStamp("Libellaro_auto_20261129_130000.lbrb.copy"))
    }

    @Test fun legacyAndCurrentAutomaticCopiesSortByTimestampNotPrefix() {
        val names = listOf("Libellaro_auto_20261129_130000.lbrb", "СтеляПро_20261130_100000.stpb",
            "Libellaro_20261130_120000.lbrb", "СтеляПро_20261128_100000.stpb")
        val ordered = names.filter { BackupFileNames.automaticStamp(it) != null }
            .sortedByDescending { BackupFileNames.automaticStamp(it) }
        assertEquals(listOf(names[1], names[0], names[3]), ordered)
    }
}
