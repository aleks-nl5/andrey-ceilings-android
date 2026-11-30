package com.andreyceilings.shared.estimate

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
import com.andreyceilings.shared.measurement.formatMeasurementMoneyNumber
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

    data class Frame(val y: Float, val height: Float, val color: Color) : DocumentMark {
        override fun draw(scope: DrawScope) = with(scope) {
            drawRect(color, Offset(40f, y), Size(515f, height), style = Stroke(1f))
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
        val palette: DocumentDrawingPalette
    ) : DocumentMark {
        override fun draw(scope: DrawScope) = with(scope) {
            fun screen(p: DrawingPoint): Offset = projection.project(p).let { Offset(40f + it.x.toFloat(), y + it.y.toFloat()) }
            fun screen(p: PointPositionMm) = screen(DrawingPoint(p.xMm.toDouble(), p.yMm.toDouble()))
            fun path(points: List<Offset>) = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }
            clipRect(40f, y, 40f + DrawingWidth, y + DrawingHeight) {
                val vertices = drawing.contour.points.map { screen(it) }
                val contour = path(vertices)
                drawRect(palette.background, Offset(40f, y), Size(DrawingWidth, DrawingHeight))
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
    documentColumns(options, document.currency), options.pdf, requireNotNull(options.documentLabels), exportable = !options.previewOnly).apply {
    val labels = requireNotNull(options.documentLabels)
    issuerHeader(document.issuer, options.pdf, labels.heading, document.revisionHeading,
        labels.date.replace("%1\$s", document.createdOn))
    roomSection(document, options, photoProvider)
    issuerFooter(document.issuer, options.pdf)
}.finish()

internal data class ConsolidatedPdfLabels(
    val heading: String,
    val revision: String,
    val project: String,
    val address: String,
    val subtotal: String,
    val payable: String,
    val discount: String
)

internal fun layoutConsolidatedEstimateDocument(
    document: ConsolidatedEstimateDocument,
    options: DocumentPresentationOptions,
    measurer: TextMeasurer,
    labels: ConsolidatedPdfLabels
): EstimateDocumentPages = DocumentPagination(
    document.fileName, listOfNotNull(labels.heading, document.publicNumber?.let { labels.revision.replace("%2\$d", document.version.toString()).replace("%1\$s", it) },
        document.currentProjectTitle).joinToString(" · "), measurer, documentColumns(options, document.currency), options.pdf, requireNotNull(options.documentLabels),
    exportable = !options.previewOnly && document.publicNumber != null && document.version != null
).apply {
    val number = document.publicNumber
    val version = document.version
    val roomLabels = requireNotNull(options.documentLabels)
    issuerHeader(document.issuer, options.pdf, labels.heading,
        if (number != null && version != null) labels.revision.replace("%2\$d", version.toString()).replace("%1\$s", number) else null,
        document.createdOn?.let { roomLabels.date.replace("%1\$s", it) })
    document.title?.let { paragraph(it, 20, bold = true) }
    paragraph(labels.project.replace("%1\$s", document.currentProjectTitle))
    document.currentAddress?.let { paragraph(labels.address.replace("%1\$s", it)) }
    fun money(cents: Long) = options.moneyFormat.format(cents, document.currency)
    summaryTable(document.sections.map { section ->
        val room = section.document
        listOf("${room.room} · ${room.revisionHeading}", room.measuredArea, money(room.amounts.finalCents))
    }, listOf(roomLabels.summaryRoom.ifBlank { roomLabels.room.substringBefore("%1\$s").trim(' ', '·', ':') },
        roomLabels.summaryArea.ifBlank { roomLabels.area.substringBefore("%1\$s").trim(' ', '·', ':') },
        documentColumns(options, document.currency).total))
    val amounts = document.amounts
    if (amounts != null) {
        keep(100)
        paragraph(labels.subtotal.replace("%1\$s", money(amounts.subtotalCents)))
        val percent = if (amounts.discountMode == com.andreyceilings.shared.livepricing.QuoteDiscountMode.PERCENT) {
            " · ${formatMeasurementMoneyNumber(amounts.discountBasisPoints.toLong())}%"
        } else ""
        paragraph("${labels.discount} · −${money(amounts.discountCents)}$percent")
    }
    payable(labels.payable.replace("%1\$s", money(document.totalCents)))
    if (options.includeBreakdown) {
        val roomOptions = options.copy(order = emptyList())
        document.sections.forEach { section ->
            roomSection(section.document, roomOptions, null, compact = true)
        }
    }
    issuerFooter(document.issuer, options.pdf)
    if (EstimateDocumentSection.DRAWING !in options.hidden) {
        document.sections.forEach { section ->
            val room = section.document
            keep(280)
            heading("${room.room} · ${room.revisionHeading}")
            heading(roomLabels.sections.getValue(EstimateDocumentSection.DRAWING))
            drawing(room.drawing)
            paragraph(room.drawing.contour.namedSideLabels.joinToString("  ·  "), 10)
        }
    }
}.finish()

private val FrozenEstimateDocument.revisionHeading get() = "$publicNumber · v$version"

private fun DocumentPagination.roomSection(
    document: FrozenEstimateDocument,
    options: DocumentPresentationOptions,
    photoProvider: DocumentPhotoProvider?,
    compact: Boolean = false
) {
    val labels = requireNotNull(options.documentLabels)
    fun money(cents: Long) = options.moneyFormat.format(cents, document.currency)
    val metadata = buildList {
        add(DocumentParagraph(document.title, 15, bold = true))
        add(DocumentParagraph(labels.project.replace("%1\$s", document.project)))
        document.currentAddress?.let { add(DocumentParagraph(labels.address.replace("%1\$s", it))) }
        add(DocumentParagraph(labels.room.replace("%1\$s", document.room)))
        val date = labels.date.replace("%1\$s", document.createdOn)
        val completeness = if (document.omissions.isEmpty()) labels.complete
        else labels.partial
        if (compact) add(DocumentParagraph("$date  ·  $completeness"))
        else add(DocumentParagraph(completeness, bold = true))
    }
    val area = labels.area.replace("%1\$s", document.measuredArea)
    val perimeter = labels.perimeter.replace("%1\$s", document.perimeter)
    if (!compact) {
        metadata.forEach { paragraph(it.text, it.font, it.bold) }
        if (EstimateDocumentSection.DRAWING in options.order && EstimateDocumentSection.DRAWING !in options.hidden) {
            keep(250)
            heading(labels.sections.getValue(EstimateDocumentSection.DRAWING))
            drawing(document.drawing)
            paragraph(document.drawing.contour.namedSideLabels.joinToString("  ·  "), 10)
        }
        paragraph("$area  ·  $perimeter")
        gap(12)
        table(document.rows, document.measuredArea, fixedFraction = options.moneyFormat.fixedFraction)
    } else {
        val introduction = listOf(DocumentParagraph(document.revisionHeading, 18, bold = true)) + metadata +
            DocumentParagraph("$area  ·  $perimeter")
        table(document.rows, document.measuredArea, introduction, options.moneyFormat.fixedFraction)
    }

    val amounts = document.amounts
    val discount = amounts.discountBasisPoints
    val discountText = (discount / 100).toString() +
        (discount % 100).takeIf { it != 0 }?.let { "," + it.toString().padStart(2, '0').trimEnd('0') }.orEmpty()
    keep(75)
    val subtotal = labels.subtotal.replace("%1\$s", money(amounts.subtotalCents))
    val discountLine = if (amounts.discountMode == com.andreyceilings.shared.livepricing.QuoteDiscountMode.FIXED) {
        val value = "−${money(amounts.discountCents)}"
        listOfNotNull(options.fixedDiscountLabel, value).joinToString(" · ")
    } else "${labels.discount} $discountText % · ${money(amounts.discountCents)}"
    if (!compact) {
        paragraph(subtotal)
        paragraph(discountLine)
    } else {
        paragraph("$subtotal  ·  $discountLine")
    }
    payable(labels.payable.replace("%1\$s", money(amounts.finalCents)))

    if (document.omissions.isNotEmpty()) {
        heading(labels.omissions)
        document.omissions.forEach { paragraph(it) }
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
            else -> options.text[section]?.trim()?.takeIf(String::isNotEmpty)?.let {
                heading(labels.sections.getValue(section))
                paragraph(it)
            }
        }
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
    val logoSize = when (defaults.logoSize) {
        PdfLogoSize.SMALL -> 100 to 48
        PdfLogoSize.MEDIUM -> 165 to 76
        PdfLogoSize.LARGE -> 235 to 110
    }
    val heading = listOf(DocumentParagraph(title, 23, true)) +
        listOfNotNull(reference, date).filter(String::isNotBlank).map { DocumentParagraph(it) }
    firstHeader(details, heading, issuer?.logo?.takeIf { defaults.logo }, logoSize, defaults.logoAlignment)
}

private fun DocumentPagination.issuerFooter(issuer: DocumentIssuer?, defaults: PdfDefaults) {
    if (issuer == null) return
    val fields = issuer.fields
    val footer = buildList {
        if (defaults.legal) addAll(listOf(fields.taxId, fields.legalAddress))
        if (defaults.bank) addAll(listOf(fields.iban, fields.bank))
    }.filter(String::isNotBlank)
    if (footer.isNotEmpty()) flowGroup(footer.map { DocumentParagraph(it) })
    if (defaults.signature) {
        val name = issuerName(fields.givenName, fields.familyName)
        if (issuer.signature != null || name.isNotBlank() || fields.signatureRole.isNotBlank()) {
            keep(95)
            issuer.signature?.let { image(it, 65, 200) }
            if (name.isNotBlank()) paragraph(name)
            if (fields.signatureRole.isNotBlank()) paragraph(fields.signatureRole)
        }
    }
}

private fun issuerName(given: String, family: String) = listOf(given, family).filter(String::isNotBlank).joinToString(" ")

private data class DocumentParagraph(val text: String, val font: Int = 11, val bold: Boolean = false)

/** Fixed units are PDF points, independent of screen density and font scaling. */
private class DocumentPagination(
    private val fileName: String,
    private val pageHeading: String,
    private val measurer: TextMeasurer,
    private val moneyColumns: DocumentMoneyColumnLabels,
    private val pdf: PdfDefaults,
    private val labels: IndividualPdfLabels,
    private val exportable: Boolean = true
) {
    private val pages = mutableListOf<MutableList<DocumentMark>>()
    private var marks = mutableListOf<DocumentMark>()
    private var y = 0f
    private var pageTop = 0f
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
        val leftLogo = logo?.takeIf { alignment == PdfLogoAlignment.LEFT }
        if (logo != null && leftLogo == null) image(logo, logoSize.second, logoSize.first, alignment)
        val hasLeft = details.isNotEmpty() || leftLogo != null
        val left = details.flatMap { lines(it.text, 285, it.font, it.bold) }
        val right = heading.flatMap { lines(it.text, if (hasLeft) 210 else 515, it.font, it.bold) }
        val logoHeight = leftLogo?.let {
            val scale = minOf(logoSize.first.toFloat() / it.width, logoSize.second.toFloat() / it.height)
            (it.height * scale).roundToInt().coerceAtLeast(1) + 8
        } ?: 0
        val height = maxOf(logoHeight + left.sumOf { it.size.height + 3 }, right.sumOf { it.size.height + 3 })
        if (y + height + 24 > bottom) {
            // Pathological long profile text must still remain readable, not clip.
            heading.forEach { paragraph(it.text, it.font, it.bold) }
            leftLogo?.let { image(it, logoSize.second, logoSize.first) }
            details.forEach { paragraph(it.text, it.font, it.bold) }
        } else {
            val top = y
            leftLogo?.let { image(it, logoSize.second, logoSize.first) }
            left.forEach { place(it, 40f); gap(it.size.height + 3) }
            val leftBottom = y
            y = top
            right.forEach { place(it, 555f - it.size.width); gap(it.size.height + 3) }
            y = maxOf(y, leftBottom)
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

    private fun measure(text: String, font: Int, bold: Boolean, width: Int? = null): TextLayoutResult {
        val style = TextStyle(color = if (bold && font >= 14) accent else drawingPalette.ink, fontSize = font.sp,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
        return measurer.measure(text, style = style, softWrap = width != null,
            constraints = if (width == null) Constraints() else Constraints(maxWidth = width),
            density = Density(1f), layoutDirection = LayoutDirection.Ltr)
    }

    private fun lines(text: String, width: Int, font: Int, bold: Boolean = false): List<TextLayoutResult> {
        val layout = measure(text, font, bold, width)
        return List(layout.lineCount) { line ->
            measure(text.substring(layout.getLineStart(line), layout.getLineEnd(line, visibleEnd = true)), font, bold)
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

    /** Keep the total's outline and all wrapped lines on one page. */
    fun payable(text: String) {
        val layout = lines(text, 491, 19, bold = true)
        val height = layout.sumOf { it.size.height + 3 } + 20
        keep(height + 8)
        marks.add(DocumentMark.Frame(y, height.toFloat(), accent))
        gap(10)
        layout.forEach { line ->
            place(line, 543f - line.size.width)
            gap(line.size.height + 3)
        }
        gap(18)
    }

    /** Compact financial summary remains present even when detailed rooms are hidden. */
    fun summaryTable(rows: List<List<String>>, headers: List<String>) {
        val widths = listOf(305, 85, 125)
        val offsets = widths.runningFold(40, Int::plus)
        fun cells(values: List<String>, bold: Boolean) = values.mapIndexed { index, value ->
            lines(value, widths[index] - 8, 10, bold)
        }
        fun height(cells: List<List<TextLayoutResult>>) =
            (0 until cells.maxOf { it.size }).sumOf { line -> cells.maxOf { it.getOrNull(line)?.size?.height ?: 0 } + 3 } + 7
        fun render(cells: List<List<TextLayoutResult>>, header: Boolean) {
            repeat(cells.maxOf { it.size }) { line ->
                var h = 0
                cells.forEachIndexed { index, cell -> cell.getOrNull(line)?.let {
                    val x = if (index == 0) offsets[index] else offsets[index + 1] - it.size.width - 7
                    place(it, x.toFloat())
                    h = maxOf(h, it.size.height)
                } }
                gap(h + 3)
            }
            gap(2)
            rule(if (header) accent else Color(0xFFD1D5D8))
            gap(5)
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
                gap(h + 3)
            }
            gap(2)
            rule(Color(0xFFD1D5D8))
            gap(5)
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

    fun drawing(drawing: FrozenEstimateDocument.Drawing) {
        keep(205)
        val contour = drawing.contour
        val textLayouts = contour.vertexNames.map { measure(it, 10, bold = true) }
        val sizes = textLayouts.map { DrawingLabelSize(it.size.width.toFloat(), it.size.height.toFloat()) }
        val projection = checkNotNull(optimalMeasurementDrawingProjection(
            contour, DrawingWidth, DrawingHeight,
            DrawingLabelSize(sizes.maxOf { it.width }, sizes.maxOf { it.height })
        ))
        val layout = layoutMeasurementDrawingForProjectedPoints(
            contour.points.map(projection::project), DrawingWidth, DrawingHeight, sizes = emptyList(),
            vertexSizes = sizes,
            placeCrowdedVertices = true
        )
        val labels = layout.vertexLabels.map { DocumentMark.VertexLabel(it, textLayouts[it.sideIndex]) }
        marks.add(DocumentMark.Drawing(drawing, projection, labels, y, accent, drawingPalette))
        gap(205)
    }

    fun image(bitmap: ImageBitmap, maxHeight: Int, maxWidth: Int = 515,
        alignment: PdfLogoAlignment = PdfLogoAlignment.LEFT) {
        val ratio = minOf(maxWidth.toFloat() / bitmap.width, maxHeight.toFloat() / bitmap.height)
        val width = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val height = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        keep(height + 8)
        val x = when (alignment) {
            PdfLogoAlignment.LEFT -> 40
            PdfLogoAlignment.CENTER -> 40 + (515 - width) / 2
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
            gap(height + 3)
        }
        fun tableHeader() {
            repeat(headerCells.maxOf { it.size }) { band(headerCells, it) }
            rule()
            gap(4)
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
                    appendLine(labels.area.replace("%1\$s", measuredArea))
                    append(labels.roundedArea.replace("%1\$s", formatElementMilli(it)))
                }
            }
            val values = listOf(name, row.unit, formatElementMilli(row.quantityMilli),
                moneyNumber(row.unitPriceCents, fixedFraction),
                moneyNumber(row.totalCents, fixedFraction))
            val cells = values.mapIndexed { index, text ->
                val width = widths[index] - 8
                if (index < 2) lines(text, width, 10) else number(text, width)
            }
            val lineCount = cells.maxOf { it.size }
            val steps = (0 until lineCount).map { line -> cells.maxOf { it.getOrNull(line)?.size?.height ?: 0 } + 3 }
            // Keep ordinary rows whole. Oversized titles continue under the repeated header.
            val height = steps.sum() + 7
            val newCategory = row.category != null && (index == 0 || groupedRows[index - 1].category != row.category)
            val categoryTitle = if (newCategory) lines(checkNotNull(row.category).title, 515, 13, bold = true) else emptyList()
            val categoryHeight = categoryTitle.sumOf { it.size.height + 3 } + if (newCategory) 7 else 0
            if (index == 0 && introduction.isNotEmpty()) {
                val layouts = measureParagraphs(introduction)
                val headerHeight = (0 until headerCells.maxOf { it.size }).sumOf { line ->
                    headerCells.maxOf { it.getOrNull(line)?.size?.height ?: 0 } + 3
                } + 4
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
                gap(4)
                renderParagraph(categoryTitle)
            }
            steps.forEachIndexed { line, step ->
                if (y + step + 7 > bottom) {
                    newPage()
                    tableHeader()
                }
                band(cells, line)
            }
            gap(2)
            rule(Color(0xFFD1D5D8))
            gap(5)
            if (row.category != null && (index == groupedRows.lastIndex || groupedRows[index + 1].category != row.category)) {
                val subtotal = groupedRows.filter { it.category == row.category }.sumOf { it.totalCents }
                val subtotalLine = listOf(labels.categorySubtotal, moneyNumber(subtotal, fixedFraction)).filter(String::isNotBlank).joinToString(" · ")
                val layout = lines(subtotalLine, 515, 11, bold = true)
                keep(layout.sumOf { it.size.height + 3 } + 7)
                layout.forEach { place(it, 555f - it.size.width); gap(it.size.height + 3) }
                gap(7)
            }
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
                    if (labels.brandSlogan.isNotBlank()) lines(labels.brandSlogan, 265, 9).firstOrNull()?.let {
                        page.add(DocumentMark.Text(it, 133f, 813f))
                    }
                }
            }
            val footer = lines(labels.page.replace("%1\$d", (index + 1).toString()).replace("%2\$d", pages.size.toString()), 130, 10).single()
            page.add(DocumentMark.Text(footer, 555f - footer.size.width, 809f))
        }
        return EstimateDocumentPages(fileName, pages, exportable)
    }
}
