package com.andreyceilings.shared.localization

import com.andreyceilings.shared.money.CurrencyPlacement
import com.andreyceilings.shared.money.EstimateMoneyFormat
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

class AppRegionTest {
    @Test
    fun regionSelectionAndMoneyOptionsAreIndependentOfLanguageAndCurrency() {
        var stored: String? = "unknown"
        val state = AppRegionState({ stored }, { stored = it })
        assertEquals(AppRegion.SYSTEM, state.preference)
        state.select(AppRegion.US)
        assertEquals(AppRegion.US, AppRegionState({ stored }, {}).preference)

        val us = RegionalFormat.forTag(stored)
        val ukraine = RegionalFormat.forTag(AppRegion.UA.tag)
        val format = EstimateMoneyFormat(fixedFraction = true, region = us)
        assertEquals("₴ -92233720368547758.08", format.format(Long.MIN_VALUE, "UAH"))
        assertEquals("-92233720368547758,08 ₴", format.copy(region = ukraine).format(Long.MIN_VALUE, "UAH"))
        assertEquals("1.01 UAH", format.copy(useCode = true, placement = CurrencyPlacement.AFTER).format(101L, "UAH"))
        assertEquals("0.00 ₴", format.copy(placement = CurrencyPlacement.AFTER).format(0L, "UAH"))
        assertEquals("0,25", ukraine.decimal("0.25"))
        assertEquals("0.25", us.decimal("0,25"))
    }

    @Test
    fun regionalDatesAndTimesUseTheSelectedRegion() {
        val date = LocalDate(2026, 12, 4)
        val time = LocalTime(16, 5)
        assertEquals("12/4/2026", RegionalFormat.forTag(AppRegion.US.tag).date(date))
        assertEquals("4:05 PM", RegionalFormat.forTag(AppRegion.US.tag).time(time))
        assertEquals("04/12/2026", RegionalFormat.forTag(AppRegion.UK.tag).date(date))
        assertEquals("2026-12-04", RegionalFormat.forTag(AppRegion.SE.tag).date(date))
        assertEquals("16:05", RegionalFormat.forTag(AppRegion.SE.tag).time(time))
    }
}
