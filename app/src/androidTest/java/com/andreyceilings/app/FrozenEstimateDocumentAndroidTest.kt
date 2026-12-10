package com.andreyceilings.app

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import com.andreyceilings.shared.localization.AppLanguage
import com.andreyceilings.shared.localization.RegionalFormat
import com.andreyceilings.shared.money.EstimateMoneyFormat
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.filters.SdkSuppress
import com.andreyceilings.app.ui.screens.EstimatePrintAdapter
import com.andreyceilings.app.ui.screens.PrintWriteResult
import com.andreyceilings.app.ui.screens.writeEstimateDocumentPdf
import com.andreyceilings.shared.db.*
import com.andreyceilings.shared.estimate.*
import com.andreyceilings.shared.livepricing.BusinessRole
import com.andreyceilings.shared.livepricing.QuoteDiscountMode
import com.andreyceilings.shared.measurement.*
import com.andreyceilings.shared.theme.CeilingsTheme
import com.andreyceilings.shared.theme.PaletteEnvironment
import com.andreyceilings.shared.settings.PdfLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.io.IOException
import java.io.OutputStream
import kotlin.test.*

class FrozenEstimateDocumentAndroidTest {
    @get:Rule val compose = createComposeRule()

    @SdkSuppress(minSdkVersion = 35)
    @Test fun restoredExactRevisionRendersEditedUnicodePagesAndPreciseMoney() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "frozen-pdf-exact.db"
        val restoredName = "frozen-pdf-exact-restored.db"
        val key = ByteArray(32) { 0x45 }
        val output = File.createTempFile("frozen-estimate", ".pdf", context.cacheDir)
        context.deleteDatabase(databaseName)
        context.deleteDatabase(restoredName)
        try {
            val (series, revision) = createEncryptedPrototypeDriver(context, key, databaseName,
                enableWalForTesting = true, initializePriceCatalog = true).use { driver ->
                val db = PrototypeDatabase(driver)
                val fixture = MeasurementPricingFixture.seed(db)
                val group = PriceGroupRepository(db).create("Додаткові роботи для PDF", 110, "шт.")
                val prices = PriceRepository(db)
                val item = prices.createInGroup("pdf.extra", "Монтаж декоративного освітлення з окремим кріпленням",
                    group, 0.0, 111)
                val itemUuid = assertNotNull(prices.find(item)).uuid
                val elements = MeasurementElementRepository(db)
                repeat(40) { index ->
                    elements.createCatalogSelection(fixture.measurementUuid,
                        itemUuid, ElementQuantity.Exact(1000), 120L + index,
                        approval = ElementApproval.APPROVED, businessRole = BusinessRole.ADDITIONAL_WORK)
                }
                val history = ImmutableEstimateRepository(db)
                val first = history.saveIndividual(FrozenIndividualEstimateProof.command(db, fixture), 2026, 600)
                assertTrue(history.selectRevision(first.seriesUuid, first.initialRevisionUuid, 1, 601))
                val measurement = assertNotNull(MeasurementRepository(db).findByUuid(fixture.measurementUuid))
                val edit = MeasurementEditStore(db) { 602 }
                val original = edit.load(fixture.projectId, measurement.id)
                edit.update(original, original.draft.reduce(MeasurementCreateIntent.Dimension("length", "4.12"))
                    .reduce(MeasurementCreateIntent.Dimension("width", "3.34")))
                val price = PriceRepository(db)
                price.updateSalePrice(assertNotNull(price.find(fixture.priceId)), 100.0, 603)
                val second = history.appendIndividual(FrozenRevisionProof.request(db, fixture, first.seriesUuid), 604)
                price.updateSalePrice(assertNotNull(price.find(fixture.priceId)), 200.0, 605)
                history.appendIndividual(FrozenRevisionProof.request(db, fixture, first.seriesUuid), 606)
                val backup = context.getDatabasePath(restoredName).absolutePath.replace("'", "''")
                driver.execute(null, "VACUUM INTO '$backup'", 0)
                first.seriesUuid to second.initialRevisionUuid
            }

            createEncryptedPrototypeDriver(context, key, restoredName, enableWalForTesting = true).use { driver ->
                val db = PrototypeDatabase(driver)
                val history = ImmutableEstimateRepository(db)
                val before = history.individualHistory(series)
                val store = MeasurementElementsStore(db, { 700 })
                try {
                    // Exercise the real exact-revision document projection, edited
                    // export-local presentation, renderer and print lifecycle.
                    // Do not depend on dialog navigation or a particular scrolling
                    // container; those interactions have physical acceptance.
                    val document = assertNotNull(runBlocking { store.estimateDocument(series, revision) })
                    val captured = java.util.concurrent.atomic.AtomicReference<EstimateDocumentPages>()
                    val capturedEnglish = java.util.concurrent.atomic.AtomicReference<EstimateDocumentPages>()
                    val sections = EstimateDocumentSection.entries.filter {
                        it != EstimateDocumentSection.ISSUER && it != EstimateDocumentSection.PHOTOS
                    }
                    val defaults = DocumentPresentationOptions(sections).withDefaultTerms()
                    val ukOptions = runBlocking { PdfStrings(AppLanguage.UKRAINIAN).presentation(defaults) }
                    val enOptions = runBlocking {
                        val edited = defaults.copy(pdf = defaults.pdf.copy(language = PdfLanguage.ENGLISH))
                        val resolved = edited.resolvePreviewPresentation(
                            AppLanguage.UKRAINIAN, PaletteEnvironment(),
                            EstimateMoneyFormat(fixedFraction = true, region = RegionalFormat.forTag("en-US")),
                        )
                        PdfStrings(resolved.language).presentation(resolved)
                    }
                    val mounted = mutableStateOf(true)
                    var disposed = false
                    val paragraphs = (1..100).joinToString("\n") { "Узгоджений текст, рядок $it" }
                    compose.setContent {
                        if (mounted.value) {
                            DisposableEffect(Unit) { onDispose { disposed = true } }
                            CeilingsTheme(false) {
                                val measurer = androidx.compose.ui.text.rememberTextMeasurer(cacheSize = 0)
                                val pages = androidx.compose.runtime.remember(measurer) {
                                    layoutEstimateDocument(document, ukOptions.copy(
                                        text = defaults.text + (EstimateDocumentSection.NOTES to paragraphs)), measurer)
                                }
                                val english = androidx.compose.runtime.remember(measurer) {
                                    layoutEstimateDocument(document, enOptions.copy(
                                        text = defaults.text + (EstimateDocumentSection.NOTES to paragraphs)), measurer)
                                }
                                androidx.compose.runtime.SideEffect { captured.set(pages); capturedEnglish.set(english) }
                            }
                        }
                    }
                    compose.waitUntil(60_000) { captured.get() != null }
                    val pages = assertNotNull(captured.get())
                    assertTrue(pages.count > 1)
                    assertTrue(pages.fileName.endsWith("-v2.pdf"))
                    runBlocking {
                        var openedStream = false
                        assertFailsWith<CancellationException> {
                            writeEstimateDocumentPdf(pages, 0 until pages.count, { true }) {
                                openedStream = true
                                output.outputStream()
                            }
                        }
                        assertFalse(openedStream)
                        assertFailsWith<IOException> {
                            writeEstimateDocumentPdf(pages, listOf(0)) { throw IOException("test write failure") }
                        }
                        var closedStream = false
                        assertFailsWith<IOException> {
                            writeEstimateDocumentPdf(pages, listOf(0)) {
                                object : OutputStream() {
                                    override fun write(value: Int) { throw IOException("test destination write failure") }
                                    override fun close() { closedStream = true }
                                }
                            }
                        }
                        assertTrue(closedStream)
                        writeEstimateDocumentPdf(pages, 0 until pages.count) { output.outputStream() }
                    }

                    val text = PdfRenderer(ParcelFileDescriptor.open(output, ParcelFileDescriptor.MODE_READ_ONLY)).use { pdf ->
                        assertEquals(pages.count, pdf.pageCount)
                        (0 until pdf.pageCount).joinToString("\n") { index ->
                            pdf.openPage(index).use { page ->
                                assertEquals(595, page.width)
                                assertEquals(842, page.height)
                                page.textContents.joinToString(" ") { it.text }
                            }
                        }
                    }
                    assertTrue(text.contains("Кошторис робіт"), text)
                    assertTrue(text.contains("13,7608"), text)
                    assertTrue(text.contains("13,761"), text)
                    val ukrainianLayoutText = (0 until pages.count).joinToString(" ") { pages.pageText(it) }
                    assertEquals(1, Regex("13,7608").findAll(ukrainianLayoutText).count(), ukrainianLayoutText)
                    assertFalse("До 0,001" in ukrainianLayoutText, ukrainianLayoutText)
                    assertTrue(text.contains("1376,10"), text)
                    assertTrue(Regex("Кількість").findAll(text).count() > 1, text)
                    assertTrue(text.contains("Узгоджений текст, рядок 100"), text)
                    assertFalse(text.contains("2752,20"), text)
                    assertFalse(text.contains(revision), text)

                    val english = assertNotNull(capturedEnglish.get())
                    assertEquals(pages.fileName, english.fileName)
                    assertTrue(english.count > 1)
                    val englishText = (0 until english.count).joinToString(" ") { english.pageText(it) }
                    assertTrue("Work estimate" in englishText, englishText)
                    assertTrue("1376.10" in englishText, englishText)
                    assertEquals(1, Regex("13[.]7608").findAll(englishText).count(), englishText)
                    // Page text follows drawing order: the unit/quantity/price
                    // cells can appear between wrapped lines of the same title.
                    // Verify every occurrence of each original title fragment.
                    assertEquals(40, Regex("""Монтаж\s+декоративного""").findAll(englishText).count(), englishText)
                    assertEquals(40, Regex("""освітлення\s+з\s+окремим\s+кріпленням""").findAll(englishText).count(), englishText)
                    assertTrue("Узгоджений текст, рядок 100" in englishText, englishText)
                    assertFalse("2752.20" in englishText, englishText)

                    val adapter = compose.runOnIdle {
                        EstimatePrintAdapter(pages) { context.getString(R.string.pdf_export_failed) }
                            .also { mounted.value = false }
                    }
                    compose.runOnIdle { assertTrue(disposed) }
                    assertPrintLifecycle(adapter, output)
                    assertEquals(before, history.individualHistory(series))
                } finally {
                    runBlocking { store.closeAndAwaitWrites() }
                }
            }
        } finally {
            key.fill(0)
            output.delete()
            context.deleteDatabase(databaseName)
            context.deleteDatabase(restoredName)
        }
    }

    // Debug instrumentation uses the shared module's Kotlin friend path.
    @SdkSuppress(minSdkVersion = 35)
    @Test fun selectedRoomsExportOnePdfWithExactFrozenVersions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "consolidated-pdf.db"
        val key = ByteArray(32) { 0x63 }
        val output = File.createTempFile("consolidated-pdf", ".pdf", context.cacheDir)
        context.deleteDatabase(databaseName)
        try {
            createEncryptedPrototypeDriver(context, key, databaseName, enableWalForTesting = true,
                initializePriceCatalog = true).use { driver ->
                val db = PrototypeDatabase(driver)
                val living = MeasurementPricingFixture.seed(db, roomName = "Вітальня")
                val kitchen = MeasurementPricingFixture.seed(db, living.projectId, "Кухня")
                MeasurementPricingFixture.seed(db, living.projectId, "Спальня")
                val group = PriceGroupRepository(db).create("Позиції для тесту зведеного PDF", 110, "шт.")
                val prices = PriceRepository(db)
                val item = prices.createInGroup("consolidated.extra",
                    "Монтаж декоративного освітлення з окремим ізольованим кріпленням", group, 0.0, 111)
                val itemUuid = assertNotNull(prices.find(item)).uuid
                val elements = MeasurementElementRepository(db)
                repeat(40) { index ->
                    elements.createCatalogSelection(living.measurementUuid, itemUuid, ElementQuantity.Exact(1000),
                        120L + index, approval = ElementApproval.APPROVED, businessRole = BusinessRole.ADDITIONAL_WORK)
                }
                elements.createWish(kitchen.measurementUuid, "Монтаж ліхтаря", 560, approval = ElementApproval.APPROVED)
                val history = ImmutableEstimateRepository(db)
                val first = history.saveIndividual(FrozenIndividualEstimateProof.command(db, living), 2026, 600)
                val latest = history.appendIndividual(FrozenRevisionProof.request(db, living, first.seriesUuid), 601)
                assertTrue(history.selectRevision(first.seriesUuid, latest.initialRevisionUuid, 1, 602))
                val partial = history.saveIndividual(FrozenIndividualEstimateProof.command(db, kitchen, partial = true), 2026, 603)
                val additional = (1..8).associate { index ->
                    val name = "Кімната ${index.toString().padStart(2, '0')}"
                    val room = MeasurementPricingFixture.seed(db, living.projectId, name)
                    name to history.saveIndividual(FrozenIndividualEstimateProof.command(db, room, discount = "$index"),
                        2026, 610L + index)
                }
                val projects = ProjectRepository(db)
                val project = assertNotNull(projects.find(living.projectId))
                projects.update(project.id, project.clientId, "Квартира / Центр", project.address, project.status, project.notes, 630)
                val before = history.frozenIndividuals()
                val sequence = nextIndividualSequence(db)
                val repository = ConsolidatedEstimateRepository(db)
                val discount = ConsolidatedDiscount(QuoteDiscountMode.FIXED, 101)
                fun save(selection: List<CreatedEstimateSeries>, head: String? = null): ConsolidatedRevisionIdentity {
                    val refs = selection.map {
                        val exact = assertNotNull(history.exactIndividual(it.seriesUuid, it.initialRevisionUuid))
                        ConsolidatedDocumentRef(exact.frozen.source.measurementUuid, exact.seriesUuid,
                            exact.revisionUuid, exact.frozen.consolidatedSourceProof())
                    }
                    return repository.save(ConsolidatedSave(newRecordUuid(), project.id, project.uuid, head, head,
                        ConsolidatedDraft("Зведений документ", discount, refs)),
                        kotlinx.datetime.LocalDate(2026, 11, 26), if (head == null) 700 else 701)
                }
                // Persist both versions with the real v24 writer. Keep PDF verification
                // independent of project navigation and editor widget labels.
                val shortQuotes = additional.values.take(2)
                val fullQuotes = listOf(first, partial) + additional.values
                val v1 = save(shortQuotes)
                val v2 = save(fullQuotes, v1.revisionUuid)
                assertEquals(v1.seriesUuid, v2.seriesUuid)
                assertEquals(2L, v2.version)
                val small = assertNotNull(repository.read(v1.revisionUuid))
                val full = assertNotNull(repository.read(v2.revisionUuid))
                assertEquals(small.frozen.publicNumber, full.frozen.publicNumber)
                assertEquals(fullQuotes.map { it.initialRevisionUuid }, full.frozen.members.map { it.ref.revisionUuid })
                val total = fullQuotes.sumOf {
                    assertNotNull(history.exactIndividual(it.seriesUuid, it.initialRevisionUuid)).frozen.amounts.finalCents
                } - 101L
                assertEquals(total, full.frozen.amounts.finalCents)
                projects.update(project.id, project.clientId, "Перейменований об'єкт", project.address,
                    project.status, project.notes, 710)
                prices.updateSalePrice(assertNotNull(prices.find(living.priceId)), 999.0, 711)
                val documents = listOf(v1, v2).map {
                    assertNotNull(repository.read(it.revisionUuid)).document()
                }
                val captured = java.util.concurrent.atomic.AtomicReference<List<EstimateDocumentPages>>()
                val pdfStrings = PdfStrings(AppLanguage.UKRAINIAN)
                val options = runBlocking {
                    pdfStrings.presentation(DocumentPresentationOptions(EstimateDocumentSection.entries.filter { it.editable }))
                }
                val labels = runBlocking { pdfStrings.consolidatedLabels() }
                compose.setContent {
                    CeilingsTheme(false) {
                        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
                        val pages = androidx.compose.runtime.remember(measurer) {
                            documents.map { layoutConsolidatedEstimateDocument(it, options, measurer, labels) } +
                                layoutConsolidatedEstimateDocument(documents.last(), options.copy(includeBreakdown = false,
                                    hidden = setOf(EstimateDocumentSection.DRAWING)), measurer, labels)
                        }
                        androidx.compose.runtime.SideEffect { captured.set(pages) }
                    }
                }
                compose.waitUntil(60_000) { captured.get() != null }
                val rendered = assertNotNull(captured.get())
                fun exportPages(pages: EstimateDocumentPages): List<String> {
                    assertTrue(pages.exportable)
                    runBlocking { writeEstimateDocumentPdf(pages, 0 until pages.count) { output.outputStream() } }
                    return PdfRenderer(ParcelFileDescriptor.open(output, ParcelFileDescriptor.MODE_READ_ONLY)).use { pdf ->
                        assertEquals(pages.count, pdf.pageCount)
                        List(pdf.pageCount) { index ->
                            pdf.openPage(index).use { page ->
                                assertEquals(595, page.width)
                                assertEquals(842, page.height)
                                page.textContents.joinToString(" ") { it.text }.filterNot(Char::isWhitespace)
                            }
                        }
                    }
                }
                fun publicNumber(document: CreatedEstimateSeries) = EstimateNumbering.printable(document.documentNumber)
                val smallText = exportPages(rendered[0]).joinToString("")
                assertTrue("Квартира/Центр" in smallText, smallText)
                assertTrue("Позиція" in smallText, smallText)
                assertTrue("Всього·" in smallText, smallText)
                assertEquals(2, Regex("Креслення").findAll(smallText).count(), smallText)
                shortQuotes.forEach { assertTrue("${publicNumber(it)}·v1" in smallText, smallText) }
                assertTrue(rendered[0].fileName.endsWith("-v1.pdf"))
                val pages = rendered[1]
                val renderedPages = exportPages(pages)
                val compactText = renderedPages.joinToString("")
                assertFalse("До0,001" in compactText, compactText)
                assertTrue(pages.count > 1)
                assertTrue(renderedPages.all { "Зведенийкошторис" in it }, compactText)
                assertTrue("Квартира/Центр" in compactText && "Позиція" in compactText, compactText)
                assertTrue("${full.frozen.publicNumber}·v2" in compactText, compactText)
                assertTrue("Частковийкошторис" in compactText, compactText)
                assertTrue("Монтажліхтаря" in compactText, compactText)
                assertTrue("Ціна,₴" in compactText, compactText)
                assertTrue("Сума,₴" in compactText, compactText)
                assertTrue(Regex("Кількість").findAll(compactText).count() >= 10, compactText)
                assertEquals(10, Regex("Креслення").findAll(compactText).count(), compactText)
                assertEquals(40, Regex("декоративного").findAll(compactText).count(), compactText)
                val payable = measurementMoney(total).filterNot(Char::isWhitespace)
                assertTrue("Всього·$payable" in compactText, compactText)
                assertTrue("Знижка" in compactText, compactText)
                assertFalse("Сумакошторисів" in compactText, compactText)
                assertFalse("Повнийкошторис" in compactText, compactText)
                assertFalse("Датаверсії" in compactText, compactText)
                assertFalse("Разомзакатегорією" in compactText, compactText)
                val summaryOnly = exportPages(rendered[2]).joinToString("")
                assertTrue("Всього·$payable" in summaryOnly, summaryOnly)
                assertFalse("Креслення" in summaryOnly, summaryOnly)
                assertFalse("Позиція" in summaryOnly, summaryOnly)
                assertFalse("Монтажліхтаря" in summaryOnly, summaryOnly)
                assertTrue(pages.fileName.startsWith("zvedenyi-koshtorys-") && pages.fileName.endsWith("-v2.pdf"))
                fullQuotes.forEach { assertTrue("${publicNumber(it)}·v1" in compactText, compactText) }
                assertFalse("${publicNumber(first)}·v2" in compactText, compactText)
                assertFalse(first.initialRevisionUuid in compactText, compactText)
                assertFalse(first.seriesUuid in compactText, compactText)
                assertFalse("Спальня" in compactText, compactText)
                assertFalse("Перейменованийоб'єкт" in compactText, compactText)
                assertEquals(before, history.frozenIndividuals())
                assertEquals(sequence, nextIndividualSequence(db))
                assertEquals(full.frozen, repository.read(v2.revisionUuid)?.frozen)
                assertEquals(EstimateWorkflowStatus.DRAFT, repository.read(v2.revisionUuid)?.status)
                verifyFrozenEstimateContents(driver)
            }
        } finally {
            key.fill(0)
            output.delete()
            context.deleteDatabase(databaseName)
        }
    }

    private fun assertPrintLifecycle(adapter: EstimatePrintAdapter, output: File) = runBlocking {
        suspend fun write(
            scenario: String,
            signal: CancellationSignal = CancellationSignal(),
            accessMode: Int = ParcelFileDescriptor.MODE_WRITE_ONLY or ParcelFileDescriptor.MODE_TRUNCATE,
            finishDuringWrite: Boolean = false,
            cancelDuringWrite: Boolean = false
        ): PrintWriteResult {
            val results = mutableListOf<PrintWriteResult>()
            val (job, fd) = withContext(Dispatchers.Main) {
                val destination = ParcelFileDescriptor.open(output, accessMode)
                val descriptor = destination.fileDescriptor
                val write = adapter.writePages(arrayOf(PageRange(0, 0)), destination, signal) { results.add(it) }
                if (cancelDuringWrite) signal.cancel()
                if (finishDuringWrite) adapter.onFinish()
                write to descriptor
            }
            assertTrue(withTimeoutOrNull(30_000) { job.join(); true } == true,
                "$scenario: print write did not terminate")
            assertFalse(fd.valid(), "$scenario: print destination is still open")
            assertEquals(1, results.size, "$scenario: print write must complete exactly once")
            return results.single()
        }

        try {
            assertEquals(PrintWriteResult.Finished(listOf(PageRange(0, 0))), write("After preview disposal"))
            PdfRenderer(ParcelFileDescriptor.open(output, ParcelFileDescriptor.MODE_READ_ONLY)).use {
                assertEquals(1, it.pageCount)
            }
            assertEquals(PrintWriteResult.Cancelled, write("Already cancelled", CancellationSignal().apply { cancel() }))
            assertEquals(PrintWriteResult.Cancelled, write("Cancelled during write", cancelDuringWrite = true))
            assertEquals(PrintWriteResult.Failed, write("Read-only destination", accessMode = ParcelFileDescriptor.MODE_READ_ONLY))
            assertEquals(PrintWriteResult.Cancelled, write("Finished during write", finishDuringWrite = true))
            assertEquals(PrintWriteResult.Cancelled, write("Late request after finish"))
        } finally {
            withContext(Dispatchers.Main) { adapter.onFinish() }
        }
    }

}
