package com.andreyceilings.shared.estimate

import com.andreyceilings.shared.localization.RegionalFormat
import com.andreyceilings.shared.measurement.drawingLengthLabel
import com.andreyceilings.shared.localization.METRE
import kotlinx.datetime.LocalDate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.luminance
import com.andreyceilings.shared.money.EstimateCurrency
import com.andreyceilings.shared.money.moneyNumber
import com.andreyceilings.shared.settings.PdfDefaults
import com.andreyceilings.shared.settings.PdfLogoAlignment
import com.andreyceilings.shared.settings.PdfLogoSize
import com.andreyceilings.shared.settings.PdfBrandingMode
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.andreyceilings.shared.measurement.AreaShape
import com.andreyceilings.shared.measurement.DrawingLabelBounds
import com.andreyceilings.shared.measurement.DrawingLabelSize
import com.andreyceilings.shared.measurement.DrawingPoint
import com.andreyceilings.shared.measurement.MeasurementDrawingProjection
import com.andreyceilings.shared.measurement.PointPositionMm
import com.andreyceilings.shared.measurement.formatElementMilli
import com.andreyceilings.shared.measurement.layoutMeasurementDrawingForProjectedPoints
import com.andreyceilings.shared.measurement.optimalMeasurementDrawingProjection
import kotlin.math.roundToInt

/** Resolved A4 pages. The platform draws the same vector content as the preview. */
class EstimateDocumentPages internal constructor(
    val fileName: String,
    private val pages: List<List<DocumentMark>>,
    val exportable: Boolean = true
) {
    val count: Int get() = pages.size

    fun drawPage(scope: DrawScope, index: Int) = with(scope) {
        scale(size.width / WIDTH, size.height / HEIGHT, pivot = Offset.Zero) {
            drawRect(Color.White, size = Size(WIDTH.toFloat(), HEIGHT.toFloat()))
            pages[index].forEach { it.draw(this) }
        }
    }

    internal fun drawingLocations(): List<Pair<Int, Float>> = pages.flatMapIndexed { index, marks ->
        marks.filterIsInstance<DocumentMark.Drawing>().map { index to it.y }
    }

    internal fun drawingPanelHeights(): List<Float> = pages.flatMap { marks ->
        marks.filterIsInstance<DocumentMark.Drawing>().map { it.panelHeight }
    }

    /** Resolved image geometry for layout regression proofs, without raster sampling. */
    internal fun pageImageBounds(index: Int): List<androidx.compose.ui.unit.IntRect> =
        pages[index].filterIsInstance<DocumentMark.Image>().map {
            androidx.compose.ui.unit.IntRect(it.x, it.y, it.x + it.width, it.y + it.height)
        }

    internal fun pageText(index: Int): String =
        pages[index].filterIsInstance<DocumentMark.Text>().joinToString("\n") { it.layout.layoutInput.text.text }

    companion object {
        const val WIDTH = 595
        const val HEIGHT = 842
    }
}

internal sealed interface DocumentMark {
    fun draw(scope: DrawScope)

    data class Text(val layout: TextLayoutResult, val x: Float, val y: Float) : DocumentMark {
        override fun draw(scope: DrawScope) = with(scope) { drawText(layout, topLeft = Offset(x, y)) }
    }

    data class Rule(val y: Float, val color: Color) : DocumentMark {
        override fun draw(scope: DrawScope) = with(scope) {
            drawLine(color, Offset(40f, y), Offset(555f, y), strokeWidth = 0.65f)
        }
    }

    data class Frame(val x: Float, val y: Float, val width: Float, val height: Float, val color: Color) : DocumentMark {
        override fun draw(scope: DrawScope) = with(scope) {
            drawRect(color, Offset(x, y), Size(width, height), style = Stroke(1f))
        }
    }

    data class SignatureLine(val y: Float) : DocumentMark {
        override fun draw(scope: DrawScope) = with(scope) {
            drawLine(Color(0xFF242424), Offset(40f, y), Offset(220f, y), strokeWidth = 0.8f)
        }
    }

    data class Image(val bitmap: ImageBitmap, val x: Int, val y: Int, val width: Int, val height: Int, val monochrome: Boolean) : DocumentMark {
        override fun draw(scope: DrawScope) = with(scope) {
            drawImage(bitmap, dstOffset = IntOffset(x, y), dstSize = IntSize(width, height),
                colorFilter = if (monochrome) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null)
        }
    }

    data class Drawing(
        val drawing: FrozenEstimateDocument.Drawing,
        val projection: MeasurementDrawingProjection,
        val labels: List<VertexLabel>,
        val y: Float,
        val accent: Color,
        val palette: DocumentDrawingPalette,
        val panelHeight: Float = DrawingHeight
    ) : DocumentMark {
        override fun draw(scope: DrawScope) = with(scope) {
            fun screen(p: DrawingPoint): Offset = projection.project(p).let { Offset(40f + it.x.toFloat(), y + it.y.toFloat()) }
            fun screen(p: PointPositionMm) = screen(DrawingPoint(p.xMm.toDouble(), p.yMm.toDouble()))
            fun path(points: List<Offset>) = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }
            clipRect(40f, y, 40f + DrawingWidth, y + panelHeight) {
                val vertices = drawing.contour.points.map { screen(it) }
                val contour = path(vertices)
                drawRect(palette.background, Offset(40f, y), Size(DrawingWidth, panelHeight))
                drawPath(contour, palette.ink, style = Stroke(1.8f))
                drawing.areas.forEach { area ->
                    when (area) {
                        is AreaShape.Polygon -> drawPath(path(area.vertices.map { screen(it) }), accent, style = Stroke(1.3f))
                        is AreaShape.Circle -> drawCircle(accent, (area.radiusMm * projection.scale).toFloat(),
                            screen(area.center), style = Stroke(1.3f))
                    }
                }
                drawing.lines.forEach { (start, end) -> drawLine(accent, screen(start), screen(end), strokeWidth = 1.5f) }
                drawing.points.forEach { drawCircle(accent, 2.8f, screen(it)) }
                labels.forEach { label ->
                    val bounds = label.bounds
                    if (bounds.needsLeader) {
                        val center = Offset(40f + bounds.left + bounds.width / 2, y + bounds.top + bounds.height / 2)
                        drawLine(palette.guide, vertices[bounds.sideIndex], center, strokeWidth = 0.6f)
                    }
                }
                vertices.forEach { drawCircle(palette.ink, 1.6f, it) }
                labels.forEach { label ->
                    val bounds = label.bounds
                    val topLeft = Offset(40f + bounds.left, y + bounds.top)
                    drawRect(palette.background, topLeft - Offset(1f, 1f), Size(bounds.width + 2f, bounds.height + 2f))
                    drawText(label.text, topLeft = topLeft)
                }
            }
        }
    }

    data class VertexLabel(val bounds: DrawingLabelBounds, val text: TextLayoutResult)
}

private const val DrawingWidth = 515f
private const val DrawingHeight = 195f
private const val QuickDrawingHeight = 180f

private val Ink = Color(0xFF172D36)
internal data class DocumentDrawingPalette(val ink: Color, val guide: Color, val background: Color)

private val colorDrawing = DocumentDrawingPalette(Ink, Color(0xFF8CA2A7), Color.White)
private val greyDrawing = DocumentDrawingPalette(Color(0xFF242424), Color(0xFF919191), Color.White)

internal fun layoutEstimateDocument(
    document: FrozenEstimateDocument,
    options: DocumentPresentationOptions,
    measurer: TextMeasurer,
    photoProvider: DocumentPhotoProvider? = null
): EstimateDocumentPages = DocumentPagination(document.fileName, listOf(document.revisionHeading, document.project).joinToString(" · "), measurer,
    documentColumns(options, document.currency), options.pdf, requireNotNull(options.documentLabels), exportable = !options.previewOnly, region = options.moneyFormat.region, unitLabels = options.unitLabels).apply {
    val labels = requireNotNull(options.documentLabels)
    issuerHeader(document.issuer, options.pdf, labels.heading, document.revisionHeading,
        null)
    roomSection(document, options, photoProvider)
    documentTerms(options)
    issuerFooter(document.issuer, options.pdf)
}.finish()

internal data class ConsolidatedPdfLabels(
    val heading: String,
    val revision: String,
    val project: String,
    val address: String,
    val subtotal: String,
    val payable: String,
    val discount: String,
    val defaultTitles: Set<String> = setOf(heading),
) {
    fun visibleTitle(title: String?): String? = title?.takeUnless { value ->
        defaultTitles.any { value.trim().equals(it.trim(), ignoreCase = true) }
    }
}

internal fun layoutConsolidatedEstimateDocument(
    document: ConsolidatedEstimateDocument,
    options: DocumentPresentationOptions,
    measurer: TextMeasurer,
    labels: ConsolidatedPdfLabels
): EstimateDocumentPages = DocumentPagination(
    document.fileName, listOfNotNull(labels.heading, document.publicNumber?.let { labels.revision.replace("%2\$d", document.version.toString()).replace("%1\$s", it) },
        document.currentProjectTitle).joinToString(" · "), measurer, documentColumns(options, document.currency), options.pdf, requireNotNull(options.documentLabels),
    exportable = !options.previewOnly && document.publicNumber != null && document.version != null,
    region = options.moneyFormat.region, unitLabels = options.unitLabels,
).apply {
    val number = document.publicNumber
    val version = document.version
    val roomLabels = requireNotNull(options.documentLabels)
    issuerHeader(document.issuer, options.pdf, labels.heading,
        if (number != null && version != null) labels.revision.replace("%2\$d", version.toString()).replace("%1\$s", number) else null,
        document.createdOn?.let { roomLabels.date.replace("%1\$s", options.moneyFormat.region.date(LocalDate.parse(it))) })
    val title = labels.visibleTitle(document.title)
    pairedText(title.orEmpty(), roomLabels.address.replace("%1\$s", document.currentAddress ?: document.currentProjectTitle), leftBold = true)
    fun money(cents: Long) = options.moneyFormat.format(cents, document.currency)
    summaryTable(document.sections.map { section ->
        val room = section.document
        listOf("${room.room} · ${room.revisionHeading}", options.moneyFormat.region.decimal(room.measuredArea), money(room.amounts.finalCents))
    }, listOf(roomLabels.summaryRoom.ifBlank { roomLabels.room.substringBefore("%1\$s").trim(' ', '·', ':') },
        roomLabels.summaryArea.ifBlank { roomLabels.area.substringBefore("%1\$s").trim(' ', '·', ':') },
        documentColumns(options, document.currency).total))
    val amounts = document.amounts
    val deductions = if (amounts != null && amounts.discountCents != 0L) {
        val percent = if (amounts.discountMode == com.andreyceilings.shared.livepricing.QuoteDiscountMode.PERCENT) {
            " · ${options.moneyFormat.region.decimal(com.andreyceilings.shared.livepricing.formatDiscountPercent(amounts.discountBasisPoints))}%"
        } else ""
        listOf(roomLabels.subtotal.replace("%1\$s", money(amounts.subtotalCents)),
            "${roomLabels.discount} · −${money(amounts.discountCents)}$percent")
    } else emptyList()
    financialTotal(deductions, roomLabels.payable.replace("%1\$s", money(document.totalCents)))
    if (options.includeBreakdown) {
        val roomOptions = options.copy(order = emptyList())
        document.sections.forEach { section ->
            roomSection(section.document, roomOptions, null, compact = true)
        }
    }
    documentTerms(options)
    issuerFooter(document.issuer, options.pdf)
    if (EstimateDocumentSection.DRAWING !in options.hidden) {
        document.sections.forEach { section ->
            val room = section.document
            drawingSection(listOf(roomLabels.sections.getValue(EstimateDocumentSection.DRAWING), room.room, room.revisionHeading).joinToString(" · "), room.drawing)
        }
    }
}.finish()

internal fun layoutQuickPdf(
    document: com.andreyceilings.shared.calculator.QuickPdfDocument,
    options: DocumentPresentationOptions,
    measurer: TextMeasurer,
    text: com.andreyceilings.shared.calculator.QuickTextLabels,
    title: String,
    notice: String,
): EstimateDocumentPages {
    val labels = requireNotNull(options.documentLabels)
    val defaults = options.pdf
    val filename = sanitizeEstimateFileStem(title, "_") + ".pdf"
    return DocumentPagination(filename, title, measurer, documentColumns(options, document.currency), defaults,
        labels, exportable = true, region = options.moneyFormat.region, unitLabels = options.unitLabels).apply {
        val issuer = document.issuer
        val details = buildList {
            if (issuer.person.isNotBlank()) add(DocumentParagraph(issuer.person, 14, true))
            if (issuer.company.isNotBlank()) add(DocumentParagraph(issuer.company, 13, true))
            issuer.contacts.forEach { add(DocumentParagraph(it)) }
        }
        issuerHeader(details, issuer.logo, defaults, title, reference = null, date = null)
        rightParagraph(com.andreyceilings.shared.calculator.quickGeometryText(document.geometry, text, options.moneyFormat.region).joinToString("  ·  "))
        document.drawing?.let { drawingSection(labels.sections.getValue(EstimateDocumentSection.DRAWING), it, compact = true) }
        table(document.rows, "", fixedFraction = options.moneyFormat.fixedFraction)
        val money = options.moneyFormat
        val currency = document.currency
        val amounts = document.amounts
        val deductions = if (amounts.discountCents != 0L) listOf(
            text.subtotal.replace("%1\$s", money.format(amounts.subtotalCents, currency)),
            com.andreyceilings.shared.calculator.quickDiscountText(amounts, currency, money, text),
        ) else emptyList()
        financialTotal(deductions, text.total.replace("%1\$s", money.format(amounts.finalCents, currency)))
        paragraph(notice)
    }.finish()
}


private val FrozenEstimateDocument.revisionHeading get() = "$publicNumber · v$version"

private fun DocumentPagination.roomSection(
    document: FrozenEstimateDocument,
    options: DocumentPresentationOptions,
    photoProvider: DocumentPhotoProvider?,
    compact: Boolean = false
) {
    val labels = requireNotNull(options.documentLabels)
    fun money(cents: Long) = options.moneyFormat.format(cents, document.currency)
    val region = options.moneyFormat.region
    val area = labels.area.replace("%1\$s", region.decimal(document.measuredArea))
    val perimeter = labels.perimeter.replace("%1\$s", region.decimal(document.perimeter))
    val date = labels.date.replace("%1\$s", region.date(LocalDate.parse(document.createdOn)))
    val geometry = listOf(area, perimeter).joinToString("  ·  ")
    if (!compact) {
        val title = document.title.takeUnless { it.trim().equals(document.room.trim(), ignoreCase = true) || it.trim().equals(labels.heading.trim(), ignoreCase = true) }
        title?.let { paragraph(it, 14, bold = true) }
        pairedText(document.room, labels.address.replace("%1\$s", document.currentAddress ?: document.project), leftBold = true)
        if (document.omissions.isNotEmpty()) paragraph(labels.partial, bold = true)
        if (EstimateDocumentSection.DRAWING in options.order && EstimateDocumentSection.DRAWING !in options.hidden) {
            drawingSection(labels.sections.getValue(EstimateDocumentSection.DRAWING), document.drawing)
        }
    } else {
        heading(listOf(document.room, document.revisionHeading).joinToString(" · "))
        if (document.omissions.isNotEmpty()) paragraph(labels.partial, bold = true)
    }
    keep(80)
    pairedText(date, geometry)
    gap(8)
    table(document.rows, document.measuredArea, fixedFraction = options.moneyFormat.fixedFraction)

    val amounts = document.amounts
    val discountText = options.moneyFormat.region.decimal(com.andreyceilings.shared.livepricing.formatDiscountPercent(amounts.discountBasisPoints))
    val subtotal = labels.subtotal.replace("%1\$s", money(amounts.subtotalCents))
    val discountLine = if (amounts.discountMode == com.andreyceilings.shared.livepricing.QuoteDiscountMode.FIXED) {
        val value = "−${money(amounts.discountCents)}"
        listOfNotNull(options.fixedDiscountLabel, value).joinToString(" · ")
    } else "${labels.discount} $discountText % · ${money(amounts.discountCents)}"
    financialTotal(if (amounts.discountCents != 0L) listOf(subtotal, discountLine) else emptyList(),
        labels.payable.replace("%1\$s", money(amounts.finalCents)))

    if (document.omissions.isNotEmpty()) {
        heading(labels.omissions)
        document.omissions.forEach { item ->
            val reasons = if (item.reason == com.andreyceilings.shared.livepricing.ExclusionReason.USER_EXCLUDED)
                options.excludedAtSaveLabel else item.problems.mapNotNull(options.pricingProblemLabels::get).joinToString()
            paragraph(listOf(item.title, reasons).filter(String::isNotBlank).joinToString(" · "))
        }
    }
    options.order.filterNot { it in options.hidden }.forEach { section ->
        when (section) {
            EstimateDocumentSection.ROOM, EstimateDocumentSection.DRAWING -> Unit
            EstimateDocumentSection.ISSUER -> Unit
            EstimateDocumentSection.PHOTOS -> {
                val photos = photoProvider?.currentPhotos().orEmpty()
                if (photos.isNotEmpty()) {
                    heading(labels.sections.getValue(section))
                    photos.forEach {
                        image(it.image, 190)
                        if (it.caption.isNotBlank()) paragraph(it.caption)
                    }
                }
            }
            else -> Unit
        }
    }
}

private fun DocumentPagination.documentTerms(options: DocumentPresentationOptions) {
    val labels = requireNotNull(options.documentLabels)
    options.visibleTerms().forEach { (section, text) ->
        compactTerm(labels.sections.getValue(section), text)
    }
}

internal data class IndividualPdfLabels(
    val heading: String,
    val project: String,
    val address: String,
    val room: String,
    val date: String,
    val complete: String,
    val partial: String,
    val subtotal: String,
    val discount: String,
    val payable: String,
    val omissions: String,
    val table: List<String>,
    val area: String,
    val perimeter: String,
    val roundedArea: String,
    val page: String,
    val sections: Map<EstimateDocumentSection, String>,
    val brandText: String = "",
    val brandSlogan: String = "",
    val categorySubtotal: String = "",
    val summaryRoom: String = "",
    val summaryArea: String = "",
)

private fun documentColumns(options: DocumentPresentationOptions, currency: String): DocumentMoneyColumnLabels {
    val columns = requireNotNull(options.moneyColumnLabels)
    val unit = if (options.moneyFormat.useCode) currency else EstimateCurrency.symbol(currency)
    return DocumentMoneyColumnLabels(columns.unitPrice.replace("₴", unit), columns.total.replace("₴", unit))
}

private fun DocumentPagination.issuerHeader(issuer: DocumentIssuer?, defaults: PdfDefaults,
    title: String, reference: String?, date: String?) {
    val fields = issuer?.fields
    val details = buildList {
        if (fields != null) {
            if (defaults.person) issuerName(fields.givenName, fields.familyName).takeIf(String::isNotBlank)?.let { add(DocumentParagraph(it, 14, true)) }
            if (defaults.company && fields.company.isNotBlank()) add(DocumentParagraph(fields.company, 13, true))
            if (defaults.contacts) listOf(fields.phone, fields.extraPhone, fields.email, fields.website, fields.address)
                .filter(String::isNotBlank).forEach { add(DocumentParagraph(it)) }
        }
    }
    issuerHeader(details, issuer?.logo?.takeIf { defaults.logo }, defaults, title, reference, date)
}

private fun DocumentPagination.issuerHeader(
    details: List<DocumentParagraph>, logo: ImageBitmap?, defaults: PdfDefaults,
    title: String, reference: String?, date: String?,
) {
    val logoSize = when (defaults.logoSize) {
        PdfLogoSize.SMALL -> 100 to 48
        PdfLogoSize.MEDIUM -> 165 to 76
        PdfLogoSize.LARGE -> 235 to 110
    }
    val heading = listOf(DocumentParagraph(title, 14, true)) +
        listOfNotNull(reference, date).filter(String::isNotBlank).map { DocumentParagraph(it) }
    firstHeader(details, heading, logo, logoSize, defaults.logoAlignment)
}

private fun DocumentPagination.issuerFooter(issuer: DocumentIssuer?, defaults: PdfDefaults) {
    if (issuer == null) {
        if (defaults.signature) signatureAndRequisites(true, null, emptyList(), emptyList())
        return
    }
    val fields = issuer.fields
    val footer = buildList {
        if (defaults.legal) addAll(listOf(fields.taxId, fields.legalAddress))
        if (defaults.bank) addAll(listOf(fields.iban.filterNot(Char::isWhitespace).chunked(4).joinToString(" "), fields.bank))
    }.filter(String::isNotBlank)
    val signatureDetails = if (defaults.signature) listOf(issuerName(fields.givenName, fields.familyName), fields.signatureRole)
        .filter(String::isNotBlank) else emptyList()
    signatureAndRequisites(defaults.signature, issuer.signature, signatureDetails, footer)
}

private fun issuerName(given: String, family: String) = listOf(given, family).filter(String::isNotBlank).joinToString(" ")

private data class DocumentParagraph(val text: String, val font: Int = 11, val bold: Boolean = false)

/** A4 centre is fixed, not a function of either text column. Integer image
 * coordinates can differ from the exact centre by at most half a point. */
internal fun centeredHeaderImageX(width: Int): Int = (EstimateDocumentPages.WIDTH - width) / 2

internal fun centeredHeaderSideWidth(logoWidth: Int): Int =
    minOf(centeredHeaderImageX(logoWidth) - 40, 555 - centeredHeaderImageX(logoWidth) - logoWidth) - 12

/** Fixed units are PDF points, independent of screen density and font scaling. */
private class DocumentPagination(
    private val fileName: String,
    private val pageHeading: String,
    private val measurer: TextMeasurer,
    private val moneyColumns: DocumentMoneyColumnLabels,
    private val pdf: PdfDefaults,
    private val labels: IndividualPdfLabels,
    private val exportable: Boolean = true,
    private val region: RegionalFormat = RegionalFormat(),
    private val unitLabels: Map<String, String> = emptyMap(),
) {
    private val pages = mutableListOf<MutableList<DocumentMark>>()
    private var marks = mutableListOf<DocumentMark>()
    private var y = 0f
    private var pageTop = 0f
    private data class TotalBand(val page: Int, val top: Float, val left: Float, val after: Float)
    private var lastTotal: TotalBand? = null
    private val bottom = 795f
    private val drawingPalette = if (pdf.monochrome) greyDrawing else colorDrawing
    private val accent = if (pdf.monochrome) drawingPalette.ink else {
        val selected = Color(0xff000000L or pdf.accentRgb.toLong())
        if (selected.luminance() <= 0.26f) selected
        else Color(selected.red * 0.55f, selected.green * 0.55f, selected.blue * 0.55f)
    }

    init { newPage() }

    private fun newPage() {
        marks = mutableListOf()
        pages.add(marks)
        y = 35f
        if (pages.size > 1) {
            val header = lines(pageHeading, 515, 12, bold = true)
            header.forEach { place(it, 40f); y += it.size.height + 2 }
            rule()
            gap(12)
        }
        pageTop = y
    }

    fun firstHeader(details: List<DocumentParagraph>, heading: List<DocumentParagraph>,
        logo: ImageBitmap?, logoSize: Pair<Int, Int>, alignment: PdfLogoAlignment) {
        val inline = logo?.takeIf { alignment == PdfLogoAlignment.BETWEEN }
        val leftLogo = logo?.takeIf { alignment == PdfLogoAlignment.LEFT }
        if (logo != null && leftLogo == null && inline == null) image(logo, logoSize.second, logoSize.first, alignment)
        val hasLeft = details.isNotEmpty() || leftLogo != null
        val inlineWidth = if (inline == null) 0 else minOf(logoSize.first, 125)
        val inlineSize = inline?.let {
            val ratio = minOf(inlineWidth.toFloat() / it.width, logoSize.second.toFloat() / it.height)
            IntSize((it.width * ratio).roundToInt().coerceAtLeast(1), (it.height * ratio).roundToInt().coerceAtLeast(1))
        }
        // Both text columns wrap within their own lanes around the fixed logo.
        val sideWidth = inlineSize?.let { centeredHeaderSideWidth(it.width) }
        val leftWidth = sideWidth ?: 285
        val rightWidth = sideWidth ?: if (hasLeft) 210 else 515
        val left = details.flatMap { lines(it.text, leftWidth, it.font, it.bold) }
        val right = heading.flatMap { lines(it.text, rightWidth, it.font, it.bold) }
        val logoHeight = leftLogo?.let {
            val scale = minOf(logoSize.first.toFloat() / it.width, logoSize.second.toFloat() / it.height)
            (it.height * scale).roundToInt().coerceAtLeast(1) + 8
        } ?: 0
        val height = maxOf(logoHeight + left.sumOf { it.size.height + 3 }, right.sumOf { it.size.height + 3 }, inlineSize?.height ?: 0)
        if (y + height + 24 > bottom) {
            // Pathological long profile text must still remain readable, not clip.
            heading.forEach { paragraph(it.text, it.font, it.bold) }
            leftLogo?.let { image(it, logoSize.second, logoSize.first) }
            inline?.let { image(it, logoSize.second, logoSize.first, PdfLogoAlignment.CENTER) }
            details.forEach { paragraph(it.text, it.font, it.bold) }
        } else {
            val top = y
            leftLogo?.let { image(it, logoSize.second, logoSize.first) }
            left.forEach { place(it, 40f); gap(it.size.height + 3) }
            val leftBottom = y
            y = top
            right.forEach { place(it, 555f - it.size.width); gap(it.size.height + 3) }
            if (inline != null && inlineSize != null) {
                val x = centeredHeaderImageX(inlineSize.width)
                // Optical alignment with the first line of the two text columns.
                marks.add(DocumentMark.Image(inline, x, (top - 8f).roundToInt(),
                    inlineSize.width, inlineSize.height, pdf.monochrome))
            }
            y = maxOf(y, leftBottom, top + height)
        }
        gap(6)
        rule()
        gap(12)
        pageTop = y
    }

    fun keep(height: Int) {
        if (y + height > bottom) newPage()
    }

    fun gap(points: Int) { y += points }
    private fun rule(color: Color = accent) { marks.add(DocumentMark.Rule(y, color)) }
    private fun place(text: TextLayoutResult, x: Float) { marks.add(DocumentMark.Text(text, x, y)) }

    private fun measure(text: String, font: Int, bold: Boolean, width: Int? = null,
        color: Color = if (bold && font >= 14) accent else drawingPalette.ink): TextLayoutResult {
        val style = TextStyle(color = color, fontSize = font.sp,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
        return measurer.measure(text, style = style, softWrap = width != null,
            constraints = if (width == null) Constraints() else Constraints(maxWidth = width),
            density = Density(1f), layoutDirection = LayoutDirection.Ltr)
    }

    private fun lines(text: String, width: Int, font: Int, bold: Boolean = false,
        color: Color = if (bold && font >= 14) accent else drawingPalette.ink): List<TextLayoutResult> {
        val layout = measure(text, font, bold, width, color)
        return List(layout.lineCount) { line ->
            measure(text.substring(layout.getLineStart(line), layout.getLineEnd(line, visibleEnd = true)), font, bold, color = color)
        }
    }

    private fun number(text: String, width: Int): List<TextLayoutResult> {
        for (font in 10 downTo 6) {
            val layout = measure(text, font, false)
            if (layout.size.width <= width) return listOf(layout)
        }
        return lines(text, width, 6)
    }

    private fun renderParagraph(layout: List<TextLayoutResult>) {
        layout.forEach {
            val step = it.size.height + 3
            keep(step)
            place(it, 40f)
            gap(step)
        }
        gap(3)
    }

    fun paragraph(text: String, font: Int = 11, bold: Boolean = false) =
        renderParagraph(lines(text, 515, font, bold))

    fun rightParagraph(text: String, font: Int = 11) = alignedParagraph(text, font, true)
    fun centeredParagraph(text: String, font: Int = 11) = alignedParagraph(text, font, false)

    private fun alignedParagraph(text: String, font: Int, right: Boolean) {
        lines(text, 515, font).forEach {
            keep(it.size.height + 3)
            place(it, if (right) 555f - it.size.width else 40f + (515f - it.size.width) / 2f)
            gap(it.size.height + 3)
        }
        gap(3)
    }

    fun pairedText(left: String, right: String, leftBold: Boolean = false) {
        val leftLines = if (left.isBlank()) emptyList() else lines(left, 230, 11, leftBold)
        val rightLines = if (right.isBlank()) emptyList() else lines(right, 273, 11)
        pairedLines(leftLines, rightLines)
    }

    private fun pairedLines(left: List<TextLayoutResult>, right: List<TextLayoutResult>) {
        val steps = (0 until maxOf(left.size, right.size)).map { i ->
            maxOf(left.getOrNull(i)?.size?.height ?: 0, right.getOrNull(i)?.size?.height ?: 0) + 3
        }
        if (steps.sum() + 4 <= bottom - pageTop) keep(steps.sum() + 4)
        steps.forEachIndexed { index, step ->
            keep(step)
            left.getOrNull(index)?.let { place(it, 40f) }
            right.getOrNull(index)?.let { place(it, 555f - it.size.width) }
            gap(step)
        }
        gap(4)
    }

    fun signatureAndRequisites(showSignature: Boolean, signature: ImageBitmap?,
        signatureDetails: List<String>, requisites: List<String>) {
        if (!showSignature && requisites.isEmpty()) return
        val left = signatureDetails.flatMap { lines(it, 230, 11) }
        val right = requisites.flatMap { lines(it, 273, 11) }
        val pictureHeight = if (!showSignature) 0 else if (signature == null) 40 else {
            val ratio = minOf(200f / signature.width, 65f / signature.height)
            (signature.height * ratio).roundToInt().coerceAtLeast(1) + 8
        }
        val rightHeight = right.sumOf { it.size.height + 3 }
        val leftHeight = left.sumOf { it.size.height + 3 } + pictureHeight
        // Only use the empty left lane of the immediately preceding total.
        // Never overlap financial text/frames or a previous table row.
        val overlap = if (showSignature && signature != null) lastTotal?.takeIf {
            it.page == pages.size && it.after == y && it.left >= 250f
        }?.let { minOf(pictureHeight, (y - it.top).toInt().coerceAtLeast(0)) } ?: 0 else 0
        val blockHeight = maxOf(leftHeight - overlap, rightHeight) + 12
        val fullBlockHeight = maxOf(leftHeight, rightHeight) + 12
        if (y + blockHeight > bottom && fullBlockHeight > bottom - pageTop) {
            // Pathological long text falls back to readable flow, not clipping.
            if (showSignature) {
                keep(pictureHeight + 12)
                if (signature != null) image(signature, 65, 200) else { gap(32); marks.add(DocumentMark.SignatureLine(y)); gap(8) }
                signatureDetails.forEach { paragraph(it) }
            }
            requisites.forEach { rightParagraph(it) }
            return
        }
        val before = pages.size
        keep(blockHeight)
        val actualOverlap = if (pages.size == before) overlap else 0
        gap(4)
        val top = y
        val baseline = top + maxOf(leftHeight - actualOverlap, rightHeight)
        if (showSignature) {
            y = baseline - leftHeight
            if (signature != null) image(signature, 65, 200) else { gap(32); marks.add(DocumentMark.SignatureLine(y)); gap(8) }
            left.forEach { place(it, 40f); gap(it.size.height + 3) }
        }
        val leftBottom = y
        y = baseline - rightHeight
        right.forEach { place(it, 555f - it.size.width); gap(it.size.height + 3) }
        y = maxOf(y, leftBottom)
        gap(8)
    }

    /** Measure actual discount and total block, never reserve an arbitrary 75/100pt. */
    fun financialTotal(deductions: List<String>, text: String) {
        val layout = lines(text, 499, 14, bold = true)
        val needed = deductions.sumOf { paragraphHeight(lines(it, 515, 11)) } + layout.sumOf { it.size.height + 2 } + 12
        keep(needed)
        deductions.forEach { rightParagraph(it) }
        payable(text)
    }

    /** Keep the total's outline and all wrapped lines on one page. */
    private fun payable(text: String) {
        val layout = lines(text, 499, 14, bold = true)
        val height = layout.sumOf { it.size.height + 2 } + 12
        keep(height)
        val top = y
        val width = (layout.maxOf { it.size.width } + 16).toFloat().coerceAtMost(515f)
        marks.add(DocumentMark.Frame(555f - width, y, width, height.toFloat(), accent))
        gap(6)
        layout.forEach { line ->
            place(line, 547f - line.size.width)
            gap(line.size.height + 2)
        }
        gap(14)
        lastTotal = TotalBand(pages.size, top, 555f - width, y)
    }

    /** Compact financial summary remains present even when detailed rooms are hidden. */
    fun summaryTable(rows: List<List<String>>, headers: List<String>) {
        val widths = listOf(305, 85, 125)
        val offsets = widths.runningFold(40, Int::plus)
        fun cells(values: List<String>, bold: Boolean) = values.mapIndexed { index, value ->
            lines(value, widths[index] - 8, 10, bold)
        }
        fun height(cells: List<List<TextLayoutResult>>) =
            (0 until cells.maxOf { it.size }).sumOf { line -> cells.maxOf { it.getOrNull(line)?.size?.height ?: 0 } + 2 } + 4
        fun render(cells: List<List<TextLayoutResult>>, header: Boolean) {
            repeat(cells.maxOf { it.size }) { line ->
                var h = 0
                cells.forEachIndexed { index, cell -> cell.getOrNull(line)?.let {
                    val x = if (index == 0) offsets[index] else offsets[index + 1] - it.size.width - 7
                    place(it, x.toFloat())
                    h = maxOf(h, it.size.height)
                } }
                gap(h + 2)
            }
            gap(2)
            rule(if (header) accent else Color(0xFFD1D5D8))
            gap(2)
        }
        val headerCells = cells(headers, true)
        keep(height(headerCells) + 35)
        render(headerCells, true)
        rows.forEach { row ->
            val rowCells = cells(row, false)
            if (y + height(rowCells) > bottom) {
                newPage()
                render(headerCells, true)
            }
            // Exceptionally long room names can span pages rather than clipping.
            val lineCount = rowCells.maxOf { it.size }
            repeat(lineCount) { line ->
                val single = rowCells.map { it.getOrNull(line)?.let(::listOf).orEmpty() }
                if (y + height(single) > bottom) {
                    newPage()
                    render(headerCells, true)
                }
                var h = 0
                single.forEachIndexed { index, cell -> cell.firstOrNull()?.let {
                    place(it, (if (index == 0) offsets[index] else offsets[index + 1] - it.size.width - 7).toFloat())
                    h = maxOf(h, it.size.height)
                } }
                gap(h + 2)
            }
            gap(2)
            rule(Color(0xFFD1D5D8))
            gap(2)
        }
        gap(8)
    }

    private fun measureParagraphs(paragraphs: List<DocumentParagraph>) =
        paragraphs.map { lines(it.text, 515, it.font, it.bold) }

    private fun paragraphHeight(layout: List<TextLayoutResult>) = layout.sumOf { it.size.height + 3 } + 3

    private fun sectionBoundary(height: Int) {
        val spacing = if (y > pageTop) 17 else 0
        keep(height + spacing)
        if (y > pageTop) {
            gap(7)
            rule()
            gap(10)
        }
    }

    fun flowGroup(paragraphs: List<DocumentParagraph>) {
        val layouts = measureParagraphs(paragraphs)
        sectionBoundary(layouts.sumOf(::paragraphHeight))
        layouts.forEach(::renderParagraph)
    }

    fun heading(text: String) {
        keep(54)
        gap(12)
        paragraph(text, 14, bold = true)
    }

    /** Terms are visually subordinate to the financial and drawing headings.
     * Keep the accent and original semibold weight at a smaller size with tight spacing.
     * Keep the heading with the first line; long text may flow onto further pages.
     */
    fun compactTerm(title: String, text: String) {
        val header = lines(title, 515, 12, bold = true, color = accent)
        val body = lines(text, 515, 11)
        val headerHeight = header.sumOf { it.size.height + 1 }
        keep(4 + headerHeight + 1 + (body.firstOrNull()?.size?.height ?: 0) + 2)
        if (y > pageTop) gap(4)
        header.forEach { place(it, 40f); gap(it.size.height + 1) }
        gap(1)
        body.forEach {
            val step = it.size.height + 2
            keep(step)
            place(it, 40f)
            gap(step)
        }
        gap(2)
    }

    fun drawingSection(title: String, drawing: FrozenEstimateDocument.Drawing, compact: Boolean = false) {
        val names = com.andreyceilings.shared.measurement.measurementSideLabels(drawing.contour.points.size)
        val metre = unitLabels[METRE] ?: METRE
        val legend = drawing.contour.sideLabels.mapIndexed { index, side ->
            "${names[index]}: ${drawingLengthLabel(side, region, metre)}"
        }.joinToString("  ·  ")
        val headingGap = if (compact) 4 else 12
        val drawingGap = if (compact) 3 else 10
        val maxHeight = if (compact) QuickDrawingHeight else DrawingHeight
        val overhead = paragraphHeight(lines(title, 515, 14, true)) + headingGap +
            paragraphHeight(lines(legend, 515, 10)) + drawingGap
        val minHeight = (maxHeight * 0.75f).roundToInt()
        keep(overhead + minHeight)
        if (compact) {
            gap(headingGap)
            paragraph(title, 14, bold = true)
        } else heading(title)
        val available = (bottom - y - paragraphHeight(lines(legend, 515, 10)) - drawingGap).toInt()
        val height = available.coerceIn(minHeight, maxHeight.toInt()).toFloat()
        drawing(drawing, height, drawingGap)
        centeredParagraph(legend, 10)
    }

    fun drawing(drawing: FrozenEstimateDocument.Drawing, panelHeight: Float = DrawingHeight, afterGap: Int = 10) {
        keep(panelHeight.toInt() + afterGap)
        val contour = drawing.contour
        val textLayouts = contour.vertexNames.map { measure(it, 10, bold = true) }
        val sizes = textLayouts.map { DrawingLabelSize(it.size.width.toFloat(), it.size.height.toFloat()) }
        val projection = checkNotNull(optimalMeasurementDrawingProjection(
            contour, DrawingWidth, panelHeight,
            DrawingLabelSize(sizes.maxOf { it.width }, sizes.maxOf { it.height })
        ))
        val layout = layoutMeasurementDrawingForProjectedPoints(
            contour.points.map(projection::project), DrawingWidth, panelHeight, sizes = emptyList(),
            vertexSizes = sizes,
            placeCrowdedVertices = true
        )
        val labels = layout.vertexLabels.map { DocumentMark.VertexLabel(it, textLayouts[it.sideIndex]) }
        marks.add(DocumentMark.Drawing(drawing, projection, labels, y, accent, drawingPalette, panelHeight))
        gap(panelHeight.toInt() + afterGap)
    }

    fun image(bitmap: ImageBitmap, maxHeight: Int, maxWidth: Int = 515,
        alignment: PdfLogoAlignment = PdfLogoAlignment.LEFT) {
        val ratio = minOf(maxWidth.toFloat() / bitmap.width, maxHeight.toFloat() / bitmap.height)
        val width = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val height = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        keep(height + 8)
        val x = when (alignment) {
            PdfLogoAlignment.LEFT -> 40
            PdfLogoAlignment.CENTER, PdfLogoAlignment.BETWEEN -> centeredHeaderImageX(width)
            PdfLogoAlignment.RIGHT -> 555 - width
        }
        marks.add(DocumentMark.Image(bitmap, x, y.roundToInt(), width, height, pdf.monochrome))
        gap(height + 8)
    }

    fun table(
        rows: List<FrozenEstimateDocument.Row>,
        measuredArea: String,
        introduction: List<DocumentParagraph> = emptyList(),
        fixedFraction: Boolean,
    ) {
        val widths = listOf(172, 63, 73, 103, 104)
        val offsets = widths.runningFold(40, Int::plus)
        val header = labels.table +
            listOf(moneyColumns.unitPrice, moneyColumns.total)
        val headerCells = header.mapIndexed { index, text -> lines(text, widths[index] - 8, 10, bold = true) }
        fun band(cells: List<List<TextLayoutResult>>, line: Int) {
            var height = 0
            cells.forEachIndexed { index, cell -> cell.getOrNull(line)?.let {
                val x = if (index < 2) offsets[index] else offsets[index + 1] - (it.size.width + 7)
                place(it, x.toFloat())
                height = maxOf(height, it.size.height)
            } }
            gap(height + 2)
        }
        fun tableHeader() {
            repeat(headerCells.maxOf { it.size }) { band(headerCells, it) }
            rule()
            gap(2)
        }
        if (introduction.isEmpty()) {
            keep(46)
            tableHeader()
        }
        val groupedRows = rows.groupBy { it.category }.values.flatten()
        groupedRows.forEachIndexed { index, row ->
            val name = buildString {
                append(row.title)
                row.roundedAreaMilli?.let {
                    appendLine()
                    appendLine(labels.area.replace("%1\$s", region.decimal(measuredArea)))
                    append(labels.roundedArea.replace("%1\$s", region.decimal(formatElementMilli(it))))
                }
            }
            val values = listOf(name, unitLabels[row.unit] ?: row.unit, region.decimal(formatElementMilli(row.quantityMilli)),
                moneyNumber(row.unitPriceCents, fixedFraction, region.decimalSeparator),
                moneyNumber(row.totalCents, fixedFraction, region.decimalSeparator))
            val cells = values.mapIndexed { index, text ->
                val width = widths[index] - 8
                if (index < 2) lines(text, width, 10) else number(text, width)
            }
            val lineCount = cells.maxOf { it.size }
            val steps = (0 until lineCount).map { line -> cells.maxOf { it.getOrNull(line)?.size?.height ?: 0 } + 2 }
            // Keep ordinary rows whole. Oversized titles continue under the repeated header.
            val height = steps.sum() + 4
            val newCategory = row.category != null && (index == 0 || groupedRows[index - 1].category != row.category)
            val categoryTitle = if (newCategory) lines(checkNotNull(row.category).title, 515, 10, bold = true) else emptyList()
            val categoryHeight = categoryTitle.sumOf { it.size.height + 2 } + if (newCategory) 5 else 0
            if (index == 0 && introduction.isNotEmpty()) {
                val layouts = measureParagraphs(introduction)
                val headerHeight = (0 until headerCells.maxOf { it.size }).sumOf { line ->
                    headerCells.maxOf { it.getOrNull(line)?.size?.height ?: 0 } + 3
                } + 2
                val tableStart = headerHeight + categoryHeight + minOf(height, 100)
                val introHeight = layouts.sumOf(::paragraphHeight) + 12
                val pageCapacity = (bottom - pageTop).toInt()
                if (introHeight + tableStart <= pageCapacity) {
                    sectionBoundary(introHeight + tableStart)
                    layouts.forEach(::renderParagraph)
                } else {
                    // Oversized metadata can wrap across pages. Keep the revision and
                    // the start of its title together, and the status with the table.
                    val openingHeight = paragraphHeight(layouts.first()) + layouts[1].first().size.height + 3
                    sectionBoundary(openingHeight)
                    layouts.dropLast(1).forEach(::renderParagraph)
                    keep(paragraphHeight(layouts.last()) + 12 + tableStart)
                    renderParagraph(layouts.last())
                }
                gap(12)
                tableHeader()
            } else if (y + minOf(height, 60) + categoryHeight > bottom || height + categoryHeight < 650 && y + height + categoryHeight > bottom) {
                newPage()
                tableHeader()
            }
            if (newCategory) {
                keep(categoryHeight + minOf(height, 60))
                gap(2)
                renderParagraph(categoryTitle)
            }
            steps.forEachIndexed { line, step ->
                if (y + step + 4 > bottom) {
                    newPage()
                    tableHeader()
                }
                band(cells, line)
            }
            gap(2)
            rule(Color(0xFFD1D5D8))
            gap(2)

        }
        gap(8)
    }

    fun finish(): EstimateDocumentPages {
        val brand = if (pdf.branding == PdfBrandingMode.FIRM) LibellaroPdfBrand() else null
        pages.forEachIndexed { index, page ->
            page.add(DocumentMark.Rule(804f, accent))
            when (pdf.branding) {
                PdfBrandingMode.OFF -> Unit
                PdfBrandingMode.MINIMAL -> if (labels.brandText.isNotBlank()) {
                    lines(labels.brandText, 360, 10).firstOrNull()?.let { page.add(DocumentMark.Text(it, 40f, 809f)) }
                }
                PdfBrandingMode.FIRM -> {
                    page.add(checkNotNull(brand))
                    if (labels.brandSlogan.isNotBlank()) lines(labels.brandSlogan, 200, 9).firstOrNull()?.let {
                        page.add(DocumentMark.Text(it, 40f, 809f))
                    }
                }
            }
            val footer = lines(labels.page.replace("%1\$d", (index + 1).toString()).replace("%2\$d", pages.size.toString()), 130, 10).single()
            page.add(DocumentMark.Text(footer, 555f - footer.size.width, 809f))
        }
        return EstimateDocumentPages(fileName, pages, exportable)
    }
}
