package com.andreyceilings.shared.calculator

import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.estimate.FrozenPolygonGeometry
import com.andreyceilings.shared.livepricing.*
import com.andreyceilings.shared.measurement.*
import com.andreyceilings.shared.money.EstimateCurrency
import com.andreyceilings.shared.prices.PriceCatalogRules
import com.andreyceilings.shared.prices.PriceParameters

internal data class QuickLineInput(val selected: ActiveCatalogItem, val quantity: String? = null) {
    val automatic get() = selected.quantityMode.workspaceQuantity() != ElementQuantity.Unknown

    /** Acknowledge only the observed price, never replace selection metadata or quantities. */
    fun acknowledgePrice(item: ActiveCatalogItem): QuickLineInput =
        if (selected.uuid == item.uuid && selected.code == item.code && selected.unit == item.unit &&
            selected.quantityMode == item.quantityMode && selected.placementKind == item.placementKind)
            copy(selected = selected.copy(salePrice = item.salePrice))
        else this
}

internal data class QuickDraft(
    val outline: MeasurementOutlineDraft = MeasurementCreateDraft.emptyTemplate("rectangle"),
    val canvas: QuickLineInput? = null,
    val profile: QuickLineInput? = null,
    val extras: List<QuickLineInput> = emptyList(),
    val discount: String = "",
    val discountMode: QuoteDiscountMode = QuoteDiscountMode.PERCENT,
    val defaultsApplied: Boolean = false,
) {
    fun initialize(catalog: ActiveCatalogSnapshot): QuickDraft {
        if (defaultsApplied) return this
        fun default(code: String, role: BusinessRole) = catalog.items
            .firstOrNull { it.code == code && it.materialRole() == role }
            ?.let(::QuickLineInput)
        return copy(
            canvas = default("canvas.pvc_matte", BusinessRole.CANVAS),
            profile = default("profile.standard_alu", BusinessRole.PRIMARY_PROFILE),
            defaultsApplied = true,
        )
    }
}

internal fun ActiveCatalogItem.materialRole() = materialRole(unit, quantityMode, placementKind)

internal enum class QuickLineProblem { MISSING, CHANGED, INVALID_PRICE, INVALID_QUANTITY, GEOMETRY, OVERFLOW }

internal data class QuickLine(
    val item: ActiveCatalogItem,
    val quantityMilli: Long,
    val priceCents: Long,
    val totalCents: Long,
)

internal data class QuickLineResult(
    val line: QuickLine? = null,
    val problem: QuickLineProblem? = null,
    val priceChanged: Boolean = false,
)

internal data class QuickCalculation(
    val geometry: FrozenPolygonGeometry,
    val lines: List<QuickLine>,
    val amounts: QuoteAmounts,
    val currency: String,
)

internal data class QuickResult(
    val contour: MeasurementCreateValidation,
    val rows: List<QuickLineResult>,
    val discountInvalid: Boolean,
    val overflow: Boolean,
    /** Sum of resolved rows only; null if none are known or the sum overflows. */
    val knownSubtotalCents: Long?,
    val complete: QuickCalculation?,
)

internal fun calculateQuick(draft: QuickDraft, precision: MeasurementPrecision, catalog: ActiveCatalogSnapshot?): QuickResult {
    val contour = validateMeasurementOutline(draft.outline, precision)
    val geometry = contour.geometry
    val current = catalog?.items.orEmpty().associateBy { it.uuid }
    val rows = (listOf(draft.canvas, draft.profile) + draft.extras).mapIndexed { index, input ->
        val requiredRole = when (index) {
            0 -> BusinessRole.CANVAS
            1 -> BusinessRole.PRIMARY_PROFILE
            else -> null
        }
        val item = input?.let { current[it.selected.uuid] }
        when {
            item == null -> QuickLineResult(problem = QuickLineProblem.MISSING)
            requiredRole != null && item.materialRole() != requiredRole -> QuickLineResult(problem = QuickLineProblem.CHANGED)
            else -> priceQuickLine(input, item, geometry)
        }
    }
    val lines = rows.mapNotNull { it.line }
    val subtotal = try {
        lines.fold(0L) { total, line -> PricingMath.add(total, line.totalCents) }
    } catch (_: PricingOverflow) {
        null
    }
    val allRows = lines.size == rows.size
    val discount = QuoteDiscount.parse(draft.discount.ifBlank { "0" }, draft.discountMode)
    val amounts = if (allRows && subtotal != null && discount != null) QuoteDiscount.calculate(subtotal, discount) else null
    val complete = if (geometry != null && amounts != null && catalog != null && EstimateCurrency.supports(catalog.currency))
        QuickCalculation(geometry, lines, amounts, catalog.currency) else null
    return QuickResult(contour, rows, discount == null || allRows && subtotal != null && amounts == null,
        subtotal == null, subtotal?.takeIf { lines.isNotEmpty() }, complete)
}

private fun priceQuickLine(input: QuickLineInput, item: ActiveCatalogItem, geometry: FrozenPolygonGeometry?): QuickLineResult {
    fun problem(reason: QuickLineProblem) = QuickLineResult(problem = reason)
    val selected = input.selected
    if (item.code != selected.code || item.unit != selected.unit || item.quantityMode != selected.quantityMode ||
        item.placementKind != selected.placementKind) return problem(QuickLineProblem.CHANGED)
    if (item.unit !in PriceCatalogRules.standardUnits ||
        runCatching { PriceParameters.validate(item.unit, item.quantityMode) }.isFailure) return problem(QuickLineProblem.CHANGED)
    val price = PricingMath.salePriceCents(item.salePrice) ?: return problem(QuickLineProblem.INVALID_PRICE)
    val quantity = if (input.automatic && input.quantity == null) {
        geometry ?: return problem(QuickLineProblem.GEOMETRY)
        capturedPricingQuantity(item.quantityMode.workspaceQuantity(), geometry)
    } else {
        parseElementMilli(input.quantity.orEmpty(), item.unit)
            ?.takeIf { fractionalBillableQuantity(item.unit) || it % 1000L == 0L }
    } ?: return problem(QuickLineProblem.INVALID_QUANTITY)
    val total = try {
        PricingMath.lineCents(price, quantity)
    } catch (_: PricingOverflow) {
        return problem(QuickLineProblem.OVERFLOW)
    }
    return QuickLineResult(QuickLine(item, quantity, price, total), priceChanged = selected.salePrice != item.salePrice)
}
