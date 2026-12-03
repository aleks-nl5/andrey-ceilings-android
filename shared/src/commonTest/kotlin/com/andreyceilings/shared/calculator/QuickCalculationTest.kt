package com.andreyceilings.shared.calculator

import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.livepricing.*
import com.andreyceilings.shared.measurement.MeasurementOutlineDraft
import com.andreyceilings.shared.measurement.MeasurementSideInput
import com.andreyceilings.shared.money.EstimateMoneyFormat
import com.andreyceilings.shared.prices.PlacementKind
import com.andreyceilings.shared.prices.QuantityMode
import kotlin.test.*

class QuickCalculationTest {
    @Test fun allCeilingShapesUseValidatedGeometryAndGlobalPrecision() {
        val l = MeasurementOutlineDraft.Template("l_shaped", mapOf("A" to "5", "B" to "4", "C" to "2", "D" to "2"))
        val orthogonal = MeasurementOutlineDraft.Orthogonal(listOf("4", "3", "4", "3").map { MeasurementSideInput(it) })
        for ((outline, area, perimeter) in listOf(
            Triple(rectangle, 13.7608, 14.92), Triple(l, 14.0, 18.0), Triple(orthogonal, 12.0, 14.0),
        )) {
            val result = assertNotNull(price(draft.copy(outline = outline)).complete)
            assertEquals(area, result.geometry.areaSquareMeters, 1e-10)
            assertEquals(perimeter, result.geometry.perimeterMeters, 1e-10)
            assertEquals(if (outline == l) 6 else 4, result.geometry.vertices.size)
        }
        assertNull(price(QuickDraft()).complete)
        assertNull(price(draft.copy(outline = orthogonal.copy(sides = orthogonal.sides.dropLast(1) + MeasurementSideInput("2")))).complete)
        assertNull(price(draft.copy(outline = l.copy(fields = l.fields + ("C" to "6")))).complete)
        assertNull(calculateQuick(draft, MeasurementPrecision.TEN_CENTIMETERS, catalog).complete)
        val rounded = assertNotNull(price().complete).lines.first()
        assertEquals(13761L, rounded.quantityMilli)
        assertEquals(137610L, rounded.totalCents)
    }

    @Test fun catalogModesAndManualOverridesUseExactMoney() {
        val spot = item("fixture.spot", "шт.", QuantityMode.MANUAL, PlacementKind.POINT, 0.0)
        val line = item("fixture.line", "м.п.", QuantityMode.ENTERED_LENGTH, PlacementKind.LINE, 10.01)
        val area = item("fixture.area", "м²", QuantityMode.MANUAL, PlacementKind.AREA, 4.25)
        val derived = item("fixture.service", "м²", QuantityMode.CEILING_AREA, PlacementKind.AREA, 1.0)
        val nextCatalog = catalog.copy(items = catalog.items + listOf(spot, line, area, derived))
        val extras = listOf(QuickLineInput(spot, "3"), QuickLineInput(line, ".505"), QuickLineInput(area, ",007"),
            QuickLineInput(derived))
        val changed = draft.copy(canvas = draft.canvas?.copy(quantity = "1.005"), extras = extras)
        val result = assertNotNull(price(changed, nextCatalog).complete)
        assertEquals(listOf(1005L, 14920L, 3000L, 505L, 7L, 13761L), result.lines.map { it.quantityMilli })
        assertEquals(listOf(10050L, 14920L, 0L, 506L, 3L, 1376L), result.lines.map { it.totalCents })
        assertEquals(13761L, price(changed.copy(canvas = changed.canvas?.copy(quantity = null)), nextCatalog)
            .complete?.lines?.first()?.quantityMilli)
        for (text in listOf("", "0", "0.", "1,2.3", "1.25", "9000000000001", "-1")) {
            val bad = changed.copy(extras = listOf(QuickLineInput(spot, text)))
            assertEquals(QuickLineProblem.INVALID_QUANTITY, price(bad, nextCatalog).rows.last().problem)
            assertNull(price(bad, nextCatalog).complete)
        }
    }

    @Test fun latestCatalogUpdatesPriceAndCurrencyButRetainsIncompatibleSelections() {
        val changed = catalog.copy(currency = "EUR", currencyVersion = 2,
            items = listOf(canvas.copy(salePrice = 200.01), profile))
        val updated = price(draft, changed)
        assertTrue(updated.rows.first().priceChanged)
        assertEquals(20001L, updated.complete?.lines?.first()?.priceCents)
        assertEquals("EUR", updated.complete?.currency)
        val override = draft.copy(canvas = draft.canvas?.copy(quantity = "10.5"))
        val missing = price(override, changed.copy(items = listOf(profile)))
        assertNull(missing.complete)
        assertEquals(QuickLineProblem.MISSING, missing.rows.first().problem)
        val incompatible = price(override, changed.copy(items = listOf(canvas.copy(unit = "шт."), profile)))
        assertEquals(QuickLineProblem.CHANGED, incompatible.rows.first().problem)
        assertNull(incompatible.complete)
        assertEquals("10.5", override.canvas?.quantity)
        assertNull(QuickDraft().canvas)
        assertNull(QuickDraft().profile)
        assertNull(price(draft, catalog.copy(items = listOf(canvas.copy(salePrice = 0.001), profile))).complete)
    }

    @Test fun emptyHeaderIsReplacedOnlyByValidDataAndDoesNotFlashDuringRefresh() {
        assertFalse(quickHeaderShowsData(complete = false, pending = true, previouslyComplete = false))
        assertFalse(quickHeaderShowsData(complete = false, pending = false, previouslyComplete = false))
        assertTrue(quickHeaderShowsData(complete = true, pending = false, previouslyComplete = false))
        assertTrue(quickHeaderShowsData(complete = false, pending = true, previouslyComplete = true))
        assertFalse(quickHeaderShowsData(complete = false, pending = false, previouslyComplete = true))
        assertFalse(quickHeaderShowsData(complete = false, pending = true, previouslyComplete = false))
    }

    @Test fun retainedSessionResultIsOnlyUsableForItsExactInputs() {
        val precision = MeasurementPrecision.ONE_CENTIMETER
        val prices = QuickCatalogState.Ready(QuickCatalog(catalog, emptyMap()))
        val saved = QuickComputed(draft, precision, prices, price())
        assertTrue(saved.matches(draft, precision, prices))
        assertTrue(saved.matches(draft.copy(), precision, prices.copy()))
        assertFalse(saved.matches(draft.copy(discount = "5"), precision, prices))
        assertFalse(saved.matches(draft, MeasurementPrecision.entries.first { it != precision }, prices))
        assertFalse(saved.matches(draft, precision, QuickCatalogState.Loading))
        assertFalse(saved.matches(draft, precision, QuickCatalogState.Unavailable))
        val changed = prices.copy(catalog = prices.catalog.copy(prices =
            catalog.copy(items = listOf(canvas.copy(salePrice = 201.0), profile))))
        assertFalse(saved.matches(draft, precision, changed))
    }

    @Test fun additionalMaterialsRequireManualQuantityAndHaveNoResetAction() {
        val extraCanvas = canvas.copy(uuid = "extra.canvas", code = "canvas.extra")
        val extraProfile = profile.copy(uuid = "extra.profile", code = "profile.extra")
        val prices = catalog.copy(items = catalog.items + listOf(extraCanvas, extraProfile))
        assertEquals(BusinessRole.CANVAS, extraCanvas.materialRole())
        assertEquals(BusinessRole.PRIMARY_PROFILE, extraProfile.materialRole())
        assertTrue(quickQuantityResetVisible(null, materialSlot = true))
        for (material in listOf(extraCanvas, extraProfile)) {
            val input = QuickLineInput(material)
            assertTrue(input.supportsAutomaticQuantity(materialSlot = true))
            assertTrue(quickQuantityResetVisible(input, materialSlot = true))
            assertTrue(quickQuantityResetVisible(input.copy(quantity = "2.5"), materialSlot = true))
            for (quantity in listOf(null, "", "2.5")) {
                val extra = input.copy(quantity = quantity)
                assertFalse(extra.supportsAutomaticQuantity(materialSlot = false))
                assertFalse(quickQuantityResetVisible(extra, materialSlot = false))
                val result = price(draft.copy(extras = listOf(extra)), prices)
                if (quantity.isNullOrBlank()) {
                    assertEquals(QuickLineProblem.INVALID_QUANTITY, result.rows.last().problem)
                    assertNull(result.complete)
                } else {
                    assertEquals(2500L, assertNotNull(result.complete).lines.last().quantityMilli)
                }
            }
        }
        val both = draft.copy(extras = listOf(QuickLineInput(extraCanvas, "2.5"), QuickLineInput(extraProfile, "3.75")))
        val initial = assertNotNull(price(both, prices).complete)
        assertEquals(listOf(13761L, 14920L, 2500L, 3750L), initial.lines.map { it.quantityMilli })
        assertEquals(listOf(25000L, 3750L), initial.lines.drop(2).map { it.totalCents })
        val resized = both.copy(outline = MeasurementOutlineDraft.Template("rectangle", mapOf("length" to "4", "width" to "3")))
        assertEquals(listOf(12000L, 14000L, 2500L, 3750L),
            assertNotNull(price(resized, prices).complete).lines.map { it.quantityMilli })
        val automaticExtra = QuickLineInput(item("fixture.service", "м²", QuantityMode.CEILING_AREA, PlacementKind.AREA, 1.0))
        assertNull(automaticExtra.selected.materialRole())
        assertTrue(automaticExtra.supportsAutomaticQuantity(materialSlot = false))
        assertTrue(quickQuantityResetVisible(automaticExtra, materialSlot = false))
        assertTrue(quickQuantityResetVisible(automaticExtra.copy(quantity = "3"), materialSlot = false))
        val manualExtra = QuickLineInput(item("fixture.spot", "шт.", QuantityMode.MANUAL, PlacementKind.POINT, 1.0), "3")
        assertFalse(quickQuantityResetVisible(manualExtra, materialSlot = false))
    }

    @Test fun shareFabAppearsOnlyAfterInitialValidationAndRemainsStableDuringRefresh() {
        assertFalse(quickShareFabVisible(ready = false, pending = true, previouslyReady = false, unavailable = false))
        assertFalse(quickShareFabVisible(ready = false, pending = false, previouslyReady = false, unavailable = false))
        assertTrue(quickShareFabVisible(ready = true, pending = false, previouslyReady = false, unavailable = false))
        assertTrue(quickShareFabVisible(ready = false, pending = true, previouslyReady = true, unavailable = false))
        assertFalse(quickShareFabVisible(ready = false, pending = false, previouslyReady = true, unavailable = false))
        assertFalse(quickShareFabVisible(ready = false, pending = true, previouslyReady = true, unavailable = true))
    }

    @Test fun explicitMaterialsAreRequiredAndDockProgressTracksActualTotalRow() {
        val blank = QuickDraft(outline = rectangle)
        assertNull(price(blank).complete)
        assertNull(price(blank.copy(canvas = QuickLineInput(canvas))).complete)
        assertNull(price(blank.copy(profile = QuickLineInput(profile))).complete)
        assertNotNull(price(blank.copy(canvas = QuickLineInput(canvas), profile = QuickLineInput(profile))).complete)
        assertEquals(0f, quickTotalDockProgress(null, 600f, 40f))
        assertEquals(0f, quickTotalDockProgress(620f, 600f, 40f))
        assertEquals(0.5f, quickTotalDockProgress(580f, 600f, 40f))
        assertEquals(1f, quickTotalDockProgress(560f, 600f, 40f))
        assertEquals(1f, quickTotalDockProgress(200f, 600f, 40f))
        assertEquals(0.5f, quickTotalDockProgress(580f, 600f, 40f))
        assertEquals(0f, quickTotalDockProgress(600f, 600f, 40f))
    }

    @Test fun partialAmountsAreNotFinalAndPriceAcknowledgementDoesNotChangeQuantityOrMetadata() {
        val spot = item("fixture.spot", "шт.", QuantityMode.MANUAL, PlacementKind.POINT, 100.0)
        val withSpot = catalog.copy(items = catalog.items + spot)
        val pending = price(draft.copy(extras = listOf(QuickLineInput(spot))), withSpot)
        assertNull(pending.complete)
        assertEquals(price().complete?.amounts?.subtotalCents, pending.knownSubtotalCents)
        assertEquals(QuickLineProblem.INVALID_QUANTITY, pending.rows.last().problem)
        assertNull(price(QuickDraft()).knownSubtotalCents)
        val invalidDiscount = price(draft.copy(discount = "101"))
        assertNull(invalidDiscount.complete)
        assertEquals(price().complete?.amounts?.subtotalCents, invalidDiscount.knownSubtotalCents)
        val selected = QuickLineInput(canvas, "10.5")
        val newer = canvas.copy(salePrice = 200.01, updatedAt = 1)
        val changed = catalog.copy(items = listOf(newer, profile))
        val before = price(draft.copy(canvas = selected), changed)
        assertTrue(before.rows.first().priceChanged)
        val acknowledged = selected.acknowledgePrice(newer)
        assertEquals(selected.copy(selected = canvas.copy(salePrice = newer.salePrice)), acknowledged)
        val after = price(draft.copy(canvas = acknowledged), changed)
        assertFalse(after.rows.first().priceChanged)
        assertEquals(before.complete, after.complete)
        assertEquals(acknowledged, acknowledged.acknowledgePrice(newer.copy(unit = "шт.")))
        assertTrue(price(draft.copy(canvas = acknowledged), changed.copy(items = listOf(newer.copy(salePrice = 201.0), profile)))
            .rows.first().priceChanged)
    }

    @Test fun blankFixedAndPercentDiscountsAreCheckedAndNoOverflowIsPublished() {
        val baseline = assertNotNull(price().complete).amounts
        assertEquals(baseline.subtotalCents, baseline.finalCents)
        val percent = assertNotNull(price(draft.copy(discount = "12,5")).complete)
        assertEquals(QuoteDiscount.calculate(baseline.subtotalCents, 1250), percent.amounts)
        val fixedDraft = draft.copy(discountMode = QuoteDiscountMode.FIXED)
        assertEquals(baseline.finalCents - 1250, price(fixedDraft.copy(discount = "12.5")).complete?.amounts?.finalCents)
        assertEquals(baseline.finalCents, price(fixedDraft).complete?.amounts?.finalCents)
        for (text in listOf("99999999", "2.", "0.001", "-2")) {
            assertTrue(price(fixedDraft.copy(discount = text)).discountInvalid)
            assertNull(price(fixedDraft.copy(discount = text)).complete)
        }
        val expensive = canvas.copy(salePrice = 999_999_999.99)
        val expensiveCatalog = catalog.copy(items = listOf(expensive, profile))
        val excessive = draft.copy(canvas = QuickLineInput(expensive, "9000000000000"))
        assertEquals(QuickLineProblem.OVERFLOW, price(excessive, expensiveCatalog).rows.first().problem)
        assertNull(price(excessive, expensiveCatalog).complete)
        val nearLimit = "60000000"
        val expensiveProfile = profile.copy(salePrice = expensive.salePrice)
        val subtotalOverflow = price(draft.copy(canvas = QuickLineInput(expensive, nearLimit),
            profile = QuickLineInput(expensiveProfile, nearLimit)),
            catalog.copy(items = listOf(expensive, expensiveProfile)))
        // Each row fits, while their sum exceeds signed 64-bit cents.
        assertTrue(subtotalOverflow.rows.all { it.line != null })
        assertTrue(subtotalOverflow.overflow)
        assertNull(subtotalOverflow.knownSubtotalCents)
        assertNull(subtotalOverflow.complete)
    }

    @Test fun zeroDiscountIsOmittedFromBothSharingFormats() {
        for (input in listOf(draft, draft.copy(discount = "0"),
            draft.copy(discountMode = QuoteDiscountMode.FIXED, discount = "0"))) {
            val snapshot = assertNotNull(price(input).complete)
            for (detailed in listOf(false, true)) {
                val text = formatQuickText(snapshot, detailed, EstimateMoneyFormat(), labels)
                assertFalse(text.contains("Subtotal"))
                assertFalse(text.contains("Discount"))
                assertContains(text, "Total 1525,30 ₴")
            }
        }
        val fixed = assertNotNull(price(draft.copy(discountMode = QuoteDiscountMode.FIXED, discount = "5")).complete)
        assertContains(formatQuickText(fixed, false, EstimateMoneyFormat(), labels), "Discount 5 ₴")
    }

    @Test fun fractionalPercentDiscountOmitsOnlyInsignificantZeros() {
        val money = EstimateMoneyFormat(fixedFraction = true)
        for ((input, expected) in listOf(
            "0" to "0", "10" to "10", "12.5" to "12,5",
            "12.50" to "12,5", "12.05" to "12,05", "12.55" to "12,55",
            "0.01" to "0,01", "100" to "100",
        )) {
            val snapshot = assertNotNull(price(draft.copy(discount = input)).complete)
            val expectedAmount = money.format(snapshot.amounts.discountCents, snapshot.currency)
            val line = "Discount $expected% · $expectedAmount"
            assertEquals(expected, displayDiscountPercentInput(input))
            assertEquals(line, quickDiscountText(snapshot, money, labels))
            if (snapshot.amounts.discountCents != 0L) {
                for (detailed in listOf(false, true)) {
                    assertContains(formatQuickText(snapshot, detailed, money, labels), line)
                }
            }
        }
        for (partial in listOf("", "12,", "12.", "101", "12.555", "-1")) {
            assertEquals(partial, displayDiscountPercentInput(partial))
        }
        val fixed = assertNotNull(price(draft.copy(discountMode = QuoteDiscountMode.FIXED, discount = "12.50")).complete)
        assertEquals("Discount 12,50 ₴", quickDiscountText(fixed, money, labels))
    }

    @Test fun shortAndDetailedTextShareTheAmountsAndPdfProjection() {
        val snapshot = assertNotNull(price(draft.copy(discount = "10")).complete)
        val short = formatQuickText(snapshot, false, EstimateMoneyFormat(), labels)
        val detailed = formatQuickText(snapshot, true, EstimateMoneyFormat(), labels)
        assertEquals("""
            Preliminary calculation
            Area 13,7608 m²
            Perimeter 14,92 m

            Subtotal 1525,30 ₴
            Discount 10% · 152,53 ₴
            Total 1372,77 ₴
        """.trimIndent(), short)
        assertEquals(short.substringAfter("Subtotal"), detailed.substringAfter("Subtotal"))
        assertContains(detailed, "13,761 м² × 100 ₴ = 1376,10 ₴")
        val issuer = QuickPdfIssuer("Installer", "Company", listOf("contact@example.test"), null)
        val pdf = snapshot.toPdfDocument(issuer, includeDrawing = false)
        assertNull(pdf.drawing)
        assertEquals(pdf.amounts, snapshot.amounts)
        assertEquals(pdf.rows.map { it.totalCents }, snapshot.lines.map { it.totalCents })
        assertEquals(snapshot.geometry.vertices.size, snapshot.toPdfDocument(issuer, includeDrawing = true).drawing?.contour?.points?.size)
    }

    private fun price(input: QuickDraft = draft, prices: ActiveCatalogSnapshot = catalog) =
        calculateQuick(input, MeasurementPrecision.ONE_CENTIMETER, prices)

    private val canvas = item("canvas.pvc_matte", "м²", QuantityMode.CEILING_AREA, PlacementKind.NONE, 100.0)
    private val profile = item("profile.standard_alu", "м.п.", QuantityMode.CEILING_PERIMETER, PlacementKind.NONE, 10.0)
    private val catalog = ActiveCatalogSnapshot(listOf(canvas, profile))
    private val rectangle = MeasurementOutlineDraft.Template("rectangle", mapOf("length" to "4.12", "width" to "3.34"))
    private val draft = QuickDraft(outline = rectangle, canvas = QuickLineInput(canvas), profile = QuickLineInput(profile))

    private fun item(code: String, unit: String, mode: QuantityMode, placement: PlacementKind, price: Double) =
        ActiveCatalogItem(code, "group", code, code, unit, mode, placement, price, 0L, 0L)

    private val labels = QuickTextLabels(
        "Preliminary calculation", "Area %1\$s m²", "Perimeter %1\$s m",
        "Subtotal %1\$s", "Discount %1\$s", "Total %1\$s", "%1\$s × %2\$s = %3\$s",
    )
}
