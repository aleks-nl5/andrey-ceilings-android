package com.andreyceilings.app

import android.app.NotificationManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.andreyceilings.app.calendar.CALENDAR_REMINDER_CHANNEL
import com.andreyceilings.app.calendar.CalendarReminderRuntime
import com.andreyceilings.app.calendar.ensureCalendarReminderChannel
import com.andreyceilings.shared.localization.appLanguageContext
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CalendarReminderChannelTest {
    @Test fun reminderBuilderUsesTightlyFramedTransparentBrandIcon() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val notification = CalendarReminderRuntime.builder(context, "Test", "Test").build()
        assertEquals(R.drawable.ic_libellaro_notification, notification.smallIcon.resId)
        assertEquals(context.getColor(R.color.libellaro_notification_accent), notification.color)
        assertNull(notification.getLargeIcon())
        val drawable = checkNotNull(context.getDrawable(R.drawable.ic_libellaro_notification))
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        try {
            drawable.setBounds(0, 0, 64, 64)
            drawable.draw(Canvas(bitmap))
            for (x in listOf(0, 63)) for (y in listOf(0, 63)) {
                assertEquals(0, android.graphics.Color.alpha(bitmap.getPixel(x, y)))
            }
            val ink = (0 until 64).flatMap { x ->
                (0 until 64).mapNotNull { y ->
                    (x to y).takeIf { android.graphics.Color.alpha(bitmap.getPixel(x, y)) > 127 }
                }
            }
            assertTrue(ink.isNotEmpty())
            assertTrue(ink.maxOf { it.first } - ink.minOf { it.first } >= 54)
            assertTrue(ink.maxOf { it.second } - ink.minOf { it.second } >= 50)
        } finally {
            bitmap.recycle()
        }
    }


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
