package com.andreyceilings.shared.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import com.andreyceilings.shared.estimate.*
import com.andreyceilings.shared.livepricing.*
import com.andreyceilings.shared.prices.*
import com.andreyceilings.shared.settings.DocumentPreferencesRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.datetime.LocalDate
import kotlin.test.*

/** Run against two independent databases with the platform's existing schema/driver. */
object PriceCsvPersistenceProof {
    suspend fun run(source: SqlDriver, target: SqlDriver) {
        val db = PrototypeDatabase(source)
        val otherDb = PrototypeDatabase(target)
        val date = LocalDate(2026, 12, 3)
        val fixture = MeasurementPricingFixture.seed(db)
        StarterPriceCatalog.initialize(db)
        StarterPriceCatalog.initialize(otherDb)
        val prices = PriceRepository(db)
        val canvas = assertNotNull(prices.find(fixture.priceId))
        val emptyGroup = prices.groups.create("CSV empty group", 500)
        val csv = PriceCsvStore(db, { 900 })
        val otherCsv = PriceCsvStore(otherDb, { 910 })
        val other = PriceRepository(otherDb)
        val ownStarter = other.all().single { it.code == "canvas.pvc_matte" }
        val selection = db.measurementElementsQueries.selectForMeasurement(fixture.measurementUuid).executeAsList()
        val preferences = DocumentPreferencesRepository(db).load()

        val individuals = ImmutableEstimateRepository(db)
        val initial = individuals.saveIndividual(FrozenIndividualEstimateProof.command(db, fixture), date, 600)
        val first = assertNotNull(individuals.exactIndividual(initial.seriesUuid, initial.initialRevisionUuid))
        val consolidated = ConsolidatedEstimateRepository(db)
        val project = assertNotNull(ProjectRepository(db).find(fixture.projectId))
        val reference = ConsolidatedDocumentRef(fixture.measurementUuid, first.seriesUuid, first.revisionUuid,
            first.frozen.consolidatedSourceProof())
        val consolidatedResult = consolidated.save(ConsolidatedSave(newRecordUuid(), project.id, project.uuid,
            null, null, ConsolidatedDraft("CSV proof", ConsolidatedDiscount(QuoteDiscountMode.FIXED, 0), listOf(reference))),
            date, 610)

        val selected = csv.export(setOf(emptyGroup, canvas.groupUuid))
        val selectedText = selected.decodeToString()
        assertTrue(selectedText.contains("CSV empty group"))
        assertFalse(selectedText.contains("canvas.pvc_matte"))
        val all = csv.export(null)
        val plan = otherCsv.preview(all, PriceCsvMode.ALL_PARAMETERS)
        assertEquals(4, plan.counts[PriceCsvStatus.NEW])

        // Throw on the second item after groups and the first item have already been written.
        var insertedItems = 0
        val fault = object : SqlDriver by target {
            override fun <R> executeQuery(
                identifier: Int?, sql: String, mapper: (SqlCursor) -> QueryResult<R>,
                parameters: Int, binders: (SqlPreparedStatement.() -> Unit)?
            ): QueryResult<R> {
                if (sql.contains("INSERT INTO price_items") && ++insertedItems == 2) throw InjectedFailure()
                return target.executeQuery(identifier, sql, mapper, parameters, binders)
            }
        }
        val faulty = PriceCsvStore(PrototypeDatabase(fault), { 999 })
        val unchanged = otherCsv.export(null)
        assertFailsWith<InjectedFailure> { faulty.apply(faulty.preview(all, PriceCsvMode.ALL_PARAMETERS)) }
        assertEquals(2, insertedItems)
        assertContentEquals(unchanged, otherCsv.export(null))

        coroutineScope {
            val a = async { otherCsv.apply(plan) }
            val b = async { otherCsv.apply(plan) }
            assertEquals(setOf(PriceCsvApplyResult.APPLIED, PriceCsvApplyResult.ALREADY_APPLIED), setOf(a.await(), b.await()))
        }
        assertEquals(ownStarter, other.find(ownStarter.id))
        assertEquals(canvas.uuid, other.all().single { it.code == canvas.code }.uuid)
        assertNotNull(other.groups.find(emptyGroup))
        val secondPreview = otherCsv.preview(all, PriceCsvMode.ALL_PARAMETERS)
        assertFalse(secondPreview.hasWrites)
        assertFalse(secondPreview.isPartial)
        assertEquals(PriceCsvApplyResult.APPLIED, otherCsv.apply(secondPreview))
        assertEquals(ownStarter.updatedAt, other.find(ownStarter.id)?.updatedAt)

        // Change just the selected canvas CSV line.
        val changed = editPrice(selected, canvas.code, "25,50")
        val preview = csv.preview(changed, PriceCsvMode.PRICES_ONLY)
        assertEquals(1, preview.counts[PriceCsvStatus.UPDATED])
        assertEquals(canvas, prices.find(canvas.id))
        // Same timestamp, different content. Compare exact state under the writer gate.
        source.execute(null, "UPDATE price_items SET price = 11 WHERE id = ?", 1) { bindLong(0, canvas.id) }
        assertEquals(canvas.updatedAt, prices.find(canvas.id)?.updatedAt)
        assertEquals(PriceCsvApplyResult.STALE, csv.apply(preview))
        assertEquals(11.0, prices.find(canvas.id)?.price)

        val later = individuals.appendIndividual(FrozenRevisionProof.request(db, fixture, initial.seriesUuid), 620)
        val consolidatedBefore = assertNotNull(consolidated.read(consolidatedResult.revisionUuid))
        val consolidatedRow = db.consolidatedQuotesQueries.revision(consolidatedResult.revisionUuid).executeAsOne()
        val revisions = individuals.revisions(initial.seriesUuid)
        val exactV1 = db.frozenEstimateQueries.selectFrozenV1(initial.seriesUuid).executeAsOne()
        val exactV2 = assertNotNull(individuals.exactIndividual(initial.seriesUuid, later.initialRevisionUuid))
        val historyBefore = listOf(first, exactV2)
        val live = LivePricingReader(db)
        val liveBefore = assertIs<PricingReadResult.Loaded>(live.read(project.id, fixture.measurementUuid))
            .buildPreview().confirmedTotalCents
        val fresh = csv.preview(changed, PriceCsvMode.PRICES_ONLY)
        assertEquals(PriceCsvApplyResult.STALE, otherCsv.apply(fresh))
        assertEquals(PriceCsvApplyResult.APPLIED, csv.apply(fresh))
        assertEquals(canvas.copy(price = 25.5, updatedAt = 900), prices.find(canvas.id))
        assertEquals(exactV1, db.frozenEstimateQueries.selectFrozenV1(initial.seriesUuid).executeAsOne())
        assertEquals(historyBefore, historyBefore.map { individuals.exactIndividual(it.seriesUuid, it.revisionUuid) })
        assertEquals(revisions, individuals.revisions(initial.seriesUuid))
        assertEquals(consolidatedRow, db.consolidatedQuotesQueries.revision(consolidatedResult.revisionUuid).executeAsOne())
        assertEquals(consolidatedBefore, consolidated.read(consolidatedResult.revisionUuid))
        assertEquals(selection, db.measurementElementsQueries.selectForMeasurement(fixture.measurementUuid).executeAsList())
        assertEquals(preferences, DocumentPreferencesRepository(db).load())
        assertNotEquals(liveBefore, assertIs<PricingReadResult.Loaded>(live.read(project.id, fixture.measurementUuid))
            .buildPreview().confirmedTotalCents)

        val retired = csv.preview(selected, PriceCsvMode.PRICES_ONLY)
        csv.retire()
        assertEquals(PriceCsvApplyResult.STALE, csv.apply(retired))
        assertEquals(25.5, prices.find(canvas.id)?.price)
    }

    private class InjectedFailure : IllegalStateException()

    private fun editPrice(bytes: ByteArray, code: String, price: String): ByteArray =
        bytes.decodeToString().split("\r\n").joinToString("\r\n") { line ->
            if (line.endsWith(";$code")) {
                // In this fixture all name cells are single-line and semicolon-free.
                line.split(';').toMutableList().apply { set(3, price) }.joinToString(";")
            } else line
        }.encodeToByteArray()
}
