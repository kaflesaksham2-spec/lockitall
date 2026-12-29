package com.lockitall.app.loki

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A tiny in-app reaction bus. Loki shows one face and one line for a short time
 * when something happens, then clears it. Nothing here leaves the phone.
 */
object LokiReactions {

    private val _current = MutableStateFlow<LokiMoment?>(null)
    val current: StateFlow<LokiMoment?> = _current.asStateFlow()

    fun show(moment: LokiMoment) { _current.value = moment }

    fun clear() { _current.value = null }
}
