package com.andreyceilings.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.andreyceilings.app.data.db.CeilingsDatabase
import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.measurement.MeasurementCreateNavigationGuard
import com.andreyceilings.shared.measurement.MeasurementsScreen
import com.andreyceilings.shared.navigation.AppNavigationState

/** Android supplies the unlocked SQLCipher session and system insets; UI and actions are CMP. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MeasurementsHost(
    database: CeilingsDatabase?, navigation: AppNavigationState, precision: MeasurementPrecision,
    navigationGuard: MeasurementCreateNavigationGuard,
    onNavigate: (AppNavigationState) -> Unit,
    initialSearch: String = "",
    searchRequest: Int = 0,
    headerVisibleFraction: Float = 1f,
    onPickerHeaderProgress: (Float) -> Unit = {},
    active: Boolean = true,
    ownsEntry: (() -> Boolean)? = null,
    onRegistryDeleteBusy: (Boolean) -> Unit = {},
    bottomChromeReserve: Dp = 84.dp,
) {
    val fullscreen by navigationGuard.fullscreen.collectAsState()
    MeasurementsScreen(database?.objectsClientsStore,
        navigation, precision,
        contentPadding = if (navigation.measurementEdit != null || navigation.measurementCreate != null) measurementEditorPadding()
        else PaddingValues(start = 16.dp, end = 16.dp,
            top = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding() + 72.dp,
            bottom = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding() + if (fullscreen) 0.dp else bottomChromeReserve),
        systemTopInset = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding(),
        navigationGuard = navigationGuard, onNavigate = onNavigate, initialSearch = initialSearch, searchRequest = searchRequest, headerVisibleFraction = headerVisibleFraction,
        onPickerHeaderProgress = onPickerHeaderProgress, foreground = active, ownsEntry = ownsEntry,
        onRegistryDeleteBusy = onRegistryDeleteBusy)
}

/** The editor supplies its own chrome and applies the keyboard inset after consuming system bars. */
@Composable
internal fun measurementEditorPadding(): PaddingValues {
    val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
    return PaddingValues(
        start = maxOf(12.dp, bars.calculateStartPadding(direction)),
        top = bars.calculateTopPadding(),
        end = maxOf(12.dp, bars.calculateEndPadding(direction)),
        bottom = bars.calculateBottomPadding()
    )
}
