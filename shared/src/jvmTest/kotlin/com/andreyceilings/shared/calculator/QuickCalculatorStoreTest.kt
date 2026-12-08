package com.andreyceilings.shared.calculator

import app.cash.sqldelight.Query
import app.cash.sqldelight.db.AfterVersion
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.db.*
import com.andreyceilings.shared.livepricing.*
import com.andreyceilings.shared.measurement.MeasurementOutlineDraft
import com.andreyceilings.shared.measurement.MeasurementCreateIntent
import com.andreyceilings.shared.measurement.MeasurementEditStore
import com.andreyceilings.shared.measurement.reduce
import com.andreyceilings.shared.money.EstimateMoneyFormat
import com.andreyceilings.shared.settings.DocumentPreferencesRepository
import com.andreyceilings.shared.profile.IssuerFields
import com.andreyceilings.shared.profile.IssuerProfile
import com.andreyceilings.shared.profile.IssuerProfileRepository
import com.andreyceilings.shared.settings.PdfDefaults
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.nio.file.Files
import java.util.Properties
import kotlin.test.*

class QuickCalculatorStoreTest {
    @Test fun standaloneUsesTheSameResolvedAmountsAsCeilingPricingWithoutWrites() = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver)
            val db = PrototypeDatabase(driver)
            val fixture = MeasurementPricingFixture.seed(db)
            val saved = assertIs<PricingReadResult.Loaded>(LivePricingReader(db).read(fixture.projectId, fixture.measurementUuid))
            val preview = saved.buildPreview()
            val active = saved.catalog.items.associateBy { it.uuid }
            fun selected(role: BusinessRole) = QuickLineInput(active.getValue(preview.priceableLines.single { it.businessRole == role }.catalogItemUuid))
            val store = QuickCalculatorStore(db)
            val draft = QuickDraft(outline = rectangle, canvas = selected(BusinessRole.CANVAS),
                profile = selected(BusinessRole.PRIMARY_PROFILE))

            val before = totalChanges(driver)
            val catalog = assertNotNull(store.readCatalog())
            store.edit { draft }
            val result = assertNotNull(calculateQuick(store.draft.value, MeasurementPrecision.ONE_MILLIMETER, catalog.prices).complete)
            assertEquals(preview.confirmedTotalCents, result.amounts.finalCents)
            assertEquals(preview.priceableLines.associate { it.catalogItemUuid to it.totalCents },
                result.lines.associate { it.item.uuid to it.totalCents })
            val pdf = assertNotNull(store.preparePdf(result, catalog.prices, QuickCalculatorPreferences(), EstimateMoneyFormat())).document
            assertEquals(result.amounts, pdf.amounts)
            assertEquals(before, totalChanges(driver))
            assertTrue(db.estimateIssuanceQueries.selectAllReservations().executeAsList().isEmpty())
            assertNull(db.calculatorPreferencesQueries.selectCalculatorPreferences().executeAsOneOrNull())

            store.retire()
            assertNull(store.readCatalog())
            assertNull(store.preparePdf(result, catalog.prices, QuickCalculatorPreferences(), EstimateMoneyFormat()))
            assertEquals(QuickDraft(), store.draft.value)
            assertEquals(QuickDraft(), QuickCalculatorStore(db).draft.value)
        }
    }

    @Test fun priceObservationAndExportValidationRejectAnOldSnapshot() = runBlocking {
        // The observer reads transactions on Dispatchers.Default while this test writes
        // from the caller. A JDBC :memory: database shares one connection, unlike
        // file-backed production databases; use separate connections and real WAL.
        val directory = Files.createTempDirectory("p9-catalog-observer").toFile()
        val file = directory.resolve("catalog.db")
        val properties = Properties().apply {
            setProperty("busy_timeout", "5000")
            setProperty("foreign_keys", "true")
        }
        try {
            JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}", properties).use { driver ->
                val journal = driver.executeQuery(null, "PRAGMA journal_mode=WAL", { cursor ->
                    check(cursor.next().value)
                    QueryResult.Value(checkNotNull(cursor.getString(0)))
                }, 0).value
                assertEquals("wal", journal.lowercase())
                PriceCatalogSchema.create(driver)
                val db = PrototypeDatabase(driver)
                val store = QuickCalculatorStore(db)
                store.edit { it.copy(outline = rectangle, discount = "12") }
                val events = Channel<QuickCatalogState>(Channel.UNLIMITED)
                val collector = launch { store.observeCatalog().collect { events.send(it) } }
                suspend fun awaitCatalog(expected: String, matches: (QuickCatalog) -> Boolean = { true }): QuickCatalog {
                    val seen = mutableListOf<String>()
                    val catalog = withTimeoutOrNull(5_000) {
                        var state = events.receive()
                        while (state !is QuickCatalogState.Ready || !matches(state.catalog)) {
                            seen += when (state) {
                                is QuickCatalogState.Ready -> "Ready(currency=${state.catalog.prices.currency}, groups=${state.catalog.groups.values.sorted()})"
                                QuickCatalogState.Loading -> "Loading"
                                QuickCatalogState.Unavailable -> "Unavailable"
                            }
                            state = events.receive()
                        }
                        state.catalog
                    }
                    return assertNotNull(catalog, "Catalog did not publish $expected; preceding states: $seen")
                }
                try {
                    val older = awaitCatalog("initial catalog")
                    assertNull(store.draft.value.canvas)
                    assertNull(store.draft.value.profile)
                    assertNull(calculateQuick(store.draft.value, MeasurementPrecision.ONE_CENTIMETER, older.prices).complete)
                    store.edit { it.copy(
                        canvas = QuickLineInput(older.prices.items.single { item -> item.code == "canvas.pvc_matte" }),
                        profile = QuickLineInput(older.prices.items.single { item -> item.code == "profile.standard_alu" }),
                    ) }
                    val draft = store.draft.value
                    val result = assertNotNull(calculateQuick(draft, MeasurementPrecision.ONE_CENTIMETER, older.prices).complete)
                    val repo = PriceRepository(db)
                    val canvas = repo.all().single { it.code == "canvas.pvc_matte" }
                    repo.updateSalePrice(canvas, 100.01, canvas.updatedAt + 1)
                    val latest = awaitCatalog("updated canvas price") { catalog ->
                        catalog.prices.items.single { it.uuid == canvas.uuid }.salePrice == 100.01
                    }
                    assertNotEquals(older.prices, latest.prices)
                    val fresh = assertNotNull(calculateQuick(draft, MeasurementPrecision.ONE_CENTIMETER, latest.prices).complete)
                    assertEquals(10001L, fresh.lines.first().priceCents)
                    assertEquals(draft, store.draft.value)
                    assertNull(store.preparePdf(result, older.prices, QuickCalculatorPreferences(), EstimateMoneyFormat()))
                    val prefs = QuickCalculatorPreferencesRepository(db)
                    val oldPrefs = prefs.load()
                    val money = DocumentPreferencesRepository(db).load().moneyFormat
                    assertTrue(store.canExportText(latest.prices, oldPrefs, money))
                    assertFalse(store.canExportText(older.prices, oldPrefs, money))
                    val changedPrefs = oldPrefs.copy(pdfDrawing = false, detailedText = false)
                    assertTrue(prefs.save(oldPrefs, changedPrefs))
                    assertFalse(store.canExportText(latest.prices, oldPrefs, money))
                    assertNull(store.preparePdf(fresh, latest.prices, oldPrefs, money))
                    assertTrue(store.canExportText(latest.prices, changedPrefs, money))
                    assertNull(assertNotNull(store.preparePdf(fresh, latest.prices, changedPrefs, money)).document.drawing)
                    val documents = DocumentPreferencesRepository(db)
                    val current = documents.load()
                    val changedFormat = current.moneyFormat.copy(fixedFraction = !current.moneyFormat.fixedFraction)
                    assertTrue(documents.saveCurrency(current, current.currency, changedFormat))
                    assertFalse(store.canExportText(latest.prices, changedPrefs, money))
                    assertNull(store.preparePdf(fresh, latest.prices, changedPrefs, money))
                    assertTrue(store.canExportText(latest.prices, changedPrefs, changedFormat))

                    val groups = PriceGroupRepository(db)
                    val group = assertNotNull(groups.find(canvas.groupUuid))
                    val renamed = "P9 observed group"
                    groups.rename(group.uuid, group.updatedAt, renamed, group.updatedAt + 1)
                    assertEquals(renamed, groups.find(group.uuid)?.name)
                    val renamedCatalog = awaitCatalog("renamed group") { it.groups[group.uuid] == renamed }
                    assertEquals(renamed, renamedCatalog.groups[group.uuid])
                    assertFalse(store.canExportText(latest.prices, changedPrefs, changedFormat))

                    val currentCurrency = documents.load()
                    val currency = if (currentCurrency.currency == "EUR") "USD" else "EUR"
                    assertTrue(documents.saveCurrency(currentCurrency, currency, changedFormat))
                    val convertedCatalog = awaitCatalog("updated currency") { it.prices.currency == currency }
                    assertEquals(currentCurrency.currencyVersion + 1, convertedCatalog.prices.currencyVersion)
                    val converted = assertNotNull(calculateQuick(draft, MeasurementPrecision.ONE_CENTIMETER, convertedCatalog.prices).complete)
                    assertEquals(currency, converted.currency)
                    assertEquals(fresh.amounts, converted.amounts)
                    assertEquals(draft, store.draft.value)
                    assertFalse(store.canExportText(renamedCatalog.prices, changedPrefs, changedFormat))
                    assertTrue(store.canExportText(convertedCatalog.prices, changedPrefs, changedFormat))
                } finally {
                    collector.cancelAndJoin()
                    store.retire()
                    events.cancel()
                }
            }
        } finally {
            assertTrue(directory.deleteRecursively(), "Temporary observer database cleanup failed")
        }
    }

    @Test fun catalogInvalidationsIgnoreBusinessAndIssuerRowsButObservePricesGroupsAndCurrency() {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            PriceCatalogSchema.create(driver)
            val db = PrototypeDatabase(driver)
            // Build the fixture before attaching the listener: creating a catalog
            // item itself is a relevant change, unlike its later placement.
            val fixture = PointPlacementProof.fixture(db)
            val query = db.livePricingQueries.selectQuickCatalogInvalidations()
            var invalidations = 0
            val listener = Query.Listener { invalidations++ }
            query.addListener(listener)
            try {
                ProjectRepository(db).createReturningId(null, "Unrelated project", createdAt = 900)
                assertEquals(0, invalidations, "Project creation must not invalidate the catalog")
                val edit = MeasurementEditStore(db) { 100 }
                val original = edit.load(fixture.project, fixture.id)
                edit.update(original, original.draft.reduce(MeasurementCreateIntent.Dimension("length", "5.2")))
                val measurement = assertNotNull(MeasurementRepository(db).find(fixture.id))
                assertTrue(measurement.updatedAt > fixture.contourVersion)
                assertEquals(0, invalidations, "Geometry change must not invalidate the catalog")
                val elements = MeasurementElementRepository(db)
                elements.createWish(fixture.element.measurementUuid, "Unrelated wish", 101)
                assertEquals(0, invalidations, "Element change must not invalidate the catalog")
                val element = assertNotNull(elements.find(fixture.element.uuid))
                val point = PointPlacementRepository(db).addPoint(element.version, measurement.updatedAt, 1000, 1000, 102)
                assertEquals(point, PointPlacementRepository(db).find(point.uuid))
                assertEquals(0, invalidations, "Point placement must not invalidate the catalog")
                db.transaction {
                    IssuerProfileRepository(db).saveInTransaction(IssuerProfile(IssuerFields(givenName = "Installer")))
                }
                val prefs = QuickCalculatorPreferencesRepository(db)
                val before = prefs.load()
                assertTrue(prefs.save(before, before.copy(screenDrawing = false)))
                assertEquals(0, invalidations)

                val prices = PriceRepository(db)
                val canvas = prices.all().single { it.code == "canvas.pvc_matte" }
                prices.updateSalePrice(canvas, 100.01, canvas.updatedAt + 1)
                assertTrue(invalidations > 0, "Price change must invalidate the calculator")

                invalidations = 0
                val groups = PriceGroupRepository(db)
                val group = checkNotNull(groups.find(canvas.groupUuid))
                groups.rename(group.uuid, group.updatedAt, "P9 renamed group", group.updatedAt + 1)
                assertTrue(invalidations > 0, "Group change must invalidate the calculator")

                invalidations = 0
                val documents = DocumentPreferencesRepository(db)
                val current = documents.load()
                val currency = if (current.currency == "EUR") "USD" else "EUR"
                assertTrue(documents.saveCurrency(current, currency, current.moneyFormat))
                assertTrue(invalidations > 0, "Currency change must invalidate the calculator")
            } finally {
                query.removeListener(listener)
            }
        }
    }

    @Test fun migratedV30DefaultsAndV31PreferencesReopenWithBusinessRowsIntact() {
        val file = Files.createTempFile("p9-preferences", ".db")
        fun open() = JdbcSqliteDriver("jdbc:sqlite:$file")
        val edited = QuickCalculatorPreferences(screenDrawing = false, pdfDrawing = true, detailedText = false)
        try {
            open().use { driver ->
                PriceCatalogSchema.create(driver)
                removeAuditGenerationSchema(driver)
                driver.execute(null, "DROP TABLE calculator_preferences", 0)
                driver.execute(null, "PRAGMA user_version=30", 0)
                PriceCatalogSchema.verifyStructure(driver, 30)
                val db = PrototypeDatabase(driver)
                ProjectRepository(db).createReturningId(null, "Existing project", createdAt = 900)
                assertFailsWith<IllegalStateException> {
                    PriceCatalogSchema.migrate(driver, 30, 31, AfterVersion(30) { error("Inject rollback") })
                }
                PriceCatalogSchema.verifyStructure(driver, 30)
                openDesktopPriceCatalog(driver, true)
                val preferences = QuickCalculatorPreferencesRepository(db)
                val default = QuickCalculatorPreferences()
                assertEquals(default, preferences.load())
                assertEquals(PriceCatalogSchema.version, scalar(driver, "PRAGMA user_version"))
                assertTrue(preferences.save(default, edited))
                assertFalse(preferences.save(default, default))
            }
            open().use { driver ->
                openDesktopPriceCatalog(driver, true)
                val db = PrototypeDatabase(driver)
                assertEquals(edited, QuickCalculatorPreferencesRepository(db).load())
                assertEquals("Existing project", ProjectRepository(db).all().single().title)
                assertFails { driver.execute(null, "UPDATE calculator_preferences SET screenDrawing = 2", 0) }
                assertEquals(edited, QuickCalculatorPreferencesRepository(db).load())
                db.transaction {
                    driver.execute(null, "PRAGMA ignore_check_constraints = ON", 0)
                    try {
                        driver.execute(null, "UPDATE calculator_preferences SET screenDrawing = 2", 0)
                        assertFailsWith<IllegalStateException> { PriceCatalogSchema.verifyStructure(driver) }
                    } finally {
                        driver.execute(null, "PRAGMA ignore_check_constraints = OFF", 0)
                    }
                    rollback()
                }
                assertEquals(edited, QuickCalculatorPreferencesRepository(db).load())
            }
        } finally {
            Files.deleteIfExists(file)
        }
    }

    @Test fun preliminaryIssuerProjectionContainsOnlyAllowedProfileFields() {
        val issuer = IssuerProfile(IssuerFields(givenName = "First", familyName = "Last", company = "Company",
            phone = "+380123456789", email = "owner@example.test", taxId = "Excluded tax",
            legalAddress = "Excluded legal", iban = "Excluded bank account", bank = "Excluded bank",
            signatureRole = "Excluded signature role"))
        val pdf = issuer.quickPdfIssuer(PdfDefaults(legal = true, bank = true, signature = true))
        assertEquals(QuickPdfIssuer("First Last", "Company", listOf("+380123456789", "owner@example.test"), null), pdf)
        assertEquals(QuickPdfIssuer("", "", emptyList(), null),
            issuer.quickPdfIssuer(PdfDefaults(person = false, company = false, contacts = false)))
    }

    private fun totalChanges(driver: SqlDriver) = scalar(driver, "SELECT total_changes()")

    private fun scalar(driver: SqlDriver, query: String): Long = driver.executeQuery(null, query, { cursor ->
        check(cursor.next().value)
        QueryResult.Value(checkNotNull(cursor.getLong(0)))
    }, 0).value

    private val rectangle = MeasurementOutlineDraft.Template("rectangle", mapOf("length" to "4", "width" to "3"))
}
