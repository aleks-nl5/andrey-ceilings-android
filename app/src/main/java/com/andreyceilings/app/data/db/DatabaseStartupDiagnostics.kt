package com.andreyceilings.app.data.db

import android.content.Context
import androidx.annotation.StringRes
import com.andreyceilings.app.R
import com.andreyceilings.shared.localization.appLanguageContext
import com.andreyceilings.shared.db.EncryptedDatabaseOpenFailure
import com.andreyceilings.shared.db.SchemaFingerprintMismatch
import com.andreyceilings.shared.db.MigrationStatementFailure
import com.andreyceilings.shared.db.UnsupportedDatabaseVersion

internal class DatabaseStartupFailure(val stage: Stage, cause: Throwable) : IllegalStateException("Database startup failed", cause) {
    enum class Stage { RECOVERY, KEY, SESSION }
}

/** Never includes exception messages, SQL, paths, database records or key bytes. */
internal object DatabaseStartupDiagnostics {
    data class Report(val code: String, val reason: Reason, val debugTrace: String) {
        private val explanation get() = reason.diagnosticText

        fun localizedStatus(context: Context): String {
            val resources = context.appLanguageContext()
            return resources.getString(R.string.database_open_failed, code, resources.getString(reason.resource))
        }

        val status get() = "Не вдалося відкрити захищену базу. Код: $code. $explanation Дані не скинуто. Перевірка резервної копії доступна в налаштуваннях."
    }
    enum class Reason(@StringRes val resource: Int, val diagnosticText: String) {
        SCHEMA(R.string.database_problem_schema, "Перевірка сумісності структури відхилила відкриття. Передайте цей код розробнику."),
        ENCRYPTED(R.string.database_problem_encrypted, "Збій на етапі відкриття або перевірки структури БД. Передайте цей код розробнику."),
        KEY(R.string.database_problem_key, "Захищений ключ недоступний. Передайте цей код розробнику; не очищуйте дані застосунку."),
        RECOVERY(R.string.database_problem_recovery, "Попереднє відновлення потребує безпечного відкату. Передайте цей код розробнику."),
        UNKNOWN(R.string.database_problem_unknown, "Причину не встановлено. Передайте цей код розробнику."),
    }

    fun report(failure: Throwable): Report {
        val chain = generateSequence(failure) { it.cause }.take(12).toList()
        val encrypted = chain.filterIsInstance<EncryptedDatabaseOpenFailure>().firstOrNull()
        val startup = chain.filterIsInstance<DatabaseStartupFailure>().firstOrNull()
        val unsupported = chain.filterIsInstance<UnsupportedDatabaseVersion>().firstOrNull()
        val baseCode = when {
            unsupported != null -> "DB-VERSION-${unsupported.found}-${unsupported.minimum}-${unsupported.maximum}"
            encrypted != null -> "DB-${encrypted.stage.name}" +
                if (encrypted.fromVersion != null && encrypted.toVersion != null) "-${encrypted.fromVersion}-${encrypted.toVersion}" else ""
            startup != null -> "DB-${startup.stage.name}"
            else -> "DB-UNKNOWN"
        }
        val fingerprint=chain.filterIsInstance<SchemaFingerprintMismatch>().firstOrNull()
        val statement=chain.filterIsInstance<MigrationStatementFailure>().firstOrNull()
        val code=baseCode+(fingerprint?.let {"-FP-${it.objectId}"} ?: "")+(statement?.let {"-S${it.statement}"} ?: "")
        val reason = when {
            fingerprint != null -> Reason.SCHEMA
            encrypted != null -> Reason.ENCRYPTED
            startup?.stage == DatabaseStartupFailure.Stage.KEY -> Reason.KEY
            startup?.stage == DatabaseStartupFailure.Stage.RECOVERY -> Reason.RECOVERY
            else -> Reason.UNKNOWN
        }
        val trace = buildString {
            append(code)
            chain.forEach { cause ->
                append("\n").append(cause.javaClass.name)
                cause.stackTrace.take(24).forEach { frame ->
                    append("\n at ").append(frame.className).append('.').append(frame.methodName).append(':').append(frame.lineNumber)
                }
            }
        }
        return Report(code,reason,trace)
    }
}
