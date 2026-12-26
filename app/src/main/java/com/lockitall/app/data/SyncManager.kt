package com.lockitall.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/** What the account record is doing right now, shown in the app header. */
enum class SyncStatus { SIGNED_OUT, SYNCING, SYNCED, OFFLINE }

/**
 * Keeps the signed-in user's important data in their private Firestore record
 * (users/{uid}): scrn points, screen time, block list, 13+ setting, goals and
 * the days each habit task paid out.
 *
 * On sign-in the phone takes the saved record. After that every change on the
 * phone is written straight away. If the phone is offline, the status says so
 * and the app retries until the record matches.
 */
object SyncManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false

    private val _status = MutableStateFlow(SyncStatus.SIGNED_OUT)
    val status: StateFlow<SyncStatus> = _status

    private const val TIMEOUT_MS = 8_000L
    private const val RETRY_MS = 8_000L

    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        scope.launch {
            var userJob: Job? = null
            AuthRepo.userFlow.collect { user ->
                userJob?.cancel()
                if (user == null) {
                    _status.value = SyncStatus.SIGNED_OUT
                    userJob = null
                } else {
                    userJob = scope.launch { syncUser(app, user.uid) }
                }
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
        val habitDays: Map<String, String>
    )

    private fun fromPrefs(prefs: Preferences, tokens: Int, screen: Int): State = State(
        tokens = tokens,
        screenMinutes = screen,
        blocked = prefs[Keys.BLOCKED] ?: emptySet(),
        age13 = prefs[Keys.AGE_13] ?: false,
        pushupGoal = prefs[Keys.PUSHUP_GOAL] ?: HabitRepo.PUSHUP_DEFAULT_GOAL,
        stepsGoal = prefs[Keys.STEPS_GOAL] ?: HabitRepo.STEPS_DEFAULT_GOAL,
        habitDays = Keys.HABIT_IDS.mapNotNull { id ->
            prefs[Keys.habitLast(id)]?.let { day -> id to day }
        }.toMap()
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

    private suspend fun syncUser(app: Context, uid: String) {
        MinutesRepo.whenLoaded()
        val ref = record(uid)
        _status.value = SyncStatus.SYNCING

        // Keep trying quietly while offline so the local changes are not lost.
        val snap = loadRemote(ref) ?: return

        val localPrefs = runCatching { app.dataStore.data.first() }.getOrNull()
        val local = localPrefs?.let {
            fromPrefs(it, MinutesRepo.tokens.value, MinutesRepo.screenMinutes.value)
        }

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
            val remoteDays = (snap.get("habitDays") as? Map<*, *>)
                ?.mapNotNull { (key, value) ->
                    val id = key as? String
                    val day = value as? String
                    if (id != null && day != null && day.isNotBlank() && id in Keys.HABIT_IDS) id to day else null
                }?.toMap() ?: emptyMap()

            if (remoteTokens != MinutesRepo.tokens.value) MinutesRepo.setTokens(remoteTokens)
            if (remoteScreen != MinutesRepo.screenMinutes.value) MinutesRepo.setScreenMinutes(remoteScreen)
            app.dataStore.edit { p ->
                p[Keys.BLOCKED] = remoteBlocked
                p[Keys.AGE_13] = remoteAge
                p[Keys.PUSHUP_GOAL] = remotePushupGoal
                p[Keys.STEPS_GOAL] = remoteStepsGoal
                Keys.HABIT_IDS.forEach { id ->
                    val day = remoteDays[id]
                    if (day == null) p.remove(Keys.habitLast(id)) else p[Keys.habitLast(id)] = day
                }
            }
            pushed = State(
                tokens = remoteTokens,
                screenMinutes = remoteScreen,
                blocked = remoteBlocked,
                age13 = remoteAge,
                pushupGoal = remotePushupGoal,
                stepsGoal = remoteStepsGoal,
                habitDays = remoteDays
            )

            // Fill in fields that older records did not have.
            val complete = snap.contains("age13") && snap.contains("pushupGoal") &&
                snap.contains("stepsGoal") && snap.contains("habitDays")
            if (!complete) {
                val ok = writeState(ref, pushed)
                _status.value = if (ok) SyncStatus.SYNCED else SyncStatus.OFFLINE
            } else {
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
                habitDays = emptyMap()
            )
            pushed = initial
            val ok = writeState(ref, initial)
            _status.value = if (ok) SyncStatus.SYNCED else SyncStatus.OFFLINE
        }

        // Push every later change from the phone, a moment after it settles.
        coroutineScope {
            var lastKnown: State? = null
            var lastPushed: State = pushed

            launch {
                combine(
                    MinutesRepo.tokens,
                    MinutesRepo.screenMinutes,
                    app.dataStore.data
                ) { tokens, screen, prefs -> fromPrefs(prefs, tokens, screen) }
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
                }
            }
        }
    }

    private suspend fun writeState(ref: DocumentReference, state: State): Boolean {
        return try {
            withTimeout(TIMEOUT_MS) { ref.set(data(state)).await() }
            true
        } catch (_: TimeoutCancellationException) {
            false
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Older security rules do not allow the newer fields yet. Keep the core sync working.
            try {
                withTimeout(TIMEOUT_MS) { ref.set(legacyData(state.tokens, state.blocked)).await() }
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

    private fun data(state: State): Map<String, Any> = mapOf(
        "tokens" to state.tokens.coerceIn(0, MinutesRepo.MAX_TOKENS),
        "screenMinutes" to state.screenMinutes.coerceAtLeast(0),
        "blockedApps" to state.blocked.sorted(),
        "age13" to state.age13,
        "pushupGoal" to state.pushupGoal.coerceIn(1, 1000),
        "stepsGoal" to state.stepsGoal.coerceIn(1000, 100000),
        "habitDays" to state.habitDays.toSortedMap(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun legacyData(tokens: Int, blocked: Set<String>): Map<String, Any> = mapOf(
        "tokens" to tokens.coerceAtLeast(0),
        "blockedApps" to blocked.sorted(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
