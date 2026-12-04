package com.andreyceilings.shared.estimate

import com.andreyceilings.shared.localization.AppLanguage
import androidx.compose.ui.graphics.ImageBitmap
import com.andreyceilings.shared.resources.*
import org.jetbrains.compose.resources.StringResource
import com.andreyceilings.shared.money.EstimateCurrency
import com.andreyceilings.shared.money.EstimateMoneyFormat
import com.andreyceilings.shared.profile.IssuerFields
import com.andreyceilings.shared.profile.IssuerProfile
import com.andreyceilings.shared.settings.PdfDefaults
import com.andreyceilings.shared.settings.bitmap
import com.andreyceilings.shared.livepricing.BusinessRole
import com.andreyceilings.shared.livepricing.ExclusionReason
import com.andreyceilings.shared.livepricing.QuoteAmounts
import com.andreyceilings.shared.measurement.AreaShape
import com.andreyceilings.shared.measurement.ElementApproval
import com.andreyceilings.shared.measurement.MeasurementDrawingContour
import com.andreyceilings.shared.measurement.MeasurementGeometryCodec
import com.andreyceilings.shared.measurement.MeasurementGeometryView
import com.andreyceilings.shared.measurement.PointPositionMm
import com.andreyceilings.shared.measurement.measurementDrawingContour
import com.andreyceilings.shared.measurement.pricingProblemText
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

private val unsafeFileCharacters = Regex("[^\\p{L}\\p{N}._-]")

internal fun sanitizeEstimateFileStem(value: String, replacement: String): String =
    value.replace(unsafeFileCharacters, replacement)

@kotlinx.serialization.Serializable
internal enum class EstimateDocumentSection(val label: StringResource, val editable: Boolean = false) {
    ROOM(Res.string.p8b_pdf_section_room),
    DRAWING(Res.string.p8b_pdf_section_drawing),
    NOTES(Res.string.p8b_pdf_section_notes, true),
    PAYMENT(Res.string.p8b_pdf_section_payment, true),
    DEADLINES(Res.string.p8b_pdf_section_deadlines, true),
    WARRANTY(Res.string.p8b_pdf_section_warranty, true),
    ISSUER(Res.string.p8b_pdf_section_issuer),
    PHOTOS(Res.string.p8b_pdf_section_photos)
}

internal data class DocumentMoneyColumnLabels(val unitPrice: String, val total: String)

internal data class DocumentPresentationOptions(
    val order: List<EstimateDocumentSection>,
    val hidden: Set<EstimateDocumentSection> = emptySet(),
    val text: Map<EstimateDocumentSection, String> = emptyMap(),
    val fixedDiscountLabel: String? = null,
    val moneyColumnLabels: DocumentMoneyColumnLabels? = null,
    val pdf: PdfDefaults = PdfDefaults(),
    val language: AppLanguage = AppLanguage.UKRAINIAN,
    val unitLabels: Map<String, String> = emptyMap(),
    val moneyFormat: EstimateMoneyFormat = EstimateMoneyFormat(fixedFraction = true),
    val documentLabels: IndividualPdfLabels? = null,
    val previewOnly: Boolean = false,
    val includeBreakdown: Boolean = true,
)

/** Copy saved terms into a fresh, export-local presentation. Never reapply
 * defaults after editing, otherwise a cleared or hidden term would reappear. */
internal fun DocumentPresentationOptions.withDefaultTerms(): DocumentPresentationOptions {
    val sections = EstimateDocumentSection.entries.filter { it.editable }
    return copy(
        order = order + sections.filterNot { it in order },
        hidden = hidden + sections.filterNot { pdf.term(it).enabled },
        text = sections.associateWith { pdf.term(it).text } + text,
    )
}

internal fun DocumentPresentationOptions.visibleTerms(): List<Pair<EstimateDocumentSection, String>> =
    order.distinct().filter { it.editable && it !in hidden }.mapNotNull { section ->
        text[section]?.trim()?.takeIf(String::isNotEmpty)?.let { section to it }
    }

internal data class DocumentIssuer(val fields: IssuerFields, val logo: ImageBitmap?, val signature: ImageBitmap?)
internal fun IssuerProfile.documentIssuer() = DocumentIssuer(fields, logo?.bitmap(), signature?.bitmap())
internal data class DocumentPhoto(val image: ImageBitmap, val caption: String)
internal fun interface DocumentPhotoProvider { fun currentPhotos(): List<DocumentPhoto> }

internal class FrozenEstimateDocument private constructor(
    val publicNumber: String,
    val version: Long,
    val createdOn: String,
    val title: String,
    val project: String,
    val currentAddress: String?,
    val room: String,
    val measuredArea: String,
    val perimeter: String,
    val rows: List<Row>,
    val amounts: QuoteAmounts,
    val omissions: List<String>,
    val drawing: Drawing,
    val currency: String,
    val issuer: DocumentIssuer?,
) {
    data class Row(
        val title: String,
        val unit: String,
        val quantityMilli: Long,
        val unitPriceCents: Long,
        val totalCents: Long,
        val roundedAreaMilli: Long?,
        val category: FrozenPriceCategory? = null,
    )

    data class Drawing(
        val contour: MeasurementDrawingContour,
        val points: List<PointPositionMm>,
        val lines: List<Pair<PointPositionMm, PointPositionMm>>,
        val areas: List<AreaShape>
    )

    val fileName: String get() = "${sanitizeEstimateFileStem(publicNumber, "_").take(64).trim('.', '_').ifEmpty { "koshtorys" }}-v$version.pdf"

    companion object {
        fun demo(title: String, room: String, material: String, unit: String, currency: String,
            issuer: DocumentIssuer?, drawing: Drawing, discountBasisPoints: Int = 0): FrozenEstimateDocument {
            val item = Row(material, unit, 14200L, 12500L, 177500L, null, FrozenPriceCategory("demo", material))
            return FrozenEstimateDocument("", 1, "2026-12-01", title, title, null, room, "14,2", "15,2",
                listOf(item), com.andreyceilings.shared.livepricing.QuoteDiscount.calculate(item.totalCents, discountBasisPoints),
                emptyList(), drawing, currency, issuer)
        }

        /** Receives an exact repository projection after the stored proof and receipts were checked. */
        internal fun from(saved: SavedIndividualQuote, currentAddress: String?, zone: TimeZone,
            issuer: DocumentIssuer? = null): FrozenEstimateDocument {
            val frozen = saved.frozen
            val source = frozen.source
            val geometry = MeasurementGeometryCodec.read(source.drawingJson)
            val contour = checkNotNull(measurementDrawingContour(MeasurementGeometryView.Captured(geometry)))
            val elements = source.elements.associateBy { "element:${it.uuid}" }
            return FrozenEstimateDocument(
                publicNumber = frozen.publicNumber,
                version = saved.versionNumber,
                createdOn = Instant.fromEpochMilliseconds(saved.createdAt).toLocalDateTime(zone).date.toString(),
                title = frozen.title,
                project = source.projectTitle,
                currentAddress = currentAddress?.takeIf { it.isNotBlank() },
                room = source.measurementName,
                measuredArea = geometry.areaSquareMeters.toString().replace('.', ','),
                perimeter = geometry.perimeterMeters.toString().replace('.', ','),
                rows = frozen.rows.map { (_, row, category) ->
                    Row(row.title, row.unit, row.effectiveBillableQuantityMilli, row.unitPriceCents, row.totalCents,
                        row.sourceQuantityMilli.takeIf { row.quantityRoundingPolicy != null }, category)
                },
                amounts = frozen.amounts,
                currency = frozen.currency,
                issuer = issuer,
                omissions = frozen.omissions.map { omitted ->
                    val element = checkNotNull(elements[omitted.sourceKey])
                    require(element.approval == ElementApproval.APPROVED &&
                        element.businessRole !in listOf(BusinessRole.CANVAS, BusinessRole.PRIMARY_PROFILE))
                    val reason = when (omitted.reason) {
                        ExclusionReason.USER_EXCLUDED -> "Виключено під час збереження"
                        ExclusionReason.UNRESOLVED -> {
                            require(omitted.problems.isNotEmpty())
                            omitted.problems.joinToString(transform = ::pricingProblemText)
                        }
                    }
                    "${element.label} · $reason"
                },
                drawing = Drawing(
                    contour,
                    source.points.filter { it.deletedAt == null && !it.mounting.unresolved }
                        .map { PointPositionMm(it.xMm, it.yMm) },
                    source.lines.filter { it.deletedAt == null && !it.unresolved }.map { it.start to it.end },
                    source.areas.filter { it.deletedAt == null && !it.unresolved }.map { it.shape }
                )
            )
        }
    }
}
