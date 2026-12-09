package com.andreyceilings.shared.calendar

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class CalendarIntegrationPolicyTest {
    private val date = LocalDate(2026, 11, 27)
    private val key = WorkOccurrenceKey("work", date)

    @Test fun displayDateGroupingPreservesOrderOvernightAndZoneProjection() {
        val first = sample(WorkTimeMode.DATE_ONLY)
        val overnight = sample(WorkTimeMode.TIMED).let {
            it.copy(key = it.key.copy(rootUuid = "overnight"), draft = it.draft.copy(
                schedule = WorkSchedule(WorkTimeMode.TIMED, TimeZone.UTC,
                    listOf(WorkDay(0, LocalTime(23, 0), LocalTime(1, 0))))))
        }
        val works = listOf(first, overnight)
        for (zone in listOf(TimeZone.UTC, TimeZone.of("Europe/Stockholm"), TimeZone.of("America/New_York"))) {
            val expected = works.flatMap { work -> work.displayDates(zone).map { it to work } }
                .groupBy({ it.first }, { it.second })
            val actual = calendarWorksByDisplayDate(works, zone)
            assertEquals(expected, actual)
            assertEquals(expected.keys.toList(), actual.keys.toList())
        }
        assertEquals(works, calendarWorksByDisplayDate(works, TimeZone.UTC)[date])
        assertEquals(listOf(overnight), calendarWorksByDisplayDate(works, TimeZone.UTC)[date.shift(1)])
        assertTrue(calendarWorksByDisplayDate(emptyList(), TimeZone.UTC).isEmpty())
    }

    @Test fun externalAvailabilityIsSuppressedInProjectCalendarAndSearchEvenWithCachedData() {
        val cached = CalendarAvailability.Available(emptySet())
        var reads = 0
        fun read(): CalendarAvailability {
            reads++
            return cached
        }
        assertEquals(CalendarAvailability.Disabled, calendarAvailabilityForView("project", true, ::read))
        assertEquals(CalendarAvailability.Disabled, calendarAvailabilityForView(null, false, ::read))
        assertEquals(CalendarAvailability.Disabled, calendarAvailabilityForView("project", false, ::read))
        assertEquals(0, reads)
        assertEquals(cached, calendarAvailabilityForView(null, true, ::read))
        assertEquals(1, reads)
        // The same render gate suppresses a previously retained result, including Unknown.
        assertEquals(CalendarAvailability.Disabled,
            calendarAvailabilityForView(null, false) { CalendarAvailability.Unknown })
        assertEquals(CalendarAvailability.Unknown,
            calendarAvailabilityForView(null, true) { CalendarAvailability.Unknown })
    }

    @Test fun followingChangesKeepIndependentOccurrenceAndFieldOverrides() {
        val custom = ReminderRule(ReminderDay.FIRST, 0, 30)
        val first = CalendarWorkIntegration(ReminderMode.ADD, setOf(custom), CalendarSyncMode.ON)
        val later = key.copy(originalDate = date.shift(1))
        val latest = later.copy(originalDate = date.shift(2))
        val snapshot = CalendarIntegrationSnapshot(CalendarIntegrationSettings(), emptyMap(),
            mapOf(later to CalendarWorkIntegration(ReminderMode.OFF)),
            mapOf(key to first, latest to CalendarWorkIntegration(syncMode = CalendarSyncMode.OFF)))
        val work = sample(WorkTimeMode.DATE_ONLY)
        assertTrue(custom in snapshot.rules(work))
        assertTrue(snapshot.managed(work.copy(key = later)))
        assertTrue(snapshot.rules(work.copy(key = later)).isEmpty())
        assertTrue(custom in snapshot.rules(work.copy(key = latest)))
        assertFalse(snapshot.managed(work.copy(key = latest)))
    }

    @Test fun startChangePreservesDefaultAndManuallyAdjustedDuration() {
        assertEquals("13:00", shiftedWorkEnd("09:00", "10:00", "12:00", 60))
        assertEquals("15:30", shiftedWorkEnd("12:00", "13:30", "14:00", 60))
        assertEquals("10:10", shiftedWorkEnd("", "", "09:10", 60))
        assertEquals("00:30", shiftedWorkEnd("09:00", "10:00", "23:30", 60))
        assertEquals("00:00", shiftedWorkEnd("09:00", "10:00", "23:00", 60))
        assertEquals("02:00", shiftedWorkEnd("23:00", "01:00", "00:00", 60))
    }

    @Test fun overnightWorkExportsActualNextDayAndKeepsMidnightExclusive() {
        val schedule = WorkSchedule(WorkTimeMode.TIMED, TimeZone.UTC,
            listOf(WorkDay(0, LocalTime(23, 0), LocalTime(1, 0))))
        val work = sample(WorkTimeMode.TIMED).let { it.copy(draft = it.draft.copy(schedule = schedule)) }
        val interval = calendarExportParts(work).single().interval
        assertEquals(Instant.parse("2026-11-27T23:00:00Z"), interval.start)
        assertEquals(Instant.parse("2026-11-28T01:00:00Z"), interval.endExclusive)
        assertEquals(setOf(date, date.shift(1)), work.displayDates(TimeZone.UTC))
        val exactMidnight = work.copy(draft = work.draft.copy(schedule = schedule.copy(
            days = listOf(WorkDay(0, LocalTime(23, 0), LocalTime(0, 0))))))
        assertEquals(setOf(date), exactMidnight.displayDates(TimeZone.UTC))
        assertEquals(Instant.parse("2026-11-28T00:00:00Z"), calendarExportParts(exactMidnight).single().interval.endExclusive)
        assertTrue(calendarReminders(work, setOf(ReminderRule(ReminderDay.FIRST, 0, 60)))
            .any { it.trigger == Instant.parse("2026-11-27T22:00:00Z") })
        kotlin.test.assertFailsWith<IllegalArgumentException> { WorkDay(0, LocalTime(0, 0), LocalTime(0, 0)) }
    }

    @Test fun editorAndSchedulerShareInheritedAddedRemovedAndDisabledRules() {
        val defaults = setOf(ReminderRule(ReminderDay.FIRST, 1, 0), ReminderRule(ReminderDay.FIRST, 0, 60))
        val extra = ReminderRule(ReminderDay.FIRST, 0, 15)
        assertEquals(defaults, effectiveReminderRules(defaults, CalendarWorkIntegration()))
        assertEquals(defaults + extra, effectiveReminderRules(defaults, CalendarWorkIntegration(ReminderMode.ADD, setOf(extra))))
        val remaining = defaults.filterTo(mutableSetOf()) { it.leadDays == 0 }
        assertEquals(remaining, effectiveReminderRules(defaults, CalendarWorkIntegration(ReminderMode.REPLACE, remaining)))
        assertTrue(effectiveReminderRules(defaults, CalendarWorkIntegration(ReminderMode.OFF)).isEmpty())
    }

    @Test fun timedDaysHaveSeparateIntervalsAndRemindersAcrossDst() {
        val date = LocalDate(2026, 3, 29)
        val work = sample(WorkTimeMode.TIMED, date)
        val alerts = calendarReminders(work, standardReminderRules)
        assertEquals(setOf(
            Instant.parse("2026-03-28T01:30:00Z"),
            Instant.parse("2026-03-29T00:30:00Z"),
            Instant.parse("2026-03-30T23:30:00Z"),
            Instant.parse("2026-03-29T01:30:00Z"),
            Instant.parse("2026-03-31T00:30:00Z"),
        ), alerts.map { it.trigger }.toSet())
        assertEquals(listOf(0, 2), calendarExportParts(work).map { it.dayOffset })
    }

    @Test fun dateOnlyExportsUtcSpanAsFreeAndNotifiesAtLocalTimes() {
        val work = sample(WorkTimeMode.DATE_ONLY)
        val part = calendarExportParts(work).single()
        assertTrue(part.allDay && part.free)
        assertEquals(Instant.parse("2026-11-27T00:00:00Z"), part.interval.start)
        assertEquals(Instant.parse("2026-11-30T00:00:00Z"), part.interval.endExclusive)
        assertTrue(Instant.parse("2026-11-26T17:00:00Z") in
            calendarReminders(work, standardReminderRules).map { it.trigger })
        assertTrue(calendarReminders(work.copy(draft = work.draft.copy(status = WorkStatus.COMPLETED)),
            standardReminderRules).isEmpty())
    }

    private fun sample(mode: WorkTimeMode, day: LocalDate = date): CalendarWork {
        val days = listOf(0, 2).map {
            if (mode == WorkTimeMode.TIMED) WorkDay(it, LocalTime(2, 30), LocalTime(4, 30)) else WorkDay(it)
        }
        return CalendarWork(key.copy(originalDate = day), 1,
            CalendarWorkDraft(day, WorkSchedule(mode, TimeZone.of("Europe/Berlin"), days), "", "MEASURE"),
            null, WorkContact())
    }
}
