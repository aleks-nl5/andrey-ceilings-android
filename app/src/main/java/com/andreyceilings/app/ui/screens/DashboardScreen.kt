package com.andreyceilings.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.andreyceilings.shared.dashboard.CurrencyRatesStore
import com.andreyceilings.shared.dashboard.MonobankCurrencyGateway
import com.andreyceilings.shared.dashboard.dashboardClockMillis
import com.andreyceilings.shared.dashboard.dashboardTodayLabel
import com.andreyceilings.shared.dashboard.currencyLocalDateTimeLabel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.andreyceilings.app.data.db.CeilingsDatabase
import com.andreyceilings.shared.dashboard.DashboardScreen as SharedDashboardScreen
import com.andreyceilings.shared.dashboard.DashboardPreferences
import com.andreyceilings.shared.dashboard.DashboardStore
import com.andreyceilings.shared.localization.LocalRegionalFormat

/** Thin Android host: the actual dashboard is shared CMP UI and SQLDelight state. */
@Composable
internal fun DashboardScreen(
    database: CeilingsDatabase?,
    preferences: DashboardPreferences,
    onCeilings: () -> Unit,
    onObjects: () -> Unit,
    onClients: () -> Unit,
    onEstimates: () -> Unit,
    onCalendar: () -> Unit,
    onCalendarEdit: (com.andreyceilings.shared.calendar.CalendarEditorRoute) -> Unit,
    databaseOpening: Boolean = false,
    foreground: Boolean = true,
    ownsEntry: () -> Boolean = { true },
) {
    val store = remember(database) { database?.objectsClientsStore?.let(::DashboardStore) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var calendarActivation by remember { mutableIntStateOf(0) }
    if (foreground) DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) calendarActivation++
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gateway = remember(context) { MonobankCurrencyGateway(AndroidCurrencyRatesCache(context)) }
    DisposableEffect(gateway) { onDispose { gateway.close() } }
    val currencyStore = remember(gateway) {
        CurrencyRatesStore(gateway, ::dashboardClockMillis)
    }
    val currencyState by currencyStore.state.collectAsState()
    if (foreground) LaunchedEffect(currencyStore) { currencyStore.start() }
    if (foreground) LaunchedEffect(currencyStore) {
        while (true) {
            delay(30_000L)
            currencyStore.tick()
        }
    }

    val region = LocalRegionalFormat.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SharedDashboardScreen(
            store = store,
            databaseOpening = databaseOpening,
            preferences = preferences,
            onCeilings = onCeilings,
            onObjects = onObjects,
            onClients = onClients,
            onEstimates = onEstimates,
            onCalendar = onCalendar,
            todayLabel = dashboardTodayLabel(currencyState.nowMillis, region = region),
            nowMillis = currencyState.nowMillis,
            currencyRates = currencyState,
            onCurrencyRefresh = { if (ownsEntry()) scope.launch { currencyStore.refresh() } },
            onCurrencyMessageDismiss = { if (ownsEntry()) currencyStore.dismissMessage(it) },
            onMonobank = {
                if (ownsEntry()) runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://monobank.ua/"))
                    )
                }
            },
            formatCurrencyDate = { millis -> currencyLocalDateTimeLabel(millis, region = region) },
            calendar = database?.objectsClientsStore?.calendar,
            onCalendarEdit = onCalendarEdit,
            calendarActivation = calendarActivation,
            foreground = foreground,
        )
    }
}
