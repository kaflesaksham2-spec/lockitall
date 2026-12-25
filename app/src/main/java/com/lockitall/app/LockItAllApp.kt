package com.lockitall.app

import android.app.Application
import com.lockitall.app.data.MinutesRepo
import com.lockitall.app.data.SyncManager

class LockItAllApp : Application() {
    override fun onCreate() {
        super.onCreate()
        MinutesRepo.init(this)
        SyncManager.start(this)
    }
}
