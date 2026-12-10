package com.andreyceilings.app.calendar

internal enum class ReminderSetupStep { IDLE, SAVING, NEXT, NOTIFICATIONS, EXACT, CHANNEL }

/** Only evaluated during an explicitly requested setup attempt. */
internal fun nextReminderSetupStep(notificationsGranted: Boolean, exactGranted: Boolean, postingAllowed: Boolean): ReminderSetupStep =
    when {
        !notificationsGranted -> ReminderSetupStep.NOTIFICATIONS
        !exactGranted -> ReminderSetupStep.EXACT
        !postingAllowed -> ReminderSetupStep.CHANNEL
        else -> ReminderSetupStep.IDLE
    }

internal fun reminderSetupAfterResult(step: ReminderSetupStep, granted: Boolean): ReminderSetupStep =
    when (step) {
        ReminderSetupStep.NOTIFICATIONS, ReminderSetupStep.EXACT ->
            if (granted) ReminderSetupStep.NEXT else ReminderSetupStep.IDLE
        ReminderSetupStep.CHANNEL -> ReminderSetupStep.IDLE
        else -> step
    }
