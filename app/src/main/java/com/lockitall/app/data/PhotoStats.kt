package com.lockitall.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first

/**
 * Local photo-check counters for this phone only. Never uploaded.
 * Used to see how often photos pass, fail, need a retake, or find the AI busy.
 */
object PhotoStats {

    const val PASS = "pass"
    const val FAIL = "fail"
    const val RETAKE = "retake"
    const val AI_BUSY = "ai_busy"
    const val NO_CONNECTION = "no_connection"

    val KINDS = listOf(PASS, FAIL, RETAKE, AI_BUSY, NO_CONNECTION)

    data class Counts(
        val pass: Int = 0,
        val fail: Int = 0,
        val retake: Int = 0,
        val aiBusy: Int = 0,
        val noConnection: Int = 0
    ) {
        val total: Int get() = pass + fail + retake + aiBusy + noConnection
    }

    /** Stored as "pass=1;fail=2;retake=0;ai_busy=0;no_connection=0". Unknown keys are ignored. */
    fun parse(raw: String?): Counts {
        if (raw.isNullOrBlank()) return Counts()
        val map = raw.split(";").mapNotNull { part ->
            val i = part.indexOf('=')
            if (i <= 0) null else part.substring(0, i).trim() to (part.substring(i + 1).trim().toIntOrNull() ?: 0)
        }.toMap()
        return Counts(
            pass = (map[PASS] ?: 0).coerceAtLeast(0),
            fail = (map[FAIL] ?: 0).coerceAtLeast(0),
            retake = (map[RETAKE] ?: 0).coerceAtLeast(0),
            aiBusy = (map[AI_BUSY] ?: 0).coerceAtLeast(0),
            noConnection = (map[NO_CONNECTION] ?: 0).coerceAtLeast(0)
        )
    }

    fun encode(counts: Counts): String =
        "${PASS}=${counts.pass};${FAIL}=${counts.fail};${RETAKE}=${counts.retake};${AI_BUSY}=${counts.aiBusy};${NO_CONNECTION}=${counts.noConnection}"

    fun bump(raw: String?, outcome: String): String {
        val c = parse(raw)
        val next = when (outcome) {
            PASS -> c.copy(pass = c.pass + 1)
            FAIL -> c.copy(fail = c.fail + 1)
            RETAKE -> c.copy(retake = c.retake + 1)
            AI_BUSY -> c.copy(aiBusy = c.aiBusy + 1)
            NO_CONNECTION -> c.copy(noConnection = c.noConnection + 1)
            else -> c
        }
        return encode(next)
    }

    /** Chooses the counter for a finished photo check. */
    fun outcomeFor(verdict: PhotoCheck.Verdict): String = when {
        verdict.passed -> PASS
        verdict.retakeHint.isNotBlank() -> RETAKE
        verdict.fail == PhotoCheck.PhotoFail.AI_BUSY -> AI_BUSY
        verdict.fail == PhotoCheck.PhotoFail.NO_CONNECTION -> NO_CONNECTION
        else -> FAIL
    }

    suspend fun read(context: Context): Counts =
        parse(runCatching { context.dataStore.data.first()[Keys.PHOTO_STATS] }.getOrNull())

    suspend fun record(context: Context, verdict: PhotoCheck.Verdict) {
        val outcome = outcomeFor(verdict)
        // Phone-only counters: nothing is uploaded here. Pass/fail is already in the
        // existing "photo_check" event; retake/busy counts stay on this phone.
        runCatching {
            context.dataStore.edit { p ->
                p[Keys.PHOTO_STATS] = bump(p[Keys.PHOTO_STATS], outcome)
            }
        }
    }
}
