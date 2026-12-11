package com.libellaro.shared.calculator

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.ImageBitmap
import com.libellaro.shared.estimate.*
import com.libellaro.shared.livepricing.QuoteAmounts
import com.libellaro.shared.measurement.MeasurementGeometryView
import com.libellaro.shared.measurement.measurementDrawingContour
import com.libellaro.shared.money.EstimateMoneyFormat
import com.libellaro.shared.money.LocalEstimateMoneyFormat
import com.libellaro.shared.profile.IssuerProfile
import com.libellaro.shared.resources.*
import com.libellaro.shared.settings.PdfDefaults
import com.libellaro.shared.settings.bitmap

/** Allowed preliminary document data. Independent of quote, revision and numbering models. */
internal data class QuickPdfIssuer(
    val person: String,
    val company: String,
    val contacts: List<String>,
    val logo: ImageBitmap?,
)

internal fun IssuerProfile.quickPdfIssuer(defaults: PdfDefaults) = QuickPdfIssuer(
    person = if (defaults.person) listOf(fields.givenName, fields.familyName).filter(String::isNotBlank).joinToString(" ") else "",
    company = fields.company.takeIf { defaults.company }.orEmpty(),
    contacts = if (defaults.contacts)
        listOf(fields.phone, fields.extraPhone, fields.email, fields.website, fields.address).filter(String::isNotBlank)
    else emptyList(),
    logo = if (defaults.logo) logo?.bitmap() else null,
)

internal data class QuickPdfDocument(
    val issuer: QuickPdfIssuer,
    val geometry: FrozenPolygonGeometry,
    val drawing: FrozenEstimateDocument.Drawing?,
    val rows: List<FrozenEstimateDocument.Row>,
    val amounts: QuoteAmounts,
    val currency: String,
)

internal data class QuickPdfAppearance(val defaults: PdfDefaults, val moneyFormat: EstimateMoneyFormat)
internal data class QuickPdfSnapshot(val document: QuickPdfDocument, val appearance: QuickPdfAppearance)

internal fun QuickCalculation.toPdfDocument(issuer: QuickPdfIssuer, includeDrawing: Boolean): QuickPdfDocument {
    val drawing = if (includeDrawing) {
        val contour = checkNotNull(measurementDrawingContour(MeasurementGeometryView.Captured(geometry)))
        FrozenEstimateDocument.Drawing(contour, emptyList(), emptyList(), emptyList())
    } else null
    return QuickPdfDocument(issuer, geometry, drawing, lines.map {
        FrozenEstimateDocument.Row(it.item.title, it.item.unit, it.quantityMilli, it.priceCents, it.totalCents, null)
    }, amounts, currency)
}

@Composable
internal fun QuickPdfPreview(snapshot: QuickPdfSnapshot, onDismiss: () -> Unit) {
    CompositionLocalProvider(LocalEstimateMoneyFormat provides snapshot.appearance.moneyFormat) {
        EstimateDocumentPreviewDialog(
            load = { snapshot.document },
            layout = { document, options, measurer ->
                val strings = PdfStrings(options.language)
                layoutQuickPdf(document, options, measurer, strings.quickLabels(),
                    strings.text(Res.string.quick_pdf_title), strings.text(Res.string.quick_pdf_notice))
            },
            onClose = onDismiss,
            editRoomSections = false,
            allowPresentationEditing = false,
            presentationDefaults = snapshot.appearance.defaults,
        )
    }
}
