package com.lockitall.app.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.lockitall.app.MainActivity
import com.lockitall.app.R
import com.lockitall.app.data.AuthRepo
import com.lockitall.app.util.Mascot
import com.lockitall.app.widget.LockWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Shows Loki's habit reminders and streak recovery nudges.
 * The wording and Loki's face come from ReminderBrain (local only).
 * A tap always deep-links to today's focus card.
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (AuthRepo.currentUser() == null) return@launch
                if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) return@launch
                val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return@launch
                ensureChannel(nm)
                val open = PendingIntent.getActivity(
                    app,
                    4202,
                    Intent(app, MainActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        )
                        putExtra(ShieldService.EXTRA_TAB, ShieldService.TAB_TASKS_FOCUS)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val recovery = intent.getBooleanExtra(ReminderScheduler.EXTRA_RECOVERY, false)
                val slot = intent.getIntExtra("slot", -1)
                val copy = runCatching { ReminderBrain.next(app, recovery, slot) }
                    .getOrElse { ReminderBrain.FALLBACK }
                ReminderBrain.recordShown(app, copy)
                val builder = NotificationCompat.Builder(app, ReminderScheduler.CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(copy.title)
                    .setContentText(copy.body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(copy.body))
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setColor(0xFFFFB31A.toInt())
                Mascot.bitmap(app, copy.mood)?.let { builder.setLargeIcon(it) }
                nm.notify(if (recovery) RECOVERY_NOTIF_ID else NOTIF_ID, builder.build())
                LockWidget.updateAll(app)
            } catch (_: Exception) {
            } finally {
                pending.finish()
            }
        }
    }

    private fun ensureChannel(nm: NotificationManager) {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                ReminderScheduler.CHANNEL_ID,
                "Habit reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            channel.description = "Loki's reminders every 2 hours and streak recovery nudges. Tap to open today's focus."
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        const val NOTIF_ID = 1002
        const val RECOVERY_NOTIF_ID = 1003
    }
}
