package com.lockitall.app.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

/**
 * Schedules phone-only reminders. Reminders are always on while signed in:
 * - Every 2 hours from 8:00 to 22:00.
 * - Two Duolingo-style streak recovery nudges: morning (9:00) and evening (19:00).
 * No server is needed.
 */
object ReminderScheduler {

    const val CHANNEL_ID = "habit_reminders"
    private const val REQUEST_BASE = 4201
    private const val RECOVERY_BASE = 4401
    const val EXTRA_RECOVERY = "recovery"

    /** Hours when a reminder can show: 8:00, 10:00, 12:00, 14:00, 16:00, 18:00, 20:00, 22:00. */
    val SLOT_HOURS = listOf(8, 10, 12, 14, 16, 18, 20, 22)
    val RECOVERY_HOURS = listOf(9, 19)

    /** Schedules every reminder. Call [cancel] when the user signs out. */
    fun schedule(context: Context, hhmm: String = "08:00") {
        val app = context.applicationContext
        val am = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelAlarms(am, app)
        for ((i, hour) in SLOT_HOURS.withIndex()) {
            scheduleDaily(am, app, REQUEST_BASE + i, hour, 0, reminderPending(app, i))
        }
        for ((i, hour) in RECOVERY_HOURS.withIndex()) {
            scheduleDaily(am, app, RECOVERY_BASE + i, hour, 0, recoveryPending(app, i))
        }
    }

    private fun scheduleDaily(am: AlarmManager, app: Context, requestCode: Int, hour: Int, minute: Int, pi: PendingIntent) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        try {
            am.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                cal.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pi
            )
        } catch (_: Exception) {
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
                am.cancel(reminderPending(app, i))
            } catch (_: Exception) {
            }
        }
        for (i in RECOVERY_HOURS.indices) {
            try {
                am.cancel(recoveryPending(app, i))
            } catch (_: Exception) {
            }
        }
    }

    private fun reminderPending(app: Context, index: Int): PendingIntent =
        PendingIntent.getBroadcast(
            app,
            REQUEST_BASE + index,
            Intent(app, ReminderReceiver::class.java).putExtra("slot", index),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun recoveryPending(app: Context, index: Int): PendingIntent =
        PendingIntent.getBroadcast(
            app,
            RECOVERY_BASE + index,
            Intent(app, ReminderReceiver::class.java)
                .putExtra(EXTRA_RECOVERY, true)
                .putExtra("slot", index),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}
