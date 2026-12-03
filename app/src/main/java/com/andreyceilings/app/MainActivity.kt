package com.andreyceilings.app

import android.os.Bundle
import android.content.Intent
import com.andreyceilings.shared.calendar.WorkOccurrenceKey
import com.andreyceilings.app.calendar.CalendarReminderRuntime
import com.andreyceilings.app.calendar.OPEN_REMINDER_CALENDAR
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.andreyceilings.app.data.security.StorageSpaceGuard
import com.andreyceilings.app.data.PerformanceDiagnosticsLog
import com.andreyceilings.app.data.db.CeilingsDatabase
import com.andreyceilings.app.data.db.DatabaseStartupDiagnostics
import com.andreyceilings.app.data.backup.BackupPasswordStore
import com.andreyceilings.app.data.backup.AutomaticBackupScheduler
import com.andreyceilings.app.data.backup.AutomaticBackupSettings
import com.andreyceilings.app.ui.screens.AndroidEstimateDocumentExport
import com.andreyceilings.app.ui.theme.CeilingsTheme
import com.andreyceilings.app.ui.theme.ThemeMode
import com.andreyceilings.shared.theme.ThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val databaseStatus = mutableStateOf("Перевірка зашифрованої бази…")
    private val databaseState = mutableStateOf<CeilingsDatabase?>(null)
    private val storageWarning = mutableStateOf<String?>(null)
    private val themeMode = mutableStateOf(ThemeMode.SYSTEM)
    private val themePalette = mutableStateOf(ThemePalette.LIBELLARO)
    private val notificationWork = mutableStateOf<WorkOccurrenceKey?>(null)
    private val notificationCalendar = mutableStateOf(false)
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
        if (AutomaticBackupSettings.backgroundEnabled(applicationContext) &&
            AutomaticBackupSettings.anyEnabled(applicationContext) &&
            BackupPasswordStore.folder(applicationContext) != null
        ) {
            AutomaticBackupScheduler.triggerOnBackground(applicationContext)
        }
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleCalendarIntent(intent)
    }

    private fun handleCalendarIntent(intent: Intent) {
        if (intent.action == OPEN_REMINDER_CALENDAR) {
            lifecycleScope.launch {
                val valid = withContext(Dispatchers.IO) {
                    runCatching { CalendarReminderRuntime.openOverflow(this@MainActivity, intent) }.getOrDefault(false)
                }
                if (valid) notificationCalendar.value = true
            }
            return
        }
        if (intent.action != "com.andreyceilings.app.calendar.OPEN") return
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { CalendarReminderRuntime.open(this@MainActivity, intent) } }
            result.getOrNull()?.let { notificationWork.value = it }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // #144: remove the retired one-time trigger without changing the two active modes.
        AutomaticBackupSettings.removeLegacyDatabaseChangeMode(applicationContext)
        runCatching {
            AutomaticBackupScheduler.cancelLegacyDatabaseChange(applicationContext)
        }.onFailure { failure ->
            android.util.Log.w("AutomaticBackup", "Legacy backup work cancellation failed", failure)
        }
        WindowCompat.enableEdgeToEdge(window)
        themeMode.value = runCatching {
            ThemeMode.valueOf(getSharedPreferences("app_preferences", MODE_PRIVATE)
                .getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
        }.getOrDefault(ThemeMode.SYSTEM)
        themePalette.value = ThemePalette.fromPreference(
            getSharedPreferences("app_preferences", MODE_PRIVATE).getString("theme_palette", null))
        val activityStartedAt = SystemClock.elapsedRealtime()
        lifecycleScope.launch {
            try {
                val (db, warning) = withContext(Dispatchers.IO) {
                    // Non-blocking internal-storage preflight BEFORE opening
                    // SQLCipher. It is only advisory; normal reads stay usable.
                    runCatching { com.andreyceilings.app.ui.screens.pruneExpiredEstimatePdfCache(applicationContext) }
                    runCatching { com.andreyceilings.app.ui.screens.pruneExpiredPriceCsvShareCache(applicationContext) }
                    val warning = StorageSpaceGuard.startupWarning(applicationContext)
                    val databaseOpenStartedAt = SystemClock.elapsedRealtime()
                    val database = CeilingsDatabase.get(applicationContext)
                    val databaseOpenedAt = SystemClock.elapsedRealtime()
                    PerformanceDiagnosticsLog.record(
                        applicationContext,
                        "database_open_ms=${databaseOpenedAt - databaseOpenStartedAt} " +
                            "activity_to_database_ready_ms=${databaseOpenedAt - activityStartedAt}"
                    )
                    database to warning
                }
                databaseState.value = db
                if (savedInstanceState == null) handleCalendarIntent(intent)
                storageWarning.value = warning
                databaseStatus.value = "Зашифрована база даних активна"
            } catch (failure: Exception) {
                val report = DatabaseStartupDiagnostics.report(failure)
                databaseStatus.value = report.status
                startupFailure.value = report
                if (BuildConfig.DEBUG) android.util.Log.e("CeilingsDatabaseOpen",report.debugTrace)
            }
        }
        setContent {
            CeilingsTheme(mode = themeMode.value, palette = themePalette.value, onPaletteChange = ::saveThemePalette) {
                AndroidEstimateDocumentExport {
                    CeilingsApp(
                        themeMode = themeMode.value,
                        onThemeModeChange = ::saveThemeMode,
                        databaseStatus = databaseStatus.value,
                        database = databaseState.value,
                        notificationWork = notificationWork.value,
                        onNotificationOpened = { notificationWork.value = null },
                        notificationCalendar = notificationCalendar.value,
                        onNotificationCalendarOpened = { notificationCalendar.value = false },
                        onDatabaseReplaced = { refreshed ->
                            databaseState.value = refreshed
                            startupFailure.value = null
                            databaseStatus.value = "Зашифрована база даних активна"
                        }
                    )
                }
                startupFailure.value?.let { report ->
                    AlertDialog(onDismissRequest = { startupFailure.value = null },
                        title = { Text("База даних недоступна") }, text = { Text(report.status) },
                        confirmButton = { TextButton(onClick = {
                            val clipboard = getSystemService(android.content.ClipboardManager::class.java)
                            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Код помилки БД",report.code))
                        }) { Text("Скопіювати код") } },
                        dismissButton = { TextButton(onClick = { startupFailure.value = null }) { Text("Зрозуміло") } })
                }
                storageWarning.value?.let { warning ->
                    AlertDialog(
                        onDismissRequest = { storageWarning.value = null },
                        title = { Text("Мало вільного місця") },
                        text = { Text(warning) },
                        confirmButton = {
                            TextButton(onClick = { storageWarning.value = null }) {
                                Text("Зрозуміло")
                            }
                        }
                    )
                }
            }
        }
    }
}
