package com.andreyceilings.app

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.andreyceilings.app.calendar.CALENDAR_REMINDER_CHANNEL
import com.andreyceilings.app.calendar.ensureCalendarReminderChannel
import com.andreyceilings.shared.localization.appLanguageContext
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CalendarReminderChannelTest {
    @Test fun channelCanBeProvisionedBeforeDeliveryAndRepeatedWithoutResettingItsSettings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = context.getSystemService(NotificationManager::class.java)
        // Do not delete the channel or alter any user's system settings.
        val before = manager.getNotificationChannel(CALENDAR_REMINDER_CHANNEL)
        ensureCalendarReminderChannel(context)
        val channel = checkNotNull(manager.getNotificationChannel(CALENDAR_REMINDER_CHANNEL))
        assertEquals(CALENDAR_REMINDER_CHANNEL, channel.id)
        assertEquals(context.appLanguageContext().getString(R.string.p7b_notification_channel),
            channel.name.toString())
        assertEquals(before?.importance ?: NotificationManager.IMPORTANCE_DEFAULT, channel.importance)
        if (before == null) assertTrue(channel.shouldVibrate())
        val importance = channel.importance
        val vibration = channel.shouldVibrate()
        val sound = channel.sound
        repeat(2) { ensureCalendarReminderChannel(context) }
        val after = checkNotNull(manager.getNotificationChannel(CALENDAR_REMINDER_CHANNEL))
        assertEquals(importance, after.importance)
        assertEquals(vibration, after.shouldVibrate())
        assertEquals(sound, after.sound)
    }
}
