package com.lockitall.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.lockitall.app.util.await
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps the signed-in user's scrn points, screen time and block list in their
 * private Firestore record (users/{uid}). On sign-in the phone takes the saved
 * values; after that every change on the phone is written back.
 */
object SyncManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false

    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        scope.launch {
            var userJob: Job? = null
            AuthRepo.userFlow.collect { user ->
                userJob?.cancel()
                userJob = if (user == null) null else scope.launch { syncUser(app, user.uid) }
            }
        }
    }

    private fun record(uid: String) =
        FirebaseFirestore.getInstance().collection("users").document(uid)

    private data class State(val tokens: Int, val screenMinutes: Int, val blocked: Set<String>)

    private suspend fun syncUser(app: Context, uid: String) {
        val ref = record(uid)
        val snap = try {
            ref.get().await()
        } catch (_: Exception) {
            return // Offline or failed: keep working from the phone only.
        }
        var pushed: State
        if (snap.exists()) {
            val remoteTokens = when {
                snap.contains("tokens") -> (snap.getLong("tokens") ?: 0L).toInt().coerceAtLeast(0)
                // Old record: the balance was saved in whole minutes.
                snap.contains("minutes") -> (snap.getLong("minutes") ?: 0L).toInt().coerceAtLeast(0) *
                    MinutesRepo.TOKENS_PER_MINUTE
                else -> 0
            }
            val remoteScreen = (snap.getLong("screenMinutes") ?: 0L).toInt().coerceAtLeast(0)
            val remoteBlocked = (snap.get("blockedApps") as? List<*>)
                ?.filterIsInstance<String>()?.toSet() ?: emptySet()
            pushed = State(remoteTokens, remoteScreen, remoteBlocked)
            if (remoteTokens != MinutesRepo.tokens.value) MinutesRepo.setTokens(remoteTokens)
            if (remoteScreen != MinutesRepo.screenMinutes.value) MinutesRepo.setScreenMinutes(remoteScreen)
            app.dataStore.edit { it[Keys.BLOCKED] = remoteBlocked }
            if (!snap.contains("tokens") || !snap.contains("screenMinutes")) {
                writeState(ref, State(remoteTokens, remoteScreen, remoteBlocked))
            }
        } else {
            val tokens = MinutesRepo.tokens.value
            val screen = MinutesRepo.screenMinutes.value
            val blocked = app.dataStore.data.first()[Keys.BLOCKED] ?: emptySet()
            pushed = State(tokens, screen, blocked)
            writeState(ref, pushed)
        }

        // Push later changes from the phone, a moment after they settle.
        combine(
            MinutesRepo.tokens,
            MinutesRepo.screenMinutes,
            app.dataStore.data.map { it[Keys.BLOCKED] ?: emptySet() }
        ) { tokens, screen, blocked -> State(tokens, screen, blocked) }
            .debounce(700)
            .collect { current ->
                if (current != pushed) {
                    writeState(ref, current)
                    pushed = current
                }
            }
    }

    private suspend fun writeState(ref: com.google.firebase.firestore.DocumentReference, state: State) {
        try {
            ref.set(data(state)).await()
        } catch (_: Exception) {
            // Older security rules do not allow screenMinutes yet. Keep account sync working.
            runCatching { ref.set(legacyData(state.tokens, state.blocked)).await() }
        }
    }

    private fun data(state: State): Map<String, Any> = mapOf(
        "tokens" to state.tokens.coerceAtLeast(0),
        "screenMinutes" to state.screenMinutes.coerceAtLeast(0),
        "blockedApps" to state.blocked.sorted(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun legacyData(tokens: Int, blocked: Set<String>): Map<String, Any> = mapOf(
        "tokens" to tokens.coerceAtLeast(0),
        "blockedApps" to blocked.sorted(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
