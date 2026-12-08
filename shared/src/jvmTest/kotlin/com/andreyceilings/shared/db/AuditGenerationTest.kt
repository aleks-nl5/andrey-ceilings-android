package com.andreyceilings.shared.db

import app.cash.sqldelight.db.AfterVersion
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.andreyceilings.shared.estimate.ConsolidatedDiscount
import com.andreyceilings.shared.estimate.ConsolidatedDocumentRef
import com.andreyceilings.shared.estimate.ConsolidatedDraft
import com.andreyceilings.shared.estimate.ConsolidatedEstimateRepository
import com.andreyceilings.shared.estimate.ConsolidatedSave
import com.andreyceilings.shared.estimate.ImmutableEstimateRepository
import com.andreyceilings.shared.estimate.consolidatedSourceProof
import com.andreyceilings.shared.livepricing.QuoteDiscountMode
import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.measurement.MeasurementCreateDraft
import com.andreyceilings.shared.measurement.MeasurementCreateStore
import com.andreyceilings.shared.measurement.MeasurementOutlineDraft
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuditGenerationTest {
    @Test
    fun correctedV32UpgradePreservesIssuedRowsAndGenerationIdentity() = withDatabase { driver, db ->
        val source = MeasurementPricingFixture.seed(db)
        val repo = ImmutableEstimateRepository(db)
        val issued = repo.saveIndividual(FrozenIndividualEstimateProof.command(db, source), 2026, 600)
        installCorrectedV32(driver)
        execute(driver, "UPDATE estimate_revision_workflow SET version = version + 1")
        val exact = assertNotNull(repo.individualForAudit(issued.seriesUuid, issued.initialRevisionUuid, includeDeleted = true))
        val receipt = db.frozenEstimateQueries.selectV1ReceiptByRevision(issued.initialRevisionUuid).executeAsOne()
        val reservation = db.estimateIssuanceQueries.selectReservation(issued.seriesUuid).executeAsOne()
        val generations = AuditGenerations(db)
        val global = generations.global()
        val stamp = generations.project(source.projectId)

        assertFailsWith<IllegalStateException> {
            PriceCatalogSchema.migrate(driver, 32, 33, AfterVersion(32) { error("Inject v33 rollback") })
        }
        assertEquals(32L, scalar(driver, "PRAGMA user_version"))
        PriceCatalogSchema.verifyStructure(driver, 32)

        openDesktopPriceCatalog(driver, previouslyExisting = true)
        assertEquals(PriceCatalogSchema.version, scalar(driver, "PRAGMA user_version"))
        PriceCatalogSchema.verifyStructure(driver)
        assertEquals(global, generations.global())
        assertEquals(stamp, generations.project(source.projectId))
        assertEquals(exact, repo.exactIndividual(issued.seriesUuid, issued.initialRevisionUuid))
        assertEquals(receipt, db.frozenEstimateQueries.selectV1ReceiptByRevision(issued.initialRevisionUuid).executeAsOne())
        assertEquals(reservation, db.estimateIssuanceQueries.selectReservation(issued.seriesUuid).executeAsOne())
        assertEquals(0L, scalar(driver, "SELECT count(*) FROM audit_v33_finance_summary"))
        openDesktopPriceCatalog(driver, previouslyExisting = true)
    }

    @Test
    fun obsoleteV32FingerprintIsRejectedBeforeAnyMigration() = withDatabase { driver, db ->
        installCorrectedV32(driver)
        val projectId = project(db, "Preserved")
        // Recreate the DDL differences of 4494e0a6 from the corrected v32 fixture.
        execute(driver, "DROP INDEX audit_v32_series_measurement")
        execute(driver, "DROP INDEX audit_v32_member_measurement")
        execute(driver, "DROP TRIGGER audit_v32_room_measurements_insert")
        execute(driver, """
            CREATE TRIGGER audit_v32_room_measurements_insert AFTER INSERT ON room_measurements
            BEGIN INSERT INTO audit_v32_change VALUES (0, NULLIF(new.projectId, 0), 1); END;
        """.trimIndent())
        for (table in listOf("document_numbering_editor", "document_preferences", "document_sequence_floors",
            "estimate_issuance_policy", "estimate_number_settings", "issuer_profile")) {
            for (operation in listOf("INSERT", "UPDATE")) {
                val originalRow = if (operation == "UPDATE") " AND (current.rowid IS NOT old.rowid)" else ""
                execute(driver, """
                    CREATE TRIGGER audit_v32_${table}_collision_${operation.lowercase()} BEFORE $operation ON $table
                    WHEN EXISTS (SELECT 1 FROM $table current WHERE ((current.rowid = new.rowid))$originalRow)
                    BEGIN INSERT INTO audit_v32_change VALUES (0, 0, 1); END;
                """.trimIndent())
            }
        }
        val before = AuditGenerations(db).global()
        val failure = assertFailsWith<SchemaFingerprintMismatch> { openDesktopPriceCatalog(driver, previouslyExisting = true) }
        assertEquals("audit_v32_objects", failure.objectId)
        assertEquals(32L, scalar(driver, "PRAGMA user_version"))
        assertEquals(0L, scalar(driver, "SELECT count(*) FROM sqlite_master WHERE name GLOB 'audit_v33_*'"))
        assertEquals(before, AuditGenerations(db).global())
        assertEquals("Preserved", ProjectRepository(db).find(projectId)?.title)
    }

    @Test
    fun v31MigrationPreservesFrozenRowsAndBackfillsProjects() = withDatabase { driver, db ->
        val repo = ImmutableEstimateRepository(db)
        val source = MeasurementPricingFixture.seed(db)
        val issued = repo.saveIndividual(FrozenIndividualEstimateProof.command(db, source), 2026, 600)
        val frozen = repo.exactIndividual(issued.seriesUuid, issued.initialRevisionUuid)
        val receipt = db.frozenEstimateQueries.selectV1ReceiptByRevision(issued.initialRevisionUuid).executeAsOne()
        val reservations = db.estimateIssuanceQueries.selectAllReservations().executeAsList()
        removeAuditGenerationSchema(driver)
        execute(driver, "PRAGMA user_version = 31")
        PriceCatalogSchema.verifyStructure(driver, 31)

        assertFailsWith<IllegalStateException> {
            PriceCatalogSchema.migrate(driver, 31, 32, AfterVersion(31) { error("Inject upgrade rollback") })
        }
        assertEquals(31L, scalar(driver, "PRAGMA user_version"))
        PriceCatalogSchema.verifyStructure(driver, 31)
        assertEquals(frozen, repo.individualForAudit(issued.seriesUuid, issued.initialRevisionUuid, includeDeleted = true))

        openDesktopPriceCatalog(driver, previouslyExisting = true)
        assertEquals(PriceCatalogSchema.version, scalar(driver, "PRAGMA user_version"))
        PriceCatalogSchema.verifyStructure(driver) // Same exact object fingerprint as fresh v33.
        assertEquals(frozen, repo.exactIndividual(issued.seriesUuid, issued.initialRevisionUuid))
        assertEquals(receipt, db.frozenEstimateQueries.selectV1ReceiptByRevision(issued.initialRevisionUuid).executeAsOne())
        assertEquals(reservations, db.estimateIssuanceQueries.selectAllReservations().executeAsList())
        val generations = AuditGenerations(db)
        val stamp = assertNotNull(generations.project(source.projectId))
        assertEquals(0L, stamp.projectGeneration)
        assertEquals(0L, stamp.financeGeneration)
        assertEquals(0L, generations.global().auditGeneration)
        openDesktopPriceCatalog(driver, previouslyExisting = true)
        assertEquals(stamp, generations.project(source.projectId))
        assertEquals(27L, PriceCatalogSchema.minimumInstalledVersion)
        assertEquals(27L, PriceCatalogSchema.minimumPortableRestoreVersion)
    }

    @Test
    fun localCommittedWorkAndUnrelatedChangesKeepTheirScope() = withDatabase { driver, db ->
        val source = MeasurementPricingFixture.seed(db)
        val otherId = project(db, "Independent")
        val repo = ImmutableEstimateRepository(db)
        val issued = repo.saveIndividual(FrozenIndividualEstimateProof.command(db, source), 2026, 600)
        val generations = AuditGenerations(db)
        val sourceStamp = assertNotNull(generations.project(source.projectId))
        val otherStamp = assertNotNull(generations.project(otherId))
        val initialGlobal = generations.global()

        execute(driver, "UPDATE projects SET title = 'Changed address label', updatedAt = updatedAt + 1")
        execute(driver, "UPDATE room_measurements SET lengthMeters = lengthMeters + 1, updatedAt = updatedAt + 1")
        execute(driver, "UPDATE price_items SET updatedAt = updatedAt + 1")
        execute(driver, "UPDATE calendar_settings SET zoneId = 'UTC'")
        execute(driver, "UPDATE estimate_v1_frozen SET totalCents = totalCents")
        assertEquals(initialGlobal, generations.global())
        assertEquals(sourceStamp, generations.project(source.projectId))

        execute(driver, "UPDATE estimate_revision_workflow SET status = 'SENT', version = version + 1")
        assertEquals(initialGlobal.auditGeneration + 1, generations.global().auditGeneration)
        assertEquals(initialGlobal.financeGeneration, generations.global().financeGeneration)
        val after = assertNotNull(generations.project(source.projectId))
        assertNotEquals(sourceStamp, after)
        assertEquals(otherStamp, generations.project(otherId))
        assertEquals("SENT", repo.exactIndividual(issued.seriesUuid, issued.initialRevisionUuid)?.status?.name)

        assertFalse(generations.publishIfCurrent(sourceStamp) { error("Stale publication") })
        assertFalse(generations.publishIfCurrent(initialGlobal) { error("Stale global publication") })
        assertTrue(generations.publishIfCurrent(otherStamp) {})
        val beforeRollback = generations.global()
        assertFailsWith<IllegalStateException> {
            db.transaction {
                execute(driver, "UPDATE estimate_revision_workflow SET status = 'REJECTED'")
                assertNotEquals(after, generations.project(source.projectId))
                error("Roll back business and generation together")
            }
        }
        assertEquals(after, generations.project(source.projectId))
        assertEquals(beforeRollback, generations.global())
        assertEquals("SENT", repo.exactIndividual(issued.seriesUuid, issued.initialRevisionUuid)?.status?.name)

        execute(driver, "INSERT INTO estimate_issuance_policy VALUES (1, '{}')")
        assertEquals(beforeRollback.financeGeneration, generations.global().financeGeneration)
        assertNotEquals(beforeRollback.auditGeneration, generations.global().auditGeneration)
        execute(driver, "INSERT INTO issuer_assets VALUES ('" + "a".repeat(64) + "', 'image/png', 1, 1, X'00')")
        assertTrue(generations.global().financeGeneration > beforeRollback.financeGeneration)
        assertFalse(generations.publishIfCurrent(otherStamp) { error("Wide invalidation missed") })
    }

    @Test
    fun newMeasurementInvalidatesOnlyOwnerUnlessAnExistingDocumentReferencesItsUuid() = withDatabase { driver, db ->
        val source = MeasurementPricingFixture.seed(db)
        val independent = project(db, "Independent")
        val repo = ImmutableEstimateRepository(db)
        repo.saveIndividual(FrozenIndividualEstimateProof.command(db, source), 2026, 600)
        val generations = AuditGenerations(db)
        val prior = assertNotNull(generations.project(source.projectId))
        val other = assertNotNull(generations.project(independent))

        fun addMeasurement(uuid: String) {
            val draft = MeasurementCreateDraft(source.projectId, MeasurementPrecision.ONE_MILLIMETER, "Additional room", "",
                MeasurementOutlineDraft.Template("rectangle", mapOf("length" to "4", "width" to "3")), uuid)
            MeasurementCreateStore(db) { 800 }.create(draft)
        }

        addMeasurement(newRecordUuid())
        assertNotEquals(prior, generations.project(source.projectId))
        assertEquals(other, generations.project(independent))
        assertTrue(generations.publishIfCurrent(other) {})

        // A malformed pre-existing link may become resolvable when a room is inserted.
        // Do not assume the UUID is unreferenced merely because the room does not yet exist.
        val orphanUuid = newRecordUuid()
        driver.execute(null, "UPDATE estimate_series SET measurementUuid = ? WHERE projectId = ${source.projectId}", 1) {
            bindString(0, orphanUuid)
        }
        val beforeOrphanResolution = assertNotNull(generations.project(independent))
        addMeasurement(orphanUuid)
        assertFalse(generations.publishIfCurrent(beforeOrphanResolution) { error("Orphan resolution must invalidate broadly") })
    }

    @Test
    fun ordinarySettingsUpsertsAndReplacementDoNotDirtyFrozenFinance() = withDatabase { driver, db ->
        val owner = project(db, "Independent")
        val generations = AuditGenerations(db)
        val stamp = assertNotNull(generations.project(owner))
        val statements = listOf(
            "INSERT INTO document_preferences VALUES (1, 'UAH', 1, '{}', '{}') ON CONFLICT(singleton) DO UPDATE SET currency = excluded.currency, currencyVersion = excluded.currencyVersion, moneyFormat = excluded.moneyFormat, pdfDefaults = excluded.pdfDefaults",
            "INSERT INTO document_numbering_editor VALUES (1, '{}') ON CONFLICT(singleton) DO UPDATE SET settings = excluded.settings",
            "INSERT INTO estimate_issuance_policy VALUES (1, '{}') ON CONFLICT(id) DO UPDATE SET policy = excluded.policy",
            "INSERT INTO document_sequence_floors VALUES (2026, 'INDIVIDUAL', 2) ON CONFLICT(issueYear, estimateType) DO UPDATE SET minimumNext = max(minimumNext, excluded.minimumNext)"
        )
        for (statement in statements) {
            execute(driver, statement)
            val after = generations.global()
            execute(driver, statement)
            assertEquals(after, generations.global(), "No-op settings UPSERT changed generations")
            assertEquals(stamp, generations.project(owner))
        }
        val beforeChange = generations.global()
        execute(driver, "UPDATE document_preferences SET currency = 'EUR', currencyVersion = currencyVersion + 1")
        assertTrue(generations.global().auditGeneration > beforeChange.auditGeneration)
        assertEquals(stamp, generations.project(owner))
        val beforeReplace = generations.global()
        execute(driver, "PRAGMA recursive_triggers = OFF")
        execute(driver, "INSERT OR REPLACE INTO document_numbering_editor VALUES (1, '{\"changed\":true}')")
        assertTrue(generations.global().auditGeneration > beforeReplace.auditGeneration)
        assertEquals(stamp, generations.project(owner))
        assertTrue(generations.publishIfCurrent(stamp) {})

        // Issuer assets/snapshots are shared immutable document dependencies, unlike
        // the current profile pointer. Changing the pointer must not invalidate finance.
        val digest = "b".repeat(64)
        execute(driver, "INSERT INTO issuer_snapshots VALUES ('$digest', '{}', NULL, NULL)")
        val afterSnapshot = assertNotNull(generations.project(owner))
        val profileUpsert = "INSERT INTO issuer_profile VALUES (1, '$digest') ON CONFLICT(singleton) DO UPDATE SET snapshotDigest = excluded.snapshotDigest"
        execute(driver, profileUpsert)
        val afterProfile = generations.global()
        execute(driver, profileUpsert)
        assertEquals(afterProfile, generations.global())
        assertEquals(afterSnapshot, generations.project(owner))
    }

    @Test
    fun consolidatedMembersAndCrossTableReceiptConflictsInvalidateCorrectScopes() = withDatabase { driver, db ->
        val source = MeasurementPricingFixture.seed(db)
        val otherId = project(db, "Independent")
        val owner = assertNotNull(ProjectRepository(db).find(source.projectId))
        val repo = ImmutableEstimateRepository(db)
        val issued = repo.saveIndividual(FrozenIndividualEstimateProof.command(db, source), 2026, 600)
        val quote = assertNotNull(repo.exactIndividual(issued.seriesUuid, issued.initialRevisionUuid))
        val ref = ConsolidatedDocumentRef(source.measurementUuid, issued.seriesUuid, issued.initialRevisionUuid,
            quote.frozen.consolidatedSourceProof())
        val result = ConsolidatedEstimateRepository(db).save(
            ConsolidatedSave(newRecordUuid(), owner.id, owner.uuid, null, null,
                ConsolidatedDraft("Consolidated", ConsolidatedDiscount(QuoteDiscountMode.FIXED, 0), listOf(ref))),
            LocalDate(2026, 1, 1), 700
        )
        val generations = AuditGenerations(db)
        val before = assertNotNull(generations.project(owner.id))
        val independent = assertNotNull(generations.project(otherId))
        execute(driver, "DELETE FROM consolidated_members")
        assertFalse(generations.publishIfCurrent(before) { error("Stale consolidated membership admitted") })
        assertTrue(generations.publishIfCurrent(independent) {})

        val operation = db.consolidatedQuotesQueries.revision(result.revisionUuid).executeAsOne().operationUuid
        driver.execute(null, "UPDATE estimate_save_receipts SET operationUuid = ?", 1) { bindString(0, operation) }
        assertFalse(generations.publishIfCurrent(independent) { error("Cross-table operation conflict missed") })
    }

    @Test
    fun ownershipReplacementOrphansAndRetiredProjectsRejectOldStamps() = withDatabase { driver, db ->
        val source = MeasurementPricingFixture.seed(db)
        val second = project(db, "Destination")
        val third = project(db, "Independent")
        val repo = ImmutableEstimateRepository(db)
        val issued = repo.saveIndividual(FrozenIndividualEstimateProof.command(db, source), 2026, 600)
        val generations = AuditGenerations(db)
        val global = generations.global()
        val before = assertNotNull(generations.project(source.projectId))
        val secondBefore = assertNotNull(generations.project(second))
        val thirdBefore = assertNotNull(generations.project(third))
        assertFails {
            execute(driver, "UPDATE room_measurements SET projectId = $second WHERE projectId = ${source.projectId}")
        }
        assertEquals(global, generations.global())
        execute(driver, "UPDATE estimate_series SET measurementUuid = NULL WHERE projectId = ${source.projectId}")
        val unlinked = assertNotNull(generations.project(source.projectId))
        execute(driver, "UPDATE estimate_series SET projectId = $second WHERE projectId = ${source.projectId}")
        assertTrue(assertNotNull(generations.project(source.projectId)).projectGeneration > unlinked.projectGeneration)
        assertTrue(assertNotNull(generations.project(source.projectId)).projectGeneration > before.projectGeneration)
        assertTrue(assertNotNull(generations.project(second)).projectGeneration > secondBefore.projectGeneration)
        assertEquals(thirdBefore, generations.project(third))
        driver.execute(null, "UPDATE estimate_series SET measurementUuid = ? WHERE projectId = $second", 1) {
            bindString(0, source.measurementUuid)
        }
        assertTrue(generations.global().financeGeneration > global.financeGeneration)
        assertFalse(generations.publishIfCurrent(thirdBefore) { error("Relationship fallback missed") })

        val thirdCurrent = assertNotNull(generations.project(third))
        execute(driver, "UPDATE projects SET deletedAt = 5000 WHERE id = $third")
        assertNull(generations.project(third))
        assertFalse(generations.publishIfCurrent(thirdCurrent) { error("Retired scope admitted") })

        val replacementId = project(db, "Replacement")
        val prior = assertNotNull(generations.project(replacementId))
        // recursive_triggers is deliberately off here. SQLite can omit REPLACE's implicit DELETE trigger.
        execute(driver, "PRAGMA recursive_triggers = OFF")
        execute(driver, """
            INSERT OR REPLACE INTO projects(id, title, createdAt, uuid, updatedAt)
            VALUES ($replacementId, 'Replacement active row', 700, '${prior.projectUuid}', 700)
        """.trimIndent())
        assertFalse(generations.publishIfCurrent(prior) { error("Project ID reuse admitted") })
        val beforeRowIdChange = assertNotNull(generations.project(replacementId))
        val movedId = replacementId + 500
        execute(driver, "UPDATE projects SET rowid = $movedId WHERE id = $replacementId")
        assertFalse(generations.publishIfCurrent(beforeRowIdChange) { error("Old rowid admitted") })
        assertNotNull(generations.project(movedId))
        execute(driver, "DELETE FROM projects WHERE id = $movedId")
        assertEquals(0L, scalar(driver, "SELECT count(*) FROM audit_v32_project WHERE projectId = $replacementId"))
        assertEquals(0L, scalar(driver, "SELECT count(*) FROM audit_v32_project WHERE projectId = $movedId"))

        val beforeOrphan = generations.global()
        execute(driver, "PRAGMA foreign_keys = OFF")
        execute(driver, """
            INSERT INTO estimate_revision_tombstones VALUES ('missing-revision', 700)
        """.trimIndent())
        assertTrue(generations.global().financeGeneration > beforeOrphan.financeGeneration)
        assertNotNull(repo.revision(issued.initialRevisionUuid))

        execute(driver, "UPDATE estimate_series SET projectId = 0 WHERE projectId = $second")
        val beforeUnownedWorkflow = generations.global()
        execute(driver, "UPDATE estimate_revision_workflow SET version = version + 1")
        assertTrue(generations.global().financeGeneration > beforeUnownedWorkflow.financeGeneration)
    }

    @Test
    fun malformedMetadataAndOverflowAbortWithoutMutatingBusinessRows() = withDatabase { driver, db ->
        val project = project(db, "Original")
        val generations = AuditGenerations(db)
        val initial = assertNotNull(generations.project(project))
        val global = generations.global()
        assertFails { execute(driver, "UPDATE OR IGNORE projects SET id = 0 WHERE id = $project") }
        assertEquals(initial, generations.project(project))
        assertEquals(global, generations.global())
        execute(driver, "DELETE FROM audit_v32_project WHERE projectId = $project")
        assertFailsWith<IllegalStateException> { generations.project(project) }
        assertFails { execute(driver, "UPDATE projects SET deletedAt = 700 WHERE id = $project") }
        assertFailsWith<IllegalStateException> { PriceCatalogSchema.verifyStructure(driver) }
        assertNotNull(ProjectRepository(db).find(project))
        execute(driver, "INSERT INTO audit_v32_project VALUES ($project, ${initial.projectGeneration})")
        execute(driver, "PRAGMA ignore_check_constraints = ON")
        execute(driver, "UPDATE audit_v32_generation SET financeGeneration = 'malformed'")
        assertFailsWith<IllegalStateException> { generations.global() }
        assertFails { execute(driver, "UPDATE projects SET deletedAt = 700 WHERE id = $project") }
        assertNotNull(ProjectRepository(db).find(project))
        execute(driver, "UPDATE audit_v32_generation SET financeGeneration = 0, auditGeneration = 9223372036854775807")
        execute(driver, "PRAGMA ignore_check_constraints = OFF")
        assertFails { execute(driver, "UPDATE OR IGNORE projects SET deletedAt = 700 WHERE id = $project") }
        assertEquals(Long.MAX_VALUE, generations.global().auditGeneration)
        assertNotNull(ProjectRepository(db).find(project))
        execute(driver, "DELETE FROM audit_v32_generation")
        assertFailsWith<IllegalStateException> { generations.global() }
        assertFails { execute(driver, "UPDATE OR IGNORE projects SET deletedAt = 700 WHERE id = $project") }
        assertNotNull(ProjectRepository(db).find(project))
    }

    @Test
    fun restoredEpochAndDifferentDatabaseRejectClonedPublicationTokens() = withDatabase { driver, db ->
        val projectId = project(db, "Restore")
        val generations = AuditGenerations(db)
        val original = generations.global()
        val prior = assertNotNull(generations.project(projectId))
        rotateRestoredAuditEpoch(driver)
        val restored = generations.global()
        assertEquals(original.copy(replacementEpoch = restored.replacementEpoch), restored)
        assertNotEquals(original.replacementEpoch, restored.replacementEpoch)
        assertFalse(generations.publishIfCurrent(prior) { error("Old epoch admitted") })
        assertTrue(generations.publishIfCurrent(assertNotNull(generations.project(projectId))) {})
        withDatabase { _, otherDb ->
            project(otherDb, "Independent database")
            assertFalse(AuditGenerations(otherDb).publishIfCurrent(restored) { error("Foreign DB admitted") })
        }
    }

    @Test
    fun missingOrRewrittenTriggerIsRejectedEvenWithSameName() = withDatabase { driver, _ ->
        execute(driver, "DROP TRIGGER audit_v32_projects_insert")
        execute(driver, "CREATE TRIGGER audit_v32_projects_insert AFTER INSERT ON projects BEGIN SELECT 1; END")
        assertFailsWith<SchemaFingerprintMismatch> { PriceCatalogSchema.verifyStructure(driver) }
        assertFailsWith<SchemaFingerprintMismatch> { PriceCatalogSchema.verifyStructure(driver, 31) }
    }

    private fun project(db: PrototypeDatabase, title: String) =
        ProjectRepository(db).createReturningId(null, title, createdAt = 500)

    private fun installCorrectedV32(driver: JdbcSqliteDriver) {
        removeAuditGenerationSchema(driver)
        PriceCatalogSchema.migrate(driver, 31, 32)
        execute(driver, "PRAGMA user_version = 32")
        PriceCatalogSchema.verifyStructure(driver, 32)
    }

    private fun scalar(driver: JdbcSqliteDriver, sql: String) = PriceNameUniquenessProof.scalar(driver, sql)

    private fun execute(driver: JdbcSqliteDriver, sql: String) { driver.execute(null, sql, 0) }

    private fun withDatabase(block: (JdbcSqliteDriver, PrototypeDatabase) -> Unit) {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            execute(driver, "PRAGMA foreign_keys = ON")
            PriceCatalogSchema.create(driver)
            block(driver, PrototypeDatabase(driver))
        }
    }
}
