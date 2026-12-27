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
import com.lockitall.app.data.Keys
import com.lockitall.app.data.dataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Shows a habit reminder notification every 2 hours while reminders are on. */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (AuthRepo.currentUser() == null) return@launch
                val prefs = runCatching { app.dataStore.data.first() }.getOrNull() ?: return@launch
                val time = prefs[Keys.REMINDER_TIME] ?: ""
                if (time.isEmpty()) return@launch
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
                        putExtra(ShieldService.EXTRA_TAB, ShieldService.TAB_TASKS)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val name = (prefs[Keys.NAME] ?: "").trim()
                val slot = intent.getIntExtra("slot", -1)
                val line = LINES[if (slot >= 0) slot % LINES.size else (System.currentTimeMillis() / 7_200_000L % LINES.size).toInt()]
                val title = if (name.isEmpty()) line.first else "$name, ${line.first.replaceFirstChar { it.lowercase() }}"
                val notification = NotificationCompat.Builder(app, ReminderScheduler.CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(title)
                    .setContentText(line.second)
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .build()
                nm.notify(NOTIF_ID, notification)
            } catch (_: Exception) {
            } finally {
                pending.finish()
            }
        }
    }

    private fun ensureChannel(nm: NotificationManager) {
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(ReminderScheduler.CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                ReminderScheduler.CHANNEL_ID,
                "Habit reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            channel.description = "Reminders every 2 hours to do your habits."
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        const val NOTIF_ID = 1002
        // Short reminder lines, in the spirit of Duolingo's nudges.
        private val LINES = listOf(
            "Time for your habits" to "Do one habit now to keep your streak going.",
            "Quick check-in" to "One small habit now earns scrn points for later.",
            "Your streak needs you" to "Do one habit now. It takes a minute.",
            "Ready for one habit?" to "Pick any habit and finish it. Then get back to your day.",
            "Small step, big win" to "Finish one habit now and keep your streak alive.",
            "Don't lose your streak" to "A short habit now keeps the streak going.",
            "Habit time" to "You have a habit waiting. Tap to open the list.",
            "One habit, that's all" to "Do one habit now. You will feel good after."
        )
    }
}
