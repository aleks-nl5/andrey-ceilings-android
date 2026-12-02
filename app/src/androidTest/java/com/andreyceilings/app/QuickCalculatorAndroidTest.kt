package com.andreyceilings.app

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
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
import com.andreyceilings.shared.profile.IssuerFields
import com.andreyceilings.shared.profile.IssuerProfile
import com.andreyceilings.shared.settings.PdfDefaults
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
                for (withDrawing in listOf(true, false)) {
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
                    assertFalse(content.contains("Discount"))
                    assertTrue(content.lineSequence().any { "Area " in it && "Perimeter " in it })
                    writeEstimateDocumentPdf(pages, 0 until pages.count) { file.outputStream() }
                    PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
                        assertEquals(pages.count, renderer.pageCount)
                        renderer.openPage(0).use { page ->
                            assertEquals(595, page.width)
                            assertEquals(842, page.height)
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
