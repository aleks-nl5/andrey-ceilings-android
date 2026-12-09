package com.andreyceilings.app.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import com.andreyceilings.shared.adaptive.AdaptiveNavigation
import com.andreyceilings.shared.navigation.AppSideNavigation
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Add
import com.andreyceilings.shared.navigation.measurementQuickCreateLabel
import com.andreyceilings.shared.navigation.objectQuickCreateLabel
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import com.andreyceilings.app.AppTab
import com.andreyceilings.shared.navigation.AppDestination
import com.andreyceilings.shared.navigation.AppFloatingNavigation
import com.andreyceilings.shared.navigation.NavigationFeedback

import com.andreyceilings.shared.navigation.appRouteDisplayTitle
import com.andreyceilings.shared.navigation.calculatorNavigationCaption

/**
 * Android-only adapter: tab routing, system inset and native haptics.
 * Layout, shape, selected state, original M3 ripple and long-press mechanics
 * are implemented once in shared/commonMain/navigation/AppChrome.kt.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FloatingNavigationBar(
    selectedTab: AppTab,
    darkTheme: Boolean,
    onSelect: (AppTab) -> Unit,
    onQuickCreate: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    layout: AdaptiveNavigation = AdaptiveNavigation.BOTTOM,
    onToggleExpanded: (() -> Unit)? = null,
) {
    val androidView = LocalView.current
    val navigationInset = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    val newMeasurement = measurementQuickCreateLabel()
    val calculator = appRouteDisplayTitle(AppTab.CALCULATOR)
    val calculatorShort = calculatorNavigationCaption()
    val dashboard = appRouteDisplayTitle(AppTab.DASHBOARD)
    val objects = appRouteDisplayTitle(AppTab.OBJECTS)
    val calendar = appRouteDisplayTitle(AppTab.CALENDAR)
    val destinations = listOf(
        AppDestination(AppTab.DASHBOARD.name, dashboard, dashboard, Icons.Default.Dashboard),
        AppDestination(
            AppTab.OBJECTS.name, objects, objects, Icons.Default.Business,
            quickCreateLabel = objectQuickCreateLabel()
        ),
        AppDestination(
            id = "new-measurement", title = newMeasurement, caption = "", icon = Icons.Default.Add,
            actionOnly = true
        ),
        AppDestination(AppTab.CALCULATOR.name, calculator, calculatorShort, Icons.Default.Calculate),
        AppDestination(AppTab.CALENDAR.name, calendar, calendar, Icons.Default.CalendarMonth)
    )

    val select: (String) -> Unit = { id -> onSelect(AppTab.valueOf(id)) }
    val quickCreate: (String) -> Unit = { id ->
        onQuickCreate(if (id == "new-measurement") AppTab.MEASUREMENTS else AppTab.valueOf(id))
    }
    val feedback: (NavigationFeedback) -> Unit = { event ->
        androidView.performHapticFeedback(
            when (event) {
                NavigationFeedback.TAP -> HapticFeedbackConstants.VIRTUAL_KEY
                NavigationFeedback.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
            }
        )
    }
    if (layout == AdaptiveNavigation.BOTTOM) {
        AppFloatingNavigation(
            selectedId = selectedTab.name, destinations = destinations, darkTheme = darkTheme,
            onSelect = select, onQuickCreate = quickCreate, onFeedback = feedback,
            navigationInset = navigationInset, interactive = interactive, modifier = modifier,
        )
    } else {
        AppSideNavigation(
            layout = layout, selectedId = selectedTab.name, destinations = destinations,
            onSelect = select, onQuickCreate = quickCreate, onFeedback = feedback,
            topInset = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding(),
            bottomInset = navigationInset, interactive = interactive, modifier = modifier,
            onToggleExpanded = onToggleExpanded,
        )
    }
}
