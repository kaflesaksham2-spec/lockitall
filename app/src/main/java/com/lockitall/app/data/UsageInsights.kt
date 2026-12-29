package com.lockitall.app.data

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.util.Calendar

/**
 * Reads app-use information from this phone only, for Wrapped.
 * Nothing here is sent to the server. If usage access is missing, it returns empty data.
 */
object UsageInsights {

    data class AppUse(val label: String, val minutes: Int)

    data class Result(
        val topApps: List<AppUse> = emptyList(),
        val nightOpens: Int = 0,
        val totalMinutes: Int = 0
    )

    data class LockedUse(val packageName: String, val label: String, val minutes: Int)

    /**
     * Minutes in the last [days] days for the apps on the user's block list, largest first.
     * Read on the phone only. Returns an empty list without usage access.
     */
    fun lockedUsage(context: Context, blocked: Set<String>, days: Int = 7): List<LockedUse> {
        if (blocked.isEmpty()) return emptyList()
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return emptyList()
            val now = System.currentTimeMillis()
            val start = now - days * 24L * 60 * 60 * 1000
            val pm = context.packageManager
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, now).orEmpty()
            val byPackage = LinkedHashMap<String, Long>()
            for (s in stats) {
                if (s.packageName !in blocked) continue
                byPackage[s.packageName] = (byPackage[s.packageName] ?: 0L) + s.totalTimeInForeground
            }
            byPackage.entries.sortedByDescending { it.value }.map { (pkg, ms) ->
                LockedUse(pkg, appLabel(pm, pkg), (ms / 60_000L).toInt())
            }.filter { it.minutes > 0 }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun lastDays(context: Context, days: Int = 7): Result {
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return Result()
            val now = System.currentTimeMillis()
            val start = now - days * 24L * 60 * 60 * 1000
            val own = context.packageName
            val pm = context.packageManager

            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, now).orEmpty()
            val byPackage = LinkedHashMap<String, Long>()
            for (s in stats) {
                if (s.packageName == own) continue
                if (!isUserApp(pm, s.packageName)) continue
                byPackage[s.packageName] = (byPackage[s.packageName] ?: 0L) + s.totalTimeInForeground
            }
            val apps = byPackage.entries
                .sortedByDescending { it.value }
                .take(5)
                .map { (pkg, ms) -> AppUse(appLabel(pm, pkg), (ms / 60_000L).toInt()) }
                .filter { it.minutes > 0 }

            var night = 0
            val events = usm.queryEvents(start, now)
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val isOpen = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                    (Build.VERSION.SDK_INT >= 29 && event.eventType == UsageEvents.Event.ACTIVITY_RESUMED)
                if (!isOpen) continue
                if (event.packageName == own) continue
                val cal = Calendar.getInstance().apply { timeInMillis = event.timeStamp }
                val hour = cal.get(Calendar.HOUR_OF_DAY)
                if (hour >= 22 || hour < 6) night++
            }

            Result(
                topApps = apps,
                nightOpens = night,
                totalMinutes = byPackage.values.sum().div(60_000L).toInt()
            )
        } catch (_: Exception) {
            Result()
        }
    }

    private fun isUserApp(pm: PackageManager, pkg: String): Boolean = try {
        val info = pm.getApplicationInfo(pkg, 0)
        (info.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0
    } catch (_: Exception) {
        false
    }

    private fun appLabel(pm: PackageManager, pkg: String): String = try {
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString().take(28)
    } catch (_: Exception) {
        pkg.take(28)
    }
}
