package com.lockitall.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Single source of truth for the "minutes" balance.
 * The arcade, the shield service and the top bar all read the same value.
 */
object MinutesRepo {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _minutes = MutableStateFlow(0)
    val minutes: StateFlow<Int> = _minutes

    private var appContext: Context? = null
    private var loaded = false
    private var dirty = false

    @Synchronized
    fun init(context: Context) {
        val ctx = context.applicationContext
        if (appContext == null) appContext = ctx
        if (loaded) return
        scope.launch {
            val saved = runCatching { ctx.dataStore.data.first()[Keys.MINUTES] ?: 0 }.getOrDefault(0)
            synchronized(this@MinutesRepo) {
                if (!dirty) _minutes.value = saved.coerceAtLeast(0)
                loaded = true
            }
        }
    }

    fun setMinutes(value: Int) {
        val v = value.coerceAtLeast(0)
        val ctx: Context?
        synchronized(this) {
            dirty = true
            _minutes.value = v
            ctx = appContext
        }
        if (ctx != null) {
            scope.launch {
                runCatching { ctx.dataStore.edit { it[Keys.MINUTES] = _minutes.value } }
            }
        }
    }

    fun add(delta: Int) {
        val next = synchronized(this) { (_minutes.value + delta).coerceAtLeast(0) }
        setMinutes(next)
    }
}
