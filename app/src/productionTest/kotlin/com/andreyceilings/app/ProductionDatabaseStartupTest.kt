package com.andreyceilings.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.andreyceilings.app.data.db.*
import com.andreyceilings.app.data.security.*
import com.andreyceilings.shared.db.*
import com.andreyceilings.shared.calendar.*
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import com.andreyceilings.shared.measurement.MeasurementEditStore
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.*
import java.io.File

/** Exact singleton/filename/Keystore/WAL path, shared by debug and signed release instrumentation. */
@RunWith(AndroidJUnit4::class)
class ProductionDatabaseStartupTest {
    @Test fun v27FilenameTransitionKeepsCommittedWalAndExistingKey() = filenameTransition(27L)

    @Test fun v28FilenameTransitionKeepsCommittedWalAndExistingKey() = filenameTransition(28L)

    @Test fun v29FilenameTransitionKeepsCommittedWalAndExistingKey() = filenameTransition(29L)

    @Test fun v30FilenameTransitionKeepsCommittedWalAndExistingKey() = filenameTransition(30L)

    @Test fun v31FilenameTransitionKeepsCommittedWalAndExistingKey() = filenameTransition(31L)

    @Test fun v32FilenameTransitionKeepsCommittedWalAndExistingKey() = filenameTransition(32L)

    private fun filenameTransition(version: Long) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val writerName = "filename-transition-writer.db"
        val oldName = "filename-transition-old.db"
        val newName = "filename-transition-new.db"
        val names = listOf(writerName, oldName, newName)
        val key = ByteArray(32) { 37 }
        names.forEach { context.deleteDatabase(it) }
        try {
            createEncryptedPrototypeDriver(context, key, writerName, enableWalForTesting = true, initializePriceCatalog = true).use { driver ->
                installExactSupportedPreviousSchema(driver, version)
                driver.executeQuery(null, "PRAGMA wal_autocheckpoint=0", { c -> c.next(); QueryResult.Value(c.getLong(0)) }, 0).value
                driver.executeQuery(null, "PRAGMA wal_checkpoint(TRUNCATE)", { c -> c.next(); QueryResult.Value(c.getLong(0)) }, 0).value
                ProjectRepository(PrototypeDatabase(driver)).createReturningId(null, "v$version filename proof", createdAt = 900)
                val source = context.getDatabasePath(writerName)
                val old = context.getDatabasePath(oldName)
                val wal = File(source.path + "-wal")
                assertTrue(wal.length() > 32L)
                source.copyTo(old)
                wal.copyTo(File(old.path + "-wal"))
            }
            val old = context.getDatabasePath(oldName)
            val target = context.getDatabasePath(newName)
            val original = old.readBytes()
            target.writeBytes(byteArrayOf(7))
            assertFails { DatabaseFilenameTransition.renameVerified(context, oldName, newName, key) }
            assertContentEquals(original, old.readBytes())
            assertContentEquals(byteArrayOf(7), target.readBytes())
            assertTrue(target.delete())
            assertFails { DatabaseFilenameTransition.renameVerified(context, oldName, newName, ByteArray(32) { 38 }) }
            assertTrue(old.isFile)
            assertFalse(target.exists())
            DatabaseFilenameTransition.renameVerified(context, oldName, newName, key)
            assertFalse(old.exists())
            assertFalse(File(old.path + "-wal").exists())
            assertFalse(File(old.path + "-shm").exists())
            createEncryptedPrototypeDriver(context, key, newName, enableWalForTesting = true, initializePriceCatalog = true,
                requireExistingSchema = true, minimumExistingVersion = PriceCatalogSchema.version).use { driver ->
                assertEquals(1L, driver.executeQuery(null, "SELECT count(*) FROM projects WHERE title='v$version filename proof'", { c ->
                    c.next(); QueryResult.Value(c.getLong(0))
                }, 0).value)
            }
        } finally {
            names.forEach { context.deleteDatabase(it) }
            key.fill(0)
        }
    }

    /** Build the audited previous DDL, not a current database with a forged user_version. */
    private fun installExactSupportedPreviousSchema(driver: app.cash.sqldelight.db.SqlDriver, version: Long) {
        // The portable matrix covers every supported version through current.
        // This helper reconstructs previous schemas; current uses generated DDL.
        require(version in PriceCatalogSchema.minimumPortableRestoreVersion until PriceCatalogSchema.version) {
            "Unsupported previous-schema fixture: v$version (current v${PriceCatalogSchema.version})"
        }
        PrototypeDatabase(driver).transaction {
            removeAuditGenerationSchema(driver)
            if (version >= 32L) PrototypeDatabase.Schema.migrate(driver, 31, version)
            if (version < 31L) driver.execute(null, "DROP TABLE calculator_preferences", 0)
            if (version < 30L) driver.execute(null, "DROP TABLE calendar_sync_rule_intent", 0)
            if (version < 29L) driver.execute(null, "DROP TABLE calendar_portable_intent", 0)
            if (version == 27L) {
                val ddl = driver.executeQuery(null, "SELECT sql FROM sqlite_master WHERE name='calendar_days'", { c ->
                    check(c.next().value); QueryResult.Value(checkNotNull(c.getString(0)))
                }, 0).value
                driver.execute(null, "ALTER TABLE calendar_days RENAME TO previous_calendar_days", 0)
                driver.execute(null, ddl.replace("startSecond != endSecond", "startSecond < endSecond"), 0)
                driver.execute(null, "INSERT INTO calendar_days SELECT * FROM previous_calendar_days", 0)
                driver.execute(null, "DROP TABLE previous_calendar_days", 0)
            }
            driver.execute(null, "PRAGMA user_version = $version", 0)
            PriceCatalogSchema.verifyStructure(driver, version)
            verifyCalendarContents(driver, version)
        }
    }

    @Test fun supportedEncryptedPortableVersionsRestoreCalendarAndCalculatorPreferences() = preserveProduction { context, key ->
        for (version in PriceCatalogSchema.minimumPortableRestoreVersion..PriceCatalogSchema.version) {
            val name = "portable-supported-$version.db"
            context.deleteDatabase(name)
            try {
                val draft = CalendarWorkDraft(LocalDate(2026, 12, 1),
                    WorkSchedule(WorkTimeMode.TIMED, TimeZone.UTC,
                        listOf(WorkDay(0, kotlinx.datetime.LocalTime(9, 0), kotlinx.datetime.LocalTime(10, 0)))),
                    "Supported v$version calendar", "MEASURE")
                val workKey = createEncryptedPrototypeDriver(context, key, name, initializePriceCatalog = true).use { driver ->
                    val database = PrototypeDatabase(driver)
                    ProjectRepository(database).createReturningId(null, "Supported v$version project", createdAt = 900)
                    val work = assertIs<CalendarSaveResult.Saved>(CalendarRepository(database).save(CalendarSave(draft,
                        integration = CalendarWorkIntegration(syncMode = CalendarSyncMode.ON)))).key
                    if (version >= 29L) driver.execute(null,
                        "UPDATE calendar_portable_intent SET remindersRequested=1, busyRequested=0", 0)
                    if (version >= 30L) driver.execute(null,
                        "UPDATE calendar_sync_rule_intent SET suspended=1", 0)
                    if (version >= 31L) database.calculatorPreferencesQueries.setCalculatorPreferences(0, 1, 0)
                    if (version < PriceCatalogSchema.version) installExactSupportedPreviousSchema(driver, version)
                    work
                }
                val source = context.getDatabasePath(name)
                val bytes = source.readBytes()
                try {
                    PortableBackupManager.verifyEncryptedSnapshot(context, source, key)
                    assertContentEquals(bytes, source.readBytes())
                    val contents = PortableBackupPayload.Contents(bytes.copyOf(), key.copyOf())
                    try {
                        val restored = SqlCipherRestoreManager.restore(context, contents)
                        assertEquals(PriceCatalogSchema.version, restored.queryLong("PRAGMA user_version"))
                        assertEquals(draft, CalendarRepository(restored.database).exact(workKey)?.draft)
                        val snapshot = restored.objectsClientsStore.calendar.integrationSnapshot()
                        assertTrue(snapshot.enabledSyncRules().any { it.key == workKey })
                        if (version >= 29L) {
                            assertEquals(true, snapshot.settings.remindersRequested)
                            assertEquals(false, snapshot.settings.busyRequested)
                        }
                        if (version >= 30L) {
                            val rule = snapshot.enabledSyncRules().single { it.key == workKey }
                            assertEquals(true, snapshot.syncRuleIntents[rule])
                            assertFalse(snapshot.managed(checkNotNull(CalendarRepository(restored.database).exact(workKey))))
                        }
                        val preferences = restored.database.calculatorPreferencesQueries.selectCalculatorPreferences().executeAsOneOrNull()
                        if (version < 31L) assertNull(preferences)
                        else {
                            assertNotNull(preferences)
                            assertEquals(0L, preferences.screenDrawing)
                            assertEquals(1L, preferences.pdfDrawing)
                            assertEquals(0L, preferences.detailedText)
                        }
                        assertTrue(restored.checkIntegrity())
                    } finally { contents.database.fill(0); contents.passphrase.fill(0) }
                } finally { bytes.fill(0) }
            } finally { context.deleteDatabase(name) }
        }
    }

    @Test fun freshProductionColdOpenCreatesListsExportsVerifiesAndRestores() = preserveProduction { context,key ->
        replaceClosedProduction(context,null)
        val db=CeilingsDatabase.get(context)
        assertEquals("wal",db.queryText("PRAGMA journal_mode"))
        assertEquals(PriceCatalogSchema.version,db.queryLong("PRAGMA user_version"))
        createAndRoundTrip(context,db)
        CeilingsDatabase.closeAndReset()
        assertTrue(CeilingsDatabase.get(context).clients().count()>0)
        val reopenedKey=DatabaseKeyManager.getOrCreatePassphrase(context)
        try { assertTrue(key.contentEquals(reopenedKey),"Keystore key changed") } finally { reopenedKey.fill(0) }
    }

    // Archived pre-v21 upgrade proof; see CI historical DB policy.
    @org.junit.Ignore("Archived pre-v21 migration proof")
    @Test fun populatedProductionV9AndDeployedV10ColdUpgradeKeepMixedHistoryAndCanCreateAndRestore() = preserveProduction { context,key ->
        for(variant in listOf("v9","v10-final","v10-initial","v11","v12","v13")) {
            val version=when(variant){"v9"->9L;"v11"->11L;"v12"->12L;"v13"->13L;else->10L}
            val schema=when(variant){"v9"->WallAnchorMigrationProof.v9Schema;"v10-initial"->InitialV10MigrationProof.schema;"v11"->LinePlacementMigrationProof.v11Schema;"v12"->AreaFeatureMigrationProof.v12Schema;"v13"->CeilingReceiptMigrationProof.v13Schema;else->WallAnchorMigrationProof.v10Schema}
            val name="production-upgrade-$variant.db";context.deleteDatabase(name)
            try {
                val expected=historical(context,name,key,schema).use { driver ->
                    val f=LegacyWallSeedProof.populate(driver,version==9L)
                    if(version>=10L)LegacyWallSeedProof.decorateV10(driver,f)
                    if(version>=12L)AreaFeatureMigrationProof.populate(driver)
                    if(version==13L)CeilingReceiptMigrationProof.populate(driver)
                    driver.executeQuery(null,"PRAGMA wal_autocheckpoint=0",{c->c.next();QueryResult.Value(c.getLong(0))},0).value
                    ProjectRepository(PrototypeDatabase(driver)).createReturningId(null,"Committed v$version WAL row",createdAt=600)
                    assertEquals("wal",driver.executeQuery(null,"PRAGMA journal_mode",{ c->c.next();QueryResult.Value(c.getString(0)) },0).value)
                    LegacyWallSeedProof.snapshot(driver,version>=10L,expectWallVersionRepair=true)
                }
                replaceClosedProduction(context,context.getDatabasePath(name))
                val upgraded=CeilingsDatabase.get(context)
                assertEquals(context.getDatabasePath(CeilingsDatabase.DATABASE_NAME).absolutePath,upgraded.path)
                assertEquals(PriceCatalogSchema.version,upgraded.queryLong("PRAGMA user_version"))
                assertEquals(withoutPreV22Estimates(expected),LegacyWallSeedProof.snapshot(upgraded.driver,version>=10L))
                assertTrue(EstimateV22MigrationProof.counts(upgraded.driver).values.all { it == 0L },
                    "The v22 upgrade must purge only pre-v22 estimates")
                assertEquals(0L,upgraded.queryLong("SELECT count(*) FROM ceiling_walls WHERE measurementUuid LIKE 'legacy-source-%'"))
                if(version==9L)assertEquals(0L,upgraded.queryLong("SELECT count(*) FROM point_placements WHERE mountingJson!='{}'"))
                else {
                    assertNotNull(PointPlacementRepository(upgraded.database).find("v9-point")!!.mounting.anchor)
                    assertEquals(1L,upgraded.queryLong("SELECT count(*) FROM point_placements WHERE json_extract(mountingJson,'$.unresolved')=1"))
                }
                val reopenedKey=DatabaseKeyManager.getOrCreatePassphrase(context)
                try { assertTrue(key.contentEquals(reopenedKey),"Keystore key changed") } finally { reopenedKey.fill(0) }
                createAndRoundTrip(context,upgraded)
                CeilingsDatabase.closeAndReset()
                assertTrue(CeilingsDatabase.get(context).checkIntegrity())
            } finally {context.deleteDatabase(name)}
        }
    }

    // Archived pre-v21 upgrade proof; see CI historical DB policy.
    @org.junit.Ignore("Archived pre-v21 migration proof")
    @Test fun deployedV19WalPointMoveSurvivesColdUpgradeRollbackAndRestore() = preserveProduction { context, key ->
        val sourceName = "wall-versions-v19.db"
        val rollbackName = "wall-versions-v19-rollback.db"
        val checkpointName = "wall-versions-v19-checkpoint.db"
        val source = context.getDatabasePath(sourceName)
        val image = File(context.cacheDir, "wall-versions-v19-${java.util.UUID.randomUUID()}.db")
        val imageWal = File(image.path + "-wal")
        val schema = WallVersionMigrationProof.v19Schema
        fun open(name: String, target: SqlSchema<QueryResult.Value<Unit>> = schema) =
            historical(context, name, key, target)
        fun installImage(name: String) {
            context.deleteDatabase(name)
            val target = context.getDatabasePath(name)
            image.copyTo(target)
            imageWal.copyTo(File(target.path + "-wal"))
        }
        try {
            context.deleteDatabase(sourceName)
            val evidence = open(sourceName).use { driver ->
                val seed = WallVersionMigrationProof.seed(driver)
                assertEquals(0L, PriceNameUniquenessProof.scalar(driver, "PRAGMA wal_autocheckpoint=0"))
                val checkpoint = driver.executeQuery(null, "PRAGMA wal_checkpoint(TRUNCATE)", { cursor ->
                    check(cursor.next().value)
                    QueryResult.Value(cursor.getLong(0))
                }, 0).value
                assertEquals(0L, checkpoint)
                val evidence = WallVersionMigrationProof.move(driver, seed)
                WallVersionMigrationProof.verify(driver, evidence, migrated = false)
                val wal = File(source.path + "-wal")
                assertTrue(wal.length() > 32, "The committed move must have WAL frames")
                // Capture the quiescent main file and WAL before the last close can checkpoint them.
                // The installed copy has no open handle. SQLite rebuilds its shared-memory index.
                source.copyTo(image)
                wal.copyTo(imageWal)
                evidence
            }
            context.deleteDatabase(checkpointName)
            image.copyTo(context.getDatabasePath(checkpointName))
            open(checkpointName).use { driver ->
                val seed = evidence.seed
                val store = MeasurementEditStore(PrototypeDatabase(driver)) { 0 }
                assertEquals(seed.document, store.load(seed.projectId, seed.document.measurementId))
            }
            installImage(rollbackName)
            var reached = false
            val failing = WallVersionMigrationProof.failingSchema(PriceCatalogSchema, evidence) { reached = true }
            assertFails {
                open(rollbackName, failing).use { driver -> PriceNameUniquenessProof.scalar(driver, "PRAGMA user_version") }
            }
            assertTrue(reached)
            open(rollbackName).use { WallVersionMigrationProof.verify(it, evidence, migrated = false) }

            CeilingsDatabase.withExclusiveRestoreLock {
                CeilingsDatabase.closeAndReset()
                installImage(CeilingsDatabase.DATABASE_NAME)
            }
            fun verify(db: CeilingsDatabase) {
                assertEquals("wal", db.queryText("PRAGMA journal_mode"))
                assertTrue(db.checkIntegrity())
                WallVersionMigrationProof.verify(db.driver, evidence, migrated = true)
                val currentKey = DatabaseKeyManager.getOrCreatePassphrase(context)
                try { assertTrue(key.contentEquals(currentKey), "Keystore key changed") }
                finally { currentKey.fill(0) }
            }
            verify(CeilingsDatabase.get(context))
            CeilingsDatabase.closeAndReset()
            val reopened = CeilingsDatabase.get(context)
            verify(reopened)
            val envelope = PortableBackupManager.create(context, reopened, "wall-version-round-trip".toCharArray())
            try {
                val contents = PortableBackupManager.validate(context, envelope, "wall-version-round-trip".toCharArray())
                try { verify(SqlCipherRestoreManager.restore(context, contents)) }
                finally { contents.database.fill(0); contents.passphrase.fill(0) }
            } finally { envelope.fill(0) }
        } finally {
            listOf(sourceName, rollbackName, checkpointName).forEach { context.deleteDatabase(it) }
            image.delete()
            imageWal.delete()
        }
    }

    @Test fun nullSessionVerifyAndExplicitRecoveryPreserveOldFilesAndKeyAtEveryFailurePoint() = preserveProduction { context,key ->
        val sourceName="null-session-source.db";context.deleteDatabase(sourceName)
        val incomingKey=ByteArray(32){88}
        createEncryptedPrototypeDriver(context,incomingKey,sourceName,initializePriceCatalog=true).use { driver ->
            ProjectRepository(PrototypeDatabase(driver)).createReturningId(null,"Incoming recovery project",createdAt=800)
        }
        val contents=PortableBackupPayload.Contents(context.getDatabasePath(sourceName).readBytes(),incomingKey)
        val payload=PortableBackupPayload.encode(contents.database,contents.passphrase)
        val envelope=try { PortableBackupEnvelope.seal(payload,"recovery-test".toCharArray()) }finally{payload.fill(0)}
        val unavailableSource="unavailable-encrypted-source.db";context.deleteDatabase(unavailableSource)
        val unavailableKey=ByteArray(32){89}
        createEncryptedPrototypeDriver(context,unavailableKey,unavailableSource,initializePriceCatalog=true).use { driver ->
            ProjectRepository(PrototypeDatabase(driver)).createReturningId(null,"Opaque original project",createdAt=801)
        }
        val originalEncryptedImage=context.getDatabasePath(unavailableSource).readBytes()
        val live=context.getDatabasePath(CeilingsDatabase.DATABASE_NAME)
        try {
            for(checkpoint in SqlCipherRestoreManager.RestoreCheckpoint.entries) {
                replaceClosedProduction(context,null)
                // A REAL encrypted image with a different key is unavailable to the production
                // session. Opaque sidecars additionally prove exact closed-file preservation.
                val originals=listOf("","-wal","-shm","-journal").associateWith { suffix ->
                    (if(suffix.isEmpty())originalEncryptedImage else ByteArray(4096+suffix.length) { i -> (i*31+suffix.length).toByte() })
                        .also {File(live.path+suffix).writeBytes(it)}
                }
                assertFails { CeilingsDatabase.get(context) }
                assertContentEquals(originalEncryptedImage,live.readBytes(),"Wrong-key open must not reset/delete the original")
                // A failed SQLCipher open may legitimately inspect/recover files. Preserve the
                // exact CLOSED state at the explicit recovery boundary, not a stale earlier copy.
                val closed=originals.keys.associateWith { suffix -> File(live.path+suffix).takeIf {it.exists()}?.readBytes() }
                val verified=PortableBackupManager.validate(context,envelope,"recovery-test".toCharArray())
                verified.database.fill(0);verified.passphrase.fill(0)
                assertFalse(CeilingsDatabase.hasOpenSession())
                assertFails { SqlCipherRestoreManager.restoreUnavailable(context,contents,confirmed=false) }
                assertFails { SqlCipherRestoreManager.restoreUnavailable(context,contents,confirmed=true) {
                    if(it==checkpoint) throw java.io.IOException("Injected recovery interruption")
                } }
                assertFalse(CeilingsDatabase.hasOpenSession())
                closed.forEach { (suffix,bytes) ->
                    val file=File(live.path+suffix)
                    if(bytes==null)assertFalse(file.exists()) else assertContentEquals(bytes,file.readBytes(),"Original $suffix changed at $checkpoint")
                }
                val current=DatabaseKeyManager.getOrCreatePassphrase(context)
                try {assertTrue(key.contentEquals(current),"Original key was not restored")}finally{current.fill(0)}
                assertNull(DatabaseKeyManager.pendingRawBundle(context))
            }
            val originalFiles=listOf("","-wal","-shm","-journal").associateWith { suffix ->File(live.path+suffix).takeIf {it.exists()}?.readBytes()}
            CeilingsDatabase.withExclusiveRestoreLock {
                val root=RawDatabaseRecovery.root(context)
                val parked=File(context.noBackupFilesDir,"recovery-test-parked-${java.util.UUID.randomUUID()}")
                check(root.renameTo(parked))
                try {
                    root.writeText("Not a recovery directory")
                    assertFails {SqlCipherRestoreManager.restoreUnavailable(context,contents,confirmed=true)}
                    assertNull(DatabaseKeyManager.pendingRawBundle(context))
                    originalFiles.forEach { (suffix,bytes) ->
                        if(bytes==null)assertFalse(File(live.path+suffix).exists()) else assertTrue(bytes.contentEquals(File(live.path+suffix).readBytes()),"A failed archive write changed original files")
                    }
                } finally {check(root.delete());check(parked.renameTo(root))}
            }
            var manifest:File?=null;var originalManifest:ByteArray?=null
            assertFails { SqlCipherRestoreManager.restoreUnavailable(context,contents,confirmed=true) {
                if(it==SqlCipherRestoreManager.RestoreCheckpoint.AFTER_OLD_FILES_REMOVED) {
                    manifest=File(File(RawDatabaseRecovery.root(context),DatabaseKeyManager.pendingRawBundle(context)!!),"manifest")
                    originalManifest=manifest!!.readBytes();manifest!!.writeText("format=1\ndatabase.present=false\n")
                    throw java.io.IOException("Injected damaged recovery metadata")
                }
            } }
            assertNotNull(DatabaseKeyManager.pendingRawBundle(context))
            assertFails {CeilingsDatabase.get(context)}
            assertFalse(live.exists(),"Failed recovery must not silently create an empty database")
            java.io.FileOutputStream(manifest!!).use {it.write(originalManifest!!);it.fd.sync()}
            CeilingsDatabase.withExclusiveRestoreLock { SqlCipherRestoreManager.recoverIfNeeded(context) }
            originalFiles.forEach { (suffix,bytes) ->
                if(bytes==null)assertFalse(File(live.path+suffix).exists()) else assertContentEquals(bytes,File(live.path+suffix).readBytes())
            }
            val restored=SqlCipherRestoreManager.restoreUnavailable(context,contents,confirmed=true)
            assertTrue(restored.checkIntegrity());assertEquals("wal",restored.queryText("PRAGMA journal_mode"))
            val installedKey=DatabaseKeyManager.getOrCreatePassphrase(context)
            try {assertTrue(incomingKey.contentEquals(installedKey),"Incoming key was not installed")}finally{installedKey.fill(0)}
            assertTrue(RawDatabaseRecovery.root(context).listFiles().orEmpty().any {it.name.startsWith("unavailable-")})
        } finally {context.deleteDatabase(sourceName);context.deleteDatabase(unavailableSource);unavailableKey.fill(0)
            originalEncryptedImage.fill(0);envelope.fill(0);contents.database.fill(0);contents.passphrase.fill(0)}
    }

    @Test fun missingWrappedKeyRefusesReplacementAndNeverGeneratesANewKeyOverExistingFiles() = preserveProduction { context,key ->
        val prefs=context.getSharedPreferences("secure_db_key_v1",Context.MODE_PRIVATE)
        val wrapped=DatabaseKeyManager.currentWrappedForRecovery(context)
        val snapshot=PortableBackupManager.createVerifiedSnapshot(context,CeilingsDatabase.get(context))
        val contents=PortableBackupPayload.Contents(snapshot.readBytes(),key.copyOf())
        CeilingsDatabase.closeAndReset()
        val live=context.getDatabasePath(CeilingsDatabase.DATABASE_NAME)
        val original=live.readBytes()
        try {
            assertTrue(prefs.edit().remove("wrapped_passphrase").commit())
            val failure=assertFails {CeilingsDatabase.get(context)}
            assertEquals("DB-KEY",DatabaseStartupDiagnostics.report(failure).code)
            assertFails {SqlCipherRestoreManager.restoreUnavailable(context,contents,confirmed=true)}
            assertTrue(prefs.getString("wrapped_passphrase",null)==null,"A missing key must not be silently replaced")
            assertTrue(original.contentEquals(live.readBytes()),"Existing encrypted bytes changed")
            assertNull(DatabaseKeyManager.pendingRawBundle(context))
        } finally {
            check(prefs.edit().putString("wrapped_passphrase",wrapped).commit())
            snapshot.delete();original.fill(0);contents.database.fill(0);contents.passphrase.fill(0)
        }
    }

    @Test fun physicalCipherCorruptionFailsWithoutDeletingOrRecreatingTheDatabase() = preserveProduction { context,_ ->
        CeilingsDatabase.closeAndReset()
        val live=context.getDatabasePath(CeilingsDatabase.DATABASE_NAME)
        val corrupted=live.readBytes()
        check(corrupted.size>128)
        corrupted[64]=(corrupted[64].toInt() xor 0x55).toByte()
        java.io.FileOutputStream(live).use{it.write(corrupted);it.fd.sync()}
        val failure=assertFails {CeilingsDatabase.get(context)}
        assertTrue(DatabaseStartupDiagnostics.report(failure).code.startsWith("DB-"))
        assertFalse(CeilingsDatabase.hasOpenSession())
        assertTrue(live.isFile && corrupted.contentEquals(live.readBytes()),"A corruption handler deleted or recreated the encrypted original")
        corrupted.fill(0)
    }

    private suspend fun createAndRoundTrip(context:Context,db:CeilingsDatabase) {
        val id=db.clients().insert(ClientEntity(name="Production client"));assertTrue(id>0)
        assertTrue(ProjectRepository(db.database).createReturningId(id,"Production project",createdAt=700)>0)
        LinePlacementProof.run(db.driver)
        val expectedLines=LinePlacementRepository(db.database).all()
        val expected=db.clients().count()
        val calendar = CalendarRepository(db.database)
        val workDraft = CalendarWorkDraft(LocalDate(2026, 12, 1),
            WorkSchedule(WorkTimeMode.DATE_ONLY, TimeZone.UTC, listOf(WorkDay(0))),
            "Production calendar round trip", "MEASURE")
        val workKey = assertIs<CalendarSaveResult.Saved>(calendar.save(CalendarSave(workDraft))).key
        val backedUpGeneration = db.database.auditGenerationQueries.readGlobal().executeAsOne()
        val envelope=PortableBackupManager.create(context,db,"production-round-trip".toCharArray())
        try {
            val contents=PortableBackupManager.validate(context,envelope,"production-round-trip".toCharArray())
            try {
                val work = assertNotNull(calendar.exact(workKey))
                assertTrue(calendar.delete(workKey, work.version, CalendarEditScope.OCCURRENCE))
                assertNull(calendar.exact(workKey))
                val restored=SqlCipherRestoreManager.restore(context,contents)
                val restoredGeneration = restored.database.auditGenerationQueries.readGlobal().executeAsOne()
                assertTrue(backedUpGeneration.replacementEpoch != restoredGeneration.replacementEpoch)
                assertEquals(backedUpGeneration.copy(replacementEpoch = restoredGeneration.replacementEpoch), restoredGeneration)
                assertEquals(expected,restored.clients().count())
                assertEquals(expectedLines,LinePlacementRepository(restored.database).all())
                assertEquals(workDraft, CalendarRepository(restored.database).exact(workKey)?.draft)
            }
            finally{contents.database.fill(0);contents.passphrase.fill(0)}
        } finally {envelope.fill(0)}
    }

    private fun historical(context:Context,name:String,key:ByteArray,schema:SqlSchema<QueryResult.Value<Unit>>) =
        AndroidSqliteDriver(schema,context,name,factory=SupportOpenHelperFactory(key.copyOf(),null,true))

    private fun replaceClosedProduction(context:Context,source:File?) = CeilingsDatabase.withExclusiveRestoreLock {
        CeilingsDatabase.closeAndReset()
        // Test-owned data only. The preserved production fixture is restored in finally.
        context.deleteDatabase(CeilingsDatabase.DATABASE_NAME)
        source?.copyTo(context.getDatabasePath(CeilingsDatabase.DATABASE_NAME))
    }

    private fun preserveProduction(test:suspend (Context,ByteArray)->Unit) = kotlinx.coroutines.runBlocking {
        val context:Context=ApplicationProvider.getApplicationContext()
        val key=DatabaseKeyManager.getOrCreatePassphrase(context)
        val saved=PortableBackupManager.createVerifiedSnapshot(context,CeilingsDatabase.get(context))
        val bytes=saved.readBytes()
        val oldBundles=RawDatabaseRecovery.root(context).listFiles().orEmpty().map{it.name}.toSet()
        var primary:Throwable?=null
        var baselineRestored=false
        try {test(context,key)}catch(failure:Throwable){primary=failure;throw failure}
        finally {
            try {
                CeilingsDatabase.closeAndReset();SqlCipherRestoreManager.recoverIfNeeded(context)
                SqlCipherRestoreManager.restoreUnavailable(context,PortableBackupPayload.Contents(bytes,key),confirmed=true)
                baselineRestored=true
            } catch(cleanup:Throwable){if(primary!=null)primary.addSuppressed(cleanup)else throw cleanup}
            finally {
                val pending=DatabaseKeyManager.pendingRawBundle(context)
                RawDatabaseRecovery.root(context).listFiles().orEmpty().filter{it.name !in oldBundles && it.name!=pending}.forEach{it.deleteRecursively()}
                if(baselineRestored)saved.delete()
                bytes.fill(0);key.fill(0)
            }
        }
    }
}
