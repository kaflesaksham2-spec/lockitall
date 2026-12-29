package com.lockitall.app.loki

import java.time.LocalDate
import kotlin.random.Random

/** What happened on screen. Loki reacts to these with a matching face and one short line. */
enum class LokiEvent {
    FIRST_MEET, HABIT_DONE, MISSION_DONE, QUICK_MISSION, DAILY_CAP, FREEZE_BOUGHT,
    EMERGENCY_UNLOCK, PHOTO_PASS, PHOTO_FAIL, PHOTO_RETAKE, POINTS_MILESTONE,
    STREAK_PROUD, MISSED_MISSION, RETURN_AFTER_BREAK, NO_ACTIVE_MISSION, HIGH_STAKES_WIN
}

/** Facts Loki can use in a line. Pure data so tests can call the brain without Android. */
data class LokiFacts(
    val lokiName: String = "Loki",
    val userName: String = "",
    val streak: Int = 0,
    val points: Int = 0,
    val doneToday: Boolean = false,
    val hour: Int = 12
)

/** One reaction: which face to show, what Loki says, and the small animation to play. */
data class LokiMoment(
    val expressionId: String,
    val line: String,
    val animation: String,
    val event: LokiEvent,
    val at: Long = System.currentTimeMillis(),
    val name: String = "Loki"
) {
    val expression: LokiExpression get() = LokiCatalog.get(expressionId)
}

/**
 * Picks which Loki face and line fits a moment. Pure rules, no Android calls.
 * Tone rule: celebrate effort, never shame the user, never guilt them.
 */
object LokiBrain {

    val MILESTONES_POINTS = listOf(100, 500, 1000, 5000)
    val STREAK_STEPS = listOf(3, 7, 14, 30, 60, 100)

    fun pointsMilestone(points: Int, lastCelebrated: Int): Int? =
        MILESTONES_POINTS.lastOrNull { points >= it && it > lastCelebrated }

    fun streakMilestone(streak: Int, lastCelebrated: Int): Int? =
        STREAK_STEPS.lastOrNull { streak >= it && it > lastCelebrated }

    /** Seasonal faces by date. Returns null outside the seasonal windows. */
    fun seasonalExpression(date: LocalDate): String? {
        val m = date.monthValue
        val d = date.dayOfMonth
        return when {
            m == 12 && d >= 15 -> "festive"
            m == 1 && d <= 5 -> "new_year"
            m == 2 && d in 7..14 -> "valentine"
            m == 10 && d >= 25 -> "halloween"
            (m == 10 && d >= 1) || (m == 11 && d <= 5) -> "diwali"
            m == 9 && d <= 20 -> "dashain"
            m == 12 || (m == 1 && d <= 20) -> "winter"
            m in 6..7 -> "monsoon"
            m in 3..5 -> "summer"
            m == 11 -> "autumn"
            else -> null
        }
    }

    /** Calm, non-shaming default face for the home card and widget. */
    fun homeExpression(doneToday: Boolean, streak: Int, hour: Int, date: LocalDate = LocalDate.now()): String = when {
        doneToday && streak >= 7 -> "streak_keeper"
        doneToday -> "celebration"
        hour < 5 -> "sleepy"
        hour in 5..8 -> "good_morning"
        hour in 22..23 -> "goodnight"
        streak >= 2 -> "motivational"
        else -> seasonalExpression(date) ?: "happy"
    }

    /** Safe word for a user-facing greeting. */
    fun greeting(hour: Int): String = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Still up"
    }

    private fun fill(text: String, f: LokiFacts): String = text
        .replace("{loki}", f.lokiName.ifBlank { "Loki" })
        .replace("{user}", f.userName.ifBlank { "friend" })
        .replace("{streak}", f.streak.toString())
        .replace("{points}", f.points.toString())

    private data class Choice(val expression: String, val animation: String, val lines: List<String>)

    private fun choices(event: LokiEvent): List<Choice> = when (event) {
        LokiEvent.FIRST_MEET -> listOf(
            Choice("welcome", "bounce", listOf(
                "Hi, I'm {loki}. I guard your apps and cheer your wins.",
                "{loki} reporting for duty. Let's trade habits for screen time.",
                "Nice to meet you. I'm {loki}. I promise to be dramatic about your wins."
            ))
        )
        LokiEvent.HABIT_DONE -> listOf(
            Choice("celebrating", "jump", listOf(
                "Yes! {user}, that's a real win. Points in the bank.",
                "Look at you go. {loki} approves loudly.",
                "Habit done. I felt that in my shackle."
            )),
            Choice("happy", "bounce", listOf(
                "One habit closer to a better day. Nice one, {user}.",
                "Clean checkmark. I'm doing a small happy spin.",
                "That's the loop working. Habit in, screen time out."
            )),
            Choice("proud", "puff", listOf(
                "I'm proud of you, {user}. No notes.",
                "Quietly proud. Loudly proud too. Both."
            ))
        )
        LokiEvent.MISSION_DONE -> listOf(
            Choice("mission_clear", "bounce", listOf(
                "Mission cleared! I'm stamping the imaginary paperwork.",
                "Boom. Daily mission handled.",
                "That's what I'm talking about, {user}!"
            )),
            Choice("victory", "jump", listOf(
                "Victory pose! {loki} is unstoppable today.",
                "Mission done. Small confetti, big feelings."
            ))
        )
        LokiEvent.QUICK_MISSION -> listOf(
            Choice("ninja", "dash", listOf(
                "Quick mission, quick ninja move. +5 points.",
                "In and out like a shadow with a to-do list.",
                "That was fast. I barely had time to pose."
            ))
        )
        LokiEvent.DAILY_CAP -> listOf(
            Choice("proud", "puff", listOf(
                "Two quick missions done today. Cap reached. I'm proud and impressed.",
                "Daily quick mission limit hit. That's plenty. Go enjoy your day."
            ))
        )
        LokiEvent.FREEZE_BOUGHT -> listOf(
            Choice("wizard", "float", listOf(
                "One streak freeze, safely in the vault.",
                "A little insurance for a busy day. Smart move.",
                "Freeze token acquired. Future you says thanks."
            ))
        )
        LokiEvent.EMERGENCY_UNLOCK -> listOf(
            Choice("emergency", "pulse", listOf(
                "Okay, breathe. Get back on track when you're ready.",
                "Two free minutes. No lecture. Come back when you can.",
                "I'll hold the door. Use the time, then let's pick up again."
            ))
        )
        LokiEvent.PHOTO_PASS -> listOf(
            Choice("photo_pass", "bounce", listOf(
                "Proof accepted! The camera and I agree.",
                "Photo check passed. Sharp, honest, done.",
                "That picture passed. I'm giving it a tiny medal."
            )),
            Choice("detective", "nod", listOf(
                "Case closed: habit proven. Nice one.",
                "The clues check out. Points incoming."
            ))
        )
        LokiEvent.PHOTO_FAIL -> listOf(
            Choice("encouraging", "bounce", listOf(
                "Not this one. That's okay, {user}. Try again when you're ready.",
                "The check said not yet. No stress. One more shot.",
                "Close, but not quite. I'm still on your team."
            )),
            Choice("photo_retry", "tilt", listOf(
                "Let's try a clearer angle together.",
                "Different photo, same goal. You've got this."
            ))
        )
        LokiEvent.PHOTO_RETAKE -> listOf(
            Choice("photo_retry", "tilt", listOf(
                "A bit dark or blurry. Retake it and I'll take another look.",
                "I can't see it well. More light, steadier hand, one more try."
            ))
        )
        LokiEvent.POINTS_MILESTONE -> listOf(
            Choice("overexcited", "fast_jump", listOf(
                "{points} points! Look at that number, {user}.",
                "Points milestone! I'm doing the excited lock dance.",
                "That's a proper pile of points. Well earned."
            )),
            Choice("century_club", "snicker", listOf(
                "Milestone unlocked. The points vault is getting serious.",
                "New high score energy. {loki} is very impressed."
            ))
        )
        LokiEvent.STREAK_PROUD -> listOf(
            Choice("streak_keeper", "puff", listOf(
                "{streak} days in a row. Look at you, {user}.",
                "The streak is glowing. I'm keeping it warm.",
                "Another day of discipline. That's not luck, that's you."
            )),
            Choice("proud", "puff", listOf(
                "Still standing. {streak} days strong.",
                "I am so proud of this streak."
            ))
        )
        LokiEvent.MISSED_MISSION -> listOf(
            Choice("encouraging", "bounce", listOf(
                "A mission slipped by. Happens to everyone. Next one is yours.",
                "No drama, {user}. Fresh mission, fresh start.",
                "One missed mission is a data point, not a verdict."
            )),
            Choice("pleading", "wiggle", listOf(
                "I saved you a spot for the next one.",
                "Ready when you are. One small habit is enough."
            ))
        )
        LokiEvent.RETURN_AFTER_BREAK -> listOf(
            Choice("friendly", "bounce", listOf(
                "Hey, {user}. {loki} missed your focus. Good to see you.",
                "Welcome back! The lock kept your seat warm.",
                "Hey, stranger. I saved your streak a chair."
            )),
            Choice("welcome", "bounce", listOf(
                "Back again! Let's pick one tiny thing to start.",
                "{loki} is happy you're here. No catch-up needed."
            ))
        )
        LokiEvent.NO_ACTIVE_MISSION -> listOf(
            Choice("curious", "tilt", listOf(
                "No mission open right now. Want a small side quest? Try one habit.",
                "Quiet moment. Perfect time to touch grass, read a page, or breathe.",
                "Nothing on the board. I vote for one tiny habit, {user}."
            )),
            Choice("bored", "tilt", listOf(
                "Missions are resting. We could invent a tiny challenge.",
                "Nothing due yet. I'm practising my dramatic stare."
            ))
        )
        LokiEvent.HIGH_STAKES_WIN -> listOf(
            Choice("points_rich", "snicker", listOf(
                "High Stakes paid out. I knew I liked you.",
                "Bold move, big win. The vault is fuller.",
                "You read that bar like a book. Nice."
            )),
            Choice("victory", "jump", listOf(
                "Winner winner, points for dinner.",
                "That's a proper victory. I'm taking a bow."
            ))
        )
    }

    /** Pick a face and line for an event. Uses rng so reactions stay fresh. */
    fun reaction(event: LokiEvent, facts: LokiFacts, rng: Random = Random.Default): LokiMoment {
        val pool = choices(event).ifEmpty { choices(LokiEvent.HABIT_DONE) }
        val pick = pool[rng.nextInt(pool.size)]
        val line = fill(pick.lines[rng.nextInt(pick.lines.size)], facts)
        val expr = LokiCatalog.get(pick.expression)
        return LokiMoment(expr.id, line, pick.animation, event, name = facts.lokiName.ifBlank { "Loki" })
    }

    /** Mascot identity line for the Loki card. */
    fun identityLine(identityName: String, favorite: String): String {
        val expr = LokiCatalog.get(favorite)
        return "$identityName · fav: ${expr.name}"
    }
}
