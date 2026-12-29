package com.lockitall.app.loki

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.lockitall.app.data.Keys
import com.lockitall.app.data.dataStore
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.Calendar
import kotlin.random.Random

/** Pure rules for the per-phone Loki identity. No Android calls here, so JVM tests cover it. */
object LokiIdentityRules {

    /** Automatic name change interval: 14 days. Controlled, not random on every render. */
    const val AUTO_ROTATE_MS = 14L * 24L * 60L * 60L * 1000L

    val starterExpressions: List<String> = listOf(
        "happy", "sleepy", "motivational", "focused", "cute", "proud", "detective", "cheerful"
    )

    fun newId(rng: Random = Random.Default): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return "LK-" + (1..4).map { chars[rng.nextInt(chars.length)] }.joinToString("")
    }

    fun newFavorite(rng: Random = Random.Default): String {
        val pool = starterExpressions.filter { LokiCatalog.has(it) }.ifEmpty { listOf(LokiCatalog.FALLBACK_ID) }
        return pool[rng.nextInt(pool.size)]
    }

    /** True when the app has been away long enough to rotate the name on open. */
    fun shouldAutoRotate(nameSetAt: Long, now: Long, intervalMs: Long = AUTO_ROTATE_MS): Boolean =
        nameSetAt > 0L && now - nameSetAt >= intervalMs

    /** A long break since last open (3+ days) gets a welcoming Loki. */
    fun longBreak(lastSeenAt: Long, now: Long, minMs: Long = 3L * 24L * 3600L * 1000L): Boolean =
        lastSeenAt > 0L && now - lastSeenAt >= minMs

    /** Days together, starting at 1 on the first day. */
    fun daysTogether(since: Long, now: Long): Int {
        if (since <= 0L) return 1
        val a = java.time.Instant.ofEpochMilli(since).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        val b = java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        return (java.time.temporal.ChronoUnit.DAYS.between(a, b).toInt() + 1).coerceAtLeast(1)
    }
}

/** Local storage for this phone's Loki: id, name, favorite expression and stats. Never uploaded. */
object LokiRepo {

    data class Identity(
        val id: String,
        val name: String,
        val favorite: String,
        val since: Long,
        val nameSetAt: Long,
        val namesWorn: Int
    )

    data class Stats(
        val reactions: Int,
        val byExpression: Map<String, Int>,
        val firstMetDay: String,
        val unlocked: Int,
        val total: Int = LokiCatalog.all.size
    )

    private fun parseCounts(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = org.json.JSONObject(raw)
            obj.keys().asSequence().associateWith { k -> obj.optInt(k).coerceAtLeast(0) }
        }.getOrDefault(emptyMap())
    }

    /** Returns this phone's identity. Creates and saves one on first launch. */
    suspend fun identity(
        context: Context,
        now: Long = System.currentTimeMillis(),
        autoRotate: Boolean = true,
        rng: Random = Random.Default
    ): Identity {
        val prefs = context.dataStore.data.first()
        var id = prefs[Keys.LOKI_ID].orEmpty()
        var name = prefs[Keys.LOKI_NAME].orEmpty()
        var fav = prefs[Keys.LOKI_FAV].orEmpty()
        var since = prefs[Keys.LOKI_SINCE] ?: 0L
        var setAt = prefs[Keys.LOKI_NAME_SET_AT] ?: 0L
        var worn = prefs[Keys.LOKI_NAMES_WORN] ?: 0
        var used = (prefs[Keys.LOKI_USED_NAMES] ?: emptySet()) + setOfNotNull(name.takeIf { it.isNotBlank() })
        val fresh = id.isBlank() || name.isBlank()
        var rotate = false
        if (fresh) {
            id = LokiIdentityRules.newId(rng)
            val pick = LokiNames.pick(emptySet(), null, rng)
            name = pick.first
            fav = LokiIdentityRules.newFavorite(rng)
            since = now
            setAt = now
            worn = 1
        } else if (autoRotate && LokiIdentityRules.shouldAutoRotate(setAt, now)) {
            rotate = true
            val pick = LokiNames.pick(used, name, rng)
            name = pick.first
            fav = if (LokiCatalog.has(fav)) fav else LokiIdentityRules.newFavorite(rng)
            setAt = now
            worn += 1
            // Keep the used set growing, but start again once the pool is empty.
            used = pick.second
        }
        val expression = if (LokiCatalog.has(fav)) fav else LokiCatalog.FALLBACK_ID
        if (fresh || rotate || expression != fav) {
            context.dataStore.edit { p ->
                p[Keys.LOKI_ID] = id
                p[Keys.LOKI_NAME] = name
                p[Keys.LOKI_USED_NAMES] = used + name
                p[Keys.LOKI_NAMES_WORN] = worn
                p[Keys.LOKI_SINCE] = since
                p[Keys.LOKI_NAME_SET_AT] = setAt
                p[Keys.LOKI_FAV] = expression
            }
        }
        return Identity(id, name, expression, since, setAt, worn)
    }

    /** Manual "new name" button. Always allowed; avoids repeats until the pool runs out. */
    suspend fun changeName(context: Context, rng: Random = Random.Default): Identity {
        val current = identity(context, autoRotate = false, rng = rng)
        val prefs = context.dataStore.data.first()
        val used = prefs[Keys.LOKI_USED_NAMES] ?: emptySet()
        val pick = LokiNames.pick(used + current.name, current.name, rng)
        val worn = (prefs[Keys.LOKI_NAMES_WORN] ?: 1) + 1
        context.dataStore.edit { p ->
            p[Keys.LOKI_NAME] = pick.first
            p[Keys.LOKI_USED_NAMES] = pick.second
            p[Keys.LOKI_NAME_SET_AT] = System.currentTimeMillis()
            p[Keys.LOKI_NAMES_WORN] = worn
        }
        return current.copy(name = pick.first, nameSetAt = System.currentTimeMillis(), namesWorn = worn)
    }

    suspend fun stats(context: Context): Stats {
        val prefs = runCatching { context.dataStore.data.first() }.getOrNull()
        val counts = parseCounts(prefs?.get(Keys.LOKI_REACTION_COUNTS))
        val reactions = prefs?.get(Keys.LOKI_REACTION_COUNT) ?: 0
        val firstDay = prefs?.get(Keys.LOKI_FIRST_MET_DAY).orEmpty()
        val unlocked = LokiUnlocks.unlockedCount(prefs?.get(Keys.DONE_DAYS) ?: emptySet(), reactions)
        return Stats(reactions, counts, firstDay, unlocked)
    }

    suspend fun recordReaction(context: Context, expressionId: String) {
        val safe = LokiCatalog.get(expressionId).id
        runCatching {
            context.dataStore.edit { p ->
                val counts = parseCounts(p[Keys.LOKI_REACTION_COUNTS]).toMutableMap()
                counts[safe] = (counts[safe] ?: 0) + 1
                val obj = org.json.JSONObject()
                counts.forEach { (k, v) -> obj.put(k, v) }
                p[Keys.LOKI_REACTION_COUNTS] = obj.toString()
                p[Keys.LOKI_REACTION_COUNT] = (p[Keys.LOKI_REACTION_COUNT] ?: 0) + 1
                if (p[Keys.LOKI_FIRST_MET_DAY].isNullOrBlank()) p[Keys.LOKI_FIRST_MET_DAY] = LocalDate.now().toString()
                p[Keys.LOKI_LAST_SEEN_AT] = System.currentTimeMillis()
            }
        }
    }

    suspend fun noteSeen(context: Context, now: Long = System.currentTimeMillis()) {
        runCatching {
            context.dataStore.edit { p ->
                if (p[Keys.LOKI_LAST_SEEN_AT] == null) p[Keys.LOKI_LAST_SEEN_AT] = 0L
                p[Keys.LOKI_LAST_SEEN_AT] = now
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                if (p[Keys.LOKI_FIRST_MET_DAY].isNullOrBlank()) p[Keys.LOKI_FIRST_MET_DAY] = LocalDate.now().toString()
                p[Keys.LOKI_LAST_OPEN_HOUR] = hour
            }
        }
    }

    suspend fun lastSeenAt(context: Context): Long =
        runCatching { context.dataStore.data.first()[Keys.LOKI_LAST_SEEN_AT] ?: 0L }.getOrDefault(0L)
}

/** Which expression collections are unlocked by real progress. */
object LokiUnlocks {
    val milestoneIds: List<String> = listOf(
        "welcome", "week_warrior", "month_master", "century_club", "valentine", "festive",
        "summer", "monsoon", "autumn", "halloween", "diwali", "new_year", "exam_season"
    )

    fun unlockedCount(doneDays: Set<String>, reactions: Int): Int {
        var n = 1 // Happy Loki is always available.
        if (doneDays.isNotEmpty()) n += 1
        if (doneDays.size >= 3) n += 1
        if (doneDays.size >= 7) n += 2
        if (doneDays.size >= 30) n += 3
        if (reactions >= 10) n += 2
        if (reactions >= 50) n += 3
        return n.coerceAtMost(13)
    }
}
