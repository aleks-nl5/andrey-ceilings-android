package com.libellaro.app.data.backup

import com.libellaro.app.activation.AndroidActivationRuntime
import android.content.Context
import androidx.documentfile.provider.DocumentFile
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.libellaro.app.data.db.CeilingsDatabase
import com.libellaro.app.data.db.ProductionDatabaseGate
import com.libellaro.app.data.db.StartupDatabaseOpenPurpose
import com.libellaro.app.data.security.PortableBackupManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Creates one password-protected portable backup in the folder selected by the user. */
class AutomaticBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (!AndroidActivationRuntime.allowsEntry(applicationContext)) return@withContext Result.success()
        var password: CharArray? = null
        var backup: ByteArray? = null
        val generation = automaticBackupPublication.capture()
        val triggerGenerations = automaticBackupPublication.captureTriggers()
        try {
            val marker = inputData.getString(AutomaticBackupScheduler.TRIGGER_INPUT)
            val trigger = if (marker == null) {
                AutomaticBackupScheduler.resolveLegacyTrigger(applicationContext, id)
            } else AutomaticBackupTrigger.entries.firstOrNull { it.name == marker }
            if (trigger == null) return@withContext Result.success()
            val triggerGeneration = triggerGenerations.getValue(trigger)
            fun triggerAllowed() = automaticBackupPublication.isTriggerCurrent(trigger, triggerGeneration) &&
                AutomaticBackupSettings.triggerEnabled(applicationContext, trigger)
            if (!triggerAllowed()) return@withContext Result.success()
            val folderUri = BackupPasswordStore.folder(applicationContext)
                ?: return@withContext Result.failure()
            password = BackupPasswordStore.readPassword(applicationContext)
                ?: return@withContext Result.failure()
            val folder = DocumentFile.fromTreeUri(applicationContext, folderUri)
                ?: return@withContext Result.failure()
            if (!folder.isDirectory || !folder.canWrite()) return@withContext Result.failure()

            val database = CeilingsDatabase.getForNativeEffect(applicationContext, StartupDatabaseOpenPurpose.AUTOMATIC_BACKUP)
            fun eligible() = CeilingsDatabase.isCurrentSession(database) &&
                !database.objectsClientsStore.isReadSessionClosed() &&
                !database.deferredAudit.readStatusForAdmission().restricted &&
                !database.database.deferredAuditQueries.isFinanceBlocked().executeAsOne()
            database.objectsClientsStore.withBackgroundDatabaseLease {
                if (!triggerAllowed() || !eligible()) return@withBackgroundDatabaseLease Result.success()
                val bytes = PortableBackupManager.create(applicationContext, database, password)
                backup = bytes
                automaticBackupPublication.mutex.withLock {
                    fun stillCurrent() = AndroidActivationRuntime.allowsEntry(applicationContext) && automaticBackupPublication.canPublish(generation) {
                        triggerAllowed() &&
                            BackupPasswordStore.folder(applicationContext) == folderUri && eligible()
                    }

                    currentCoroutineContext().ensureActive()
                    if (!stillCurrent()) return@withLock Result.success()
                    val finalName = BackupFileNames.automatic()
                    check(folder.findFile(finalName) == null)
                    val partial = folder.createFile(BackupFileNames.MIME, BackupFileNames.partial())
                        ?: return@withLock Result.retry()
                    var published = false
                    try {
                        applicationContext.contentResolver.openOutputStream(partial.uri, "w").use { stream ->
                            checkNotNull(stream) { "Не вдалося відкрити файл резервної копії." }
                            stream.write(bytes)
                            stream.flush()
                        }
                        currentCoroutineContext().ensureActive()
                        ProductionDatabaseGate.backupPublication {
                            if (!stillCurrent()) return@backupPublication Result.success()
                            check(partial.renameTo(finalName)) { "Не вдалося завершити запис резервної копії." }
                            check(partial.name == finalName)
                            published = true

                            // Serialize both publishers and explicit disable cleanup, including partial cleanup.
                            val deleted = folder.listFiles()
                                .filter { it.isFile && BackupFileNames.automaticStamp(it.name) != null }
                                .sortedWith(compareByDescending<DocumentFile> { BackupFileNames.automaticStamp(it.name) }.thenByDescending { it.name })
                                .drop(5)
                                .map { it.delete() }
                            check(deleted.all { it })
                            Result.success()
                        }
                    } finally {
                        if (!published) partial.delete()
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        } finally {
            password?.fill('\u0000')
            backup?.fill(0)
        }
    }
}
