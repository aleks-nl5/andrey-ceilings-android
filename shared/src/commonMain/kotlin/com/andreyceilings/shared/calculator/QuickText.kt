package com.andreyceilings.shared.calculator

import androidx.compose.runtime.Composable
import com.andreyceilings.shared.estimate.FrozenPolygonGeometry
import com.andreyceilings.shared.livepricing.QuoteAmounts
import com.andreyceilings.shared.livepricing.QuoteDiscountMode
import com.andreyceilings.shared.measurement.formatElementMilli
import com.andreyceilings.shared.measurement.formatMeasurementArea
import com.andreyceilings.shared.measurement.formatMeasurementLength
import com.andreyceilings.shared.money.EstimateMoneyFormat
import com.andreyceilings.shared.money.moneyNumber
import com.andreyceilings.shared.resources.*
import org.jetbrains.compose.resources.stringResource

internal data class QuickTextLabels(
    val title: String,
    val area: String,
    val perimeter: String,
    val corners: String,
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
    stringResource(Res.string.quick_corners),
    stringResource(Res.string.p5d_subtotal),
    stringResource(Res.string.quick_discount_amount),
    stringResource(Res.string.quick_total),
    stringResource(Res.string.quick_line_amount),
)

internal fun quickGeometryText(geometry: FrozenPolygonGeometry, labels: QuickTextLabels): List<String> = listOf(
    labels.area.replace("%1\$s", formatMeasurementArea(geometry.areaSquareMeters)),
    labels.perimeter.replace("%1\$s", formatMeasurementLength(geometry.perimeterMeters)),
    labels.corners.replace("%1\$d", geometry.vertices.size.toString()),
)

internal fun quickDiscountText(snapshot: QuickCalculation, money: EstimateMoneyFormat, labels: QuickTextLabels) =
    quickDiscountText(snapshot.amounts, snapshot.currency, money, labels)

internal fun quickDiscountText(amounts: QuoteAmounts, currency: String, money: EstimateMoneyFormat, labels: QuickTextLabels): String {
    val amount = money.format(amounts.discountCents, currency)
    val discount = if (amounts.discountMode == QuoteDiscountMode.PERCENT)
        "${moneyNumber(amounts.discountBasisPoints.toLong(), fixedFraction = false)}% · $amount"
    else amount
    return labels.discount.replace("%1\$s", discount)
}

internal fun quickLineText(line: QuickLine, currency: String, money: EstimateMoneyFormat, labels: QuickTextLabels): String =
    labels.line.replace("%1\$s", formatElementMilli(line.quantityMilli) + " " + line.item.unit)
        .replace("%2\$s", money.format(line.priceCents, currency))
        .replace("%3\$s", money.format(line.totalCents, currency))

internal fun formatQuickText(
    snapshot: QuickCalculation,
    detailed: Boolean,
    money: EstimateMoneyFormat,
    labels: QuickTextLabels,
): String = buildList {
    add(labels.title)
    addAll(quickGeometryText(snapshot.geometry, labels))
    if (detailed) {
        add("")
        snapshot.lines.forEach { line ->
            add(line.item.title)
            add(quickLineText(line, snapshot.currency, money, labels))
        }
    }
    add("")
    add(labels.subtotal.replace("%1\$s", money.format(snapshot.amounts.subtotalCents, snapshot.currency)))
    add(quickDiscountText(snapshot, money, labels))
    add(labels.total.replace("%1\$s", money.format(snapshot.amounts.finalCents, snapshot.currency)))
}.joinToString("\n")
