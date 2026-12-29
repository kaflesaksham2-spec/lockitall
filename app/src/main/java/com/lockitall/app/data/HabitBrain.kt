package com.lockitall.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.lockitall.app.util.LokiMood
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * LockItUp: a small, private habit coach that runs on the phone.
 *
 * - Rules only. No network, no model, no upload. It reads the habit log,
 *   done days, wrote entries, goal, wake/sleep times and app-open hours that
 *   are already saved on this phone.
 * - XP is for this brain only. It is separate from scrn points.
 * - Every mission can be rejected. Rejected items stay hidden for two weeks.
 * - Advice is soft. It never calls the user out and never adds guilt.
 */
object HabitBrain {

    const val XP_PER_LEVEL = 100

    enum class Difficulty(val label: String, val missionCount: Int, val questDays: Int) {
        GENTLE("Gentle", 1, 3),
        STEADY("Steady", 2, 4),
        CHALLENGING("Challenging", 3, 6)
    }

    data class Mission(
        val id: String,
        val title: String,
        val detail: String,
        val done: Boolean
    )

    data class Quest(
        val title: String,
        val detail: String,
        val progress: Int,
        val target: Int
    )

    data class Suggestion(
        val habitId: String,
        val title: String,
        val reason: String
    )

    data class Report(
        val level: Int,
        val xp: Int,
        val xpIntoLevel: Int,
        val xpForNext: Int,
        val profile: String,
        val difficulty: Difficulty,
        val insight: String,
        val focusWindow: String,
        val topHabitTitle: String,
        val topHabit7: Int,
        val activeLast7: Int,
        val strongestDay: String,
        val missions: List<Mission>,
        val quest: Quest,
        val badges: List<String>,
        val suggestions: List<Suggestion>,
        val enabled: Boolean
    )

    private data class Facts(
        val today: LocalDate,
        val logs: List<UserData.HabitLogEntry>,
        val logsToday: List<UserData.HabitLogEntry>,
        val todayIds: Set<String>,
        val writes: List<UserData.WriteEntry>,
        val writesToday: Int,
        val doneDays: Set<String>,
        val freezes: Int,
        val streak: Int,
        val bestStreak: Int,
        val activeLast7: Int,
        val activeThisWeek: Int,
        val titles: Map<String, String>,
        val focusId: String?,
        val focusTitle: String,
        val wake: String,
        val goal: String,
        val earlyLogs: Int,
        val openHours: Map<Int, Int>,
        val chosen: List<String>
    )

    // ---------- Public API ----------

    suspend fun enabled(context: Context): Boolean =
        runCatching { context.dataStore.data.first()[Keys.HABIT_BRAIN_ENABLED] ?: true }.getOrDefault(true)

    suspend fun setEnabled(context: Context, on: Boolean) {
        runCatching { context.dataStore.edit { it[Keys.HABIT_BRAIN_ENABLED] = on } }
    }

    /** Hides a mission for two weeks. */
    suspend fun rejectMission(context: Context, id: String) {
        updateState(context) { state ->
            val recent = state.optJSONArray("rejectedMissions")?.let { arr ->
                (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
            } ?: emptyList()
            val day = LocalDate.now().toString()
            val kept = recent.filter { entry ->
                val date = entry.substringBefore("|", "")
                val ok = runCatching { LocalDate.parse(date) }.getOrNull()
                ok != null && ok.isAfter(LocalDate.now().minusDays(14))
            }.toMutableList()
            val key = "$day|$id"
            if (key !in kept) kept.add(key)
            state.put("rejectedMissions", JSONArray(kept.takeLast(60)))
        }
    }

    /** Hides a suggested habit until the user picks it or resets. */
    suspend fun dismissSuggestion(context: Context, habitId: String) {
        updateState(context) { state ->
            val list = state.optJSONArray("dismissedSuggestions")?.let { arr ->
                (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
            } ?: emptyList()
            if (habitId !in list) state.put("dismissedSuggestions", JSONArray(list + habitId))
        }
    }

    /** Adds a suggested habit to this month's list and removes it from suggestions. */
    suspend fun acceptSuggestion(context: Context, habitId: String) {
        val month = UserData.monthKey()
        val current = UserData.chosenFor(context, month)
        if (habitId !in current) UserData.setMonthHabits(context, month, current + habitId)
        dismissSuggestion(context, habitId)
    }

    /** Clears rejected missions and dismissed suggestions. */
    suspend fun resetChoices(context: Context) {
        updateState(context) { state ->
            state.remove("rejectedMissions")
            state.remove("dismissedSuggestions")
        }
    }

    /** Builds the full local report from data already on the phone. */
    suspend fun analyze(context: Context): Report {
        val prefs = runCatching { context.dataStore.data.first() }.getOrNull()
        val today = LocalDate.now()
        val logs = runCatching { UserData.habitLog(context) }.getOrDefault(emptyList())
        val writes = runCatching { UserData.writes(context) }.getOrDefault(emptyList())
        val doneDays = prefs?.get(Keys.DONE_DAYS) ?: emptySet()
        val freezes = prefs?.get(Keys.STREAK_FREEZES) ?: 0
        val (streak, best) = UserData.streak(doneDays, freezes)
        val titles = runCatching { HabitRepo.all().associate { it.id to it.title } }.getOrDefault(emptyMap())
        val month = UserData.monthKey()
        val chosen = UserData.parseMonthHabits(prefs?.get(Keys.MONTH_HABITS))[month].orEmpty()
        val focusId = chosen.firstOrNull { id ->
            titles.containsKey(id) && logsTodayIds(logs, today).let { it.isEmpty() || id !in it }
        } ?: chosen.firstOrNull()
        val openHours = runCatching {
            val obj = JSONObject(prefs?.get(Keys.APP_OPEN_HOURS) ?: "{}")
            obj.keys().asSequence().associate { k -> (k.toIntOrNull() ?: 0) to obj.optInt(k) }
        }.getOrDefault(emptyMap())
        val earlyLogs = logs.count { it.at > 0 && hourOf(it.at) in 5..8 }
        val facts = Facts(
            today = today,
            logs = logs,
            logsToday = logs.filter { it.date == today.toString() },
            todayIds = logsTodayIds(logs, today),
            writes = writes,
            writesToday = writes.filter { it.date == today.toString() }.distinctBy { it.id }.size,
            doneDays = doneDays,
            freezes = freezes,
            streak = streak,
            bestStreak = best,
            activeLast7 = activeDays(logs, today.minusDays(6), today),
            activeThisWeek = activeDays(logs, today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)), today),
            titles = titles,
            focusId = focusId,
            focusTitle = focusId?.let { titles[it] } ?: "your next habit",
            wake = prefs?.get(Keys.WAKE_TIME) ?: "08:00",
            goal = prefs?.get(Keys.GOAL) ?: "",
            earlyLogs = earlyLogs,
            openHours = openHours,
            chosen = chosen
        )

        val enabled = prefs?.get(Keys.HABIT_BRAIN_ENABLED) ?: true
        val state = parseState(prefs?.get(Keys.HABIT_BRAIN_STATE))
        val rejected = rejectedToday(state)
        val dismissed = state.optJSONArray("dismissedSuggestions")?.let { arr ->
            (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }.toSet()
        } ?: emptySet()

        val xp = facts.logs.size * 15 + doneDays.size * 5 + facts.writes.size * 10
        val level = xp / XP_PER_LEVEL + 1
        val difficulty = difficultyFor(facts.activeLast7, facts.streak)
        val profile = profileFor(facts)
        val focusWindow = focusWindowFor(facts)
        val top = topHabit(facts.logs.filter { d -> d.date >= today.minusDays(13).toString() && d.date <= today.toString() })
        val strongest = strongestDay(facts.logs)
        val insight = insightFor(facts, difficulty, top.first, top.second, profile)
        val badges = badgesFor(facts, level)
        val missions = missionsFor(facts, difficulty, rejected)
        val quest = Quest(
            title = "Be active on ${difficulty.questDays} days this week",
            detail = when {
                facts.activeThisWeek >= difficulty.questDays -> "Done for this week. Nice steady work."
                else -> "${facts.activeThisWeek} of ${difficulty.questDays} days so far. One habit counts as a day."
            },
            progress = facts.activeThisWeek.coerceAtMost(difficulty.questDays),
            target = difficulty.questDays
        )
        val suggestions = suggestionsFor(facts, dismissed)

        return Report(
            level = level,
            xp = xp,
            xpIntoLevel = xp % XP_PER_LEVEL,
            xpForNext = XP_PER_LEVEL,
            profile = profile,
            difficulty = difficulty,
            insight = insight,
            focusWindow = focusWindow,
            topHabitTitle = top.second,
            topHabit7 = top.first,
            activeLast7 = facts.activeLast7,
            strongestDay = strongest,
            missions = missions,
            quest = quest,
            badges = badges,
            suggestions = suggestions,
            enabled = enabled
        )
    }

    /** Loki's face from the same local report. Never used to add pressure. */
    fun moodFor(report: Report, doneToday: Boolean): LokiMood = when {
        doneToday -> LokiMood.PROUD
        report.activeLast7 >= 3 -> LokiMood.HAPPY
        else -> LokiMood.WORRIED
    }

    // ---------- Rules ----------

    private fun logsTodayIds(logs: List<UserData.HabitLogEntry>, today: LocalDate): Set<String> =
        logs.filter { it.date == today.toString() }.map { it.habitId }.toSet()

    private fun activeDays(logs: List<UserData.HabitLogEntry>, from: LocalDate, to: LocalDate): Int {
        val f = from.toString()
        val t = to.toString()
        return logs.filter { it.date >= f && it.date <= t }.map { it.date }.toSet().size
    }

    private fun hourOf(at: Long): Int =
        runCatching { LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(at), ZoneId.systemDefault()).hour }
            .getOrDefault(12)

    fun difficultyFor(activeLast7: Int, streak: Int): Difficulty = when {
        activeLast7 <= 1 -> Difficulty.GENTLE
        activeLast7 >= 5 && streak >= 5 -> Difficulty.CHALLENGING
        else -> Difficulty.STEADY
    }

    private fun profileFor(f: Facts): String {
        val logHours = f.logs.filter { it.at > 0 }.map { hourOf(it.at) }
        val early = logHours.count { it in 5..9 } + f.earlyLogs
        val late = logHours.count { it >= 21 || it < 5 }
        val day = logHours.count { it in 10..17 }
        if (logHours.isEmpty()) return "New start"
        return when {
            early >= late && early >= day -> "Early bird"
            late > early && late >= day -> "Night owl"
            else -> "Daytime builder"
        }
    }

    /** Best 2-hour window, from app opens and the wake time. */
    private fun focusWindowFor(f: Facts): String {
        val wakeHour = f.wake.substringBefore(":").toIntOrNull()?.coerceIn(0, 23) ?: 8
        if (f.openHours.isEmpty()) return "${wakeHour}:00–${(wakeHour + 2) % 24}:00"
        val best = f.openHours.maxByOrNull { it.value }?.key ?: wakeHour
        val start = maxOf(wakeHour, best)
        return "${start}:00–${(start + 2) % 24}:00"
    }

    private fun topHabit(logs: List<UserData.HabitLogEntry>): Pair<Int, String> {
        val top = logs.groupingBy { it.habitId }.eachCount().maxByOrNull { it.value }
        return (top?.value ?: 0) to (top?.key ?: "")
    }

    private fun strongestDay(logs: List<UserData.HabitLogEntry>): String {
        if (logs.isEmpty()) return ""
        val counts = IntArray(7)
        for (l in logs) {
            val d = runCatching { LocalDate.parse(l.date).dayOfWeek.value }.getOrNull() ?: continue
            counts[d - 1]++
        }
        val best = counts.indices.maxByOrNull { counts[it] } ?: return ""
        if (counts[best] == 0) return ""
        return DayOfWeek.of(best + 1).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.US)
    }

    private fun insightFor(f: Facts, difficulty: Difficulty, topCount: Int, topTitle: String, profile: String): String {
        if (f.logs.isEmpty()) return "No habits logged yet. One small habit today is a good first point."
        val parts = ArrayList<String>()
        parts.add(
            when {
                f.activeLast7 >= 6 -> "You were active on ${f.activeLast7} of the last 7 days."
                f.activeLast7 >= 3 -> "You were active on ${f.activeLast7} of the last 7 days."
                f.activeLast7 == 0 -> "The last 7 days were quiet. A light day is fine."
                else -> "You had ${f.activeLast7} active day${if (f.activeLast7 == 1) "" else "s"} in the last 7 days."
            }
        )
        if (topCount > 0 && topTitle.isNotBlank()) parts.add("$topTitle is your most frequent habit lately.")
        if (profile == "Early bird") parts.add("Mornings work well for you.")
        if (profile == "Night owl") parts.add("Evening is when you show up most.")
        if (difficulty == Difficulty.GENTLE) parts.add("Gentle mode is on. Small steps are enough.")
        return parts.joinToString(" ")
    }

    private fun badgesFor(f: Facts, level: Int): List<String> {
        val out = ArrayList<String>()
        if (f.logs.isNotEmpty()) out.add("First habit")
        if (f.bestStreak >= 7) out.add("7-day streak")
        if (f.doneDays.size >= 30) out.add("30 active days")
        if (f.writes.isNotEmpty()) out.add("Words written")
        if (f.earlyLogs >= 3) out.add("Early bird")
        if (level >= 5) out.add("Level 5")
        if (f.logs.size >= 100) out.add("100 habits")
        return out
    }

    private fun missionsFor(f: Facts, d: Difficulty, rejected: Set<String>): List<Mission> {
        val count = f.logsToday.size
        val all = listOfNotNull(
            Mission(
                id = "first",
                title = "Do one habit today",
                detail = "Pick ${f.focusTitle}. One is enough.",
                done = count >= 1 || f.writesToday >= 1
            ),
            if (d != Difficulty.GENTLE) Mission(
                id = "second",
                title = "Do two habits today",
                detail = "Two wins is a strong day.",
                done = count >= 2
            ) else null,
            if (d == Difficulty.CHALLENGING) Mission(
                id = "three",
                title = "Do three habits today",
                detail = "You have the pace for a bigger day.",
                done = count >= 3
            ) else null,
            Mission(
                id = "focus",
                title = "Finish ${f.focusTitle}",
                detail = "It is today's focus on your list.",
                done = f.focusId != null && f.focusId in f.todayIds
            ),
            Mission(
                id = "write",
                title = "Write one line",
                detail = "Journal or gratitude. One line is enough.",
                done = f.writesToday >= 1
            ),
            Mission(
                id = "breathe",
                title = "Take a 2-minute breathing break",
                detail = "Slow breaths help between tasks.",
                done = "breathing" in f.todayIds
            ),
            Mission(
                id = "outside",
                title = "Step outside or read",
                detail = "Touch grass or read for 5 minutes.",
                done = "grass" in f.todayIds || "reading" in f.todayIds
            ),
            Mission(
                id = "move",
                title = "Move your body",
                detail = "Push-ups or a short walk.",
                done = "pushups" in f.todayIds || "steps" in f.todayIds
            ),
            if (d == Difficulty.GENTLE) Mission(
                id = "rest",
                title = "Rest is allowed today",
                detail = "Do one easy habit only if it feels right.",
                done = count >= 1
            ) else null
        )
        val pool = all.filter { it.id !in rejected }.sortedBy { it.done }
        return pool.take(maxOf(d.missionCount, 1))
    }

    private fun suggestionsFor(f: Facts, dismissed: Set<String>): List<Suggestion> {
        val picked = f.chosen.toSet()
        val out = ArrayList<Suggestion>()
        fun add(id: String, reason: String) {
            if (id in picked || id in dismissed) return
            val title = f.titles[id] ?: return
            out.add(Suggestion(id, title, reason))
        }
        when {
            f.goal.contains("sleep", ignoreCase = true) || f.goal.contains("rest", ignoreCase = true) ->
                add("breathing", "Calms the body before sleep.")
            f.goal.contains("focus", ignoreCase = true) || f.goal.contains("study", ignoreCase = true) ->
                add("reading", "Builds focus in 5-minute blocks.")
            f.goal.contains("fit", ignoreCase = true) || f.goal.contains("health", ignoreCase = true) ->
                add("steps", "A short walk fits your goal.")
            else -> add("breathing", "A quick reset for busy days.")
        }
        val profile = profileFor(f)
        if (profile == "Early bird") add("bed", "Early risers start well with a made bed.")
        if (profile == "Night owl") add("journal", "A few lines help close the day.")
        if (f.writes.isEmpty()) add("gratitude", "Three short lines to start.")
        add("grass", "A short walk outside.")
        add("reading", "Five quiet minutes.")
        return out.take(2)
    }

    // ---------- State ----------

    private suspend fun updateState(context: Context, change: (JSONObject) -> Unit) {
        runCatching {
            context.dataStore.edit { p ->
                val state = parseState(p[Keys.HABIT_BRAIN_STATE])
                change(state)
                p[Keys.HABIT_BRAIN_STATE] = state.toString()
            }
        }
    }

    private fun parseState(raw: String?): JSONObject =
        runCatching { JSONObject(raw ?: "{}") }.getOrDefault(JSONObject())

    private fun rejectedToday(state: JSONObject): Set<String> {
        val day = LocalDate.now().toString()
        val arr = state.optJSONArray("rejectedMissions") ?: return emptySet()
        return (0 until arr.length()).mapNotNull { i ->
            val entry = arr.optString(i)
            val parts = entry.split("|")
            if (parts.size == 2 && parts[0] == day) parts[1] else null
        }.toSet()
    }
}
