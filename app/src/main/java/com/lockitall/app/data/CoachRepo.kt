package com.lockitall.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first
import com.lockitall.app.loki.LokiEvent
import com.lockitall.app.loki.LokiReactor
import com.lockitall.app.service.LokiNotificationScheduler
import java.time.LocalDate
import java.util.Calendar

/** Local storage and actions for the coach cards in the Habits tab and the widget. */
object CoachRepo {

    suspend fun claimedMissions(context: Context): Set<String> =
        runCatching { context.dataStore.data.first()[Keys.MISSIONS_CLAIMED] }.getOrNull() ?: emptySet()

    /** Daily missions open right now and the claimed keys. */
    suspend fun openMissions(context: Context, hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)):
        Pair<List<CoachEngine.Mission>, Set<String>> {
        val claimed = claimedMissions(context)
        return CoachEngine.openMissions(hour, LocalDate.now(), claimed) to claimed
    }

    /** Claims one daily mission. Pays 5 scrn points once per day. Returns true when points were added. */
    suspend fun claimMission(context: Context, id: String): Boolean {
        val day = LocalDate.now()
        val key = CoachEngine.missionKey(day, id)
        val mission = listOf(CoachEngine.MORNING, CoachEngine.EVENING).firstOrNull { it.id == id } ?: return false
        val prefs = context.dataStore.data.first()
        val claimed = prefs[Keys.MISSIONS_CLAIMED] ?: emptySet()
        if (key in claimed) return false
        val cutoff = day.minusDays(60).toString()
        val kept = claimed.filter { it.substringBefore("|") >= cutoff }.toMutableSet()
        kept.add(key)
        context.dataStore.edit { it[Keys.MISSIONS_CLAIMED] = kept }
        MinutesRepo.addTokens(mission.points, "Daily mission: ${mission.id}")
        UserData.logHabit(context, "mission_${mission.id}", mission.points)
        runCatching { LokiReactor.react(context, LokiEvent.MISSION_DONE) }
        runCatching { LokiNotificationScheduler.scheduleNext(context) }
        return true
    }

    // ---------- Shield quick mission (max 2 a day) ----------

    suspend fun quickMissionsUsedToday(context: Context): Int {
        val claimed = runCatching { context.dataStore.data.first()[Keys.QUICK_MISSIONS_CLAIMED] }.getOrNull() ?: emptySet()
        return CoachEngine.quickUsedToday(claimed, LocalDate.now())
    }

    /** Pays 5 scrn points for one shield quick mission, at most twice a day. */
    suspend fun claimQuickMission(context: Context): Boolean {
        val day = LocalDate.now()
        val prefs = context.dataStore.data.first()
        val claimed = prefs[Keys.QUICK_MISSIONS_CLAIMED] ?: emptySet()
        val key = CoachEngine.nextQuickKey(claimed, day) ?: return false
        val cutoff = day.minusDays(7).toString()
        val kept = claimed.filter { it.substringBefore("|") >= cutoff }.toMutableSet()
        kept.add(key)
        context.dataStore.edit { it[Keys.QUICK_MISSIONS_CLAIMED] = kept }
        MinutesRepo.addTokens(CoachEngine.QUICK_POINTS, "Quick mission")
        UserData.logHabit(context, "quick_mission", CoachEngine.QUICK_POINTS)
        runCatching {
            val usedAfter = CoachEngine.quickUsedToday(kept, day)
            LokiReactor.react(context, if (usedAfter >= CoachEngine.QUICK_DAILY_CAP) LokiEvent.DAILY_CAP else LokiEvent.QUICK_MISSION)
            runCatching { LokiNotificationScheduler.scheduleNext(context) }
        }
        return true
    }

    /** One free 2-minute emergency unlock per day. Returns true when it was granted. */
    suspend fun useEmergencyUnlock(context: Context): Boolean {
        val day = LocalDate.now()
        val prefs = context.dataStore.data.first()
        val last = prefs[Keys.EMERGENCY_UNLOCK_DAY] ?: ""
        if (!CoachEngine.canUseEmergencyUnlock(last, day)) return false
        context.dataStore.edit { it[Keys.EMERGENCY_UNLOCK_DAY] = day.toString() }
        MinutesRepo.setScreenMinutes(MinutesRepo.screenMinutes.value + CoachEngine.EMERGENCY_MINUTES)
        UserData.recordEvent(context, "emergency_unlock", "+${CoachEngine.EMERGENCY_MINUTES} min")
        runCatching { LokiReactor.react(context, LokiEvent.EMERGENCY_UNLOCK) }
        runCatching { LokiNotificationScheduler.scheduleNext(context) }
        return true
    }

    suspend fun weeklyCheckin(context: Context): CoachEngine.WeeklyCheckin {
        val logs = runCatching { UserData.habitLog(context) }.getOrDefault(emptyList()).map { it.date to it.points }
        return CoachEngine.weeklyCheckin(logs, LocalDate.now())
    }

    /** Buys one streak freeze with scrn points. Returns a plain message for the user. */
    suspend fun buyStreakFreeze(context: Context): String {
        val freezes = UserData.streakFreezes(context)
        val tokens = MinutesRepo.tokens.value
        if (freezes >= CoachEngine.MAX_FREEZES) {
            return "You already have the most freezes (${CoachEngine.MAX_FREEZES})."
        }
        if (!CoachEngine.canBuyFreeze(tokens, freezes)) {
            return "You need ${CoachEngine.FREEZE_COST} scrn points to buy a freeze."
        }
        MinutesRepo.addTokens(-CoachEngine.FREEZE_COST, "Streak freeze")
        context.dataStore.edit { it[Keys.STREAK_FREEZES] = freezes + 1 }
        UserData.recordEvent(context, "streak_freeze_bought", "-${CoachEngine.FREEZE_COST}")
        runCatching { LokiReactor.react(context, LokiEvent.FREEZE_BOUGHT) }
        return "Streak freeze bought for ${CoachEngine.FREEZE_COST} scrn points."
    }

    /** Most-used locked app (last 7 days) and minutes earned back from habits. Phone data only. */
    suspend fun appReport(context: Context, blocked: Set<String>): CoachEngine.AppReport {
        val usage = runCatching { UsageInsights.lockedUsage(context, blocked, 7) }.getOrDefault(emptyList())
        val earnedPoints = runCatching { UserData.habitLog(context) }.getOrDefault(emptyList()).sumOf { it.points }
        return CoachEngine.appReport(
            usage.map { Triple(it.packageName, it.label, it.minutes) },
            blocked,
            earnedPoints
        )
    }
}
