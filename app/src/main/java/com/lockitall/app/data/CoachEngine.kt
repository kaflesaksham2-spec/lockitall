package com.lockitall.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * Pure rules for the coach cards: unlock bundles, daily missions, weekly check-in,
 * streak freeze price, and the app time report. No Android imports, so JVM tests run fast.
 */
object CoachEngine {

    const val POINTS_PER_MINUTE = 10
    const val BUNDLE_MINUTES = 5
    const val BUNDLE_COST = 45
    const val FREEZE_COST = 50
    const val MAX_FREEZES = 2
    const val MISSION_POINTS = 5
    const val GROUP_GOAL_DAYS = 10
    const val QUICK_DAILY_CAP = 2
    const val QUICK_POINTS = 5
    const val EMERGENCY_MINUTES = 2

    /** Cost in scrn points for [minutes]. The 5-minute bundle costs 45 instead of 50. */
    fun bundleCost(minutes: Int): Int =
        if (minutes == BUNDLE_MINUTES) BUNDLE_COST else minutes * POINTS_PER_MINUTE

    // ---------- Daily missions (morning 08:00, evening 20:00) ----------

    data class Mission(
        val id: String,
        val title: String,
        val detail: String,
        val points: Int
    )

    val MORNING = Mission(
        id = "morning",
        title = "Drink a glass of water and stretch",
        detail = "One easy win before the day starts.",
        points = MISSION_POINTS
    )

    val EVENING = Mission(
        id = "evening",
        title = "Put one thing back in its place",
        detail = "One easy win to close the day.",
        points = MISSION_POINTS
    )

    fun missionKey(day: LocalDate, id: String): String = "$day|$id"

    /** Missions open at this hour (morning from 08:00, evening from 20:00) that are not claimed today. */
    fun openMissions(hour: Int, day: LocalDate, claimed: Set<String>): List<Mission> {
        val out = ArrayList<Mission>()
        if (hour >= 8 && missionKey(day, MORNING.id) !in claimed) out.add(MORNING)
        if (hour >= 20 && missionKey(day, EVENING.id) !in claimed) out.add(EVENING)
        return out
    }

    /** The mission to show on the widget, or null when both are claimed (or it is before 08:00). */
    fun nextMission(hour: Int, day: LocalDate, claimed: Set<String>): Mission? =
        openMissions(hour, day, claimed).firstOrNull()

    // ---------- Weekly check-in (real data only) ----------

    data class WeeklyCheckin(
        val points: Int,
        val activeDays: Int,
        val bestDay: String,
        val bestDayPoints: Int
    ) {
        val hasData: Boolean get() = activeDays > 0
    }

    /** Builds the weekly check-in from habit log entries (date yyyy-MM-dd to points), Monday to today. */
    fun weeklyCheckin(logs: List<Pair<String, Int>>, today: LocalDate): WeeklyCheckin {
        val from = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()
        val to = today.toString()
        val week = logs.filter { it.first.length == 10 && it.first >= from && it.first <= to }
        val byDay = week.groupBy({ it.first }, { it.second }).mapValues { entry -> entry.value.sum() }
        val best = byDay.maxByOrNull { it.value }
        val bestName = best?.key?.let { day ->
            runCatching { LocalDate.parse(day).dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US) }.getOrNull()
        } ?: ""
        return WeeklyCheckin(
            points = week.sumOf { it.second },
            activeDays = byDay.size,
            bestDay = bestName,
            bestDayPoints = best?.value ?: 0
        )
    }

    // ---------- Streak freeze ----------

    fun canBuyFreeze(tokens: Int, freezes: Int): Boolean =
        tokens >= FREEZE_COST && freezes < MAX_FREEZES

    // ---------- Shield quick mission (max 2 a day) ----------

    /** Keys look like "2026-12-29|1" and "2026-12-29|2". */
    fun quickUsedToday(claimed: Set<String>, day: LocalDate): Int =
        claimed.count { it.startsWith("$day|") }

    /** Next quick-mission key for today, or null when the daily cap is reached. */
    fun nextQuickKey(claimed: Set<String>, day: LocalDate): String? {
        val used = quickUsedToday(claimed, day)
        return if (used >= QUICK_DAILY_CAP) null else "$day|${used + 1}"
    }

    // ---------- Emergency unlock (2 minutes, once a day) ----------

    fun canUseEmergencyUnlock(lastDay: String, today: LocalDate): Boolean = lastDay != today.toString()

    // ---------- Two-phone sync guard ----------

    /**
     * True when this phone changed its balances since the last successful sync.
     * In that case sign-in keeps the phone's balance and pushes it, so offline spending is not lost.
     */
    fun localBalanceChanged(tokens: Int, syncedTokens: Int?, screenMinutes: Int, syncedScreen: Int?): Boolean =
        (syncedTokens != null && syncedTokens != tokens) || (syncedScreen != null && syncedScreen != screenMinutes)

    // ---------- App time report ----------

    data class AppReport(
        val topApp: String,
        val topMinutes: Int,
        val earnedMinutes: Int,
        val hasData: Boolean
    )

    /**
     * Finds the most-used app from the block list.
     * [usage] items are (packageName, label, minutes in the last 7 days).
     * [earnedPoints] is all scrn points earned from habits; 10 points = 1 earned minute.
     */
    fun appReport(usage: List<Triple<String, String, Int>>, blocked: Set<String>, earnedPoints: Int): AppReport {
        val locked = usage.filter { it.first in blocked && it.third > 0 }.sortedByDescending { it.third }
        val top = locked.firstOrNull()
        return AppReport(
            topApp = top?.second ?: "",
            topMinutes = top?.third ?: 0,
            earnedMinutes = earnedPoints.coerceAtLeast(0) / POINTS_PER_MINUTE,
            hasData = top != null
        )
    }
}
