package com.andreyceilings.app

import com.andreyceilings.shared.navigation.AppNavigationState
import com.andreyceilings.shared.navigation.AppRoute
import com.andreyceilings.shared.navigation.SettingsPage

/** An identity-only restored child may be retained or exited, but never mounted
 * or newly entered while business admission is pending/denied. */
private fun AppNavigationState.hasBusinessChild(): Boolean =
    quickMeasurement || pendingQuickCreate != null || projectDetails != null ||
        measurementDetails != null || measurementCreate != null || measurementEdit != null ||
        measurementProjectPicker || measurementQuote || quoteRevision != null || projectQuote != null

internal fun startupNavigationAllowedWithoutDatabase(
    current: AppNavigationState,
    proposed: AppNavigationState,
): Boolean = proposed == current || proposed == current.back() || !proposed.hasBusinessChild()

/** Data-dependent leaves are placeholders. Recovery becomes available only
 * after opening has actually succeeded or failed, never concurrently with
 * initial DB/key/recovery admission. */
internal fun startupRouteMayRenderWithoutDatabase(route: AppNavigationState, opening: Boolean): Boolean {
    if (route.hasBusinessChild()) return false
    return when (route.current) {
        AppRoute.DASHBOARD -> true
        AppRoute.SETTINGS -> !opening || route.settingsPage in setOf(
            SettingsPage.ROOT, SettingsPage.APPEARANCE, SettingsPage.PALETTE,
            SettingsPage.DASHBOARD, SettingsPage.CALCULATIONS, SettingsPage.PRECISION,
            SettingsPage.DATA, SettingsPage.SYSTEM, SettingsPage.DATABASE, SettingsPage.ABOUT,
        )
        else -> false
    }
}
