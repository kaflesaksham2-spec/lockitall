package com.lockitall.app.loki

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LokiNotificationRulesTest {
    @Test
    fun quietHoursOvernight() {
        assertTrue(LokiNotificationRules.inQuietHours(23 * 60, "22:00", "07:00"))
        assertTrue(LokiNotificationRules.inQuietHours(6 * 60, "22:00", "07:00"))
        assertFalse(LokiNotificationRules.inQuietHours(12 * 60, "22:00", "07:00"))
    }

    @Test
    fun dailyLimitBlocks() {
        val now = System.currentTimeMillis()
        val prefs = LokiNotificationPrefs(dailyLimit = 1)
        val state = LokiNotificationState(dayKey = LokiNotificationRules.dayKey(now), sentToday = 1)
        assertFalse(LokiNotificationRules.canSend(LokiCategory.HABIT, now, prefs, state, "k"))
    }

    @Test
    fun cooldownBlocks() {
        val now = System.currentTimeMillis()
        val prefs = LokiNotificationPrefs(cooldownMinutes = 90)
        val state = LokiNotificationState(dayKey = LokiNotificationRules.dayKey(now), lastSentAt = now - 10 * 60_000L)
        assertFalse(LokiNotificationRules.canSend(LokiCategory.STUDY, now, prefs, state, "k"))
    }

    @Test
    fun duplicateKeyBlocks() {
        val now = System.currentTimeMillis()
        val prefs = LokiNotificationPrefs()
        val state = LokiNotificationState(dayKey = LokiNotificationRules.dayKey(now), recentKeys = setOf("dup"))
        assertFalse(LokiNotificationRules.canSend(LokiCategory.MISSION, now, prefs, state, "dup"))
    }

    @Test
    fun categoryDisabledBlocks() {
        val now = System.currentTimeMillis()
        val prefs = LokiNotificationPrefs(mission = false)
        val state = LokiNotificationState(dayKey = LokiNotificationRules.dayKey(now))
        assertFalse(LokiNotificationRules.canSend(LokiCategory.MISSION, now, prefs, state, "k"))
    }

    @Test
    fun masterOffSchedulesNothing() {
        val now = System.currentTimeMillis()
        val prefs = LokiNotificationPrefs(master = false)
        val state = LokiNotificationState(dayKey = LokiNotificationRules.dayKey(now))
        assertTrue(LokiNotificationRules.nextTrigger(now, prefs, state, false, false, false, 0) == null)
    }

    @Test
    fun markSentIncrements() {
        val now = System.currentTimeMillis()
        val state = LokiNotificationState(dayKey = LokiNotificationRules.dayKey(now))
        val next = LokiNotificationRules.markSent(state, now, "k")
        assertEquals(1, next.sentToday)
        assertEquals(setOf("k"), next.recentKeys)
    }

    @Test
    fun nextTriggerSkipsQuiet() {
        val now = LokiNotificationRules.nextOccurrence(System.currentTimeMillis(), 23, 30)
        val prefs = LokiNotificationPrefs(quietStart = "22:00", quietEnd = "07:00", dailyLimit = 4, cooldownMinutes = 1)
        val state = LokiNotificationState(dayKey = LokiNotificationRules.dayKey(now))
        val trigger = LokiNotificationRules.nextTrigger(now, prefs, state, false, false, false, 0)
        assertTrue(trigger != null)
        val cal = java.util.Calendar.getInstance(); cal.timeInMillis = trigger!!.atMillis
        val mins = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
        assertTrue(mins >= LokiNotificationRules.parseMinutes("07:00"))
    }
}
