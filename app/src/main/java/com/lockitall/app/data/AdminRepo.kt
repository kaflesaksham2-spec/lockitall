package com.lockitall.app.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.lockitall.app.util.await
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import java.util.Locale

/**
 * Admin-only actions. Every function still depends on the Firestore rules, which
 * allow only the verified kaflesaksham2@gmail.com account to use them.
 */
object AdminRepo {

    private const val TIMEOUT_MS = 8_000L

    data class AdminUser(
        val uid: String,
        val email: String,
        val name: String,
        val tokens: Int,
        val screenMinutes: Int,
        val dob: String
    )

    data class EventRow(val type: String, val detail: String, val date: String, val at: Long)
    data class WriteRow(val kind: String, val text: String, val date: String, val at: Long)
    data class LogRow(val habitId: String, val date: String, val points: Int, val at: Long)

    data class UserDetail(
        val user: AdminUser,
        val blockedApps: List<String>,
        val habitDays: Map<String, String>,
        val monthHabits: Map<String, List<String>>,
        val events: List<EventRow>,
        val writes: List<WriteRow>,
        val habitLog: List<LogRow>
    )

    data class AdminHabit(val id: String, val habit: Habit?, val title: String, val kind: String, val points: Int, val active: Boolean)

    private suspend fun <T> io(timeoutMs: Long = TIMEOUT_MS, block: suspend () -> T): T? = try {
        withTimeout(timeoutMs) { block() }
    } catch (_: TimeoutCancellationException) {
        null
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun db(): FirebaseFirestore = FirebaseFirestore.getInstance()

    private fun userFromDoc(d: com.google.firebase.firestore.DocumentSnapshot): AdminUser = AdminUser(
        uid = d.id,
        email = d.getString("email") ?: "",
        name = d.getString("name") ?: "",
        tokens = (d.getLong("tokens") ?: 0L).toInt(),
        screenMinutes = (d.getLong("screenMinutes") ?: 0L).toInt(),
        dob = d.getString("dob") ?: ""
    )

    suspend fun loadUsers(): List<AdminUser>? = io {
        db().collection("users").limit(300).get().await().documents.map { userFromDoc(it) }
            .sortedBy { it.email.ifBlank { it.uid } }
    }

    suspend fun loadUserDetail(uid: String): UserDetail? {
        val userRef = db().collection("users").document(uid)
        val doc = io { userRef.get().await() } ?: return null
        val events = io {
            userRef.collection("events").orderBy("at", Query.Direction.DESCENDING).limit(80).get().await()
                .documents.map { EventRow(it.getString("type") ?: "", it.getString("detail") ?: "", it.getString("date") ?: "", it.getLong("at") ?: 0L) }
        } ?: emptyList()
        val writes = io {
            userRef.collection("writes").orderBy("at", Query.Direction.DESCENDING).limit(100).get().await()
                .documents.map { WriteRow(it.getString("kind") ?: "", it.getString("text") ?: "", it.getString("date") ?: "", it.getLong("at") ?: 0L) }
        } ?: emptyList()
        val log = io {
            userRef.collection("habitLog").orderBy("at", Query.Direction.DESCENDING).limit(100).get().await()
                .documents.map { LogRow(it.getString("habitId") ?: "", it.getString("date") ?: "", (it.getLong("points") ?: 0L).toInt(), it.getLong("at") ?: 0L) }
        } ?: emptyList()
        val blocked = (doc.get("blockedApps") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
        val habitDays = (doc.get("habitDays") as? Map<*, *>)?.entries?.mapNotNull { (k, v) ->
            val id = k as? String
            val day = v as? String
            if (id != null && day != null) id to day else null
        }?.toMap() ?: emptyMap()
        val months = (doc.get("monthHabits") as? Map<*, *>)?.entries?.mapNotNull { (k, v) ->
            val month = k as? String
            val ids = (v as? List<*>)?.filterIsInstance<String>()
            if (month != null && ids != null) month to ids else null
        }?.toMap() ?: emptyMap()
        return UserDetail(userFromDoc(doc), blocked, habitDays, months, events, writes, log)
    }

    // ---------- User actions ----------

    suspend fun setTokens(uid: String, tokens: Int): Boolean {
        val value = tokens.coerceIn(0, MinutesRepo.MAX_TOKENS)
        val ok = io { db().collection("users").document(uid).update("tokens", value).await() } != null
        if (ok) log("set_tokens", uid, value.toString())
        return ok
    }

    suspend fun resetScreenMinutes(uid: String): Boolean {
        val ok = io { db().collection("users").document(uid).update("screenMinutes", 0).await() } != null
        if (ok) log("reset_screen_time", uid, "")
        return ok
    }

    suspend fun clearSubcollection(uid: String, name: String): Boolean {
        if (name != "writes" && name != "events" && name != "habitLog") return false
        val ref = db().collection("users").document(uid).collection(name)
        var allOk = true
        while (true) {
            val snap = io { ref.limit(400).get().await() } ?: return false
            if (snap.isEmpty) break
            val batch = db().batch()
            snap.documents.forEach { batch.delete(it.reference) }
            val done = io { batch.commit().await() } != null
            if (!done) {
                allOk = false
                break
            }
            if (snap.size() < 400) break
        }
        if (allOk) log("clear_$name", uid, "")
        return allOk
    }

    suspend fun deleteUserData(uid: String): Boolean {
        val ok = io(15_000L) { UserData.deleteUserCloudData(uid) } != null
        if (ok) log("delete_user_data", uid, "")
        return ok
    }

    // ---------- Habit requests ----------

    suspend fun loadAllRequests(): List<UserData.HabitRequest>? = io {
        db().collection("habitRequests").limit(300).get().await().documents.map { UserData.requestFromDoc(it) }
            .sortedWith(compareBy({ if (it.status == "pending") 0 else 1 }, { -it.createdAt }))
    }

    suspend fun approveRequest(
        req: UserData.HabitRequest,
        kind: String,
        points: Int,
        seconds: Int,
        blurb: String,
        photoTask: String,
        photoWords: List<String>
    ): String? {
        val k = kind.uppercase(Locale.US)
        if (k != "PHOTO" && k != "TIMER" && k != "TAP") return "Pick a check type."
        if (k == "PHOTO" && photoTask.trim().length < 10) return "Write what the photo must show (at least 10 letters)."
        val data = mutableMapOf<String, Any>(
            "title" to req.title.trim().take(40),
            "blurb" to blurb.trim().take(200),
            "dailyMax" to points.coerceIn(1, 200),
            "kind" to k,
            "active" to true,
            "custom" to true,
            "createdAt" to System.currentTimeMillis()
        )
        if (k == "PHOTO") {
            data["photoTask"] = photoTask.trim().take(600)
            data["photoWords"] = photoWords.map { it.trim().lowercase(Locale.US) }.filter { it.isNotBlank() }.distinct().take(30)
        }
        if (k == "TIMER") data["seconds"] = seconds.coerceIn(30, 3600)
        return try {
            val habitRef = withTimeout(TIMEOUT_MS) { db().collection("habits").add(data).await() }
            withTimeout(TIMEOUT_MS) {
                db().collection("habitRequests").document(req.id).update(
                    mapOf(
                        "status" to "approved",
                        "habitId" to habitRef.id,
                        "decidedAt" to System.currentTimeMillis()
                    )
                ).await()
            }
            log("approve_request", req.uid, req.title)
            null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            "Could not approve the request. Check your connection and try again."
        }
    }

    suspend fun declineRequest(req: UserData.HabitRequest, note: String): String? {
        return try {
            withTimeout(TIMEOUT_MS) {
                db().collection("habitRequests").document(req.id).update(
                    mapOf(
                        "status" to "declined",
                        "adminNote" to note.trim().take(200),
                        "decidedAt" to System.currentTimeMillis()
                    )
                ).await()
            }
            log("decline_request", req.uid, req.title)
            null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            "Could not decline the request. Check your connection and try again."
        }
    }

    // ---------- Shared habit list ----------

    suspend fun loadHabits(): List<AdminHabit>? = io {
        db().collection("habits").limit(200).get().await().documents.map { d ->
            AdminHabit(
                id = d.id,
                habit = HabitRepo.fromDoc(d),
                title = d.getString("title") ?: "(no title)",
                kind = d.getString("kind") ?: "",
                points = (d.getLong("dailyMax") ?: 0L).toInt(),
                active = d.getBoolean("active") ?: true
            )
        }.sortedBy { it.title.lowercase(Locale.US) }
    }

    suspend fun setHabitActive(id: String, active: Boolean): Boolean {
        val ok = io { db().collection("habits").document(id).update("active", active).await() } != null
        if (ok) log(if (active) "habit_activate" else "habit_pause", id, "")
        return ok
    }

    suspend fun deleteHabit(id: String): Boolean {
        val ok = io { db().collection("habits").document(id).delete().await() } != null
        if (ok) log("habit_delete", id, "")
        return ok
    }

    suspend fun createHabit(
        title: String,
        blurb: String,
        kind: String,
        points: Int,
        seconds: Int,
        photoTask: String,
        photoWords: List<String>
    ): String? {
        val k = kind.uppercase(Locale.US)
        val cleanTitle = title.trim().replace(Regex("\\s+"), " ").take(40)
        if (cleanTitle.length < 2) return "Type a habit name (2 to 40 letters)."
        if (k != "PHOTO" && k != "TIMER" && k != "TAP") return "Pick a check type."
        if (k == "PHOTO" && photoTask.trim().length < 10) return "Write what the photo must show (at least 10 letters)."
        val data = mutableMapOf<String, Any>(
            "title" to cleanTitle,
            "blurb" to blurb.trim().take(200),
            "dailyMax" to points.coerceIn(1, 200),
            "kind" to k,
            "active" to true,
            "custom" to true,
            "createdAt" to System.currentTimeMillis()
        )
        if (k == "PHOTO") {
            data["photoTask"] = photoTask.trim().take(600)
            data["photoWords"] = photoWords.map { it.trim().lowercase(Locale.US) }.filter { it.isNotBlank() }.distinct().take(30)
        }
        if (k == "TIMER") data["seconds"] = seconds.coerceIn(30, 3600)
        return try {
            withTimeout(TIMEOUT_MS) { db().collection("habits").add(data).await() }
            log("habit_create", cleanTitle, k)
            null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            "Could not create the habit. Check your connection and try again."
        }
    }

    suspend fun log(action: String, target: String, detail: String) {
        val user = AuthRepo.currentUser() ?: return
        io(4_000L) {
            db().collection("adminLogs").add(
                mapOf(
                    "adminUid" to user.uid,
                    "adminEmail" to (user.email ?: ""),
                    "action" to action.take(40),
                    "target" to target.take(80),
                    "detail" to detail.take(120),
                    "at" to System.currentTimeMillis()
                )
            ).await()
        }
    }
}
