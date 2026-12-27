package com.lockitall.app.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

/**
 * Schedules habit reminders on the phone every 2 hours, Duolingo style,
 * from 8:00 to 22:00. No server is needed.
 */
object ReminderScheduler {

    const val CHANNEL_ID = "habit_reminders"
    private const val REQUEST_BASE = 4201

    /** Hours when a reminder can show: 8:00, 10:00, 12:00, 14:00, 16:00, 18:00, 20:00, 22:00. */
    val SLOT_HOURS = listOf(8, 10, 12, 14, 16, 18, 20, 22)

    /** Schedules every 2-hour reminder. Call [cancel] to turn reminders off. */
    fun schedule(context: Context, hhmm: String = "08:00") {
        val app = context.applicationContext
        val am = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelAlarms(am, app)
        for ((i, hour) in SLOT_HOURS.withIndex()) {
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
            }
            try {
                am.setInexactRepeating(
                    AlarmManager.RTC_WAKEUP,
                    cal.timeInMillis,
                    AlarmManager.INTERVAL_DAY,
                    pendingIntent(app, i)
                )
            } catch (_: Exception) {
            }
        }
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        val am = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelAlarms(am, app)
    }

    private fun cancelAlarms(am: AlarmManager, app: Context) {
        for (i in SLOT_HOURS.indices) {
            try {
                am.cancel(pendingIntent(app, i))
            } catch (_: Exception) {
            }
        }
    }

    private fun pendingIntent(app: Context, index: Int): PendingIntent =
        PendingIntent.getBroadcast(
            app,
            REQUEST_BASE + index,
            Intent(app, ReminderReceiver::class.java).putExtra("slot", index),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}
