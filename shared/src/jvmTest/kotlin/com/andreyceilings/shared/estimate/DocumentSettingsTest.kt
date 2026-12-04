package com.andreyceilings.shared.estimate

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.andreyceilings.shared.db.*
import com.andreyceilings.shared.livepricing.QuoteDiscountMode
import com.andreyceilings.shared.money.*
import com.andreyceilings.shared.profile.*
import com.andreyceilings.shared.settings.DocumentPreferencesRepository
import com.andreyceilings.shared.settings.PdfDefaults
import com.andreyceilings.shared.settings.PdfLanguage
import com.andreyceilings.shared.localization.AppLanguage
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import java.util.Base64
import kotlin.test.*

class DocumentSettingsTest {
    @Test fun pdfLanguageUsesTheExistingJsonFieldAndRejectsUnknownValues() = database { _, db ->
        val repository = DocumentPreferencesRepository(db)
        assertEquals(PdfLanguage.UKRAINIAN, frozenEstimateJson.decodeFromString<PdfDefaults>("{}").language)
        assertEquals(PdfLanguage.UKRAINIAN,
            frozenEstimateJson.decodeFromString<PdfDefaults>("""{"language":"uk"}""").language)
        assertFailsWith<kotlinx.serialization.SerializationException> {
            frozenEstimateJson.decodeFromString<PdfDefaults>("""{"language":"fr"}""")
        }
        for (language in PdfLanguage.entries) {
            val current = repository.load().pdf
            assertTrue(repository.savePdf(current, current.copy(language = language)))
            assertEquals(language, DocumentPreferencesRepository(db).load().pdf.language)
        }
    }

    @Test fun previewSettingsResolveTheEditedLanguageAndRegionalFormat() = runBlocking {
        val original = DocumentPresentationOptions(emptyList(), pdf = PdfDefaults(language = PdfLanguage.UKRAINIAN))
        val edited = original.copy(pdf = original.pdf.copy(language = PdfLanguage.ENGLISH))
        val format = EstimateMoneyFormat(region = com.andreyceilings.shared.localization.RegionalFormat.forTag("sv-SE"))
        val palette = com.andreyceilings.shared.theme.PaletteEnvironment()
        val resolved = edited.resolvePreviewPresentation(AppLanguage.UKRAINIAN, palette, format)
        assertEquals(AppLanguage.ENGLISH, resolved.language)
        assertEquals("Work estimate", PdfStrings(resolved.language).individualLabels().heading)
        assertEquals(format, resolved.moneyFormat)
        assertEquals(PdfLanguage.UKRAINIAN, original.pdf.language)
        val followsUi = edited.copy(pdf = edited.pdf.copy(language = PdfLanguage.INTERFACE))
        assertEquals(AppLanguage.UKRAINIAN, followsUi.resolvePreviewPresentation(AppLanguage.UKRAINIAN, palette, format).language)
        assertNotEquals(resolved, edited.resolvePreviewPresentation(AppLanguage.UKRAINIAN, palette, EstimateMoneyFormat()))
    }

    @Test fun pdfLabelsResolveIndependentlyOfInterfaceLanguage() = runBlocking {
        val english = PdfLanguage.ENGLISH.resolve(AppLanguage.UKRAINIAN)
        val ukrainian = PdfLanguage.UKRAINIAN.resolve(AppLanguage.ENGLISH)
        assertEquals(AppLanguage.ENGLISH, PdfLanguage.INTERFACE.resolve(AppLanguage.ENGLISH))
        assertEquals("Work estimate", PdfStrings(english).individualLabels().heading)
        assertEquals("Кошторис робіт", PdfStrings(ukrainian).individualLabels().heading)
    }

    @Test fun consolidatedDefaultHeadingIsNotRepeatedAcrossPdfLanguages() = runBlocking {
        for (language in listOf(AppLanguage.UKRAINIAN, AppLanguage.ENGLISH)) {
            val strings = PdfStrings(language)
            val labels = strings.consolidatedLabels()
            assertNull(labels.visibleTitle("Зведений кошторис"))
            assertNull(labels.visibleTitle("Consolidated estimate"))
            assertEquals("Custom estimate", labels.visibleTitle("Custom estimate"))
        }
        assertEquals("From measurement to masterpiece", PdfStrings(AppLanguage.ENGLISH).individualLabels().brandSlogan)
    }

    @Test fun inlineLogoUsesAbsolutePageCentreAndIndependentTextLanes() {
        for (width in 1..125) {
            val x = centeredHeaderImageX(width)
            val side = centeredHeaderSideWidth(width)
            assertTrue(kotlin.math.abs(x + width / 2f - EstimateDocumentPages.WIDTH / 2f) <= 0.5f)
            assertTrue(side > 0)
            assertTrue(40 + side + 12 <= x)
            assertTrue(x + width + 12 <= 555 - side)
        }
    }

    @Test fun commonPdfTermsPersistAndExportOverridesDoNotChangeDefaults() = database { _, db ->
        val repository = DocumentPreferencesRepository(db)
        val old = repository.load().pdf
        assertTrue(frozenEstimateJson.decodeFromString<PdfDefaults>("{}").terms.isEmpty())
        val notes = EstimateDocumentSection.NOTES
        val payment = EstimateDocumentSection.PAYMENT
        val deadlines = EstimateDocumentSection.DEADLINES
        val warranty = EstimateDocumentSection.WARRANTY
        val draft = old
            .withTerm(notes, com.andreyceilings.shared.settings.PdfTermDefaults("  Примітка  "))
            .withTerm(payment, com.andreyceilings.shared.settings.PdfTermDefaults("Передоплата 50%", enabled = false))
            .withTerm(deadlines, com.andreyceilings.shared.settings.PdfTermDefaults("10 робочих днів"))
            .withTerm(warranty, com.andreyceilings.shared.settings.PdfTermDefaults("  "))
        assertTrue(repository.savePdf(old, draft))
        assertEquals(draft, repository.load().pdf)
        val individual = DocumentPresentationOptions(listOf(EstimateDocumentSection.ROOM, EstimateDocumentSection.DRAWING),
            pdf = repository.load().pdf).withDefaultTerms()
        val consolidated = DocumentPresentationOptions(emptyList(), pdf = repository.load().pdf).withDefaultTerms()
        assertEquals(listOf(notes to "Примітка", deadlines to "10 робочих днів"), individual.visibleTerms())
        assertEquals(individual.visibleTerms(), consolidated.visibleTerms())
        val overridden = consolidated.copy(order = listOf(deadlines, payment, notes, warranty),
            hidden = consolidated.hidden - payment,
            text = consolidated.text + (notes to "") + (payment to "Оплата після монтажу"))
        assertEquals(listOf(deadlines to "10 робочих днів", payment to "Оплата після монтажу"), overridden.visibleTerms())
        assertEquals(draft, repository.load().pdf)
        assertEquals(individual.visibleTerms(), DocumentPresentationOptions(emptyList(), pdf = repository.load().pdf)
            .withDefaultTerms().visibleTerms())
    }

    @Test fun profileAndCurrencyAreCapturedAndHistoryAndRetryStayExact() = database { driver, db ->
        val settings = DocumentPreferencesRepository(db)
        val numbering = NumberingEditorRepository(db)
        val profiles = IssuerProfileRepository(db)
        val repo = ImmutableEstimateRepository(db)
        val fixture = MeasurementPricingFixture.seed(db)
        val png = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAusB9Y9ZQmcAAAAASUVORK5CYII=")
        val logo = IssuerImage.checked(IssuerImage.PNG, 1, 1, png)
        val original = IssuerProfile(IssuerFields(givenName = "Іван", familyName = "Кравець"), logo, logo)
        assertEquals(ProfileSaveResult.SAVED, numbering.replaceProfile(original, null, null))
        val digest = assertNotNull(profiles.currentDigest())
        assertEquals(listOf(logo.digest), db.documentSettingsQueries.allAssetDigests().executeAsList())
        val request = FrozenIndividualEstimateProof.command(db, fixture)
        val first = repo.saveIndividual(request, 2026, 300)

        val pending = FrozenRevisionProof.request(db, fixture, first.seriesUuid)
        val price = assertNotNull(PriceRepository(db).find(fixture.priceId)).price
        val before = settings.load()
        assertTrue(settings.saveCurrency(before, "EUR", EstimateMoneyFormat(useCode = true)))
        assertFalse(settings.saveCurrency(before, "USD", EstimateMoneyFormat()))
        assertEquals(price, PriceRepository(db).find(fixture.priceId)?.price)
        assertEquals(IndividualEstimateSaveFailure.Reason.STALE_CATALOG,
            assertFailsWith<IndividualEstimateSaveFailure> { repo.appendIndividual(pending, 301) }.reason)
        assertEquals(first, repo.saveIndividual(request, 2027, 302))
        assertTrue(settings.savePdf(PdfDefaults(), PdfDefaults(signature = true)))
        assertEquals(ProfileSaveResult.SAVED, numbering.replaceProfile(IssuerProfile(), digest, null))

        val second = repo.appendIndividual(FrozenRevisionProof.request(db, fixture, first.seriesUuid), 303)
        val prior = assertNotNull(repo.exactIndividual(first.seriesUuid, first.initialRevisionUuid))
        val current = assertNotNull(repo.exactIndividual(second.seriesUuid, second.initialRevisionUuid))
        assertEquals("UAH", prior.frozen.currency)
        assertEquals("EUR", current.frozen.currency)
        assertEquals(prior.frozen.publicNumber, current.frozen.publicNumber)
        assertNull(current.frozen.issuerDigest)
        assertEquals(digest, prior.frozen.issuerDigest)
        assertContentEquals(png, profiles.snapshot(digest).logo?.bytes())
        assertTrue(settings.load().pdf.signature)
        assertEquals(listOf(digest), db.documentSettingsQueries.allSnapshotDigests().executeAsList())

        fun ref(quote: SavedIndividualQuote) = ConsolidatedDocumentRef(quote.frozen.source.measurementUuid,
            quote.seriesUuid, quote.revisionUuid, quote.frozen.consolidatedSourceProof())
        val otherRoom = MeasurementPricingFixture.seed(db, fixture.projectId)
        val other = repo.saveIndividual(FrozenIndividualEstimateProof.command(db, otherRoom, discount = "0"), 2026, 305)
        val otherQuote = assertNotNull(repo.exactIndividual(other.seriesUuid, other.initialRevisionUuid))
        val consolidated = ConsolidatedEstimateRepository(db)
        val command = ConsolidatedSave(newRecordUuid(), fixture.projectId, current.frozen.source.projectUuid, null, null,
            ConsolidatedDraft("Consolidated", ConsolidatedDiscount(QuoteDiscountMode.PERCENT, 0), listOf(ref(prior), ref(otherQuote))))
        assertFailsWith<ConsolidatedConflict> { consolidated.save(command, LocalDate(2026, 11, 30), 306) }
        val saved = consolidated.save(command.copy(draft = command.draft.copy(selection = listOf(ref(current), ref(otherQuote)))),
            LocalDate(2026, 11, 30), 307)
        assertEquals("EUR", consolidated.read(saved.revisionUuid)?.frozen?.currency)
        verifyFrozenEstimateContents(driver)
        driver.execute(null, "DELETE FROM issuer_individual_revisions", 0)
        assertFailsWith<IllegalStateException> { verifyFrozenEstimateContents(driver) }
    }

    @Test fun numberingPreviewsDoNotReserveAndProfileConflictIsAtomic() = database { driver, db ->
        val numbering = NumberingEditorRepository(db)
        val profiles = IssuerProfileRepository(db)
        val profile = IssuerProfile(IssuerFields(givenName = "Іван", familyName = "Кравець"))
        assertEquals(ProfileSaveResult.SAVED, numbering.replaceProfile(profile, null, null))
        val digest = profiles.currentDigest()
        val initial = numbering.load()
        val draft = initial.copy(options = initial.options.copy(individual = PrefixSource(useInitials = true)))
        val date = LocalDate(2026, 11, 30)
        val duplicateInitials = draft.copy(options = draft.options.copy(consolidated = PrefixSource(useInitials = true)))
        assertNull(numbering.minimumNext(duplicateInitials, date))
        val distinctInitials = duplicateInitials.copy(options = duplicateInitials.options.copy(consolidated = PrefixSource(useInitials = true, extra = "-З")))
        assertNotNull(numbering.preview(distinctInitials, date, emptyMap()))
        val proposed = mapOf(EstimateType.INDIVIDUAL to 50L)
        val examples = assertNotNull(numbering.preview(draft, date, proposed))
        assertEquals(listOf("ІК-2026-0050", "ІК-2026-0051", "ІК-2026-0052"), examples.getValue(EstimateType.INDIVIDUAL)[0])
        assertEquals("ІК-2027-0001", examples.getValue(EstimateType.INDIVIDUAL)[1].first())
        assertTrue(db.estimateIssuanceQueries.selectAllReservations().executeAsList().isEmpty())
        assertNull(db.documentSettingsQueries.selectSequenceFloor(2026, EstimateType.INDIVIDUAL.name).executeAsOneOrNull())
        assertTrue(numbering.save(draft, initial, date, proposed))
        val persisted = numbering.load()
        assertEquals(50L, numbering.minimumNext(persisted, date)?.get(EstimateType.INDIVIDUAL))
        assertFalse(numbering.save(persisted, persisted, date, mapOf(EstimateType.INDIVIDUAL to 49L)))
        val conflicting = IssuerProfile(IssuerFields(givenName = "Захар", familyName = "Коваль"))
        assertEquals(ProfileSaveResult.PREFIX_CONFLICT, numbering.replaceProfile(conflicting, digest, null))
        assertEquals(ProfileSaveResult.PREFIX_CONFLICT, numbering.replaceProfile(IssuerProfile(), digest, null))
        assertEquals(digest, profiles.currentDigest())
        assertEquals(persisted, numbering.load())
        assertEquals(ProfileSaveResult.SAVED, numbering.replaceProfile(IssuerProfile(), digest, "М" to "З"))
        val fixture = MeasurementPricingFixture.seed(db)
        val first = ImmutableEstimateRepository(db).saveIndividual(FrozenIndividualEstimateProof.command(db, fixture), date, 580)
        assertEquals(50L, first.localSequence)
        assertEquals("М-2026-0050", EstimateNumbering.printable(first.documentNumber))
        assertTrue(db.documentSettingsQueries.allSnapshotDigests().executeAsList().isEmpty())
        verifyFrozenEstimateContents(driver)
    }

    @Test fun pdfPaletteModeIsIndependentOfDarkModeAndPriorDefaultsDecode() {
        val defaults = PdfDefaults()
        val ocean = com.andreyceilings.shared.theme.PaletteEnvironment(selected = com.andreyceilings.shared.theme.ThemePalette.OCEAN)
        val forest = ocean.copy(selected = com.andreyceilings.shared.theme.ThemePalette.FOREST)
        assertEquals(defaults.resolvedPalette(ocean), defaults.resolvedPalette(ocean.copy(dark = true)))
        assertNotEquals(defaults.resolvedPalette(ocean).accentRgb, defaults.resolvedPalette(forest).accentRgb)
        val custom = defaults.copy(accentRgb = 0x123456, followPalette = false)
        assertEquals(custom, custom.resolvedPalette(forest))
        val mono = defaults.copy(monochrome = true)
        assertEquals(mono, mono.resolvedPalette(forest))
        assertEquals(com.andreyceilings.shared.settings.PdfBrandingMode.FIRM,
            frozenEstimateJson.decodeFromString<PdfDefaults>("{}").branding)
        assertTrue(frozenEstimateJson.decodeFromString<PdfDefaults>("{\"monochrome\":true}").monochrome)
    }

    @Test fun moneyFormatKeepsExactMinorUnitsAndDisambiguatesMixedTotals() {
        assertEquals(132, EstimateCurrency.supported.size)
        assertEquals(listOf("UAH", "EUR", "USD", "PLN", "SEK", "GBP"), EstimateCurrency.supported.take(6))
        assertTrue(listOf("JPY", "KWD", "CLF", "XAU", "XTS").none(EstimateCurrency::supports))
        assertEquals("12 €", EstimateMoneyFormat().format(1200, "EUR"))
        assertEquals("EUR 12,00", EstimateMoneyFormat(placement = CurrencyPlacement.BEFORE, fixedFraction = true)
            .format(1200, "EUR", disambiguate = true))
        assertEquals("-92233720368547758,08 USD", EstimateMoneyFormat(useCode = true).format(Long.MIN_VALUE, "USD"))
    }

    private fun database(test: (JdbcSqliteDriver, PrototypeDatabase) -> Unit) {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            driver.execute(null, "PRAGMA foreign_keys = ON", 0)
            PriceCatalogSchema.create(driver)
            // Exercise document settings on the current schema, not the historical
            // version in which this feature first appeared.
            PriceCatalogSchema.verifyStructure(driver, PriceCatalogSchema.version)
            test(driver, PrototypeDatabase(driver))
        }
    }
}
