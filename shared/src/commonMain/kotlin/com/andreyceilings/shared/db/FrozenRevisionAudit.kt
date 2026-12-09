package com.andreyceilings.shared.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlCursor
import com.andreyceilings.shared.estimate.*
import com.andreyceilings.shared.profile.IssuerProfileRepository
import com.andreyceilings.shared.settings.DocumentPreferencesRepository

/** Full synchronous audit for migration, import, backup, exceptional recovery and default opens. */
fun verifyFrozenEstimateContents(driver: SqlDriver, version: Long = PriceCatalogSchema.version) {
    val audit = FrozenAuditChecks(driver, version)
    audit.foreignKeys()
    audit.globalChecks.forEach { it() }
    if (version >= 27) audit.issuer.verifyContents()
    if (version >= 24) audit.verifyConsolidatedHistory()
    val policies = if (version >= 22) audit.reservations() else emptyMap()
    for (store in audit.frozenTables) audit.verifyIndividuals(store) { policies[it] }
}

/** Mandatory subset on a routine Android current-schema open. No persisted
 * authority is granted here: exact-use checks and the deferred audit remain
 * responsible for historical document payloads, receipts and issuer assets. */
internal fun verifyFrozenEstimateStartupAdmission(driver: SqlDriver) {
    val audit = FrozenAuditChecks(driver, PriceCatalogSchema.version)
    audit.foreignKeys()
    audit.globalChecks.forEach { it() }
    // Active issuer is not historical data; retain its full validation.
    audit.issuer.current()
}

internal class FrozenAuditChecks(private val driver: SqlDriver, private val version: Long) {
    private val database = PrototypeDatabase(driver)
    val issuer = IssuerProfileRepository(database)
    private val consolidated = ConsolidatedEstimateRepository(database)
    private val issuance = database.estimateIssuanceQueries
    data class FrozenStore(val table: String, val receipts: String, val followUp: Boolean)
    val frozenTables = listOf(FrozenStore("estimate_v1_frozen", "estimate_save_receipts", false),
        FrozenStore("estimate_revision_frozen", "estimate_revision_receipts", true))

    fun foreignKeys() = checkFrozen(!driver.executeQuery(null, "PRAGMA foreign_key_check", { cursor ->
        QueryResult.Value(cursor.next().value)
    }, 0).value)

    val globalChecks: List<() -> Unit> = buildList {
        fun global(check: () -> Unit) { add(check) }
        fun rejectRows(sql: String) = global {
            val invalid = driver.executeQuery(null, sql, { c -> c.next(); QueryResult.Value(c.getLong(0)) }, 0).value
            checkFrozen(invalid == 0L)
        }
        if (version >= 34) rejectRows("""SELECT count(*) FROM (
            SELECT digest FROM issuer_assets WHERE digest = ''
            UNION ALL SELECT digest FROM issuer_snapshots WHERE digest = ''
            UNION ALL SELECT seriesUuid FROM estimate_number_reservations WHERE seriesUuid = ''
            UNION ALL SELECT revisionUuid FROM estimate_v1_frozen WHERE revisionUuid = ''
            UNION ALL SELECT revisionUuid FROM estimate_revision_frozen WHERE revisionUuid = ''
            UNION ALL SELECT revisionUuid FROM consolidated_revisions WHERE revisionUuid = ''
        )""")
        if (version >= 27) global {
            DocumentPreferencesRepository(database).load()
            NumberingEditorRepository(database).verify()
        }
        if (version >= 27) rejectRows("""SELECT count(*) FROM issuer_individual_revisions i
            WHERE i.revisionUuid NOT IN (SELECT revisionUuid FROM estimate_v1_frozen
                UNION ALL SELECT revisionUuid FROM estimate_revision_frozen)""")
        if (version >= 22) {
            global { checkFrozen(EstimateNumbering.validate(EstimateNumberAllocator(database).policy()).isEmpty()) }
            rejectRows("SELECT count(*) FROM estimate_number_settings")
            rejectRows("""SELECT count(*) FROM estimate_series s
                LEFT JOIN estimate_number_reservations n USING(seriesUuid)
                WHERE n.seriesUuid IS NULL OR n.estimateType != 'INDIVIDUAL'
                OR s.publicNumber IS NOT n.publicNumber OR s.localSequence IS NOT n.sequence
                OR s.documentNumber != n.publicNumber || '-' || s.seriesUuid""")
            rejectRows("""SELECT count(*) FROM estimate_number_reservations n
                LEFT JOIN estimate_series s USING(seriesUuid)
                WHERE n.estimateType = 'INDIVIDUAL' AND s.seriesUuid IS NULL""")
            rejectRows("""SELECT count(*) FROM estimate_number_reservations n WHERE n.operationUuid IN
                (SELECT operationUuid FROM estimate_save_receipts UNION ALL SELECT operationUuid FROM estimate_revision_receipts)""")
            if (version >= 24L) {
                rejectRows("""SELECT count(*) FROM estimate_number_reservations n
                    LEFT JOIN consolidated_series s USING(seriesUuid)
                    WHERE (n.estimateType = 'CONSOLIDATED' AND (s.seriesUuid IS NULL OR n.operationUuid IS NOT NULL))
                    OR (n.estimateType != 'CONSOLIDATED' AND s.seriesUuid IS NOT NULL)""")
                rejectRows("""SELECT count(*) FROM consolidated_series s
                    WHERE NOT EXISTS (SELECT 1 FROM consolidated_revisions r WHERE r.seriesUuid = s.seriesUuid)""")
                rejectRows("""SELECT count(*) FROM consolidated_revisions r WHERE r.revisionUuid IN
                    (SELECT revisionUuid FROM estimate_revisions) OR r.operationUuid IN
                    (SELECT operationUuid FROM estimate_save_receipts UNION ALL SELECT operationUuid FROM estimate_revision_receipts
                    UNION ALL SELECT operationUuid FROM estimate_number_reservations)""")
            } else {
                rejectRows("SELECT count(*) FROM estimate_number_reservations WHERE estimateType = 'CONSOLIDATED'")
            }
        }
        if (version >= 21) {
            rejectRows("""SELECT count(*) FROM estimate_revision_tombstones d
                LEFT JOIN estimate_revision_workflow w USING(revisionUuid)
                WHERE typeof(d.deletedAt) != 'integer' OR d.deletedAt <= 0
                OR w.status IS NULL OR w.status = 'APPROVED'
                OR d.revisionUuid NOT IN (SELECT revisionUuid FROM estimate_v1_frozen UNION ALL SELECT revisionUuid FROM estimate_revision_frozen)""")
        }
        if (version >= 18) {
            rejectRows("""SELECT count(*) FROM estimate_revision_workflow w WHERE typeof(version) != 'integer' OR version <= 0
                OR (status IS NULL AND updatedAt IS NOT NULL) OR (status IS NOT NULL AND
                (status NOT IN ('DRAFT','SENT','APPROVED','REJECTED') OR typeof(updatedAt) != 'integer' OR updatedAt <= 0))""")
            rejectRows("""SELECT count(*) FROM estimate_revision_choice c WHERE typeof(version) != 'integer' OR version <= 0
                OR (selectedRevisionUuid IS NULL AND updatedAt IS NOT NULL) OR (selectedRevisionUuid IS NOT NULL AND
                (typeof(updatedAt) != 'integer' OR updatedAt <= 0 OR NOT EXISTS (SELECT 1 FROM estimate_revisions r
                WHERE r.revisionUuid = c.selectedRevisionUuid AND r.seriesUuid = c.seriesUuid
                AND r.revisionUuid IN (SELECT revisionUuid FROM estimate_v1_frozen UNION ALL SELECT revisionUuid FROM estimate_revision_frozen))))""")
            rejectRows("""SELECT count(*) FROM estimate_revisions r WHERE r.revisionUuid IN
                (SELECT revisionUuid FROM estimate_v1_frozen UNION ALL SELECT revisionUuid FROM estimate_revision_frozen)
                AND (NOT EXISTS (SELECT 1 FROM estimate_revision_workflow w WHERE w.revisionUuid = r.revisionUuid)
                OR NOT EXISTS (SELECT 1 FROM estimate_revision_choice c WHERE c.seriesUuid = r.seriesUuid))""")
        }
        rejectRows("""SELECT count(*) FROM estimate_workflow WHERE typeof(version) != 'integer' OR version <= 0
            OR typeof(updatedAt) != 'integer' OR updatedAt <= 0 OR status NOT IN ('DRAFT','SENT','APPROVED','REJECTED')""")
        rejectRows("""SELECT count(*) FROM estimate_revisions r WHERE
            (r.versionNumber = 1 AND r.parentRevisionUuid IS NOT NULL) OR
            (r.versionNumber > 1 AND NOT EXISTS (SELECT 1 FROM estimate_revisions p
             WHERE p.revisionUuid = r.parentRevisionUuid AND p.seriesUuid = r.seriesUuid AND p.versionNumber = r.versionNumber - 1))""")
        rejectRows("""SELECT count(*) FROM estimate_v1_frozen f JOIN estimate_revisions r USING(revisionUuid)
            WHERE r.versionNumber != 1 OR NOT EXISTS (SELECT 1 FROM estimate_save_receipts o
            WHERE o.revisionUuid = r.revisionUuid AND o.seriesUuid = r.seriesUuid)""")
        rejectRows("""SELECT count(*) FROM estimate_revision_frozen f JOIN estimate_revisions r USING(revisionUuid)
            WHERE r.versionNumber <= 1 OR NOT EXISTS (SELECT 1 FROM estimate_revision_receipts o
            WHERE o.revisionUuid = r.revisionUuid AND o.seriesUuid = r.seriesUuid)
            OR NOT EXISTS (SELECT 1 FROM estimate_v1_frozen v JOIN estimate_revisions p USING(revisionUuid)
            WHERE p.seriesUuid = r.seriesUuid AND p.versionNumber = 1)""")
        rejectRows("""SELECT count(*) FROM estimate_revisions r WHERE
            EXISTS (SELECT 1 FROM estimate_v1_frozen v JOIN estimate_revisions p USING(revisionUuid) WHERE p.seriesUuid = r.seriesUuid)
            AND NOT EXISTS (SELECT 1 FROM (SELECT revisionUuid FROM estimate_v1_frozen UNION ALL SELECT revisionUuid FROM estimate_revision_frozen) f
            WHERE f.revisionUuid = r.revisionUuid)""")
        rejectRows("""SELECT count(*) FROM estimate_save_receipts o JOIN estimate_revision_receipts n USING(operationUuid)""")
        for ((table, receipts, _) in frozenTables) {
            rejectRows("""SELECT count(*) FROM $table WHERE typeof(subtotalCents) != 'integer' OR subtotalCents < 0
                OR typeof(discountBasisPoints) != 'integer' OR discountBasisPoints NOT BETWEEN 0 AND 10000
                OR typeof(discountCents) != 'integer' OR discountCents < 0 OR discountCents > subtotalCents
                OR typeof(totalCents) != 'integer' OR totalCents != subtotalCents - discountCents""")
            rejectRows("""SELECT count(*) FROM $receipts o LEFT JOIN estimate_revisions r USING(revisionUuid)
                WHERE r.revisionUuid IS NULL OR o.seriesUuid != r.seriesUuid""")
        }
        rejectRows("""SELECT count(*) FROM estimate_series s WHERE EXISTS
            (SELECT 1 FROM estimate_revisions r JOIN estimate_v1_frozen f USING(revisionUuid) WHERE r.seriesUuid = s.seriesUuid)
            AND (s.publicNumber IS NULL OR NOT EXISTS (SELECT 1 FROM estimate_workflow w WHERE w.seriesUuid = s.seriesUuid))""")
    }

    fun verifyConsolidatedHistory() {
        database.consolidatedQuotesQueries.allRevisions().executeAsList().forEach(::verifyConsolidated)
    }

    fun verifyConsolidated(revision: String) {
        val saved = requireFrozen(consolidated.readForAudit(revision))
        validateFrozenValue { saved.document() }
    }

    fun reservations(): Map<String, EstimateNumberPolicy> = issuance.selectAllReservations().executeAsList()
        .associate { it.seriesUuid to verifyReservation(it) }

    fun verifyReservation(series: String): EstimateNumberPolicy =
        verifyReservation(requireFrozen(issuance.selectReservation(series).executeAsOneOrNull()))

    private fun verifyReservation(row: Estimate_number_reservations): EstimateNumberPolicy = validateFrozenValue {
        checkFrozen(row.operationUuid == null || isEstimateUuid(row.operationUuid) && !row.command.isNullOrBlank())
        verifyFrozenReservation(row.seriesUuid, row.issueDate, row.issueYear, row.policy, row.sequence, row.publicNumber)
    }

    fun verifyIndividuals(store: FrozenStore, revision: String? = null, rootPolicy: (String) -> EstimateNumberPolicy?) {
        val (table, receipts, followUp) = store
        val issuerColumn = if (version >= 27) ", i.snapshotDigest" else ""
        val issuerJoin = if (version >= 27) "LEFT JOIN issuer_individual_revisions i USING(revisionUuid)" else ""
        val base = """SELECT f.payload, f.subtotalCents, f.discountBasisPoints, f.discountCents, f.totalCents,
            s.publicNumber, s.projectId, s.measurementUuid, r.seriesUuid, r.revisionUuid, r.versionNumber, r.parentRevisionUuid,
            r.detailsJson, r.sourceMeasurementJson, o.operationUuid, o.command, r.currency$issuerColumn
            FROM $table f JOIN estimate_revisions r USING(revisionUuid) JOIN estimate_series s USING(seriesUuid)
            JOIN $receipts o USING(revisionUuid) $issuerJoin"""
        val filter = if (revision == null) "" else " WHERE f.revisionUuid = ?"
        driver.executeQuery(null, base + filter, { c ->
            if (revision != null) {
                checkFrozen(c.next().value)
                verifyIndividual(c, followUp, rootPolicy)
            } else while (c.next().value) verifyIndividual(c, followUp, rootPolicy)
            QueryResult.Unit
        }, if (revision == null) 0 else 1, revision?.let { key -> { bindString(0, key) } }).value
    }

    private fun verifyIndividual(c: SqlCursor, followUp: Boolean, rootPolicy: (String) -> EstimateNumberPolicy?) {
        val payload = requireFrozen(c.getString(0))
        val frozen = decodeExactFrozenIndividual(payload)
        checkFrozen(c.getString(16) == frozen.currency)
        if (version >= 27) checkFrozen(c.getString(17) == frozen.issuerDigest)
        val series = requireFrozen(c.getString(8))
        if (version >= 22) checkFrozen(rootPolicy(series) == frozen.numberPolicy)
        checkFrozen(c.getString(12) == payload && c.getString(13) == frozen.source.drawingJson)
        // Read typed fields before entering the pure persisted-value validator.
        val project = requireFrozen(c.getLong(6))
        val measurement = c.getString(7)
        val number = c.getString(5)
        val subtotal = requireFrozen(c.getLong(1))
        val basisPoints = requireFrozen(c.getLong(2))
        val discount = requireFrozen(c.getLong(3))
        val total = requireFrozen(c.getLong(4))
        val revision = requireFrozen(c.getString(9))
        val version = requireFrozen(c.getLong(10))
        val parent = c.getString(11)
        val operation = requireFrozen(c.getString(14))
        val command = requireFrozen(c.getString(15))
        validateFrozenValue {
            verifyFrozenStoredIdentity(frozen, project, measurement, number, subtotal, basisPoints, discount, total)
            verifyFrozenRevisionIdentity(frozen, series, revision, version, parent)
            if (followUp) verifyFrozenRevisionReceipt(operation, command, frozen)
            else verifyFrozenSaveReceipt(operation, command, frozen)
        }
    }
}
