package com.libellaro.app

import com.libellaro.shared.localization.AndroidAppLanguageResources
import com.libellaro.shared.localization.AndroidAppLanguageStorage
import com.libellaro.shared.localization.AppLanguageState
import com.libellaro.shared.localization.localizedAndroidContext
import android.os.Bundle
import android.content.Intent
import com.libellaro.app.calendar.OPEN_REMINDER_CALENDAR
import com.libellaro.app.activation.ActivationScreen
import com.libellaro.app.activation.AndroidActivationRuntime
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.layout.fillMaxSize
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.ViewModelProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.libellaro.app.data.security.StorageSpaceGuard
import com.libellaro.app.data.PerformanceDiagnosticsLog
import com.libellaro.app.data.db.CeilingsDatabase
import com.libellaro.app.data.db.AndroidDeferredAudit
import com.libellaro.shared.db.DeferredAuditStatus
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.collect
import com.libellaro.app.data.db.DatabaseStartupDiagnostics
import com.libellaro.app.data.backup.BackupPasswordStore
import com.libellaro.app.data.backup.AutomaticBackupScheduler
import com.libellaro.app.data.backup.AutomaticBackupSettings
import com.libellaro.app.ui.screens.AndroidEstimateDocumentExport
import com.libellaro.app.ui.theme.CeilingsTheme
import com.libellaro.app.ui.theme.ThemeMode
import com.libellaro.shared.theme.ThemePalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    internal var startupPerf: StartupPerfCapture? = null
        private set
    private var businessStarted = false
    private var checkingActivation = false
    private var pendingActivationIntent = false
    private var foreground = false
    private var businessPermit: Long? = null
    private var restartingForActivation = false
    private var foregroundCheck: Job? = null
    private var activationCover: android.app.Dialog? = null

    // Keep the admitted Compose tree alive on a valid warm return. Hide it
    // while verification is pending, including return from external pickers.
    private fun hideBusinessContent() {
        findViewById<android.view.View>(android.R.id.content)?.visibility = android.view.View.INVISIBLE
    }

    private fun clearActivationCover() {
        activationCover?.dismiss()
        activationCover = null
    }

    private fun restartForActivation() {
        if (restartingForActivation || isFinishing || isDestroyed || !foreground) return
        restartingForActivation = true
        hideBusinessContent()
        pendingActivationIntent = false
        navigationSession.bindCalendarSession(null)
        startActivity(Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }

    private fun checkForegroundActivation() {
        if (!AndroidActivationRuntime.required || !businessStarted || !foreground) return
        foregroundCheck?.cancel()
        hideBusinessContent()
        if (activationCover == null) {
            activationCover = android.app.Dialog(this, android.R.style.Theme_Material_Light_NoActionBar).apply {
                setCancelable(false)
                val label = android.widget.TextView(this@MainActivity).apply {
                    text = getString(R.string.activation_checking)
                    gravity = android.view.Gravity.CENTER
                    textSize = 18f
                }
                setContentView(label)
                window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                show()
                window?.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
            }
        }
        foregroundCheck = lifecycleScope.launch {
            val admitted = AndroidActivationRuntime.allowsEntryAsync(applicationContext)
            if (!foreground || isFinishing || isDestroyed) return@launch
            if (admitted && AndroidActivationRuntime.acceptsPermit(businessPermit)) {
                clearActivationCover()
                findViewById<android.view.View>(android.R.id.content)?.visibility = android.view.View.VISIBLE
                if (pendingActivationIntent) {
                    pendingActivationIntent = false
                    handleCalendarIntent(intent)
                }
            } else {
                // No reuse of an old navigation ViewModel or saved editor
                // state after denial. No database/file deletion. Outstanding
                // database transactions and restore rollback keep their own
                // existing safety contracts.
                restartForActivation()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        foreground = true
        checkForegroundActivation()
    }

    override fun onPause() {
        foreground = false
        foregroundCheck?.cancel()
        foregroundCheck = null
        if (AndroidActivationRuntime.required && businessStarted) hideBusinessContent()
        clearActivationCover()
        super.onPause()
    }
    private val databaseFailure = mutableStateOf<DatabaseStartupDiagnostics.Report?>(null)
    private val databaseState = mutableStateOf<CeilingsDatabase?>(null)
    private val databaseOpening = mutableStateOf(true)
    private val navigationSession by lazy { ViewModelProvider(this)[MainNavigationSession::class.java] }
    private val storageWarning = mutableStateOf<StorageSpaceGuard.StartupWarning?>(null)
    private val themeMode = mutableStateOf(ThemeMode.SYSTEM)
    private val themePalette = mutableStateOf(ThemePalette.LIBELLARO_BRAND)
    private val startupFailure = mutableStateOf<DatabaseStartupDiagnostics.Report?>(null)

    private fun saveThemeMode(mode: ThemeMode) {
        themeMode.value = mode
        getSharedPreferences("app_preferences", MODE_PRIVATE).edit()
            .putString("theme_mode", mode.name).apply()
    }

    private fun saveThemePalette(palette: ThemePalette) {
        themePalette.value = palette
        getSharedPreferences("app_preferences", MODE_PRIVATE).edit()
            .putString("theme_palette", palette.name).apply()
    }

    override fun onStop() {
        startupPerf?.stop("activity_stop")
        if (businessStarted && AutomaticBackupSettings.backgroundEnabled(applicationContext) &&
            AutomaticBackupSettings.anyEnabled(applicationContext) &&
            BackupPasswordStore.folder(applicationContext) != null
        ) {
            AutomaticBackupScheduler.triggerOnBackground(applicationContext)
        }
        super.onStop()
    }

    override fun onUserInteraction() {
        if (businessStarted) {
            if (AndroidActivationRuntime.required && !AndroidActivationRuntime.acceptsPermit(businessPermit)) restartForActivation()
            else AndroidDeferredAudit.onInteraction()
        }
        super.onUserInteraction()
    }

    override fun onDestroy() {
        foregroundCheck?.cancel()
        clearActivationCover()
        startupPerf?.close()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (AndroidActivationRuntime.required) {
            pendingActivationIntent = true
            checkForegroundActivation()
        } else if (businessStarted) handleCalendarIntent(intent) else pendingActivationIntent = true
    }

    private fun handleCalendarIntent(intent: Intent) {
        if (intent.action != OPEN_REMINDER_CALENDAR && intent.action != "com.libellaro.app.calendar.OPEN") return
        navigationSession.queueCalendarIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (businessStarted && AndroidActivationRuntime.acceptsPermit(businessPermit)) outState.putStringArrayList(NAVIGATION_STATE_KEY, ArrayList(navigationSession.state.value.snapshot()))
        super.onSaveInstanceState(outState)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (BuildConfig.STARTUP_DIAGNOSTICS) startupPerf = StartupPerfCapture(this)
        val splashStartedAt = SystemClock.elapsedRealtime()
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Intentional brand presentation on a new Activity launch only.
        // Keep the frame gate cheap; DB/startup work continues independently.
        // PERF and macrobenchmark variants measure startup without presentation timing.
        if (savedInstanceState == null && !BuildConfig.STARTUP_DIAGNOSTICS &&
            !BuildConfig.PERFORMANCE_TOOLING && intent.action == Intent.ACTION_MAIN &&
            intent.hasCategory(Intent.CATEGORY_LAUNCHER)) {
            splash.setKeepOnScreenCondition {
                SystemClock.elapsedRealtime() - splashStartedAt < 1000L
            }
            splash.setOnExitAnimationListener { provider ->
                if (!android.animation.ValueAnimator.areAnimatorsEnabled()) {
                    provider.remove()
                } else {
                    android.animation.ObjectAnimator.ofFloat(provider.view, "alpha", 1f, 0f).apply {
                        duration = 200L
                        addListener(object : android.animation.AnimatorListenerAdapter() {
                            override fun onAnimationEnd(animation: android.animation.Animator) {
                                provider.remove()
                            }
                        })
                        start()
                    }
                }
            }
        }
        startupPerf?.mark("super_on_create")
        WindowCompat.enableEdgeToEdge(window)
        themeMode.value = runCatching {
            ThemeMode.valueOf(getSharedPreferences("app_preferences", MODE_PRIVATE)
                .getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
        }.getOrDefault(ThemeMode.SYSTEM)
        themePalette.value = ThemePalette.fromPreference(
            getSharedPreferences("app_preferences", MODE_PRIVATE).getString("theme_palette", null))
        val appLanguage = AppLanguageState(AndroidAppLanguageStorage(this))
        if (AndroidActivationRuntime.required) {
            // Suppress stale recents snapshots for the isolated gated build.
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            val service = AndroidActivationRuntime.service(applicationContext)
            lifecycleScope.launch {
                AndroidActivationRuntime.admissionState.collect { snapshot ->
                    if (businessStarted && businessPermit?.let(snapshot::accepts) != true) {
                        hideBusinessContent()
                        restartForActivation()
                    }
                }
            }
            setContent {
                AndroidAppLanguageResources(appLanguage) {
                    CeilingsTheme(mode = themeMode.value, palette = themePalette.value, onPaletteChange = ::saveThemePalette) {
                        ActivationScreen(service) {
                            if (!businessStarted && !checkingActivation) {
                                checkingActivation = true
                                lifecycleScope.launch {
                                    try {
                                        val permit = withContext(Dispatchers.IO) {
                                            if (!AndroidActivationRuntime.allowsEntry(applicationContext)) null
                                            else try {
                                                CeilingsDatabase.retireRevokedSession()
                                                AndroidActivationRuntime.currentPermit()
                                            } catch (_: com.libellaro.app.activation.ActivationRequiredException) {
                                                null
                                            } catch (cancelled: CancellationException) {
                                                throw cancelled
                                            } catch (_: Exception) {
                                                null
                                            }
                                        }
                                        if (permit != null && AndroidActivationRuntime.acceptsPermit(permit)) {
                                            businessPermit = permit
                                            beginBusiness(savedInstanceState, appLanguage)
                                        }
                                    } finally {
                                        checkingActivation = false
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else beginBusiness(savedInstanceState, appLanguage)
    }

    private fun beginBusiness(savedInstanceState: Bundle?, appLanguage: AppLanguageState) {
        if (businessStarted || !AndroidActivationRuntime.acceptsPermit(businessPermit)) return
        businessStarted = true
        navigationSession.restoreOnce(savedInstanceState?.getStringArrayList(NAVIGATION_STATE_KEY))
        if (savedInstanceState == null || pendingActivationIntent) handleCalendarIntent(intent)
        pendingActivationIntent = false
        // #144: remove the retired one-time trigger without changing the two active modes.
        AutomaticBackupSettings.removeLegacyDatabaseChangeMode(applicationContext)
        runCatching {
            AutomaticBackupScheduler.cancelLegacyDatabaseChange(applicationContext)
        }.onFailure { failure ->
            android.util.Log.w("AutomaticBackup", "Legacy backup work cancellation failed", failure)
        }
        startupPerf?.mark("bootstrap_end")
        val activityStartedAt = SystemClock.elapsedRealtime()
        lifecycleScope.launch {
            try {
                val (db, warning) = withContext(Dispatchers.IO) {
                    // Non-blocking internal-storage preflight BEFORE opening
                    // SQLCipher. It is only advisory; normal reads stay usable.
                    val perf = startupPerf
                    val pruneStarted = perf?.clock()
                    runCatching { com.libellaro.app.ui.screens.pruneExpiredEstimatePdfCache(applicationContext) }
                    runCatching { com.libellaro.app.ui.screens.pruneExpiredPriceCsvShareCache(applicationContext) }
                    perf?.duration("cache_prune", pruneStarted)
                    val storageStarted = perf?.clock()
                    val warning = StorageSpaceGuard.startupWarningData(applicationContext)
                    perf?.duration("storage_preflight", storageStarted)
                    val databaseOpenStartedAt = SystemClock.elapsedRealtime()
                    val database = if (perf == null) CeilingsDatabase.getForStartup(applicationContext)
                        else perf.captureDatabase { CeilingsDatabase.getForStartup(applicationContext) }
                    val databaseOpenedAt = SystemClock.elapsedRealtime()
                    PerformanceDiagnosticsLog.record(
                        applicationContext,
                        "database_open_ms=${databaseOpenedAt - databaseOpenStartedAt} " +
                            "activity_to_database_ready_ms=${databaseOpenedAt - activityStartedAt}"
                    )
                    database to warning
                }
                navigationSession.bindCalendarSession(db)
                databaseState.value = db
                storageWarning.value = warning
                databaseOpening.value = false
                startupPerf?.mark("database_ready")
            } catch (_: com.libellaro.app.activation.ActivationSessionRevokedException) {
                restartForActivation()
            } catch (cancelled: CancellationException) {
                // Activity cancellation is not a database-open failure.
                throw cancelled
            } catch (failure: Exception) {
                val report = DatabaseStartupDiagnostics.report(failure)
                databaseFailure.value = report
                startupFailure.value = report
                databaseOpening.value = false
                startupPerf?.mark("database_failed")
                if (BuildConfig.DEBUG) android.util.Log.e("CeilingsDatabaseOpen",report.debugTrace)
            }
        }
        setContent {
            val admittedDatabase = databaseState.value
            var auditStatus by remember(admittedDatabase) { mutableStateOf<DeferredAuditStatus?>(null) }
            LaunchedEffect(admittedDatabase) {
                if (admittedDatabase != null) {
                    val audit = withContext(Dispatchers.IO) { AndroidDeferredAudit.admitted(applicationContext, admittedDatabase) }
                    if (audit == null) {
                        if (databaseState.value === admittedDatabase) {
                            navigationSession.bindCalendarSession(null)
                            databaseState.value = null
                            databaseFailure.value = DatabaseStartupDiagnostics.report(
                                IllegalStateException("Database session retired during admission"))
                        }
                    } else audit.status.collect {
                        auditStatus = it
                        startupPerf?.auditPhase(it.phase.name)
                    }
                }
            }
            val businessOpening = databaseOpening.value || (admittedDatabase != null && auditStatus == null)
            LaunchedEffect(admittedDatabase, auditStatus?.restricted) {
                if (admittedDatabase != null && auditStatus?.restricted == false) {
                    startupPerf?.mark("business_database_ready")
                }
            }
            val pendingCalendarIntent = navigationSession.calendar.pending.value
            LaunchedEffect(admittedDatabase, auditStatus?.restricted, pendingCalendarIntent) {
                if (admittedDatabase != null && auditStatus?.restricted == false && pendingCalendarIntent != null)
                    navigationSession.validateCalendarIntent(applicationContext, admittedDatabase, pendingCalendarIntent)
            }
            val calendarDelivery = navigationSession.calendar.delivery.value?.takeIf {
                it.session === admittedDatabase && CeilingsDatabase.isCurrentSession(it.session) &&
                    auditStatus?.restricted == false
            }
            AndroidAppLanguageResources(appLanguage) {
                val strings = localizedAndroidContext()
                CeilingsTheme(mode = themeMode.value, palette = themePalette.value, onPaletteChange = ::saveThemePalette) {
                    val appContent: @androidx.compose.runtime.Composable () -> Unit = {
                    AndroidEstimateDocumentExport {
                        CeilingsApp(
                            databaseOpening = businessOpening,
                            appLanguage = appLanguage,
                            navigationState = navigationSession.state,
                            themeMode = themeMode.value,
                            onThemeModeChange = ::saveThemeMode,
                            databaseStatus = if (auditStatus?.restricted == true) strings.getString(R.string.deferred_audit_restricted)
                            else databaseFailure.value?.localizedStatus(strings) ?: strings.getString(
                                if (databaseOpening.value || (admittedDatabase != null && auditStatus == null)) R.string.database_opening else R.string.database_active
                            ),
                            database = admittedDatabase.takeIf { auditStatus?.restricted == false },
                            maintenanceDatabase = admittedDatabase.takeUnless { businessOpening },
                            auditStatus = auditStatus,
                            notificationWork = (calendarDelivery?.result as? MainNavigationSession.CalendarTarget.Work)?.key,
                            onNotificationOpened = { navigationSession.calendar.consume(calendarDelivery) },
                            notificationCalendar = calendarDelivery?.result == MainNavigationSession.CalendarTarget.Calendar,
                            onNotificationCalendarOpened = { navigationSession.calendar.consume(calendarDelivery) },
                            onDatabaseReplaced = { refreshed ->
                                navigationSession.bindCalendarSession(refreshed, replacement = refreshed !== databaseState.value || refreshed == null)
                                databaseState.value = refreshed
                                startupFailure.value = null
                                databaseFailure.value = if (refreshed == null) DatabaseStartupDiagnostics.report(
                                    IllegalStateException("Database unavailable after restore")) else null
                            }
                        )
                    }
                    }
                    if (BuildConfig.STARTUP_DIAGNOSTICS) {
                        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                            appContent()
                            startupPerf?.Control(androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.CenterEnd))
                        }
                    } else appContent()
                    startupFailure.value?.let { report ->
                        AlertDialog(onDismissRequest = { startupFailure.value = null },
                            title = { Text(strings.getString(R.string.database_unavailable_title)) }, text = { Text(report.localizedStatus(strings)) },
                            confirmButton = { TextButton(onClick = {
                                val clipboard = getSystemService(android.content.ClipboardManager::class.java)
                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText(strings.getString(R.string.database_error_code),report.code))
                            }) { Text(strings.getString(R.string.copy_error_code)) } },
                            dismissButton = { TextButton(onClick = { startupFailure.value = null }) { Text(strings.getString(R.string.dialog_ok)) } })
                    }
                    storageWarning.value?.let { warning ->
                        AlertDialog(
                            onDismissRequest = { storageWarning.value = null },
                            title = { Text(strings.getString(R.string.storage_low)) },
                            text = { Text(warning.localizedText(strings)) },
                            confirmButton = {
                                TextButton(onClick = { storageWarning.value = null }) {
                                    Text(strings.getString(R.string.dialog_ok))
                                }
                            }
                        )
                    }
                }
            }
        }
        if (AndroidActivationRuntime.required && !foreground) hideBusinessContent()
        startupPerf?.let { perf ->
            perf.mark("set_content_return")
            runCatching {
                window.decorView.viewTreeObserver.registerFrameCommitCallback {
                    perf.mark("first_window_frame_commit")
                }
            }
        }
    }
}

private const val NAVIGATION_STATE_KEY = "libellaro.navigation.route_ids"
