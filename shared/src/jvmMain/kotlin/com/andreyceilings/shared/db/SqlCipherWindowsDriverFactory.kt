package com.andreyceilings.shared.db

import app.cash.sqldelight.Query
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import app.cash.sqldelight.driver.jdbc.JdbcCursor
import app.cash.sqldelight.driver.jdbc.JdbcDriver
import app.cash.sqldelight.driver.jdbc.JdbcPreparedStatement
import io.github.s0d3s.sqlcipher_multiplatform_jdbc.SqlCipherJdbcProperties
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException
import java.util.Properties
import java.util.concurrent.atomic.AtomicLong

/**
 * Opt-in, in-memory, test-only counters. There are deliberately no SQL strings, DB paths,
 * passwords, keys, statements, or persistent/global metrics. Production opens pass null.
 * Counters distinguish actual physical connections from SQLDelight logical statements.
 */
internal class SqlCipherWindowsConnectionMetrics {
    val physicalOpens = AtomicLong()
    val physicalCloses = AtomicLong()
    val encryptedSchemaGuardAttempts = AtomicLong()
    val encryptedSchemaGuardsPassed = AtomicLong()
    val encryptedSchemaGuardNanos = AtomicLong()
    val logicalStatements = AtomicLong()
    val statementsOnPinnedTransaction = AtomicLong()
    val outerTransactionsBegun = AtomicLong()
}

/**
 * Windows/JVM SQLCipher-backed SQLDelight driver.
 *
 * JdbcSqliteDriver is intentionally NOT used for jdbc:sqlcipher:. For on-disk URLs its
 * connection manager opens/closes physical JDBC connections between statements, so a PRAGMA
 * applied once in the factory is lost. Every connection must be configured before use.
 *
 * The caller owns [key]; this driver retains an independent copy until [SqlDriver.close].
 */
object SqlCipherWindowsDriverFactory {
    fun open(databaseFile: File, key: ByteArray): SqlDriver = openInternal(databaseFile, key, null)

    /** Opt-in for isolated JVM/Windows benchmark tests; no production/global telemetry. */
    internal fun openProfiled(
        databaseFile: File, key: ByteArray, metrics: SqlCipherWindowsConnectionMetrics
    ): SqlDriver = openInternal(databaseFile, key, metrics)

    private fun openInternal(
        databaseFile: File, key: ByteArray, metrics: SqlCipherWindowsConnectionMetrics?
    ): SqlDriver {
        require(key.size == 32) { "SQLCipher key must be 32 bytes" }
        databaseFile.absoluteFile.parentFile?.mkdirs()
        return ConfiguredSqlCipherJdbcDriver(
            url = "jdbc:sqlcipher:${databaseFile.absolutePath}",
            key = key,
            metrics = metrics
        ).also { driver ->
            try {
                driver.verifyConnection()
            } catch (failure: Throwable) {
                driver.close() // Zero the owned key even when initial validation fails.
                throw failure
            }
        }
    }
}

/**
 * A fresh configured JDBC connection is used for each statement outside a transaction.
 * JdbcDriver pins one connection to the current thread for the duration of a transaction.
 *
 * This intentionally favors correctness and isolation over connection-pool performance.
 * Any future pooling implementation MUST initialize every newly created physical connection
 * (including foreign_keys) before it is made available to SQLDelight.
 */
private class ConfiguredSqlCipherJdbcDriver(
    private val url: String,
    key: ByteArray,
    private val metrics: SqlCipherWindowsConnectionMetrics?
) : JdbcDriver() {
    private val keyLock = Any()
    private val ownedKey = key.copyOf()
    @Volatile private var isClosed = false
    private val listeners = linkedMapOf<String, MutableSet<Query.Listener>>()

    fun verifyConnection() {
        val connection = getConnection()
        closeConnection(connection)
    }

    override fun getConnection(): Connection {
        val connectionKey = synchronized(keyLock) {
            check(!isClosed) { "Windows SQLCipher driver is closed" }
            ownedKey.copyOf()
        }
        val properties = Properties().apply {
            put(SqlCipherJdbcProperties.KEY_BYTES, connectionKey)
            // Required by SQLCipherMultiplatform JDBC 0.2.13.
            put(SqlCipherJdbcProperties.SCRUB_KEY_MATERIAL_AFTER_CONNECT, false)
        }
        try {
            val connection = DriverManager.getConnection(url, properties)
            metrics?.physicalOpens?.incrementAndGet()
            try {
                // All PRAGMAs and schema/authentication checks run on THIS physical connection.
                // The native facade defaults to no lock wait. Concurrent writers must
                // wait for SQLite's lock, never retry a possibly executed mutation.
                connection.prepareStatement("PRAGMA busy_timeout = 5000").use { it.execute() }
                connection.prepareStatement("PRAGMA foreign_keys = ON").use { it.execute() }
                connection.prepareStatement("PRAGMA foreign_keys").use { statement ->
                    statement.executeQuery().use { result ->
                        check(result.next() && result.getInt(1) == 1) {
                            "SQLCipher JDBC connection did not enable foreign keys"
                        }
                    }
                }
                connection.prepareStatement("PRAGMA cipher_version").use { statement ->
                    statement.executeQuery().use { result ->
                        check(result.next() && !result.getString(1).isNullOrBlank()) {
                            "SQLCipher is not active on this JDBC connection"
                        }
                    }
                }
                // Force reading the encrypted schema: reject a wrong key before returning.
                // Count and time the real guard; do not treat an attempted guard as success.
                val guardStart = if (metrics != null) System.nanoTime() else 0L
                metrics?.encryptedSchemaGuardAttempts?.incrementAndGet()
                try {
                    connection.prepareStatement("SELECT count(*) FROM sqlite_master").use { statement ->
                        statement.executeQuery().use { result ->
                            check(result.next()) { "SQLCipher schema validation returned no row" }
                        }
                    }
                    metrics?.encryptedSchemaGuardsPassed?.incrementAndGet()
                } finally {
                    metrics?.encryptedSchemaGuardNanos?.addAndGet(System.nanoTime() - guardStart)
                }
                return connection
            } catch (failure: Throwable) {
                try {
                    connection.close()
                    metrics?.physicalCloses?.incrementAndGet()
                } catch (closeFailure: Throwable) {
                    failure.addSuppressed(closeFailure)
                }
                throw failure
            }
        } finally {
            connectionKey.fill(0)
        }
    }

    override fun closeConnection(connection: Connection) {
        connection.close()
        metrics?.physicalCloses?.incrementAndGet()
    }

    override fun execute(
        identifier: Int?, sql: String, parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?
    ): QueryResult<Long> {
        metrics?.logicalStatements?.incrementAndGet()
        if (transaction != null) metrics?.statementsOnPinnedTransaction?.incrementAndGet()
        // SQLDelight 2.4.1 JdbcDriver.execute() does not close its PreparedStatement
        // before invoking closeConnection(). That is tolerable with per-statement
        // physical close but would leak native sqlite3_stmt handles if we reused
        // a physical SQLCipher connection. Always finalize the statement first.
        val (connection, onClose) = connectionAndClose()
        try {
            return connection.prepareStatement(sql).use { statement ->
                binders?.invoke(JdbcPreparedStatement(statement))
                if (userVersionAssignment.matches(sql)) {
                    // Core 0.2.13 classifies ALL PRAGMAs as lazy rowsets.
                    // Consume this transaction's user_version header write once.
                    statement.executeQuery().use { rows -> while (rows.next()) { /* consume */ } }
                    QueryResult.Value(0L)
                } else {
                    // Exactly match JdbcPreparedStatement.execute() result semantics.
                    QueryResult.Value(if (statement.execute()) 0L else statement.updateCount.toLong())
                }
            }
        } finally {
            onClose()
        }
    }

    override fun <R> executeQuery(
        identifier: Int?,
        sql: String,
        mapper: (SqlCursor) -> QueryResult<R>,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?
    ): QueryResult<R> {
        metrics?.logicalStatements?.incrementAndGet()
        if (transaction != null) metrics?.statementsOnPinnedTransaction?.incrementAndGet()
        // Use JdbcDriver's transaction-pinned connection, including nested transactions.
        val (connection, onClose) = connectionAndClose()
        try {
            return connection.prepareStatement(sqlCipherRowsetSql(sql)).use { statement ->
                binders?.invoke(JdbcPreparedStatement(statement))
                // Never enter the facade's execute() non-query branch: it can
                // perform a mutation before reporting an unexpected result type.
                statement.executeQuery().use { rows ->
                    // In pinned core 0.2.13 metadata comes from sqlite3_prepare,
                    // before next()/sqlite3_step. Reject DML without RETURNING
                    // before the mapper can execute it, including WITH DML.
                    if (rows.metaData.columnCount == 0) {
                        throw SQLException("SQLCipher executeQuery requires result columns; use execute for non-returning DML")
                    }
                    mapper(WindowsSqlCipherCursor(JdbcCursor(rows)))
                }
            }
        } finally {
            onClose()
        }
    }

    // Match the SQLite-specific transaction semantics used by JdbcSqliteDriver.
    override fun Connection.beginTransaction() {
        prepareStatement("BEGIN TRANSACTION").use { it.execute() }
        metrics?.outerTransactionsBegun?.incrementAndGet()
    }

    override fun Connection.endTransaction() {
        try {
            prepareStatement("COMMIT").use { it.execute() }
        } finally {
            closeConnection(this)
        }
    }

    override fun Connection.rollbackTransaction() {
        try {
            prepareStatement("ROLLBACK TRANSACTION").use { it.execute() }
        } finally {
            closeConnection(this)
        }
    }

    override fun close() {
        synchronized(keyLock) {
            if (!isClosed) {
                isClosed = true
                ownedKey.fill(0)
            }
        }
    }

    override fun addListener(vararg queryKeys: String, listener: Query.Listener) {
        synchronized(listeners) {
            queryKeys.forEach { listeners.getOrPut(it) { linkedSetOf() }.add(listener) }
        }
    }

    override fun removeListener(vararg queryKeys: String, listener: Query.Listener) {
        synchronized(listeners) {
            queryKeys.forEach { listeners[it]?.remove(listener) }
        }
    }

    override fun notifyListeners(vararg queryKeys: String) {
        val toNotify = synchronized(listeners) {
            linkedSetOf<Query.Listener>().also { result ->
                queryKeys.forEach { listeners[it]?.let(result::addAll) }
            }
        }
        toNotify.forEach(Query.Listener::queryResultsChanged)
    }
}

// Core 0.2.13 implements ResultSet.getLong/wasNull, but not getBoolean.
// SQLite predicates (including EXISTS and OR) are integer 0/1. Keep SQLDelight's
// nullable cursor contract and let read failures propagate; never turn an
// unreadable audit flag into an unrestricted database. All other reads delegate.
private class WindowsSqlCipherCursor(private val cursor: JdbcCursor) : SqlCursor by cursor {
    override fun getBoolean(index: Int): Boolean? = cursor.getLong(index)?.let { it != 0L }
}

// Core 0.2.13 dispatches rowsets by the leading SQL keyword, not SQLite column
// metadata. A plain DML RETURNING fails in both executeQuery() and execute().
// An unused CTE routes the SAME atomic SQLite statement through its WITH rowset
// path. No identity lookup, extra connection, or read/write split is involved.
// See docs/WINDOWS_SQLCIPHER_RETURNING.md and the native JDBC dispatch probe.
private val returningDmlStart = Regex(
    """\A(?:\s|--[^\r\n]*(?:\r?\n|$)|/\*.*?\*/)*(?:INSERT|UPDATE|DELETE|REPLACE)\b""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
)

private val userVersionAssignment = Regex(
    """\s*PRAGMA\s+user_version\s*=\s*\d+\s*;?\s*""", RegexOption.IGNORE_CASE
)

internal fun sqlCipherRowsetSql(sql: String): String {
    if (!returningDmlStart.containsMatchIn(sql)) return sql
    // Do not shadow a table/identifier referenced by the original SQL.
    var cte = "__sqldelight_returning"
    while (sql.contains(cte, ignoreCase = true)) cte += "_"
    return "WITH $cte AS (SELECT 1)\n$sql"
}
