package com.andreyceilings.app

import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import androidx.test.core.app.ApplicationProvider
import com.andreyceilings.shared.navigation.AppNavigationState
import com.andreyceilings.shared.navigation.AppRoute
import com.andreyceilings.shared.navigation.SettingsPage
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MainNavigationSessionTest {
    @Test fun retainedHostRouteWinsOverAnOlderActivitySnapshot() {
        val session = MainNavigationSession()
        session.restoreOnce(null)
        val old = AppNavigationState().navigate(AppRoute.PRICES)
        session.state.value = old.navigate(AppRoute.SETTINGS)
            .openSettingsPage(SettingsPage.APPEARANCE).openSettingsPage(SettingsPage.PALETTE)
        val current = session.state.value
        session.restoreOnce(old.snapshot())
        assertEquals(AppRoute.SETTINGS, current.current)
        assertEquals(SettingsPage.PALETTE, current.settingsPage)
        assertEquals(current, session.state.value)
    }

    @Test fun recreatedHostRestoresPricesAndNestedSettingsFromRouteIds() {
        val prices = AppNavigationState().navigate(AppRoute.PRICES)
        val settings = prices.navigate(AppRoute.SETTINGS)
            .openSettingsPage(SettingsPage.APPEARANCE).openSettingsPage(SettingsPage.PALETTE)
        for (route in listOf(prices, settings, AppNavigationState().navigate(AppRoute.OBJECTS).openProject(42))) {
            val session = MainNavigationSession()
            session.restoreOnce(route.snapshot())
            assertEquals(route, session.state.value)
            assertEquals(route.back(), session.state.value.back())
        }
    }

    @Suppress("DEPRECATION")
    @Test fun mainActivityHandlesRotationAndWindowSizeChangesInCompose() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = context.packageManager.getActivityInfo(ComponentName(context, MainActivity::class.java), 0)
        val expected = ActivityInfo.CONFIG_ORIENTATION or ActivityInfo.CONFIG_SCREEN_SIZE or
            ActivityInfo.CONFIG_SCREEN_LAYOUT or ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE
        assertTrue((info.configChanges and expected) == expected)
    }
}
