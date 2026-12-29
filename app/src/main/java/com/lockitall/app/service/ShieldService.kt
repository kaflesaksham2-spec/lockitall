package com.lockitall.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.emptyPreferences
import com.lockitall.app.MainActivity
import com.lockitall.app.R
import com.lockitall.app.data.CoachEngine
import com.lockitall.app.data.CoachRepo
import com.lockitall.app.data.Keys
import com.lockitall.app.loki.LokiEvent
import com.lockitall.app.loki.LokiReactor
import com.lockitall.app.data.MinutesRepo
import com.lockitall.app.data.dataStore
import com.lockitall.app.util.SystemUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Foreground service (type specialUse) that:
 *  - checks every 500 ms which app is in the foreground (UsageStatsManager),
 *  - spends screen time minutes while a blocked app is in front,
 *  - draws the full-screen shield when screen time reaches 0,
 *  - draws a tiny timer pill while minutes are left.
 *
 * It does NOT use the Accessibility service and does NOT use device admin.
 */
class ShieldService : Service() {

    companion object {
        const val CHANNEL_ID = "shield_service"
        const val NOTIF_ID = 1001
        const val EXTRA_TAB = "open_tab"
        const val TAB_ARCADE = "arcade"
        const val TAB_TASKS = "tasks"
        const val TAB_TASKS_FOCUS = "tasks_focus"
        const val TAB_SKILL = "skill"
        const val TAB_CHANCE = "chance"
        const val TAB_CONVERT = "convert"

        // 500 ms is the fastest poll we allow. Slower = lighter on the battery.
        private const val POLL_MS = 500L
        private const val ONE_MINUTE_MS = 60_000L
        // Earn-while-you-wait: after this wait on the shield, a quick mission pays 5 points.
        // CoachRepo enforces the daily cap (CoachEngine.QUICK_DAILY_CAP).
        private const val QUICK_WAIT_MS = 60_000L

        fun start(context: Context) {
            try {
                val app = context.applicationContext
                ContextCompat.startForegroundService(app, Intent(app, ShieldService::class.java))
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            try {
                val app = context.applicationContext
                app.stopService(Intent(app, ShieldService::class.java))
            } catch (_: Exception) {
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var windowManager: WindowManager
    private lateinit var usageStats: UsageStatsManager

    private var shieldView: View? = null
    private var shownForPackage: String? = null
    private var timerView: TextView? = null
    private var timerLabel: String? = null

    private var blocked: Set<String> = emptySet()
    private var protected: Set<String> = emptySet()
    private var lastForeground: String? = null
    private var lastPollAt = 0L
    private var msIntoMinute = 0L
    private var lastScreenMinutes = 0
    private var firstPoll = true
    private var polling = false
    private var shieldShownAt = 0L
    private var quickClaimed = false
    private var quickLimitHit = false
    private var quickClaimedKeys: Set<String> = emptySet()
    private var emergencyLastDay: String = ""

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (!polling) return
            try {
                poll()
            } catch (_: Exception) {
            }
            if (polling) handler.postDelayed(this, POLL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        usageStats = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        createChannel()

        scope.launch {
            // PackageManager work happens off the main thread so the UI never stalls.
            protected = withContext(Dispatchers.IO) { SystemUtils.protectedPackages(applicationContext) }
        }

        // Keep the block list and mission counters fresh while the service runs.
        scope.launch {
            applicationContext.dataStore.data
                .catch { emit(emptyPreferences()) }
                .collect { prefs ->
                    blocked = prefs[Keys.BLOCKED] ?: emptySet()
                    quickClaimedKeys = prefs[Keys.QUICK_MISSIONS_CLAIMED] ?: emptySet()
                    emergencyLastDay = prefs[Keys.EMERGENCY_UNLOCK_DAY] ?: ""
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startInForeground()
        if (!Settings.canDrawOverlays(this) || !SystemUtils.hasUsageAccess(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!polling) {
            polling = true
            lastPollAt = 0L
            firstPoll = true
            lastForeground = null
            handler.post(pollRunnable)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        polling = false
        handler.removeCallbacksAndMessages(null)
        hideShield()
        hideTimer()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Recreate overlay views for the new screen size. The next poll redraws them.
        hideShield()
        hideTimer()
    }

    private fun startInForeground() {
        val pending = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("LockItAll is protecting you")
            .setContentText("Watching your blocked apps. Tap to open.")
            .setContentIntent(pending)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
        // Android 14+ needs the type here, and the manifest declares specialUse + its property.
        ServiceCompat.startForeground(
            this,
            NOTIF_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )
    }

    private fun createChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Shield protection",
                NotificationManager.IMPORTANCE_LOW
            )
            channel.description = "Shows while LockItAll watches your blocked apps."
            channel.setShowBadge(false)
            nm.createNotificationChannel(channel)
        }
    }

    private fun poll() {
        // If a permission was taken away, stop cleanly. The user stays in control.
        if (!Settings.canDrawOverlays(this) || !SystemUtils.hasUsageAccess(this)) {
            hideShield()
            hideTimer()
            stopSelf()
            return
        }

        val nowElapsed = SystemClock.elapsedRealtime()
        val dt = if (lastPollAt == 0L) 0L else (nowElapsed - lastPollAt).coerceIn(0L, 2000L)
        lastPollAt = nowElapsed

        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!power.isInteractive) {
            // Screen is off. Pause everything.
            hideShield()
            hideTimer()
            lastScreenMinutes = MinutesRepo.screenMinutes.value
            return
        }

        val pkg = detectForeground()
        val screen = MinutesRepo.screenMinutes.value
        if (screen > lastScreenMinutes) msIntoMinute = 0L // fresh time starts a full minute
        lastScreenMinutes = screen

        val isBlocked = pkg != null && pkg != packageName && pkg in blocked && pkg !in protected

        if (isBlocked && pkg != null) {
            if (screen >= 1) {
                hideShield()
                // Count down ONLY while a blocked app is in the foreground.
                msIntoMinute += dt
                var left = MinutesRepo.screenMinutes.value
                while (msIntoMinute >= ONE_MINUTE_MS && left >= 1) {
                    msIntoMinute -= ONE_MINUTE_MS
                    left -= 1
                    MinutesRepo.setScreenMinutes(left)
                }
                if (left >= 1) {
                    showTimer("$left min left")
                } else {
                    msIntoMinute = 0L
                    hideTimer()
                    showShield(pkg, MinutesRepo.tokens.value)
                    updateQuickMission()
                }
            } else {
                msIntoMinute = 0L
                hideTimer()
                showShield(pkg, MinutesRepo.tokens.value)
                updateQuickMission()
            }
        } else {
            // Home screen, LockItAll itself, a non-blocked app or system UI: pause and hide.
            hideShield()
            hideTimer()
        }
    }

    /** Returns the package of the app currently in front, using UsageStatsManager. */
    private fun detectForeground(): String? {
        val now = System.currentTimeMillis()
        val window = if (firstPoll) 60_000L else 3_000L
        firstPoll = false
        val events = try {
            usageStats.queryEvents(now - window, now)
        } catch (e: Exception) {
            null
        } ?: return lastForeground

        val event = UsageEvents.Event()
        var found: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            // MOVE_TO_FOREGROUND and ACTIVITY_RESUMED have the same value (1).
            if (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                found = event.packageName
            }
        }
        if (found != null) lastForeground = found
        return lastForeground
    }

    // ---------- Shield overlay ----------

    private fun showShield(pkg: String, balance: Int) {
        val existing = shieldView
        if (existing != null) {
            if (shownForPackage != pkg) {
                bindShield(existing, pkg, balance)
                shownForPackage = pkg
            }
            return
        }
        val themed = ContextThemeWrapper(this, R.style.Theme_LockItAll_Shield)
        val view = LayoutInflater.from(themed).inflate(R.layout.view_shield, null)
        // New shield: start the earn-while-you-wait timer from zero.
        shieldShownAt = SystemClock.elapsedRealtime()
        quickClaimed = false
        bindShield(view, pkg, balance)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // Let the overlay cover the status bar and the navigation bar too.
                fitInsetsTypes = 0
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        try {
            windowManager.addView(view, params)
            shieldView = view
            shownForPackage = pkg
        } catch (_: Exception) {
            shieldView = null
            shownForPackage = null
        }
    }

    private fun bindShield(view: View, pkg: String, tokens: Int) {
        view.findViewById<TextView>(R.id.shieldTitle).text = "You are out of screen time"
        view.findViewById<TextView>(R.id.shieldBlockedApp).text =
            "${appLabel(pkg)} is locked until you convert scrn points to screen time."
        view.findViewById<TextView>(R.id.shieldBalance).text = "$tokens scrn points"

        // Main buttons: habits, convert to screen time, and chance games with at least 1 point.
        view.findViewById<View>(R.id.btnArcade).setOnClickListener { openMain(TAB_TASKS) }
        view.findViewById<View>(R.id.btnSkill).setOnClickListener { openMain(TAB_CONVERT) }
        val chance = view.findViewById<View>(R.id.btnChance)
        chance.visibility = if (tokens >= 1) View.VISIBLE else View.GONE
        chance.setOnClickListener { openMain(TAB_CHANCE) }

        // Quick mission: claimed once per shield showing, after the wait, and max 2 a day.
        view.findViewById<View>(R.id.btnQuickMission).setOnClickListener {
            if (quickClaimed || quickLimitHit) return@setOnClickListener
            val app = applicationContext
            scope.launch {
                val ok = runCatching { CoachRepo.claimQuickMission(app) }.getOrDefault(false)
                if (ok) quickClaimed = true else quickLimitHit = true
                updateQuickMission()
                if (ok) {
                    val usedAfter = CoachEngine.quickUsedToday(quickClaimedKeys, LocalDate.now()) + 1
                    runCatching {
                        LokiReactor.react(
                            app,
                            if (usedAfter >= CoachEngine.QUICK_DAILY_CAP) LokiEvent.DAILY_CAP else LokiEvent.QUICK_MISSION
                        )
                    }
                }
            }
        }

        // Emergency unlock: 2 free minutes, once a day.
        view.findViewById<View>(R.id.btnEmergency).setOnClickListener {
            val app = applicationContext
            scope.launch {
                val ok = runCatching { CoachRepo.useEmergencyUnlock(app) }.getOrDefault(false)
                emergencyLastDay = LocalDate.now().toString()
                if (ok) {
                    runCatching { LokiReactor.react(app, LokiEvent.EMERGENCY_UNLOCK) }
                    hideShield()
                    hideTimer()
                } else {
                    updateQuickMission()
                }
            }
        }
    }

    /** Updates the wait countdown, the quick mission button and the emergency button on the shield. */
    private fun updateQuickMission() {
        val view = shieldView ?: return
        val timer = view.findViewById<TextView>(R.id.shieldWaitTimer)
        val button = view.findViewById<TextView>(R.id.btnQuickMission)
        view.findViewById<TextView>(R.id.shieldBalance).text = "${MinutesRepo.tokens.value} scrn points"
        val today = LocalDate.now()
        val emergency = view.findViewById<TextView>(R.id.btnEmergency)
        emergency.visibility = if (CoachEngine.canUseEmergencyUnlock(emergencyLastDay, today)) View.VISIBLE else View.GONE

        val left = QUICK_WAIT_MS - (SystemClock.elapsedRealtime() - shieldShownAt)
        if (left > 0) {
            timer.text = "Quick mission in ${(left + 999) / 1000}s"
            button.visibility = View.GONE
        } else if (quickClaimed) {
            timer.text = "Quick mission done. Nice."
            button.visibility = View.GONE
        } else {
            val canEarn = quickLimitHit || CoachEngine.nextQuickKey(quickClaimedKeys, today) != null
            if (!canEarn) {
                timer.text = "Quick mission limit reached (${CoachEngine.QUICK_DAILY_CAP} a day). Back tomorrow."
                button.visibility = View.GONE
            } else {
                timer.text = "Quick mission ready"
                button.visibility = View.VISIBLE
                button.isEnabled = true
                button.isClickable = true
                button.alpha = 1f
                button.text = "Quick mission: 10 slow breaths · +${CoachEngine.QUICK_POINTS} scrn points"
            }
        }
    }

    private fun hideShield() {
        shieldView?.let { v ->
            try {
                windowManager.removeView(v)
            } catch (_: Exception) {
            }
        }
        shieldView = null
        shownForPackage = null
        shieldShownAt = 0L
        quickClaimed = false
        quickLimitHit = false
    }

    // ---------- Tiny floating timer ----------

    private fun showTimer(label: String) {
        val existing = timerView
        if (existing != null) {
            if (timerLabel != label) {
                existing.text = label
                timerLabel = label
            }
            return
        }
        val themed = ContextThemeWrapper(this, R.style.Theme_LockItAll_Shield)
        val view = LayoutInflater.from(themed).inflate(R.layout.view_timer, null) as TextView
        view.text = label
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(14)
            y = dp(44)
        }
        try {
            windowManager.addView(view, params)
            timerView = view
            timerLabel = label
        } catch (_: Exception) {
            timerView = null
        }
    }

    private fun hideTimer() {
        timerView?.let { v ->
            try {
                windowManager.removeView(v)
            } catch (_: Exception) {
            }
        }
        timerView = null
        timerLabel = null
    }

    // ---------- Helpers ----------

    private fun openMain(tab: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
            putExtra(EXTRA_TAB, tab)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun appLabel(pkg: String): String = try {
        val pm = packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) {
        pkg
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
