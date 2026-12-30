package com.lockitall.app.service

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.lockitall.app.MainActivity
import com.lockitall.app.R
import com.lockitall.app.data.Keys
import com.lockitall.app.data.UserData
import androidx.datastore.preferences.core.edit
import com.lockitall.app.data.dataStore
import com.lockitall.app.loki.LokiCategory
import com.lockitall.app.loki.LokiNotificationPrefs
import com.lockitall.app.loki.LokiNotificationRules
import com.lockitall.app.loki.LokiNotificationState
import com.lockitall.app.loki.LokiRepo
import com.lockitall.app.service.ShieldService
import com.lockitall.app.loki.LokiTrigger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Schedules Loki's notifications as single future alarms. There is no
 * repeating 2-hour alarm and no background polling: each delivery schedules
 * the next one after it runs.
 */
object LokiNotificationScheduler {

    const val CHANNEL_ID = "loki_notifications"
    private const val REQUEST_CODE = 7301
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(CHANNEL_ID, "Loki check-ins", NotificationManager.IMPORTANCE_DEFAULT)
        channel.description = "Smart check-ins from Loki. Quiet hours and daily limits apply."
        nm.createNotificationChannel(channel)
    }

    fun readPrefs(prefs: androidx.datastore.preferences.core.Preferences): LokiNotificationPrefs =
        LokiNotificationPrefs(
            master = prefs[Keys.LOKI_NOTIF_MASTER] ?: true,
            habit = prefs[Keys.LOKI_NOTIF_HABIT] ?: true,
            study = prefs[Keys.LOKI_NOTIF_STUDY] ?: true,
            mission = prefs[Keys.LOKI_NOTIF_MISSION] ?: true,
            reward = prefs[Keys.LOKI_NOTIF_REWARD] ?: true,
            motivation = prefs[Keys.LOKI_NOTIF_MOTIVATION] ?: true,
            quietStart = prefs[Keys.LOKI_QUIET_START]?.takeIf { it.isNotBlank() } ?: "22:00",
            quietEnd = prefs[Keys.LOKI_QUIET_END]?.takeIf { it.isNotBlank() } ?: "07:00",
            dailyLimit = prefs[Keys.LOKI_NOTIF_DAILY_LIMIT] ?: LokiNotificationRules.DEFAULT_DAILY_LIMIT,
            cooldownMinutes = prefs[Keys.LOKI_NOTIF_COOLDOWN_MIN] ?: LokiNotificationRules.DEFAULT_COOLDOWN_MINUTES,
            studyTime = prefs[Keys.LOKI_STUDY_TIME]?.takeIf { it.isNotBlank() } ?: "16:00",
            habitTime = "19:00"
        )

    fun readState(prefs: androidx.datastore.preferences.core.Preferences): LokiNotificationState =
        LokiNotificationState(
            dayKey = prefs[Keys.LOKI_NOTIF_DAY_KEY] ?: "",
            sentToday = prefs[Keys.LOKI_NOTIF_SENT_TODAY] ?: 0,
            lastSentAt = prefs[Keys.LOKI_NOTIF_LAST_SENT_AT] ?: 0L,
            recentKeys = prefs[Keys.LOKI_NOTIF_RECENT_KEYS] ?: emptySet(),
            unanswered = prefs[Keys.LOKI_NOTIF_UNANSWERED] ?: 0,
            lastRewardStreak = prefs[Keys.LOKI_LAST_REWARD_STREAK] ?: 0
        )

    fun writeState(p: androidx.datastore.preferences.core.MutablePreferences, state: LokiNotificationState) {
        p[Keys.LOKI_NOTIF_DAY_KEY] = state.dayKey
        p[Keys.LOKI_NOTIF_SENT_TODAY] = state.sentToday
        p[Keys.LOKI_NOTIF_LAST_SENT_AT] = state.lastSentAt
        p[Keys.LOKI_NOTIF_RECENT_KEYS] = state.recentKeys
        p[Keys.LOKI_NOTIF_UNANSWERED] = state.unanswered
        p[Keys.LOKI_LAST_REWARD_STREAK] = state.lastRewardStreak
    }

    private suspend fun contextState(context: Context, now: Long): Triple<LokiNotificationPrefs, LokiNotificationState, Triple<Boolean, Boolean, Boolean>> {
        val prefs = runCatching { context.dataStore.data.first() }.getOrNull()
        val p = readPrefs(prefs ?: androidx.datastore.preferences.core.emptyPreferences())
        val s = readState(prefs ?: androidx.datastore.preferences.core.emptyPreferences())
        val doneDays = prefs?.get(Keys.DONE_DAYS) ?: emptySet()
        val doneToday = doneDays.contains(LocalDate.now().toString())
        val claimed = prefs?.get(Keys.MISSIONS_CLAIMED) ?: emptySet()
        val today = LocalDate.now().toString()
        val morningClaimed = claimed.contains("$today|morning")
        val eveningClaimed = claimed.contains("$today|evening")
        val lastSeen = prefs?.get(Keys.LOKI_LAST_SEEN_AT) ?: 0L
        val inactiveDays = if (lastSeen > 0L) ((now - lastSeen) / 86_400_000L).toInt().coerceAtLeast(0) else 0
        return Triple(p, s, Triple(doneToday, morningClaimed || eveningClaimed, inactiveDays >= 3))
    }

    suspend fun scheduleNext(context: Context) {
        val app = context.applicationContext
        val now = System.currentTimeMillis()
        val (prefs, state, flags) = contextState(app, now)
        val (doneToday, allMissionsClaimed, inactive) = flags
        val claimed = runCatching { app.dataStore.data.first()[Keys.MISSIONS_CLAIMED] }.getOrNull() ?: emptySet()
        val today = LocalDate.now().toString()
        val morningClaimed = claimed.contains("$today|morning")
        val eveningClaimed = claimed.contains("$today|evening")
        val trigger = LokiNotificationRules.nextTrigger(
            now = now,
            prefs = prefs,
            state = state,
            doneToday = doneToday,
            morningMissionClaimed = morningClaimed,
            eveningMissionClaimed = eveningClaimed,
            inactiveDays = if (inactive) 3 else 0
        )
        cancel(app)
        if (trigger == null) return
        scheduleAlarm(app, trigger)
    }

    private fun scheduleAlarm(context: Context, trigger: LokiTrigger) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, LokiNotificationReceiver::class.java).apply {
            putExtra("category", trigger.category.name)
            putExtra("key", trigger.key)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.atMillis, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.atMillis, pi)
            }
        } catch (_: Exception) {
            try { am.set(AlarmManager.RTC_WAKEUP, trigger.atMillis, pi) } catch (_: Exception) { }
        }
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        val am = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(
            app,
            REQUEST_CODE,
            Intent(app, LokiNotificationReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try { am.cancel(pi) } catch (_: Exception) { }
        pi.cancel()
    }

    suspend fun notifyNow(
        context: Context,
        category: LokiCategory,
        key: String,
        title: String? = null,
        body: String? = null,
        bypassCooldown: Boolean = false
    ) {
        val app = context.applicationContext
        ensureChannel(app)
        val now = System.currentTimeMillis()
        val prefsRaw = runCatching { app.dataStore.data.first() }.getOrNull()
        val prefs = readPrefs(prefsRaw ?: androidx.datastore.preferences.core.emptyPreferences())
        val state = readState(prefsRaw ?: androidx.datastore.preferences.core.emptyPreferences())
        if (!LokiNotificationRules.canSend(category, now, prefs, state, key, bypassCooldown)) {
            scheduleNext(app)
            return
        }
        val resolvedTitle: String
        val resolvedBody: String
        if (title != null && body != null) {
            resolvedTitle = title
            resolvedBody = body
        } else {
            val msg = LokiNotificationRules.messageFor(category, kotlin.random.Random.nextInt())
            resolvedTitle = msg.first
            resolvedBody = msg.second
        }
        val identityName = runCatching { LokiRepo.identity(app, autoRotate = false).name }.getOrDefault("Loki")
        val finalTitle = resolvedTitle.replace("Loki", identityName)
        val finalBody = resolvedBody.replace("Loki", identityName)

        val nm = NotificationManagerCompat.from(app)
        if (!nm.areNotificationsEnabled()) {
            scheduleNext(app)
            return
        }
        val openIntent = Intent(app, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(ShieldService.EXTRA_TAB, ShieldService.TAB_TASKS_FOCUS)
        }
        val pi = PendingIntent.getActivity(app, 2000 + category.ordinal, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(finalTitle)
            .setContentText(finalBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(finalBody))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setColor(0xFFFFB31A.toInt())
        try {
            nm.notify(2100 + category.ordinal, builder.build())
        } catch (_: SecurityException) {
            scheduleNext(app)
            return
        }

        val newState = LokiNotificationRules.markSent(state, now, key)
        runCatching {
            app.dataStore.edit { p -> writeState(p, newState) }
        }
        scheduleNext(app)
    }

    fun notificationId(category: LokiCategory): Int = 2100 + category.ordinal
}
