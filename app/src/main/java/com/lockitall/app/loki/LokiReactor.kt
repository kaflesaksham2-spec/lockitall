package com.lockitall.app.loki

import android.content.Context
import com.lockitall.app.data.Keys
import com.lockitall.app.data.MinutesRepo
import com.lockitall.app.data.UserData
import androidx.datastore.preferences.core.edit
import com.lockitall.app.data.dataStore
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.Calendar

/**
 * Turns real app events into Loki reactions. It reads only local phone data and
 * never sends anything to a server.
 */
object LokiReactor {

    private const val PREF_LAST_POINTS_MILESTONE = "loki_last_points_milestone"
    private const val PREF_LAST_STREAK_MILESTONE = "loki_last_streak_milestone"

    /** Reacts to an event and returns the moment Loki should show. */
    suspend fun react(context: Context, event: LokiEvent): LokiMoment {
        val prefs = runCatching { context.dataStore.data.first() }.getOrNull()
        val doneDays = prefs?.get(Keys.DONE_DAYS) ?: emptySet()
        val (streak, _) = UserData.streak(doneDays)
        val identity = LokiRepo.identity(context, autoRotate = true)
        val facts = LokiFacts(
            lokiName = identity.name,
            userName = (prefs?.get(Keys.NAME) ?: "").trim().take(24),
            streak = streak,
            points = MinutesRepo.tokens.value,
            doneToday = doneDays.contains(LocalDate.now().toString()),
            hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        )
        val moment = LokiBrain.reaction(event, facts)
        LokiRepo.recordReaction(context, moment.expressionId)
        LokiReactions.show(moment)
        return moment
    }

    /** Reacts to a points milestone only when a new milestone is crossed. */
    suspend fun maybePointsMilestone(context: Context): LokiMoment? {
        val points = MinutesRepo.tokens.value
        val last = lastPointsMilestone(context)
        val hit = LokiBrain.pointsMilestone(points, last) ?: return null
        savePointsMilestone(context, hit)
        return react(context, LokiEvent.POINTS_MILESTONE)
    }

    /** Reacts to a streak milestone only when a new streak milestone is reached. */
    suspend fun maybeStreakMilestone(context: Context): LokiMoment? {
        val prefs = runCatching { context.dataStore.data.first() }.getOrNull()
        val doneDays = prefs?.get(Keys.DONE_DAYS) ?: emptySet()
        val (streak, _) = UserData.streak(doneDays)
        val last = lastStreakMilestone(context)
        val hit = LokiBrain.streakMilestone(streak, last) ?: return null
        saveStreakMilestone(context, hit)
        return react(context, LokiEvent.STREAK_PROUD)
    }

    /** Welcomes the user back after a long break, once per open. */
    suspend fun maybeWelcomeBack(context: Context): LokiMoment? {
        val lastSeen = LokiRepo.lastSeenAt(context)
        val now = System.currentTimeMillis()
        val away = LokiIdentityRules.longBreak(lastSeen, now)
        // Always remember the last open, so a normal daily open does not look like a break.
        LokiRepo.noteSeen(context, now)
        if (!away) return null
        return react(context, LokiEvent.RETURN_AFTER_BREAK)
    }

    private suspend fun lastPointsMilestone(context: Context): Int =
        runCatching { context.dataStore.data.first()[Keys.LOKI_LAST_POINTS_MILESTONE] }.getOrNull() ?: 0

    private suspend fun savePointsMilestone(context: Context, value: Int) {
        runCatching { context.dataStore.edit { p -> p[Keys.LOKI_LAST_POINTS_MILESTONE] = value } }
    }

    private suspend fun lastStreakMilestone(context: Context): Int =
        runCatching { context.dataStore.data.first()[Keys.LOKI_LAST_STREAK_MILESTONE] }.getOrNull() ?: 0

    private suspend fun saveStreakMilestone(context: Context, value: Int) {
        runCatching { context.dataStore.edit { p -> p[Keys.LOKI_LAST_STREAK_MILESTONE] = value } }
    }
}
