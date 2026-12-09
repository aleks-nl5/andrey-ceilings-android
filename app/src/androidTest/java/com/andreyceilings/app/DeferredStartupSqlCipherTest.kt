package com.andreyceilings.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.andreyceilings.shared.db.*
import com.andreyceilings.shared.estimate.FrozenEstimateIntegrityViolation
import com.andreyceilings.shared.estimate.ImmutableEstimateRepository
import org.junit.Test
import kotlin.test.*

/** Disposable encrypted fixture. Never touches the canonical production file/key. */
class DeferredStartupSqlCipherTest {
    @Test fun routineDefersHistoryButDefaultOpenAndExactUseRejectDamage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "startup-audit-mode-proof.db"
        val key = ByteArray(32) { 59 }
        context.deleteDatabase(name)
        try {
            val phases = mutableSetOf<String>()
            val issued = createEncryptedPrototypeDriverObserved(
                context, key, name, true, true, false, PriceCatalogSchema.minimumInstalledVersion,
                { phase, _ -> phases.add(phase) },
                frozenEstimateOpenMode = FrozenEstimateOpenMode.ROUTINE_EXISTING,
            ).use { driver ->
                assertTrue("driver_estimate_contents" in phases)
                assertFalse("driver_estimate_startup_admission" in phases)
                val database = PrototypeDatabase(driver)
                val fixture = LivePricingProof.seed(database)
                ImmutableEstimateRepository(database).saveIndividual(
                    FrozenIndividualEstimateProof.command(database, fixture), 2026, 600
                ).also { saved ->
                    driver.execute(null, "UPDATE estimate_save_receipts SET command = '{}' WHERE revisionUuid = ?", 1) {
                        bindString(0, saved.initialRevisionUuid)
                    }
                }
            }
            phases.clear()
            createEncryptedPrototypeDriverObserved(
                context, key, name, true, true, true, PriceCatalogSchema.minimumInstalledVersion,
                { phase, _ -> phases.add(phase) },
                frozenEstimateOpenMode = FrozenEstimateOpenMode.ROUTINE_EXISTING,
            ).use { driver ->
                assertTrue("driver_estimate_startup_admission" in phases)
                assertFalse("driver_estimate_contents" in phases)
                val database = PrototypeDatabase(driver)
                assertFailsWith<FrozenEstimateIntegrityViolation> {
                    ImmutableEstimateRepository(database).exactIndividual(issued.seriesUuid, issued.initialRevisionUuid)
                }
                assertTrue(database.deferredAuditQueries.isFinanceBlocked().executeAsOne())
            }
            assertFailsWith<EncryptedDatabaseOpenFailure> {
                createEncryptedPrototypeDriver(context, key, name, enableWalForTesting = true,
                    initializePriceCatalog = true, requireExistingSchema = true,
                    minimumExistingVersion = PriceCatalogSchema.minimumInstalledVersion).close()
            }
        } finally {
            key.fill(0)
            context.deleteDatabase(name)
        }
    }

    @Test fun routineRequestStillRunsFullAuditAfterSupportedMigration() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "startup-audit-migration-proof.db"
        val key = ByteArray(32) { 60 }
        context.deleteDatabase(name)
        try {
            createEncryptedPrototypeDriver(context, key, name, enableWalForTesting = true,
                initializePriceCatalog = true).use { driver ->
                driver.execute(null, "DROP TABLE audit_v35_evidence", 0)
                driver.execute(null, "PRAGMA user_version = 34", 0)
                PriceCatalogSchema.verifyStructure(driver, 34)
            }
            val phases = mutableSetOf<String>()
            createEncryptedPrototypeDriverObserved(
                context, key, name, true, true, true, PriceCatalogSchema.minimumInstalledVersion,
                { phase, _ -> phases.add(phase) },
                frozenEstimateOpenMode = FrozenEstimateOpenMode.ROUTINE_EXISTING,
            ).use { driver ->
                assertTrue("driver_estimate_contents" in phases)
                assertFalse("driver_estimate_startup_admission" in phases)
                assertFalse(PrototypeDatabase(driver).deferredAuditQueries.hasPendingEvidence().executeAsOne())
            }
        } finally {
            key.fill(0)
            context.deleteDatabase(name)
        }
    }
}
