package com.andreyceilings.app.calendar

import com.andreyceilings.shared.localization.appLanguageContext
import android.Manifest
import android.content.Intent
import android.app.Activity
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import com.andreyceilings.app.R
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import kotlinx.coroutines.launch
import com.andreyceilings.shared.localization.localizedAndroidContext
import java.util.Locale
import java.time.temporal.WeekFields
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.andreyceilings.shared.calendar.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AndroidCalendarIntegrationHost(store: CalendarStore?, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext
    val system = remember(app, store) { AndroidSystemCalendar(app) }
    val busyCache = remember(store) { linkedMapOf<Pair<WorkDateRange, TimeZone>, CalendarAvailability>() }
    val platformRevision by AndroidSystemCalendar.revision.collectAsState()
    val syncProblems by AndroidSystemCalendar.problems.collectAsState()
    val syncFailed by AndroidSystemCalendar.failed.collectAsState()
    val syncReason by AndroidSystemCalendar.failureReason.collectAsState()
    val coroutine = rememberCoroutineScope()
    var syncRetrying by remember { mutableStateOf(false) }
    val optionsFlow = remember(store) { store?.options() }
    val options = optionsFlow?.collectAsState(initial = CalendarRead.Loading)?.value
    val preferredFirstDay = when (options) {
        is CalendarRead.Ready -> options.value.settings.firstWeekday
        is CalendarRead.Unavailable -> options.previous?.settings?.firstWeekday
        else -> store?.cachedOptions()?.settings?.firstWeekday
    }
    fun refresh() {
        AndroidSystemCalendar.invalidate()
        CalendarReminderRuntime.enqueue(app)
        AndroidSystemCalendar.enqueue(app)
    }
    var setupStep by remember(store) { mutableStateOf(ReminderSetupStep.IDLE) }
    val permissionDevice = remember(app) { CalendarDeviceState(app) }
    val permissionActivity = remember(context) {
        generateSequence(context) { current ->
            (current as? ContextWrapper)?.baseContext?.takeIf { it !== current }
        }.filterIsInstance<Activity>().firstOrNull()
    }
    val calendarPermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refresh()
        if (setupStep == ReminderSetupStep.NOTIFICATIONS) {
            setupStep = reminderSetupAfterResult(setupStep, granted)
        }
    }
    val exactAccess = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refresh()
        when (setupStep) {
            ReminderSetupStep.NOTIFICATION_SETTINGS -> setupStep = reminderSetupAfterResult(setupStep,
                Build.VERSION.SDK_INT < 33 ||
                    app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
            ReminderSetupStep.EXACT -> setupStep = reminderSetupAfterResult(setupStep, canScheduleCalendarAlarms(app))
            ReminderSetupStep.CHANNEL -> setupStep = reminderSetupAfterResult(setupStep, canPostCalendarNotifications(app))
            else -> Unit
        }
    }
    fun openExactSettings(): Boolean {
        if (Build.VERSION.SDK_INT < 31) return false
        val candidates = listOf(
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", app.packageName, null)),
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.packageName, null)),
        )
        for (intent in candidates) {
            if (runCatching { exactAccess.launch(intent) }.isSuccess) return true
        }
        Toast.makeText(app.appLanguageContext(), R.string.p7b_exact_open_failed, Toast.LENGTH_LONG).show()
        return false
    }
    fun openNotificationSettings(): Boolean {
        val manager = app.getSystemService(android.app.NotificationManager::class.java)
        val appSettings = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, app.packageName)
        val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", app.packageName, null))
        val candidates = buildList {
            if (manager.areNotificationsEnabled()) {
                add(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, app.packageName)
                    .putExtra(Settings.EXTRA_CHANNEL_ID, CALENDAR_REMINDER_CHANNEL))
            }
            add(appSettings)
            add(details)
        }
        if (candidates.any { intent -> runCatching { exactAccess.launch(intent) }.isSuccess }) return true
        Toast.makeText(app.appLanguageContext(), R.string.p7b_notification_open_failed, Toast.LENGTH_LONG).show()
        return false
    }
    // Only an explicit setup action may enter NEXT. Denial or an unchanged
    // system permission ends this attempt; lifecycle refresh alone never prompts.
    LaunchedEffect(setupStep, store) {
        if (setupStep != ReminderSetupStep.NEXT) return@LaunchedEffect
        if (store == null || system.paused) {
            setupStep = ReminderSetupStep.IDLE
            return@LaunchedEffect
        }
        when (nextReminderSetupStep(
            notificationsGranted = Build.VERSION.SDK_INT < 33 ||
                app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
            exactGranted = canScheduleCalendarAlarms(app),
            postingAllowed = canPostCalendarNotifications(app),
        )) {
            ReminderSetupStep.NOTIFICATIONS -> {
                val rationale = permissionActivity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true
                if (useNotificationSettingsForRetry(permissionDevice.notificationPromptAttempted, rationale)) {
                    setupStep = ReminderSetupStep.NOTIFICATION_SETTINGS
                    if (!openNotificationSettings()) setupStep = ReminderSetupStep.IDLE
                } else {
                    setupStep = ReminderSetupStep.NOTIFICATIONS
                    permissionDevice.recordNotificationPromptAttempt()
                    if (runCatching { notifications.launch(Manifest.permission.POST_NOTIFICATIONS) }.isFailure) {
                        setupStep = ReminderSetupStep.IDLE
                        Toast.makeText(app.appLanguageContext(), R.string.p7b_notification_open_failed, Toast.LENGTH_LONG).show()
                    }
                }
            }
            ReminderSetupStep.EXACT -> {
                setupStep = ReminderSetupStep.EXACT
                if (!openExactSettings()) setupStep = ReminderSetupStep.IDLE
            }
            ReminderSetupStep.CHANNEL -> {
                setupStep = ReminderSetupStep.CHANNEL
                if (!openNotificationSettings()) setupStep = ReminderSetupStep.IDLE
            }
            else -> {
                setupStep = ReminderSetupStep.IDLE
                refresh()
            }
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, store) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && store != null) refresh()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val canRead = remember(platformRevision) { system.canRead }
    val device = remember(app) { CalendarDeviceState(app) }
    val snapshot = key(store) {
        val read by produceState<CalendarIntegrationSnapshot?>(null, store) {
            if (store == null) return@produceState
            store.integrationChanges.collect {
                try { value = store.integrationSnapshot() }
                catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                catch (_: Exception) { value = null }
            }
        }
        read
    }
    // Adopt legacy unknown intent once on this device; never infer a granted
    // permission on a new phone. Explicit portable values always win.
    val portableSettings = snapshot?.settings
    LaunchedEffect(store, portableSettings?.remindersRequested, portableSettings?.busyRequested, portableSettings != null) {
        if (store != null && portableSettings != null &&
            (portableSettings.remindersRequested == null || portableSettings.busyRequested == null)) {
            try {
                store.updateIntegrationSettings { current -> current.copy(
                    remindersRequested = current.remindersRequested ?: device.remindersRequested,
                    busyRequested = current.busyRequested ?: device.busyCalendars.isNotEmpty(),
                ) }
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { /* Retain unknown intent and retry on the next session. */ }
        }
    }
    val destination = remember(platformRevision) { device.destination }
    val deviceBusy = remember(platformRevision) { device.busyCalendars }
    val busyIntended = portableSettings?.busyIntended(deviceBusy.isNotEmpty()) ?: false
    val selectedBusy = if (busyIntended) deviceBusy else emptySet()
    val requestedSync = snapshot?.let { current ->
        val global = device.syncTransition?.enabled ?: current.settings.syncEnabled
        val suspended = device.effectiveSuspendedRules(current)
        val explicit = current.enabledSyncRules().any { it.deviceToken() !in suspended }
        global || explicit
    } ?: false
    val pendingCleanup = remember(platformRevision) { device.hasPendingSyncCleanup }
    LaunchedEffect(store, snapshot?.syncRuleIntents, snapshot?.enabledSyncRules(), platformRevision) {
        val current = snapshot ?: return@LaunchedEffect
        if (store != null && device.syncTransition == null &&
            current.enabledSyncRules().any { it !in current.syncRuleIntents }) {
            try { store.adoptSyncRuleIntents(device.legacySuspendedRules(current)) }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { /* Worker/confirmation can retry. */ }
        }
    }
    val needsProvider = store != null && (requestedSync || busyIntended || pendingCleanup)
    val choices = key(store, canRead, needsProvider, destination, selectedBusy) {
        val result by produceState<Result<List<SystemCalendarChoice>>?>(null, platformRevision) {
            if (needsProvider && canRead) {
                try {
                    kotlinx.coroutines.delay(150)
                    value = Result.success(system.choices())
                } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                catch (failure: Exception) { value = Result.failure(failure) }
            }
        }
        result
    }
    val knownChoices = choices?.getOrNull()
    val persistedFailure = remember(platformRevision) { device.syncFailure }
    val warnings = if (store == null || snapshot == null) CalendarIntegrationWarnings() else
        calendarIntegrationWarnings(CalendarIntegrationHealthInput(
            syncRequested = requestedSync,
            busyConfigured = busyIntended,
            remindersRequested = snapshot.settings.remindersIntended(device.remindersRequested),
            restorePending = device.paused,
            readGranted = canRead,
            writeGranted = system.canWrite,
            destinationConfigured = destination != null,
            destinationWritable = knownChoices?.any { it.identity == destination && it.writable }
                ?: false.takeIf { choices?.isFailure == true },
            busyAvailable = if (busyIntended && selectedBusy.isEmpty()) false else knownChoices?.let { list ->
                selectedBusy.all { id -> list.any { it.identity == id } }
            } ?: false.takeIf { choices?.isFailure == true },
            syncFailed = syncFailed || syncProblems.isNotEmpty() || persistedFailure != null,
            pendingCleanup = pendingCleanup,
            remindersReady = device.remindersRequested && canPostCalendarNotifications(app) && canScheduleCalendarAlarms(app),
        ))
    DisposableEffect(store, canRead) {
        val observer = if (store != null && canRead) system.observe() else null
        onDispose { observer?.close() }
    }
    val bridge = remember(store, platformRevision, syncProblems, syncFailed, syncReason, syncRetrying, persistedFailure, portableSettings, selectedBusy) {
        object : CalendarIntegrationPlatform {
            override val revision = platformRevision
            override val problems = syncProblems
            override val failed = syncFailed || persistedFailure != null
            override val failureReason = syncReason ?: persistedFailure
            override val retrying = syncRetrying
            override val exactAlarmsGranted = canScheduleCalendarAlarms(app)
            override fun requestExactAlarms() { if (setupStep == ReminderSetupStep.IDLE) openExactSettings() }
            override val restorePending = system.paused
            override val remindersReady = portableSettings?.remindersRequested != false && CalendarDeviceState(app).remindersRequested &&
                canPostCalendarNotifications(app) && canScheduleCalendarAlarms(app)
            override val readCalendarGranted = system.canRead
            override val writeCalendarGranted = system.canWrite
            override val busySelection = selectedBusy
            override val destination = system.destinationSelection

            override val showBackgroundAutostartGuidance: Boolean =
                listOf(Build.MANUFACTURER, Build.BRAND).any {
                    it.lowercase(Locale.ROOT) in setOf("xiaomi", "redmi", "poco")
                }

            override fun openReminderAppSettings() {
                if (setupStep == ReminderSetupStep.IDLE) openNotificationSettings()
            }

            override fun openBackgroundAutostartSettings() {
                if (!showBackgroundAutostartGuidance || setupStep != ReminderSetupStep.IDLE) return
                // The public APPLICATION_SETTINGS action can open Manage apps instead of
                // the Apps category on HyperOS. Try the explicit Apps dashboard first.
                // This exported AOSP component is not a guaranteed Xiaomi API.
                val dashboard = Intent(Intent.ACTION_MAIN).setClassName(
                    "com.android.settings", "com.android.settings.Settings\$AppDashboardActivity")
                if (runCatching { exactAccess.launch(dashboard) }.isSuccess) return

                // Do not redirect to an app list or the Libellaro detail page.
                // Open system Settings and let the user follow the visible menu path.
                val root = Intent(Settings.ACTION_SETTINGS).setPackage("com.android.settings")
                if (runCatching { exactAccess.launch(root) }.isFailure &&
                    runCatching { exactAccess.launch(Intent(Settings.ACTION_SETTINGS)) }.isFailure) {
                    Toast.makeText(app.appLanguageContext(), R.string.p7b_notification_open_failed, Toast.LENGTH_LONG).show()
                }
            }

            override fun requestReminders() {
                val currentStore = store ?: return
                if (setupStep != ReminderSetupStep.IDLE || system.paused) return
                setupStep = ReminderSetupStep.SAVING
                coroutine.launch {
                    try {
                        currentStore.updateIntegrationSettings { it.copy(remindersRequested = true) }
                        CalendarDeviceState(app).requestReminders()
                        ensureCalendarReminderChannel(app)
                        refresh()
                        setupStep = ReminderSetupStep.NEXT
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        setupStep = ReminderSetupStep.IDLE
                        throw cancelled
                    } catch (_: Exception) {
                        setupStep = ReminderSetupStep.IDLE
                        Toast.makeText(app.appLanguageContext(), R.string.p7b_intent_save_failed, Toast.LENGTH_LONG).show()
                    }
                }
            }

            override fun requestCalendarAccess(write: Boolean) {
                calendarPermissions.launch(if (write) arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                    else arrayOf(Manifest.permission.READ_CALENDAR))
            }

            override fun retry() {
                if (syncRetrying) return
                syncRetrying = true
                coroutine.launch {
                    try {
                        AndroidSystemCalendar.enqueue(app)
                        system.reconcile()
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // Reconciliation records its own generation-scoped result.
                    } finally {
                        syncRetrying = false
                        AndroidSystemCalendar.invalidate()
                    }
                }
            }
            override suspend fun remindersChanged() {
                withContext(Dispatchers.IO) { CalendarReminderRuntime.reconcile(app) }
                refresh()
            }
            override suspend fun choices() = system.choices().map { CalendarDestinationChoice(it.identity, it.label, it.writable) }
            override suspend fun selectBusy(identities: Set<String>) = system.selectBusy(identities)
            override suspend fun selectDestination(identity: String, move: Boolean) = system.selectDestination(identity, move)
            override suspend fun createDestination() = system.createLocalCalendar()
            override suspend fun confirmRestore() = system.confirmRestore()
            override fun reactivateSyncRule(rule: CalendarSyncRule) = CalendarDeviceState(app).activateRule(rule.deviceToken())
            override suspend fun enableSync() = system.enableSync()
            override suspend fun disableSync(remove: Boolean) = system.disableSync(remove)
            override suspend fun detachSync() = system.detachSync()
            override suspend fun manualExport(key: WorkOccurrenceKey, version: Long, managed: Boolean,
                confirmation: CalendarExportConfirmation?): CalendarManualExportResult {
                val result = system.manualExport(key, version, managed, confirmation)
                if (result == CalendarManualExportResult.Exported) refresh()
                return result
            }
            override suspend fun snooze(key: WorkOccurrenceKey, at: Instant) = withContext(Dispatchers.IO) {
                CalendarReminderRuntime.snooze(app, key, at).also {
                    if (it) CalendarReminderRuntime.enqueue(app)
                }
            }
            override fun cachedAvailability(range: WorkDateRange, zone: TimeZone) =
                busyCache[range to zone].takeIf { readCalendarGranted && !restorePending && busySelection.isNotEmpty() }

            override suspend fun refreshAvailability(range: WorkDateRange, zone: TimeZone): CalendarAvailability {
                val fresh = system.availability(range, zone)
                busyCache[range to zone] = fresh
                if (busyCache.size > 12) busyCache.remove(busyCache.keys.first())
                return fresh
            }

            override suspend fun availability(range: WorkDateRange, zone: TimeZone) = system.availability(range, zone)
        }
    }
    val pickerFactory: @Composable (Long?) -> DatePickerState = { initial ->
        val base = localizedAndroidContext().resources.configuration.locales[0]
        val first = preferredFirstDay ?: kotlinx.datetime.DayOfWeek.entries[(java.util.Calendar.getInstance().firstDayOfWeek + 5) % 7]
        val dayTag = first.name.lowercase().take(3)
        val locale = remember(base, dayTag) {
            val adjusted = Locale.Builder().setLocale(base).setUnicodeLocaleKeyword("fw", dayTag).build()
            // Older Android releases may ignore fw; retain the app's language in that case.
            adjusted.takeIf { WeekFields.of(it).firstDayOfWeek.value == first.ordinal + 1 } ?: base
        }
        var previous by remember(initial) { mutableStateOf<DatePickerState?>(null) }
        val state = remember(locale, initial) {
            val old = previous
            DatePickerState(
                locale = locale,
                initialSelectedDateMillis = if (old == null) initial else old.selectedDateMillis,
                initialDisplayedMonthMillis = old?.displayedMonthMillis ?: initial,
                initialDisplayMode = old?.displayMode ?: DisplayMode.Picker,
            )
        }
        SideEffect { previous = state }
        state
    }
    val dialogChrome: @Composable (Boolean) -> Unit = { dark ->
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
        }
    }
    CompositionLocalProvider(LocalCalendarIntegrationPlatform provides bridge,
        LocalCalendarIntegrationWarnings provides warnings,
        LocalCalendarPickerFactory provides pickerFactory, LocalCalendarDialogChrome provides dialogChrome,
        content = content)
}
