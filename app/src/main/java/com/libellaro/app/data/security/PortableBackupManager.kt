package com.libellaro.app.data.security

import android.content.Context
import com.libellaro.app.activation.AndroidActivationRuntime
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import com.libellaro.app.data.db.CeilingsDatabase
import com.libellaro.shared.db.createEncryptedPrototypeDriver
import com.libellaro.shared.db.PriceCatalogSchema
import com.libellaro.shared.db.recordLiveIntegrityEvidence
import java.io.File
import com.libellaro.shared.settings.BackupPhase

/**
 * Portable encrypted SQLDelight backups (.lbrb and legacy .stpb containers).
 * Only supported database schemas may be imported; the envelope is unchanged.
 */
internal object PortableBackupManager {
    fun create(context: Context, database: CeilingsDatabase, password: CharArray,
        onPhase: (BackupPhase) -> Unit = {}): ByteArray {
        AndroidActivationRuntime.requireEntry(context)
        val key = DatabaseKeyManager.getOrCreatePassphrase(context)
        var snapshot: File? = null
        try {
            snapshot = createVerifiedSnapshot(context, database, key, onPhase)
            onPhase(BackupPhase.PACKAGING)
            val payload = PortableBackupPayload.encodeSnapshot(snapshot, key)
            try {
                onPhase(BackupPhase.DERIVING_KEY)
                return PortableBackupEnvelope.seal(payload, password) { onPhase(BackupPhase.ENCRYPTING) }
            } finally {
                payload.fill(0)
            }
        } finally {
            snapshot?.delete()
            key.fill(0)
        }
    }

    /** Manual encrypted export uses the same consistent image as portable backups. */
    fun createVerifiedSnapshot(context: Context, database: CeilingsDatabase,
        onPhase: (BackupPhase) -> Unit = {}): File {
        AndroidActivationRuntime.requireEntry(context)
        val key = DatabaseKeyManager.getOrCreatePassphrase(context)
        try {
            return createVerifiedSnapshot(context, database, key, onPhase)
        } finally {
            key.fill(0)
        }
    }

    private fun createVerifiedSnapshot(
        context: Context, database: CeilingsDatabase, key: ByteArray,
        onPhase: (BackupPhase) -> Unit
    ): File {
        // Keep conservative free-space headroom even when checking our own private image.
        onPhase(BackupPhase.SNAPSHOT)
        StorageSpaceGuard.requireForBackup(context, File(database.path))
        val snapshot = privateVerificationFile(context, "sqldelight_backup_")
        try {
            // SQLite VACUUM INTO requires a destination that does not yet exist.
            check(snapshot.delete()) { "Не вдалося підготувати тимчасовий файл знімка." }
            database.writeConsistentEncryptedSnapshot(snapshot)
            onPhase(BackupPhase.VERIFYING)
            verifyPrivateImage(context, snapshot, key)
            return snapshot
        } catch (failure: Throwable) {
            context.deleteDatabase(snapshot.name)
            // Only typed verification evidence from our live snapshot; never
            // an incoming backup or a generic I/O failure.
            try { recordLiveIntegrityEvidence(database.database, failure) }
            catch (reportFailure: Exception) { failure.addSuppressed(reportFailure) }
            throw failure
        }
    }

    /** Authenticate first, then verify a private image without touching the live DB/key. */
    fun validate(context: Context, envelope: ByteArray, password: CharArray,
        onPhase: (BackupPhase) -> Unit = {}): PortableBackupPayload.Contents {
        AndroidActivationRuntime.requireEntry(context)
        onPhase(BackupPhase.DERIVING_KEY)
        val payload = PortableBackupEnvelope.open(envelope, password) { onPhase(BackupPhase.DECRYPTING) }
        val contents = try {
            onPhase(BackupPhase.UNPACKING)
            PortableBackupPayload.decode(payload)
        } finally {
            payload.fill(0)
        }
        var staged: File? = null
        try {
            StorageSpaceGuard.requireForImportValidation(context, contents.database.size.toLong())
            val image = privateVerificationFile(context, "sqlcipher_verify_")
            staged = image
            image.writeBytes(contents.database)
            onPhase(BackupPhase.VERIFYING)
            verifyPrivateImage(context, image, contents.passphrase)
            return contents
        } catch (failure: Throwable) {
            contents.database.fill(0)
            contents.passphrase.fill(0)
            throw failure
        } finally {
            staged?.let { context.deleteDatabase(it.name) }
        }
    }

    /** Unowned images (including rollback and incoming restore) stay byte-identical. */
    fun verifyEncryptedSnapshot(context: Context, source: File, key: ByteArray) {
        check(source.isFile && source.length() > 16L)
        val staged = privateVerificationFile(context, "sqlcipher_verify_")
        try {
            source.copyTo(staged, overwrite = true)
            verifyPrivateImage(context, staged, key)
        } finally {
            context.deleteDatabase(staged.name)
        }
    }

    private fun privateVerificationFile(context: Context, prefix: String): File {
        val parent = checkNotNull(context.getDatabasePath("verification.db").parentFile)
        check(parent.isDirectory || parent.mkdirs())
        return File.createTempFile(prefix, ".db", parent)
    }

    /** Only callers owning a fresh disposable file may skip the extra copy. */
    private fun verifyPrivateImage(context: Context, staged: File, key: ByteArray) {
        check(staged.isFile && staged.length() > 16L)
        val header = ByteArray(16)
        java.io.DataInputStream(staged.inputStream()).use { it.readFully(header) }
        check(!String(header, Charsets.US_ASCII).startsWith("SQLite format 3")) {
            "Резервна копія не зашифрована SQLCipher."
        }
        createEncryptedPrototypeDriver(context, key, staged.name, initializePriceCatalog = true,
            requireExistingSchema = true, minimumExistingVersion = PriceCatalogSchema.minimumPortableRestoreVersion,
            beforeMigration = { driver, _ -> verifyIntegrity(driver) }).use { driver ->
            verifyIntegrity(driver)
            val count = driver.executeQuery(null,
                "SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name IN ('clients','projects','room_measurements','price_items','estimates','measurement_elements','point_placements','point_position_operations','ceiling_operations','ceiling_walls','ceiling_operation_results','line_placements','area_features')",
                { cursor -> QueryResult.Value(if (cursor.next().value) cursor.getLong(0) else null) },
                0).value
            check(count == 13L) { "Резервна копія не містить повної схеми SQLDelight." }
            // A pre-UUID test backup must not overwrite a database using the
            // new sync-ready schema. A table-name check alone is insufficient.
            listOf("clients", "projects", "room_measurements", "price_items", "estimates", "measurement_elements", "point_placements", "line_placements", "area_features")
                .forEach { table ->
                    driver.executeQuery(null,
                        "SELECT uuid, updatedAt, deletedAt FROM $table LIMIT 0",
                        { cursor -> QueryResult.Value(cursor.next().value) }, 0
                    ).value
                }

            driver.executeQuery(null,
                "SELECT measurementUuid, kind, priceItemUuid, quantityKind, quantityMilli, quantityMinMilli, quantityMaxMilli, placementStatus, placedQuantityMilli FROM measurement_elements LIMIT 0",
                { cursor -> QueryResult.Value(cursor.next().value) }, 0
            ).value

            driver.executeQuery(null,
                "SELECT elementUuid, xMm, yMm, contourUpdatedAt, createdAt, precision, lastMoveUuid, mountingJson, lastCeilingEditUuid FROM point_placements LIMIT 0",
                { cursor -> QueryResult.Value(cursor.next().value) }, 0
            ).value

            driver.executeQuery(null,
                "SELECT uuid,pointUuid,expectedPointUpdatedAt,expectedElementUpdatedAt,contourUpdatedAt,xMm,yMm,precision,createdAt FROM point_position_operations LIMIT 0",
                { cursor -> QueryResult.Value(cursor.next().value) }, 0
            ).value

            driver.executeQuery(null,"SELECT uuid,measurementUuid,expectedUpdatedAt,payload,createdAt FROM ceiling_operations LIMIT 0",
                { cursor -> QueryResult.Value(cursor.next().value) },0).value
            driver.executeQuery(null,"SELECT operationUuid,measurementVersion,pointVersions,elementVersions FROM ceiling_operation_results LIMIT 0",
                { cursor -> QueryResult.Value(cursor.next().value) },0).value
            driver.executeQuery(null,"SELECT uuid,measurementUuid,ordinal,ax,ay,bx,by,geometryVersion,active FROM ceiling_walls LIMIT 0",
                { cursor -> QueryResult.Value(cursor.next().value) },0).value

            // Do not accept a seemingly valid backup which silently lost
            // the immutable v1/v2/v3 tables. These tables are essential
            // for the version timeline and historical PDF output. This is
            // an image-only preflight: it never edits the live database.
            val immutableTables = driver.executeQuery(null,
                "SELECT count(*) FROM sqlite_master WHERE type = 'table' AND " +
                    "name IN ('estimate_series', 'estimate_revisions', " +
                    "'estimate_revision_lines', 'estimate_number_settings')",
                { cursor ->
                    QueryResult.Value(if (cursor.next().value) cursor.getLong(0) else null)
                }, 0
            ).value
            check(immutableTables == 4L) {
                "У резервній копії відсутня схема історії версій кошторисів."
            }

            // integrity_check does not validate SQLite foreign keys or
            // semantic invariants across immutable revision rows.
            fun invalidRevisionRows(query: String): Long =
                driver.executeQuery(null, query, { cursor ->
                    QueryResult.Value(
                        if (cursor.next().value) cursor.getLong(0) else null
                    )
                }, 0).value ?: error("Не вдалося перевірити історію кошторисів.")

            // Every document series has a v1; every revision contains
            // nonempty frozen lines summing to its own recorded total.
            // Check totals against 1 kopiyka to match immutable drafts.
            check(invalidRevisionRows(
                "SELECT count(*) FROM estimate_series s WHERE NOT EXISTS " +
                    "(SELECT 1 FROM estimate_revisions r WHERE " +
                    "r.seriesUuid = s.seriesUuid AND r.versionNumber = 1)"
            ) == 0L) {
                "У резервній копії є кошторис без початкової версії."
            }
            check(invalidRevisionRows(
                "SELECT count(*) FROM estimate_revisions r LEFT JOIN " +
                    "(SELECT revisionUuid, count(*) AS lineCount, " +
                    "sum(lineTotalSnapshot) AS lineTotal " +
                    "FROM estimate_revision_lines GROUP BY revisionUuid) l " +
                    "ON l.revisionUuid = r.revisionUuid WHERE " +
                    "NOT EXISTS (SELECT 1 FROM estimate_v1_frozen f WHERE f.revisionUuid = r.revisionUuid) AND " +
                    "NOT EXISTS (SELECT 1 FROM estimate_revision_frozen f WHERE f.revisionUuid = r.revisionUuid) AND " +
                    "(l.lineCount IS NULL OR abs(r.totalCost - l.lineTotal) >= 0.01)"
            ) == 0L) {
                "Суми або рядки історичних версій у резервній копії пошкоджені."
            }

            // The driver opening boundary already verifies frozen structure,
            // all revision payloads/receipts/numbering/provenance, consolidated
            // manifests and calendar contents. Do not decode them a second time.
        }
        // A returned image must be self-contained, not dependent on sidecars.
        check(listOf("-wal", "-shm", "-journal").none { File(staged.path + it).exists() })
    }

    private fun verifyIntegrity(driver: SqlDriver) {
        val integrity = driver.executeQuery(null, "PRAGMA integrity_check",
            { cursor -> QueryResult.Value(if (cursor.next().value) cursor.getString(0) else null) }, 0).value
        check(integrity.equals("ok", ignoreCase = true)) { "Перевірка цілісності SQLCipher не пройдена." }
        val brokenForeignKey = driver.executeQuery(null, "PRAGMA foreign_key_check",
            { cursor -> QueryResult.Value(cursor.next().value) }, 0).value
        check(!brokenForeignKey) { "У резервній копії є порушені зв'язки між записами." }
    }
}
