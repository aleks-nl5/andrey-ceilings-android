package com.andreyceilings.shared.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement

/** Wakeups for direct SQL, whose writes do not notify SQLDelight query listeners. */
class RawCommitNotifications(private val delegate: SqlDriver) : SqlDriver by delegate {
    override fun execute(
        identifier: Int?, sql: String, parameters: Int, binders: (SqlPreparedStatement.() -> Unit)?
    ): QueryResult<Long> = delegate.execute(identifier, sql, parameters, binders).also {
        if (identifier == null) committed()
    }

    override fun <R> executeQuery(
        identifier: Int?, sql: String, mapper: (SqlCursor) -> QueryResult<R>,
        parameters: Int, binders: (SqlPreparedStatement.() -> Unit)?
    ): QueryResult<R> = delegate.executeQuery(identifier, sql, mapper, parameters, binders).also {
        // Direct DML with RETURNING also uses a cursor. Conservative wakeups are safe;
        // the observer reads its stamps using named queries and cannot wake itself.
        if (identifier == null && !sql.trimStart().startsWith("SELECT", ignoreCase = true)) committed()
    }

    private fun committed() {
        val transaction = delegate.currentTransaction()
        if (transaction == null) signal() else transaction.afterCommit(::signal)
    }

    // The event table is empty on commit. Its query listener is just an in-process signal.
    private fun signal() = delegate.notifyListeners("audit_v32_change")
}
