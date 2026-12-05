package com.andreyceilings.shared.estimate

import com.andreyceilings.shared.localization.AppLanguage
import com.andreyceilings.shared.localization.appLanguageResourceEnvironment
import com.andreyceilings.shared.localization.standardUnitLabel
import com.andreyceilings.shared.localization.METRE
import com.andreyceilings.shared.prices.PriceCatalogRules
import com.andreyceilings.shared.livepricing.PricingProblemCode
import com.andreyceilings.shared.measurement.pricingProblemLabel
import com.andreyceilings.shared.resources.*
import org.jetbrains.compose.resources.DensityQualifier
import org.jetbrains.compose.resources.InternalResourceApi
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.ThemeQualifier
import org.jetbrains.compose.resources.getString

/** Resolve the generated document labels with an explicit, immutable resource locale. */
@OptIn(InternalResourceApi::class)
internal class PdfStrings(language: AppLanguage) {
    private val environment = appLanguageResourceEnvironment(language, ThemeQualifier.LIGHT, DensityQualifier.MDPI)

    suspend fun text(resource: StringResource): String = getString(environment, resource)

    suspend fun presentation(options: DocumentPresentationOptions): DocumentPresentationOptions = options.copy(
        unitLabels = PriceCatalogRules.standardUnits.associateWith { text(checkNotNull(standardUnitLabel(it))) } +
            (METRE to text(Res.string.unit_meter)),
        pricingProblemLabels = PricingProblemCode.entries.associateWith { text(pricingProblemLabel(it)) },
        excludedAtSaveLabel = text(Res.string.pdf_excluded_at_save),
        fixedDiscountLabel = text(Res.string.p5d_pdf_fixed_discount_label),
        moneyColumnLabels = DocumentMoneyColumnLabels(text(Res.string.document_money_unit_price),
            text(Res.string.document_money_total)),
        documentLabels = individualLabels(),
    )

    suspend fun consolidatedLabels(heading: String? = null): ConsolidatedPdfLabels =
        ConsolidatedPdfLabels(heading ?: text(Res.string.p6a_consolidated), text(Res.string.p5d_revision_heading), text(Res.string.p6b_project),
            text(Res.string.p6b_address), text(Res.string.p6b_subtotal), text(Res.string.p6b_payable),
            text(Res.string.p6b_discount), setOf(
                heading ?: text(Res.string.p6a_consolidated),
                PdfStrings(AppLanguage.UKRAINIAN).text(Res.string.p6a_consolidated),
                PdfStrings(AppLanguage.ENGLISH).text(Res.string.p6a_consolidated),
            ))
}

internal suspend fun PdfStrings.individualLabels() = IndividualPdfLabels(
    text(Res.string.p8b_pdf_work_heading), text(Res.string.p6b_project),
    text(Res.string.p8b_pdf_address), text(Res.string.p8b_pdf_room),
    text(Res.string.p8b_pdf_date), text(Res.string.p8b_pdf_complete),
    text(Res.string.p8b_pdf_partial), text(Res.string.p8b_pdf_subtotal),
    text(Res.string.p5d_discount), text(Res.string.p8b_pdf_payable),
    text(Res.string.p8b_pdf_omissions), listOf(text(Res.string.p8b_pdf_position),
        text(Res.string.p8b_pdf_unit), text(Res.string.p8b_pdf_quantity)),
    text(Res.string.p8b_pdf_area), text(Res.string.p8b_pdf_perimeter),
    text(Res.string.p8b_pdf_rounded_area), text(Res.string.p8b_pdf_page),
    EstimateDocumentSection.entries.associateWith { text(it.label) },
    brandText = text(Res.string.p8b_pdf_brand_text),
    brandSlogan = text(Res.string.p8b_pdf_brand_slogan),
    categorySubtotal = text(Res.string.p8b_pdf_category_subtotal),
    summaryRoom = text(Res.string.p8b_pdf_summary_room),
    summaryArea = text(Res.string.p8b_pdf_summary_area),
)
