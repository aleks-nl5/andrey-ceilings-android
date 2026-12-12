package com.libellaro.app.data.db

import com.libellaro.app.activation.AndroidActivationRuntime
import android.content.Context
import com.libellaro.app.StartupPerfCapture
import com.libellaro.app.calendar.AndroidSystemCalendar
import com.libellaro.app.calendar.CalendarDeviceState
import com.libellaro.app.calendar.CalendarReminderRuntime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.cash.sqldelight.Query
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import com.libellaro.app.data.security.DatabaseKeyManager
import com.libellaro.shared.db.ClientRepository
import com.libellaro.shared.db.ProjectRepository
import com.libellaro.shared.db.MeasurementRepository
import com.libellaro.shared.db.PriceRepository
import com.libellaro.shared.db.EstimateRepository
import com.libellaro.shared.estimate.ImmutableEstimateRepository
import com.libellaro.shared.db.PrototypeDatabase
import com.libellaro.shared.db.createEncryptedPrototypeDriver
import com.libellaro.shared.db.createEncryptedPrototypeDriverObserved
import com.libellaro.shared.db.FrozenEstimateOpenMode
import com.libellaro.shared.db.DeferredAuditPhase
import java.io.Closeable
import java.io.File

/**
 * Android SQLDelight entry point. No Room compatibility database/driver facade.
 * The v27 filename transition runs once before publishing a production session.
 */
internal class CeilingsDatabase private constructor(
    internal val driver: SqlDriver,
    internal val path: String,
    private val activationPermit: Long? = null,
) : Closeable {
    internal val database = PrototypeDatabase(driver)
    internal val quickCalculator = com.libellaro.shared.calculator.QuickCalculatorStore(database)
    internal val priceCsv = com.libellaro.shared.prices.PriceCsvStore(
        database, System::currentTimeMillis, ProductionDatabaseGate::read
    )
    internal val documentSettings = com.libellaro.shared.settings.DocumentSettingsStore(database)
    // Unlocked-session lifetime: retain in-flight shared edits across Activity recreation.
    internal val objectsClientsStore = com.libellaro.shared.objects.ObjectsClientsStore(database, System::currentTimeMillis, ProductionDatabaseGate::read)
    // One coordinator/runner per actual encrypted session, including a cold worker.
    internal val deferredAudit by lazy { objectsClientsStore.createDeferredAudit(driver) }
    private val clientDao = ClientDao(ClientRepository(database))
    private val projectDao = ProjectDao(ProjectRepository(database))
    private val measurementDao = RoomMeasurementDao(MeasurementRepository(database))
    private val priceDao = PriceItemDao(PriceRepository(database))
    private val estimateDao = EstimateDao(EstimateRepository(database))
    private val numberingSettingsDao = EstimateNumberSettingsDao(ImmutableEstimateRepository(database))

    fun clients() = clientDao
    fun projects() = projectDao
    fun measurements() = measurementDao
    fun priceItems() = priceDao
    fun estimates() = estimateDao

    /** Same active series count as the dashboard/registry; versions and tombstones are not extra estimates. */
    fun activeEstimateCount(): Long = database.registryQueries.dashboardQuoteCounts().executeAsOne()
        .let { it.individualCount + it.consolidatedCount }
    fun estimateNumberSettings() = numberingSettingsDao

    val changeTracker = SqlDelightChangeTracker(database)
    // Written/read only under the singleton monitor; null for ordinary builds.
    private var startupBuildSnapshot: StartupPerfCapture.DbBuildSnapshot? = null

    private fun watchCalendarIntegrations(context: Context) {
        // This subscription follows the encrypted session, including background writers.
        objectsClientsStore.calendar.observeIntegrationChanges {
            withContext(Dispatchers.IO) {
                val state = CalendarDeviceState(context)
                // Schedule the durable retry before either immediate native effect.
                if (state.destination != null) runCatching { AndroidSystemCalendar.enqueue(context) }
                if (state.remindersRequested || state.visible.isNotEmpty()) {
                    // Schedule independently before refreshing sensitive notifications immediately.
                    runCatching { CalendarReminderRuntime.enqueue(context) }
                    try {
                        CalendarReminderRuntime.reconcile(context)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // The runtime already redacted the failing projection; WorkManager retries.
                    }
                }
                if (state.destination != null && !state.paused) {
                    try {
                        AndroidSystemCalendar(context).reconcile()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // Reconciliation records its own generation-scoped result.
                        // The durable worker was already enqueued above.
                    }
                }
            }
        }
    }

    @Volatile private var retired = false

    override fun close() {
        retired = true
        AndroidDeferredAudit.retired(this, INSTANCE === this)
        quickCalculator.retire()
        priceCsv.retire()
        // The production restore gate has drained every outer pricing transaction before this call.
        kotlinx.coroutines.runBlocking { objectsClientsStore.measurementDetails.elements.closePricingReads() }
        objectsClientsStore.measurementEdit.closePointReads()
        objectsClientsStore.closeCalendar()
        objectsClientsStore.closeProjectReads()
        changeTracker.close()
        driver.close()
    }

    internal fun execute(sql: String) { driver.execute(null, sql, 0) }

    /**
     * Consistent SQLCipher snapshot across concurrent commits, including WAL pages.
     * Never copy the live .db file or delete its -wal/-shm files to make a backup.
     * Caller must verify the resulting SQLCipher file and remove it when finished.
     */
    internal fun writeConsistentEncryptedSnapshot(destination: File) {
        val source = File(path)
        check(source.isFile && source.length() > 16L) {
            "Зашифрована БД відсутня або порожня."
        }
        check(source.canonicalFile != destination.canonicalFile) {
            "Не можна перезаписати робочу БД резервною копією."
        }
        check(destination.parentFile?.isDirectory == true && !destination.exists()) {
            "Для знімка потрібен новий файл у наявній папці."
        }
        try {
            // VACUUM INTO uses SQLCipher's live connection and creates a coherent
            // database image. Never run it inside a write transaction.
            val escaped = destination.absolutePath.replace("'", "''")
            execute("VACUUM INTO '$escaped'")
            check(destination.isFile && destination.length() > 16L) {
                "Не вдалося створити консистентний знімок БД."
            }
        } catch (failure: Throwable) {
            destination.delete()
            throw failure
        }
    }

    fun queryLong(sql: String): Long? = driver.executeQuery(null, sql, { cursor ->
        QueryResult.Value(if (cursor.next().value) cursor.getLong(0) else null)
    }, 0).value

    fun queryText(sql: String): String? = driver.executeQuery(null, sql, { cursor ->
        QueryResult.Value(if (cursor.next().value) cursor.getString(0) else null)
    }, 0).value

    data class WalCheckpoint(val busy: Long, val frames: Long, val checkpointed: Long) {
        val complete get() = busy == 0L && (frames < 0L || checkpointed >= frames)
    }

    enum class WalMode { PASSIVE, FULL }

    /**
     * Read-only diagnostics of this connection's effective SQLite/SQLCipher
     * settings and on-disk files. Do not change any PRAGMA here: Android's
     * WAL-aware helper owns connection initialization and checkpoint policy.
     */
    data class WalDiagnostics(
        val journalMode: String,
        val busyTimeoutMs: Long,
        val autoCheckpointPages: Long,
        val synchronousMode: Long,
        val pageSizeBytes: Long,
        val databaseBytes: Long,
        val walBytes: Long,
        val shmBytes: Long
    ) {
        val autoCheckpointApproxBytes: Long?
            get() = if (autoCheckpointPages > 0L && pageSizeBytes > 0L &&
                autoCheckpointPages <= Long.MAX_VALUE / pageSizeBytes) {
                autoCheckpointPages * pageSizeBytes
            } else null
    }

    fun walDiagnostics(): WalDiagnostics {
        val file = File(path)
        fun physicalBytes(path: File): Long =
            if (path.isFile) path.length().coerceAtLeast(0L) else 0L
        return WalDiagnostics(
            journalMode = queryText("PRAGMA journal_mode") ?: "невідомо",
            busyTimeoutMs = queryLong("PRAGMA busy_timeout") ?: -1L,
            autoCheckpointPages = queryLong("PRAGMA wal_autocheckpoint") ?: -1L,
            synchronousMode = queryLong("PRAGMA synchronous") ?: -1L,
            pageSizeBytes = queryLong("PRAGMA page_size") ?: -1L,
            databaseBytes = physicalBytes(file),
            walBytes = physicalBytes(File("$path-wal")),
            shmBytes = physicalBytes(File("$path-shm"))
        )
    }

    fun checkpoint(mode: WalMode): WalCheckpoint = driver.executeQuery(
        null, "PRAGMA wal_checkpoint(${mode.name})", { cursor ->
            check(cursor.next().value) { "SQLite did not return a WAL checkpoint result" }
            QueryResult.Value(WalCheckpoint(
                cursor.getLong(0) ?: -1L,
                cursor.getLong(1) ?: -1L,
                cursor.getLong(2) ?: -1L
            ))
        }, 0
    ).value

    fun checkIntegrity(): Boolean =
        queryText("PRAGMA integrity_check").equals("ok", ignoreCase = true)

    companion object {
        const val DATABASE_NAME = "libellaro.db"
        internal const val PREVIOUS_DATABASE_NAME = "andrey_ceilings_sqldelight_v2.db"
        const val LEGACY_DATABASE_NAME = "andrey_ceilings_secure.db"

        @Volatile private var INSTANCE: CeilingsDatabase? = null
        // Mutating callers hold the restore gate. A volatile read avoids taking the
        // singleton monitor while crash recovery already owns its own monitor.
        internal fun hasOpenSession(): Boolean = INSTANCE != null

        /** Identity only: callers performing effects must also hold the production gate. */
        internal fun isCurrentSession(database: CeilingsDatabase): Boolean =
            INSTANCE === database && !database.retired && AndroidActivationRuntime.acceptsPermit(database.activationPermit)

        fun get(context: Context): CeilingsDatabase = get(context, requireExisting = false, purpose = StartupDatabaseOpenPurpose.VERIFIED)

        internal fun getForStartup(context: Context): CeilingsDatabase =
            get(context, requireExisting = false, purpose = StartupDatabaseOpenPurpose.FOREGROUND)

        /** Native calendar/backup effects also open the ordinary live database.
         * They may win the process-start race; only the same current canonical
         * schema can defer history. Their existing exceptional open/recovery
         * behavior remains FULL, and backup still verifies its private image.
         * Keep reminder delivery while the device is locked (user storage must
         * be unlocked as before); the audit worker has its own stricter gate.
         */
        internal fun getForNativeEffect(context: Context, purpose: StartupDatabaseOpenPurpose): CeilingsDatabase =
            ProductionDatabaseGate.read {
                require(purpose.nativeEffect)
                val database = get(context, requireExisting = false, purpose = purpose)
                check(isCurrentSession(database)) { "Native effect database session changed" }
                // A background component may be the only owner in this process.
                // Register its deferred audit before returning even without an Activity.
                if (AndroidDeferredAudit.auditFor(database) == null)
                    checkNotNull(AndroidDeferredAudit.admitted(context.applicationContext, database))
                database
            }

        /** Reuse the normal verified open path, but never create/rename a missing DB
         * or key from a restarted audit worker. Future app-lock admission belongs here.
         */
        internal fun openExistingForAudit(context: Context): CeilingsDatabase? = ProductionDatabaseGate.read {
            if (!AndroidActivationRuntime.allowsEntry(context)) return@read null
            if (!AndroidDeferredAudit.allowsColdOpen()) return@read null
            synchronized(this) {
                if (!AndroidDeferredAudit.deviceAllowsColdAudit(context) ||
                    com.libellaro.app.data.security.SqlCipherRestoreManager.installing ||
                    com.libellaro.app.data.security.SqlCipherRestoreManager.hasPendingRecovery(context)) return@synchronized null
                INSTANCE?.let { return@synchronized it.takeIf(::isCurrentSession) }
                if (DatabaseFilenameTransition.activeName(context) != DATABASE_NAME ||
                    !context.getDatabasePath(DATABASE_NAME).let { it.isFile && it.length() > 16L } ||
                    !DatabaseKeyManager.existingKeyAvailableForAudit(context)) return@synchronized null
                get(context, requireExisting = true, purpose = StartupDatabaseOpenPurpose.COLD_AUDIT)
            }
        }

        private fun get(context: Context, requireExisting: Boolean, purpose: StartupDatabaseOpenPurpose): CeilingsDatabase {
            val gateStarted = StartupPerfCapture.dbClock()
            return ProductionDatabaseGate.read {
                StartupPerfCapture.dbDuration("db_gate_wait", gateStarted)
                // Check after acquiring the restore gate, including reuse of
                // a warm singleton; do not admit based on pre-wait verification.
                AndroidActivationRuntime.requireEntry(context)
                val permit = AndroidActivationRuntime.currentPermit()
                val monitorStarted = StartupPerfCapture.dbClock()
                synchronized(this) {
                    StartupPerfCapture.dbDuration("db_singleton_wait", monitorStarted)
                    val existing = INSTANCE
                    if (existing != null && !isCurrentSession(existing))
                        throw com.libellaro.app.activation.ActivationRequiredException()
                    val result = existing ?: run {
                        val timing = StartupPerfCapture.newDbBuildTiming(purpose)
                        build(context.applicationContext, timing, requireExisting, purpose, permit).also {
                            INSTANCE = it
                            val watchStarted = timing?.clock()
                            it.watchCalendarIntegrations(context.applicationContext)
                            timing?.duration("db_calendar_watch_setup", watchStarted)
                            it.startupBuildSnapshot = timing?.finish()
                        }
                    }
                    StartupPerfCapture.dbAccess(existing != null, result.startupBuildSnapshot)
                    result
                }
            }
        }

        /**
         * Quiesce the production driver before replacing DB/WAL/SHM files.
         * Acquire the gate BEFORE the singleton monitor in every path, so
         * readers cannot deadlock an import while opening the database.
         */
        internal fun <T> withExclusiveRestoreLock(action: () -> T): T =
            ProductionDatabaseGate.restore { synchronized(this) { action() } }

        /**
         * Only for instrumentation tests. Does not open the user's live database.
         * The caller must delete the isolated file after the session is closed.
         */
        internal fun openIsolatedForTesting(
            context: Context, filename: String, key: ByteArray,
            enableWalForTesting: Boolean = false
        ): CeilingsDatabase {
            require(filename.startsWith("sqldelight_test_") && filename.endsWith(".db"))
            val driver = createEncryptedPrototypeDriver(context, key, filename, enableWalForTesting)
            return CeilingsDatabase(driver, context.getDatabasePath(filename).absolutePath)
        }

        /** Only on explicit foreground admission, after old UI has been discarded.
         * Do not upgrade a held read lock; drain the existing restore/transaction gate.
         * No files, device key, license or recovery marker are deleted.
         */
        internal fun retireRevokedSession() {
            if (!AndroidActivationRuntime.required ||
                INSTANCE?.let { !AndroidActivationRuntime.acceptsPermit(it.activationPermit) } != true) return
            ProductionDatabaseGate.restore {
                synchronized(this) {
                    INSTANCE?.takeUnless { AndroidActivationRuntime.acceptsPermit(it.activationPermit) }?.let {
                        it.close()
                        INSTANCE = null
                    }
                }
            }
        }

        fun closeAndReset() = ProductionDatabaseGate.restore {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }

        private fun build(context: Context, timing: StartupPerfCapture.DbBuildTiming?, requireExisting: Boolean,
            purpose: StartupDatabaseOpenPurpose, permit: Long?): CeilingsDatabase {
            val recoveryStarted = timing?.clock()
            val exceptionalRecovery = com.libellaro.app.data.security.SqlCipherRestoreManager.installing ||
                com.libellaro.app.data.security.SqlCipherRestoreManager.hasPendingRecovery(context)
            // On an interrupted restore, never open or create an empty live DB.
            if (!com.libellaro.app.data.security.SqlCipherRestoreManager.installing) {
                try { com.libellaro.app.data.security.SqlCipherRestoreManager.recoverIfNeeded(context) }
                catch (failure: Throwable) { throw DatabaseStartupFailure(DatabaseStartupFailure.Stage.RECOVERY,failure) }
            }
            timing?.duration("db_recovery", recoveryStarted)
            // Evaluate before prepare() can pin/rename/create the canonical filename.
            val routineCandidate = purpose.ordinaryLive && !exceptionalRecovery &&
                DatabaseFilenameTransition.isCanonicalExisting(context)
            val keyStarted = timing?.clock()
            val key = try { DatabaseKeyManager.getOrCreatePassphrase(context) }
                catch (failure: Throwable) { throw DatabaseStartupFailure(DatabaseStartupFailure.Stage.KEY,failure) }
            try {
                timing?.duration("db_key", keyStarted)
                val filenameStarted = timing?.clock()
                val name = try {
                    if (com.libellaro.app.data.security.SqlCipherRestoreManager.installing)
                        DatabaseFilenameTransition.activeName(context)
                    else DatabaseFilenameTransition.prepare(context, key)
                } catch (failure: Throwable) {
                    throw DatabaseStartupFailure(DatabaseStartupFailure.Stage.RECOVERY, failure)
                }
                timing?.duration("db_filename", filenameStarted)
                val live = context.getDatabasePath(name)
                if (requireExisting) check(live.isFile && live.length() > 16L) { "Existing audit database required" }
                // PR #29: switch only the Android production SQLCipher
                // opening boundary from DELETE to WAL; the helper configures
                // WAL-aware connections and verifies journal_mode=wal before
                // returning. Existing encrypted DELETE databases switch in
                // place without copying, rekeying or changing SQLDelight schema.
                // The 'ForTesting' option name is historical; the same verified
                // helper now powers WAL in this production entry point.
                val driverStarted = timing?.clock()
                val driver = ProductionDatabaseGate.wrap(
                    createEncryptedPrototypeDriverObserved(
                        context, key, name, enableWalForTesting = true, initializePriceCatalog = true,
                        requireExistingSchema = requireExisting || live.exists(),
                        minimumExistingVersion = com.libellaro.shared.db.PriceCatalogSchema.minimumInstalledVersion,
                        phaseObserver = timing?.let { capture -> capture::record },
                        frozenEstimateOpenMode = startupFrozenEstimateOpenMode(purpose, routineCandidate, exceptionalRecovery)
                    ),
                    admitted = if (permit == null) null else ({ AndroidActivationRuntime.acceptsPermit(permit) })
                )
                return try {
                    timing?.duration("db_driver_open_schema_wal", driverStarted)
                    val sessionStarted = timing?.clock()
                    val result = CeilingsDatabase(driver, live.absolutePath, permit)
                    // Never silently fall back to DELETE after a restore or
                    // cold start. The shared open helper performs the same
                    // check before this production wrapper is constructed.
                    check(result.queryText("PRAGMA journal_mode")?.lowercase() == "wal") {
                        "Робоча SQLCipher БД не перейшла у WAL."
                    }
                    check((result.queryLong("SELECT count(*) FROM sqlite_master") ?: 0L) > 0L)
                    timing?.duration("db_session_verify", sessionStarted)
                    val admissionStarted = timing?.clock()
                    // Before INSTANCE or calendar watchers are published, prove the
                    // durable restriction/evidence status is readable. A confirmed
                    // restriction permits maintenance only; an unreadable status
                    // fails open admission entirely (no business handle).
                    val admission = result.deferredAudit.readStatusForAdmission()
                    check(admission.phase != DeferredAuditPhase.UNAVAILABLE) { "Database integrity admission unavailable" }
                    timing?.duration("db_integrity_admission", admissionStarted)
                    if (!AndroidActivationRuntime.acceptsPermit(permit))
                        throw com.libellaro.app.activation.ActivationRequiredException()
                    result
                } catch (failure: Throwable) {
                    try {driver.close()}catch(closeFailure:Throwable){failure.addSuppressed(closeFailure)}
                    throw DatabaseStartupFailure(DatabaseStartupFailure.Stage.SESSION,failure)
                }
            } finally {
                key.fill(0)
            }
        }
    }
}

internal class SqlDelightChangeTracker(private val database: PrototypeDatabase) : Closeable {
    abstract class Observer(vararg val tables: String) {
        abstract fun onInvalidated(tables: Set<String>)
    }

    private val observers = linkedMapOf<Observer, List<Pair<Query<*>, Query.Listener>>>()
    private val queries = mapOf(
        "clients" to database.businessSchemaQueries.selectClients(),
        "projects" to database.businessSchemaQueries.selectProjects(),
        "room_measurements" to database.businessSchemaQueries.selectAllMeasurements(),
        "price_items" to database.businessSchemaQueries.selectPriceItems(),
        "estimates" to database.businessSchemaQueries.selectAllEstimates(),
        "calendar" to database.workCalendarQueries.observeCalendar()
    )

    @Synchronized fun addObserver(observer: Observer) {
        if (observers.containsKey(observer)) return
        observers[observer] = observer.tables.mapNotNull { table ->
            queries[table]?.let { query ->
                val listener = Query.Listener { observer.onInvalidated(setOf(table)) }
                query.addListener(listener)
                query to listener
            }
        }
    }

    @Synchronized fun removeObserver(observer: Observer) {
        observers.remove(observer)?.forEach { (query, listener) -> query.removeListener(listener) }
    }

    @Synchronized override fun close() {
        observers.keys.toList().forEach(::removeObserver)
    }
}
