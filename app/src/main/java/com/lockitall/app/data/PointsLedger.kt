package com.lockitall.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Plain points history, kept on the phone only.
 * One line looks like "at|delta|reason". A "|" in the reason is replaced by "/".
 */
object PointsLedger {

    data class Entry(val at: Long, val delta: Int, val reason: String)

    const val MAX_ENTRIES = 200

    fun encode(at: Long, delta: Int, reason: String): String {
        val clean = reason.replace("|", "/").replace("\n", " ").trim().take(60)
        return "$at|$delta|${clean.ifBlank { if (delta >= 0) "Earned" else "Spent" }}"
    }

    /** Adds one entry and keeps at most [max] entries. */
    fun addRaw(raw: Set<String>, delta: Int, reason: String, at: Long = System.currentTimeMillis(), max: Int = MAX_ENTRIES): Set<String> {
        if (delta == 0) return raw
        val list = (raw + encode(at, delta, reason)).toMutableList()
        if (list.size > max) {
            val sorted = list.mapNotNull { parseOne(it) }.sortedByDescending { it.at }.take(max)
            return sorted.map { encode(it.at, it.delta, it.reason) }.toSet()
        }
        return list.toSet()
    }

    fun parseOne(line: String): Entry? {
        val parts = line.split("|", limit = 3)
        if (parts.size < 3) return null
        val at = parts[0].toLongOrNull() ?: return null
        val delta = parts[1].toIntOrNull() ?: return null
        if (delta == 0) return null
        return Entry(at, delta, parts[2])
    }

    /** Newest first. */
    fun parse(raw: Set<String>): List<Entry> =
        raw.mapNotNull { parseOne(it) }.sortedByDescending { it.at }

    fun label(entry: Entry): String =
        (if (entry.delta > 0) "+${entry.delta}" else "${entry.delta}") + " · " + entry.reason

    fun whenText(at: Long): String = runCatching {
        SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(at))
    }.getOrDefault("")
}

object PointsLedgerRepo {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    /** Fire-and-forget write from MinutesRepo. Never throws. */
    fun record(context: Context?, delta: Int, reason: String) {
        if (context == null || delta == 0) return
        val app = context.applicationContext
        scope.launch {
            runCatching {
                mutex.withLock {
                    app.dataStore.edit { p ->
                        val old = p[Keys.POINTS_LEDGER] ?: emptySet()
                        p[Keys.POINTS_LEDGER] = PointsLedger.addRaw(old, delta, reason)
                    }
                }
            }
        }
    }

    suspend fun recent(context: Context, limit: Int = 12): List<PointsLedger.Entry> {
        val raw = runCatching { context.dataStore.data.first()[Keys.POINTS_LEDGER] }.getOrNull() ?: emptySet()
        return PointsLedger.parse(raw).take(limit)
    }
}
