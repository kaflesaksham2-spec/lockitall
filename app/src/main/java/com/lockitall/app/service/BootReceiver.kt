package com.lockitall.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.lockitall.app.data.AuthRepo
import com.lockitall.app.data.Keys
import com.lockitall.app.data.dataStore
import com.lockitall.app.util.SystemUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Restarts the shield service and the daily reminder after a reboot or an app update. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val app = context.applicationContext
                val blocked = runCatching {
                    app.dataStore.data.first()[Keys.BLOCKED] ?: emptySet()
                }.getOrDefault(emptySet())
                if (blocked.isNotEmpty() &&
                    SystemUtils.hasUsageAccess(app) &&
                    Settings.canDrawOverlays(app)
                ) {
                    ShieldService.start(app)
                }
                // Put the daily habit reminder back after a reboot or update.
                val reminder = runCatching { app.dataStore.data.first()[Keys.REMINDER_TIME] ?: "" }.getOrDefault("")
                if (reminder.isNotEmpty() && AuthRepo.currentUser() != null) {
                    ReminderScheduler.schedule(app, reminder)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
