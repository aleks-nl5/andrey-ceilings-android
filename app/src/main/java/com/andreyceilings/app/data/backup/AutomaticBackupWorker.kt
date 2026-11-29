package com.andreyceilings.app.data.backup

import android.content.Context
import androidx.documentfile.provider.DocumentFile
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.andreyceilings.app.data.db.CeilingsDatabase
import com.andreyceilings.app.data.security.PortableBackupManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Creates one password-protected portable backup in the folder selected by the user. */
class AutomaticBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        var password: CharArray? = null
        var backup: ByteArray? = null
        var partial: DocumentFile? = null
        try {
            if (!AutomaticBackupSettings.anyEnabled(applicationContext)) return@withContext Result.success()
            val folderUri = BackupPasswordStore.folder(applicationContext)
                ?: return@withContext Result.failure()
            password = BackupPasswordStore.readPassword(applicationContext)
                ?: return@withContext Result.failure()
            val folder = DocumentFile.fromTreeUri(applicationContext, folderUri)
                ?: return@withContext Result.failure()
            if (!folder.isDirectory || !folder.canWrite()) return@withContext Result.failure()

            val database = CeilingsDatabase.get(applicationContext)
            backup = PortableBackupManager.create(applicationContext, database, password)
            val finalName = BackupFileNames.automatic()
            check(folder.findFile(finalName) == null)
            partial = folder.createFile(BackupFileNames.MIME, BackupFileNames.partial())
                ?: return@withContext Result.retry()
            applicationContext.contentResolver.openOutputStream(partial.uri, "w").use { stream ->
                checkNotNull(stream) { "Не вдалося відкрити файл резервної копії." }
                stream.write(backup)
                stream.flush()
            }
            check(partial.renameTo(finalName)) { "Не вдалося завершити запис резервної копії." }
            check(partial.name == finalName)
            partial = null

            // Keep the five newest backups created by this worker. Other files are untouched.
            folder.listFiles()
                .filter { it.isFile && BackupFileNames.automaticStamp(it.name) != null }
                .sortedWith(compareByDescending<DocumentFile> { BackupFileNames.automaticStamp(it.name) }.thenByDescending { it.name })
                .drop(5)
                .forEach { it.delete() }
            Result.success()
        } catch (e: Exception) {
            partial?.delete()
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        } finally {
            password?.fill('\u0000')
            backup?.fill(0)
        }
    }
}
