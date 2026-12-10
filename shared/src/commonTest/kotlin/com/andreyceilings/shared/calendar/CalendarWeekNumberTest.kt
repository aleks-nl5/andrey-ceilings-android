package com.andreyceilings.shared.calendar

import kotlinx.datetime.LocalDate
import kotlinx.datetime.DayOfWeek
import kotlin.test.Test
import kotlin.test.assertEquals

class CalendarWeekNumberTest {
    @Test fun dayPeriodContainsOnlySelectedDateAcrossMonthAndYearBoundaries() {
        for (date in listOf(LocalDate(2026, 12, 31), LocalDate(2027, 1, 1), LocalDate(2028, 2, 29))) {
            for (firstDay in DayOfWeek.entries) {
                val range = periodOf(date, CalendarDisplayMode.DAY, firstDay)
                assertEquals(date, range.from)
                assertEquals(date, range.through)
            }
        }
    }

    @Test fun dayNavigationMovesExactlyOneDate() {
        assertEquals(LocalDate(2027, 1, 1),
            nextPeriod(LocalDate(2026, 12, 31), CalendarDisplayMode.DAY, 1))
        assertEquals(LocalDate(2026, 12, 31),
            nextPeriod(LocalDate(2027, 1, 1), CalendarDisplayMode.DAY, -1))
        assertEquals(LocalDate(2028, 2, 29),
            nextPeriod(LocalDate(2028, 3, 1), CalendarDisplayMode.DAY, -1))
    }

    @Test fun addingDayPreservesWeekMonthAndListPeriods() {
        val date = LocalDate(2026, 12, 9)
        assertEquals(WorkDateRange(LocalDate(2026, 12, 7), LocalDate(2026, 12, 13)),
            periodOf(date, CalendarDisplayMode.WEEK, DayOfWeek.MONDAY))
        assertEquals(WorkDateRange(LocalDate(2026, 11, 30), LocalDate(2027, 1, 3)),
            periodOf(date, CalendarDisplayMode.MONTH, DayOfWeek.MONDAY))
        assertEquals(WorkDateRange(date, LocalDate(2027, 1, 8)),
            periodOf(date, CalendarDisplayMode.LIST, DayOfWeek.MONDAY))
    }

    @Test fun displayedRowUsesItsOwnThursdayEvenWhenOnlyTheFirstDateIsAvailable() {
        assertEquals(53, calendarRowIsoWeekNumber(LocalDate(2020, 12, 27))) // Sunday start
        assertEquals(1, calendarRowIsoWeekNumber(LocalDate(2021, 1, 1))) // Friday start, next Thursday
        assertEquals(53, calendarRowIsoWeekNumber(LocalDate(2020, 12, 28))) // Monday start
        assertEquals(1, calendarRowIsoWeekNumber(LocalDate(2024, 12, 30)))
    }

    @Test fun isoWeeksAcrossYearBoundaries() {
        assertEquals(53, isoWeekNumber(LocalDate(2020, 12, 31)))
        assertEquals(53, isoWeekNumber(LocalDate(2021, 1, 1)))
        assertEquals(1, isoWeekNumber(LocalDate(2021, 1, 4)))
        assertEquals(1, isoWeekNumber(LocalDate(2024, 12, 30)))
        assertEquals(1, isoWeekNumber(LocalDate(2025, 1, 5)))
        assertEquals(52, isoWeekNumber(LocalDate(2026, 12, 27)))
    }
}
