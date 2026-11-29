package com.andreyceilings.app.data.security

import android.content.Context
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import com.andreyceilings.app.data.db.CeilingsDatabase
import com.andreyceilings.app.data.db.LegacyRoomDatabaseImporter
import com.andreyceilings.shared.db.createEncryptedPrototypeDriver
import com.andreyceilings.shared.db.CatalogNameMigrationConflict
import java.io.File
import com.andreyceilings.shared.settings.BackupPhase

/**
 * Portable .stpb backups for the encrypted SQLDelight database.
 * Legacy Room-v2 .stpb backups can be converted without Room runtime.
 */
internal object PortableBackupManager {
    fun create(context: Context, database: CeilingsDatabase, password: CharArray,
        onPhase: (BackupPhase) -> Unit = {}): ByteArray {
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
        // Must account for both the VACUUM INTO image and the separate
        // integrity-verification copy, even if the initial UI check passed.
        onPhase(BackupPhase.SNAPSHOT)
        StorageSpaceGuard.requireForBackup(context, File(database.path))
        val snapshot = File.createTempFile("sqldelight_backup_", ".db", context.cacheDir)
        try {
            // SQLite VACUUM INTO requires a destination that does not yet exist.
            check(snapshot.delete()) { "Не вдалося підготувати тимчасовий файл знімка." }
            database.writeConsistentEncryptedSnapshot(snapshot)
            onPhase(BackupPhase.VERIFYING)
            verifyEncryptedSnapshot(context, snapshot, key)
            return snapshot
        } catch (failure: Throwable) {
            snapshot.delete()
            throw failure
        }
    }

    /**
     * Validate without replacing the live DB or key. Legacy Room schema v2
     * snapshots are re-encrypted in the current SQLDelight format before restore.
     * A corrupt file or incorrect password never triggers an empty fallback.
     */
    fun validate(context: Context, envelope: ByteArray, password: CharArray,
        onPhase: (BackupPhase) -> Unit = {}): PortableBackupPayload.Contents {
        onPhase(BackupPhase.DERIVING_KEY)
        val payload = PortableBackupEnvelope.open(envelope, password) { onPhase(BackupPhase.DECRYPTING) }
        try {
            onPhase(BackupPhase.UNPACKING)
            val contents = PortableBackupPayload.decode(payload)
            val legacyName = "legacy_restore_${System.nanoTime()}.db"
            val convertedName = "converted_restore_${System.nanoTime()}.db"
            val legacy = context.getDatabasePath(legacyName)
            val converted = context.getDatabasePath(convertedName)
            try {
                StorageSpaceGuard.requireForImportValidation(context, contents.database.size.toLong())
                legacy.parentFile?.mkdirs()
                legacy.writeBytes(contents.database)
                onPhase(BackupPhase.VERIFYING)
                val verification = runCatching {
                    checkedSnapshotSourceVersion(context, legacy, contents.passphrase)
                }
                // A recognized SQLDelight v5 name conflict is a controlled
                // migration refusal, not a candidate for the Room importer.
                var cause = verification.exceptionOrNull()
                while (cause != null) {
                    if (cause is CatalogNameMigrationConflict) throw cause
                    cause = cause.cause
                }
                verification.getOrNull()?.let { sourceVersion ->
                    return contents.copy(clearsPreV22Estimates = sourceVersion < 22L)
                }

                // Only a valid encrypted legacy Room-v2 schema is accepted here.
                onPhase(BackupPhase.MIGRATING)
                LegacyRoomDatabaseImporter.migrateToNewDatabase(
                    context, legacy, converted, contents.passphrase
                )
                onPhase(BackupPhase.VERIFYING)
                verifyEncryptedSnapshot(context, converted, contents.passphrase)
                val bytes = converted.readBytes()
                contents.database.fill(0)
                return PortableBackupPayload.Contents(bytes, contents.passphrase, clearsPreV22Estimates = true)
            } catch (failure: Throwable) {
                contents.database.fill(0)
                contents.passphrase.fill(0)
                throw failure
            } finally {
                context.deleteDatabase(legacyName)
                context.deleteDatabase(convertedName)
            }
        } finally {
            payload.fill(0)
        }
    }

    /**
     * Copies the SQLCipher file into a separate test database and opens it with
     * the real SQLDelight schema and supplied key. Does not touch the live DB.
     */
    fun verifyEncryptedSnapshot(context: Context, source: File, key: ByteArray) {
        checkedSnapshotSourceVersion(context, source, key)
    }

    private fun checkedSnapshotSourceVersion(context: Context, source: File, key: ByteArray): Long {
        var sourceVersion = com.andreyceilings.shared.db.PriceCatalogSchema.version
        check(source.isFile && source.length() > 16L) { "Резервна копія відсутня або порожня." }
        val header = ByteArray(16)
        java.io.DataInputStream(source.inputStream()).use { it.readFully(header) }
        check(!String(header, Charsets.US_ASCII).startsWith("SQLite format 3")) {
            "Резервна копія не зашифрована SQLCipher."
        }
        val testName = "sqlcipher_verify_${System.nanoTime()}.db"
        val staged = context.getDatabasePath(testName)
        try {
            staged.parentFile?.mkdirs()
            source.copyTo(staged, overwrite = false)
            createEncryptedPrototypeDriver(context, key, testName, initializePriceCatalog = true,
                requireExistingSchema = true, beforeMigration = { driver, version ->
                    sourceVersion = version
                    verifyIntegrity(driver)
                }).use { driver ->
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

                // The shared v24 audit also validates consolidated manifests, numbering,
                // workflow, receipts and tombstoned source revisions in this staged image.
                com.andreyceilings.shared.db.verifyFrozenEstimateStructure(driver, com.andreyceilings.shared.db.PriceCatalogSchema.version)
                com.andreyceilings.shared.db.verifyFrozenEstimateContents(driver, com.andreyceilings.shared.db.PriceCatalogSchema.version)
                com.andreyceilings.shared.db.verifyCalendarStructure(driver, com.andreyceilings.shared.db.PriceCatalogSchema.version)
                com.andreyceilings.shared.db.verifyCalendarContents(driver)
                check(invalidRevisionRows(
                    "SELECT count(*) FROM estimate_v1_frozen f JOIN estimate_revisions r USING(revisionUuid) " +
                        "JOIN estimate_series s USING(seriesUuid) WHERE r.versionNumber != 1 OR s.publicNumber IS NULL " +
                        "OR NOT EXISTS (SELECT 1 FROM estimate_workflow w WHERE w.seriesUuid = s.seriesUuid) " +
                        "OR NOT EXISTS (SELECT 1 FROM estimate_save_receipts o WHERE o.seriesUuid = s.seriesUuid AND o.revisionUuid = r.revisionUuid)"
                ) == 0L) { "Пошкоджені статус або квитанція кошторису v1." }
                driver.executeQuery(null, "SELECT f.payload,f.subtotalCents,f.discountBasisPoints,f.discountCents,f.totalCents,s.publicNumber,s.projectId,s.measurementUuid " +
                    "FROM estimate_v1_frozen f JOIN estimate_revisions r USING(revisionUuid) JOIN estimate_series s USING(seriesUuid)", { cursor ->
                    while (cursor.next().value) {
                        val frozen = com.andreyceilings.shared.estimate.decodeFrozenIndividualEstimate(checkNotNull(cursor.getString(0)))
                        com.andreyceilings.shared.estimate.verifyFrozenStoredIdentity(frozen, checkNotNull(cursor.getLong(6)), cursor.getString(7), cursor.getString(5),
                            checkNotNull(cursor.getLong(1)), checkNotNull(cursor.getLong(2)), checkNotNull(cursor.getLong(3)), checkNotNull(cursor.getLong(4)))
                    }
                    QueryResult.Unit
                }, 0).value

                driver.executeQuery(null, "SELECT o.operationUuid,o.command,f.payload FROM estimate_save_receipts o " +
                    "JOIN estimate_v1_frozen f USING(revisionUuid) JOIN estimate_revisions r USING(revisionUuid) " +
                    "WHERE o.seriesUuid = r.seriesUuid", { cursor ->
                    while (cursor.next().value) {
                        com.andreyceilings.shared.estimate.verifyFrozenSaveReceipt(checkNotNull(cursor.getString(0)), checkNotNull(cursor.getString(1)),
                            com.andreyceilings.shared.estimate.decodeFrozenIndividualEstimate(checkNotNull(cursor.getString(2))))
                    }
                    QueryResult.Unit
                }, 0).value
                check(invalidRevisionRows("SELECT count(*) FROM estimate_save_receipts o JOIN estimate_revisions r USING(revisionUuid) WHERE o.seriesUuid != r.seriesUuid") == 0L)

                // A valid FK can still link to a revision in a DIFFERENT
                // document series. Require a complete parent/version chain,
                // so exporting a historical PDF cannot switch estimates.
                check(invalidRevisionRows(
                    "SELECT count(*) FROM estimate_revisions r WHERE " +
                        "(r.versionNumber = 1 AND r.parentRevisionUuid IS NOT NULL) " +
                        "OR (r.versionNumber > 1 AND NOT EXISTS " +
                        "(SELECT 1 FROM estimate_revisions p WHERE " +
                        "p.revisionUuid = r.parentRevisionUuid AND " +
                        "p.seriesUuid = r.seriesUuid AND " +
                        "p.versionNumber = r.versionNumber - 1))"
                ) == 0L) {
                    "Послідовність версій кошторисів у резервній копії пошкоджена."
                }
            }
        } finally {
            context.deleteDatabase(testName)
        }
        return sourceVersion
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
