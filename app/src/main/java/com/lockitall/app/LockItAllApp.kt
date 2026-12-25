package com.lockitall.app

import android.app.Application
import com.lockitall.app.data.MinutesRepo

class LockItAllApp : Application() {
    override fun onCreate() {
        super.onCreate()
        MinutesRepo.init(this)
    }
}
