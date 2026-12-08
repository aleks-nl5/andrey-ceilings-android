package com.andreyceilings.app.ui.settings

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.andreyceilings.app.BuildConfig
import com.andreyceilings.app.R
import com.andreyceilings.app.data.db.CeilingsDatabase
import com.andreyceilings.app.data.backup.BackupFileNames
import com.andreyceilings.shared.localization.localizedAndroidContext
import com.andreyceilings.shared.navigation.SettingsPage
import com.andreyceilings.shared.settings.*

/** Launchers stay registered even when a child route leaves composition. */
@Composable
internal fun androidSettingsPlatform(
    page: SettingsPage?,
    database: CeilingsDatabase?,
    databaseStatus: String,
    onDatabaseReplaced: (CeilingsDatabase?) -> Unit,
    auditStatus: com.andreyceilings.shared.db.DeferredAuditStatus? = null,
): SettingsPlatform {
    val strings = localizedAndroidContext()
    val context = LocalContext.current.applicationContext
    val operations: AndroidSettingsOperations = viewModel {
        AndroidSettingsOperations(context as Application)
    }
    val onReplaced by rememberUpdatedState(onDatabaseReplaced)
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree(), operations::folderResult)
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), operations::restoreFileResult)
    val portable = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(BackupFileNames.MIME), operations::portableResult,
    )
    val databaseDump = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"), operations::databaseDumpResult,
    )
    val log = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"), operations::performanceLogResult,
    )

    SideEffect { operations.showPage(page, database) }
    LaunchedEffect(operations.portableReady, page) {
        if (page == SettingsPage.BACKUP) operations.launchPortable { portable.launch(BackupFileNames.manual()) }
    }
    LaunchedEffect(operations.databaseDumpReady, page) {
        if (BuildConfig.DEBUG && page == SettingsPage.DIAGNOSTICS) operations.launchDatabaseDump {
            databaseDump.launch("andrey_ceilings_sqldelight_test.db")
        }
    }
    LaunchedEffect(operations.reopenCompleted) {
        if (operations.reopenCompleted) onReplaced(operations.takeReopenedDatabase())
    }

    val showVersion = page == SettingsPage.ABOUT || page == SettingsPage.ROOT
    val version = remember(context, showVersion) {
        if (!showVersion) return@remember null
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            @Suppress("DEPRECATION")
            val build = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()
            info.versionName?.let { AppVersion(it, build) }
        }.getOrNull()
    }
    val manualAuditRunning = operations.manualAuditRunning(database)
    return SettingsPlatform(
        backup = PortableBackupUi(
            busy = operations.portableBusy, status = operations.portableStatus?.text(strings),
            create = { password -> database?.let { operations.createPortable(it, password) } },
            phase = operations.portablePhase,
        ),
        automaticBackup = AutomaticBackupUi(
            periodic = operations.periodic,
            background = operations.background,
            period = BackupPeriod.valueOf(operations.schedule.name),
            folder = operations.folderLabel,
            passwordSaved = operations.passwordSaved,
            status = operations.automaticStatus?.text(strings),
            confirmingDisable = operations.confirmingDisable,
            busy = operations.automaticBusy,
            setPeriodic = operations::changeScheduledBackup,
            setBackground = operations::changeBackgroundBackup,
            setPeriod = operations::setPeriod,
            chooseFolder = { operations.chooseFolder { folder.launch(null) } },
            savePassword = operations::saveAutomaticPassword,
            dismissDisable = operations::dismissDisable,
            confirmDisable = operations::confirmDisable,
        ),
        restore = RestoreUi(
            busy = operations.restoreBusy,
            blocksNavigation = operations.blocksNavigation,
            phase = operations.restorePhase,
            status = operations.restoreStatus?.text(strings),
            confirming = operations.restoreConfirming,
            clearsPreV22Estimates = operations.clearsPreV22Estimates,
            chooseBackup = { action, password ->
                operations.chooseRestoreFile(action, password) {
                    backup.launch(arrayOf("application/octet-stream", "application/x-sqlite3", "application/vnd.sqlite3", "*/*"))
                }
            },
            dismissRestore = operations::dismissRestore,
            confirmRestore = { operations.confirmRestore(database) },
        ),
        database = DatabaseSettingsUi(
            available = database != null,
            status = databaseStatus,
            checkResult = operations.databaseCheckResult?.text(strings),
            busy = operations.databaseCheckBusy,
            copyStatus = {
                context.getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText(strings.getString(R.string.p8a_native_clipboard), databaseStatus))
            },
            inspect = { database?.let(operations::inspectDatabase) },
            checkpoint = { database?.let(operations::checkpoint) },
            auditStatus = auditStatus?.let { deferredAuditMessage(strings, it, manualAuditRunning) },
            runAudit = database?.takeIf { auditStatus != null && !manualAuditRunning }
                ?.let { db -> { operations.runDeferredAudit(db) } },
        ),
        diagnostics = DiagnosticsUi(
            exportStatus = operations.databaseDumpStatus?.text(strings),
            exportBusy = operations.databaseDumpBusy,
            exportDatabase = { if (BuildConfig.DEBUG) database?.let(operations::prepareDatabaseDump) },
            testExportAvailable = BuildConfig.DEBUG,
            performance = if (BuildConfig.DEBUG) PerformanceLogUi(
                enabled = operations.performanceEnabled,
                status = operations.performanceStatus?.text(strings),
                exportBusy = operations.performanceBusy,
                setEnabled = operations::changePerformanceLogging,
                export = { operations.launchPerformanceLog { log.launch("ceilings-perf.txt") } },
                clear = operations::clearPerformanceLog,
            ) else null,
        ),
        version = version,
    )
}
