package com.lockitall.app.data

import android.content.Context
import android.os.Build
import androidx.datastore.preferences.core.edit
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.lockitall.app.loki.LokiEvent
import com.lockitall.app.loki.LokiReactor
import com.lockitall.app.service.ReminderBrain
import com.lockitall.app.service.LokiNotificationScheduler
import com.lockitall.app.service.ReminderScheduler
import com.lockitall.app.util.await
import com.lockitall.app.widget.LockWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Everything the user creates: profile (name, birthday), consent, the habits
 * chosen for each month, journal and gratitude words, habit history and usage
 * events. Data is saved on the phone first, then sent to the user's private
 * Firestore subcollections when online.
 *
 * The one and only admin account is [ADMIN_EMAIL].
 */
object UserData {

    const val ADMIN_EMAIL = "kaflesaksham2@gmail.com"

    private const val TIMEOUT_MS = 8_000L
    private const val MAX_PENDING_EVENTS = 300
    private const val MAX_LOG_ENTRIES = 2000
    private const val MAX_WRITES = 500
    private const val MAX_MONTHS = 24
    // No real limit on how many habits a user picks: this is only a safety cap.
    const val MAX_MONTH_HABITS = 500
    private const val FLUSH_BATCH = 40

    private val idRegex = Regex("^[A-Za-z0-9_-]{1,60}$")
    private val monthRegex = Regex("^[0-9]{4}-(0[1-9]|1[0-2])$")
    private val dateRegex = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    private val timeRegex = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")
    private val flushMutex = Mutex()

    fun isValidId(id: String): Boolean = idRegex.matches(id)

    fun isAdminEmail(email: String?): Boolean =
        email != null && email.trim().equals(ADMIN_EMAIL, ignoreCase = true)

    /** Admin needs the real admin email AND a verified email address. */
    fun isAdmin(user: FirebaseUser?): Boolean =
        user != null && isAdminEmail(user.email) && user.isEmailVerified

    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun monthKey(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    fun monthLabel(month: String): String = runCatching {
        YearMonth.parse(month).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US))
    }.getOrDefault(month)

    // ---------- Profile ----------

    suspend fun name(context: Context): String = context.dataStore.data.first()[Keys.NAME] ?: ""

    suspend fun dob(context: Context): String = context.dataStore.data.first()[Keys.DOB] ?: ""

    suspend fun setProfile(context: Context, name: String, dob: String) {
        val cleanName = name.trim().replace(Regex("\\s+"), " ").take(40)
        val cleanDob = if (validDob(dob)) dob else ""
        context.dataStore.edit {
            it[Keys.NAME] = cleanName
            it[Keys.DOB] = cleanDob
        }
        recordEvent(context, "profile_saved", if (cleanDob.length == 10) "dob set" else "no dob")
        SyncManager.nudge()
    }

    /** True when the text is a real date, not in the future, and not before 1900. */
    fun validDob(dob: String): Boolean {
        if (!dateRegex.matches(dob)) return false
        val d = runCatching { LocalDate.parse(dob) }.getOrNull() ?: return false
        return !d.isAfter(LocalDate.now()) && d.year >= 1900
    }

    /** Digits in, "YYYY-MM-DD" out, while the user types. */
    fun formatDobInput(raw: String): String {
        val digits = raw.filter { it.isDigit() }.take(8)
        return buildString {
            append(digits.take(4))
            if (digits.length > 4) append("-").append(digits.substring(4, minOf(6, digits.length)))
            if (digits.length > 6) append("-").append(digits.substring(6))
        }
    }

    fun isBirthdayToday(dob: String, today: LocalDate = LocalDate.now()): Boolean {
        if (!validDob(dob)) return false
        val d = runCatching { LocalDate.parse(dob) }.getOrNull() ?: return false
        return d.monthValue == today.monthValue && d.dayOfMonth == today.dayOfMonth
    }

    suspend fun birthdayAckYear(context: Context): String =
        context.dataStore.data.first()[Keys.BDAY_ACK_YEAR] ?: ""

    suspend fun ackBirthday(context: Context) {
        context.dataStore.edit { it[Keys.BDAY_ACK_YEAR] = LocalDate.now().year.toString() }
    }

    // ---------- Onboarding details ----------

    suspend fun goal(context: Context): String =
        context.dataStore.data.first()[Keys.GOAL] ?: ""

    suspend fun wakeTime(context: Context): String =
        context.dataStore.data.first()[Keys.WAKE_TIME] ?: "08:00"

    suspend fun sleepTime(context: Context): String =
        context.dataStore.data.first()[Keys.SLEEP_TIME] ?: "22:00"

    suspend fun setOnboarding(context: Context, goal: String, wake: String, sleep: String) {
        context.dataStore.edit {
            it[Keys.GOAL] = goal.trim().take(40)
            it[Keys.WAKE_TIME] = wake.take(5)
            it[Keys.SLEEP_TIME] = sleep.take(5)
        }
        recordEvent(context, "onboarding_saved", goal.take(40))
    }

    // ---------- Local Wrapped counters (never uploaded) ----------

    suspend fun noteAppOpen(context: Context) {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY).toString()
        runCatching {
            context.dataStore.edit { p ->
                p[Keys.APP_OPENS] = (p[Keys.APP_OPENS] ?: 0) + 1
                val hours = runCatching { JSONObject(p[Keys.APP_OPEN_HOURS] ?: "{}") }.getOrDefault(JSONObject())
                hours.put(hour, hours.optInt(hour) + 1)
                p[Keys.APP_OPEN_HOURS] = hours.toString()
            }
        }
    }

    suspend fun noteReminderTap(context: Context) {
        runCatching {
            context.dataStore.edit { p ->
                ReminderBrain.recordTap(p)
            }
        }
        LockWidget.updateAll(context)
    }

    /** Adds one streak freeze token for a starter pack, once per pack, up to 2 tokens. */
    suspend fun grantStarterFreeze(context: Context, pack: String) {
        val clean = pack.trim().take(24)
        if (clean.isEmpty()) return
        val prefs = context.dataStore.data.first()
        val awarded = prefs[Keys.STARTER_PACKS_AWARDED] ?: emptySet()
        if (clean in awarded) return
        val freezes = prefs[Keys.STREAK_FREEZES] ?: 0
        context.dataStore.edit { p ->
            p[Keys.STARTER_PACKS_AWARDED] = awarded + clean
            if (freezes < 2) p[Keys.STREAK_FREEZES] = freezes + 1
        }
    }

    // ---------- Consent ----------

    suspend fun consentAt(context: Context): Long =
        context.dataStore.data.first()[Keys.CONSENT_AT] ?: 0L

    suspend fun giveConsent(context: Context) {
        context.dataStore.edit { it[Keys.CONSENT_AT] = System.currentTimeMillis() }
        AnalyticsRepo.setEnabled(context, true)
        recordEvent(context, "consent_given")
        SyncManager.nudge()
    }

    // ---------- Habits chosen for the month ----------

    fun parseMonthHabits(json: String?): Map<String, List<String>> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            val out = LinkedHashMap<String, List<String>>()
            for (month in obj.keys()) {
                if (!monthRegex.matches(month)) continue
                val arr = obj.optJSONArray(month) ?: continue
                val ids = (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { isValidId(it) } }
                    .distinct().take(MAX_MONTH_HABITS)
                out[month] = ids
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun monthHabitsJson(map: Map<String, List<String>>): String {
        val obj = JSONObject()
        for ((month, ids) in map) {
            if (!monthRegex.matches(month)) continue
            obj.put(month, JSONArray(ids.filter { isValidId(it) }.distinct().take(MAX_MONTH_HABITS)))
        }
        return obj.toString()
    }

    suspend fun monthHabits(context: Context): Map<String, List<String>> =
        parseMonthHabits(context.dataStore.data.first()[Keys.MONTH_HABITS])

    suspend fun chosenFor(context: Context, month: String): List<String> =
        monthHabits(context)[month] ?: emptyList()

    suspend fun setMonthHabits(context: Context, month: String, ids: List<String>) {
        if (!monthRegex.matches(month)) return
        val clean = ids.filter { isValidId(it) }.distinct().take(MAX_MONTH_HABITS)
        context.dataStore.edit { p ->
            val map = parseMonthHabits(p[Keys.MONTH_HABITS]).toMutableMap()
            map[month] = clean
            val trimmed = map.entries.sortedByDescending { it.key }.take(MAX_MONTHS)
                .associate { it.key to it.value }
            p[Keys.MONTH_HABITS] = monthHabitsJson(trimmed)
        }
        recordEvent(context, "habits_picked", clean.joinToString(","))
        SyncManager.nudge()
    }

    // ---------- Daily reminder ----------

    suspend fun reminderTime(context: Context): String =
        context.dataStore.data.first()[Keys.REMINDER_TIME] ?: ""

    suspend fun setReminderTime(context: Context, time: String) {
        // "08:00" = reminders on (every 2 hours, 8:00 to 22:00); empty = off.
        val v = if (time.isNotEmpty()) "08:00" else ""
        context.dataStore.edit { it[Keys.REMINDER_TIME] = v }
        if (v.isEmpty()) LokiNotificationScheduler.cancel(context) else LokiNotificationScheduler.scheduleNext(context)
        recordEvent(context, if (v.isEmpty()) "reminder_off" else "reminder_set", v)
        SyncManager.nudge()
    }

    // ---------- Events (usage tracking) ----------

    suspend fun recordEvent(context: Context, type: String, detail: String = "") {
        val consent = runCatching { consentAt(context) }.getOrDefault(0L)
        if (consent <= 0L && type != "consent_given") return
        AnalyticsRepo.log(type, detail)
        val json = JSONObject()
            .put("id", UUID.randomUUID().toString())
            .put("type", type.take(40))
            .put("detail", detail.take(120))
            .put("date", today())
            .put("at", System.currentTimeMillis())
            .toString()
        runCatching {
            context.dataStore.edit { p ->
                val set = (p[Keys.PENDING_EVENTS] ?: emptySet()).toMutableSet()
                if (set.size < MAX_PENDING_EVENTS) set.add(json)
                p[Keys.PENDING_EVENTS] = set
            }
        }
        SyncManager.nudge()
    }

    // ---------- Habit log and streaks ----------

    data class HabitLogEntry(val id: String, val habitId: String, val date: String, val points: Int, val at: Long, val synced: Boolean)

    data class WriteEntry(val id: String, val kind: String, val text: String, val date: String, val at: Long, val synced: Boolean)

    /** Called by HabitRepo every time a habit pays scrn points. Returns earned points. */
    suspend fun logHabit(context: Context, habitId: String, points: Int) {
        if (points <= 0 || !isValidId(habitId)) return
        val day = today()
        val now = System.currentTimeMillis()
        val entry = JSONObject()
            .put("id", UUID.randomUUID().toString())
            .put("habitId", habitId)
            .put("date", day)
            .put("points", points)
            .put("at", now)
            .put("synced", false)
            .toString()
        runCatching {
            context.dataStore.edit { p ->
                val log = (p[Keys.HABIT_LOG] ?: emptySet()).toMutableSet()
                log.add(entry)
                p[Keys.HABIT_LOG] = trimByAt(log, MAX_LOG_ENTRIES)
                val cutoff = LocalDate.now().minusDays(500).toString()
                val days = (p[Keys.DONE_DAYS] ?: emptySet()).filter { it.length == 10 && it >= cutoff }.toMutableSet()
                days.add(day)
                p[Keys.DONE_DAYS] = days
                p[Keys.REMINDER_IGNORED] = 0
            }
        }
        LockWidget.updateAll(context)
        recordEvent(context, "habit_done", "$habitId +$points")
        runCatching { LokiReactor.react(context, LokiEvent.HABIT_DONE) }
        runCatching { LokiReactor.maybeStreakMilestone(context) }
        runCatching { com.lockitall.app.service.LokiNotificationScheduler.scheduleNext(context) }
    }

    /** Saves journal or gratitude words with the account. */
    suspend fun saveWriting(context: Context, kind: String, text: String) {
        val clean = text.trim().take(5000)
        if (clean.isEmpty()) return
        val k = if (kind == "gratitude") "gratitude" else "journal"
        val day = today()
        val now = System.currentTimeMillis()
        val entry = JSONObject()
            .put("id", UUID.randomUUID().toString())
            .put("kind", k)
            .put("text", clean)
            .put("date", day)
            .put("at", now)
            .put("synced", false)
            .toString()
        runCatching {
            context.dataStore.edit { p ->
                val set = (p[Keys.WRITE_ENTRIES] ?: emptySet()).toMutableSet()
                set.add(entry)
                p[Keys.WRITE_ENTRIES] = trimByAt(set, MAX_WRITES)
                val cutoff = LocalDate.now().minusDays(500).toString()
                val days = (p[Keys.DONE_DAYS] ?: emptySet()).filter { it.length == 10 && it >= cutoff }.toMutableSet()
                days.add(day)
                p[Keys.DONE_DAYS] = days
                p[Keys.REMINDER_IGNORED] = 0
            }
        }
        LockWidget.updateAll(context)
        recordEvent(context, if (k == "gratitude") "gratitude_saved" else "journal_saved", "chars=${clean.length}")
        SyncManager.nudge()
    }

    /** Updates the text of a saved journal or gratitude entry. Marks it for re-sync. */
    suspend fun updateWriting(context: Context, id: String, newText: String) {
        val clean = newText.trim().take(5000)
        if (clean.isEmpty()) return
        runCatching {
            context.dataStore.edit { p ->
                val set = (p[Keys.WRITE_ENTRIES] ?: emptySet()).toMutableSet()
                val updated = mutableSetOf<String>()
                var found = false
                for (raw in set) {
                    val o = runCatching { JSONObject(raw) }.getOrNull()
                    if (o != null && o.optString("id") == id) {
                        o.put("text", clean)
                        o.put("synced", false)
                        updated.add(o.toString())
                        found = true
                    } else {
                        updated.add(raw)
                    }
                }
                if (found) p[Keys.WRITE_ENTRIES] = updated
            }
        }
        recordEvent(context, "writing_edited", "id=$id chars=${clean.length}")
        SyncManager.nudge()
    }

    suspend fun doneDays(context: Context): Set<String> =
        context.dataStore.data.first()[Keys.DONE_DAYS] ?: emptySet()

    suspend fun habitLog(context: Context): List<HabitLogEntry> {
        val set = context.dataStore.data.first()[Keys.HABIT_LOG] ?: return emptyList()
        return set.mapNotNull { parseLog(it) }.sortedByDescending { it.at }
    }

    suspend fun writes(context: Context): List<WriteEntry> {
        val set = context.dataStore.data.first()[Keys.WRITE_ENTRIES] ?: return emptyList()
        return set.mapNotNull { parseWrite(it) }.sortedByDescending { it.at }
    }

    private fun parseLog(s: String): HabitLogEntry? = runCatching {
        val o = JSONObject(s)
        HabitLogEntry(
            id = o.optString("id"),
            habitId = o.optString("habitId"),
            date = o.optString("date"),
            points = o.optInt("points"),
            at = o.optLong("at"),
            synced = o.optBoolean("synced", false)
        )
    }.getOrNull()

    private fun parseWrite(s: String): WriteEntry? = runCatching {
        val o = JSONObject(s)
        WriteEntry(
            id = o.optString("id"),
            kind = o.optString("kind"),
            text = o.optString("text"),
            date = o.optString("date"),
            at = o.optLong("at"),
            synced = o.optBoolean("synced", false)
        )
    }.getOrNull()

    private fun trimByAt(set: Set<String>, max: Int): Set<String> {
        if (set.size <= max) return set
        return set.sortedByDescending { s -> runCatching { JSONObject(s).optLong("at") }.getOrDefault(0L) }
            .take(max).toSet()
    }

    /** Returns current streak and best streak in days. Up to [freezes] single-day gaps are forgiven. */
    fun streak(doneDays: Set<String>, freezes: Int = 0, now: LocalDate = LocalDate.now()): Pair<Int, Int> {
        val days = doneDays.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSortedSet()
        if (days.isEmpty()) return 0 to 0
        var current = 0
        var d = if (now in days) now else now.minusDays(1)
        var used = 0
        while (true) {
            if (d in days) {
                current++
                d = d.minusDays(1)
            } else if (used < freezes && used < 1) {
                used++
                d = d.minusDays(1)
            } else {
                break
            }
        }
        var best = 0
        var run = 0
        var prev: LocalDate? = null
        for (day in days) {
            run = if (prev != null && day == prev.plusDays(1)) run + 1 else 1
            if (run > best) best = run
            prev = day
        }
        return current to best
    }

    suspend fun streakFreezes(context: Context): Int =
        context.dataStore.data.first()[Keys.STREAK_FREEZES] ?: 0

    suspend fun maybeAwardStreakFreeze(context: Context, doneDays: Set<String>) {
        val prefs = context.dataStore.data.first()
        val freezes = prefs[Keys.STREAK_FREEZES] ?: 0
        if (freezes >= 2) return
        val level = prefs[Keys.STREAK_FREEZE_AWARD_LEVEL] ?: 0
        val current = streak(doneDays).first
        val newLevel = current / 7
        if (newLevel > level) {
            context.dataStore.edit {
                it[Keys.STREAK_FREEZES] = (it[Keys.STREAK_FREEZES] ?: 0) + 1
                it[Keys.STREAK_FREEZE_AWARD_LEVEL] = newLevel
            }
        }
    }

    // ---------- Wrapped ----------

    enum class WrappedKind(val label: String) { WEEK("WEEK"), MONTH("MONTH"), YEAR("YEAR") }

    /**
     * Wrapped opens only at set times:
     * - WEEK: Saturday and Sunday (the last 7 days).
     * - MONTH: the last 5 days of each month.
     * - YEAR: the last 5 days of December.
     */
    fun wrappedKindsToday(today: LocalDate = LocalDate.now()): List<WrappedKind> {
        val out = ArrayList<WrappedKind>()
        val dow = today.dayOfWeek.value // 1 = Monday ... 6 = Saturday, 7 = Sunday
        if (dow == 6 || dow == 7) out.add(WrappedKind.WEEK)
        if (today.dayOfMonth > today.lengthOfMonth() - 5) out.add(WrappedKind.MONTH)
        if (today.monthValue == 12 && today.dayOfMonth > 31 - 5) out.add(WrappedKind.YEAR)
        return out
    }

    data class WrappedSummary(
        val year: Int,
        val habitPoints: Int,
        val habitCount: Int,
        val topHabitId: String,
        val topHabitCount: Int,
        val activeDays: Int,
        val bestStreak: Int,
        val journalCount: Int,
        val gratitudeCount: Int,
        val words: Int,
        val missedDays: Int = 0,
        val bestDay: String = "",
        val bestDayPoints: Int = 0
    )

    suspend fun wrapped(context: Context, year: Int): WrappedSummary =
        wrappedRange(context, "$year-01-01", "$year-12-31", year)

    /** Summary for the days from [from] to [to] (both yyyy-MM-dd). */
    suspend fun wrappedRange(context: Context, from: String, to: String, year: Int): WrappedSummary {
        val logs = habitLog(context).filter { it.date >= from && it.date <= to }
        val ws = writes(context).filter { it.date >= from && it.date <= to }
        val top = logs.groupingBy { it.habitId }.eachCount().maxByOrNull { it.value }
        val days = logs.map { it.date }.toSet()
        val (_, best) = streak(days)
        val words = ws.sumOf { w -> w.text.trim().split(Regex("\\s+")).count { it.isNotBlank() } }
        val totalDays = runCatching {
            java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(from), LocalDate.parse(to)).toInt() + 1
        }.getOrDefault(days.size)
        val dayPoints = logs.groupBy { it.date }.mapValues { e -> e.value.sumOf { it.points } }
        val bestDayEntry = dayPoints.maxByOrNull { it.value }
        return WrappedSummary(
            year = year,
            habitPoints = logs.sumOf { it.points },
            habitCount = logs.size,
            topHabitId = top?.key ?: "",
            topHabitCount = top?.value ?: 0,
            activeDays = days.size,
            bestStreak = best,
            journalCount = ws.count { it.kind == "journal" },
            gratitudeCount = ws.count { it.kind == "gratitude" },
            words = words,
            missedDays = (totalDays - days.size).coerceAtLeast(0),
            bestDay = bestDayEntry?.key ?: "",
            bestDayPoints = bestDayEntry?.value ?: 0
        )
    }

    /** Best-effort copy of the year summary in Firestore (users/{uid}/wrapped/{year}). */
    suspend fun saveWrapped(context: Context, s: WrappedSummary) {
        val uid = AuthRepo.currentUser()?.uid ?: return
        val data = mapOf(
            "year" to s.year,
            "habitPoints" to s.habitPoints,
            "habitCount" to s.habitCount,
            "topHabit" to s.topHabitId,
            "topHabitCount" to s.topHabitCount,
            "activeDays" to s.activeDays,
            "bestStreak" to s.bestStreak,
            "journalCount" to s.journalCount,
            "gratitudeCount" to s.gratitudeCount,
            "words" to s.words,
            "updatedAt" to System.currentTimeMillis()
        )
        try {
            withTimeout(TIMEOUT_MS) {
                FirebaseFirestore.getInstance().collection("users").document(uid)
                    .collection("wrapped").document(s.year.toString()).set(data).await()
            }
        } catch (_: Exception) {
        }
    }

    // ---------- Habit requests (custom habits) ----------

    data class HabitRequest(
        val id: String,
        val uid: String,
        val email: String,
        val title: String,
        val description: String,
        val status: String,
        val adminNote: String,
        val habitId: String,
        val createdAt: Long
    )

    fun requestFromDoc(doc: com.google.firebase.firestore.DocumentSnapshot): HabitRequest = HabitRequest(
        id = doc.id,
        uid = doc.getString("uid") ?: "",
        email = doc.getString("email") ?: "",
        title = doc.getString("title") ?: "",
        description = doc.getString("description") ?: "",
        status = doc.getString("status") ?: "pending",
        adminNote = doc.getString("adminNote") ?: "",
        habitId = doc.getString("habitId") ?: "",
        createdAt = doc.getLong("createdAt") ?: 0L
    )

    /** Sends "my habit is not in the list" to the admin. Returns an error text or null. */
    suspend fun submitHabitRequest(context: Context, title: String, description: String): String? {
        val user = AuthRepo.currentUser() ?: return "Sign in first."
        val cleanTitle = title.trim().replace(Regex("\\s+"), " ").take(40)
        val cleanDesc = description.trim().take(300)
        if (cleanTitle.length < 2) return "Type the habit name first."
        val data = mapOf(
            "uid" to user.uid,
            "email" to (user.email ?: ""),
            "title" to cleanTitle,
            "description" to cleanDesc,
            "status" to "pending",
            "createdAt" to System.currentTimeMillis()
        )
        return try {
            withTimeout(TIMEOUT_MS) {
                FirebaseFirestore.getInstance().collection("habitRequests").add(data).await()
            }
            recordEvent(context, "habit_requested", cleanTitle)
            null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            "Could not send the request. Check your internet and try again."
        }
    }

    /** The signed-in user's own requests, newest first. */
    suspend fun myHabitRequests(): List<HabitRequest> {
        val uid = AuthRepo.currentUser()?.uid ?: return emptyList()
        return try {
            val snap = withTimeout(TIMEOUT_MS) {
                FirebaseFirestore.getInstance().collection("habitRequests")
                    .whereEqualTo("uid", uid).limit(20).get().await()
            }
            snap.documents.map { requestFromDoc(it) }.sortedByDescending { it.createdAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    // ---------- Upload local changes to Firestore ----------

    private suspend fun setDoc(
        ref: com.google.firebase.firestore.DocumentReference,
        data: Map<String, Any>
    ): Boolean = try {
        withTimeout(TIMEOUT_MS) { ref.set(data).await() }
        true
    } catch (_: TimeoutCancellationException) {
        false
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    private suspend fun deleteDocs(ref: com.google.firebase.firestore.CollectionReference): Boolean {
        while (true) {
            val snap = try {
                withTimeout(TIMEOUT_MS) { ref.limit(400).get().await() }
            } catch (_: TimeoutCancellationException) {
                return false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return false
            }
            if (snap.isEmpty) return true
            val batch = FirebaseFirestore.getInstance().batch()
            snap.documents.forEach { batch.delete(it.reference) }
            val ok = try {
                withTimeout(TIMEOUT_MS) { batch.commit().await() }
                true
            } catch (_: TimeoutCancellationException) {
                false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            if (!ok) return false
            if (snap.size() < 400) return true
        }
    }

    /** Sends pending events, habit log entries and saved words to Firestore. */
    suspend fun flush(context: Context) {
        flushMutex.withLock {
            val uid = AuthRepo.currentUser()?.uid ?: return
            if (consentAt(context) <= 0L) return
            val prefs = runCatching { context.dataStore.data.first() }.getOrNull() ?: return
            val db = FirebaseFirestore.getInstance()
            val userRef = db.collection("users").document(uid)

            // Events
            val pending = prefs[Keys.PENDING_EVENTS] ?: emptySet()
            val sentEvents = mutableSetOf<String>()
            for (raw in pending.take(FLUSH_BATCH)) {
                val o = runCatching { JSONObject(raw) }.getOrNull() ?: continue
                val id = o.optString("id")
                if (!isValidId(id)) continue
                val data = mapOf(
                    "type" to o.optString("type").take(40),
                    "detail" to o.optString("detail").take(120),
                    "date" to o.optString("date").take(10),
                    "at" to o.optLong("at")
                )
                if (setDoc(userRef.collection("events").document(id), data)) sentEvents.add(raw)
            }

            // Habit log
            val logSet = prefs[Keys.HABIT_LOG] ?: emptySet()
            val newLog = logSet.toMutableSet()
            var changedLog = false
            var tried = 0
            for (raw in logSet) {
                if (tried >= FLUSH_BATCH) break
                val entry = parseLog(raw) ?: continue
                if (entry.synced) continue
                tried++
                if (!isValidId(entry.id)) continue
                val data = mapOf(
                    "habitId" to entry.habitId.take(60),
                    "date" to entry.date.take(10),
                    "points" to entry.points,
                    "at" to entry.at
                )
                if (setDoc(userRef.collection("habitLog").document(entry.id), data)) {
                    val o = runCatching { JSONObject(raw) }.getOrNull() ?: continue
                    o.put("synced", true)
                    newLog.remove(raw)
                    newLog.add(o.toString())
                    changedLog = true
                }
            }

            // Journal and gratitude words
            val writeSet = prefs[Keys.WRITE_ENTRIES] ?: emptySet()
            val newWrites = writeSet.toMutableSet()
            var changedWrites = false
            tried = 0
            for (raw in writeSet) {
                if (tried >= FLUSH_BATCH) break
                val entry = parseWrite(raw) ?: continue
                if (entry.synced) continue
                tried++
                if (!isValidId(entry.id)) continue
                val data = mapOf(
                    "kind" to entry.kind,
                    "text" to entry.text.take(5000),
                    "date" to entry.date.take(10),
                    "at" to entry.at
                )
                if (setDoc(userRef.collection("writes").document(entry.id), data)) {
                    val o = runCatching { JSONObject(raw) }.getOrNull() ?: continue
                    o.put("synced", true)
                    newWrites.remove(raw)
                    newWrites.add(o.toString())
                    changedWrites = true
                }
            }

            if (sentEvents.isNotEmpty() || changedLog || changedWrites) {
                runCatching {
                    context.dataStore.edit { p ->
                        if (sentEvents.isNotEmpty()) p[Keys.PENDING_EVENTS] = (p[Keys.PENDING_EVENTS] ?: emptySet()) - sentEvents
                        if (changedLog) p[Keys.HABIT_LOG] = newLog
                        if (changedWrites) p[Keys.WRITE_ENTRIES] = newWrites
                    }
                }
            }
        }
    }

    // ---------- Account data export and deletion ----------

    /** All saved data as pretty JSON text, for the "Export my data" button. */
    suspend fun exportJson(context: Context): String {
        val prefs = context.dataStore.data.first()
        val root = JSONObject()
        root.put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(Date()))
        root.put("account", AuthRepo.currentUser()?.email ?: "")
        root.put("profile", JSONObject().put("name", prefs[Keys.NAME] ?: "").put("dob", prefs[Keys.DOB] ?: ""))
        root.put("onboarding", JSONObject()
            .put("goal", prefs[Keys.GOAL] ?: "")
            .put("wake", prefs[Keys.WAKE_TIME] ?: "")
            .put("sleep", prefs[Keys.SLEEP_TIME] ?: ""))
        root.put("tokens", MinutesRepo.tokens.value)
        root.put("screenMinutes", MinutesRepo.screenMinutes.value)
        root.put("age13", prefs[Keys.AGE_13] ?: false)
        root.put("blockedApps", JSONArray((prefs[Keys.BLOCKED] ?: emptySet()).sorted()))
        root.put("consentAt", prefs[Keys.CONSENT_AT] ?: 0L)
        root.put("reminderTime", prefs[Keys.REMINDER_TIME] ?: "")
        root.put("monthHabits", JSONObject(monthHabitsJson(monthHabits(context))))
        root.put("doneDays", JSONArray((prefs[Keys.DONE_DAYS] ?: emptySet()).sorted()))
        val habitDays = JSONObject()
        prefs.asMap().entries.forEach { (key, value) ->
            val name = key.name
            if (name.startsWith("habit_last_") && value is String) {
                habitDays.put(name.removePrefix("habit_last_"), value)
            }
        }
        root.put("habitDays", habitDays)

        val log = JSONArray()
        habitLog(context).forEach {
            log.put(JSONObject().put("habitId", it.habitId).put("date", it.date).put("points", it.points).put("at", it.at))
        }
        root.put("habitLog", log)

        val ws = JSONArray()
        writes(context).forEach {
            ws.put(JSONObject().put("kind", it.kind).put("date", it.date).put("text", it.text).put("at", it.at))
        }
        root.put("writes", ws)

        val events = JSONArray()
        val uid = AuthRepo.currentUser()?.uid
        val remote = if (uid != null) {
            runCatching {
                withTimeout(TIMEOUT_MS) {
                    FirebaseFirestore.getInstance().collection("users").document(uid)
                        .collection("events").orderBy("at").limit(2000).get().await()
                }
            }.getOrNull()
        } else null
        if (remote != null && !remote.isEmpty) {
            remote.documents.forEach { d ->
                events.put(
                    JSONObject().put("type", d.getString("type") ?: "")
                        .put("detail", d.getString("detail") ?: "")
                        .put("date", d.getString("date") ?: "")
                        .put("at", d.getLong("at") ?: 0L)
                )
            }
        } else {
            (prefs[Keys.PENDING_EVENTS] ?: emptySet()).forEach { raw ->
                runCatching { events.put(JSONObject(raw)) }
            }
        }
        root.put("events", events)
        return root.toString(2)
    }

    /** Uploads a full JSON backup of this user's data to their account. Returns an error text or null. */
    suspend fun backupToCloud(context: Context): String? {
        val uid = AuthRepo.currentUser()?.uid ?: return "Sign in first."
        return try {
            val json = exportJson(context)
            withTimeout(TIMEOUT_MS * 4) {
                FirebaseFirestore.getInstance().collection("users").document(uid)
                    .collection("backup").document("data")
                    .set(mapOf("json" to json, "at" to System.currentTimeMillis())).await()
            }
            recordEvent(context, "cloud_backup")
            null
        } catch (_: Exception) {
            "Could not back up. Check your internet and try again."
        }
    }

    /** Downloads the cloud backup JSON. Returns it, or null if none or on error. */
    suspend fun cloudBackupJson(context: Context): String? {
        val uid = AuthRepo.currentUser()?.uid ?: return null
        return try {
            withTimeout(TIMEOUT_MS * 4) {
                FirebaseFirestore.getInstance().collection("users").document(uid)
                    .collection("backup").document("data").get().await()
                    .getString("json")
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Restores the latest cloud backup into this phone's local data. */
    suspend fun restoreCloudBackup(context: Context): String? {
        val json = cloudBackupJson(context) ?: return "No cloud backup found."
        return try {
            val root = JSONObject(json)
            val profile = root.optJSONObject("profile")
            val onboarding = root.optJSONObject("onboarding")
            val months = parseMonthHabits(root.optJSONObject("monthHabits")?.toString())
            val blocked = root.optJSONArray("blockedApps")?.let { arr ->
                (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }.toSet()
            } ?: emptySet()
            val done = root.optJSONArray("doneDays")?.let { arr ->
                (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { dateRegex.matches(it) } }.toSet()
            } ?: emptySet()
            val log = root.optJSONArray("habitLog")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val habitId = o.optString("habitId")
                    if (!isValidId(habitId)) return@mapNotNull null
                    JSONObject()
                        .put("id", UUID.randomUUID().toString())
                        .put("habitId", habitId)
                        .put("date", o.optString("date").take(10))
                        .put("points", o.optInt("points").coerceAtLeast(0))
                        .put("at", o.optLong("at"))
                        .put("synced", false)
                        .toString()
                }.toSet()
            } ?: emptySet()
            val writes = root.optJSONArray("writes")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val kind = if (o.optString("kind") == "gratitude") "gratitude" else "journal"
                    JSONObject()
                        .put("id", UUID.randomUUID().toString())
                        .put("kind", kind)
                        .put("text", o.optString("text").take(5000))
                        .put("date", o.optString("date").take(10))
                        .put("at", o.optLong("at"))
                        .put("synced", false)
                        .toString()
                }.toSet()
            } ?: emptySet()
            val habitDays = root.optJSONObject("habitDays")
            context.dataStore.edit { p ->
                profile?.let {
                    p[Keys.NAME] = it.optString("name").take(40)
                    val dob = it.optString("dob").take(10)
                    if (validDob(dob)) p[Keys.DOB] = dob
                }
                onboarding?.let {
                    p[Keys.GOAL] = it.optString("goal").take(40)
                    p[Keys.WAKE_TIME] = it.optString("wake").take(5)
                    p[Keys.SLEEP_TIME] = it.optString("sleep").take(5)
                }
                val age13 = root.optBoolean("age13", p[Keys.AGE_13] ?: false)
                p[Keys.AGE_13] = age13
                p[Keys.BLOCKED] = blocked
                p[Keys.CONSENT_AT] = root.optLong("consentAt", p[Keys.CONSENT_AT] ?: System.currentTimeMillis())
                p[Keys.REMINDER_TIME] = "08:00"
                p[Keys.REMINDER_IGNORED] = 0
                p[Keys.MONTH_HABITS] = monthHabitsJson(months)
                p[Keys.DONE_DAYS] = done
                p[Keys.HABIT_LOG] = log
                p[Keys.WRITE_ENTRIES] = writes
                if (habitDays != null) {
                    val existing = p.asMap().keys.map { it.name }.filter { it.startsWith("habit_last_") }
                    existing.forEach { name -> p.remove(androidx.datastore.preferences.core.stringPreferencesKey(name)) }
                    habitDays.keys().forEach { id ->
                        if (isValidId(id)) p[Keys.habitLast(id)] = habitDays.optString(id).take(10)
                    }
                }
            }
            MinutesRepo.setTokens(root.optInt("tokens", MinutesRepo.tokens.value).coerceIn(0, MinutesRepo.MAX_TOKENS))
            MinutesRepo.setScreenMinutes(root.optInt("screenMinutes", MinutesRepo.screenMinutes.value).coerceAtLeast(0))
            LokiNotificationScheduler.scheduleNext(context)
            LockWidget.updateAll(context)
            recordEvent(context, "cloud_restore")
            SyncManager.nudge()
            "Restored from your cloud backup."
        } catch (_: Exception) {
            "Could not restore the backup. Check your internet and try again."
        }
    }

    /** A simple CSV of habit history and writing entries, for spreadsheets. */
    suspend fun exportCsv(context: Context): String {
        fun esc(s: String): String = "\"" + s.replace("\"", "\"\"") + "\""
        val sb = StringBuilder()
        sb.append("type,date,habitId,kind,points,text,at\n")
        habitLog(context).forEach { l ->
            sb.append("habit,").append(l.date).append(',').append(l.habitId).append(",,")
                .append(l.points).append(",,").append(l.at).append('\n')
        }
        writes(context).forEach { w ->
            sb.append("write,").append(w.date).append(",,").append(w.kind).append(",,")
                .append(esc(w.text)).append(',').append(w.at).append('\n')
        }
        return sb.toString()
    }

    /** Deletes all of a user's Firestore data: subcollections first, then the record. */
    suspend fun deleteUserCloudData(uid: String) {
        val db = FirebaseFirestore.getInstance()
        val userRef = db.collection("users").document(uid)
        for (sub in listOf("events", "writes", "habitLog", "wrapped", "backup")) {
            deleteDocs(userRef.collection(sub))
        }
        // This user's phones: remove them from the install list.
        runCatching {
            withTimeout(TIMEOUT_MS) {
                val snap = db.collection("installs").whereEqualTo("uid", uid).get().await()
                val batch = db.batch()
                snap.documents.forEach { batch.delete(it.reference) }
                if (!snap.isEmpty) batch.commit().await()
            }
        }
        runCatching { withTimeout(TIMEOUT_MS) { userRef.delete().await() } }
    }

    // ---------- Installs (admin overview only) ----------

    /**
     * Saves this phone in the shared "installs" list so the admin can see how many
     * phones have the app, who uses it and when each phone was last open.
     * One document per phone (random install id kept on the phone).
     */
    suspend fun registerInstall(context: Context) {
        val user = AuthRepo.currentUser() ?: return
        val prefs = runCatching { context.dataStore.data.first() }.getOrNull() ?: return
        val id = prefs[Keys.INSTALL_ID]?.takeIf { isValidId(it) }
            ?: UUID.randomUUID().toString().also { newId ->
                runCatching { context.dataStore.edit { it[Keys.INSTALL_ID] = newId } }
            }
        val version = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        }.getOrDefault("").orEmpty().take(12)
        val now = System.currentTimeMillis()
        val first = prefs[Keys.INSTALL_FIRST] ?: now
        if (prefs[Keys.INSTALL_FIRST] == null) {
            runCatching { context.dataStore.edit { it[Keys.INSTALL_FIRST] = now } }
        }
        val data = mutableMapOf<String, Any>(
            "uid" to user.uid,
            "email" to (user.email ?: "").take(120),
            "name" to (prefs[Keys.NAME] ?: "").take(40),
            "model" to "${Build.MANUFACTURER.orEmpty()} ${Build.MODEL.orEmpty()}".trim().take(60),
            "android" to Build.VERSION.SDK_INT,
            "appVersion" to version,
            "firstSeenAt" to first,
            "lastSeenAt" to now
        )
        try {
            withTimeout(TIMEOUT_MS) {
                FirebaseFirestore.getInstance().collection("installs").document(id)
                    .set(data, com.google.firebase.firestore.SetOptions.merge()).await()
            }
        } catch (_: Exception) {
        }
    }

    /** Removes the signed-in user's local saved data from this phone. */
    suspend fun clearLocal(context: Context) {
        runCatching {
            context.dataStore.edit { p ->
                listOf(
                    Keys.NAME, Keys.DOB, Keys.CONSENT_AT, Keys.BDAY_ACK_YEAR,
                    Keys.MONTH_HABITS, Keys.REMINDER_TIME, Keys.CUSTOM_HABITS,
                    Keys.PENDING_EVENTS, Keys.HABIT_LOG, Keys.WRITE_ENTRIES, Keys.DONE_DAYS,
                    Keys.GOAL, Keys.WAKE_TIME, Keys.SLEEP_TIME, Keys.STREAK_FREEZES,
                    Keys.STREAK_FREEZE_AWARD_LEVEL, Keys.APP_OPENS, Keys.APP_OPEN_HOURS,
                    Keys.REMINDER_TAPS, Keys.STARTER_PACKS_AWARDED, Keys.REMINDER_TONE_STATS,
                    Keys.REMINDER_LAST_TONE, Keys.REMINDER_IGNORED, Keys.REMINDER_RECENT_LINES,
                    Keys.HABIT_BRAIN_ENABLED, Keys.HABIT_BRAIN_STATE,
                    Keys.MISSIONS_CLAIMED, Keys.GROUP_CODE, Keys.QUICK_MISSIONS_CLAIMED,
                    Keys.EMERGENCY_UNLOCK_DAY, Keys.POINTS_LEDGER, Keys.PHOTO_STATS,
                    Keys.SYNCED_TOKENS, Keys.SYNCED_SCREEN
                ).forEach { p.remove(it) }
            }
        }
        AnalyticsRepo.setEnabled(context, false)
        HabitRepo.clearCustom()
        LokiNotificationScheduler.cancel(context)
    }
}
