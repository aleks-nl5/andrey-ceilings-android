package com.andreyceilings.app.data.security

import android.content.Context
import android.os.StatFs
import com.andreyceilings.app.R
import com.andreyceilings.shared.localization.appLanguageContext
import com.andreyceilings.app.data.db.CeilingsDatabase
import java.io.File

/**
 * Internal-storage preflight. A startup warning never prevents reading the
 * existing database. Actual writes still handle I/O errors: available space
 * can change immediately after StatFs has been sampled.
 *
 * These estimates cover transient SQLCipher snapshot / verification / staged
 * restore files and the current DB/WAL/SHM footprint, NOT space on an arbitrary
 * SAF export destination. They are conservative estimates, not quotas.
 */
internal class InsufficientInternalStorage(val availableMiB: Long, val requiredMiB: Long) :
    IllegalStateException("Insufficient internal storage: available=$availableMiB MiB, required=$requiredMiB MiB")

internal object StorageSpaceGuard {
    private const val MIB = 1024L * 1024L
    private const val STARTUP_WARNING_FLOOR = 128L * MIB
    private const val OPERATION_MARGIN = 64L * MIB

    private fun boundedAdd(a: Long, b: Long): Long =
        if (a > Long.MAX_VALUE - b) Long.MAX_VALUE else a + b

    private fun boundedMultiply(value: Long, factor: Long): Long {
        val positive = value.coerceAtLeast(0L)
        return if (positive > Long.MAX_VALUE / factor) Long.MAX_VALUE
        else positive * factor
    }

    /**
     * A WAL-mode database also occupies -wal and -shm files. The main .db may
     * lag committed WAL frames by many pages, so sizing only .db understates
     * the transient headroom needed for an encrypted VACUUM INTO snapshot.
     *
     * Compute a conservative physical upper bound, not a precise VACUUM size:
     * repeated WAL page versions can make this larger than a compact snapshot.
     * A single file's File.length() is never sufficient for WAL preflight.
     */
    internal fun databaseFootprintWithSidecars(databaseFile: File): Long =
        listOf(
            databaseFile,
            File(databaseFile.absolutePath + "-wal"),
            File(databaseFile.absolutePath + "-shm")
        ).fold(0L) { size, file ->
            boundedAdd(size, file.length().coerceAtLeast(0L))
        }

    /** Conservative headroom for a private snapshot and verification workspace. */
    internal fun bytesForBackup(databaseBytes: Long): Long =
        boundedAdd(boundedMultiply(databaseBytes, 2L), OPERATION_MARGIN)

    /** Incoming stage + validation copy + old snapshot + rollback draft. */
    internal fun bytesForRestore(importedBytes: Long, existingBytes: Long): Long =
        boundedAdd(
            boundedAdd(boundedMultiply(importedBytes, 2L), boundedMultiply(existingBytes, 3L)),
            OPERATION_MARGIN
        )

    /** Conservative headroom for an imported archive, including unknown-length SAF staging. */
    internal fun bytesForImportValidation(importedBytes: Long): Long =
        boundedAdd(boundedMultiply(importedBytes, 3L), OPERATION_MARGIN)

    internal fun sufficient(availableBytes: Long, requiredBytes: Long): Boolean =
        availableBytes >= requiredBytes && availableBytes >= 0L

    // Avoid overflow for saturated size estimates, including Long.MAX_VALUE.
    private fun ceilMiB(bytes: Long): Long = bytes / MIB + if (bytes % MIB == 0L) 0L else 1L

    internal fun requireAvailableSpace(available: Long, required: Long) {
        if (!sufficient(available, required)) {
            throw InsufficientInternalStorage(available.coerceAtLeast(0L) / MIB, ceilMiB(required))
        }
    }

    private fun internalAvailableBytes(context: Context): Long =
        StatFs(context.filesDir.absolutePath).availableBytes

    data class StartupWarning(val availableMiB: Long, val recommendedMiB: Long) {
        fun localizedText(context: Context): String =
            context.getString(R.string.storage_startup_message, availableMiB, recommendedMiB)
    }

    fun startupWarning(context: Context): String? =
        startupWarningData(context)?.localizedText(context.appLanguageContext())

    /** Non-blocking warning shown once at startup, only if space is low. */
    fun startupWarningData(context: Context): StartupWarning? {
        val available = runCatching { internalAvailableBytes(context) }.getOrNull()
            ?: return null // A failed measurement must not block database open.
        val databaseBytes = databaseFootprintWithSidecars(
            context.getDatabasePath(CeilingsDatabase.DATABASE_NAME)
        )
        val recommended = maxOf(STARTUP_WARNING_FLOOR, bytesForBackup(databaseBytes))
        if (sufficient(available, recommended)) return null
        return StartupWarning(
            available.coerceAtLeast(0L) / MIB, ceilMiB(recommended)
        )
    }

    private fun requireInternalSpace(context: Context, bytes: Long) {
        requireAvailableSpace(internalAvailableBytes(context), bytes)
    }

    fun requireForBackup(context: Context, databaseFile: File) {
        requireInternalSpace(
            context, bytesForBackup(databaseFootprintWithSidecars(databaseFile))
        )
    }

    fun requireForImportValidation(context: Context, importedSize: Long) {
        requireInternalSpace(context, bytesForImportValidation(importedSize))
    }

    fun requireForRestore(context: Context, incomingSize: Long, currentFile: File) {
        requireInternalSpace(context,
            bytesForRestore(incomingSize, databaseFootprintWithSidecars(currentFile)))
    }
}
