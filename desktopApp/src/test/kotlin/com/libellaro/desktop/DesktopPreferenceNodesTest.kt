package com.libellaro.desktop

import java.util.UUID
import java.util.prefs.Preferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class DesktopPreferenceNodesTest {
    @Test fun historicalNodesRemainReadableAndWritableWithoutMovingSettings() {
        val root = Preferences.userRoot().node("libellaro-test-${UUID.randomUUID()}")
        try {
            val oldLocalization = root.node("com/andreyceilings/shared/localization")
            val oldDesktop = root.node("com/andreyceilings/desktop")
            oldLocalization.put("app_language", "en")
            oldLocalization.put("app_format_region", "sv-SE")
            oldDesktop.put("calendarDisplayMode", "MONTH")
            oldDesktop.putBoolean("calendarShowWeekNumbers", false)
            oldDesktop.put("monobank_currency_cache", "cached rates")

            val localization = DesktopPreferenceNodes.localization(root)
            val desktop = DesktopPreferenceNodes.desktop(root)
            assertEquals(oldLocalization.absolutePath(), localization.absolutePath())
            assertEquals(oldDesktop.absolutePath(), desktop.absolutePath())
            assertEquals("en", localization.get("app_language", null))
            assertEquals("sv-SE", localization.get("app_format_region", null))
            assertEquals("MONTH", desktop.get("calendarDisplayMode", null))
            assertFalse(desktop.getBoolean("calendarShowWeekNumbers", true))
            assertEquals("cached rates", desktop.get("monobank_currency_cache", null))
            localization.put("app_language", "uk")
            desktop.put("calendarDisplayMode", "WEEK")
            assertEquals("uk", oldLocalization.get("app_language", null))
            assertEquals("WEEK", oldDesktop.get("calendarDisplayMode", null))
            assertFalse(root.nodeExists("com/libellaro"))
        } finally {
            root.removeNode()
            Preferences.userRoot().flush()
        }
    }
}
