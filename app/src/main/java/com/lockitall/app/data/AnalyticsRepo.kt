package com.lockitall.app.data

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import java.util.Locale

/**
 * Thin wrapper around Firebase Analytics. Collection stays off until the user
 * agrees on the consent screen, and every call is safe if Analytics is not
 * set up in the Firebase project yet.
 */
object AnalyticsRepo {

    @Volatile
    private var enabled = false
    private var analytics: FirebaseAnalytics? = null

    fun init(context: Context) {
        if (analytics == null) {
            analytics = runCatching { FirebaseAnalytics.getInstance(context.applicationContext) }.getOrNull()
        }
    }

    fun setEnabled(context: Context, on: Boolean) {
        enabled = on
        if (analytics == null) init(context)
        runCatching { analytics?.setAnalyticsCollectionEnabled(on) }
    }

    fun log(event: String, detail: String = "") {
        if (!enabled) return
        val a = analytics ?: return
        val name = event.lowercase(Locale.US).replace(Regex("[^a-z0-9_]"), "_").take(40)
        if (name.isEmpty() || name[0].isDigit()) return
        runCatching {
            val params = Bundle()
            if (detail.isNotBlank()) params.putString("detail", detail.take(100))
            a.logEvent(name, params)
        }
    }
}
