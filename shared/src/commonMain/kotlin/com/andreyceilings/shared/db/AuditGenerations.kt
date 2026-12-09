package com.andreyceilings.shared.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import org.kotlincrypto.hash.sha2.SHA256

private val auditIdentityPattern = Regex("[0-9a-f]{32}")
private val schemaWhitespace = Regex("\\s+")

/** Matches tracked commits, not disk integrity or permission to use a document. */
internal data class AuditGenerationStamp(
    val databaseIdentity: String,
    val replacementEpoch: String,
    val auditGeneration: Long,
    val financeGeneration: Long,
)

internal data class ProjectGenerationStamp(
    val databaseIdentity: String,
    val replacementEpoch: String,
    val projectId: Long,
    val projectUuid: String,
    val financeGeneration: Long,
    val projectGeneration: Long,
)

internal data class ActiveFinanceGenerations(
    val databaseIdentity: String,
    val replacementEpoch: String,
    val financeGeneration: Long,
    val projects: List<ProjectGenerationStamp>,
)

/** Capture alongside the source read in its transaction. Publication callbacks are synchronous DB writes. */
internal class AuditGenerations(private val database: PrototypeDatabase) {
    private val queries = database.auditGenerationQueries

    fun global(): AuditGenerationStamp {
        val row = checkNotNull(queries.readGlobal().executeAsOneOrNull()) { "Missing audit generation" }
        return checkedStamp(row.databaseIdentity, row.replacementEpoch, row.auditGeneration, row.financeGeneration)
    }

    fun project(projectId: Long): ProjectGenerationStamp? = database.transactionWithResult {
        require(projectId > 0)
        // A missing global row must fail even when the project is absent or deleted.
        val databaseStamp = global()
        val row = queries.readProject(projectId).executeAsOneOrNull() ?: return@transactionWithResult null
        databaseStamp.projectStamp(projectId, row.uuid, row.generation)
    }

    fun activeFinance(): ActiveFinanceGenerations = database.transactionWithResult {
        val stamp = global()
        ActiveFinanceGenerations(stamp.databaseIdentity, stamp.replacementEpoch, stamp.financeGeneration,
            queries.readActiveProjectGenerations().executeAsList().map { stamp.projectStamp(it.id, it.uuid, it.generation) })
    }

    private fun AuditGenerationStamp.projectStamp(id: Long, uuid: String, value: Long?): ProjectGenerationStamp {
        val generation = checkNotNull(value) { "Missing project audit generation" }
        check(id > 0 && uuid.isNotBlank() && generation in 0..auditGeneration) { "Invalid project audit generation" }
        return ProjectGenerationStamp(databaseIdentity, replacementEpoch, id, uuid, financeGeneration, generation)
    }

    fun publishIfCurrent(expected: AuditGenerationStamp, publish: () -> Unit): Boolean =
        publishIf({ global() == expected }, publish)

    fun publishIfCurrent(expected: ProjectGenerationStamp, publish: () -> Unit): Boolean =
        publishIf({ project(expected.projectId) == expected }, publish)

    private fun publishIf(matches: () -> Boolean, publish: () -> Unit): Boolean = database.transactionWithResult {
        // Acquire the writer lock before checking, so a contributor cannot commit between comparison and publication.
        queries.claimPublication()
        if (!matches()) return@transactionWithResult false
        publish()
        true
    }
}

private fun checkedStamp(identity: String, epoch: String, audit: Long, finance: Long): AuditGenerationStamp {
    check(auditIdentityPattern.matches(identity) && auditIdentityPattern.matches(epoch) && audit >= 0 && finance in 0..audit) {
        "Invalid audit generation"
    }
    return AuditGenerationStamp(identity, epoch, audit, finance)
}

/** The restore owner calls under exclusive admission, after verification and before finalizing replacement. */
fun rotateRestoredAuditEpoch(driver: SqlDriver) {
    val database = PrototypeDatabase(driver)
    val generations = AuditGenerations(database)
    database.transaction {
        database.auditGenerationQueries.claimPublication()
        val old = generations.global()
        database.auditGenerationQueries.rotateReplacementEpoch()
        val updated = generations.global()
        check(old.replacementEpoch != updated.replacementEpoch && old.copy(replacementEpoch = updated.replacementEpoch) == updated) {
            "Invalid audit epoch replacement"
        }
    }
}

internal fun verifyAuditGenerationStructure(driver: SqlDriver, version: Long) {
    val definitions = driver.executeQuery(null, """
        SELECT sql FROM sqlite_master WHERE name GLOB 'audit_v3[2345]_*' ORDER BY name
    """.trimIndent(), { cursor ->
        QueryResult.Value(buildList {
            while (cursor.next().value) add(checkNotNull(cursor.getString(0))
                .replace(schemaWhitespace, " ").trim().removeSuffix(";"))
        })
    }, 0).value
    if (version < 32L) {
        if (definitions.isNotEmpty()) throw SchemaFingerprintMismatch("audit_v32_unexpected")
        return
    }
    val fingerprint = SHA256().digest(definitions.joinToString("\n").encodeToByteArray()).toHexString()
    val expected = when (version) {
        32L -> "ca44765ce04285a3f6231556e83da2b112ae00e90468ae8ebb79aaca3de7bb11"
        33L -> "b27b3e73b11d3b23f5de542431b839112e85d76b6d5a0b597cdda87c07a5f8ed"
        34L -> "d8d367e283b2ce9c98ad836a66182b1e51c0b75429b1fad37638aed0040c4b2e"
        35L -> "02a1fcc7fdb88870537193470939bfa56065f29b686af044535dc40abafc5d96"
        else -> error("Unsupported audit schema version")
    }
    if (fingerprint != expected)
        throw SchemaFingerprintMismatch("audit_v32_objects")
}

internal fun verifyAuditGenerationContents(driver: SqlDriver) {
    // Check storage classes explicitly, before a typed SQLite cursor can coerce malformed rows.
    val valid = driver.executeQuery(null, """
        SELECT (SELECT count(*) FROM audit_v32_generation) = 1
        AND EXISTS (
            SELECT 1 FROM audit_v32_generation WHERE singleton = 1
                AND typeof(databaseIdentity) = 'text' AND typeof(replacementEpoch) = 'text'
                AND typeof(auditGeneration) = 'integer' AND typeof(financeGeneration) = 'integer'
        )
        AND NOT EXISTS (SELECT 1 FROM audit_v32_change)
        AND NOT EXISTS (
            SELECT 1 FROM projects p LEFT JOIN audit_v32_project s ON s.projectId = p.id
            WHERE p.id <= 0 OR s.projectId IS NULL
        )
        AND NOT EXISTS (
            SELECT 1 FROM audit_v32_project s LEFT JOIN projects p ON p.id = s.projectId
            WHERE p.id IS NULL OR typeof(s.generation) != 'integer' OR s.generation < 0
                OR s.generation > (SELECT auditGeneration FROM audit_v32_generation WHERE singleton = 1)
        )
    """.trimIndent(), { cursor ->
        QueryResult.Value(cursor.next().value && cursor.getLong(0) == 1L)
    }, 0).value
    check(valid) { "Invalid audit generation contents" }
    AuditGenerations(PrototypeDatabase(driver)).global()
}
