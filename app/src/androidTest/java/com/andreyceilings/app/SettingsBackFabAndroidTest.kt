package com.andreyceilings.app

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.dashboard.DashboardPreferences
import com.andreyceilings.shared.localization.AppLanguageState
import com.andreyceilings.shared.localization.AppLanguageStorage
import com.andreyceilings.shared.navigation.SettingsPage
import com.andreyceilings.shared.settings.*
import com.andreyceilings.shared.theme.CeilingsTheme
import com.andreyceilings.shared.theme.ThemeMode
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals

/** One targeted regression for the owner-reported missing settings overlay. */
class SettingsBackFabAndroidTest {
    @get:Rule val compose = createComposeRule()

    @Test fun palettePageScrollRevealsBackFabAndReentryResetsIt() {
        val page = mutableStateOf(SettingsPage.PALETTE)
        val language = AppLanguageState(object : AppLanguageStorage {
            override fun read(): String? = "uk"
            override fun write(value: String) = Unit
        })
        val platform = SettingsPlatform(
            backup = PortableBackupUi(false, null, {}),
            automaticBackup = AutomaticBackupUi(
                periodic = false, background = false, period = BackupPeriod.DAILY,
                folder = null, passwordSaved = false, status = null, confirmingDisable = false,
                setPeriodic = {}, setBackground = {}, setPeriod = {}, chooseFolder = {},
                savePassword = {}, dismissDisable = {}, confirmDisable = {},
            ),
            restore = RestoreUi(false, null, false, false, { _, _ -> }, {}, {}),
            database = DatabaseSettingsUi(false, "", null, false, {}, {}, {}),
            diagnostics = DiagnosticsUi(null, false, {}, null),
            version = null,
        )
        compose.setContent {
            CeilingsTheme(darkTheme = false) {
                SettingsScreen(
                    page = page.value,
                    onOpen = { page.value = it },
                    onBack = { page.value = page.value.parent ?: SettingsPage.ROOT },
                    onPriceList = {},
                    themeMode = ThemeMode.LIGHT,
                    onThemeChange = {},
                    appLanguage = language,
                    calendarStore = null,
                    showWeekNumbers = false,
                    onShowWeekNumbersChange = {},
                    precision = MeasurementPrecision.ONE_MILLIMETER,
                    onPrecisionChange = {},
                    dashboardPreferences = DashboardPreferences.default,
                    onDashboardPreferences = {},
                    dashboardSaving = false,
                    dashboardSaveFailed = false,
                    platform = platform,
                    bottomBarPadding = PaddingValues(bottom = 72.dp),
                )
            }
        }
        val fab = compose.onNodeWithTag("settings-back-fab", useUnmergedTree = true)
        fab.assertIsNotEnabled()
        compose.onNodeWithTag("settings-scroll").performTouchInput { swipeUp() }
        compose.waitForIdle()
        fab.assertIsEnabled().assertIsDisplayed().assertHasClickAction().performClick()
        compose.runOnIdle { assertEquals(SettingsPage.APPEARANCE, page.value) }
        compose.runOnIdle { page.value = SettingsPage.PALETTE }
        compose.waitForIdle()
        fab.assertIsNotEnabled()
        compose.runOnIdle { page.value = SettingsPage.ROOT }
        compose.waitForIdle()
        fab.assertDoesNotExist()
    }
}
