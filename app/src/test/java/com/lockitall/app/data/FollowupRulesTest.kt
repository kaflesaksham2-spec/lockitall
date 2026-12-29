package com.lockitall.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** JVM tests for the follow-up batch: quick-mission cap, emergency unlock, sync guard, ledger, photo stats. */
class FollowupRulesTest {

    @Test
    fun quickMissionIsCappedAtTwoPerDay() {
        val day = LocalDate.of(2026, 12, 29)
        assertEquals(0, CoachEngine.quickUsedToday(emptySet(), day))
        assertEquals("2026-12-29|1", CoachEngine.nextQuickKey(emptySet(), day))
        assertEquals("2026-12-29|2", CoachEngine.nextQuickKey(setOf("2026-12-29|1"), day))
        assertNull(CoachEngine.nextQuickKey(setOf("2026-12-29|1", "2026-12-29|2"), day))
        // Yesterday's claims do not count against today.
        assertEquals("2026-12-29|1", CoachEngine.nextQuickKey(setOf("2026-12-28|1", "2026-12-28|2"), day))
        assertEquals(2, CoachEngine.quickUsedToday(setOf("2026-12-29|1", "2026-12-29|2", "2026-12-28|1"), day))
    }

    @Test
    fun emergencyUnlockIsOncePerDay() {
        val day = LocalDate.of(2026, 12, 29)
        assertTrue(CoachEngine.canUseEmergencyUnlock("", day))
        assertTrue(CoachEngine.canUseEmergencyUnlock("2026-12-28", day))
        assertFalse(CoachEngine.canUseEmergencyUnlock("2026-12-29", day))
    }

    @Test
    fun syncGuardKeepsLocalBalanceWhenItChanged() {
        assertFalse(CoachEngine.localBalanceChanged(50, null, 2, null))
        assertFalse(CoachEngine.localBalanceChanged(50, 50, 2, 2))
        assertTrue(CoachEngine.localBalanceChanged(40, 50, 2, 2))
        assertTrue(CoachEngine.localBalanceChanged(50, 50, 1, 2))
    }

    @Test
    fun ledgerAddsParsesSortsAndCaps() {
        var raw = emptySet<String>()
        raw = PointsLedger.addRaw(raw, 20, "Habit: grass", at = 1000L)
        raw = PointsLedger.addRaw(raw, -10, "Converted 1 min", at = 2000L)
        raw = PointsLedger.addRaw(raw, 0, "nothing", at = 2500L)
        assertEquals(2, raw.size)
        val entries = PointsLedger.parse(raw)
        assertEquals(2, entries.size)
        assertEquals(-10, entries[0].delta)
        assertEquals("Converted 1 min", entries[0].reason)
        assertEquals("+20 · Habit: grass", PointsLedger.label(entries[1]))
        assertEquals("-10 · Converted 1 min", PointsLedger.label(entries[0]))
        // Pipes in the reason are cleaned so the line stays parseable.
        raw = PointsLedger.addRaw(raw, 5, "a|b\nc", at = 3000L)
        assertTrue(PointsLedger.parse(raw).any { it.reason == "a/b c" })
        // Blank reason becomes Earned or Spent.
        val blank = PointsLedger.parse(PointsLedger.addRaw(emptySet(), -3, "", at = 1L))
        assertEquals("Spent", blank[0].reason)
        // Cap keeps the newest entries.
        var many = emptySet<String>()
        for (i in 1..8) many = PointsLedger.addRaw(many, i, "e$i", at = i.toLong(), max = 3)
        val kept = PointsLedger.parse(many)
        assertEquals(3, kept.size)
        assertEquals(8, kept[0].delta)
        assertEquals(6, kept[2].delta)
        assertTrue(PointsLedger.parse(setOf("bad line")).isEmpty())
        assertTrue(PointsLedger.whenText(0L).isNotBlank())
    }

    @Test
    fun photoStatsCountAndPickOutcome() {
        var raw: String? = null
        raw = PhotoStats.bump(raw, PhotoStats.PASS)
        raw = PhotoStats.bump(raw, PhotoStats.PASS)
        raw = PhotoStats.bump(raw, PhotoStats.RETAKE)
        raw = PhotoStats.bump(raw, PhotoStats.AI_BUSY)
        raw = PhotoStats.bump(raw, PhotoStats.NO_CONNECTION)
        raw = PhotoStats.bump(raw, "unknown")
        val c = PhotoStats.parse(raw)
        assertEquals(2, c.pass)
        assertEquals(0, c.fail)
        assertEquals(1, c.retake)
        assertEquals(1, c.aiBusy)
        assertEquals(1, c.noConnection)
        assertEquals(5, c.total)
        assertEquals(PhotoStats.Counts(), PhotoStats.parse(null))
        assertEquals(c, PhotoStats.parse(PhotoStats.encode(c)))

        val pass = PhotoCheck.Verdict(null, true, emptyList(), "PASS", aiSkipped = false)
        val fail = PhotoCheck.Verdict(null, false, emptyList(), "FAIL", aiSkipped = false, fail = PhotoCheck.PhotoFail.UNCLEAR)
        val dark = PhotoCheck.Verdict(false, false, emptyList(), "dark", aiSkipped = false, fail = PhotoCheck.PhotoFail.UNCLEAR, retakeHint = "Too dark")
        val busy = PhotoCheck.Verdict(false, null, emptyList(), "", aiSkipped = true, fail = PhotoCheck.PhotoFail.AI_BUSY)
        val offline = PhotoCheck.Verdict(false, null, emptyList(), "", aiSkipped = true, fail = PhotoCheck.PhotoFail.NO_CONNECTION)
        assertEquals(PhotoStats.PASS, PhotoStats.outcomeFor(pass))
        assertEquals(PhotoStats.FAIL, PhotoStats.outcomeFor(fail))
        assertEquals(PhotoStats.RETAKE, PhotoStats.outcomeFor(dark))
        assertEquals(PhotoStats.AI_BUSY, PhotoStats.outcomeFor(busy))
        assertEquals(PhotoStats.NO_CONNECTION, PhotoStats.outcomeFor(offline))
    }
}
