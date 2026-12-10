package com.andreyceilings.app.ui.settings

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.andreyceilings.app.R
import com.andreyceilings.app.data.db.CeilingsDatabase
import com.andreyceilings.app.data.security.PortableBackupManager
import com.andreyceilings.shared.db.DeferredAuditPhase
import com.andreyceilings.shared.db.DeferredAuditStatus
import java.io.File
import java.io.IOException

internal suspend fun inspectDatabase(db: CeilingsDatabase, lastCheckpoint: SettingsMessage?): SettingsMessage {
    val path = db.path
    val file = File(path)
    val files = listOf(file, File("$path-wal"), File("$path-shm"))
    val fileInfo = files.map { candidate ->
        SettingsMessage(
            R.string.p8a_native_file, candidate.name,
            if (candidate.exists()) SettingsMessage(R.string.p8a_native_bytes, candidate.length())
            else SettingsMessage(R.string.p8a_native_file_missing),
        )
    }
    val headerLabel = databaseHeaderLabel(file)
    val wal = db.walDiagnostics()
    val pageSize = wal.pageSizeBytes
    val pageCount = db.queryLong("PRAGMA page_count") ?: -1L
    val cipherVersion = runCatching {
        db.queryText("PRAGMA cipher_version")?.takeIf { it.isNotBlank() }
    }.getOrNull()
    val schemaVersion = db.queryLong("PRAGMA user_version")
    val schema = runCatching { db.queryLong("SELECT count(*) FROM sqlite_master") ?: -1L }
    val schemaStatus = schema.fold(
        onSuccess = { count ->
            if (count >= 0) SettingsMessage(R.string.p8a_native_schema_ok, count)
            else SettingsMessage(R.string.p8a_native_schema_failed)
        },
        onFailure = { SettingsMessage(R.string.p8a_native_schema_failed) },
    )
    val sync = when (wal.synchronousMode) {
        0L -> "OFF"
        1L -> "NORMAL"
        2L -> "FULL"
        3L -> "EXTRA"
        else -> SettingsMessage(R.string.p8a_native_wal_unknown, wal.synchronousMode)
    }
    val report = listOf(
        SettingsMessage(R.string.p8b_native_schema_version, schemaVersion?.toString() ?: "—"),
        SettingsMessage(
            R.string.p8a_native_counts, db.clients().count(), db.projects().count(),
            db.measurements().count(), db.activeEstimateCount(), db.priceItems().count(),
        ),
        SettingsMessage(
            R.string.p8a_native_sqlite, wal.journalMode, pageSize, pageCount,
            if (pageSize > 0 && pageCount >= 0) pageSize * pageCount else -1L,
        ),
        SettingsMessage(
            R.string.p8a_native_wal,
            wal.busyTimeoutMs, wal.autoCheckpointPages,
            wal.autoCheckpointApproxBytes?.let { SettingsMessage(R.string.p8a_native_bytes, it) }
                ?: SettingsMessage(R.string.p8a_native_wal_auto_unknown),
            sync, wal.databaseBytes, wal.walBytes, wal.shmBytes,
            lastCheckpoint ?: SettingsMessage(R.string.p8a_native_checkpoint_not_run),
        ),
        SettingsMessage(R.string.p8a_native_files, SettingsMessage.join(fileInfo, "\n")),
        SettingsMessage(
            R.string.p8a_native_cipher, cipherVersion ?: SettingsMessage(R.string.p8a_native_no_cipher_version),
            schemaStatus, SettingsMessage(headerLabel),
        ),
    )
    return SettingsMessage.join(report, "\n\n")
}

/** Absence of evidence is not evidence that the file is encrypted. */
internal fun databaseHeaderLabel(file: File): Int = try {
    file.inputStream().use { input ->
        val header = ByteArray(16)
        var offset = 0
        while (offset < header.size) {
            val count = input.read(header, offset, header.size - offset)
            if (count <= 0) break
            offset += count
        }
        when {
            offset != header.size -> R.string.p8a_native_header_unavailable
            header.contentEquals("SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)) -> R.string.p8a_native_plain_header
            else -> R.string.p8a_native_no_plain_header
        }
    }
} catch (_: IOException) {
    R.string.p8a_native_header_unavailable
} catch (_: SecurityException) {
    R.string.p8a_native_header_unavailable
}

internal fun createDatabaseDump(context: Context, db: CeilingsDatabase): File {
    // Use the same verified, point-in-time encrypted snapshot as portable backup.
    val snapshot = PortableBackupManager.createVerifiedSnapshot(context.applicationContext, db)
    try {
        var plain: SQLiteDatabase? = null
        val plainReadFailed = try {
            val opened = SQLiteDatabase.openDatabase(snapshot.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            plain = opened
            opened.rawQuery("SELECT count(*) FROM sqlite_master", null).use { !it.moveToFirst() }
        } catch (_: Exception) {
            true
        } finally {
            plain?.close()
        }
        check(plainReadFailed)
        return snapshot
    } catch (failure: Throwable) {
        snapshot.delete()
        throw failure
    }
}

// Engine slices are not user-facing operation boundaries. Do not flicker
// between pending/running, and never conceal a real failure or restriction.
internal fun deferredAuditPhaseLabel(status: DeferredAuditStatus, manualRunning: Boolean): Int =
    when (status.phase) {
        DeferredAuditPhase.PENDING, DeferredAuditPhase.RUNNING ->
            if (manualRunning) R.string.deferred_audit_running else R.string.deferred_audit_incomplete
        DeferredAuditPhase.PAUSED -> R.string.deferred_audit_paused
        DeferredAuditPhase.COMPLETE ->
            if (manualRunning && !status.restricted) R.string.deferred_audit_running else R.string.deferred_audit_complete
        DeferredAuditPhase.DAMAGED -> R.string.deferred_audit_damaged
        DeferredAuditPhase.UNRESOLVED -> R.string.deferred_audit_unresolved
        DeferredAuditPhase.UNAVAILABLE -> R.string.deferred_audit_unavailable
    }

internal fun deferredAuditMessage(context: Context, status: DeferredAuditStatus, manualRunning: Boolean = false): String {
    val phase = deferredAuditPhaseLabel(status, manualRunning)
    val last = status.lastSuccess?.let {
        context.getString(R.string.deferred_audit_last, android.text.format.DateFormat.getDateFormat(context).format(java.util.Date(it)))
    } ?: context.getString(R.string.deferred_audit_never)
    return listOf(context.getString(phase), last, context.getString(R.string.deferred_audit_cadence)).joinToString("\n")
}
