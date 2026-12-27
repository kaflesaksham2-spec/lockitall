package com.lockitall.app

import android.app.Application
import com.lockitall.app.data.AnalyticsRepo
import com.lockitall.app.data.MinutesRepo
import com.lockitall.app.data.SyncManager

class LockItAllApp : Application() {
    override fun onCreate() {
        super.onCreate()
        MinutesRepo.init(this)
        AnalyticsRepo.init(this)
        // Analytics stays off until the user agrees on the consent screen.
        AnalyticsRepo.setEnabled(this, false)
        SyncManager.start(this)
    }
}
