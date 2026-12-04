package com.andreyceilings.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.sqldelight.db.*
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.andreyceilings.shared.db.*
import com.andreyceilings.app.data.security.PortableBackupManager
import com.andreyceilings.app.data.security.PortableBackupPayload
import com.andreyceilings.app.data.security.PortableBackupEnvelope
import com.andreyceilings.app.data.db.ProductionDatabaseGate
import com.andreyceilings.shared.prices.PriceCsvApplyResult
import com.andreyceilings.shared.prices.PriceCsvMode
import com.andreyceilings.shared.prices.PriceCsvStore
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.*

@RunWith(AndroidJUnit4::class)
class PriceCatalogSqlCipherTest {
    // Archived pre-v21 upgrade proof; see CI historical DB policy.
    @org.junit.Ignore("Archived pre-v21 migration proof")
    @Test fun encryptedV5BackupPreflightBackfillsOrReportsCollisionWithoutChangingSource(): Unit = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        System.loadLibrary("sqlcipher")
        val key = ByteArray(32) { 53 }
        val password = "price-v5-backup-test".toCharArray()
        try {
            for (conflict in listOf(null, CatalogNameKind.GROUP, CatalogNameKind.ITEM)) {
                val name = "price-v5-backup-${conflict?.name ?: "valid"}-test.db"
                context.deleteDatabase(name)
                try {
                    AndroidSqliteDriver(PriceNameMigrationProof.v5Schema, context, name,
                        factory = SupportOpenHelperFactory(key.copyOf(), null, true)).use { driver ->
                        PriceNameMigrationProof.populate(driver, conflict)
                    }
                    val source = context.getDatabasePath(name)
                    val before = source.readBytes()
                    val payload = PortableBackupPayload.encode(before, key)
                    val envelope = try { PortableBackupEnvelope.seal(payload, password) } finally { payload.fill(0) }
                    try {
                        if (conflict == null) {
                            PortableBackupManager.verifyEncryptedSnapshot(context, source, key)
                            val validated = PortableBackupManager.validate(context, envelope, password)
                            try { assertContentEquals(before, validated.database) }
                            finally { validated.database.fill(0); validated.passphrase.fill(0) }
                        } else {
                            val failure = assertFailsWith<CatalogNameMigrationConflict> {
                                PortableBackupManager.validate(context, envelope, password)
                            }
                            assertEquals(conflict, failure.kind)
                            assertTrue(failure.recordUuids.isNotEmpty())
                        }
                        assertContentEquals(before, source.readBytes(), "Backup preflight must not modify the v5 source")
                    } finally { envelope.fill(0); before.fill(0) }
                } finally { context.deleteDatabase(name) }
            }
        } finally { key.fill(0); password.fill('\u0000') }
    }

    // Archived pre-v21 upgrade proof; see CI historical DB policy.
    @org.junit.Ignore("Archived pre-v21 migration proof")
    @Test fun encryptedWalV5UnicodeUpgradeCollisionsAndInterruptedBackfill(): Unit = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        System.loadLibrary("sqlcipher")
        val key = ByteArray(32) { 55 }
        try {
            for (scenario in listOf("ok", "group", "item", "empty", "interrupted")) {
                val name = "price-names-$scenario-test.db"
                context.deleteDatabase(name)
                try {
                    PriceNameMigrationProof.lifecycle(scenario, PriceCatalogSchema) { schema ->
                        if (schema === PriceCatalogSchema) {
                            createEncryptedPrototypeDriver(context, key, name, enableWalForTesting = true, initializePriceCatalog = true)
                        } else {
                            val driver = AndroidSqliteDriver(schema, context, name,
                                factory = SupportOpenHelperFactory(key.copyOf(), null, true))
                            try {
                                driver.executeQuery(null, "SELECT count(*) FROM sqlite_master", { cursor ->
                                    cursor.next(); QueryResult.Value(cursor.getLong(0))
                                }, 0).value
                                driver
                            } catch (failure: Throwable) { driver.close(); throw failure }
                        }.also { driver ->
                            assertEquals("wal", driver.executeQuery(null, "PRAGMA journal_mode", { cursor ->
                                cursor.next(); QueryResult.Value(cursor.getString(0))
                            }, 0).value)
                        }
                    }
                } finally { context.deleteDatabase(name) }
            }
        } finally { key.fill(0) }
    }

    // Archived pre-v21 upgrade proof; see CI historical DB policy.
    @org.junit.Ignore("Archived pre-v21 migration proof")
    @Test fun productionSchemaMigratesAtomicallyInWalAndNeverReseeds(): Unit = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val name = "price-p1-migration-test.db"
        val restoredName = "price-p1-restored-test.db"
        val key = ByteArray(32) { 61 }
        context.deleteDatabase(restoredName)
        context.deleteDatabase(name)
        System.loadLibrary("sqlcipher")
        fun openWith(schema: SqlSchema<QueryResult.Value<Unit>>) = AndroidSqliteDriver(
            schema = schema, context = context, name = name,
            factory = SupportOpenHelperFactory(key.copyOf(), null, true)
        ).also { it.executeQuery(null, "SELECT count(*) FROM sqlite_master", { cursor ->
            cursor.next(); QueryResult.Value(cursor.getLong(0))
        }, 0).value }
        val failingSchema = object : SqlSchema<QueryResult.Value<Unit>> by PriceCatalogSchema {
            override fun migrate(driver: SqlDriver, oldVersion: Long, newVersion: Long,
                vararg callbacks: AfterVersion): QueryResult.Value<Unit> =
                PriceCatalogSchema.migrate(PriceCatalogMigrationProof.failing(driver), oldVersion, newVersion, *callbacks)
        }
        try {
            val before = openWith(PriceCatalogMigrationProof.legacySchema).use {
                PriceCatalogMigrationProof.populateLegacy(it)
                PriceCatalogMigrationProof.untouchedRows(it)
            }
            assertFails { openWith(failingSchema).close() }
            openWith(PriceCatalogMigrationProof.legacySchema).use {
                PriceCatalogMigrationProof.assertOldPrice(it)
                assertEquals(before, PriceCatalogMigrationProof.untouchedRows(it))
            }
            fun openProduction() = createEncryptedPrototypeDriver(context, key, name,
                enableWalForTesting = true, initializePriceCatalog = true)
            openProduction().use { driver ->
                assertEquals("wal", driver.executeQuery(null, "PRAGMA journal_mode", { cursor ->
                    cursor.next(); QueryResult.Value(cursor.getString(0))
                }, 0).value)
                val db = PrototypeDatabase(driver)
                PriceCatalogMigrationProof.assertReplaced(db)
                assertEquals(withoutPreV22Estimates(before), PriceCatalogMigrationProof.untouchedRows(driver))
                PriceCatalogPersistenceProof.groupsAndParameters(db)
                PriceCatalogP2Proof.run(db)
                PriceCatalogPersistenceProof.removeEverything(db)
                val destination = context.getDatabasePath(restoredName).absolutePath.replace("'", "''")
                driver.execute(null, "VACUUM INTO '$destination'", 0)
            }
            createEncryptedPrototypeDriver(context, key, restoredName, enableWalForTesting = true,
                initializePriceCatalog = true).use { driver ->
                com.andreyceilings.shared.prices.StarterPriceCatalog.initialize(PrototypeDatabase(driver))
                assertEquals(1L, PrototypeDatabase(driver).priceGroupsQueries.selectSeedVersion().executeAsOne())
                assertEquals(0L, PriceRepository(PrototypeDatabase(driver)).count())
                assertTrue(PriceGroupRepository(PrototypeDatabase(driver)).all().isEmpty())
                assertEquals(withoutPreV22Estimates(before), PriceCatalogMigrationProof.untouchedRows(driver))
            }
            openProduction().use { driver ->
                val db = PrototypeDatabase(driver)
                assertEquals(0L, PriceRepository(db).count())
                assertTrue(PriceGroupRepository(db).all().isEmpty())
                assertEquals(withoutPreV22Estimates(before), PriceCatalogMigrationProof.untouchedRows(driver))
            }
        } finally { context.deleteDatabase(name); context.deleteDatabase(restoredName); key.fill(0) }
    }

    @Test fun currentCatalogCrudBackupAndNeverReseeds(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "price-current-crud.db"
        val restoredName = "price-current-restored.db"
        val key = ByteArray(32) { 61 }
        context.deleteDatabase(name); context.deleteDatabase(restoredName)
        try {
            createEncryptedPrototypeDriver(context, key, name, enableWalForTesting = true, initializePriceCatalog = true).use { driver ->
                assertEquals("wal", driver.executeQuery(null, "PRAGMA journal_mode", { cursor -> cursor.next(); QueryResult.Value(cursor.getString(0)) }, 0).value)
                val db = PrototypeDatabase(driver)
                PriceCatalogPersistenceProof.groupsAndParameters(db)
                PriceCatalogP2Proof.run(db)
                PriceCatalogPersistenceProof.removeEverything(db)
                val destination = context.getDatabasePath(restoredName).absolutePath.replace("'", "''")
                driver.execute(null, "VACUUM INTO '$destination'", 0)
            }
            for (fileName in listOf(name, restoredName)) {
                createEncryptedPrototypeDriver(context, key, fileName, enableWalForTesting = true, initializePriceCatalog = true).use { driver ->
                    val db = PrototypeDatabase(driver)
                    com.andreyceilings.shared.prices.StarterPriceCatalog.initialize(db)
                    assertEquals(1L, db.priceGroupsQueries.selectSeedVersion().executeAsOne())
                    assertEquals(0L, PriceRepository(db).count())
                    assertTrue(PriceGroupRepository(db).all().isEmpty())
                    PriceCatalogSchema.verifyStructure(driver)
                }
            }
        } finally { context.deleteDatabase(name); context.deleteDatabase(restoredName); key.fill(0) }
    }

    @Test fun csvRoundTripAndRollbackOnTwoEncryptedWalDatabases(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = "price-csv-source-test.db"
        val target = "price-csv-target-test.db"
        val key = ByteArray(32) { 62 }
        context.deleteDatabase(source)
        context.deleteDatabase(target)
        try {
            createEncryptedPrototypeDriver(context, key, source, enableWalForTesting = true).use { first ->
                createEncryptedPrototypeDriver(context, key, target, enableWalForTesting = true).use { second ->
                    PriceCsvPersistenceProof.run(first, second)
                }
            }
        } finally {
            context.deleteDatabase(source)
            context.deleteDatabase(target)
            key.fill(0)
        }
    }

    @Test fun restoreAdmissionDrainsCsvApplyAndRetiresOldPreview(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "price-csv-restore-test.db"
        val key = ByteArray(32) { 63 }
        context.deleteDatabase(name)
        try {
            val driver = ProductionDatabaseGate.wrap(createEncryptedPrototypeDriver(context, key, name,
                enableWalForTesting = true, initializePriceCatalog = true))
            val database = PrototypeDatabase(driver)
            val gateEntered = CountDownLatch(1)
            val releaseWriter = CountDownLatch(1)
            val restoreWaiting = CountDownLatch(1)
            var pauseNext = false
            var closed = false
            val store = PriceCsvStore(database, { 900 }) { operation ->
                ProductionDatabaseGate.read {
                    if (pauseNext) {
                        gateEntered.countDown()
                        check(releaseWriter.await(10, TimeUnit.SECONDS))
                    }
                    operation()
                }
            }
            try {
                val item = PriceRepository(database).all().single { it.code == "canvas.pvc_matte" }
                val bytes = store.export(setOf(item.groupUuid)).decodeToString().split("\r\n").joinToString("\r\n") { line ->
                    if (line.endsWith(";canvas.pvc_matte")) line.split(';').toMutableList().apply {
                        set(3, "7,00")
                    }.joinToString(";") else line
                }.encodeToByteArray()
                val preview = store.preview(bytes, PriceCsvMode.PRICES_ONLY)
                val stale = store.preview(bytes, PriceCsvMode.PRICES_ONLY)
                pauseNext = true
                val write = async { store.apply(preview) }
                try {
                    withContext(Dispatchers.IO) { check(gateEntered.await(10, TimeUnit.SECONDS)) }
                    val restore = async(Dispatchers.IO) {
                        restoreWaiting.countDown()
                        ProductionDatabaseGate.restore {
                            store.retire()
                            driver.close()
                            closed = true
                        }
                    }
                    withContext(Dispatchers.IO) { check(restoreWaiting.await(10, TimeUnit.SECONDS)) }
                    assertFalse(restore.isCompleted)
                    releaseWriter.countDown()
                    assertEquals(PriceCsvApplyResult.APPLIED, write.await())
                    restore.await()
                    assertEquals(PriceCsvApplyResult.STALE, store.apply(stale))
                } finally {
                    releaseWriter.countDown()
                }
                createEncryptedPrototypeDriver(context, key, name, enableWalForTesting = true).use { reopened ->
                    assertEquals(7.0, PriceRepository(PrototypeDatabase(reopened)).find(item.id)?.price)
                }
            } finally {
                ProductionDatabaseGate.restore { if (!closed) driver.close() }
            }
        } finally {
            context.deleteDatabase(name)
            key.fill(0)
        }
    }

    @Test fun freshProductionCatalogHasExactStarterData(): Unit = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val name = "price-p1-fresh-test.db"
        val key = ByteArray(32) { 62 }
        context.deleteDatabase(name)
        try {
            createEncryptedPrototypeDriver(context, key, name, enableWalForTesting = true,
                initializePriceCatalog = true).use {
                PriceCatalogPersistenceProof.starter(PrototypeDatabase(it))
                PriceNameUniquenessProof.crud(it)
            }
        } finally { context.deleteDatabase(name); key.fill(0) }
    }
}
