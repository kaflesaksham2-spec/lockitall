package com.lockitall.app

import android.app.Application
import android.os.Build
import com.lockitall.app.data.AnalyticsRepo
import com.lockitall.app.data.MinutesRepo
import com.lockitall.app.data.SyncManager
import com.lockitall.app.service.ReminderScheduler
import java.io.File

class LockItAllApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // ML Kit starts a separate benchmark process that uses this Application class.
        // It does not start Firebase, so run app setup only in the main process.
        if (!isMainProcess()) return
        MinutesRepo.init(this)
        AnalyticsRepo.init(this)
        // Analytics stays off until the user agrees on the consent screen.
        AnalyticsRepo.setEnabled(this, false)
        SyncManager.start(this)
        // Older builds used repeating 2-hour alarms. Cancel them after an upgrade.
        ReminderScheduler.cancel(this)
    }

    private fun isMainProcess(): Boolean {
        val name = if (Build.VERSION.SDK_INT >= 28) {
            Application.getProcessName()
        } else {
            runCatching { File("/proc/self/cmdline").readText().trim('\u0000') }.getOrNull()
        }
        return name.isNullOrBlank() || name == packageName
    }
}
