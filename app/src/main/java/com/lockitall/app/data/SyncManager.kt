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
 * Keeps the signed-in user's minutes and block list in their private Firestore
 * record (users/{uid}). On sign-in the phone takes the saved values; after
 * that every change on the phone is written back.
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

    private suspend fun syncUser(app: Context, uid: String) {
        val ref = record(uid)
        val snap = try {
            ref.get().await()
        } catch (_: Exception) {
            return // Offline or failed: keep working from the phone only.
        }
        var pushed: Pair<Int, Set<String>>
        if (snap.exists()) {
            val remoteMinutes = (snap.getLong("minutes") ?: 0L).toInt().coerceAtLeast(0)
            val remoteBlocked = (snap.get("blockedApps") as? List<*>)
                ?.filterIsInstance<String>()?.toSet() ?: emptySet()
            pushed = remoteMinutes to remoteBlocked
            if (remoteMinutes != MinutesRepo.minutes.value) MinutesRepo.setMinutes(remoteMinutes)
            app.dataStore.edit { it[Keys.BLOCKED] = remoteBlocked }
        } else {
            val minutes = MinutesRepo.minutes.value
            val blocked = app.dataStore.data.first()[Keys.BLOCKED] ?: emptySet()
            pushed = minutes to blocked
            ref.set(data(minutes, blocked))
        }

        // Push later changes from the phone, a moment after they settle.
        combine(
            MinutesRepo.minutes,
            app.dataStore.data.map { it[Keys.BLOCKED] ?: emptySet() }
        ) { minutes, blocked -> minutes to blocked }
            .debounce(700)
            .collect { current ->
                if (current != pushed) {
                    ref.set(data(current.first, current.second))
                    pushed = current
                }
            }
    }

    private fun data(minutes: Int, blocked: Set<String>): Map<String, Any> = mapOf(
        "minutes" to minutes.coerceAtLeast(0),
        "blockedApps" to blocked.sorted(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
