package com.andreyceilings.shared.localization

import com.andreyceilings.shared.money.CurrencyPlacement
import com.andreyceilings.shared.money.EstimateMoneyFormat
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import com.andreyceilings.shared.measurement.drawingLengthLabel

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
    @Test
    fun eachSupportedRegionFormatsTheCalendarMonthAndEndOfDay() {
        val date = LocalDate(2026, 2, 4)
        val cases = listOf(
            Triple(AppRegion.UA, "04.02.2026", "02.2026"),
            Triple(AppRegion.UK, "04/02/2026", "02/2026"),
            Triple(AppRegion.US, "2/4/2026", "2/2026"),
            Triple(AppRegion.SE, "2026-02-04", "2026-02"),
            Triple(AppRegion.PL, "04.02.2026", "02.2026"),
            Triple(AppRegion.DE, "04.02.2026", "02.2026"),
        )
        for ((region, day, month) in cases) {
            val format = RegionalFormat.forTag(region.tag)
            assertEquals(day, format.date(date))
            assertEquals(month, format.monthYear(date))
            assertEquals(if (region == AppRegion.US) "12:00 AM⁺¹" else "24:00", format.endOfDay { "$it⁺¹" })
            assertEquals(LocalDate(2026, 2, 4), date)
        }
    }

    @Test
    fun systemMetadataAndGeometryLabelsRespectTheDisplayLocale() {
        val system = RegionalFormat.system(',', "yyyy-MM-dd", "#0.00 ¤", true, "am-local", "pm-local")
        assertEquals("2026-02", system.monthYear(LocalDate(2026, 2, 4)))
        assertEquals("12:00 am-local⁺¹", system.endOfDay { "$it⁺¹" })
        val us = RegionalFormat.forTag(AppRegion.US.tag)
        assertEquals("2/4", us.dayMonth(LocalDate(2026, 2, 4)))
        assertEquals("11:45 PM–12:00 AM · 2/5/2026",
            us.timeRange(LocalDateTime(2026, 2, 4, 23, 45), LocalDateTime(2026, 2, 5, 0, 0)))
        assertEquals("3,12345 m", drawingLengthLabel("3.12345 м", system, "m"))
        assertEquals("AB: 3.125 m", drawingLengthLabel("AB: 3,125 м", us, "m"))
        assertEquals("AB: 3,125 m", drawingLengthLabel("AB: 3.125 м", system, "m"))
        assertEquals("AA–AB: 3.125 м", drawingLengthLabel("AA–AB: 3,125 м", us, "м"))
        assertEquals("-0,00100", system.decimal("-0.00100"))
        assertEquals("−0,125", system.decimal("−0.125"))
        assertEquals("1,234.50", system.decimal("1,234.50"))
        assertEquals("1 234.50", system.decimal("1 234.50"))
        assertEquals("custom.v2,2026", system.decimal("custom.v2,2026"))
        assertNotNull(standardUnitLabel("м.п."))
        assertNull(standardUnitLabel("м.п. custom"))
        assertNull(standardUnitLabel(" м.п."))
    }
}
