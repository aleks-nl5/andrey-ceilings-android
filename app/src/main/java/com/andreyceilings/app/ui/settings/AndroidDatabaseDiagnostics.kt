package com.andreyceilings.app.ui.settings

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.andreyceilings.app.R
import com.andreyceilings.app.data.db.CeilingsDatabase
import com.andreyceilings.app.data.security.PortableBackupManager
import java.io.File

internal suspend fun inspectDatabase(context: Context, db: CeilingsDatabase, lastCheckpoint: String?): String {
    val path = db.path
    val file = File(path)
    val files = listOf(file, File("$path-wal"), File("$path-shm"))
    val fileInfo = files.joinToString("\n") { candidate ->
        context.getString(
            R.string.p8a_native_file, candidate.name,
            if (candidate.exists()) context.getString(R.string.p8a_native_bytes, candidate.length())
            else context.getString(R.string.p8a_native_file_missing),
        )
    }
    val plainSqlite = file.exists() && file.inputStream().use { input ->
        ByteArray(16).also { buffer ->
            var offset = 0
            while (offset < buffer.size) {
                val count = input.read(buffer, offset, buffer.size - offset)
                if (count <= 0) break
                offset += count
            }
        }.toString(Charsets.US_ASCII).startsWith("SQLite format 3")
    }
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
            if (count >= 0) context.getString(R.string.p8a_native_schema_ok, count)
            else context.getString(R.string.p8a_native_schema_failed)
        },
        onFailure = { context.getString(R.string.p8a_native_schema_failed) },
    )
    val sync = when (wal.synchronousMode) {
        0L -> "OFF"
        1L -> "NORMAL"
        2L -> "FULL"
        3L -> "EXTRA"
        else -> context.getString(R.string.p8a_native_wal_unknown, wal.synchronousMode)
    }
    return listOf(
        context.getString(R.string.p8b_native_schema_version, schemaVersion?.toString() ?: "—"),
        context.getString(
            R.string.p8a_native_counts, db.clients().count(), db.projects().count(),
            db.measurements().count(), db.activeEstimateCount(), db.priceItems().count(),
        ),
        context.getString(
            R.string.p8a_native_sqlite, wal.journalMode, pageSize, pageCount,
            if (pageSize > 0 && pageCount >= 0) pageSize * pageCount else -1L,
        ),
        context.getString(
            R.string.p8a_native_wal,
            wal.busyTimeoutMs, wal.autoCheckpointPages,
            wal.autoCheckpointApproxBytes?.let { context.getString(R.string.p8a_native_bytes, it) }
                ?: context.getString(R.string.p8a_native_wal_auto_unknown),
            sync, wal.databaseBytes, wal.walBytes, wal.shmBytes,
            lastCheckpoint ?: context.getString(R.string.p8a_native_checkpoint_not_run),
        ),
        context.getString(R.string.p8a_native_files, fileInfo),
        context.getString(
            R.string.p8a_native_cipher, cipherVersion ?: context.getString(R.string.p8a_native_no_cipher_version),
            schemaStatus, context.getString(if (plainSqlite) R.string.p8a_native_plain_header else R.string.p8a_native_no_plain_header),
        ),
    ).joinToString("\n\n")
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
