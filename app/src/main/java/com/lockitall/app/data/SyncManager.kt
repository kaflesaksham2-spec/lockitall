package com.lockitall.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.lockitall.app.util.await
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/** What the account record is doing right now, shown in the app header. */
enum class SyncStatus { SIGNED_OUT, SYNCING, SYNCED, OFFLINE }

/**
 * Keeps the signed-in user's important data in their private Firestore record
 * (users/{uid}): scrn points, screen time, block list, 13+ setting, goals,
 * profile (name, birthday), consent time, chosen habits for each month, daily
 * reminder time, and the days each habit task paid out.
 *
 * On sign-in the phone takes the saved record. After that every change on the
 * phone is written straight away. If the phone is offline, the status says so
 * and the app retries until the record matches. Events, journal words and the
 * habit log go to subcollections through [UserData.flush].
 */
object SyncManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false
    private var appContext: Context? = null

    private val _status = MutableStateFlow(SyncStatus.SIGNED_OUT)
    val status: StateFlow<SyncStatus> = _status

    private val flushTrigger = MutableStateFlow(0)

    private const val TIMEOUT_MS = 8_000L
    private const val RETRY_MS = 8_000L

    private val dateRegex = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    private val monthRegex = Regex("^[0-9]{4}-(0[1-9]|1[0-2])$")

    /** Ask to upload pending events, words and habit log soon. */
    fun nudge() {
        flushTrigger.value = flushTrigger.value + 1
    }

    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        appContext = app
        scope.launch {
            var userJob: Job? = null
            AuthRepo.userFlow.collect { user ->
                userJob?.cancel()
                if (user == null) {
                    _status.value = SyncStatus.SIGNED_OUT
                    userJob = null
                } else {
                    userJob = scope.launch { syncUser(app, user) }
                }
            }
        }
        scope.launch {
            flushTrigger.debounce(400).collectLatest {
                runCatching { UserData.flush(app) }
            }
        }
    }

    private fun record(uid: String): DocumentReference =
        FirebaseFirestore.getInstance().collection("users").document(uid)

    private data class State(
        val tokens: Int,
        val screenMinutes: Int,
        val blocked: Set<String>,
        val age13: Boolean,
        val pushupGoal: Int,
        val stepsGoal: Int,
        val habitDays: Map<String, String>,
        val email: String,
        val name: String,
        val dob: String,
        val consentAt: Long,
        val monthHabits: Map<String, List<String>>,
        val reminderTime: String
    )

    private fun habitDaysFromPrefs(prefs: Preferences): Map<String, String> =
        prefs.asMap().entries.mapNotNull { (prefKey, value) ->
            val full = prefKey.name
            if (!full.startsWith("habit_last_")) return@mapNotNull null
            val id = full.removePrefix("habit_last_")
            val day = value as? String ?: return@mapNotNull null
            if (UserData.isValidId(id) && dateRegex.matches(day)) id to day else null
        }.toMap().toSortedMap()

    private fun fromPrefs(prefs: Preferences, tokens: Int, screen: Int, email: String): State = State(
        tokens = tokens,
        screenMinutes = screen,
        blocked = prefs[Keys.BLOCKED] ?: emptySet(),
        age13 = prefs[Keys.AGE_13] ?: false,
        pushupGoal = prefs[Keys.PUSHUP_GOAL] ?: HabitRepo.PUSHUP_DEFAULT_GOAL,
        stepsGoal = prefs[Keys.STEPS_GOAL] ?: HabitRepo.STEPS_DEFAULT_GOAL,
        habitDays = habitDaysFromPrefs(prefs),
        email = email.take(120),
        name = prefs[Keys.NAME] ?: "",
        dob = prefs[Keys.DOB] ?: "",
        consentAt = prefs[Keys.CONSENT_AT] ?: 0L,
        monthHabits = UserData.parseMonthHabits(prefs[Keys.MONTH_HABITS]),
        reminderTime = prefs[Keys.REMINDER_TIME] ?: ""
    )

    private suspend fun loadRemote(ref: DocumentReference): DocumentSnapshot? {
        while (true) {
            try {
                _status.value = SyncStatus.SYNCING
                return withTimeout(TIMEOUT_MS) { ref.get().await() }
            } catch (_: TimeoutCancellationException) {
                _status.value = SyncStatus.OFFLINE
                delay(RETRY_MS)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _status.value = SyncStatus.OFFLINE
                delay(RETRY_MS)
            }
        }
    }

    private fun parseRemoteDays(snap: DocumentSnapshot): Map<String, String> =
        (snap.get("habitDays") as? Map<*, *>)
            ?.mapNotNull { (key, value) ->
                val id = key as? String
                val day = value as? String
                if (id != null && day != null && UserData.isValidId(id) && dateRegex.matches(day)) id to day else null
            }?.toMap() ?: emptyMap()

    private fun parseRemoteMonths(snap: DocumentSnapshot): Map<String, List<String>> {
        val raw = snap.get("monthHabits") as? Map<*, *> ?: return emptyMap()
        val out = LinkedHashMap<String, List<String>>()
        for ((key, value) in raw) {
            val month = key as? String ?: continue
            if (!monthRegex.matches(month)) continue
            val ids = (value as? List<*>)?.filterIsInstance<String>()
                ?.filter { UserData.isValidId(it) }?.distinct()?.take(UserData.MAX_MONTH_HABITS) ?: emptyList()
            out[month] = ids
            if (out.size >= 24) break
        }
        return out
    }

    private suspend fun syncUser(app: Context, user: FirebaseUser) {
        val uid = user.uid
        val email = user.email ?: ""
        MinutesRepo.whenLoaded()
        val ref = record(uid)
        _status.value = SyncStatus.SYNCING

        // Keep trying quietly while offline so the local changes are not lost.
        val snap = loadRemote(ref) ?: return

        val localPrefs = runCatching { app.dataStore.data.first() }.getOrNull()
        val local = localPrefs?.let {
            fromPrefs(it, MinutesRepo.tokens.value, MinutesRepo.screenMinutes.value, email)
        }
        // Two-phone guard: if this phone changed points or screen time since the last
        // synced copy, keep the phone's balance and push it instead of overwriting it.
        val localChanged = local != null && CoachEngine.localBalanceChanged(
            MinutesRepo.tokens.value,
            localPrefs?.get(Keys.SYNCED_TOKENS),
            MinutesRepo.screenMinutes.value,
            localPrefs?.get(Keys.SYNCED_SCREEN)
        )

        var pushed: State
        if (snap.exists()) {
            val remoteTokens = when {
                snap.contains("tokens") -> (snap.getLong("tokens") ?: 0L).toInt().coerceIn(0, MinutesRepo.MAX_TOKENS)
                // Old record: the balance was saved in whole minutes.
                snap.contains("minutes") ->
                    ((snap.getLong("minutes") ?: 0L).toInt().coerceAtLeast(0) * MinutesRepo.TOKENS_PER_MINUTE)
                        .coerceAtMost(MinutesRepo.MAX_TOKENS)
                else -> 0
            }
            val remoteScreen = (snap.getLong("screenMinutes") ?: 0L).toInt().coerceAtLeast(0)
            val remoteBlocked = (snap.get("blockedApps") as? List<*>)
                ?.filterIsInstance<String>()?.toSet() ?: emptySet()
            val remoteAge = if (snap.contains("age13")) {
                snap.getBoolean("age13") ?: false
            } else {
                local?.age13 ?: false
            }
            val remotePushupGoal = if (snap.contains("pushupGoal")) {
                (snap.getLong("pushupGoal") ?: HabitRepo.PUSHUP_DEFAULT_GOAL.toLong()).toInt()
                    .coerceIn(1, 1000)
            } else {
                local?.pushupGoal ?: HabitRepo.PUSHUP_DEFAULT_GOAL
            }
            val remoteStepsGoal = if (snap.contains("stepsGoal")) {
                (snap.getLong("stepsGoal") ?: HabitRepo.STEPS_DEFAULT_GOAL.toLong()).toInt()
                    .coerceIn(1000, 100000)
            } else {
                local?.stepsGoal ?: HabitRepo.STEPS_DEFAULT_GOAL
            }
            val remoteDays = parseRemoteDays(snap)
            val remoteEmail = snap.getString("email")?.takeIf { it.isNotBlank() } ?: email
            val remoteName = snap.getString("name")?.take(40) ?: local?.name ?: ""
            val remoteDob = snap.getString("dob")?.take(10) ?: local?.dob ?: ""
            val remoteConsent = if (snap.contains("consentAt")) (snap.getLong("consentAt") ?: 0L) else (local?.consentAt ?: 0L)
            val remoteMonths = if (snap.contains("monthHabits")) parseRemoteMonths(snap) else (local?.monthHabits ?: emptyMap())
            val remoteReminder = snap.getString("reminderTime")?.take(5) ?: local?.reminderTime ?: ""

            val useTokens = if (localChanged) MinutesRepo.tokens.value else remoteTokens
            val useScreen = if (localChanged) MinutesRepo.screenMinutes.value else remoteScreen
            if (!localChanged && remoteTokens != MinutesRepo.tokens.value) MinutesRepo.setTokens(remoteTokens)
            if (!localChanged && remoteScreen != MinutesRepo.screenMinutes.value) MinutesRepo.setScreenMinutes(remoteScreen)
            app.dataStore.edit { p ->
                p[Keys.BLOCKED] = remoteBlocked
                p[Keys.AGE_13] = remoteAge
                p[Keys.PUSHUP_GOAL] = remotePushupGoal
                p[Keys.STEPS_GOAL] = remoteStepsGoal
                p[Keys.NAME] = remoteName
                p[Keys.DOB] = remoteDob
                p[Keys.CONSENT_AT] = remoteConsent
                p[Keys.REMINDER_TIME] = remoteReminder
                p[Keys.MONTH_HABITS] = UserData.monthHabitsJson(remoteMonths)
                // Habit days: replace every habit_last_* date with the remote set.
                val keysToRemove = p.asMap().keys
                    .map { it.name }
                    .filter { it.startsWith("habit_last_") && it != "habit_last_pushups_paid" }
                keysToRemove.forEach { name ->
                    val id = name.removePrefix("habit_last_")
                    if (!remoteDays.containsKey(id)) {
                        p.remove(androidx.datastore.preferences.core.stringPreferencesKey(name))
                    }
                }
                remoteDays.forEach { (id, day) -> p[Keys.habitLast(id)] = day }
            }
            pushed = State(
                tokens = useTokens,
                screenMinutes = useScreen,
                blocked = remoteBlocked,
                age13 = remoteAge,
                pushupGoal = remotePushupGoal,
                stepsGoal = remoteStepsGoal,
                habitDays = remoteDays,
                email = remoteEmail,
                name = remoteName,
                dob = remoteDob,
                consentAt = remoteConsent,
                monthHabits = remoteMonths,
                reminderTime = remoteReminder
            )

            // Fill in fields that older records did not have.
            val complete = listOf(
                "age13", "pushupGoal", "stepsGoal", "habitDays",
                "email", "name", "dob", "consentAt", "monthHabits", "reminderTime"
            ).all { snap.contains(it) }
            if (!complete || localChanged) {
                val ok = writeState(ref, pushed)
                _status.value = if (ok) SyncStatus.SYNCED else SyncStatus.OFFLINE
            } else {
                // Remote balance was applied cleanly: remember it as the synced copy.
                markSynced(pushed.tokens, pushed.screenMinutes)
                _status.value = SyncStatus.SYNCED
            }
        } else {
            val initial = local ?: State(
                tokens = MinutesRepo.tokens.value,
                screenMinutes = MinutesRepo.screenMinutes.value,
                blocked = emptySet(),
                age13 = false,
                pushupGoal = HabitRepo.PUSHUP_DEFAULT_GOAL,
                stepsGoal = HabitRepo.STEPS_DEFAULT_GOAL,
                habitDays = emptyMap(),
                email = email.take(120),
                name = "",
                dob = "",
                consentAt = 0L,
                monthHabits = emptyMap(),
                reminderTime = ""
            )
            pushed = initial
            val ok = writeState(ref, initial)
            _status.value = if (ok) SyncStatus.SYNCED else SyncStatus.OFFLINE
        }

        // Upload anything saved while offline.
        launchFlush(app)

        // Push every later change from the phone, a moment after it settles.
        coroutineScope {
            var lastKnown: State? = null
            var lastPushed: State = pushed

            launch {
                combine(
                    MinutesRepo.tokens,
                    MinutesRepo.screenMinutes,
                    app.dataStore.data
                ) { tokens, screen, prefs -> fromPrefs(prefs, tokens, screen, email) }
                    .debounce(500)
                    .collect { current ->
                        lastKnown = current
                        if (current != lastPushed) {
                            _status.value = SyncStatus.SYNCING
                            val ok = writeState(ref, current)
                            if (ok) {
                                lastPushed = current
                                _status.value = SyncStatus.SYNCED
                            } else {
                                _status.value = SyncStatus.OFFLINE
                            }
                        }
                    }
            }

            // Retry anything that did not reach the server while offline.
            launch {
                while (true) {
                    delay(RETRY_MS)
                    val current = lastKnown
                    if (current != null && current != lastPushed) {
                        _status.value = SyncStatus.SYNCING
                        val ok = writeState(ref, current)
                        if (ok) {
                            lastPushed = current
                            _status.value = SyncStatus.SYNCED
                        } else {
                            _status.value = SyncStatus.OFFLINE
                        }
                    }
                    runCatching { UserData.flush(app) }
                }
            }
        }
    }

    private fun launchFlush(app: Context) {
        scope.launch { runCatching { UserData.flush(app) } }
    }

    private suspend fun writeState(ref: DocumentReference, state: State): Boolean {
        return try {
            withTimeout(TIMEOUT_MS) { ref.set(data(state)).await() }
            markSynced(state.tokens, state.screenMinutes)
            true
        } catch (_: TimeoutCancellationException) {
            false
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Older security rules do not allow the newer fields yet. Keep the core sync working.
            try {
                withTimeout(TIMEOUT_MS) { ref.set(legacyData(state.tokens, state.blocked)).await() }
                markSynced(state.tokens, null)
                true
            } catch (_: TimeoutCancellationException) {
                false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
        }
    }

    /** Remembers which balances are known to be on the server (local only, never uploaded). */
    private suspend fun markSynced(tokens: Int, screenMinutes: Int?) {
        val app = appContext ?: return
        runCatching {
            app.dataStore.edit { p ->
                p[Keys.SYNCED_TOKENS] = tokens
                if (screenMinutes != null) p[Keys.SYNCED_SCREEN] = screenMinutes
            }
        }
    }

    private fun data(state: State): Map<String, Any> = mapOf(
        "tokens" to state.tokens.coerceIn(0, MinutesRepo.MAX_TOKENS),
        "screenMinutes" to state.screenMinutes.coerceAtLeast(0),
        "blockedApps" to state.blocked.sorted(),
        "age13" to state.age13,
        "pushupGoal" to state.pushupGoal.coerceIn(1, 1000),
        "stepsGoal" to state.stepsGoal.coerceIn(1000, 100000),
        "habitDays" to state.habitDays.toSortedMap(),
        "email" to state.email.take(120),
        "name" to state.name.take(40),
        "dob" to state.dob.take(10),
        "consentAt" to state.consentAt,
        "monthHabits" to state.monthHabits.entries.take(24).associate { it.key to it.value.take(UserData.MAX_MONTH_HABITS) },
        "reminderTime" to state.reminderTime.take(5),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun legacyData(tokens: Int, blocked: Set<String>): Map<String, Any> = mapOf(
        "tokens" to tokens.coerceAtLeast(0),
        "blockedApps" to blocked.sorted(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
