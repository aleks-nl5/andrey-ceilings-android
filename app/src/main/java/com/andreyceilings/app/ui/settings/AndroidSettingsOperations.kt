package com.andreyceilings.app.ui.settings

import com.andreyceilings.shared.localization.appLanguageContext
import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.*
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreyceilings.app.BuildConfig
import com.andreyceilings.app.R
import com.andreyceilings.app.data.PerformanceDiagnosticsLog
import com.andreyceilings.app.data.PerformanceDiagnosticsSettings
import com.andreyceilings.app.data.backup.AutomaticBackupScheduler
import com.andreyceilings.app.data.backup.AutomaticBackupSettings
import com.andreyceilings.app.data.backup.AutomaticBackupTrigger
import com.andreyceilings.app.data.backup.BackupPasswordStore
import com.andreyceilings.app.data.backup.BackupFileNames
import com.andreyceilings.app.data.backup.automaticBackupPublication
import com.andreyceilings.app.data.backup.BackupSchedule
import com.andreyceilings.app.data.db.CeilingsDatabase
import com.andreyceilings.app.data.db.DatabaseStartupDiagnostics
import com.andreyceilings.app.data.security.PortableBackupManager
import com.andreyceilings.app.data.security.InsufficientInternalStorage
import com.andreyceilings.app.data.security.PortableBackupEnvelope
import com.andreyceilings.shared.db.UnsupportedDatabaseVersion
import com.andreyceilings.app.data.security.PortableBackupPayload
import com.andreyceilings.app.data.security.SqlCipherRestoreManager
import com.andreyceilings.shared.navigation.SettingsPage
import com.andreyceilings.shared.settings.BackupPeriod
import com.andreyceilings.shared.settings.BackupPhase
import android.os.SystemClock
import com.andreyceilings.shared.settings.RestoreAction
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun internalStorageFailure(failure: Throwable): InsufficientInternalStorage? =
    generateSequence(failure) { it.cause }.take(12).filterIsInstance<InsufficientInternalStorage>().firstOrNull()

private fun internalStorageMessage(failure: Throwable): SettingsMessage? =
    internalStorageFailure(failure)?.let {
        SettingsMessage(R.string.p8a_native_internal_storage, it.availableMiB, it.requiredMiB)
    }

/** Holds only in-memory operation state so a configuration change can finish a SAF round trip. */
internal class AndroidSettingsOperations(private val context: Application) : ViewModel() {
    private var page: SettingsPage? = null
    private var pageVisit = 0
    private var database: CeilingsDatabase? = null

    var portableBusy by mutableStateOf(false)
        private set
    var portablePhase by mutableStateOf<BackupPhase?>(null)
        private set
    var portableStatus by mutableStateOf<SettingsMessage?>(null)
        private set
    var portableReady by mutableStateOf(false)
        private set
    private var pendingPortable: ByteArray? = null
    private var portablePickerVisit: Int? = null

    var restoreBusy by mutableStateOf(false)
        private set
    private var replacingDatabase by mutableStateOf(false)
    val blocksNavigation: Boolean get() = replacingDatabase || reopenCompleted
    var restorePhase by mutableStateOf<BackupPhase?>(null)
        private set
    var restoreStatus by mutableStateOf<SettingsMessage?>(null)
        private set
    private var restoreAction: RestoreAction? = null
    private var restorePickerVisit: Int? = null
    private var restoreValidationJob: Job? = null
    // Cancelled native validation may still be unwinding on IO. Serialize a new visit's
    // validation behind that cleanup without keeping the old visit's UI busy.
    private val restoreValidationMutex = Mutex()
    private var restorePassword: CharArray? = null
    private var pendingRestore by mutableStateOf<PortableBackupPayload.Contents?>(null)
    val restoreConfirming get() = pendingRestore != null
    val clearsPreV22Estimates get() = pendingRestore?.clearsPreV22Estimates == true
    var reopenedDatabase by mutableStateOf<CeilingsDatabase?>(null)
        private set
    var reopenCompleted by mutableStateOf(false)
        private set

    var periodic by mutableStateOf(false)
        private set
    var background by mutableStateOf(false)
        private set
    var schedule by mutableStateOf(BackupSchedule.DAILY)
        private set
    var folderLabel by mutableStateOf<String?>(null)
        private set
    var passwordSaved by mutableStateOf(false)
        private set
    var automaticStatus by mutableStateOf<SettingsMessage?>(null)
        private set
    var automaticBusy by mutableStateOf(false)
        private set
    var confirmingDisable by mutableStateOf(false)
        private set
    private var folderPickerOpen = false
    private var folderPickerVisit: Int? = null

    var databaseCheckResult by mutableStateOf<SettingsMessage?>(null)
        private set
    var databaseCheckBusy by mutableStateOf(false)
        private set
    private var lastWalCheckpoint: SettingsMessage? = null

    var databaseDumpBusy by mutableStateOf(false)
        private set
    var databaseDumpStatus by mutableStateOf<SettingsMessage?>(null)
        private set
    var databaseDumpReady by mutableStateOf(false)
        private set
    private var pendingDatabaseDump: File? = null
    private var databaseDumpPickerVisit: Int? = null

    var performanceEnabled by mutableStateOf(false)
        private set
    var performanceStatus by mutableStateOf<SettingsMessage?>(null)
        private set
    var performanceBusy by mutableStateOf(false)
        private set
    private var performancePickerVisit: Int? = null

    fun showPage(next: SettingsPage?, currentDatabase: CeilingsDatabase?) {
        if (database !== currentDatabase) {
            database = currentDatabase
            lastWalCheckpoint = null
            databaseCheckResult = null
        }
        if (page == next) return
        if (page == SettingsPage.BACKUP) {
            clearPortable()
            portableStatus = null
            automaticStatus = null
            confirmingDisable = false
        }
        if (page == SettingsPage.RESTORE) {
            clearRestorePassword()
            dismissRestore()
            restoreStatus = null
            // A read-only preflight belongs to this visit, not to the restore transaction.
            // Never interrupt an explicitly confirmed replacement or its recovery.
            if (!replacingDatabase && restoreValidationJob != null) {
                restoreValidationJob?.cancel()
                restoreValidationJob = null
                restoreBusy = false
                restorePhase = null
            }
        }
        if (page == SettingsPage.DATABASE) {
            lastWalCheckpoint = null
            databaseCheckResult = null
        }
        if (page == SettingsPage.DIAGNOSTICS) {
            clearDatabaseDump()
            databaseDumpStatus = null
            performanceStatus = null
        }
        page = next
        pageVisit++
        if (next == SettingsPage.DIAGNOSTICS && BuildConfig.DEBUG) {
            performanceEnabled = PerformanceDiagnosticsSettings.isEnabled(context)
        }
        if (next == SettingsPage.BACKUP) {
            periodic = AutomaticBackupSettings.periodicEnabled(context)
            background = AutomaticBackupSettings.backgroundEnabled(context)
            schedule = AutomaticBackupSettings.schedule(context)
            folderLabel = folderName(BackupPasswordStore.folder(context))
            passwordSaved = runCatching {
                BackupPasswordStore.readPassword(context)?.let { it.fill(Char.MIN_VALUE); true } ?: false
            }.getOrDefault(false)
        }
    }

    // A logical manual check spans many RUNNING/PENDING engine slices.
    // Keep ownership in the Activity ViewModel, not the current settings visit.
    private var manualAuditDatabase by mutableStateOf<CeilingsDatabase?>(null)
    fun manualAuditRunning(db: CeilingsDatabase?): Boolean = db != null && manualAuditDatabase === db

    fun runDeferredAudit(db: CeilingsDatabase) {
        if (manualAuditRunning(db)) return
        manualAuditDatabase = db
        viewModelScope.launch {
            try {
                com.andreyceilings.app.data.db.AndroidDeferredAudit.manual(context, db)
            } finally {
                if (manualAuditDatabase === db) manualAuditDatabase = null
            }
        }
    }

    fun createPortable(db: CeilingsDatabase, value: String) {
        if (page != SettingsPage.BACKUP || portableBusy || value.length < 10) return
        portableBusy = true
        portablePhase = BackupPhase.SNAPSHOT
        portableStatus = SettingsMessage(R.string.p8a_native_portable_work)
        val secret = value.toCharArray()
        val visit = pageVisit
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            var bytes: ByteArray? = null
            try {
                withContext(Dispatchers.IO) {
                    timedBackup("create", { phase -> publishPortablePhase(visit, phase) }) { phase ->
                        bytes = db.objectsClientsStore.withBackgroundDatabaseLease { PortableBackupManager.create(context, db, secret, phase) }
                    }
                }
                if (!isVisit(SettingsPage.BACKUP, visit)) return@launch
                pendingPortable = bytes
                bytes = null
                portableReady = true
                portablePhase = BackupPhase.CHOOSING_DESTINATION
                portableStatus = SettingsMessage(R.string.p8a_native_portable_ready)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (isVisit(SettingsPage.BACKUP, visit)) {
                    portableStatus = internalStorageMessage(failure)
                        ?: SettingsMessage(R.string.p8a_native_portable_create_error)
                }
            } finally {
                secret.fill(Char.MIN_VALUE)
                bytes?.fill(0)
                if (!portableReady) { portableBusy = false; portablePhase = null }
            }
        }
    }

    fun launchPortable(launch: () -> Unit) {
        if (!portableReady || page != SettingsPage.BACKUP) return
        portableReady = false
        portablePickerVisit = pageVisit
        runCatching(launch).onFailure {
            portablePickerVisit = null
            clearPortable()
            portableBusy = false
            portablePhase = null
            portableStatus = SettingsMessage(R.string.p8a_native_picker_output_error)
        }
    }

    fun portableResult(destination: Uri?) {
        val visit = portablePickerVisit ?: return
        portablePickerVisit = null
        val bytes = pendingPortable
        pendingPortable = null
        if (destination == null || bytes == null || !isVisit(SettingsPage.BACKUP, visit)) {
            bytes?.fill(0)
            portableBusy = false
            portablePhase = null
            if (isVisit(SettingsPage.BACKUP, visit)) portableStatus = SettingsMessage(R.string.p8a_native_portable_cancelled)
            return
        }
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                withContext(Dispatchers.IO) {
                    timedBackup("export", { phase -> publishPortablePhase(visit, phase) }) { phase ->
                        phase(BackupPhase.SAVING)
                        openOutput(destination) { it.write(bytes) }
                    }
                }
                if (isVisit(SettingsPage.BACKUP, visit)) portableStatus = SettingsMessage(R.string.p8a_native_portable_saved)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (isVisit(SettingsPage.BACKUP, visit)) portableStatus = SettingsMessage(R.string.p8a_native_portable_save_error)
            } finally {
                bytes.fill(0)
                portableBusy = false
                portablePhase = null
            }
        }
    }

    fun chooseRestoreFile(action: RestoreAction, password: String, launch: () -> Unit) {
        if (page != SettingsPage.RESTORE || restoreBusy || restoreConfirming || restorePickerVisit != null || password.isEmpty()) return
        restorePickerVisit = pageVisit
        restoreStatus = null
        restoreBusy = true
        restorePhase = BackupPhase.CHOOSING_SOURCE
        restoreAction = action
        restorePassword = password.toCharArray()
        runCatching(launch).onFailure {
            restorePickerVisit = null
            clearRestorePassword()
            restoreBusy = false
            restorePhase = null
            restoreStatus = SettingsMessage(R.string.p8a_native_restore_picker_error)
        }
    }

    fun restoreFileResult(uri: Uri?) {
        val visit = restorePickerVisit ?: return
        restorePickerVisit = null
        val password = restorePassword
        val action = restoreAction
        restorePassword = null
        restoreAction = null
        if (uri == null || password == null || action == null || !isVisit(SettingsPage.RESTORE, visit)) {
            password?.fill(Char.MIN_VALUE)
            restoreBusy = false
            restorePhase = null
            if (isVisit(SettingsPage.RESTORE, visit) && password != null && action != null) {
                restoreStatus = SettingsMessage(R.string.p8a_native_restore_cancelled)
            }
            return
        }
        restoreStatus = SettingsMessage(R.string.p8a_native_restore_verifying)
        restorePhase = BackupPhase.READING
        restoreValidationJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            var verified: PortableBackupPayload.Contents? = null
            try {
                restoreValidationMutex.withLock {
                    withContext(Dispatchers.IO) {
                        val ioContext = currentCoroutineContext()
                        timedBackup("validate", { phase -> publishRestoreValidationPhase(visit, phase) }) { phase ->
                            phase(BackupPhase.READING)
                            val envelope = readPortableEnvelope(uri) { ioContext.ensureActive() }
                            try {
                                check(envelope.isNotEmpty())
                                verified = PortableBackupManager.validate(context, envelope, password) {
                                    ioContext.ensureActive()
                                    phase(it)
                                }
                            } finally {
                                envelope.fill(0)
                            }
                        }
                    }
                }
                if (page == SettingsPage.RESTORE && pageVisit == visit) {
                    restoreStatus = SettingsMessage(R.string.p8a_native_restore_verified)
                    if (action == RestoreAction.RESTORE) {
                        pendingRestore = verified
                        verified = null
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (page == SettingsPage.RESTORE && pageVisit == visit) {
                    val version = generateSequence<Throwable>(failure) { it.cause }.take(12)
                        .filterIsInstance<UnsupportedDatabaseVersion>().firstOrNull()
                    restoreStatus = internalStorageMessage(failure)
                        ?: if (version == null) SettingsMessage(R.string.p8a_native_restore_invalid)
                        else SettingsMessage(R.string.p8a_native_restore_schema, version.found, version.minimum, version.maximum)
                }
            } finally {
                password.fill(Char.MIN_VALUE)
                verified?.wipe()
                if (isVisit(SettingsPage.RESTORE, visit)) {
                    restoreValidationJob = null
                    restoreBusy = false
                    restorePhase = null
                }
            }
        }
    }

    fun dismissRestore() {
        pendingRestore?.wipe()
        pendingRestore = null
    }

    fun confirmRestore(currentDatabase: CeilingsDatabase?) {
        if (replacingDatabase) return
        val contents = pendingRestore ?: return
        pendingRestore = null
        replacingDatabase = true
        restoreBusy = true
        restorePhase = BackupPhase.PREPARING_RESTORE
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                restoreStatus = SettingsMessage(R.string.p8a_native_restore_running)
                val restored = try {
                    withContext(Dispatchers.IO) {
                        timedBackup("restore", { phase -> viewModelScope.launch { if (replacingDatabase) restorePhase = phase } }) { phase ->
                            if (currentDatabase == null) SqlCipherRestoreManager.restoreUnavailableWithProgress(context, contents, confirmed = true, onPhase = phase)
                            else currentDatabase.objectsClientsStore.withBackgroundDatabaseLease {
                                SqlCipherRestoreManager.restoreConfirmed(context, currentDatabase, contents, phase)
                            }
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    reopenedDatabase = withContext(Dispatchers.IO) {
                        try { CeilingsDatabase.get(context) }
                        catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) { null }
                    }
                    // Null is a real result, not "no result yet": drop the closed handle.
                    reopenCompleted = true
                    val diagnostic = DatabaseStartupDiagnostics.report(failure)
                    restoreStatus = internalStorageMessage(failure)
                        ?: SettingsMessage(R.string.p8a_native_restore_failed, diagnostic.code)
                    return@launch
                }
                reopenedDatabase = restored
                reopenCompleted = true
                restoreStatus = SettingsMessage(R.string.p8a_native_restore_ok)
                restoreStatus = withContext(Dispatchers.IO) {
                    runCatching {
                        SettingsMessage.join(
                            listOf(
                                SettingsMessage(R.string.p8a_native_restore_ok),
                                SettingsMessage(
                                    R.string.p8a_native_counts, restored.clients().count(), restored.projects().count(),
                                    restored.measurements().count(), restored.activeEstimateCount(), restored.priceItems().count(),
                                ),
                            ),
                            "\n",
                        )
                    }.getOrElse { SettingsMessage(R.string.p8a_native_restore_counts_error) }
                }
            } finally {
                contents.wipe()
                restoreBusy = false
                restorePhase = null
                replacingDatabase = false
            }
        }
    }

    fun takeReopenedDatabase(): CeilingsDatabase? = reopenedDatabase.also {
        reopenedDatabase = null
        reopenCompleted = false
    }

    fun chooseFolder(launch: () -> Unit) {
        if (page != SettingsPage.BACKUP || folderPickerOpen || automaticBusy) return
        folderPickerOpen = true
        folderPickerVisit = pageVisit
        runCatching(launch).onFailure {
            folderPickerOpen = false
            folderPickerVisit = null
            automaticStatus = SettingsMessage(R.string.p8a_native_folder_picker_error)
        }
    }

    fun folderResult(uri: Uri?) {
        val visit = folderPickerVisit ?: return
        folderPickerVisit = null
        folderPickerOpen = false
        if (!isVisit(SettingsPage.BACKUP, visit) || automaticBusy) return
        if (uri == null) {
            automaticStatus = SettingsMessage(R.string.p8a_native_folder_cancelled)
            return
        }
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            BackupPasswordStore.setFolder(context, uri)
            automaticBackupPublication.invalidate()
            folderLabel = folderName(uri)
            automaticStatus = SettingsMessage(R.string.p8a_native_folder_saved)
        }.onFailure { automaticStatus = SettingsMessage(R.string.p8a_native_folder_error) }
    }

    fun saveAutomaticPassword(value: String) {
        if (automaticBusy || page != SettingsPage.BACKUP) return
        val secret = value.toCharArray()
        try {
            BackupPasswordStore.savePassword(context, secret)
            automaticBackupPublication.invalidate()
            passwordSaved = true
            automaticStatus = SettingsMessage(R.string.p8a_native_password_saved)
        } catch (_: Exception) {
            automaticStatus = SettingsMessage(R.string.p8a_native_password_error)
        } finally {
            secret.fill(Char.MIN_VALUE)
        }
    }

    fun changeScheduledBackup(enabled: Boolean) {
        if (automaticBusy || page != SettingsPage.BACKUP) return
        if (enabled) {
            enableAutomatic {
                AutomaticBackupSettings.setPeriodicEnabled(context, true)
                try {
                    AutomaticBackupScheduler.enable(context, schedule)
                } catch (failure: Exception) {
                    AutomaticBackupSettings.setPeriodicEnabled(context, false)
                    throw failure
                }
                periodic = true
            }
        } else if (!AutomaticBackupSettings.backgroundEnabled(context)) {
            confirmingDisable = true
        } else {
            disableSingleBackupMode(AutomaticBackupTrigger.PERIODIC)
        }
    }

    fun changeBackgroundBackup(enabled: Boolean) {
        if (automaticBusy || page != SettingsPage.BACKUP) return
        if (enabled) {
            enableAutomatic {
                AutomaticBackupSettings.setBackgroundEnabled(context, true)
                background = true
            }
        } else if (!AutomaticBackupSettings.periodicEnabled(context)) {
            confirmingDisable = true
        } else {
            disableSingleBackupMode(AutomaticBackupTrigger.BACKGROUND)
        }
    }

    private fun disableSingleBackupMode(trigger: AutomaticBackupTrigger) {
        val visit = pageVisit
        automaticBusy = true
        automaticStatus = SettingsMessage(R.string.p8a_native_disable_mode_running)
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                withContext(NonCancellable + Dispatchers.IO) {
                    val cancellation = automaticBackupPublication.serializeTriggerDisable(trigger) {
                        // MainActivity.onStop also enqueues on Main. Keep the preference
                        // change and cancellation submission in the same main-thread turn.
                        withContext(Dispatchers.Main.immediate) {
                            when (trigger) {
                                AutomaticBackupTrigger.PERIODIC -> {
                                    AutomaticBackupSettings.setPeriodicEnabled(context, false)
                                    AutomaticBackupScheduler.disablePeriodic(context)
                                }
                                AutomaticBackupTrigger.BACKGROUND -> {
                                    AutomaticBackupSettings.setBackgroundEnabled(context, false)
                                    AutomaticBackupScheduler.disableBackground(context)
                                }
                            }
                        }
                    }
                    // Do not allow re-enable until WorkManager commits cancellation.
                    // Never wait on Main or hold the publication mutex for this future.
                    cancellation.result.get()
                }
                if (isVisit(SettingsPage.BACKUP, visit)) automaticStatus = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (isVisit(SettingsPage.BACKUP, visit)) {
                    automaticStatus = SettingsMessage(R.string.p8a_native_disable_mode_error)
                }
            } finally {
                periodic = AutomaticBackupSettings.periodicEnabled(context)
                background = AutomaticBackupSettings.backgroundEnabled(context)
                automaticBusy = false
            }
        }
    }

    private fun enableAutomatic(enable: () -> Unit) {
        try {
            if (BackupPasswordStore.folder(context) == null) {
                automaticStatus = SettingsMessage(R.string.p8a_native_requires_folder)
                return
            }
            val saved = BackupPasswordStore.readPassword(context)
            if (saved == null) {
                automaticStatus = SettingsMessage(R.string.p8a_native_requires_password)
                return
            }
            saved.fill(Char.MIN_VALUE)
            enable()
            automaticStatus = null
        } catch (_: Exception) {
            automaticStatus = SettingsMessage(R.string.p8a_native_automatic_error)
        }
    }

    fun setPeriod(period: BackupPeriod) {
        if (automaticBusy || page != SettingsPage.BACKUP) return
        schedule = BackupSchedule.valueOf(period.name)
        AutomaticBackupSettings.setSchedule(context, schedule)
        if (AutomaticBackupSettings.periodicEnabled(context)) AutomaticBackupScheduler.enable(context, schedule)
    }

    fun dismissDisable() {
        confirmingDisable = false
    }

    fun confirmDisable() {
        if (!confirmingDisable || automaticBusy || page != SettingsPage.BACKUP) return
        val visit = pageVisit
        val uri = BackupPasswordStore.folder(context)
        confirmingDisable = false
        automaticBusy = true
        // Stop new work immediately; an old worker may still be unwinding native IO.
        AutomaticBackupSettings.disableBoth(context)
        automaticBackupPublication.invalidate()
        periodic = false
        background = false
        automaticStatus = SettingsMessage(R.string.p8a_native_disable_running)
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                withContext(NonCancellable + Dispatchers.IO) {
                    AutomaticBackupScheduler.disableAll(context)
                    automaticBackupPublication.mutex.withLock {
                        uri?.let {
                            val folder = checkNotNull(DocumentFile.fromTreeUri(context, it))
                            val deleted = folder.listFiles()
                                .filter { file -> file.isFile && BackupFileNames.automaticStamp(file.name) != null }
                                .map { file -> file.delete() }
                            check(deleted.all { it })
                        }
                    }
                }
                if (isVisit(SettingsPage.BACKUP, visit)) automaticStatus = SettingsMessage(R.string.p8a_native_automatic_disabled)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (isVisit(SettingsPage.BACKUP, visit)) automaticStatus = SettingsMessage(R.string.p8a_native_disable_error)
            } finally {
                automaticBusy = false
            }
        }
    }

    private fun isVisit(expected: SettingsPage, visit: Int): Boolean =
        page == expected && pageVisit == visit

    // Publish worker phases on the UI owner and never revive a departed visit.
    private fun publishPortablePhase(visit: Int, phase: BackupPhase) {
        viewModelScope.launch {
            if (portableBusy && isVisit(SettingsPage.BACKUP, visit)) portablePhase = phase
        }
    }

    private fun publishRestoreValidationPhase(visit: Int, phase: BackupPhase) {
        viewModelScope.launch {
            if (restoreBusy && !replacingDatabase && isVisit(SettingsPage.RESTORE, visit)) restorePhase = phase
        }
    }

    // Only technical phase names and elapsed milliseconds; never paths, keys,
    // passwords or business data. Diagnostics remain opt-in DEBUG-only.
    private suspend fun <T> timedBackup(operation: String, publish: (BackupPhase) -> Unit,
        work: suspend ((BackupPhase) -> Unit) -> T): T {
        var current: BackupPhase? = null
        var started = SystemClock.elapsedRealtime()
        fun record() {
            val phase = current ?: return
            val elapsed = SystemClock.elapsedRealtime() - started
            runCatching { PerformanceDiagnosticsLog.record(context, "backup operation=$operation phase=${phase.name} ms=$elapsed") }
        }
        try {
            return work { phase ->
                record()
                current = phase
                started = SystemClock.elapsedRealtime()
                publish(phase)
            }
        } finally {
            record()
        }
    }

    private fun clearPortable() {
        pendingPortable?.fill(0)
        pendingPortable = null
        if (portableReady) { portableBusy = false; portablePhase = null }
        portableReady = false
    }

    private fun clearRestorePassword() {
        restorePassword?.fill(Char.MIN_VALUE)
        restorePassword = null
        restoreAction = null
    }

    private fun PortableBackupPayload.Contents.wipe() {
        database.fill(0)
        passphrase.fill(0)
    }

    private fun folderName(uri: Uri?): String? = uri?.let { it.lastPathSegment ?: it.toString() }

    private fun readPortableEnvelope(uri: Uri, checkActive: () -> Unit): ByteArray {
        val descriptor = context.contentResolver.openAssetFileDescriptor(uri, "r")
            ?: error(context.appLanguageContext().getString(R.string.p8a_native_read_error))
        descriptor.use { asset ->
            val length = asset.length
            val statSize = asset.parcelFileDescriptor.statSize
            // A pipe/provider can advertise a length without a real backing file.
            // Spool those streams before trusting their size for heap allocation.
            val backedLength = length >= 0L && statSize >= 0L &&
                asset.startOffset >= 0L && length <= statSize - asset.startOffset
            asset.createInputStream().use { input ->
                return if (backedLength) PortableBackupEnvelope.readEnvelope(input, length, checkActive)
                    else PortableBackupEnvelope.readUnknownLengthEnvelope(input, context.cacheDir, checkActive)
            }
        }
    }

    private fun openOutput(uri: Uri, write: (java.io.OutputStream) -> Unit) {
        context.contentResolver.openOutputStream(uri, "w")?.use(write)
            ?: error(context.appLanguageContext().getString(R.string.p8a_native_write_error))
    }

    override fun onCleared() {
        clearPortable()
        clearRestorePassword()
        dismissRestore()
        clearDatabaseDump()
    }

    fun inspectDatabase(db: CeilingsDatabase) {
        val previousCheckpoint = lastWalCheckpoint
        checkDatabase(db, R.string.p8a_native_db_check_error, { inspectDatabase(db, previousCheckpoint) }) {
            databaseCheckResult = it
        }
    }

    fun checkpoint(db: CeilingsDatabase) {
        checkDatabase(db, R.string.p8a_native_checkpoint_error, { db.checkpoint(CeilingsDatabase.WalMode.PASSIVE) }) { status ->
            val args = arrayOf(status.busy, status.frames, status.checkpointed)
            lastWalCheckpoint = SettingsMessage(R.string.p8a_native_checkpoint_short, *args)
            databaseCheckResult = SettingsMessage(R.string.p8a_native_checkpoint, *args)
        }
    }

    private fun <T> checkDatabase(
        db: CeilingsDatabase,
        errorMessage: Int,
        operation: suspend () -> T,
        onResult: (T) -> Unit,
    ) {
        if (databaseCheckBusy || page != SettingsPage.DATABASE) return
        val visit = pageVisit
        databaseCheckBusy = true
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { operation() }
                if (database === db && page == SettingsPage.DATABASE && pageVisit == visit) onResult(result)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (database === db && page == SettingsPage.DATABASE && pageVisit == visit) {
                    databaseCheckResult = SettingsMessage(errorMessage)
                }
            } finally {
                databaseCheckBusy = false
            }
        }
    }

    fun prepareDatabaseDump(db: CeilingsDatabase) {
        if (!BuildConfig.DEBUG || databaseDumpBusy || page != SettingsPage.DIAGNOSTICS) return
        databaseDumpBusy = true
        val visit = pageVisit
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            var snapshot: File? = null
            try {
                withContext(Dispatchers.IO) { snapshot = createDatabaseDump(context, db) }
                if (database !== db || !isDiagnosticsVisit(visit)) return@launch
                pendingDatabaseDump = snapshot
                snapshot = null
                databaseDumpReady = true
                databaseDumpStatus = SettingsMessage(R.string.p8a_native_dump_ready)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (database === db && isDiagnosticsVisit(visit)) {
                    databaseDumpStatus = internalStorageMessage(failure)
                        ?: SettingsMessage(R.string.p8a_native_dump_prepare_error)
                }
            } finally {
                snapshot?.delete()
                if (!databaseDumpReady) databaseDumpBusy = false
            }
        }
    }

    fun launchDatabaseDump(launch: () -> Unit) {
        if (!BuildConfig.DEBUG || !databaseDumpReady || page != SettingsPage.DIAGNOSTICS) return
        databaseDumpReady = false
        databaseDumpPickerVisit = pageVisit
        runCatching(launch).onFailure {
            databaseDumpPickerVisit = null
            clearDatabaseDump()
            databaseDumpBusy = false
            databaseDumpStatus = SettingsMessage(R.string.p8a_native_picker_output_error)
        }
    }

    fun databaseDumpResult(destination: Uri?) {
        val visit = databaseDumpPickerVisit ?: return
        databaseDumpPickerVisit = null
        val source = pendingDatabaseDump
        pendingDatabaseDump = null
        if (destination == null || source == null || !isDiagnosticsVisit(visit)) {
            source?.delete()
            databaseDumpBusy = false
            if (isDiagnosticsVisit(visit)) {
                databaseDumpStatus = if (source == null) SettingsMessage(R.string.p8a_native_dump_cancelled)
                    else SettingsMessage(R.string.p8a_native_dump_verified_cancelled)
            }
            return
        }
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                withContext(Dispatchers.IO) {
                    openOutput(destination) { output -> source.inputStream().use { it.copyTo(output) } }
                }
                if (isDiagnosticsVisit(visit)) databaseDumpStatus = SettingsMessage(R.string.p8a_native_dump_saved)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (isDiagnosticsVisit(visit)) databaseDumpStatus = SettingsMessage(R.string.p8a_native_dump_error)
            } finally {
                source.delete()
                databaseDumpBusy = false
            }
        }
    }

    private fun isDiagnosticsVisit(visit: Int): Boolean =
        page == SettingsPage.DIAGNOSTICS && pageVisit == visit

    private fun clearDatabaseDump() {
        pendingDatabaseDump?.delete()
        pendingDatabaseDump = null
        if (databaseDumpReady) databaseDumpBusy = false
        databaseDumpReady = false
    }

    fun changePerformanceLogging(enabled: Boolean) {
        if (!BuildConfig.DEBUG) return
        PerformanceDiagnosticsSettings.setEnabled(context, enabled)
        performanceEnabled = enabled
    }

    fun clearPerformanceLog() {
        if (!BuildConfig.DEBUG) return
        performanceStatus = if (PerformanceDiagnosticsLog.clear(context)) SettingsMessage(R.string.p8a_native_perf_cleared)
            else SettingsMessage(R.string.p8a_native_perf_clear_error)
    }

    fun launchPerformanceLog(launch: () -> Unit) {
        if (!BuildConfig.DEBUG || performanceBusy || page != SettingsPage.DIAGNOSTICS) return
        performanceBusy = true
        performancePickerVisit = pageVisit
        runCatching(launch).onFailure {
            performancePickerVisit = null
            performanceBusy = false
            performanceStatus = SettingsMessage(R.string.p8a_native_picker_output_error)
        }
    }

    fun performanceLogResult(destination: Uri?) {
        if (!BuildConfig.DEBUG) return
        val visit = performancePickerVisit ?: return
        performancePickerVisit = null
        if (destination == null || !isDiagnosticsVisit(visit)) {
            if (isDiagnosticsVisit(visit)) performanceStatus = SettingsMessage(R.string.p8a_native_perf_cancelled)
            performanceBusy = false
            return
        }
        viewModelScope.launch {
            try {
                val status = withContext(Dispatchers.IO) {
                    val bytes = PerformanceDiagnosticsLog.readForExport(context)
                    try {
                        if (bytes.isEmpty()) SettingsMessage(R.string.p8a_native_perf_empty)
                        else {
                            openOutput(destination) { it.write(bytes) }
                            SettingsMessage(R.string.p8a_native_perf_saved)
                        }
                    } finally {
                        bytes.fill(0)
                    }
                }
                if (isDiagnosticsVisit(visit)) performanceStatus = status
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (isDiagnosticsVisit(visit)) performanceStatus = SettingsMessage(R.string.p8a_native_perf_error)
            } finally {
                performanceBusy = false
            }
        }
    }
}
