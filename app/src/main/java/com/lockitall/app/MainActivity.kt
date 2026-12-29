package com.lockitall.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.lockitall.app.data.MinutesRepo
import com.lockitall.app.service.ShieldService
import com.lockitall.app.ui.AppRoot
import com.lockitall.app.ui.LockItAllTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    // The shield buttons send a tab name. This flow passes it into Compose.
    private val openTab = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Light bars with dark icons: the app canvas is white.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        MinutesRepo.init(applicationContext)
        openTab.value = intent?.getStringExtra(ShieldService.EXTRA_TAB)
        setContent {
            LockItAllTheme {
                AppRoot(openTab = openTab, onTabConsumed = { openTab.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openTab.value = intent.getStringExtra(ShieldService.EXTRA_TAB)
    }
}
