package com.andreyceilings.shared.calendar

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertEquals

class CalendarIntegrationWarningsTest {
    private val unused = CalendarIntegrationHealthInput(
        syncRequested = false, busyConfigured = false, remindersRequested = false,
        restorePending = false, readGranted = false, writeGranted = false,
        destinationConfigured = false, destinationWritable = null, busyAvailable = null,
        syncFailed = false, pendingCleanup = false, remindersReady = false,
    )
    private val healthy = unused.copy(syncRequested = true, readGranted = true, writeGranted = true,
        destinationConfigured = true, destinationWritable = true, remindersRequested = true, remindersReady = true)

    @Test fun unusedOrDisabledIsNotAProblemEvenAfterRestoreOrOldFailure() {
        assertFalse(calendarIntegrationWarnings(unused).any)
        assertFalse(calendarIntegrationWarnings(unused.copy(restorePending = true, syncFailed = true)).any)
        assertFalse(calendarIntegrationWarnings(healthy.copy(syncRequested = false, syncFailed = true,
            destinationWritable = false, remindersRequested = false, remindersReady = false)).any)
    }

    @Test fun warningRoutesToOnlyAffectedFeature() {
        assertFalse(calendarIntegrationWarnings(healthy).any)
        assertEquals(CalendarIntegrationWarnings(system = true), calendarIntegrationWarnings(healthy.copy(writeGranted = false)))
        assertEquals(CalendarIntegrationWarnings(system = true), calendarIntegrationWarnings(healthy.copy(destinationWritable = false)))
        assertEquals(CalendarIntegrationWarnings(system = true), calendarIntegrationWarnings(healthy.copy(syncFailed = true)))
        assertEquals(CalendarIntegrationWarnings(reminders = true), calendarIntegrationWarnings(healthy.copy(remindersReady = false)))
        assertEquals(CalendarIntegrationWarnings(system = true), calendarIntegrationWarnings(unused.copy(busyConfigured = true)))
        assertEquals(CalendarIntegrationWarnings(system = true), calendarIntegrationWarnings(unused.copy(pendingCleanup = true, syncFailed = true)))
        assertFalse(calendarIntegrationWarnings(healthy.copy(destinationWritable = null)).any)
    }

    @Test fun configuredRestoreRequiresExplicitResumeEvenWithWorkingPermissions() {
        val paused = calendarIntegrationWarnings(healthy.copy(restorePending = true))
        assertTrue(paused.system && paused.systemRestore && paused.reminders && paused.remindersRestore)
        assertEquals(CalendarIntegrationWarnings(reminders = true, remindersRestore = true),
            calendarIntegrationWarnings(healthy.copy(restorePending = true, syncRequested = false)))
        assertFalse(calendarIntegrationWarnings(healthy).any)
    }
}
