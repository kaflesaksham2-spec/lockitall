package com.lockitall.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.lockitall.app.MainActivity
import com.lockitall.app.R
import com.lockitall.app.data.AuthRepo
import com.lockitall.app.data.CoachEngine
import com.lockitall.app.data.HabitRepo
import com.lockitall.app.data.Keys
import com.lockitall.app.data.MinutesRepo
import com.lockitall.app.data.UserData
import com.lockitall.app.data.dataStore
import com.lockitall.app.service.ShieldService
import com.lockitall.app.util.Mascot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Calendar

/** Home screen widget: points, streak and today's focus, with Loki the Lock. */
class LockWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val views = buildViews(app)
                appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun updateAll(context: Context) {
            val app = context.applicationContext
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching {
                    val mgr = AppWidgetManager.getInstance(app) ?: return@runCatching
                    val ids = mgr.getAppWidgetIds(ComponentName(app, LockWidget::class.java))
                    if (ids.isEmpty()) return@runCatching
                    val views = buildViews(app)
                    ids.forEach { id -> mgr.updateAppWidget(id, views) }
                }
            }
        }

        private suspend fun buildViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.lock_widget)
            val signedIn = AuthRepo.currentUser() != null
            val prefs = runCatching { context.dataStore.data.first() }.getOrNull()
            val tokens = MinutesRepo.tokens.value
            val done = runCatching { UserData.doneDays(context) }.getOrDefault(emptySet())
            val freezes = prefs?.get(Keys.STREAK_FREEZES) ?: 0
            val streak = UserData.streak(done, freezes).first
            val name = (prefs?.get(Keys.NAME) ?: "").trim()
            val doneToday = done.contains(LocalDate.now().toString())
            val ignored = prefs?.get(Keys.REMINDER_IGNORED) ?: 0
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val mood = Mascot.mood(doneToday, streak, freezes, ignored, hour, signedIn)
            val month = UserData.monthKey()
            val picked = runCatching { UserData.chosenFor(context, month) }.getOrDefault(emptyList())
            val all = HabitRepo.all()
            val focusId = picked.firstOrNull { id ->
                all.any { it.id == id } && HabitRepo.paidToday(context, id) == 0
            } ?: picked.firstOrNull()
            val focus = all.firstOrNull { it.id == focusId }?.title

            val title = when {
                !signedIn -> "LOCKITALL"
                name.isNotBlank() -> "HEY ${name.uppercase()} · $streak DAY STREAK"
                else -> "LOCKITALL · $streak DAY STREAK"
            }
            views.setTextViewText(R.id.widgetTitle, title)
            views.setImageViewResource(R.id.widgetMascot, mood.res)
            views.setTextViewText(R.id.widgetMood, Mascot.widgetLine(mood, signedIn))
            views.setTextViewText(R.id.widgetPoints, "$tokens scrn points")
            val claimed = prefs?.get(Keys.MISSIONS_CLAIMED) ?: emptySet()
            val mission = CoachEngine.nextMission(hour, LocalDate.now(), claimed)
            views.setTextViewText(
                R.id.widgetFocus,
                when {
                    !signedIn -> "Sign in to start"
                    mission != null -> "Next mission: ${mission.title} (+${mission.points})"
                    focus == null -> "Pick your habits for this month"
                    else -> "Today's focus: $focus"
                }
            )

            val open = PendingIntent.getActivity(
                context,
                7101,
                Intent(context, MainActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                    )
                    putExtra(ShieldService.EXTRA_TAB, ShieldService.TAB_TASKS_FOCUS)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widgetFocus, open)
            views.setOnClickPendingIntent(R.id.widgetMascot, open)
            views.setOnClickPendingIntent(R.id.widgetPoints, open)
            return views
        }
    }
}
