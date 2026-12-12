package com.libellaro.app.data.security

import android.content.Context
import com.libellaro.app.activation.AndroidActivationRuntime
import com.libellaro.app.data.db.CeilingsDatabase
import com.libellaro.app.data.db.DatabaseFilenameTransition
import com.libellaro.shared.db.rotateRestoredAuditEpoch
import com.libellaro.shared.settings.BackupPhase
import java.io.File
import java.io.FileOutputStream

/**
 * Staged SQLCipher restore with a durable encrypted rollback snapshot.
 * Keeps prior passphrase only as a Keystore-wrapped recovery marker.
 *
 * The live DB and its WAL/SHM are removed ONLY after closing the sole driver.
 * An interrupted restore is rolled back before any subsequent DB open.
 */
internal object SqlCipherRestoreManager {
    private const val ROLLBACK_NAME = ".ceilings_restore_rollback.db"
    @Volatile internal var installing = false
        private set

    private fun rollbackFile(context: Context) =
        File(context.getDatabasePath(CeilingsDatabase.DATABASE_NAME).parentFile, ROLLBACK_NAME)

    /** Inspect before recovery removes the marker, so this open cannot become routine. */
    fun hasPendingRecovery(context: Context): Boolean =
        DatabaseKeyManager.hasPendingRestore(context) || rollbackFile(context).exists()

    /** Fail closed rather than create an empty DB if crash recovery fails. */
    @Synchronized
    fun recoverIfNeeded(context: Context) {
        val app = context.applicationContext
        DatabaseKeyManager.pendingRawBundle(app)?.let { name ->
            check(!CeilingsDatabase.hasOpenSession()) { "Закрийте сесію перед відкатом початкових файлів." }
            // The original could not be opened, so recovery restores verified BYTE images,
            // including WAL/SHM, without attempting a migration or decrypting its old key.
            RawDatabaseRecovery.restore(RawDatabaseRecovery.root(app),name,
                app.getDatabasePath(DatabaseFilenameTransition.activeName(app)),DatabaseKeyManager.pendingWrappedForRecovery(app),
                DatabaseKeyManager.pendingRawManifestHash(app))
            DatabaseKeyManager.rollbackPendingRestoreKey(app)
            return
        }
        val rollback = rollbackFile(app)
        val priorKey = DatabaseKeyManager.pendingRestoreOriginalPassphrase(app)
        if (priorKey == null) {
            // A crash before the durable marker cannot have changed the live DB.
            if (rollback.exists()) rollback.delete()
            return
        }
        try {
            check(rollback.isFile) {
                "Немає резервного стану для перерваного імпорту."
            }
            PortableBackupManager.verifyEncryptedSnapshot(app, rollback, priorKey)
            val live = app.getDatabasePath(DatabaseFilenameTransition.activeName(app))
            val staged = File.createTempFile("restore_recovery_", ".db", live.parentFile)
            try {
                copyAndSync(rollback, staged)
                // Only called before an initial DB open, or after closeAndReset.
                removeClosedDatabaseFiles(live)
                check(staged.renameTo(live)) {
                    "Не вдалося повернути початкову базу після збою."
                }
                DatabaseKeyManager.rollbackPendingRestoreKey(app)
                rollback.delete()
            } finally {
                staged.delete()
            }
        } finally {
            priorKey.fill(0)
        }
    }

    /** Fault points are opt-in and supplied only by instrumentation tests. */
    internal enum class RestoreCheckpoint {
        // Deterministic mid-stream I/O failures before any live DB mutation.
        DURING_INCOMING_FILE_WRITE,
        DURING_ROLLBACK_DRAFT_COPY,
        AFTER_MARKER,
        AFTER_OLD_FILES_REMOVED,
        AFTER_IMPORTED_FILE_INSTALLED,
        AFTER_KEY_REPLACED
    }

    fun restore(
        context: Context,
        contents: PortableBackupPayload.Contents,
        onCheckpoint: ((RestoreCheckpoint) -> Unit)? = null
    ): CeilingsDatabase = restoreWithProgress(context, contents, {}, onCheckpoint)

    fun restoreWithProgress(context: Context, contents: PortableBackupPayload.Contents,
        onPhase: (BackupPhase) -> Unit,
        onCheckpoint: ((RestoreCheckpoint) -> Unit)? = null): CeilingsDatabase =
        CeilingsDatabase.withExclusiveRestoreLock {
            synchronized(this) {
                restoreLocked(context.applicationContext, contents, onCheckpoint, onPhase = onPhase)
            }
        }

    /** Called only after the existing backup verification and explicit restore confirmation. */
    internal fun restoreConfirmed(context: Context, session: CeilingsDatabase, contents: PortableBackupPayload.Contents,
        onPhase: (BackupPhase) -> Unit): CeilingsDatabase = CeilingsDatabase.withExclusiveRestoreLock {
        check(CeilingsDatabase.isCurrentSession(session)) { "Restore session changed" }
        val status = session.deferredAudit.readStatusForAdmission()
        if (requiresRawRestore(status)) {
            // Validate the incoming image before retiring even a restricted live session.
            // Explicit confirmation and byte-exact rollback remain mandatory.
            synchronized(this) {
                restoreLocked(context.applicationContext, contents, null, rawRecovery = true,
                    onPhase = onPhase, restrictedSession = session)
            }
        } else restoreWithProgress(context, contents, onPhase)
    }

    /** Explicit UI confirmation is required; there must be no live session/driver. */
    fun restoreUnavailable(context: Context, contents: PortableBackupPayload.Contents, confirmed: Boolean,
        onCheckpoint: ((RestoreCheckpoint) -> Unit)? = null): CeilingsDatabase =
        restoreUnavailableWithProgress(context, contents, confirmed, {}, onCheckpoint)

    fun restoreUnavailableWithProgress(context: Context, contents: PortableBackupPayload.Contents, confirmed: Boolean,
        onPhase: (BackupPhase) -> Unit,
        onCheckpoint: ((RestoreCheckpoint) -> Unit)? = null): CeilingsDatabase {
        check(confirmed) { "Підтвердіть відновлення недоступної бази." }
        return CeilingsDatabase.withExclusiveRestoreLock {
            synchronized(this) {
                check(!CeilingsDatabase.hasOpenSession()) { "База вже відкрита. Повторіть звичайний імпорт." }
                restoreLocked(context.applicationContext,contents,onCheckpoint,rawRecovery=true, onPhase = onPhase)
            }
        }
    }

    /**
     * Instrumentation-only I/O seam: direct the incoming staging stream at
     * Android's /dev/full to produce a real kernel ENOSPC after the StatFs
     * preflight. Do not expose this route through the application UI.
     * Production restore always writes to its actual staging File.
     */
    internal fun restoreWithStageOutputForTesting(
        context: Context,
        contents: PortableBackupPayload.Contents,
        stageOutput: (File) -> FileOutputStream
    ): CeilingsDatabase =
        CeilingsDatabase.withExclusiveRestoreLock {
            synchronized(this) {
                restoreLocked(context.applicationContext, contents, null, stageOutput)
            }
        }

    private fun restoreLocked(
        context: Context,
        contents: PortableBackupPayload.Contents,
        onCheckpoint: ((RestoreCheckpoint) -> Unit)?,
        stageOutput: (File) -> FileOutputStream = { FileOutputStream(it) },
        rawRecovery: Boolean = false,
        onPhase: (BackupPhase) -> Unit = {},
        restrictedSession: CeilingsDatabase? = null,
    ): CeilingsDatabase {
        // Also covers the explicit unavailable/raw-recovery entry, which can
        // otherwise mutate files before opening the normal admitted database.
        AndroidActivationRuntime.requireEntry(context)
        com.libellaro.app.data.backup.automaticBackupPublication.invalidate()
        onPhase(BackupPhase.PREPARING_RESTORE)
        recoverIfNeeded(context)
        // Normal restore has a verified session; resolve its actual path only after startup migration.
        // Explicit unavailable recovery can target the old basename until the next successful cold open.
        val live = if (rawRecovery) context.getDatabasePath(DatabaseFilenameTransition.activeName(context))
            else File(CeilingsDatabase.get(context).path)
        DatabaseFilenameTransition.pinRestoreTarget(context, live.name)
        val parent = checkNotNull(live.parentFile)
        check(parent.isDirectory || parent.mkdirs()) { "Каталог бази даних недоступний." }
        // Do not create an incoming stage or a durable restore marker unless
        // internal storage can hold all transient encrypted copies.
        StorageSpaceGuard.requireForRestore(context, contents.database.size.toLong(), live)
        val rollback = rollbackFile(context)
        var incoming: File? = null
        var originalSnapshot: File? = null
        var rollbackDraft: File? = null
        var pending = false
        try {
            // Validate new file and key BEFORE closing any production DB handle.
            val stage = File.createTempFile("restore_incoming_", ".db", parent)
            incoming = stage
            stageOutput(stage).use { out ->
                // Test hook fires after some bytes are written, before the
                // full encrypted incoming image is durable. An IOException
                // here simulates ENOSPC; the partial stage is removed below.
                val firstChunk = minOf(contents.database.size, 8 * 1024)
                out.write(contents.database, 0, firstChunk)
                onCheckpoint?.invoke(RestoreCheckpoint.DURING_INCOMING_FILE_WRITE)
                out.write(contents.database, firstChunk, contents.database.size - firstChunk)
                out.fd.sync()
            }
            onPhase(BackupPhase.VERIFYING)
            PortableBackupManager.verifyEncryptedSnapshot(context, stage, contents.passphrase)

            // Revalidate after slow staging, before the durable restore marker.
            // Once marked, the existing rollback must remain available even if
            // activation is lost; never gate the catch-path recovery itself.
            AndroidActivationRuntime.requireEntry(context)
            onPhase(BackupPhase.ROLLBACK)
            com.libellaro.app.calendar.CalendarReminderRuntime.pauseForRestore(context)
            if(rawRecovery) {
                restrictedSession?.let {
                    check(CeilingsDatabase.isCurrentSession(it)) { "Restore session changed" }
                    CeilingsDatabase.closeAndReset()
                }
                check(!CeilingsDatabase.hasOpenSession())
                val bundle=RawDatabaseRecovery.capture(RawDatabaseRecovery.root(context),live,
                    DatabaseKeyManager.currentWrappedForRecovery(context)) {
                    onCheckpoint?.invoke(RestoreCheckpoint.DURING_ROLLBACK_DRAFT_COPY)
                }
                DatabaseKeyManager.beginPendingRestore(context,bundle.name,RawDatabaseRecovery.manifestHash(bundle))
            } else {
                val current = CeilingsDatabase.get(context)
                val snapshot = PortableBackupManager.createVerifiedSnapshot(context, current)
                originalSnapshot = snapshot
                check(!rollback.exists()) { "Залишився невиконаний резервний відкат." }
                val draft = File.createTempFile("restore_prepared_", ".db", parent)
                rollbackDraft = draft
                copyAndSync(snapshot, draft) {
                    onCheckpoint?.invoke(RestoreCheckpoint.DURING_ROLLBACK_DRAFT_COPY)
                }
                check(draft.renameTo(rollback)) { "Не вдалося зберегти резерв для відкату." }
                rollbackDraft = null
                DatabaseKeyManager.beginPendingRestore(context)
            }
            pending = true
            onPhase(BackupPhase.INSTALLING)
            onCheckpoint?.invoke(RestoreCheckpoint.AFTER_MARKER)
            CeilingsDatabase.closeAndReset()
            // The rollback snapshot already includes every committed WAL frame.
            // After closure, old sidecars must not accompany the imported DB.
            removeClosedDatabaseFiles(live)
            onCheckpoint?.invoke(RestoreCheckpoint.AFTER_OLD_FILES_REMOVED)
            check(stage.renameTo(live)) { "Не вдалося встановити імпортовану БД." }
            incoming = null
            onCheckpoint?.invoke(RestoreCheckpoint.AFTER_IMPORTED_FILE_INSTALLED)
            DatabaseKeyManager.replacePassphrase(context, contents.passphrase)
            onCheckpoint?.invoke(RestoreCheckpoint.AFTER_KEY_REPLACED)
            installing = true
            onPhase(BackupPhase.REOPENING)
            val restored = CeilingsDatabase.get(context)
            check(restored.checkIntegrity()) { "Імпортована БД не пройшла integrity_check." }
            onPhase(BackupPhase.FINALIZING)
            rotateRestoredAuditEpoch(restored.driver)
            // Make the replacement epoch durable before clearing the rollback marker.
            val checkpoint = restored.checkpoint(CeilingsDatabase.WalMode.FULL)
            check(checkpoint.complete && checkpoint.frames >= 0) { "Restored audit epoch checkpoint failed" }
            DatabaseKeyManager.finishPendingRestore(context)
            pending = false
            if(!rawRecovery) rollback.delete()
            return restored
        } catch (failure: Throwable) {
            if (pending) {
                try {
                    onPhase(BackupPhase.RECOVERING)
                    CeilingsDatabase.closeAndReset()
                    recoverIfNeeded(context)
                    pending = false
                } catch (recoverError: Throwable) {
                    // Leave rollback + key marker intact for next cold start.
                    failure.addSuppressed(recoverError)
                }
            }
            throw failure
        } finally {
            installing = false
            incoming?.delete()
            originalSnapshot?.delete()
            rollbackDraft?.delete()
        }
    }

    private fun copyAndSync(
        source: File,
        destination: File,
        afterFirstChunk: (() -> Unit)? = null
    ) {
        source.inputStream().use { input ->
            FileOutputStream(destination).use { output ->
                if (afterFirstChunk != null) {
                    // Only the testable restore-draft path uses this hook.
                    // A partial rollback draft is never published as the
                    // durable recovery file, nor does it change the live DB.
                    val chunk = ByteArray(DEFAULT_BUFFER_SIZE)
                    val count = input.read(chunk)
                    if (count > 0) output.write(chunk, 0, count)
                    afterFirstChunk()
                }
                input.copyTo(output)
                output.fd.sync()
            }
        }
    }

    /** MUST only be called when no live driver is open. */
    private fun removeClosedDatabaseFiles(live: File) {
        listOf(File(live.absolutePath + "-wal"), File(live.absolutePath + "-shm"), File(live.absolutePath + "-journal"), live)
            .forEach { file ->
                if (file.exists()) check(file.delete()) {
                    "Не вдалося прибрати закритий файл БД: ${file.name}"
                }
            }
    }
}

/** Only the explicitly confirmed restricted-session path may use raw rollback. */
internal fun requiresRawRestore(status: com.libellaro.shared.db.DeferredAuditStatus): Boolean = status.restricted
