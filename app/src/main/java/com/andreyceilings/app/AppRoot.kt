package com.andreyceilings.app

import com.andreyceilings.shared.localization.appLanguageContext
import com.andreyceilings.shared.ui.CeilingsLoadingBar
import com.andreyceilings.shared.calendar.*

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.FrameMetrics
import android.net.Uri
import android.widget.Toast
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.andreyceilings.app.data.PerformanceDiagnosticsLog
import com.andreyceilings.app.data.PerformanceDiagnosticsSettings
import com.andreyceilings.app.data.db.CeilingsDatabase
import com.andreyceilings.app.data.backup.BackupPasswordStore
import com.andreyceilings.app.data.backup.AutomaticBackupScheduler
import com.andreyceilings.app.data.backup.AutomaticBackupSettings
import com.andreyceilings.app.data.backup.BackupSchedule
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import com.andreyceilings.shared.objects.CardSwipeState
import com.andreyceilings.shared.objects.dismissCardSwipeOnInteraction
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.view.WindowCompat
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.andreyceilings.shared.localization.AppLanguageState
import com.andreyceilings.shared.theme.CeilingsEdge
import com.andreyceilings.shared.theme.CeilingsEdgeDefaults
import com.andreyceilings.shared.theme.CeilingsEdgeGradient
import com.andreyceilings.shared.navigation.AppHeader
import com.andreyceilings.shared.navigation.AppNavigationState
import com.andreyceilings.shared.settings.SettingsScreen
import com.andreyceilings.app.ui.settings.androidSettingsPlatform
import com.andreyceilings.app.ui.settings.rememberIssuerImagePicker
import com.andreyceilings.shared.settings.DocumentSettingsStore
import com.andreyceilings.shared.settings.ProvideDocumentMoneySettings
import com.andreyceilings.shared.calculator.rememberQuickCalculatorSession
import com.andreyceilings.shared.settings.DiscardDocumentSettingsDialog
import com.andreyceilings.shared.navigation.AppPredictiveBackSurface
import com.andreyceilings.shared.navigation.AppQuickCreate
import com.andreyceilings.shared.navigation.AppRoute
import com.andreyceilings.shared.navigation.GuardedBackGesture
import com.andreyceilings.shared.navigation.navigationPeerSection
import com.andreyceilings.shared.navigation.rememberAndroidObjectsNavigation
import com.andreyceilings.shared.navigation.rememberAndroidAppNavigation
import com.andreyceilings.shared.navigation.SettingsPage
import com.andreyceilings.shared.navigation.QuoteRevision
import com.andreyceilings.shared.estimate.QuoteRouteExit
import com.andreyceilings.shared.localization.localizedAndroidContext
import com.andreyceilings.shared.theme.LocalPaletteEnvironment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.andreyceilings.shared.navigation.rememberAppBackPreview
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.andreyceilings.shared.dashboard.DashboardPreferences
import com.andreyceilings.shared.registry.QuoteRegistryScreen
import com.andreyceilings.shared.registry.ConsolidatedQuoteRoute
import com.andreyceilings.shared.dashboard.RegistrySearchDialog
import com.andreyceilings.shared.registry.GlobalRegistryTarget
import com.andreyceilings.shared.dashboard.RegistrySearchAction
import com.andreyceilings.app.ui.theme.CeilingsTheme
import com.andreyceilings.app.ui.theme.ThemeMode
import com.andreyceilings.app.ui.theme.ThemeModeSelector
import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.app.ui.screens.*
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.collect
import java.util.concurrent.atomic.AtomicLong

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

// Android UI remains a thin adapter over the single commonMain route enum.
internal typealias AppTab = AppRoute

internal val navigationStateSaver = Saver<AppNavigationState, ArrayList<String>>(
    save = { ArrayList(it.snapshot()) },
    restore = { AppNavigationState.restore(it).restoreCeilingWorkspace() }
)

@Composable
internal fun CeilingsApp(
    databaseStatus: String, database: CeilingsDatabase?, onDatabaseReplaced: (CeilingsDatabase) -> Unit,
    themeMode: ThemeMode, onThemeModeChange: (ThemeMode) -> Unit,
    initialNavigation: AppNavigationState = AppNavigationState(),
    notificationWork: WorkOccurrenceKey? = null,
    onNotificationOpened: () -> Unit = {},
    notificationCalendar: Boolean = false,
    onNotificationCalendarOpened: () -> Unit = {},
    navigationState: MutableState<AppNavigationState>? = null,
    databaseOpening: Boolean = false,
    appLanguage: AppLanguageState,
) {
    val documentSettings = database?.documentSettings
    ProvideDocumentMoneySettings(documentSettings) {
        com.andreyceilings.app.calendar.AndroidCalendarIntegrationHost(database?.objectsClientsStore?.calendar) {
            CeilingsAppContent(
                databaseStatus, database, onDatabaseReplaced, themeMode, onThemeModeChange,
                initialNavigation, appLanguage, notificationWork, onNotificationOpened,
                notificationCalendar, onNotificationCalendarOpened, documentSettings, navigationState, databaseOpening,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CeilingsAppContent(
    databaseStatus: String,
    database: CeilingsDatabase?,
    onDatabaseReplaced: (CeilingsDatabase) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    initialNavigation: AppNavigationState,
    appLanguage: AppLanguageState,
    notificationWork: WorkOccurrenceKey?,
    onNotificationOpened: () -> Unit,
    notificationCalendar: Boolean,
    onNotificationCalendarOpened: () -> Unit,
    documentSettings: DocumentSettingsStore?,
    navigationState: MutableState<AppNavigationState>?,
    databaseOpening: Boolean,
) {
    val routeState = navigationState ?: rememberSaveable(stateSaver = navigationStateSaver) {
        mutableStateOf(initialNavigation.restoreCeilingWorkspace())
    }
    var navigation by routeState
    val objectsNavigation = if (BuildConfig.OBJECTS_NAV3_ENABLED) rememberAndroidObjectsNavigation() else null
    val appNavigation = if (objectsNavigation != null) rememberAndroidAppNavigation() else null
    val cardSwipes = remember(database) { CardSwipeState() }
    LaunchedEffect(navigation, cardSwipes) { cardSwipes.dismiss() }
    val editorSession: MeasurementEditorSession = androidx.lifecycle.viewmodel.compose.viewModel()
    val measurementCreateNavigationGuard = editorSession.navigationGuard
    val projectOperations = editorSession.projectOperations
    fun nav3ProjectBusy() = objectsNavigation != null && projectOperations.busy
    fun projectOperationRevision() = if (objectsNavigation != null) projectOperations.revision else 0L
    SideEffect {
        if (objectsNavigation != null && database != null) editorSession.nav3Database = database
        measurementCreateNavigationGuard.quoteSession.navigate(navigation)
        measurementCreateNavigationGuard.bindQuotes(database?.objectsClientsStore?.measurementDetails?.elements)
    }
    val measurementFullscreen by measurementCreateNavigationGuard.fullscreen.collectAsState()
    val tab = navigation.current
    val settingsVisible = tab == AppTab.SETTINGS && !navigation.quickMeasurement
    val settingsPlatform = androidSettingsPlatform(
        navigation.settingsPage.takeIf { settingsVisible }, database, databaseStatus, { replacement ->
            if (objectsNavigation != null) editorSession.nav3Database = replacement
            onDatabaseReplaced(replacement)
        },
    )
    val registryState = rememberSaveableStateHolder()
    var sessionGeneration by remember { mutableIntStateOf(0) }
    var lastDatabase by remember { mutableStateOf(database) }
    if (lastDatabase !== database) {
        val hadSession = lastDatabase != null
        SideEffect {
            if (hadSession) {
                AppRoute.entries.forEach { registryState.removeState(it.name) }
                registryState.removeState("quick-measurement")
                registryState.removeState("ceiling-workspace")
                sessionGeneration++
            }
            lastDatabase = database
        }
    }
    var objectsStartInClients by rememberSaveable { mutableStateOf(false) }
    var clientsBackToObjects by rememberSaveable { mutableStateOf(false) }
    var returnToProjectsRequest by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    var tabChangedAt by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var lastBackPressTime by remember { mutableStateOf(0L) }
    val predictiveBackProgress = remember { mutableFloatStateOf(0f) }
    val predictiveBackFromLeft = remember { mutableStateOf(true) }
    val backToObjectsList = tab == AppTab.OBJECTS && navigation.projectDetails == null &&
        !navigation.quickMeasurement && clientsBackToObjects
    val context = LocalContext.current
    val dashboardSettings: DashboardSettingsSession = androidx.lifecycle.viewmodel.compose.viewModel {
        DashboardSettingsSession(context.applicationContext as android.app.Application)
    }
    val dashboardPreferences = dashboardSettings.preferences
    val calendarStore = remember(database) { database?.objectsClientsStore?.calendar }
    val calendarStorage = remember(context) { context.getSharedPreferences("calendar_display", 0) }
    var calendarMode by remember(calendarStorage) {
        mutableStateOf(runCatching { CalendarDisplayMode.valueOf(calendarStorage.getString("mode", null).orEmpty()) }
            .getOrDefault(CalendarDisplayMode.WEEK))
    }
    var showWeekNumbers by remember(calendarStorage) { mutableStateOf(calendarStorage.getBoolean("showWeekNumbers", true)) }
    fun setShowWeekNumbers(value: Boolean) {
        showWeekNumbers = value
        calendarStorage.edit().putBoolean("showWeekNumbers", value).apply()
    }
    fun setCalendarMode(mode: CalendarDisplayMode) {
        calendarMode = mode
        calendarStorage.edit().putString("mode", mode.name).apply()
    }
    val firstWeekday = kotlinx.datetime.DayOfWeek.entries[(java.util.Calendar.getInstance().firstDayOfWeek + 5) % 7]
    LaunchedEffect(calendarStore, calendarMode, firstWeekday) { calendarStore?.warmCurrentPeriod(calendarMode, firstWeekday) }
    val fallbackCalendarEditor = remember { mutableStateOf<CalendarEditorRoute?>(null) }
    var calendarEditor by (calendarStore?.editorRouteState ?: fallbackCalendarEditor)
    LaunchedEffect(notificationWork, calendarStore, calendarEditor == null, settingsPlatform.restore.blocksNavigation, nav3ProjectBusy()) {
        if (!nav3ProjectBusy() && !settingsPlatform.restore.blocksNavigation && notificationWork != null && calendarStore != null) {
            if (calendarEditor == null) {
                calendarEditor = CalendarEditorRoute.Open(notificationWork)
                onNotificationOpened()
            }
        }
    }
    val fallbackProjectCalendar = remember { mutableStateOf<String?>(null) }
    var projectCalendar by (calendarStore?.projectCalendarRoute ?: fallbackProjectCalendar)
    val projectCalendarStates = key(database) { rememberSaveableStateHolder() }
    var calendarReturnOverlay by remember(database) { mutableStateOf<Triple<List<String>, CalendarEditorRoute, String?>?>(null) }
    var completionProject by remember(database) { mutableStateOf<Pair<String, WorkOccurrenceKey>?>(null) }
    var detachedCalendarWorks by remember(database) { mutableIntStateOf(0) }
    val calendarWindow = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false,
        decorFitsSystemWindows = false)
    val systemDarkTheme = isSystemInDarkTheme()
    val useDarkTheme = themeMode.usesDarkColors(systemDarkTheme)
    val formatting = com.andreyceilings.shared.localization.LocalRegionalFormat.current
    val palette = LocalPaletteEnvironment.current
    val colorScheme = MaterialTheme.colorScheme
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val language = localizedAndroidContext().resources.configuration.locales[0].toLanguageTag()
    // The Settings root includes the calendar integration warning dot; its
    // state may change while a child is open without a new database session.
    val calendarWarnings = LocalCalendarIntegrationWarnings.current
    val previewSession = remember(database, sessionGeneration, useDarkTheme, palette, colorScheme,
        configuration, density, layoutDirection, language, formatting, calendarWarnings) { Any() }
    val backPreview = rememberAppBackPreview(previewSession)
    var backLifecycleGeneration by remember { mutableIntStateOf(0) }
    val peerVisualSession = remember(previewSession, backLifecycleGeneration) { Any() }
    val peerMotion = rememberPeerSectionMotion(peerVisualSession)

    // Each tab opens with the app header visible. Previously the same TopAppBar
    // scroll state survived tab changes, so opening Price List after scrolling
    // another tab could leave the СтеляПро header collapsed until the next swipe.
    // Keying only the scroll behavior (not the app state) preserves per-screen
    // scrolling while resetting the header on navigation.
    val topAppBarScrollBehavior = key(tab) {
        TopAppBarDefaults.enterAlwaysScrollBehavior()
    }
    val isProjectDetailsOpen = !navigation.quickMeasurement && tab == AppTab.OBJECTS && navigation.projectDetails != null
    val isMeasurementDetailsOpen = (navigation.quickMeasurement || isProjectDetailsOpen || tab == AppTab.MEASUREMENTS) &&
        (navigation.measurementDetails != null || navigation.measurementCreate != null || navigation.measurementEdit != null)
    val isMeasurementEditOpen = isMeasurementDetailsOpen &&
        (navigation.measurementEdit != null || navigation.measurementCreate != null)
    var projectTitleProgress by remember { mutableFloatStateOf(0f) }
    var pickerTitleProgress by remember { mutableFloatStateOf(0f) }
    // Let the shared title own details scrolling rather than enterAlways showing
    // the original toolbar during a reverse swipe.
    val passiveDetailsScroll = remember { object : NestedScrollConnection {} }
    // Collapse only after a child actually scrolls. A short list cannot hide the header.
    val contentOnlyHeaderScroll = remember(topAppBarScrollBehavior) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                val state = topAppBarScrollBehavior.state
                val delta = if (consumed.y != 0f) consumed.y else available.y.coerceAtLeast(0f)
                if (delta != 0f) state.heightOffset = (state.heightOffset + delta).coerceIn(state.heightOffsetLimit, 0f)
                state.contentOffset += consumed.y
                return Offset.Zero
            }
            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                // Snap an actually moved toolbar; never let an unconsumed short-page fling collapse it.
                val state = topAppBarScrollBehavior.state
                return if (state.collapsedFraction > 0f && state.collapsedFraction < 1f)
                    topAppBarScrollBehavior.nestedScrollConnection.onPostFling(consumed, Velocity.Zero)
                else Velocity.Zero
            }
        }
    }
    LaunchedEffect(navigation.projectDetails?.projectId) {
        projectTitleProgress = 0f
        if (navigation.projectDetails != null) {
            topAppBarScrollBehavior.state.heightOffset = 0f
        }
    }
    val isScrolling = remember { mutableStateOf(false) }
    // Track actual content displacement, not just toolbar collapse, so the shade
    // remains legible after the finger stops and goes away near the top again.
    val contentScrolledPx = remember { mutableFloatStateOf(0f) }
    // Keep app chrome transparent so the window background is visible behind the system bars.
    val appBarColor = androidx.compose.ui.graphics.Color.Transparent
    SideEffect {
        context.findActivity()?.window?.let { window ->
            // Keep content edge-to-edge explicitly; transparent system bars must not
            // cause the window to fit the app content between the bars.
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
                window.navigationBarDividerColor = android.graphics.Color.TRANSPARENT
            }
            // Keep system icons readable when the app's selected light/dark theme changes.
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !useDarkTheme
                isAppearanceLightNavigationBars = !useDarkTheme
            }
        }
    }

    var documentEditsDirty by remember(database) { mutableStateOf(false) }
    var documentEditsBusy by remember(database) { mutableStateOf(false) }
    var pendingSettingsNavigation by remember(database) { mutableStateOf<AppNavigationState?>(null) }
    val imagePicker = rememberIssuerImagePicker()
    var quoteExit by remember(database) { mutableStateOf<QuoteRouteExit?>(null) }
    var quoteBusy by remember(database) { mutableStateOf(false) }
    var priceBusy by remember(database) { mutableStateOf(false) }
    var registryDeleteBusy by remember(database) { mutableStateOf(false) }
    var requestedClientId by remember(database) { mutableStateOf<Long?>(null) }
    var requestedQuote by remember(database) { mutableStateOf<GlobalRegistryTarget.Quote?>(null) }
    fun pickerBusy() = navigation.measurementProjectPicker &&
        database?.objectsClientsStore?.pickerProjectCreationPending() == true
    fun routeWriteBusy() = nav3ProjectBusy() || priceBusy || pickerBusy() || registryDeleteBusy
    fun applyNavigation(next: AppNavigationState) {
        if (next != navigation && routeWriteBusy()) return
        if (navigation != next) {
            requestedClientId = null
            requestedQuote = null
            if (objectsNavigation != null) editorSession.nav3RouteGeneration++
            val visibleSettings = navigation.takeIf { settingsVisible && !databaseOpening && !peerMotion.drewOutgoingBody &&
                !settingsPlatform.restore.blocksNavigation && calendarEditor == null &&
                projectCalendar == null && calendarReturnOverlay == null }
            if (appNavigation == null) backPreview.depart(visibleSettings, next)
        }
        if (next.current != navigation.current || next.settingsPage != navigation.settingsPage || next.quickMeasurement != navigation.quickMeasurement) {
            documentEditsDirty = false
            documentEditsBusy = false
            documentSettings?.discardDrafts()
            database?.objectsClientsStore?.calendar?.discardSettingsDrafts()
        }
        if (next.quoteRevision != navigation.quoteRevision || next.projectQuote != navigation.projectQuote) {
            quoteBusy = false
            quoteExit = null
        }
        if (next.quickMeasurement && !navigation.quickMeasurement) registryState.removeState("quick-measurement")
        measurementCreateNavigationGuard.quoteSession.navigate(next)
        if (next.current != navigation.current) tabChangedAt = SystemClock.elapsedRealtime()
        val pending = calendarReturnOverlay
        if (pending != null && next != navigation && navigation.calendarLinkReturn != null && next.calendarLinkReturn == null &&
            next.snapshot() == pending.first && next == navigation.back()) {
            calendarEditor = pending.second
            projectCalendar = pending.third
            calendarReturnOverlay = null
        } else if (pending != null && next != navigation && next.calendarLinkReturn == null) {
            calendarReturnOverlay = null
        } else if (pending != null && next != navigation && next.calendarLinkReturn != null && calendarEditor == pending.second) {
            calendarEditor = null
            projectCalendar = null
        }
        navigation = next
    }
    fun updateNavigation(proposed: AppNavigationState) {
        if (databaseOpening || settingsPlatform.restore.blocksNavigation || documentEditsBusy || quoteBusy || routeWriteBusy()) return
        if ((navigation.quoteRevision != null || navigation.projectQuote != null) && proposed != navigation) {
            val origin = navigation
            val generation = editorSession.nav3RouteGeneration
            quoteExit?.request(if (proposed == origin.back()) null else {
                {
                    if (navigation == origin && editorSession.nav3RouteGeneration == generation &&
                        editorSession.nav3Database === database) applyNavigation(proposed)
                }
            })
            return
        }
        if (settingsVisible && documentEditsDirty &&
            (proposed.current != navigation.current || proposed.settingsPage != navigation.settingsPage || proposed.quickMeasurement)) {
            pendingSettingsNavigation = proposed
            return
        }
        val origin = navigation
        val generation = editorSession.nav3RouteGeneration
        val next = if (objectsNavigation != null) {
            measurementCreateNavigationGuard.transition(origin, proposed, canApproveDeferred = {
                navigation == origin && editorSession.nav3RouteGeneration == generation &&
                    editorSession.nav3Database === database && !nav3ProjectBusy()
            }, applyApproved = ::applyNavigation)
        } else {
            measurementCreateNavigationGuard.transition(origin, proposed, ::applyNavigation)
        }
        applyNavigation(next)
    }

    var initialSearch by remember { mutableStateOf("") }
    // Only the screens without their own search field need the global action.
    val showGlobalSearch = !databaseOpening && !isMeasurementDetailsOpen && when {
        navigation.measurementProjectPicker -> false
        tab == AppTab.OBJECTS -> isProjectDetailsOpen
        tab == AppTab.MEASUREMENTS || tab == AppTab.ESTIMATES || tab == AppTab.PRICES || tab == AppTab.SETTINGS -> false
        else -> true
    }
    var openSearch by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(showGlobalSearch) { if (!showGlobalSearch) openSearch = false }
    var searchGeneration by rememberSaveable { mutableIntStateOf(0) }
    var repeatedSearchRoute by remember { mutableStateOf<AppTab?>(null) }
    val searchRequest = if (tab == repeatedSearchRoute) searchGeneration else 0
    fun navigateTo(target: AppTab, clients: Boolean = false, query: String = "") {
        if (databaseOpening || settingsPlatform.restore.blocksNavigation || target == tab ||
            routeWriteBusy() || quoteBusy || documentEditsBusy) return
        calendarReturnOverlay = null
        if (target == AppTab.OBJECTS) {
            objectsStartInClients = clients
            clientsBackToObjects = false
        }
        initialSearch = query
        AppRoute.entries.filter { it != tab }.forEach { registryState.removeState(it.name) }
        updateNavigation(navigation.selectTab(target))
    }

    fun openNested(target: AppTab, query: String = "", clients: Boolean = false) {
        if (databaseOpening || settingsPlatform.restore.blocksNavigation || target == tab ||
            routeWriteBusy() || quoteBusy || documentEditsBusy) return
        initialSearch = query
        if (target == AppTab.OBJECTS) {
            objectsStartInClients = clients
            clientsBackToObjects = false
        }
        registryState.removeState(target.name)
        updateNavigation(navigation.navigate(target))
    }

    val canOpenCalendarNotification = !routeWriteBusy() && !quoteBusy && !documentEditsBusy &&
        !settingsPlatform.restore.blocksNavigation && calendarStore != null && calendarEditor == null && projectCalendar == null
    LaunchedEffect(notificationCalendar, canOpenCalendarNotification, tab) {
        if (notificationCalendar && canOpenCalendarNotification) {
            openSearch = false
            openNested(AppTab.CALENDAR)
            if (navigation.current == AppTab.CALENDAR && !navigation.quickMeasurement) onNotificationCalendarOpened()
        }
    }

    var checkingProject by remember { mutableStateOf(false) }
    fun startQuickCreate(action: AppQuickCreate) {
        if (routeWriteBusy() || quoteBusy || documentEditsBusy) return
        if (action == AppQuickCreate.OBJECT) {
            updateNavigation(navigation.requestQuickCreate(action))
            return
        }
        if (checkingProject || navigation.quickMeasurement) return
        val origin = navigation
        val projectId = origin.projectDetails?.projectId
        if (projectId == null) {
            updateNavigation(origin.requestQuickCreate(action))
            return
        }
        val originGeneration = editorSession.nav3RouteGeneration
        val operationRevision = projectOperationRevision()
        fun stillOrigin() = navigation == origin && (objectsNavigation == null ||
            (editorSession.nav3RouteGeneration == originGeneration && editorSession.nav3Database === database &&
                projectOperationRevision() == operationRevision && !nav3ProjectBusy()))
        checkingProject = true
        scope.launch {
            try {
                val active = database?.objectsClientsStore?.isActiveProject(projectId) == true
                if (stillOrigin()) updateNavigation(origin.requestQuickCreate(action,
                    activeProjectId = projectId.takeIf { active }))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (stillOrigin()) updateNavigation(origin.requestQuickCreate(action))
            } finally {
                checkingProject = false
            }
        }
    }

    LaunchedEffect(tab) {
        contentScrolledPx.floatValue = 0f
        val requestedAt = tabChangedAt
        withFrameNanos { }
        PerformanceDiagnosticsLog.record(
            context,
            "screen_first_frame tab=${tab.name} elapsed_ms=${SystemClock.elapsedRealtime() - requestedAt}"
        )
    }

    // Track nested scroll activity separately from screen-opening work on every tab.
    val lastScrollAtNs = remember { AtomicLong(0L) }
    val measurementRouteVisible = rememberUpdatedState(isMeasurementDetailsOpen || navigation.measurementProjectPicker)
    val screenScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                lastScrollAtNs.set(SystemClock.elapsedRealtimeNanos())
                isScrolling.value = true
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                lastScrollAtNs.set(SystemClock.elapsedRealtimeNanos())
                isScrolling.value = true
                if (!measurementRouteVisible.value) contentScrolledPx.floatValue =
                    (contentScrolledPx.floatValue - consumed.y).coerceAtLeast(0f)
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            val lastScroll = lastScrollAtNs.get()
            isScrolling.value = lastScroll > 0L &&
                SystemClock.elapsedRealtimeNanos() - lastScroll < 180_000_000L
            kotlinx.coroutines.delay(50L)
        }
    }

    // Collect Android frame timings for the visible tab when diagnostics are enabled.
    val activity = remember(context) { context.findActivity() }
    DisposableEffect(tab, activity) {
        if (activity == null || !BuildConfig.DEBUG ||
            !PerformanceDiagnosticsSettings.isEnabled(context.applicationContext)
        ) {
            onDispose { }
        } else {
            lastScrollAtNs.set(0L)
            val frameThread = HandlerThread("screen-frame-metrics").apply { start() }
            val frameCount = AtomicLong(0L)
            val slowFrameCount = AtomicLong(0L)
            val totalFrameDurationNs = AtomicLong(0L)
            val maxFrameDurationNs = AtomicLong(0L)
            val droppedFrames = AtomicLong(0L)
            val scrollFrameCount = AtomicLong(0L)
            val scrollSlowFrameCount = AtomicLong(0L)
            val scrollTotalFrameDurationNs = AtomicLong(0L)
            val scrollMaxFrameDurationNs = AtomicLong(0L)
            val listener = android.view.Window.OnFrameMetricsAvailableListener { _, metrics, dropped ->
                val duration = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
                if (duration > 0L) {
                    frameCount.incrementAndGet()
                    totalFrameDurationNs.addAndGet(duration)
                    maxFrameDurationNs.updateAndGet { previous -> maxOf(previous, duration) }
                    if (duration >= 16_666_667L) slowFrameCount.incrementAndGet()
                    if (dropped > 0) droppedFrames.addAndGet(dropped.toLong())

                    // Include frames during active scroll and the short settling/fling tail.
                    val sinceScrollNs = SystemClock.elapsedRealtimeNanos() - lastScrollAtNs.get()
                    if (sinceScrollNs in 0L..500_000_000L) {
                        scrollFrameCount.incrementAndGet()
                        scrollTotalFrameDurationNs.addAndGet(duration)
                        scrollMaxFrameDurationNs.updateAndGet { previous -> maxOf(previous, duration) }
                        if (duration >= 16_666_667L) scrollSlowFrameCount.incrementAndGet()
                    }
                }
            }
            activity.window.addOnFrameMetricsAvailableListener(listener, Handler(frameThread.looper))
            onDispose {
                activity.window.removeOnFrameMetricsAvailableListener(listener)
                frameThread.quitSafely()
                val scrollFrames = scrollFrameCount.get()
                if (scrollFrames > 0L) {
                    PerformanceDiagnosticsLog.record(
                        context,
                        "scroll_frame_summary tab=${tab.name} frames=$scrollFrames " +
                            "slow_frames_ge_16_67ms=${scrollSlowFrameCount.get()} " +
                            "avg_frame_us=${scrollTotalFrameDurationNs.get() / scrollFrames / 1_000L} " +
                            "max_frame_us=${scrollMaxFrameDurationNs.get() / 1_000L}"
                    )
                }
                val frames = frameCount.get()
                if (frames > 0L) {
                    PerformanceDiagnosticsLog.record(
                        context,
                        "screen_frame_summary tab=${tab.name} frames=$frames " +
                            "slow_frames_ge_16_67ms=${slowFrameCount.get()} " +
                            "avg_frame_us=${totalFrameDurationNs.get() / frames / 1_000L} " +
                            "max_frame_us=${maxFrameDurationNs.get() / 1_000L} " +
                            "dropped_frames_reported=${droppedFrames.get()}"
                    )
                }
            }
        }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, backPreview, objectsNavigation, appNavigation) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                backLifecycleGeneration++
                objectsNavigation?.reset()
                appNavigation?.reset()
                backPreview.clear()
                predictiveBackProgress.floatValue = 0f
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val backOverlay = openSearch || calendarEditor != null || projectCalendar != null ||
        pendingSettingsNavigation != null || completionProject != null || detachedCalendarWorks > 0
    val latestBackOverlay by rememberUpdatedState(backOverlay)
    val navigationBlocked by rememberUpdatedState(databaseOpening || settingsPlatform.restore.blocksNavigation || documentEditsBusy || quoteBusy)
    val latestPreview by rememberUpdatedState(backPreview)
    val latestSubtab by rememberUpdatedState(backToObjectsList)
    val latestDirty by rememberUpdatedState(documentEditsDirty)
    val latestReturnOverlay by rememberUpdatedState(calendarReturnOverlay)
    LaunchedEffect(backOverlay, navigationBlocked, backPreview) {
        if (backOverlay || navigationBlocked) backPreview.clear()
    }

    fun backRequest() = BackRequest(navigation, navigation.back(), latestSubtab, latestDirty,
        latestReturnOverlay, latestPreview, backLifecycleGeneration, projectOperationRevision())
    val latestImeVisible by rememberUpdatedState(WindowInsets.isImeVisible)
    fun canGoBack() = !navigationBlocked && !latestBackOverlay && !latestImeVisible && !routeWriteBusy() &&
        !measurementCreateNavigationGuard.blocksExit(navigation)
    // Do not unmount an editor merely because a dialog or IME opens.
    val nav3Mounted = objectsNavigation != null && database != null && !databaseOpening &&
        objectsNavigation.supports(navigation) && requestedClientId == null
    val nav3OwnsChrome = nav3Mounted && isProjectDetailsOpen
    val latestNav3Mounted by rememberUpdatedState(nav3Mounted)
    val latestDb by rememberUpdatedState(database)
    val appSceneMounted = appNavigation != null && database != null && !databaseOpening
    val latestAppSceneMounted by rememberUpdatedState(appSceneMounted)
    fun previewHost() = if (latestNav3Mounted && objectsNavigation?.hasObjectsParent(navigation) == true)
        objectsNavigation else appNavigation
    fun canPreviewNav3(): Boolean {
        if (!latestAppSceneMounted || latestDb !== database || lastDatabase !== database ||
            !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) || !canGoBack() ||
            latestSubtab || latestDirty || latestImeVisible || latestReturnOverlay != null ||
            checkingProject || navigation.measurementCreate != null || navigation.quoteRevision != null || navigation.projectQuote != null ||
            navigation.pendingQuickCreate != null || requestedClientId != null || requestedQuote != null
        ) return false
        if (navigation.measurementEdit != null &&
            !measurementCreateNavigationGuard.canPreviewExistingEditorBack(navigation)) return false
        val destination = navigation.back()
        if (previewHost() === objectsNavigation) {
            return if (navigation.measurementEdit != null)
                objectsNavigation?.hasLoadedParent(navigation, database?.objectsClientsStore) == true
            else objectsNavigation?.hasLoadedRegistry(database?.objectsClientsStore) == true
        }
        if (appNavigation?.hasAppParent(navigation) != true) return false
        if (navigationPeerSection(navigation) != null && navigationPeerSection(destination) != null) return false
        if (destination.current == AppTab.OBJECTS) {
            val store = database?.objectsClientsStore
            val projectId = destination.projectDetails?.projectId
            return canRenderInactiveRoute(destination) &&
                if (projectId == null) objectsNavigation?.hasLoadedRegistry(store) == true
                else objectsNavigation?.hasLoadedProject(projectId, store) == true
        }
        return canRenderInactiveRoute(destination)
    }
    LaunchedEffect(database, sessionGeneration, previewSession) {
        objectsNavigation?.reset()
        appNavigation?.reset()
    }
    PredictiveBackHandler(enabled = tab != AppTab.DASHBOARD || navigation.quickMeasurement) { events ->
        coroutineScope {
            val origin = backRequest()
            val gesture = GuardedBackGesture(origin)
            val originGeneration = editorSession.nav3RouteGeneration
            val originSession = sessionGeneration
            val usesNav3 = latestAppSceneMounted
            val visualHost = previewHost()
            val originDb = latestDb
            val previewAtStart = usesNav3 && canPreviewNav3()
            val previewGesture = GuardedBackGesture(origin)
            fun sameNavigationOrigin() = originGeneration == editorSession.nav3RouteGeneration &&
                originSession == sessionGeneration && originDb === latestDb &&
                originDb === editorSession.nav3Database && latestAppSceneMounted
            fun previewStillAllowed() = sameNavigationOrigin() && previewHost() === visualHost && canPreviewNav3()
            visualHost?.begin(origin.origin, originSession, origin.lifecycleGeneration,
                originGeneration, previewAtStart)
            val monitor = launch(start = CoroutineStart.UNDISPATCHED) {
                snapshotFlow {
                    Triple(backRequest(), canGoBack(), previewAtStart && previewStillAllowed())
                }.collect { (request, allowed, previewAllowed) ->
                    if (!gesture.check(request, allowed)) {
                        predictiveBackProgress.floatValue = 0f
                        visualHost?.cancel()
                    }
                    if (previewAtStart) {
                        val valid = previewGesture.check(request, allowed && previewAllowed)
                        visualHost?.revalidate(request.origin, sessionGeneration,
                            request.lifecycleGeneration, editorSession.nav3RouteGeneration, valid)
                    }
                }
            }
            try {
                events.collect { event ->
                    predictiveBackFromLeft.value = event.swipeEdge == BackEventCompat.EDGE_LEFT
                    val allowed = gesture.check(backRequest(), canGoBack())
                    if (usesNav3) {
                        predictiveBackProgress.floatValue = 0f
                        visualHost?.progress(navigation, sessionGeneration, backLifecycleGeneration,
                            editorSession.nav3RouteGeneration,
                            previewGesture.check(backRequest(), allowed && previewAtStart && previewStillAllowed()),
                            event.progress,
                            event.swipeEdge == BackEventCompat.EDGE_LEFT)
                    } else {
                        predictiveBackProgress.floatValue =
                            if (allowed && !origin.dirty) event.progress.coerceIn(0f, 1f) else 0f
                    }
                }
                val validOrigin = !usesNav3 || sameNavigationOrigin()
                val previewApproved = !previewAtStart ||
                    previewGesture.finish(backRequest(), previewStillAllowed())
                if (gesture.finish(backRequest(), canGoBack()) && validOrigin && previewApproved) {
                    if ((navigation.quoteRevision != null || navigation.projectQuote != null) && quoteExit != null) {
                        quoteExit?.request(null)
                    } else if (origin.clientsTab) {
                        backPreview.clear()
                        clientsBackToObjects = false
                        objectsStartInClients = false
                        returnToProjectsRequest++
                    } else {
                        val before = navigation
                        val previewAllowed = usesNav3 && canPreviewNav3()
                        updateNavigation(origin.destination)
                        visualHost?.finish(before, originSession, origin.lifecycleGeneration,
                            originGeneration, previewAllowed, navigation)
                    }
                    lastBackPressTime = 0L
                }
            } finally {
                monitor.cancel()
                gesture.cancel()
                previewGesture.cancel()
                visualHost?.cancel()
                predictiveBackProgress.floatValue = 0f
            }
        }
    }
    // Dashboard retains its familiar two-step Back-to-exit behavior.
    BackHandler(enabled = tab == AppTab.DASHBOARD && !navigation.quickMeasurement) {
        val now = SystemClock.elapsedRealtime()
        if (lastBackPressTime != 0L && now - lastBackPressTime <= 2_000L) {
            context.findActivity()?.finish()
        } else {
            lastBackPressTime = now
            Toast.makeText(context, context.appLanguageContext().getString(R.string.back_exit), Toast.LENGTH_SHORT).show()
        }
    }
    val precisionPreferences = remember(context) {
        context.applicationContext.getSharedPreferences("calculator_preferences", Context.MODE_PRIVATE)
    }
    var measurementPrecision by remember {
        mutableStateOf(
            MeasurementPrecision.entries.firstOrNull {
                it.name == precisionPreferences.getString("measurement_precision", "")
            } ?: MeasurementPrecision.ONE_CENTIMETER
        )
    }
    // Start the observer at first use, then retain it for the unlocked session
    // instead of rebuilding it on every calculator tab entry.
    var calculatorVisited by remember(database) { mutableStateOf(false) }
    SideEffect { if (tab == AppTab.CALCULATOR) calculatorVisited = true }
    val calculatorSession = rememberQuickCalculatorSession(
        database?.quickCalculator?.takeIf { calculatorVisited || tab == AppTab.CALCULATOR },
        measurementPrecision,
    )
    val topContentPadding = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding() + 56.dp + 16.dp
    val bottomContentPadding = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding() + 64.dp + 16.dp

    // 50% transparent at the screen edges, fading smoothly to fully transparent
    // over the app content. Android's own system bars remain truly transparent.
    val systemPanelGradientHeight = CeilingsEdgeDefaults.FadeHeight
    val statusBarInset = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val navigationBarInset = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    // The header keeps sliding in/out as before. Only its background becomes denser
    // as it collapses; the shade starts at the physical screen edge and fades to zero.
    val headerShadeOpacity by animateFloatAsState(
        targetValue = 0.50f + 0.43f * maxOf(
            topAppBarScrollBehavior.state.collapsedFraction.coerceIn(0f, 1f),
            (contentScrolledPx.floatValue / 160f).coerceIn(0f, 1f)
        ),
        animationSpec = tween(durationMillis = 180),
        label = "Top app bar gradient opacity"
    )

    @Composable
    fun BoxScope.RenderHeader(
        project: Boolean,
        titleProgress: Float,
        picker: Boolean,
        showSearch: Boolean,
        interactive: Boolean = true,
        ownsInput: () -> Boolean = { true },
    ) {
        AppHeader(
            collapsedFraction = if (project || picker) 0f
                else topAppBarScrollBehavior.state.collapsedFraction,
            // The objects/clients sticky glass reaches the screen's top edge.
            // Keep the Android system-bar fade at the same 50% translucency,
            // rather than covering it with the 93% collapsed-header shade.
            shadeOpacity = if (picker || tab == AppTab.OBJECTS && !project)
                0.50f else headerShadeOpacity,
            drawGradient = !picker && (tab != AppTab.OBJECTS || project) &&
                !(tab == AppTab.CALCULATOR || tab == AppTab.ESTIMATES || tab == AppTab.MEASUREMENTS),
            statusBarHeight = statusBarInset,
            windowInsets = WindowInsets.statusBarsIgnoringVisibility,
            scrollBehavior = if (project || picker) null else topAppBarScrollBehavior,
            onSettings = { if (ownsInput()) openNested(AppTab.SETTINGS) },
            settingsEnabled = interactive,
            extraActions = {
                if (showSearch) RegistrySearchAction(enabled = interactive) { if (ownsInput() && !nav3ProjectBusy()) openSearch = true }
                ThemeModeSelector(mode = themeMode, onModeChange = { if (ownsInput()) onThemeModeChange(it) },
                    compact = true, enabled = interactive)
            },
            modifier = Modifier.align(Alignment.TopCenter)
                .alpha(when {
                    picker -> (1f - pickerTitleProgress) * (1f - pickerTitleProgress)
                    project -> (1f - titleProgress) * (1f - titleProgress)
                    else -> 1f
                })
        )
    }

    @Composable
    fun BoxScope.BottomFade() {
        CeilingsEdgeGradient(
            edge = CeilingsEdge.BOTTOM,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .height(navigationBarInset + systemPanelGradientHeight)
        )
    }

    @Composable
    fun BoxScope.RenderBottomBar(interactive: Boolean = true, ownsInput: () -> Boolean = { true }) {
        FloatingNavigationBar(
            selectedTab = tab,
            darkTheme = useDarkTheme,
            onSelect = { if (ownsInput()) navigateTo(it) },
            interactive = interactive,
            onQuickCreate = { target ->
                if (!ownsInput() || databaseOpening || settingsPlatform.restore.blocksNavigation) {
                    Unit
                } else if (database == null) {
                    Toast.makeText(context, context.appLanguageContext().getString(R.string.database_unavailable), Toast.LENGTH_SHORT).show()
                } else {
                    when (target) {
                        AppTab.OBJECTS -> startQuickCreate(AppQuickCreate.OBJECT)
                        AppTab.MEASUREMENTS -> startQuickCreate(AppQuickCreate.MEASUREMENT)
                        else -> navigateTo(target)
                    }
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter).testTag("global-bottom-navigation")
        )
    }

    // Overlay the app bars on a full-screen content layer. The screen can scroll
    // underneath the transparent bars, while its initial content respects their insets.
    pendingSettingsNavigation?.let { destination ->
        DiscardDocumentSettingsDialog(onDiscard = {
            pendingSettingsNavigation = null
            documentEditsDirty = false
            updateNavigation(destination)
        }, onContinue = { pendingSettingsNavigation = null })
    }
    val previewScene = navigation.takeUnless { backOverlay || databaseOpening ||
        settingsPlatform.restore.blocksNavigation || calendarReturnOverlay != null }
    val peerBodyModifier = peerMotion.bodyModifier(
        previewScene?.takeIf { database != null && !latestImeVisible && requestedClientId == null }
            ?.let(::navigationPeerSection),
    )
    // The Nav3 peer capture must live on one stable, full-viewport owner,
    // not on different screen-specific scaffold/content nodes. Keep the
    // old per-screen attachment only for the explicit rollback renderer.
    val routePeerBodyModifier = if (appSceneMounted) Modifier else peerBodyModifier
    val body: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .then(if (tab == AppTab.OBJECTS) Modifier.dismissCardSwipeOnInteraction(cardSwipes) else Modifier)
                .nestedScroll(if (settingsVisible || tab == AppTab.PRICES || isProjectDetailsOpen || isMeasurementDetailsOpen ||
                    navigation.measurementProjectPicker) passiveDetailsScroll
                    else contentOnlyHeaderScroll)
        ) {
        val renderRoute: @Composable (AppNavigationState, Boolean) -> Unit = render@{ entry, active ->
            val navigation = entry
            val tab = entry.current
            val settingsVisible = tab == AppTab.SETTINGS && !entry.quickMeasurement
            val generation = editorSession.nav3RouteGeneration
            fun ownsEntry() = active && (appNavigation == null ||
                routeState.value == entry && editorSession.nav3RouteGeneration == generation &&
                    (editorSession.nav3Database ?: lastDatabase) === database)
            fun navigateEntry(next: AppNavigationState) {
                if (ownsEntry()) updateNavigation(next)
            }
            if (!active && !canRenderInactiveRoute(entry) && entry.measurementEdit == null &&
                entry.measurementCreate == null) return@render
            val routeSlot = when {
                entry.quickMeasurement -> "quick-measurement"
                tab == AppTab.MEASUREMENTS && (entry.measurementEdit != null || entry.measurementCreate != null ||
                    entry.measurementDetails != null || entry.measurementProjectPicker) -> "ceiling-workspace"
                else -> tab.name
            }
            val outerEditor = appSceneMounted && (entry.measurementCreate != null ||
                entry.measurementEdit != null && objectsNavigation?.supports(entry) != true)
            val routeBody: @Composable () -> Unit = {
                val background = if (entry.projectQuote != null) androidx.compose.ui.graphics.Color.Transparent
                    else MaterialTheme.colorScheme.background
                Box(Modifier.fillMaxSize().background(background)) {
                        if (databaseOpening && (navigation.quickMeasurement || tab !in setOf(AppTab.DASHBOARD, AppTab.PRICES))) {
                            // Restored routes keep their identity, but must not mount a null-session editor.
                            CeilingsLoadingBar(Modifier.padding(horizontal = 16.dp)
                                .padding(top = topContentPadding))
                        } else if (entry.projectQuote != null) {
                            val quote = checkNotNull(entry.projectQuote)
                            database?.objectsClientsStore?.measurementDetails?.elements?.let { editor ->
                                ConsolidatedQuoteRoute(editor, quote.projectId, quote.revisionId, seriesId = null,
                                    close = { if (ownsEntry()) applyNavigation(entry.back()) }, ownsEntry = ::ownsEntry,
                                    onExitHandler = { quoteExit = it }, onRevisionBusy = { if (ownsEntry()) quoteBusy = it },
                                    onRevisionSaved = { saved -> if (ownsEntry()) applyNavigation(entry.openProjectQuote(saved.revisionId)) })
                            }
                        } else if (navigation.quickMeasurement || outerEditor) {
                            MeasurementsHost(database, navigation, measurementPrecision, measurementCreateNavigationGuard, ::navigateEntry,
                                headerVisibleFraction = 1f - topAppBarScrollBehavior.state.collapsedFraction,
                                onPickerHeaderProgress = { if (ownsEntry()) pickerTitleProgress = it },
                                active = active, ownsEntry = if (appNavigation != null) ::ownsEntry else null)
                        } else if (settingsVisible) {
                            SettingsScreen(
                                page = navigation.settingsPage,
                                onOpen = { navigateEntry(navigation.openSettingsPage(it)) },
                                onBack = { navigateEntry(navigation.back()) },
                                onPriceList = { navigateEntry(navigation.navigate(AppTab.PRICES)) },
                                themeMode = themeMode,
                                onThemeChange = { if (ownsEntry()) onThemeModeChange(it) },
                                appLanguage = appLanguage,
                                calendarStore = calendarStore,
                                showWeekNumbers = showWeekNumbers,
                                onShowWeekNumbersChange = { if (ownsEntry()) setShowWeekNumbers(it) },
                                precision = measurementPrecision,
                                onPrecisionChange = { selected ->
                                    if (ownsEntry()) {
                                        measurementPrecision = selected
                                        precisionPreferences.edit().putString("measurement_precision", selected.name).apply()
                                    }
                                },
                                dashboardPreferences = dashboardPreferences,
                                onDashboardPreferences = { if (ownsEntry()) dashboardSettings.save(it) },
                                dashboardSaving = dashboardSettings.saving,
                                dashboardSaveFailed = dashboardSettings.saveFailed,
                                platform = settingsPlatform,
                                documentSettings = documentSettings,
                                issuerImagePicker = imagePicker,
                                onDocumentEdit = { dirty, busy ->
                                    if (ownsEntry()) {
                                        documentEditsDirty = dirty
                                        documentEditsBusy = busy
                                    }
                                },
                                bottomBarPadding = PaddingValues(bottom = if (WindowInsets.isImeVisible) 0.dp else 72.dp),
                                modifier = Modifier.nestedScroll(screenScrollConnection),
                                rootBodyModifier = if (active) routePeerBodyModifier else Modifier,
                                foreground = active,
                            )
                        } else if (tab == AppTab.OBJECTS || tab == AppTab.MEASUREMENTS || tab == AppTab.ESTIMATES || tab == AppTab.PRICES || tab == AppTab.CALENDAR) {
                            Box(
                                (if (!active || nav3Mounted) Modifier else routePeerBodyModifier).fillMaxSize().nestedScroll(screenScrollConnection)
                                    .padding(horizontal = if (tab == AppTab.OBJECTS || tab == AppTab.MEASUREMENTS || tab == AppTab.PRICES || tab == AppTab.CALENDAR) 0.dp else 16.dp)
                            ) {
                                when (tab) {
                                    AppTab.OBJECTS -> {
                                        val objectsContent: @Composable () -> Unit = { ObjectsClientsHost(
                                        database = database,
                                        foreground = active,
                                        onOpenQuoteRevision = if (appNavigation != null) { revision ->
                                            navigateEntry(entry.openProjectQuote(revision))
                                        } else null,
                                        swipeState = if (active) cardSwipes else null,
                                        detailsProjectId = navigation.projectDetails?.projectId,
                                        measurementEdit = navigation.measurementEdit,
                                        measurementCreate = navigation.measurementCreate,
                                        measurementCreateNavigationGuard = measurementCreateNavigationGuard,
                                        measurementPrecision = measurementPrecision,
                                        onCreateMeasurement = { navigateEntry(navigation.createMeasurement(it)) },
                                        onMeasurementCreated = { projectId, measurementId ->
                                            navigateEntry(navigation.measurementCreatedInEditor(projectId, measurementId))
                                        },
                                        onOpenMeasurement = { projectId, measurementId ->
                                            navigateEntry(navigation.openCeilingWorkspace(projectId, measurementId))
                                        },
                                        onOpenProject = { navigateEntry(navigation.openProject(it)) },
                                        onOpenCeilingRegistry = { if (ownsEntry()) openNested(AppTab.MEASUREMENTS) },
                                        initialClients = objectsStartInClients,
                                        initialSearch = initialSearch,
                                        searchRequest = searchRequest,
                                        onCloseProject = { navigateEntry(navigation.back()) },
                                        onProjectHeaderProgress = { if (ownsEntry()) projectTitleProgress = it.coerceIn(0f, 1f) },
                                        returnToProjectsRequest = returnToProjectsRequest,
                                        requestedClientId = requestedClientId.takeIf { active },
                                        onClientRequestConsumed = { if (ownsEntry()) requestedClientId = null },
                                        onCalendarEdit = { if (ownsEntry()) calendarEditor = it },
                                        onProjectCalendar = { if (ownsEntry()) { projectCalendarStates.removeState(it); projectCalendar = it } },
                                        onListTabChanged = { selected ->
                                            if (ownsEntry()) {
                                            backPreview.clear()
                                            clientsBackToObjects = selected == com.andreyceilings.shared.objects.ObjectsClientsTab.CLIENTS
                                            objectsStartInClients = clientsBackToObjects
                                            // The CMP list resets on tab change; reset the parent
                                            // enterAlways header and scroll-based shading too.
                                            topAppBarScrollBehavior.state.heightOffset = 0f
                                            topAppBarScrollBehavior.state.contentOffset = 0f
                                            contentScrolledPx.floatValue = 0f
                                            }
                                        },
                                        headerVisibleFraction = 1f - topAppBarScrollBehavior.state.collapsedFraction,
                                        openCreateProject = navigation.pendingQuickCreate == AppQuickCreate.OBJECT,
                                        onCreateProjectConsumed = { navigateEntry(navigation.consumeQuickCreate(AppQuickCreate.OBJECT)) }
                                    ) }
                                        // Keep the registry owner mounted while its one-shot request makes
                                        // the scene temporarily ineligible. Only the inner scene switches.
                                        if (objectsNavigation != null) {
                                            objectsNavigation.Provide(navigation, currentRoute = {
                                                routeState.value.takeIf {
                                                    val activeDatabase = editorSession.nav3Database ?: lastDatabase
                                                    activeDatabase === database
                                                }
                                            }, currentGeneration = { editorSession.nav3RouteGeneration }, projectOperations = projectOperations,
                                                foreground = active, onGuardedBack = { origin ->
                                                if (navigation == origin && canGoBack()) navigateEntry(origin.back())
                                            }, parentChrome = if (active && nav3OwnsChrome) { project, titleProgress, interactive, ownsInput ->
                                                Box(Modifier.fillMaxSize()) {
                                                    if (!project || titleProgress < 0.95f) {
                                                        RenderHeader(project, titleProgress, picker = false, showSearch = project,
                                                            interactive = interactive, ownsInput = ownsInput)
                                                    }
                                                    BottomFade()
                                                    RenderBottomBar(interactive, ownsInput)
                                                }
                                            } else null, registryBodyModifier = routePeerBodyModifier, content = objectsContent)
                                        } else objectsContent()
                                    }
                                    AppTab.MEASUREMENTS -> MeasurementsHost(
                                        database, navigation, measurementPrecision, measurementCreateNavigationGuard,
                                        ::navigateEntry, initialSearch = initialSearch, searchRequest = searchRequest,
                                        headerVisibleFraction = 1f - topAppBarScrollBehavior.state.collapsedFraction,
                                        onPickerHeaderProgress = { if (ownsEntry()) pickerTitleProgress = it },
                                        active = active, ownsEntry = if (appNavigation != null) ::ownsEntry else null,
                                        onRegistryDeleteBusy = { if (ownsEntry()) registryDeleteBusy = it },
                                    )
                                    AppTab.ESTIMATES -> QuoteRegistryScreen(database?.objectsClientsStore,
                                        PaddingValues(top = topContentPadding, bottom = bottomContentPadding), initialSearch, searchRequest,
                                        headerVisibleFraction = 1f - topAppBarScrollBehavior.state.collapsedFraction,
                                        requestedQuote = requestedQuote.takeIf { active },
                                        onQuoteRequestConsumed = { if (ownsEntry()) requestedQuote = null },
                                        revision = entry.quoteRevision,
                                        onRevision = (if (appNavigation != null) { revision: QuoteRevision? ->
                                            if (revision != null) navigateEntry(entry.openQuoteRevision(revision))
                                            else if (ownsEntry()) applyNavigation(entry.back())
                                        } else null),
                                        foreground = active,
                                        ownsEntry = ::ownsEntry,
                                        onExitHandler = if (entry.quoteRevision != null) { handler -> quoteExit = handler } else null,
                                        onRevisionBusy = if (entry.quoteRevision != null) { busy -> if (ownsEntry()) quoteBusy = busy } else null,
                                        onRevisionSaved = { saved -> if (ownsEntry()) applyNavigation(entry.openQuoteRevision(saved)) })
                                    AppTab.PRICES -> PriceListScreen(database, darkTheme = useDarkTheme,
                                        databaseOpening = databaseOpening, onBack = { navigateEntry(navigation.back()) },
                                        ownsEntry = ::ownsEntry, onBusy = { if (ownsEntry()) priceBusy = it })
                                    AppTab.CALENDAR -> WorkCalendarScreen(calendarStore, calendarMode, { if (ownsEntry()) setCalendarMode(it) },
                                        onEdit = { if (ownsEntry()) calendarEditor = it }, contentPadding = PaddingValues(start = 16.dp, end = 16.dp,
                                            top = topContentPadding, bottom = bottomContentPadding),
                                        systemFirstDay = firstWeekday, showWeekNumbers = showWeekNumbers,
                                        foreground = active, ownsEntry = ::ownsEntry)
                                    else -> Unit
                                }
                            }
                        } else if (tab == AppTab.CALCULATOR && active) {
                            QuickCalculatorHost(database?.quickCalculator, measurementPrecision,
                                PaddingValues(top = topContentPadding, bottom = bottomContentPadding),
                                useDarkTheme, routePeerBodyModifier.nestedScroll(screenScrollConnection),
                                session = calculatorSession,
                                headerVisibleFraction = 1f - topAppBarScrollBehavior.state.collapsedFraction,
                                onResetScroll = {
                                    topAppBarScrollBehavior.state.heightOffset = 0f
                                    topAppBarScrollBehavior.state.contentOffset = 0f
                                    contentScrolledPx.floatValue = 0f
                                })
                        } else if (tab == AppTab.DASHBOARD) {
                            Column(
                                modifier = (if (active) routePeerBodyModifier else Modifier).fillMaxSize()
                                    .nestedScroll(screenScrollConnection)
                                    .verticalScroll(rememberScrollState())
                                    .padding(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = topContentPadding,
                                        bottom = bottomContentPadding
                                    ),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                when (tab) {
                                    AppTab.DASHBOARD -> DashboardScreen(
                                        database = database,
                                        databaseOpening = databaseOpening,
                                        foreground = active,
                                        ownsEntry = ::ownsEntry,
                                        preferences = dashboardPreferences,
                                        onCeilings = { if (ownsEntry()) openNested(AppTab.MEASUREMENTS) },
                                        onObjects = { if (ownsEntry()) navigateTo(AppTab.OBJECTS) },
                                        onClients = { if (ownsEntry()) navigateTo(AppTab.OBJECTS, clients = true) },
                                        onEstimates = { if (ownsEntry()) openNested(AppTab.ESTIMATES) },
                                        onCalendar = { if (ownsEntry()) openNested(AppTab.CALENDAR) },
                                        onCalendarEdit = { if (ownsEntry()) calendarEditor = it }
                                    )
                                    else -> Unit
                                }
                            }
                        }
                }
            }
            // Older section slots remain loadable. Child slots have independent
            // NavEntry saveable state and can coexist during Back.
            if (appSceneMounted && (entry.quickMeasurement || outerEditor || entry.calendarLinkReturn != null ||
                    entry.measurementProjectPicker || entry.quoteRevision != null || entry.projectQuote != null ||
                    settingsVisible && entry.settingsPage != SettingsPage.ROOT)) routeBody()
            else registryState.SaveableStateProvider(routeSlot, routeBody)
        }
        key(sessionGeneration) {
            if (appSceneMounted) {
                val peer = navigationPeerSection(navigation)
                val previous = remember { mutableStateOf(peer) }
                val peerTransition = remember(navigation) { peer != null && previous.value != null }
                SideEffect { previous.value = peer }
                // The consolidated project dialog still owns its own native window.
                // Keep its actual project underneath without a second active owner.
                val projectDialog = navigation.projectQuote != null
                val visualRoute = if (projectDialog) navigation.back() else navigation
                // The global header, bottom navigation and native dialogs remain
                // outside this capture. NavDisplay has no second peer animation;
                // nested and predictive transforms still belong to NavDisplay.
                Box(peerBodyModifier.fillMaxSize()) {
                    checkNotNull(appNavigation).AppScene(visualRoute, peerTransition) { entry, active ->
                        renderRoute(entry, active && !projectDialog)
                    }
                }
                if (projectDialog) renderRoute(navigation, true)
            } else renderRoute(navigation, true)
        }

        // As the original address moves into the top safe area, it takes the
        // place of СтеляПро. On a true return to the top, the chrome reappears.
        if (!nav3OwnsChrome) {
            if (!settingsVisible && tab != AppTab.PRICES && !isMeasurementDetailsOpen &&
                (!isProjectDetailsOpen || projectTitleProgress < 0.95f) &&
                (!navigation.measurementProjectPicker || pickerTitleProgress < 0.95f)
            ) RenderHeader(isProjectDetailsOpen, projectTitleProgress, navigation.measurementProjectPicker, showGlobalSearch)
            if (!isMeasurementEditOpen) BottomFade()
        }

        fun openCalendarRegistryTarget(hit: GlobalRegistryTarget) {
            if (nav3ProjectBusy()) return
            if (hit is GlobalRegistryTarget.Ceiling && tab == AppTab.OBJECTS && navigation.projectDetails?.projectId == hit.projectId) {
                updateNavigation(navigation.openLinkedCeiling(hit.projectId, hit.id))
                return
            }
            val target = when (hit) {
                is GlobalRegistryTarget.Project, is GlobalRegistryTarget.Client -> AppTab.OBJECTS
                is GlobalRegistryTarget.Ceiling -> AppTab.MEASUREMENTS
                is GlobalRegistryTarget.Quote -> AppTab.ESTIMATES
            }
            if (target != tab) {
                initialSearch = ""
                repeatedSearchRoute = null
                registryState.removeState(target.name)
                if (target == AppTab.OBJECTS) {
                    objectsStartInClients = hit is GlobalRegistryTarget.Client
                    clientsBackToObjects = false
                }
            }
            val destination = navigation.navigate(target)
            when (hit) {
                is GlobalRegistryTarget.Project -> updateNavigation(destination.openProject(hit.id))
                is GlobalRegistryTarget.Ceiling -> updateNavigation(navigation.openLinkedCeiling(hit.projectId, hit.id))
                is GlobalRegistryTarget.Client -> {
                    updateNavigation(destination)
                    if (routeState.value == destination) requestedClientId = hit.id
                }
                is GlobalRegistryTarget.Quote -> {
                    if (appNavigation != null && hit.consolidated) {
                        updateNavigation(destination.openQuoteRevision(QuoteRevision(hit.projectId, hit.seriesId, hit.revisionId)))
                    } else {
                        updateNavigation(destination)
                        if (routeState.value == destination) requestedQuote = hit
                    }
                }
            }
        }

        if (showGlobalSearch && openSearch) RegistrySearchDialog(
            database?.objectsClientsStore, onClose = { openSearch = false },
            // Android Dialog has its own window; opt into edge-to-edge so its
            // content receives the IME insets instead of being panned behind it.
            properties = DialogProperties(usePlatformDefaultWidth = false,
                dismissOnClickOutside = false, decorFitsSystemWindows = false),
            calendar = calendarStore,
            onWork = { openSearch = false; calendarEditor = CalendarEditorRoute.Open(it) },
        ) { hit ->
            openSearch = false
            openCalendarRegistryTarget(hit)
        }

        if (calendarStore != null) {
            projectCalendar?.let { projectUuid ->
                fun closeProjectCalendar() { projectCalendarStates.removeState(projectUuid); projectCalendar = null }
                projectCalendarStates.SaveableStateProvider(projectUuid) {
                androidx.compose.ui.window.Dialog(onDismissRequest = ::closeProjectCalendar, properties = calendarWindow) {
                    LocalCalendarDialogChrome.current(useDarkTheme)
                    Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Surface(Modifier.fillMaxWidth().fillMaxHeight(.66f), shape = MaterialTheme.shapes.extraLarge) {
                            WorkCalendarScreen(calendarStore, CalendarDisplayMode.LIST, {}, onEdit = { calendarEditor = it },
                                contentPadding = PaddingValues(8.dp), systemFirstDay = firstWeekday, projectFilter = projectUuid,
                                onClose = ::closeProjectCalendar)
                        }
                    }
                }
                }
            }
            calendarEditor?.let { route ->
                val origin = navigation
                val generation = editorSession.nav3RouteGeneration
                fun ownsCalendarEditor() = calendarEditor == route && navigation == origin &&
                    (appNavigation == null || (editorSession.nav3Database === database &&
                        editorSession.nav3RouteGeneration == generation))
                WorkEditor(calendarStore, route, onClose = { calendarEditor = null }, properties = calendarWindow,
                    incomingWork = notificationWork,
                    onIncomingWorkHandled = { accepted ->
                        if (accepted) notificationWork?.let { calendarEditor = CalendarEditorRoute.Open(it) }
                        onNotificationOpened()
                    },
                    registry = database?.objectsClientsStore,
                    openExternalUri = { url ->
                        val action = if (url.startsWith("tel:")) android.content.Intent.ACTION_DIAL else android.content.Intent.ACTION_VIEW
                        context.startActivity(android.content.Intent(action, Uri.parse(url)))
                    },
                    onRegistryTarget = calendarLink@{ hit ->
                        if (!ownsCalendarEditor() || nav3ProjectBusy()) return@calendarLink
                        val destination = when (hit) {
                            is GlobalRegistryTarget.Project -> navigation.openCalendarProject(hit.id)
                            is GlobalRegistryTarget.Ceiling -> navigation.openCalendarCeiling(hit.projectId, hit.id)
                            else -> navigation
                        }
                        if (destination != navigation && destination.calendarLinkReturn != null) {
                            calendarReturnOverlay = Triple(checkNotNull(destination.calendarLinkReturn).origin, route, projectCalendar)
                            openSearch = false
                            if (destination.current != tab) {
                                initialSearch = ""
                                repeatedSearchRoute = null
                                if (destination.current == AppTab.OBJECTS) {
                                    objectsStartInClients = false
                                    clientsBackToObjects = false
                                }
                            }
                            updateNavigation(destination)
                        } else if (hit is GlobalRegistryTarget.Project && navigation.projectDetails?.projectId == hit.id) {
                            calendarEditor = null
                            projectCalendar = null
                        } else if (hit !is GlobalRegistryTarget.Project && hit !is GlobalRegistryTarget.Ceiling) {
                            calendarEditor = null; projectCalendar = null; openSearch = false; openCalendarRegistryTarget(hit)
                        }
                    },
                    onSaved = { result, draft ->
                        if (ownsCalendarEditor()) {
                            calendarEditor = null
                            detachedCalendarWorks = result.detached
                            if (result.installationCompleted) completionProject = draft.projectUuid?.let { it to result.key }
                        }
                    })
            }
            CalendarSaveFeedback(detachedCalendarWorks, completionProject != null,
                onDismiss = { completionProject = null; detachedCalendarWorks = 0 },
                onComplete = {
                    val project = completionProject
                    completionProject = null
                    detachedCalendarWorks = 0
                    if (project != null) scope.launch {
                        runCatching { database?.objectsClientsStore?.completeCalendarProject(project.first, project.second) }
                    }
                })
        }

        if (!nav3OwnsChrome && !isMeasurementEditOpen && !measurementFullscreen && !navigation.measurementProjectPicker) {
            RenderBottomBar()
        }
    }
    }
    if (appNavigation != null) body()
    else AppPredictiveBackSurface(
        progress = predictiveBackProgress,
        fromLeftEdge = predictiveBackFromLeft,
        preview = backPreview,
        scene = previewScene,
        destination = previewScene?.back()?.takeUnless { backToObjectsList || documentEditsDirty },
        modifier = Modifier.fillMaxSize(),
        content = body,
    )
}

private fun canRenderInactiveRoute(route: AppNavigationState): Boolean =
    !route.quickMeasurement && route.projectQuote == null && route.measurementEdit == null &&
        route.measurementCreate == null && route.measurementDetails == null && !route.measurementProjectPicker &&
        when (route.current) {
            AppTab.SETTINGS -> route.settingsPage in setOf(SettingsPage.ROOT, SettingsPage.APPEARANCE,
                SettingsPage.CALENDAR, SettingsPage.CALCULATIONS, SettingsPage.DATA, SettingsPage.SYSTEM)
            AppTab.ESTIMATES -> route.quoteRevision == null
            AppTab.DASHBOARD, AppTab.OBJECTS, AppTab.MEASUREMENTS, AppTab.CALENDAR -> true
            else -> false
        }

private data class BackRequest(
    val origin: AppNavigationState,
    val destination: AppNavigationState,
    val clientsTab: Boolean,
    val dirty: Boolean,
    val calendarOverlay: Triple<List<String>, CalendarEditorRoute, String?>?,
    val preview: com.andreyceilings.shared.navigation.AppBackPreview,
    val lifecycleGeneration: Int,
    val projectOperationRevision: Long,
)

/** Keep the shared navigation guard attached to an in-flight save across Activity recreation. */
internal class MeasurementEditorSession : androidx.lifecycle.ViewModel() {
    val navigationGuard = com.andreyceilings.shared.measurement.MeasurementCreateNavigationGuard()
    val projectOperations = com.andreyceilings.shared.navigation.ProjectOperationGate()
    var nav3RouteGeneration by mutableLongStateOf(0L)
    var nav3Database by mutableStateOf<CeilingsDatabase?>(null)
    override fun onCleared() { navigationGuard.quoteSession.clear() }
}

// One activity-retained owner for both the dashboard and its auto-apply editor.
// A page exit or configuration change cannot start a second concurrent write.
internal class DashboardSettingsSession(application: android.app.Application) : androidx.lifecycle.ViewModel() {
    private val storage = application.getSharedPreferences("dashboard_preferences", Context.MODE_PRIVATE)
    var preferences by mutableStateOf(DashboardPreferences.decode(storage.getString("layout", null)))
        private set
    var saving by mutableStateOf(false)
        private set
    var saveFailed by mutableStateOf(false)
        private set

    fun save(next: DashboardPreferences) {
        if (saving || next == preferences) return
        saving = true
        saveFailed = false
        viewModelScope.launch {
            try {
                withContext(NonCancellable) {
                    val saved = withContext(Dispatchers.IO) {
                        storage.edit().putString("layout", next.encode()).commit()
                    }
                    if (saved) preferences = next
                    else saveFailed = true
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                saveFailed = true
            } finally {
                saving = false
            }
        }
    }
}
