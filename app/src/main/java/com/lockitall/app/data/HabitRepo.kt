package com.lockitall.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class HabitKind { PUSHUP, PHOTO, STEPS, TIMER, WRITE }

/** One real-world task that pays scrn points. 10 scrn points = 1 minute. */
data class Habit(
    val id: String,
    val title: String,
    val blurb: String,
    val rewardText: String,
    /** Most scrn points one day can pay for this task. */
    val dailyMax: Int,
    val kind: HabitKind,
    /** Words the photo check looks for. Empty for tasks that do not use a photo. */
    val photoWords: List<String> = emptyList(),
    val photoTask: String = ""
)

object HabitRepo {

    const val PUSHUP_TOKENS = 10       // 1 push-up = 10 scrn points = 1 minute
    const val PUSHUP_DEFAULT_GOAL = 10
    const val STEPS_DEFAULT_GOAL = 10000
    const val STEPS_POINTS_PER_1000 = 10
    const val TIMER_SECONDS = 120      // deep breathing length
    const val READING_SECONDS = 300    // reading length

    val habits: List<Habit> = listOf(
        Habit(
            id = "pushups",
            title = "Push-ups",
            blurb = "Set the phone so your whole body is in view. The front camera counts proper push-ups with a straight body.",
            rewardText = "10 scrn points per push-up · choose your goal",
            dailyMax = 0,
            kind = HabitKind.PUSHUP
        ),
        Habit(
            id = "grass",
            title = "Touch grass",
            blurb = "Go outside and take a photo of the grass.",
            rewardText = "20 scrn points · once a day",
            dailyMax = 20,
            kind = HabitKind.PHOTO,
            photoWords = listOf("grass", "lawn", "plant", "field", "yard", "meadow", "vegetation", "leaf", "ground", "soil"),
            photoTask = "show real grass, a lawn or green plants outdoors. A potted houseplant on a desk, a photo of a screen or an indoor scene without grass must FAIL"
        ),
        Habit(
            id = "bed",
            title = "Make your bed",
            blurb = "Make your bed, then take a photo of it.",
            rewardText = "20 scrn points · once a day",
            dailyMax = 20,
            kind = HabitKind.PHOTO,
            photoWords = listOf("bed", "pillow", "blanket", "mattress", "bedroom", "duvet", "sheet", "bedspread", "furniture"),
            photoTask = "show a bed that has been made, with a blanket or duvet spread neatly and pillows in place. An unmade bed, a pile of clothes or a random piece of furniture must FAIL"
        ),
        Habit(
            id = "room",
            title = "Clean your room",
            blurb = "Tidy your room, then take a photo of it.",
            rewardText = "30 scrn points · once a day",
            dailyMax = 30,
            kind = HabitKind.PHOTO,
            photoWords = listOf("room", "bedroom", "living room", "floor", "furniture", "house", "home", "interior", "table", "desk", "kitchen"),
            photoTask = "show a tidy room or bedroom with an orderly floor and clean surfaces. A messy room, a close-up of one clean object or an outdoor scene must FAIL"
        ),
        Habit(
            id = "steps",
            title = "Daily steps",
            blurb = "Walk around. The phone counts your steps with its step sensor.",
            rewardText = "10 scrn points per 1,000 steps · choose your goal",
            dailyMax = 200,
            kind = HabitKind.STEPS
        ),
        Habit(
            id = "reading",
            title = "Reading",
            blurb = "Open a book and start the timer. Read for 5 minutes.",
            rewardText = "20 scrn points · once a day",
            dailyMax = 20,
            kind = HabitKind.TIMER
        ),
        Habit(
            id = "breathing",
            title = "Deep breathing",
            blurb = "Follow the circle with your breath for 2 minutes.",
            rewardText = "20 scrn points · once a day",
            dailyMax = 20,
            kind = HabitKind.TIMER
        ),
        Habit(
            id = "journal",
            title = "Journaling",
            blurb = "Write a few lines about your day. It is not saved or sent.",
            rewardText = "20 scrn points · once a day",
            dailyMax = 20,
            kind = HabitKind.WRITE
        ),
        Habit(
            id = "gratitude",
            title = "Gratitude",
            blurb = "Write three things you are thankful for. Your words are not saved or sent.",
            rewardText = "20 scrn points · once a day",
            dailyMax = 20,
            kind = HabitKind.WRITE
        )
    )

    fun habit(id: String): Habit = habits.first { it.id == id }

    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    suspend fun pushupGoal(context: Context): Int =
        context.dataStore.data.first()[Keys.PUSHUP_GOAL] ?: PUSHUP_DEFAULT_GOAL

    suspend fun setPushupGoal(context: Context, goal: Int) {
        context.dataStore.edit { it[Keys.PUSHUP_GOAL] = goal }
    }

    suspend fun stepsGoal(context: Context): Int =
        context.dataStore.data.first()[Keys.STEPS_GOAL] ?: STEPS_DEFAULT_GOAL

    suspend fun setStepsGoal(context: Context, goal: Int) {
        context.dataStore.edit { it[Keys.STEPS_GOAL] = goal }
    }

    /** scrn points already paid for this task today (only once-a-day tasks use this). */
    suspend fun paidToday(context: Context, id: String): Int {
        val prefs = context.dataStore.data.first()
        val last = prefs[Keys.habitLast(id)] ?: return 0
        return when {
            last == today() -> when (id) {
                "pushups" -> prefs[Keys.habitLast("pushups_paid")]?.toIntOrNull() ?: 0
                else -> habit(id).dailyMax
            }
            else -> 0
        }
    }

    /** Marks a once-a-day task as paid today and returns the scrn points. */
    suspend fun payOnce(context: Context, id: String, tokens: Int): Int {
        val day = today()
        val prefs = context.dataStore.data.first()
        if (prefs[Keys.habitLast(id)] == day) return 0
        context.dataStore.edit { it[Keys.habitLast(id)] = day }
        MinutesRepo.addTokens(tokens)
        return tokens
    }

    /** Push-ups pay for every proper rep, with no fixed cap. */
    suspend fun payPushups(context: Context, reps: Int): Int {
        val earn = reps.coerceAtLeast(0) * PUSHUP_TOKENS
        if (earn <= 0) return 0
        val day = today()
        context.dataStore.edit { p ->
            val last = p[Keys.habitLast("pushups")]
            val already = if (last == day) p[Keys.habitLast("pushups_paid")]?.toIntOrNull() ?: 0 else 0
            p[Keys.habitLast("pushups")] = day
            p[Keys.habitLast("pushups_paid")] = (already + earn).toString()
        }
        MinutesRepo.addTokens(earn)
        return earn
    }

    /** Starts the step count for today, if it has not started yet. */
    suspend fun ensureStepsDay(context: Context, totalSteps: Int) {
        val day = today()
        context.dataStore.edit { p ->
            if (p[Keys.STEPS_DAY] != day) {
                p[Keys.STEPS_DAY] = day
                p[Keys.STEPS_BASE] = totalSteps
                p[Keys.STEPS_CLAIMED] = 0
            }
        }
    }

    data class StepState(val stepsToday: Int, val tokensToday: Int, val tokensReady: Int)

    suspend fun stepState(context: Context, totalSteps: Int, goalSteps: Int): StepState {
        val prefs = context.dataStore.data.first()
        if (prefs[Keys.STEPS_DAY] != today()) return StepState(0, 0, 0)
        val base = prefs[Keys.STEPS_BASE] ?: totalSteps
        val claimed = prefs[Keys.STEPS_CLAIMED] ?: 0
        val steps = (totalSteps - base).coerceAtLeast(0)
        val goalTokens = (goalSteps / 1000) * STEPS_POINTS_PER_1000
        val earned = ((steps / 1000) * STEPS_POINTS_PER_1000).coerceAtMost(goalTokens)
        return StepState(steps, claimed, (earned - claimed).coerceAtLeast(0))
    }

    suspend fun claimSteps(context: Context, totalSteps: Int, goalSteps: Int): StepState {
        ensureStepsDay(context, totalSteps)
        val before = stepState(context, totalSteps, goalSteps)
        if (before.tokensReady > 0) {
            context.dataStore.edit { it[Keys.STEPS_CLAIMED] = before.tokensToday + before.tokensReady }
            MinutesRepo.addTokens(before.tokensReady)
        }
        return stepState(context, totalSteps, goalSteps)
    }
}
