package com.andreyceilings.shared.db

import app.cash.sqldelight.db.*
import com.yet.sqlcipher.*
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.*

/** Isolated Simulator SQLCipher contract; this is not a runnable iOS host. */
class PriceCatalogIosCipherTest {
    // Archived pre-v21 upgrade proof; see CI historical DB policy.
    @kotlin.test.Ignore
    @Test fun encryptedV5UnicodeUpgradeCollisionsAndInterruptedBackfill(): Unit = runBlocking {
        val factory = NativeSqlCipherDriverFactory()
        for (scenario in listOf("ok", "group", "item", "empty", "interrupted")) {
            val name = "price-names-$scenario-${Random.nextLong()}.db"
            val config = SqlCipherConfig(name = name, key = SqlCipherKey { ByteArray(32) { 56 } }, recovery = SqlCipherRecovery.Fail)
            try {
                PriceNameMigrationProof.lifecycle(scenario, IosPriceCatalogSchema) { factory.create(it, config) }
            } finally { factory.deleteDatabase(name) }
        }
    }

    // Archived pre-v21 upgrade proof; see CI historical DB policy.
    @kotlin.test.Ignore
    @Test fun encryptedV4MigrationAndDeletedCatalogReopen(): Unit = runBlocking {
        val factory = NativeSqlCipherDriverFactory()
        val name = "price-p1-ios-${Random.nextLong()}.db"
        val config = SqlCipherConfig(name = name, key = SqlCipherKey { ByteArray(32) { 59 } }, recovery = SqlCipherRecovery.Fail)
        var phase = "create v4 fixture"
        try {
            val old = factory.create(PriceCatalogMigrationProof.legacySchema, config)
            val before = try {
                phase = "populate v4 fixture"
                PriceCatalogMigrationProof.populateLegacy(old)
                PriceCatalogMigrationProof.untouchedRows(old)
            } finally { old.close() }
            phase = "rollback inside SQLiter upgrade callback"
            val failingSchema = object : SqlSchema<QueryResult.Value<Unit>> by IosPriceCatalogSchema {
                override fun migrate(driver: SqlDriver, oldVersion: Long, newVersion: Long,
                    vararg callbacks: AfterVersion) = PriceCatalogSchema.migrateInTransaction(
                        PriceCatalogMigrationProof.failing(driver), oldVersion, newVersion, *callbacks)
            }
            assertFails { factory.create(failingSchema, config).close() }
            val afterFailure = factory.create(PriceCatalogMigrationProof.legacySchema, config)
            try {
                PriceCatalogMigrationProof.assertOldPrice(afterFailure)
                assertEquals(before, PriceCatalogMigrationProof.untouchedRows(afterFailure))
            } finally { afterFailure.close() }
            phase = "successful upgrade callback"
            val migrated = factory.create(IosPriceCatalogSchema, config)
            try {
                val db = PrototypeDatabase(migrated)
                PriceCatalogMigrationProof.assertReplaced(db)
                assertEquals(withoutPreV22Estimates(before), PriceCatalogMigrationProof.untouchedRows(migrated))
                phase = "group/item CRUD"
                PriceCatalogPersistenceProof.groupsAndParameters(db)
                PriceCatalogP2Proof.run(db)
                PriceCatalogPersistenceProof.removeEverything(db)
            } finally { migrated.close() }
            phase = "reopen deleted catalog"
            val reopened = factory.create(IosPriceCatalogSchema, config)
            try {
                assertEquals(0L, PriceRepository(PrototypeDatabase(reopened)).count())
                assertTrue(PriceGroupRepository(PrototypeDatabase(reopened)).all().isEmpty())
                assertEquals(withoutPreV22Estimates(before), PriceCatalogMigrationProof.untouchedRows(reopened))
            } finally { reopened.close() }
        } catch (failure: Throwable) {
            throw AssertionError("P1 iOS [$phase]: ${failure.message}", failure)
        } finally { factory.deleteDatabase(name) }
    }

    @Test fun currentEncryptedCatalogCrudAndDeletedCatalogReopen(): Unit = runBlocking {
        val factory = NativeSqlCipherDriverFactory()
        val name = "price-current-ios-${Random.nextLong()}.db"
        val config = SqlCipherConfig(name = name, key = SqlCipherKey { ByteArray(32) { 59 } }, recovery = SqlCipherRecovery.Fail)
        try {
            val driver = factory.create(IosPriceCatalogSchema, config)
            try {
                val db = PrototypeDatabase(driver)
                PriceCatalogPersistenceProof.groupsAndParameters(db)
                PriceCatalogP2Proof.run(db)
                PriceCatalogPersistenceProof.removeEverything(db)
            } finally { driver.close() }
            val reopened = factory.create(IosPriceCatalogSchema, config)
            try {
                com.andreyceilings.shared.prices.StarterPriceCatalog.initialize(PrototypeDatabase(reopened))
                assertEquals(0L, PriceRepository(PrototypeDatabase(reopened)).count())
                assertTrue(PriceGroupRepository(PrototypeDatabase(reopened)).all().isEmpty())
                PriceCatalogSchema.verifyStructure(reopened)
            } finally { reopened.close() }
        } finally { factory.deleteDatabase(name) }
    }

    @Test fun csvRoundTripAndRollbackOnTwoEncryptedDatabases(): Unit = runBlocking {
        val factory = NativeSqlCipherDriverFactory()
        val source = "price-csv-source-${Random.nextLong()}.db"
        val target = "price-csv-target-${Random.nextLong()}.db"
        fun configuration(name: String) = SqlCipherConfig(name = name,
            key = SqlCipherKey { ByteArray(32) { 59 } }, recovery = SqlCipherRecovery.Fail)
        try {
            factory.create(IosPriceCatalogSchema, configuration(source)).use { first ->
                factory.create(IosPriceCatalogSchema, configuration(target)).use { second ->
                    PriceCsvPersistenceProof.run(first, second)
                }
            }
        } finally {
            factory.deleteDatabase(source)
            factory.deleteDatabase(target)
        }
    }

    @Test fun freshCatalogUsesTheSameSharedSeed(): Unit = runBlocking {
        val factory = NativeSqlCipherDriverFactory()
        val name = "price-p1-ios-fresh-${Random.nextLong()}.db"
        try {
            val driver = factory.create(IosPriceCatalogSchema, SqlCipherConfig(name = name,
                key = SqlCipherKey { ByteArray(32) { 60 } }, recovery = SqlCipherRecovery.Fail))
            try {
                PriceCatalogPersistenceProof.starter(PrototypeDatabase(driver))
                PriceNameUniquenessProof.crud(driver)
            }
            finally { driver.close() }
        } finally { factory.deleteDatabase(name) }
    }
}
