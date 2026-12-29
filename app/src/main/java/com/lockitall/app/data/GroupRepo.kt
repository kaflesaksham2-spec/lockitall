package com.lockitall.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.lockitall.app.util.await
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.random.Random

/**
 * Study group mode: one shared code, one shared goal, no rankings.
 * Firestore: groups/{code} = { goalDays, createdAt, ownerUid }
 *            groups/{code}/members/{uid} = { name, activeDays, updatedAt }
 * The app shows only the group total, never one member's number.
 */
object GroupRepo {

    const val GOAL_DAYS = CoachEngine.GROUP_GOAL_DAYS
    private const val TIMEOUT_MS = 8_000L
    private val codeRegex = Regex("^[A-Z0-9]{6}$")

    data class Summary(val code: String, val goalDays: Int, val totalActiveDays: Int, val members: Int) {
        val progress: Int get() = totalActiveDays.coerceAtMost(goalDays)
        val done: Boolean get() = totalActiveDays >= goalDays
    }

    fun normalizeCode(raw: String): String =
        raw.trim().uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(6)

    fun validCode(code: String): Boolean = codeRegex.matches(code)

    fun newCode(random: Random = Random.Default): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars[random.nextInt(chars.length)] }.joinToString("")
    }

    suspend fun currentCode(context: Context): String =
        runCatching { context.dataStore.data.first()[Keys.GROUP_CODE] }.getOrNull() ?: ""

    suspend fun setCode(context: Context, code: String) {
        context.dataStore.edit {
            if (code.isEmpty()) it.remove(Keys.GROUP_CODE) else it[Keys.GROUP_CODE] = code
        }
    }

    suspend fun myActiveDaysThisWeek(context: Context): Int {
        val today = LocalDate.now()
        val from = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()
        val to = today.toString()
        return runCatching { UserData.doneDays(context) }.getOrDefault(emptySet()).count { it >= from && it <= to }
    }

    private suspend fun myName(context: Context): String {
        val name = runCatching { UserData.name(context) }.getOrDefault("").trim()
        return name.ifBlank { "Student" }.take(24)
    }

    private suspend fun join(code: String, context: Context, uid: String) {
        FirebaseFirestore.getInstance().collection("groups").document(code)
            .collection("members").document(uid)
            .set(
                mapOf(
                    "name" to myName(context),
                    "activeDays" to myActiveDaysThisWeek(context),
                    "updatedAt" to System.currentTimeMillis()
                )
            ).await()
    }

    /** Creates a group with this code and joins it. Returns an error text or null. */
    suspend fun createGroup(context: Context, rawCode: String): String? {
        val code = normalizeCode(rawCode)
        if (!validCode(code)) return "Use 6 letters or numbers."
        val uid = AuthRepo.currentUser()?.uid ?: return "Sign in first."
        var taken = false
        var created = false
        try {
            withTimeout(TIMEOUT_MS) {
                val db = FirebaseFirestore.getInstance()
                val ref = db.collection("groups").document(code)
                if (ref.get().await().exists()) {
                    taken = true
                } else {
                    ref.set(
                        mapOf(
                            "goalDays" to GOAL_DAYS,
                            "createdAt" to System.currentTimeMillis(),
                            "ownerUid" to uid
                        )
                    ).await()
                    join(code, context, uid)
                    created = true
                }
            }
        } catch (_: Exception) {
            return "Could not create the group. Check your internet and try again."
        }
        if (taken) return "That code is taken. Try another."
        if (!created) return "Could not create the group. Try again."
        setCode(context, code)
        UserData.recordEvent(context, "group_created", code)
        return null
    }

    /** Joins an existing group by code. Returns an error text or null. */
    suspend fun joinGroup(context: Context, rawCode: String): String? {
        val code = normalizeCode(rawCode)
        if (!validCode(code)) return "Use 6 letters or numbers."
        val uid = AuthRepo.currentUser()?.uid ?: return "Sign in first."
        var missing = false
        var joined = false
        try {
            withTimeout(TIMEOUT_MS) {
                val ref = FirebaseFirestore.getInstance().collection("groups").document(code)
                if (!ref.get().await().exists()) {
                    missing = true
                } else {
                    join(code, context, uid)
                    joined = true
                }
            }
        } catch (_: Exception) {
            return "Could not join the group. Check your internet and try again."
        }
        if (missing) return "No group with that code."
        if (!joined) return "Could not join the group. Try again."
        setCode(context, code)
        UserData.recordEvent(context, "group_joined", code)
        return null
    }

    /** Reads the group total, and updates only this member's own active days. */
    suspend fun summary(context: Context, code: String): Summary? {
        if (!validCode(code)) return null
        val uid = AuthRepo.currentUser()?.uid ?: return null
        var result: Summary? = null
        try {
            withTimeout(TIMEOUT_MS) {
                val db = FirebaseFirestore.getInstance()
                val ref = db.collection("groups").document(code)
                val doc = ref.get().await()
                if (doc.exists()) {
                    ref.collection("members").document(uid).set(
                        mapOf(
                            "name" to myName(context),
                            "activeDays" to myActiveDaysThisWeek(context),
                            "updatedAt" to System.currentTimeMillis()
                        ),
                        SetOptions.merge()
                    ).await()
                    val members = ref.collection("members").get().await()
                    val total = members.documents.sumOf { ((it.getLong("activeDays") ?: 0L).toInt()).coerceAtLeast(0) }
                    val goal = (doc.getLong("goalDays") ?: GOAL_DAYS.toLong()).toInt().coerceIn(1, 100)
                    result = Summary(code, goal, total, members.size())
                }
            }
        } catch (_: Exception) {
            return null
        }
        return result
    }

    /** Leaves the group on this phone and removes this member's entry. */
    suspend fun leaveGroup(context: Context): String? {
        val code = currentCode(context)
        val uid = AuthRepo.currentUser()?.uid
        if (validCode(code) && uid != null) {
            runCatching {
                withTimeout(TIMEOUT_MS) {
                    FirebaseFirestore.getInstance().collection("groups").document(code)
                        .collection("members").document(uid).delete().await()
                }
            }
        }
        setCode(context, "")
        return null
    }
}
