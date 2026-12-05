package com.andreyceilings.shared.calculator

import androidx.compose.runtime.Composable
import com.andreyceilings.shared.estimate.FrozenPolygonGeometry
import com.andreyceilings.shared.localization.RegionalFormat
import com.andreyceilings.shared.livepricing.QuoteAmounts
import com.andreyceilings.shared.livepricing.QuoteDiscountMode
import com.andreyceilings.shared.measurement.formatElementMilli
import com.andreyceilings.shared.measurement.formatMeasurementArea
import com.andreyceilings.shared.measurement.formatMeasurementLength
import com.andreyceilings.shared.money.EstimateMoneyFormat
import com.andreyceilings.shared.livepricing.formatDiscountPercent
import com.andreyceilings.shared.resources.*
import org.jetbrains.compose.resources.stringResource

internal data class QuickTextLabels(
    val title: String,
    val area: String,
    val perimeter: String,
    val subtotal: String,
    val discount: String,
    val total: String,
    val line: String,
)

@Composable
internal fun quickTextLabels() = QuickTextLabels(
    stringResource(Res.string.quick_result),
    stringResource(Res.string.quick_export_area),
    stringResource(Res.string.quick_export_perimeter),
    stringResource(Res.string.p5d_subtotal),
    stringResource(Res.string.quick_discount_amount),
    stringResource(Res.string.quick_total),
    stringResource(Res.string.quick_line_amount),
)

internal suspend fun com.andreyceilings.shared.estimate.PdfStrings.quickLabels() = QuickTextLabels(
    text(Res.string.quick_result),
    text(Res.string.quick_export_area),
    text(Res.string.quick_export_perimeter),
    text(Res.string.p5d_subtotal),
    text(Res.string.quick_discount_amount),
    text(Res.string.quick_total),
    text(Res.string.quick_line_amount),
)

internal fun quickGeometryText(geometry: FrozenPolygonGeometry, labels: QuickTextLabels, region: RegionalFormat = RegionalFormat()): List<String> = listOf(
    labels.area.replace("%1\$s", region.decimal(formatMeasurementArea(geometry.areaSquareMeters))),
    labels.perimeter.replace("%1\$s", region.decimal(formatMeasurementLength(geometry.perimeterMeters))),
)

internal fun quickDiscountText(snapshot: QuickCalculation, money: EstimateMoneyFormat, labels: QuickTextLabels) =
    quickDiscountText(snapshot.amounts, snapshot.currency, money, labels)

internal fun quickDiscountText(amounts: QuoteAmounts, currency: String, money: EstimateMoneyFormat, labels: QuickTextLabels): String {
    val amount = money.format(amounts.discountCents, currency)
    val discount = if (amounts.discountMode == QuoteDiscountMode.PERCENT)
        "${money.region.decimal(formatDiscountPercent(amounts.discountBasisPoints))}% · $amount"
    else amount
    return labels.discount.replace("%1\$s", discount)
}

internal fun quickLineText(line: QuickLine, currency: String, money: EstimateMoneyFormat, labels: QuickTextLabels, unit: String = line.item.unit): String =
    labels.line.replace("%1\$s", money.region.decimal(formatElementMilli(line.quantityMilli)) + " " + unit)
        .replace("%2\$s", money.format(line.priceCents, currency))
        .replace("%3\$s", money.format(line.totalCents, currency))

internal fun formatQuickText(
    snapshot: QuickCalculation,
    detailed: Boolean,
    money: EstimateMoneyFormat,
    labels: QuickTextLabels,
    unitLabels: Map<String, String> = emptyMap(),
): String = buildList {
    add(labels.title)
    addAll(quickGeometryText(snapshot.geometry, labels, money.region))
    if (detailed) {
        add("")
        snapshot.lines.forEach { line ->
            add(line.item.title)
            add(quickLineText(line, snapshot.currency, money, labels, unitLabels[line.item.unit] ?: line.item.unit))
        }
    }
    add("")
    if (snapshot.amounts.discountCents != 0L) {
        add(labels.subtotal.replace("%1\$s", money.format(snapshot.amounts.subtotalCents, snapshot.currency)))
        add(quickDiscountText(snapshot, money, labels))
    }
    add(labels.total.replace("%1\$s", money.format(snapshot.amounts.finalCents, snapshot.currency)))
}.joinToString("\n")
