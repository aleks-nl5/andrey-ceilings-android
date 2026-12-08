package com.andreyceilings.app.data.db

import android.content.Context
import android.system.Os
import android.system.OsConstants
import app.cash.sqldelight.db.QueryResult
import com.andreyceilings.shared.db.PriceCatalogSchema
import com.andreyceilings.shared.db.createEncryptedPrototypeDriver
import java.io.File
import java.io.RandomAccessFile

/**
 * Current supported schema only. Called under the singleton monitor/production restore gate before
 * exposing a driver, after resolving any pending restore using its original
 * basename. Never move a live DB or discard a nonempty WAL. Only the closed,
 * checkpointed encrypted main image is renamed atomically within one directory.
 */
internal object DatabaseFilenameTransition {
    private const val PREFS = "database_filename_transition"
    private const val COMPLETE = "libellaro_filename_v1"
    private val suffixes = listOf("", "-wal", "-shm", "-journal")

    private fun files(main: File) = suffixes.map { File(main.path + it) }
    private fun hasFiles(main: File) = files(main).any { it.exists() }
    private fun old(context: Context) = context.getDatabasePath(CeilingsDatabase.PREVIOUS_DATABASE_NAME)
    private fun current(context: Context) = context.getDatabasePath(CeilingsDatabase.DATABASE_NAME)
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun anyDatabaseFiles(context: Context) = hasFiles(old(context)) || hasFiles(current(context))

    /** Unknown or unpinned filename state takes the original full open path. */
    fun isCanonicalExisting(context: Context): Boolean = prefs(context).getBoolean(COMPLETE, false) &&
        activeName(context) == CeilingsDatabase.DATABASE_NAME &&
        current(context).let { it.isFile && it.length() > 16L }

    /** A durable completion bit also selects the recovery target when a restore
     * has temporarily removed the live DB. Before it exists, recover old names.
     */
    fun activeName(context: Context): String {
        val oldExists = hasFiles(old(context))
        val newExists = hasFiles(current(context))
        val complete = prefs(context).getBoolean(COMPLETE, false)
        check(!oldExists || (!newExists && !complete)) { "Conflicting database filename state" }
        return if (newExists || complete) CeilingsDatabase.DATABASE_NAME else CeilingsDatabase.PREVIOUS_DATABASE_NAME
    }

    /** Pin the chosen new basename before any restore may remove its file. */
    fun pinRestoreTarget(context: Context, name: String) {
        check(name == activeName(context))
        if (name == CeilingsDatabase.DATABASE_NAME) markComplete(context)
    }

    private fun markComplete(context: Context) {
        if (!prefs(context).getBoolean(COMPLETE, false)) {
            check(prefs(context).edit().putBoolean(COMPLETE, true).commit()) { "Could not persist database filename selection" }
        }
    }

    fun prepare(context: Context, key: ByteArray): String {
        check(!CeilingsDatabase.hasOpenSession())
        val name = activeName(context)
        val old = old(context)
        val current = current(context)
        if (name == CeilingsDatabase.PREVIOUS_DATABASE_NAME) {
            if (old.exists()) renameVerified(context, old.name, current.name, key)
            else check(!hasFiles(old)) { "Missing main database with existing sidecars" }
        }
        check(!hasFiles(current) || current.isFile) { "Missing main database with existing sidecars" }
        markComplete(context)
        return current.name
    }

    /** Testable on isolated filenames with real SQLCipher/WAL. */
    internal fun renameVerified(context: Context, oldName: String, newName: String, key: ByteArray) {
        require(oldName != newName && '/' !in oldName && '/' !in newName && '\\' !in oldName && '\\' !in newName)
        val source = context.getDatabasePath(oldName)
        val target = context.getDatabasePath(newName)
        check(source.isFile && !hasFiles(target)) { "Database filename conflict or source missing" }
        val parent = checkNotNull(source.parentFile)
        check(parent == target.parentFile)
        createEncryptedPrototypeDriver(context, key, oldName, enableWalForTesting = true,
            initializePriceCatalog = true, requireExistingSchema = true,
            minimumExistingVersion = PriceCatalogSchema.minimumInstalledVersion).use { driver ->
            val integrity = driver.executeQuery(null, "PRAGMA integrity_check", { cursor ->
                QueryResult.Value(if (cursor.next().value) cursor.getString(0) else null)
            }, 0).value
            check(integrity.equals("ok", ignoreCase = true)) { "Database integrity check failed" }
            val checkpoint = driver.executeQuery(null, "PRAGMA wal_checkpoint(TRUNCATE)", { cursor ->
                check(cursor.next().value)
                QueryResult.Value(Triple(cursor.getLong(0), cursor.getLong(1), cursor.getLong(2)))
            }, 0).value
            check(checkpoint.first == 0L && checkpoint.second == 0L && checkpoint.third == 0L) { "Database WAL checkpoint incomplete" }
        }
        val wal = File(source.path + "-wal")
        val shm = File(source.path + "-shm")
        val journal = File(source.path + "-journal")
        check(!wal.exists() || wal.length() == 0L) { "Nonempty WAL after checkpoint" }
        check(!journal.exists()) { "Unexpected rollback journal after close" }
        // SHM is a rebuildable WAL index; after confirmed checkpoint there are
        // no outstanding WAL frames. Never rename/copy it independently.
        listOf(wal, shm).forEach { check(!it.exists() || it.delete()) }
        RandomAccessFile(source, "rw").use { it.fd.sync() }
        syncDirectory(parent)
        check(!hasFiles(target))
        // POSIX rename is atomic within this directory; after interruption
        // either the old or the new fully checkpointed image remains.
        Os.rename(source.path, target.path)
        syncDirectory(parent)
        check(target.isFile && !hasFiles(source))
    }

    private fun syncDirectory(directory: File) {
        val fd = Os.open(directory.path, OsConstants.O_RDONLY, 0)
        try { Os.fsync(fd) } finally { Os.close(fd) }
    }
}
