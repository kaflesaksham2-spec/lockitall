package com.lockitall.app.service

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import com.lockitall.app.data.HabitRepo
import com.lockitall.app.data.Keys
import com.lockitall.app.data.UserData
import com.lockitall.app.data.dataStore
import com.lockitall.app.util.LokiMood
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Calendar
import kotlin.random.Random

/**
 * Picks Loki's reminder words like a small bandit.
 *
 * - Tones escalate from friendly to anxious, guilty and dramatic when the user
 *   misses reminders. Loss aversion (streaks) drives the later tones.
 * - Each tone keeps a local sent/tap score. Tones that got taps before are
 *   picked more often. A little random exploration keeps it fresh.
 * - The last few lines are not repeated right away.
 * - Nothing here leaves the phone.
 */
object ReminderBrain {

    enum class Tone(val label: String, val minIgnored: Int) {
        FRIENDLY("friendly", 0),
        ANXIOUS("anxious", 0),
        GUILTY("guilty", 1),
        DRAMATIC("dramatic", 2)
    }

    data class Copy(
        val tone: Tone,
        val title: String,
        val body: String,
        val mood: LokiMood,
        val key: String
    )

    private data class Ctx(
        val name: String,
        val streak: Int,
        val freezes: Int,
        val focus: String,
        val doneToday: Boolean,
        val recoverySlot: Int
    )

    /** Fallback copy if local data cannot be read. */
    val FALLBACK = Copy(
        tone = Tone.FRIENDLY,
        title = "Loki has a reminder",
        body = "Do one habit now to keep your streak going.",
        mood = LokiMood.HAPPY,
        key = "fallback"
    )

    suspend fun next(context: Context, recovery: Boolean, slot: Int): Copy {
        val prefs = runCatching { context.dataStore.data.first() }.getOrNull()
        val name = (prefs?.get(Keys.NAME) ?: "").trim().take(24)
        val doneDays = prefs?.get(Keys.DONE_DAYS) ?: emptySet()
        val freezes = prefs?.get(Keys.STREAK_FREEZES) ?: 0
        val (streak, _) = UserData.streak(doneDays, freezes)
        val doneToday = doneDays.contains(LocalDate.now().toString())
        val focus = focusHabit(context)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

        val ignored = if (doneToday) 0 else (prefs?.get(Keys.REMINDER_IGNORED) ?: 0)
        val stats = parseStats(prefs?.get(Keys.REMINDER_TONE_STATS))
        val lastTone = prefs?.get(Keys.REMINDER_LAST_TONE)
            ?.let { label -> Tone.entries.firstOrNull { it.label == label } }
        val recent = parseRecent(prefs?.get(Keys.REMINDER_RECENT_LINES))
        val ctx = Ctx(
            name = name,
            streak = streak,
            freezes = freezes,
            focus = focus,
            doneToday = doneToday,
            recoverySlot = if (recovery) slot else -1
        )

        val tone = chooseTone(ignored, stats, lastTone)
        val candidates = candidatesFor(tone, ctx).map { (rawTitle, rawBody) ->
            val title = fill(rawTitle, ctx)
            val body = fill(rawBody, ctx)
            Copy(
                tone = tone,
                title = title,
                body = body,
                mood = moodFor(tone, recovery, slot, doneToday),
                key = tone.label + "|" + title
            )
        }
        val fresh = candidates.filter { it.key !in recent }
        val noRepeat = candidates.filter { it.key != recent.lastOrNull() }
        val pool = when {
            fresh.isNotEmpty() -> fresh
            noRepeat.isNotEmpty() -> noRepeat
            else -> candidates
        }
        return pool.random()
    }

    /** Adds one "sent" to the chosen tone and one to the ignored count. */
    suspend fun recordShown(context: Context, copy: Copy) {
        runCatching {
            context.dataStore.edit { p ->
                val doneToday = p[Keys.DONE_DAYS]?.contains(LocalDate.now().toString()) == true
                val stats = parseStats(p[Keys.REMINDER_TONE_STATS]).toMutableMap()
                val (sent, taps) = stats[copy.tone.label] ?: (0 to 0)
                stats[copy.tone.label] = (sent + 1) to taps
                p[Keys.REMINDER_TONE_STATS] = statsToJson(stats)
                p[Keys.REMINDER_LAST_TONE] = copy.tone.label
                p[Keys.REMINDER_IGNORED] = if (doneToday) 0 else ((p[Keys.REMINDER_IGNORED] ?: 0) + 1).coerceAtMost(12)
                val recent = parseRecent(p[Keys.REMINDER_RECENT_LINES]).toMutableList()
                recent.add(copy.key)
                p[Keys.REMINDER_RECENT_LINES] = JSONArray(recent.takeLast(5)).toString()
            }
        }
    }

    /** A reminder was tapped: credit the last tone, clear the ignored count. */
    fun recordTap(p: MutablePreferences) {
        p[Keys.REMINDER_TAPS] = (p[Keys.REMINDER_TAPS] ?: 0) + 1
        val last = p[Keys.REMINDER_LAST_TONE]
        if (!last.isNullOrBlank()) {
            val stats = parseStats(p[Keys.REMINDER_TONE_STATS]).toMutableMap()
            val (sent, taps) = stats[last] ?: (0 to 0)
            stats[last] = sent to (taps + 1)
            p[Keys.REMINDER_TONE_STATS] = statsToJson(stats)
        }
        p[Keys.REMINDER_IGNORED] = 0
    }

    // ---------- Bandit and tone ----------

    private fun chooseTone(
        ignored: Int,
        stats: Map<String, Pair<Int, Int>>,
        last: Tone?
    ): Tone {
        val allowed = Tone.entries.filter { it.minIgnored <= ignored }
        if (allowed.size == 1) return allowed.first()
        val notLast = allowed.filter { it != last }.ifEmpty { allowed }
        if (Random.nextDouble() < 0.2) return notLast.random()
        return notLast.maxByOrNull { tone ->
            val (sent, taps) = stats[tone.label] ?: (0 to 0)
            val tapRate = (taps + 1.0) / (sent + 2.0)
            val stageNudge = tone.minIgnored * 0.06
            tapRate + stageNudge + Random.nextDouble() * 0.02
        } ?: notLast.first()
    }

    private fun moodFor(tone: Tone, recovery: Boolean, slot: Int, doneToday: Boolean): LokiMood = when {
        doneToday -> LokiMood.PROUD
        tone == Tone.DRAMATIC -> LokiMood.MELTING
        tone == Tone.GUILTY -> LokiMood.SAD
        tone == Tone.ANXIOUS -> LokiMood.WORRIED
        recovery && slot != 0 -> LokiMood.WORRIED
        else -> LokiMood.HAPPY
    }

    private fun parseStats(raw: String?): Map<String, Pair<Int, Int>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val out = HashMap<String, Pair<Int, Int>>()
            for (tone in Tone.entries) {
                val item = obj.optJSONObject(tone.label) ?: continue
                out[tone.label] = item.optInt("sent").coerceAtLeast(0) to item.optInt("taps").coerceAtLeast(0)
            }
            out
        }.getOrDefault(emptyMap())
    }

    private fun statsToJson(stats: Map<String, Pair<Int, Int>>): String {
        val obj = JSONObject()
        for ((label, pair) in stats) {
            obj.put(label, JSONObject().put("sent", pair.first).put("taps", pair.second))
        }
        return obj.toString()
    }

    private fun parseRecent(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
        }.getOrDefault(emptyList())
    }

    private suspend fun focusHabit(context: Context): String = runCatching {
        val picked = UserData.chosenFor(context, UserData.monthKey())
        val all = HabitRepo.all()
        val valid = picked.filter { id -> all.any { it.id == id } }
        val id = valid.firstOrNull { HabitRepo.paidToday(context, it) == 0 } ?: valid.firstOrNull()
        all.firstOrNull { it.id == id }?.title
    }.getOrNull().orEmpty().ifBlank { "one habit from your list" }

    // ---------- Copy ----------

    private fun fill(text: String, c: Ctx): String = text
        .replace("{name}", c.name.ifBlank { "Friend" })
        .replace("{streak}", if (c.streak > 0) "${c.streak}-day streak" else "fresh start")
        .replace("{focus}", c.focus)
        .replace("{freezes}", c.freezes.toString())

    private fun candidatesFor(tone: Tone, c: Ctx): List<Pair<String, String>> {
        val raw: List<Pair<String, String>> = when {
            c.doneToday -> DONE
            c.recoverySlot == 0 -> MORNING
            c.recoverySlot > 0 -> EVENING
            else -> when (tone) {
                Tone.FRIENDLY -> FRIENDLY
                Tone.ANXIOUS -> ANXIOUS
                Tone.GUILTY -> GUILTY + FREEZE_LINES
                Tone.DRAMATIC -> DRAMATIC + FREEZE_LINES
            }
        }
        return raw
    }

    private val FRIENDLY = listOf(
        "{name}, one tiny habit?" to "Pick {focus}. It takes a minute, then you are free.",
        "Loki believes in you today." to "{name}, do one small habit now. Future you says thanks.",
        "Tiny habit, quick win." to "Open today's focus: {focus}. Loki will wait right here.",
        "Friendly lock check-in." to "One habit now. Then back to what you were doing, {name}.",
        "You + one habit = done." to "{name}, finish {focus} and keep your {streak} alive.",
        "Loki brought a reminder." to "One small step now is enough. Tap to open {focus}.",
        "Habit o'clock." to "Time for {focus}, {name}. Short and sweet.",
        "A little progress, please." to "Do one habit now and Loki will stop spinning its shackle."
    )

    private val ANXIOUS = listOf(
        "Your streak is looking at you." to "{name}, your {streak} does not want to end today.",
        "Don't leave your streak hanging." to "One habit today keeps your {streak} alive. Tap to open {focus}.",
        "Loki is getting nervous." to "{name}, no habit yet today. Your {streak} is on the line.",
        "Protect your streak." to "Finish {focus} now. Loki will feel much better.",
        "Your streak just checked its pulse." to "Still alive, {name}. Do one habit to keep it that way.",
        "Streak in danger." to "One small habit now. Loki is watching the clock.",
        "Paging {name}." to "Your {streak} cannot protect itself. Tap to open {focus}.",
        "This is a streak warning." to "{name}, one habit today. Do not make it weird."
    )

    private val GUILTY = listOf(
        "Loki is trying to be patient." to "No habit yet today, {name}. One tiny habit would help Loki relax.",
        "Loki is not mad. Just hopeful." to "{name}, your {streak} would love one habit today.",
        "Loki is still here." to "Loki saved {focus} for you. One small step and Loki cheers up.",
        "Loki keeps checking the list." to "{name}, one habit today would make Loki's day.",
        "Loki is doing the sad lock eyes." to "One tiny habit would cheer Loki up, {name}.",
        "Loki is waiting by the habit list." to "{name}, {focus} is ready when you are.",
        "Loki has a small request." to "One habit today keeps your {streak} warm, {name}.",
        "Loki will even say please." to "{name}, one tiny habit. Loki believes in you."
    )

    private val DRAMATIC = listOf(
        "Loki is melting a little." to "{name}, one habit today would save Loki. Your {streak} stays warm too.",
        "Loki is a puddle of hope." to "One tiny habit, {name}. Start with {focus}.",
        "Loki has a little plan for you." to "Tap to open {focus}. One habit, then you are free.",
        "Loki is looking a bit droopy." to "One small habit today would perk Loki right up, {name}.",
        "Loki keeps peeking at your habit list." to "One tiny habit today keeps your {streak} safe, {name}.",
        "Loki is taking this a little personally." to "Not really. One tiny habit would heal Loki's little lock heart.",
        "A message from your {streak}." to "Do {focus}. Loki is just the messenger, {name}.",
        "Loki wrote a happy little poem." to "One habit today, and Loki's lock heart is full. Tap to open {focus}, {name}.",
        "Loki is practicing a happy dance." to "{name}, one habit today is all it takes. Loki will handle the celebration."
    )

    private val FREEZE_LINES = listOf(
        "Freeze tokens left: {freezes}." to "A freeze covers one missed day. Today still needs {focus}, {name}."
    )

    private val MORNING = listOf(
        "Good morning, {name}." to "Loki made a tiny plan: {focus}. Then you are free.",
        "Morning streak check." to "One habit today keeps your {streak} safe. Start with {focus}, {name}.",
        "Loki woke up before you." to "Impressive, right? Do {focus} and celebrate.",
        "Today's focus is ready." to "{name}, {focus} is waiting. Loki believes in you.",
        "Fresh day, fresh habit." to "One small win this morning. {name}, start with {focus}.",
        "Loki saved you a spot." to "One habit, {name}: {focus}. The rest of the day is yours."
    )

    private val EVENING = listOf(
        "Evening streak check." to "{name}, your {streak} ends at midnight. One habit saves it.",
        "Last call for your streak." to "Do {focus} before bed. Loki will sleep better, {name}.",
        "The day is almost over." to "One tiny habit now keeps your {streak} safe, {name}.",
        "Loki is watching the clock." to "{name}, {focus} before midnight. That is all Loki asks.",
        "One habit before bed?" to "Your {streak} is counting on it, {name}. Start with {focus}.",
        "Midnight is coming." to "One habit now keeps your {streak} safe. Loki believes, {name}."
    )

    private val DONE = listOf(
        "Today is done. Loki is beaming." to "{name}, your streak is safe today. Come back tomorrow for one more.",
        "Loki says: good job today." to "Habit done. Streak safe. Rest well, {name}.",
        "Already done? Look at you." to "Loki is proud. Keep the streak warm until tomorrow, {name}.",
        "Streak secured for today." to "{name}, your {streak} is safe. Loki can nap now.",
        "Loki is doing a happy little lock dance." to "You finished a habit today, {name}. That is the whole update.",
        "One more reminder, zero guilt." to "Today is already won. Do an extra habit only if you feel like it."
    )
}
