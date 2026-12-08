package com.andreyceilings.shared.db

import android.content.Context
import android.os.SystemClock
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.db.AfterVersion
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

class UnsupportedDatabaseVersion(val found: Long, val minimum: Long, val maximum: Long) :
    IllegalStateException("Unsupported database schema version: $found (supported $minimum..$maximum)")

enum class EncryptedDatabaseOpenStage { CREATE, MIGRATE, OPEN, SCHEMA, WAL, CORRUPTION }
class EncryptedDatabaseOpenFailure(val stage: EncryptedDatabaseOpenStage, cause: Throwable,
    val fromVersion: Long? = null, val toVersion: Long? = null) : IllegalStateException("Encrypted database open failed: ${stage.name}", cause)

private inline fun <T> openStep(stage: EncryptedDatabaseOpenStage, block: () -> T): T = try { block() }
catch (failure: Throwable) { if (failure is EncryptedDatabaseOpenFailure) throw failure else throw EncryptedDatabaseOpenFailure(stage,failure) }

/**
 * SQLDelight + SQLCipher driver shared by Android production and isolated
 * instrumentation databases. Production deliberately enables WAL at its
 * single opening boundary; old DELETE-mode databases upgrade on next open.
 *
 * The caller supplies the passphrase; never fall back to plaintext or invent
 * a replacement key on a wrong passphrase. WAL is always verified at open.
 */
fun createEncryptedPrototypeDriver(
    context: Context,
    passphrase: ByteArray,
    databaseName: String = "andrey_ceilings_sqldelight_prototype.db",
    enableWalForTesting: Boolean = false,
    initializePriceCatalog: Boolean = false,
    requireExistingSchema: Boolean = false,
    minimumExistingVersion: Long? = null,
    beforeMigration: ((SqlDriver, Long) -> Unit)? = null
): SqlDriver = createEncryptedPrototypeDriverObserved(
    context, passphrase, databaseName, enableWalForTesting, initializePriceCatalog,
    requireExistingSchema, minimumExistingVersion, phaseObserver = null, beforeMigration = beforeMigration
)

/** FULL is the default for all verification/isolated/migration callers.
 * The production owner may request routine current-schema admission only after
 * excluding recovery and filename transition. Creation and migration always
 * force FULL, independently of the caller's request. */
enum class FrozenEstimateOpenMode { FULL, ROUTINE_EXISTING }

/** Android-only opt-in numeric phase observer. Null in all ordinary builds and callers. */
fun createEncryptedPrototypeDriverObserved(
    context: Context,
    passphrase: ByteArray,
    databaseName: String,
    enableWalForTesting: Boolean,
    initializePriceCatalog: Boolean,
    requireExistingSchema: Boolean,
    minimumExistingVersion: Long?,
    phaseObserver: ((String, Long) -> Unit)?,
    beforeMigration: ((SqlDriver, Long) -> Unit)? = null,
    frozenEstimateOpenMode: FrozenEstimateOpenMode = FrozenEstimateOpenMode.FULL,
): SqlDriver {
    require(passphrase.size == 32) { "Expected a 256-bit database passphrase" }
    require(databaseName.isNotBlank() && '/' !in databaseName && '\\' !in databaseName) {
        "Expected a database filename, not a path"
    }
    timedOpenPhase(phaseObserver, "driver_load_library") { System.loadLibrary("sqlcipher") }
    val schema = if (initializePriceCatalog) PriceCatalogSchema else PrototypeDatabase.Schema
    var createdOrMigrated = false
    val observedSchema = object : SqlSchema<QueryResult.Value<Unit>> by schema {
        override fun create(driver: SqlDriver) = openStep(EncryptedDatabaseOpenStage.CREATE) {
            createdOrMigrated = true
            if (requireExistingSchema && minimumExistingVersion != null) {
                throw UnsupportedDatabaseVersion(0L, minimumExistingVersion, schema.version)
            }
            check(!requireExistingSchema) { "Snapshot does not contain a supported database schema" }
            schema.create(driver)
            if (!initializePriceCatalog) {
                val database = PrototypeDatabase(driver)
                database.workCalendarQueries.seedCalendarTypes()
                database.workCalendarQueries.seedCalendarSettings()
                // Bare-schema databases omit the starter price catalog, not mandatory
                // calendar defaults. Match the v26 invariant on fresh creation only.
                database.calendarIntegrationsQueries.seedIntegrationSettings()
                database.calendarIntegrationsQueries.seedPortableIntent()
            }
            QueryResult.Unit
        }
        override fun migrate(driver: SqlDriver, oldVersion: Long, newVersion: Long, vararg callbacks: AfterVersion): QueryResult.Value<Unit> =
            try {
                if (minimumExistingVersion != null && oldVersion < minimumExistingVersion) {
                    throw UnsupportedDatabaseVersion(oldVersion, minimumExistingVersion, schema.version)
                }
                createdOrMigrated = true
                beforeMigration?.invoke(driver, oldVersion)
                if(oldVersion in 8L..10L)verifyPointPlacementStructure(driver,oldVersion)
                schema.migrate(driver,oldVersion,newVersion,*callbacks)
            }
            catch (failure: Throwable) { throw EncryptedDatabaseOpenFailure(EncryptedDatabaseOpenStage.MIGRATE,failure,oldVersion,newVersion) }
    }
    val driver = timedOpenPhase(phaseObserver, "driver_construct") { AndroidSqliteDriver(
        schema = observedSchema,
        callback = object : AndroidSqliteDriver.Callback(observedSchema) {
            override fun onConfigure(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                super.onConfigure(db)
                db.setForeignKeyConstraintsEnabled(true)
            }

            override fun onDowngrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                if (minimumExistingVersion != null) {
                    throw UnsupportedDatabaseVersion(oldVersion.toLong(), minimumExistingVersion, newVersion.toLong())
                }
                super.onDowngrade(db, oldVersion, newVersion)
            }

            override fun onCorruption(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                // Android's default handler deletes corrupt DB/WAL files. Preserve them for
                // explicit, staged recovery; an open failure must never become an auto-reset.
                throw EncryptedDatabaseOpenFailure(EncryptedDatabaseOpenStage.CORRUPTION,
                    IllegalStateException("Encrypted database corruption reported; original files preserved"))
            }
        },
        // The fourth argument enables SQLCipher's WAL-aware OPEN HELPER,
        // including the correct connection-pool behavior. PRAGMA alone
        // does not activate that pool. Production explicitly opts into WAL
        // at CeilingsDatabase.build; some disposable tests still use DELETE.
        factory = SupportOpenHelperFactory(passphrase.copyOf(), null, enableWalForTesting),
        context = context.applicationContext,
        name = databaseName
    ) }
    try {
        // SQLDelight does not automatically inherit Room's onConfigure() hook.
        timedOpenPhase(phaseObserver, "driver_first_open_foreign_keys_on") {
            openStep(EncryptedDatabaseOpenStage.OPEN) { driver.execute(null, "PRAGMA foreign_keys = ON", 0) }
        }
        val enabled = timedOpenPhase(phaseObserver, "driver_foreign_keys_verify") { driver.executeQuery(null, "PRAGMA foreign_keys",
            { cursor -> QueryResult.Value(if (cursor.next().value) cursor.getLong(0) else null) },
            0
        ).value }
        check(enabled == 1L) { "Encrypted Android SQLDelight database must enforce foreign keys" }
        // Fail closed on an existing file with the wrong key, before app repositories start.
        timedOpenPhase(phaseObserver, "driver_master_read") { driver.executeQuery(null, "SELECT count(*) FROM sqlite_master",
            { cursor -> QueryResult.Value(if (cursor.next().value) cursor.getLong(0) else null) },
            0
        ).value }
        openStep(EncryptedDatabaseOpenStage.SCHEMA) {
            timedOpenPhase(phaseObserver, "driver_schema_structure") { PriceCatalogSchema.verifyStructure(driver) }
            val routine = frozenEstimateOpenMode == FrozenEstimateOpenMode.ROUTINE_EXISTING &&
                requireExistingSchema && initializePriceCatalog && enableWalForTesting &&
                beforeMigration == null && !createdOrMigrated &&
                driver.executeQuery(null, "PRAGMA user_version", { cursor ->
                    QueryResult.Value(if (cursor.next().value) cursor.getLong(0) else null)
                }, 0).value == PriceCatalogSchema.version
            if (routine) {
                // Keep mandatory relational/FK and active settings validation. Only
                // historical payload/receipt traversal moves to the resumable audit.
                timedOpenPhase(phaseObserver, "driver_estimate_startup_admission") {
                    verifyFrozenEstimateStartupAdmission(driver)
                }
            } else {
                timedOpenPhase(phaseObserver, "driver_estimate_contents") {
                    verifyFrozenEstimateContents(driver, PriceCatalogSchema.version)
                }
            }
            timedOpenPhase(phaseObserver, "driver_calendar_contents") { verifyCalendarContents(driver) }
        }
        if (enableWalForTesting) {
            // A manual PRAGMA journal_mode=WAL does not enable SQLCipher's
            // WAL-aware open-helper pool. The mode MUST already be WAL on
            // every open, including production, or fail closed without
            // returning a DB handle to the app.
            val journalMode = timedOpenPhase(phaseObserver, "driver_wal_verify") { driver.executeQuery(null, "PRAGMA journal_mode",
                { cursor -> QueryResult.Value(
                    if (cursor.next().value) cursor.getString(0) else null
                ) },
                0
            ).value?.lowercase() }
            openStep(EncryptedDatabaseOpenStage.WAL) { check(journalMode == "wal") {
                "SQLCipher WAL helper failed to enable WAL (journal_mode=$journalMode)"
            } }
        }
        return driver
    } catch (failure: Throwable) {
        try {
            driver.close()
        } catch (closeFailure: Throwable) {
            failure.addSuppressed(closeFailure)
        }
        throw failure
    }
}

/** Successful phase duration only; does not change validation or failure ordering. */
private inline fun <T> timedOpenPhase(noinline observer: ((String, Long) -> Unit)?, name: String, block: () -> T): T {
    if (observer == null) return block()
    val started = SystemClock.elapsedRealtime()
    val result = block()
    observer(name, SystemClock.elapsedRealtime() - started)
    return result
}
