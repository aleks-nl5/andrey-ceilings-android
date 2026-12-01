package com.andreyceilings.shared.db

import com.andreyceilings.shared.estimate.NumberingEditorRepository
import com.andreyceilings.shared.estimate.ProfileSaveResult
import com.andreyceilings.shared.money.EstimateMoneyFormat
import com.andreyceilings.shared.profile.IssuerFields
import com.andreyceilings.shared.profile.IssuerImage
import com.andreyceilings.shared.profile.IssuerProfile
import com.andreyceilings.shared.settings.DocumentPreferencesRepository
import com.andreyceilings.shared.settings.PdfDefaults
import kotlin.io.encoding.Base64

import app.cash.sqldelight.db.SqlDriver
import com.andreyceilings.shared.livepricing.*
import com.andreyceilings.shared.measurement.MeasurementElement
import com.andreyceilings.shared.measurement.reduce
import kotlin.test.*

/** Encrypted physical DB snapshot portability, independent of a future native host backup UI. */
object BusinessRolePortableProof {
    data class Evidence(val projectId: Long, val measurementUuid: String,
        val elements: List<MeasurementElement>, val preview: LiveEstimatePreview, val frozenRows: List<List<String?>>)

    suspend fun snapshot(driver: SqlDriver, destination: String): Evidence {
        val db = PrototypeDatabase(driver)
        val fixture = MeasurementPricingFixture.seed(db)
        val reader = LivePricingReader(db)
        val source = assertIs<PricingReadResult.Loaded>(reader.read(fixture.projectId, fixture.measurementUuid))
        assertTrue(source.buildPreview().canFinalizeFull)
        val history = com.andreyceilings.shared.estimate.ImmutableEstimateRepository(db)
        history.configureNumberPolicy(com.andreyceilings.shared.estimate.EstimateNumberPolicy("{prefix}/{yearShort}/{sequence}"))
        val png = Base64.decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAusB9Y9ZQmcAAAAASUVORK5CYII=")
        val logo = IssuerImage.checked(IssuerImage.PNG, 1, 1, png)
        val issuer = IssuerProfile(IssuerFields(givenName = "Sample", familyName = "Issuer"), logo, logo)
        assertEquals(ProfileSaveResult.SAVED, NumberingEditorRepository(db).replaceProfile(issuer, null, null))
        val settings = DocumentPreferencesRepository(db)
        assertTrue(settings.saveCurrency(settings.load(), "EUR", EstimateMoneyFormat(useCode = true)))
        assertTrue(settings.savePdf(PdfDefaults(), PdfDefaults(signature = true)))
        val saved = history.saveIndividual(FrozenIndividualEstimateProof.command(db, fixture), 2026, 600)
        assertTrue(history.setWorkflowStatus(saved.initialRevisionUuid, 1, com.andreyceilings.shared.estimate.EstimateWorkflowStatus.SENT, 601))
        val measurement = MeasurementRepository(db).findByUuid(fixture.measurementUuid)!!
        val edit = com.andreyceilings.shared.measurement.MeasurementEditStore(db) { 602 }
        val original = edit.load(fixture.projectId, measurement.id)
        edit.update(original, original.draft.reduce(com.andreyceilings.shared.measurement.MeasurementCreateIntent.Dimension("length", "4.12"))
            .reduce(com.andreyceilings.shared.measurement.MeasurementCreateIntent.Dimension("width", "3.34")))
        history.appendIndividual(FrozenRevisionProof.request(db, fixture, saved.seriesUuid), 602)
        assertTrue(history.selectRevision(saved.seriesUuid, saved.initialRevisionUuid, 1, 603))
        val fixed = FrozenRevisionProof.presenter(db, fixture).also {
            it.editDiscount("0.01", QuoteDiscountMode.FIXED, confirmed = true)
        }
        val fixedSeries = FrozenRevisionProof.withLegacyAlternative(driver, listOf(saved.seriesUuid), fixture.measurementUuid) {
            history.saveIndividual(checkNotNull(fixed.saveRequest(fixture.projectId, "Exact one cent")), 2026, 604)
        }
        val fixedQuote = assertNotNull(history.exactIndividual(fixedSeries.seriesUuid, fixedSeries.initialRevisionUuid))
        assertEquals(5, fixedQuote.frozen.formatVersion)
        assertEquals(1L, fixedQuote.frozen.amounts.discountCents)
        assertEquals(QuoteDiscountMode.FIXED, fixedQuote.frozen.amounts.discountMode)
        assertTrue(history.deleteIndividualRevision(fixedSeries.seriesUuid, fixedQuote.revisionUuid, 1, 605))
        assertEquals(fixedQuote.frozen, com.andreyceilings.shared.estimate.decodeFrozenIndividualEstimate(db.frozenRevisionQueries
            .selectHistoricalExactRevision(fixedSeries.seriesUuid, fixedQuote.revisionUuid).executeAsOne().payload))
        verifyFrozenEstimateContents(driver)
        val current = assertIs<PricingReadResult.Loaded>(reader.read(fixture.projectId, fixture.measurementUuid))
        assertTrue(history.individualHistory(saved.seriesUuid).any { it.frozen.rows.any { row -> row.line.quantityRoundingPolicy != null } })
        val evidence = Evidence(fixture.projectId, fixture.measurementUuid, current.source.elements, current.buildPreview(), frozenRows(driver))
        reader.closeReads()
        // SQLite's snapshot operation includes committed WAL pages, never a raw live-file copy.
        driver.execute(null, "VACUUM INTO '${destination.replace("'", "''")}'", 0)
        return evidence
    }

    suspend fun verify(restored: SqlDriver, expected: Evidence) {
        PriceCatalogSchema.verifyStructure(restored)
        verifyFrozenEstimateContents(restored)
        val reader = LivePricingReader(PrototypeDatabase(restored))
        val source = assertIs<PricingReadResult.Loaded>(reader.read(expected.projectId, expected.measurementUuid))
        assertEquals(expected.elements, source.source.elements)
        assertEquals(expected.preview, source.buildPreview())
        reader.closeReads()
        assertEquals(expected.frozenRows, frozenRows(restored))
    }
    private fun frozenRows(driver: SqlDriver) = listOf("estimate_issuance_policy", "estimate_number_reservations", "estimate_revision_tombstones", "estimate_series", "estimate_revision_workflow", "estimate_revision_choice", "estimate_revision_frozen", "estimate_revision_receipts", "estimate_revisions", "estimate_v1_frozen", "estimate_workflow", "estimate_save_receipts",
        "issuer_assets", "issuer_snapshots", "issuer_profile", "issuer_individual_revisions", "document_preferences",
        "document_numbering_editor", "document_sequence_floors").flatMap { table ->
        val columns = MeasurementElementMigrationProof.rows(driver, "PRAGMA table_info($table)", 6).map { it[1]!! }
        MeasurementElementMigrationProof.rows(driver, "SELECT " + columns.joinToString { "quote($it)" } + " FROM $table ORDER BY 1", columns.size).map { listOf(table) + it }
    }
}
