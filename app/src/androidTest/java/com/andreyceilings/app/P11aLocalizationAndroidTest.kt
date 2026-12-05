package com.andreyceilings.app

import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.andreyceilings.app.calendar.localizedCalendarTypeLabel
import com.andreyceilings.shared.calendar.CalendarWorkType
import com.andreyceilings.app.data.db.DatabaseStartupDiagnostics
import com.andreyceilings.app.data.security.StorageSpaceGuard
import com.andreyceilings.app.ui.settings.SettingsMessage
import com.andreyceilings.shared.localization.AndroidAppLanguageResources
import com.andreyceilings.shared.localization.AppLanguage
import com.andreyceilings.shared.localization.AppLanguagePreference
import com.andreyceilings.shared.localization.AppLanguageState
import com.andreyceilings.shared.localization.AppLanguageStorage
import com.andreyceilings.shared.localization.localizedAndroidContext
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import org.junit.Rule
import org.junit.Test

class P11aLocalizationAndroidTest {
    @get:Rule val compose = createComposeRule()

    @Test fun activeNativeFeedbackChangesLanguageWithItsOriginalArgumentsAndSession() {
        val language = AppLanguageState(object : AppLanguageStorage {
            override fun read(): String = "uk"
            override fun write(value: String) = Unit
        })
        val report = DatabaseStartupDiagnostics.report(IllegalStateException("private client data"))
        val warning = StorageSpaceGuard.StartupWarning(19, 512)
        val restore = SettingsMessage.join(listOf(
            SettingsMessage(R.string.p8a_native_restore_failed, report.code),
            SettingsMessage(R.string.p8a_native_checkpoint_short, 1, 23, 12),
        ), "\n")
        val custom = CalendarWorkType("custom", "Власна робота", 0, "", 60, false)
        var observed: List<String> = emptyList()
        var remembered: Any? = null

        compose.setContent {
            AndroidAppLanguageResources(language) {
                val strings = localizedAndroidContext()
                val visit = remember { Any() }
                val feedback = listOf(
                    strings.getString(R.string.database_active),
                    report.localizedStatus(strings),
                    warning.localizedText(strings),
                    restore.text(strings),
                    strings.localizedCalendarTypeLabel(emptyList(), "MEASURE"),
                    strings.localizedCalendarTypeLabel(emptyList(), "INSTALL"),
                    strings.localizedCalendarTypeLabel(emptyList(), "DELIVER"),
                    strings.localizedCalendarTypeLabel(emptyList(), "OTHER"),
                    strings.localizedCalendarTypeLabel(listOf(custom), custom.code),
                )
                Text(feedback.joinToString("\n"))
                SideEffect {
                    remembered = visit
                    observed = feedback
                }
            }
        }
        val ukrainian = compose.runOnIdle { observed }
        val visit = compose.runOnIdle { remembered }
        compose.runOnIdle { language.select(AppLanguagePreference.Explicit(AppLanguage.ENGLISH)) }
        val english = compose.runOnIdle { observed }
        compose.onNodeWithText(english.joinToString("\n")).assertExists()
        assertSame(visit, compose.runOnIdle { remembered })
        for ((before, after) in ukrainian.dropLast(1).zip(english.dropLast(1))) assertNotEquals(before, after)
        assertEquals(listOf("Замір", "Монтаж", "Доставка", "Інша робота"), ukrainian.subList(4, 8))
        assertEquals(listOf("Measurement", "Installation", "Delivery", "Other work"), english.subList(4, 8))
        assertEquals(custom.label, ukrainian.last())
        assertEquals(custom.label, english.last())
        assertFalse(english.any { "private client data" in it })
        assertEquals(true, english[1].contains(report.code) && english[3].contains(report.code))
        assertEquals(true, english[2].contains("19") && english[2].contains("512"))
    }
}
