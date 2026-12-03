package com.andreyceilings.app

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.andreyceilings.app.ui.screens.writeEstimateDocumentPdf
import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.calculator.*
import com.andreyceilings.shared.db.PrototypeDatabase
import com.andreyceilings.shared.db.createEncryptedPrototypeDriver
import com.andreyceilings.shared.estimate.*
import com.andreyceilings.shared.measurement.MeasurementOutlineDraft
import com.andreyceilings.shared.livepricing.QuoteDiscountMode
import com.andreyceilings.shared.livepricing.QuoteDiscount
import com.andreyceilings.shared.profile.IssuerFields
import com.andreyceilings.shared.profile.IssuerProfile
import com.andreyceilings.shared.settings.PdfDefaults
import com.andreyceilings.shared.settings.PdfLogoAlignment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Test
import java.io.File
import kotlin.test.*

class QuickCalculatorAndroidTest {
    @Test fun preliminaryPdfUsesA4PaginationAndExcludesPrivateProfileFields() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "quick-calculator-pdf-test.db"
        val key = ByteArray(32) { 0x32 }
        val file = File.createTempFile("preliminary-calculation", ".pdf", context.cacheDir)
        context.deleteDatabase(name)
        try {
            createEncryptedPrototypeDriver(context, key, name, initializePriceCatalog = true).use { driver ->
                val catalog = assertNotNull(QuickCalculatorStore(PrototypeDatabase(driver)).readCatalog()).prices
                val source = catalog.items.single { it.code == "light.spot" }
                val extras = List(80) { index -> source.copy(uuid = "item-$index", code = "test.item-$index", title = "Point $index") }
                val prices = catalog.copy(items = catalog.items + extras)
                val draft = QuickDraft(outline = MeasurementOutlineDraft.Template("rectangle",
                    mapOf("length" to "5", "width" to "4")),
                    canvas = QuickLineInput(prices.items.single { it.code == "canvas.pvc_matte" }),
                    profile = QuickLineInput(prices.items.single { it.code == "profile.standard_alu" }),
                    extras = extras.map { QuickLineInput(it, "2") })
                val calculated = assertNotNull(calculateQuick(draft, MeasurementPrecision.ONE_CENTIMETER, prices).complete)
                val defaults = PdfDefaults(bank = true, legal = true, signature = true)
                    .withTerm(EstimateDocumentSection.PAYMENT, com.andreyceilings.shared.settings.PdfTermDefaults("PRIVATE_PAYMENT"))
                val issuer = IssuerProfile(IssuerFields(givenName = "Installer", email = "issuer@example.test",
                    taxId = "PRIVATE_TAX", iban = "PRIVATE_IBAN", bank = "PRIVATE_BANK", signatureRole = "PRIVATE_SIGNATURE"))
                    .quickPdfIssuer(defaults)
                val options = DocumentPresentationOptions(emptyList(), pdf = defaults,
                    moneyColumnLabels = DocumentMoneyColumnLabels("Price", "Amount"),
                    documentLabels = IndividualPdfLabels(
                        "Estimate", "Project %1\$s", "Address %1\$s", "Room %1\$s", "Date %1\$s",
                        "Complete", "Partial", "Subtotal %1\$s", "Discount", "Payable %1\$s", "Omitted",
                        listOf("Item", "Unit", "Qty"), "Area %1\$s", "Perimeter %1\$s",
                        "Rounded area %1\$s", "Page %1\$d / %2\$d",
                        EstimateDocumentSection.entries.associateWith { it.name },
                    ))
                val labels = QuickTextLabels("Preliminary calculation", "Area %1\$s", "Perimeter %1\$s",
                    "Subtotal %1\$s", "Discount %1\$s", "Total %1\$s", "%1\$s × %2\$s = %3\$s")
                // Retain both zero-discount drawing cases. Add both discount
                // modes without multiplying all independent layout combinations.
                val cases = listOf(
                    draft to true,
                    draft to false,
                    draft.copy(discount = "12.5", discountMode = QuoteDiscountMode.PERCENT) to true,
                    draft.copy(discount = "123.45", discountMode = QuoteDiscountMode.FIXED) to false,
                )
                for ((input, withDrawing) in cases) {
                    val calculated = assertNotNull(calculateQuick(input, MeasurementPrecision.ONE_CENTIMETER, prices).complete)
                    val pages = withContext(Dispatchers.Main.immediate) {
                        val measurer = TextMeasurer(createFontFamilyResolver(context), Density(1f), LayoutDirection.Ltr)
                        layoutQuickPdf(calculated.toPdfDocument(issuer, withDrawing), options, measurer, labels,
                            "Preliminary estimate", "Final price to be confirmed after measurement.")
                    }
                    assertTrue(pages.exportable)
                    assertTrue(pages.count > 1)
                    assertEquals(if (withDrawing) 1 else 0, pages.drawingLocations().size)
                    assertEquals(if (withDrawing) listOf(180f) else emptyList(), pages.drawingPanelHeights())
                    val content = (0 until pages.count).joinToString("\n") { pages.pageText(it) }
                    assertContains(content, "Preliminary estimate")
                    assertContains(content, "issuer@example.test")
                    assertContains(content, "Final price to be confirmed after measurement.")
                    assertContains(content, "Total " + options.moneyFormat.format(calculated.amounts.finalCents, calculated.currency))
                    assertFalse(content.contains("PRIVATE_"))
                    assertFalse(content.contains("Corners"))
                    val subtotal = "Subtotal " + options.moneyFormat.format(calculated.amounts.subtotalCents, calculated.currency)
                    val discountAmount = options.moneyFormat.format(calculated.amounts.discountCents, calculated.currency)
                    val discount = if (input.discountMode == QuoteDiscountMode.PERCENT) "Discount 12,5% · $discountAmount"
                        else "Discount $discountAmount"
                    val total = "Total " + options.moneyFormat.format(calculated.amounts.finalCents, calculated.currency)
                    if (calculated.amounts.discountCents == 0L) {
                        assertFalse(content.contains("Discount"))
                        assertFalse(content.contains("Subtotal"))
                    } else {
                        assertContains(content, subtotal)
                        assertContains(content, discount)
                        assertContains(content, total)
                    }
                    assertTrue(content.lineSequence().any { "Area " in it && "Perimeter " in it })
                    writeEstimateDocumentPdf(pages, 0 until pages.count) { file.outputStream() }
                    PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
                        assertEquals(pages.count, renderer.pageCount)
                        renderer.openPage(0).use { page ->
                            assertEquals(595, page.width)
                            assertEquals(842, page.height)
                        }
                        if (Build.VERSION.SDK_INT >= 35) {
                            fun normalize(value: String) = value.replace(Regex("""[\s\u00a0\u202f]+"""), " ").trim()
                            val rendered = normalize((0 until renderer.pageCount).joinToString(" ") { index ->
                                renderer.openPage(index).use { page -> page.textContents.joinToString(" ") { it.text } }
                            })
                            assertContains(rendered, normalize(total))
                            if (calculated.amounts.discountCents == 0L) {
                                assertFalse(rendered.contains("Discount"))
                                assertFalse(rendered.contains("Subtotal"))
                            } else {
                                assertContains(rendered, normalize(subtotal))
                                assertContains(rendered, normalize(discount))
                            }
                            assertFalse(rendered.contains("PRIVATE_"))
                        }
                    }
                }

                // All three public layout entry points share firstHeader. Verify
                // their actual emitted marks, not only the coordinate formula.
                val discountedDocuments = withContext(Dispatchers.Main.immediate) {
                    val logo = ImageBitmap(100, 50)
                    val fields = IssuerFields(givenName = "Installer", email = "issuer@example.test")
                    val documentIssuer = DocumentIssuer(fields, logo, null)
                    val quickIssuer = QuickPdfIssuer("Installer", "", listOf("issuer@example.test"), logo)
                    val logoOptions = options.copy(pdf = PdfDefaults(logo = true, logoAlignment = PdfLogoAlignment.BETWEEN))
                    val measurer = TextMeasurer(createFontFamilyResolver(context), Density(1f), LayoutDirection.Ltr)
                    val quick = calculated.toPdfDocument(quickIssuer, includeDrawing = true)
                    val individual = FrozenEstimateDocument.demo("Demo", "Room", "Canvas", "м²",
                        calculated.currency, documentIssuer, assertNotNull(quick.drawing), discountBasisPoints = 1250)
                    val combined = QuoteDiscount.calculate(individual.amounts.finalCents, 1205)
                    val consolidated = ConsolidatedEstimateDocument("Demo", null,
                        listOf(ConsolidatedEstimateDocument.Section(individual, null)),
                        combined.finalCents, publicNumber = "DEMO-1", version = 1L,
                        amounts = combined, issuer = documentIssuer)
                    val documents = listOf(
                        layoutQuickPdf(quick, logoOptions, measurer, labels, "Preliminary estimate", "Preliminary"),
                        layoutEstimateDocument(individual, logoOptions, measurer),
                        layoutConsolidatedEstimateDocument(consolidated, logoOptions, measurer,
                            ConsolidatedPdfLabels("Consolidated", "%1\$s v%2\$d", "Project", "Address", "Subtotal", "Total", "Discount")),
                    )
                    for (pages in documents) {
                        val bounds = pages.pageImageBounds(0).single()
                        // Header text starts at 35pt. BETWEEN is optically raised 8pt.
                        assertEquals(27, bounds.top)
                        assertTrue(kotlin.math.abs((bounds.left + bounds.right) / 2f - EstimateDocumentPages.WIDTH / 2f) <= 0.5f)
                        assertTrue(bounds.width > 0 && bounds.height > 0)
                    }
                    val individualLine = "Discount 12,5 % · " + logoOptions.moneyFormat.format(individual.amounts.discountCents, individual.currency)
                    val consolidatedLine = "Discount · −" + logoOptions.moneyFormat.format(combined.discountCents, individual.currency) + " · 12,05%"
                    listOf(documents[1] to individualLine, documents[2] to consolidatedLine)
                }
                // Validate both other PDF types against independently specified labels.
                for ((pages, discountLine) in discountedDocuments) {
                    val content = (0 until pages.count).joinToString("\n") { pages.pageText(it) }
                    assertContains(content, discountLine)
                    writeEstimateDocumentPdf(pages, 0 until pages.count) { file.outputStream() }
                    PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
                        assertEquals(pages.count, renderer.pageCount)
                        if (Build.VERSION.SDK_INT >= 35) {
                            fun normalize(value: String) = value.replace(Regex("""[\s\u00a0\u202f]+"""), " ").trim()
                            val rendered = normalize((0 until renderer.pageCount).joinToString(" ") { index ->
                                renderer.openPage(index).use { page -> page.textContents.joinToString(" ") { it.text } }
                            })
                            assertContains(rendered, normalize(discountLine))
                        }
                    }
                }
            }
        } finally {
            key.fill(0)
            context.deleteDatabase(name)
            file.delete()
        }
        Unit
    }
}
