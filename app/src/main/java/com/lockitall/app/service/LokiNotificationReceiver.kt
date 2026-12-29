package com.lockitall.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lockitall.app.data.dataStore
import com.lockitall.app.loki.LokiCategory
import com.lockitall.app.loki.LokiNotificationRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LokiNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val app = context.applicationContext
                LokiNotificationScheduler.ensureChannel(app)
                val categoryName = intent?.getStringExtra("category")
                val key = intent?.getStringExtra("key").orEmpty()
                if (categoryName != null) {
                    val category = runCatching { LokiCategory.valueOf(categoryName) }.getOrNull()
                    if (category != null) {
                        LokiNotificationScheduler.notifyNow(app, category, key, bypassCooldown = false)
                    } else {
                        LokiNotificationScheduler.scheduleNext(app)
                    }
                } else {
                    LokiNotificationScheduler.scheduleNext(app)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
