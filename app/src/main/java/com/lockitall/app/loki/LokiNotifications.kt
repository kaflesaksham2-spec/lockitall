package com.lockitall.app.loki

import java.util.Calendar
import kotlin.random.Random

/** Loki's notification categories. Each one can be turned off on its own. */
enum class LokiCategory(val storageKey: String, val defaultOn: Boolean) {
    HABIT("habit", true),
    STUDY("study", true),
    MISSION("mission", true),
    REWARD("reward", true),
    MOTIVATION("motivation", true)
}

/** User-facing notification settings. All stay on this phone. */
data class LokiNotificationPrefs(
    val master: Boolean = true,
    val habit: Boolean = true,
    val study: Boolean = true,
    val mission: Boolean = true,
    val reward: Boolean = true,
    val motivation: Boolean = true,
    val quietStart: String = "22:00",
    val quietEnd: String = "07:00",
    val dailyLimit: Int = 4,
    val cooldownMinutes: Int = 90,
    val studyTime: String = "16:00",
    val habitTime: String = "19:00"
) {
    fun enabled(category: LokiCategory): Boolean = when (category) {
        LokiCategory.HABIT -> habit
        LokiCategory.STUDY -> study
        LokiCategory.MISSION -> mission
        LokiCategory.REWARD -> reward
        LokiCategory.MOTIVATION -> motivation
    }
}

/** Today's notification state. */
data class LokiNotificationState(
    val dayKey: String = "",
    val sentToday: Int = 0,
    val lastSentAt: Long = 0L,
    val recentKeys: Set<String> = emptySet(),
    val unanswered: Int = 0,
    val lastRewardStreak: Int = 0
)

/** One scheduled notification candidate. */
data class LokiTrigger(
    val atMillis: Long,
    val category: LokiCategory,
    val key: String,
    val priority: Int
)

/** Pure rules for Loki's intelligent notifications. No Android calls. */
object LokiNotificationRules {

    const val DEFAULT_DAILY_LIMIT = 4
    const val DEFAULT_COOLDOWN_MINUTES = 90

    fun parseMinutes(hhmm: String): Int {
        val parts = hhmm.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 0
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        return h * 60 + m
    }

    fun formatMinutes(minutes: Int): String {
        val m = minutes.coerceIn(0, 23 * 60 + 59)
        return "%02d:%02d".format(m / 60, m % 60)
    }

    /** True when [minutesOfDay] falls inside the quiet window. Overnight windows work. */
    fun inQuietHours(minutesOfDay: Int, start: String, end: String): Boolean {
        val s = parseMinutes(start)
        val e = parseMinutes(end)
        return if (s < e) {
            minutesOfDay in s until e
        } else if (s > e) {
            minutesOfDay >= s || minutesOfDay < e
        } else {
            false
        }
    }

    fun dayKey(millis: Long): String {
        val c = Calendar.getInstance()
        c.timeInMillis = millis
        val y = c.get(Calendar.YEAR)
        val m = c.get(Calendar.MONTH) + 1
        val d = c.get(Calendar.DAY_OF_MONTH)
        return "%04d-%02d-%02d".format(y, m, d)
    }

    /** Resets today's counters when the date changes. */
    fun resetDailyIfNeeded(state: LokiNotificationState, now: Long): LokiNotificationState {
        val today = dayKey(now)
        return if (state.dayKey == today || state.dayKey.isBlank()) {
            state.copy(dayKey = today)
        } else {
            state.copy(dayKey = today, sentToday = 0, recentKeys = emptySet())
        }
    }

    fun quietEndMillis(now: Long, prefs: LokiNotificationPrefs): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = now
        val endMin = parseMinutes(prefs.quietEnd)
        c.set(Calendar.HOUR_OF_DAY, endMin / 60)
        c.set(Calendar.MINUTE, endMin % 60)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        if (c.timeInMillis <= now) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    fun nextOccurrence(now: Long, hour: Int, minute: Int): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = now
        c.set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
        c.set(Calendar.MINUTE, minute.coerceIn(0, 59))
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        if (c.timeInMillis <= now) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    fun nextOccurrence(now: Long, hhmm: String): Long {
        val mins = parseMinutes(hhmm)
        return nextOccurrence(now, mins / 60, mins % 60)
    }

    /** True when this notification may be shown now. */
    fun canSend(
        category: LokiCategory,
        now: Long,
        prefs: LokiNotificationPrefs,
        state: LokiNotificationState,
        key: String,
        bypassCooldown: Boolean = false
    ): Boolean {
        val s = resetDailyIfNeeded(state, now)
        if (!prefs.master || !prefs.enabled(category)) return false
        val minutes = Calendar.getInstance().apply { timeInMillis = now }.let {
            it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE)
        }
        if (inQuietHours(minutes, prefs.quietStart, prefs.quietEnd)) return false
        if (s.sentToday >= prefs.dailyLimit.coerceAtLeast(1)) return false
        if (!bypassCooldown && s.lastSentAt > 0L && now - s.lastSentAt < prefs.cooldownMinutes.coerceAtLeast(1) * 60_000L) return false
        if (key.isNotBlank() && key in s.recentKeys) return false
        return true
    }

    /**
     * Builds the list of notification candidates for the near future. The caller
     * schedules only the next one, so there is no repeated polling.
     */
    fun candidateTriggers(
        now: Long,
        prefs: LokiNotificationPrefs,
        state: LokiNotificationState,
        doneToday: Boolean,
        morningMissionClaimed: Boolean,
        eveningMissionClaimed: Boolean,
        inactiveDays: Int
    ): List<LokiTrigger> {
        val out = mutableListOf<LokiTrigger>()
        val today = dayKey(now)

        if (prefs.enabled(LokiCategory.HABIT) && !doneToday) {
            out.add(LokiTrigger(nextOccurrence(now, prefs.habitTime), LokiCategory.HABIT, "habit|$today", 2))
        }
        if (prefs.enabled(LokiCategory.STUDY)) {
            out.add(LokiTrigger(nextOccurrence(now, prefs.studyTime), LokiCategory.STUDY, "study|$today", 3))
        }
        if (prefs.enabled(LokiCategory.MISSION)) {
            if (!morningMissionClaimed) {
                out.add(LokiTrigger(nextOccurrence(now, 8, 0), LokiCategory.MISSION, "mission|morning|$today", 4))
            }
            if (!eveningMissionClaimed) {
                out.add(LokiTrigger(nextOccurrence(now, 20, 0), LokiCategory.MISSION, "mission|evening|$today", 4))
            }
        }
        if (prefs.enabled(LokiCategory.MOTIVATION) && inactiveDays >= 3) {
            out.add(LokiTrigger(nextOccurrence(now, 10, 0), LokiCategory.MOTIVATION, "motivation|$today", 1))
        }
        return out
    }

    /** Picks the next trigger to schedule, applying quiet hours, cooldown and limits. */
    fun nextTrigger(
        now: Long,
        prefs: LokiNotificationPrefs,
        state: LokiNotificationState,
        doneToday: Boolean,
        morningMissionClaimed: Boolean,
        eveningMissionClaimed: Boolean,
        inactiveDays: Int
    ): LokiTrigger? {
        if (!prefs.master) return null
        val s = resetDailyIfNeeded(state, now)
        val candidates = candidateTriggers(now, prefs, s, doneToday, morningMissionClaimed, eveningMissionClaimed, inactiveDays)
            .sortedWith(compareBy<LokiTrigger> { it.atMillis }.thenByDescending { it.priority })
        for (c in candidates) {
            if (!prefs.enabled(c.category)) continue
            if (c.key in s.recentKeys) continue
            var t = c.atMillis
            if (t < now) t = now
            // Quiet hours push the delivery to the end of the quiet window.
            val cal = Calendar.getInstance().apply { timeInMillis = t }
            val mins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            if (inQuietHours(mins, prefs.quietStart, prefs.quietEnd)) {
                t = quietEndMillis(t, prefs)
            }
            // Cooldown pushes non-urgent notifications apart.
            if (s.lastSentAt > 0L && t - s.lastSentAt < prefs.cooldownMinutes.coerceAtLeast(1) * 60_000L) {
                t = s.lastSentAt + prefs.cooldownMinutes.coerceAtLeast(1) * 60_000L
                val c2 = Calendar.getInstance().apply { timeInMillis = t }
                val mins2 = c2.get(Calendar.HOUR_OF_DAY) * 60 + c2.get(Calendar.MINUTE)
                if (inQuietHours(mins2, prefs.quietStart, prefs.quietEnd)) t = quietEndMillis(t, prefs)
            }
            val futureState = resetDailyIfNeeded(s, t)
            if (futureState.sentToday >= prefs.dailyLimit.coerceAtLeast(1) && futureState.dayKey == s.dayKey) continue
            return c.copy(atMillis = t)
        }
        return null
    }

    fun priority(category: LokiCategory): Int = when (category) {
        LokiCategory.MISSION -> 4
        LokiCategory.STUDY -> 3
        LokiCategory.HABIT -> 2
        LokiCategory.REWARD -> 5
        LokiCategory.MOTIVATION -> 1
    }

    /** State update after a notification is actually shown. */
    fun markSent(state: LokiNotificationState, now: Long, key: String): LokiNotificationState {
        val s = resetDailyIfNeeded(state, now)
        val recent = (s.recentKeys + key).toList().takeLast(20).toSet()
        return s.copy(
            sentToday = s.sentToday + 1,
            lastSentAt = now,
            recentKeys = recent,
            unanswered = s.unanswered + 1
        )
    }

    /** A notification was tapped: clear the unanswered counter. */
    fun markTapped(state: LokiNotificationState): LokiNotificationState =
        state.copy(unanswered = 0)

    /** Reward notification dedupe key for a streak value. */
    fun rewardKey(streak: Int): String = "reward|streak|$streak"

    /** Small helper for tests: stable message selection. */
    fun messageFor(category: LokiCategory, seed: Int = 0): Pair<String, String> {
        val list = when (category) {
            LokiCategory.HABIT -> habitMessages
            LokiCategory.STUDY -> studyMessages
            LokiCategory.MISSION -> missionMessages
            LokiCategory.REWARD -> rewardMessages
            LokiCategory.MOTIVATION -> motivationMessages
        }
        val idx = if (list.isEmpty()) 0 else Math.floorMod(seed, list.size)
        return list.getOrElse(idx) { "Loki" to "Loki is here." }
    }

    // ---------- Message collections (original, varied, non-shaming) ----------

    val habitMessages: List<Pair<String, String>> = listOf(
        "Loki is checking in" to "One small habit would make today feel complete. Tap to open your focus.",
        "Habit o'clock" to "Your streak is warm. One tiny habit keeps it that way.",
        "Loki saved you a spot" to "One habit now, then the rest of the day is yours.",
        "Friendly lock check-in" to "Pick one habit from your list. Loki will wait right here.",
        "Loki brought a reminder" to "One small step today is enough. Tap to start.",
        "Tiny habit, quick win" to "Do one real-world task and earn scrn points.",
        "Loki is hopeful" to "No pressure. One small habit would help Loki relax.",
        "Streak check" to "Your streak is counting on today. One habit saves it."
    )

    val studyMessages: List<Pair<String, String>> = listOf(
        "Your brain called" to "It wants some XP. One focused block is enough.",
        "Study time" to "Open your books for a short block. Loki will keep watch.",
        "Focus window" to "A few minutes of study now pays back later.",
        "Loki is studying too" to "Well, pretending to. Your turn: one short block.",
        "Deep work nudge" to "Pick one topic and stay with it for a few minutes.",
        "Loki found your notes" to "They miss you. One short study block today.",
        "Quiet focus" to "One calm study block. Loki will not interrupt again soon.",
        "Brain snack" to "A small study session counts. Start with one page."
    )

    val missionMessages: List<Pair<String, String>> = listOf(
        "Mission waiting" to "A daily mission is open. Tap to claim +5 scrn points.",
        "Oi! Your mission is waiting" to "Shall we knock out one easy win?",
        "Loki has a tiny quest" to "One daily mission, +5 scrn points. Quick and kind.",
        "Mission bell" to "Your mission is open. Claim it before the day ends.",
        "Small quest, real reward" to "One easy mission now. +5 scrn points waiting.",
        "Loki is holding the checklist" to "One mission left. Tap to finish it.",
        "Daily mission open" to "A small win is available. Claim +5 scrn points.",
        "Quest marker" to "Your mission is ready. One tap, +5 scrn points."
    )

    val rewardMessages: List<Pair<String, String>> = listOf(
        "Look at you!" to "A new milestone. Loki is doing a small happy spin.",
        "Points milestone" to "That balance is getting serious. Well earned.",
        "Streak power" to "Another streak milestone. Loki is keeping it warm.",
        "Celebration time" to "You hit a milestone. Small confetti, big feelings.",
        "Loki is proud" to "That milestone took real effort. Enjoy it.",
        "Vault upgrade" to "Your points vault just levelled up. Nice work.",
        "Milestone unlocked" to "Loki is stamping the imaginary paperwork.",
        "Big win energy" to "A proper milestone. Loki is taking a bow."
    )

    val motivationMessages: List<Pair<String, String>> = listOf(
        "Hey, stranger" to "Loki misses your focus. One tiny habit is enough to come back.",
        "Welcome back energy" to "No catch-up needed. Pick one small thing today.",
        "Loki saved your seat" to "Your streak has a chair waiting. One habit today.",
        "Gentle nudge" to "A quiet check-in from Loki. One tiny habit, then done.",
        "Loki is here" to "No pressure. One small win would feel good today.",
        "Fresh start" to "Every day is a new page. Write one small win on it.",
        "Loki says hi" to "Just checking in. One habit is a great restart.",
        "Small comebacks count" to "One tiny habit today. Loki believes in you."
    )
}
