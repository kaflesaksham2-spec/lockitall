package com.lockitall.app.data

import android.content.Context
import com.lockitall.app.loki.LokiReactor
import com.lockitall.app.service.LokiNotificationScheduler
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Single source of truth for the two balances.
 *
 * scrn points are earned from habits and the arcade. 10 scrn points convert to
 * 1 minute of screen time. The shield spends screen time while a blocked app is
 * in front.
 */
object MinutesRepo {

    const val TOKENS_PER_MINUTE = 10
    const val MAX_TOKENS = 1_000_000

    /** Cost in scrn points: 10 per minute, or 45 for the 5-minute bundle.
     *  The math lives in CoachEngine so unit tests can check it without Android. */
    fun bundleCost(minutes: Int): Int = CoachEngine.bundleCost(minutes)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _tokens = MutableStateFlow(0)
    val tokens: StateFlow<Int> = _tokens
    private val _screenMinutes = MutableStateFlow(0)
    val screenMinutes: StateFlow<Int> = _screenMinutes

    private var appContext: Context? = null
    private var loaded = false
    private val loadedSignal = CompletableDeferred<Unit>()
    private var tokensDirty = false
    private var screenDirty = false

    /** Waits until the values saved on the phone have been read. */
    suspend fun whenLoaded() {
        loadedSignal.await()
    }

    /** Whole minutes you could convert from your current scrn points. */
    val minutes: Int get() = _tokens.value / TOKENS_PER_MINUTE

    @Synchronized
    fun init(context: Context) {
        val ctx = context.applicationContext
        if (appContext == null) appContext = ctx
        if (loaded) return
        scope.launch {
            try {
                val prefs = runCatching { ctx.dataStore.data.first() }.getOrNull()
                val savedTokens = when {
                    prefs == null -> 0
                    prefs[Keys.TOKENS] != null -> prefs[Keys.TOKENS] ?: 0
                    // Upgrade the old minutes balance: 1 minute = 10 scrn points.
                    prefs[Keys.MINUTES] != null -> (prefs[Keys.MINUTES] ?: 0) * TOKENS_PER_MINUTE
                    else -> 0
                }
                val savedScreen = prefs?.get(Keys.SCREEN_MINUTES) ?: 0
                synchronized(this@MinutesRepo) {
                    if (!tokensDirty) _tokens.value = savedTokens.coerceAtLeast(0)
                    if (!screenDirty) _screenMinutes.value = savedScreen.coerceAtLeast(0)
                    loaded = true
                }
            } finally {
                loadedSignal.complete(Unit)
            }
        }
    }

    private fun persist() {
        val ctx = synchronized(this) { appContext } ?: return
        val tokens = _tokens.value
        val screen = _screenMinutes.value
        scope.launch {
            runCatching {
                ctx.dataStore.edit {
                    it[Keys.TOKENS] = tokens
                    it[Keys.SCREEN_MINUTES] = screen
                }
            }
        }
    }

    fun setTokens(value: Int) {
        synchronized(this) {
            tokensDirty = true
            _tokens.value = value.coerceIn(0, MAX_TOKENS)
        }
        persist()
    }

    fun addTokens(delta: Int, reason: String = "") {
        val before = synchronized(this) {
            tokensDirty = true
            val old = _tokens.value
            _tokens.value = (old.toLong() + delta.toLong()).coerceIn(0L, MAX_TOKENS.toLong()).toInt()
            old
        }
        persist()
        val real = _tokens.value - before
        if (real != 0) PointsLedgerRepo.record(appContext, real, reason)
        if (real > 0 && appContext != null) {
            scope.launch {
                runCatching { LokiReactor.maybePointsMilestone(appContext!!) }
                runCatching { LokiNotificationScheduler.scheduleNext(appContext!!) }
            }
        }
    }

    fun setScreenMinutes(value: Int) {
        synchronized(this) {
            screenDirty = true
            _screenMinutes.value = value.coerceAtLeast(0)
        }
        persist()
    }

    /** Converts scrn points to screen time. Returns false when the balance is too low. */
    fun convertToScreenTime(minutes: Int): Boolean {
        if (minutes <= 0) return false
        val cost = bundleCost(minutes)
        val ok = synchronized(this) {
            if (_tokens.value < cost) {
                false
            } else {
                tokensDirty = true
                screenDirty = true
                _tokens.value -= cost
                _screenMinutes.value += minutes
                true
            }
        }
        if (ok) {
            persist()
            PointsLedgerRepo.record(appContext, -cost, "Converted $minutes min")
        }
        return ok
    }
}
