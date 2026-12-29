package com.lockitall.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.lockitall.app.loki.LokiEvent
import com.lockitall.app.loki.LokiReactor
import com.lockitall.app.util.await
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class HabitKind { PUSHUP, PHOTO, STEPS, TIMER, WRITE, TAP }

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
    val photoTask: String = "",
    /** Timer length in seconds for TIMER habits. 0 = use the default for the built-in task. */
    val seconds: Int = 0,
    /** True for habits added by the admin from a user request. */
    val custom: Boolean = false
)

object HabitRepo {

    const val PUSHUP_TOKENS = 10       // 1 push-up = 10 scrn points = 1 minute
    const val PUSHUP_DEFAULT_GOAL = 10
    const val STEPS_DEFAULT_GOAL = 10000
    const val STEPS_POINTS_PER_1000 = 10
    const val TIMER_SECONDS = 120      // deep breathing length
    const val READING_SECONDS = 300    // reading length

    private const val TIMEOUT_MS = 8_000L

    /** Custom habits added by the admin, newest list loaded from Firestore or the cache. */
    private val _customHabits = MutableStateFlow<List<Habit>>(emptyList())
    val customHabits: StateFlow<List<Habit>> = _customHabits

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
            kind = HabitKind.TIMER,
            seconds = READING_SECONDS
        ),
        Habit(
            id = "breathing",
            title = "Deep breathing",
            blurb = "Follow the circle with your breath for 2 minutes.",
            rewardText = "20 scrn points · once a day",
            dailyMax = 20,
            kind = HabitKind.TIMER,
            seconds = TIMER_SECONDS
        ),
        Habit(
            id = "journal",
            title = "Journaling",
            blurb = "Write a few lines about your day. It is saved to your account.",
            rewardText = "20 scrn points · once a day",
            dailyMax = 20,
            kind = HabitKind.WRITE
        ),
        Habit(
            id = "gratitude",
            title = "Gratitude",
            blurb = "Write three things you are thankful for. Your words are saved to your account.",
            rewardText = "20 scrn points · once a day",
            dailyMax = 20,
            kind = HabitKind.WRITE
        )
    )

    /** Built-in habits plus the active custom habits from the admin. */
    fun all(): List<Habit> = habits + _customHabits.value

    /** Drops the cached custom habits (used on sign out). */
    fun clearCustom() {
        _customHabits.value = emptyList()
    }

    suspend fun allHabits(context: Context): List<Habit> {
        if (_customHabits.value.isEmpty()) loadCachedCustom(context)
        return habits + _customHabits.value
    }

    suspend fun habitById(context: Context, id: String): Habit? =
        allHabits(context).firstOrNull { it.id == id }

    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    // ---------- Custom habits (shared list, written by the admin only) ----------

    fun fromDoc(doc: DocumentSnapshot): Habit? {
        val id = doc.id
        if (!UserData.isValidId(id)) return null
        val title = (doc.getString("title") ?: return null).take(40)
        val kind = when ((doc.getString("kind") ?: "").uppercase(Locale.US)) {
            "PHOTO" -> HabitKind.PHOTO
            "TIMER" -> HabitKind.TIMER
            "TAP" -> HabitKind.TAP
            else -> return null
        }
        val points = (doc.getLong("dailyMax") ?: 20L).toInt().coerceIn(1, 200)
        val words = (doc.get("photoWords") as? List<*>)?.filterIsInstance<String>()?.take(30) ?: emptyList()
        val rawSeconds = (doc.getLong("seconds") ?: 0L).toInt()
        val seconds = if (rawSeconds in 30..3600) rawSeconds else if (kind == HabitKind.TIMER) 120 else 0
        val task = (doc.getString("photoTask") ?: "").take(600)
        val blurb = doc.getString("blurb")?.takeIf { it.isNotBlank() }?.take(200) ?: when (kind) {
            HabitKind.PHOTO -> "Take a photo for this habit. The AI checks it first."
            HabitKind.TIMER -> "Start the timer and do the habit until it ends."
            else -> "Do the habit, then tap done."
        }
        return Habit(
            id = id,
            title = title,
            blurb = blurb,
            rewardText = "+$points scrn points · once a day",
            dailyMax = points,
            kind = kind,
            photoWords = words,
            photoTask = task,
            seconds = seconds,
            custom = true
        )
    }

    private fun toJson(h: Habit): JSONObject = JSONObject()
        .put("id", h.id)
        .put("title", h.title)
        .put("blurb", h.blurb)
        .put("dailyMax", h.dailyMax)
        .put("kind", h.kind.name)
        .put("photoWords", JSONArray(h.photoWords))
        .put("photoTask", h.photoTask)
        .put("seconds", h.seconds)

    private fun fromJson(o: JSONObject): Habit? {
        val id = o.optString("id")
        if (!UserData.isValidId(id)) return null
        val kind = runCatching { HabitKind.valueOf(o.optString("kind")) }.getOrNull() ?: return null
        if (kind == HabitKind.PUSHUP || kind == HabitKind.STEPS || kind == HabitKind.WRITE) return null
        val words = o.optJSONArray("photoWords")?.let { arr ->
            (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
        } ?: emptyList()
        return Habit(
            id = id,
            title = o.optString("title").take(40),
            blurb = o.optString("blurb").take(200),
            rewardText = "+${o.optInt("dailyMax", 20)} scrn points · once a day",
            dailyMax = o.optInt("dailyMax", 20).coerceIn(1, 200),
            kind = kind,
            photoWords = words,
            photoTask = o.optString("photoTask").take(600),
            seconds = o.optInt("seconds", 0),
            custom = true
        )
    }

    /** Loads custom habits saved on the phone, so they work offline. */
    suspend fun loadCachedCustom(context: Context) {
        val raw = runCatching { context.dataStore.data.first()[Keys.CUSTOM_HABITS] }.getOrNull() ?: return
        val list = runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { fromJson(it) } }
        }.getOrDefault(emptyList())
        _customHabits.value = list
    }

    /** Fetches the active custom habits from Firestore and caches them. */
    suspend fun refreshCustom(context: Context) {
        if (AuthRepo.currentUser() == null) {
            _customHabits.value = emptyList()
            return
        }
        val snap = try {
            withTimeout(TIMEOUT_MS) {
                FirebaseFirestore.getInstance().collection("habits")
                    .whereEqualTo("active", true).limit(200).get().await()
            }
        } catch (_: TimeoutCancellationException) {
            return
        } catch (_: Exception) {
            return
        }
        val list = snap.documents.mapNotNull { fromDoc(it) }.sortedBy { it.title.lowercase(Locale.US) }
        _customHabits.value = list
        runCatching {
            context.dataStore.edit { p ->
                p[Keys.CUSTOM_HABITS] = JSONArray().apply { list.forEach { put(toJson(it)) } }.toString()
            }
        }
    }

    // ---------- Goals ----------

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

    // ---------- Daily payouts ----------

    /** scrn points already paid for this task today (only once-a-day tasks use this). */
    suspend fun paidToday(context: Context, id: String): Int {
        val prefs = context.dataStore.data.first()
        val last = prefs[Keys.habitLast(id)] ?: return 0
        return when {
            last == today() -> when (id) {
                "pushups" -> prefs[Keys.habitLast("pushups_paid")]?.toIntOrNull() ?: 0
                else -> habitById(context, id)?.dailyMax ?: 20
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
        MinutesRepo.addTokens(tokens, "Habit: $id")
        UserData.logHabit(context, id, tokens)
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
        MinutesRepo.addTokens(earn, "Push-ups ($reps reps)")
        UserData.logHabit(context, "pushups", earn)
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
            MinutesRepo.addTokens(before.tokensReady, "Daily steps")
            UserData.logHabit(context, "steps", before.tokensReady)
        }
        return stepState(context, totalSteps, goalSteps)
    }
}
