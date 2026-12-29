package com.lockitall.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** JVM tests for the coach rules, photo quality check, photo verdict parser and bundles. */
class CoachRulesTest {

    @Test
    fun bundleCostGivesFiveMinutesForFortyFivePoints() {
        assertEquals(0, CoachEngine.bundleCost(0))
        assertEquals(10, CoachEngine.bundleCost(1))
        assertEquals(45, CoachEngine.bundleCost(5))
        assertEquals(100, CoachEngine.bundleCost(10))
        assertEquals(150, CoachEngine.bundleCost(15))
        assertEquals(300, CoachEngine.bundleCost(30))
    }

    @Test
    fun missionsOpenAtEightAndTwenty() {
        val day = LocalDate.of(2026, 12, 29)
        assertTrue(CoachEngine.openMissions(7, day, emptySet()).isEmpty())
        assertEquals(listOf("morning"), CoachEngine.openMissions(8, day, emptySet()).map { it.id })
        assertEquals(listOf("morning", "evening"), CoachEngine.openMissions(20, day, emptySet()).map { it.id })
        val claimedMorning = setOf("2026-12-29|morning")
        assertEquals(listOf("evening"), CoachEngine.openMissions(21, day, claimedMorning).map { it.id })
        assertNull(CoachEngine.nextMission(21, day, claimedMorning + "2026-12-29|evening"))
        assertNotNull(CoachEngine.nextMission(9, day, emptySet()))
        // Yesterday's claim does not block today's mission.
        assertEquals(2, CoachEngine.openMissions(20, day, setOf("2026-12-28|morning", "2026-12-28|evening")).size)
    }

    @Test
    fun weeklyCheckinUsesOnlyThisWeek() {
        // 2026-12-30 is a Wednesday; Monday is 2026-12-28.
        val today = LocalDate.of(2026, 12, 30)
        val logs = listOf(
            "2026-12-27" to 100, // Sunday of the week before
            "2026-12-28" to 20,
            "2026-12-30" to 30,
            "2026-12-30" to 5
        )
        val c = CoachEngine.weeklyCheckin(logs, today)
        assertEquals(55, c.points)
        assertEquals(2, c.activeDays)
        assertEquals("Wednesday", c.bestDay)
        assertEquals(35, c.bestDayPoints)
        assertTrue(c.hasData)
        assertFalse(CoachEngine.weeklyCheckin(emptyList(), today).hasData)
    }

    @Test
    fun streakFreezeCostsFiftyPointsAndStopsAtTwo() {
        assertTrue(CoachEngine.canBuyFreeze(50, 0))
        assertTrue(CoachEngine.canBuyFreeze(80, 1))
        assertFalse(CoachEngine.canBuyFreeze(49, 0))
        assertFalse(CoachEngine.canBuyFreeze(500, 2))
    }

    @Test
    fun appReportPicksTheMostUsedLockedApp() {
        val usage = listOf(
            Triple("com.other", "Other", 200),
            Triple("com.instagram.android", "Instagram", 95),
            Triple("com.zhiliaoapp.musically", "TikTok", 40)
        )
        val blocked = setOf("com.instagram.android", "com.zhiliaoapp.musically")
        val report = CoachEngine.appReport(usage, blocked, earnedPoints = 235)
        assertEquals("Instagram", report.topApp)
        assertEquals(95, report.topMinutes)
        assertEquals(23, report.earnedMinutes)
        assertTrue(report.hasData)
        val empty = CoachEngine.appReport(usage, emptySet(), earnedPoints = 9)
        assertFalse(empty.hasData)
        assertEquals(0, empty.earnedMinutes)
    }

    @Test
    fun photoQualityFlagsDarkAndBlurryPhotos() {
        val w = 8
        val h = 8
        val dark = IntArray(w * h) { 10 }
        val darkResult = PhotoQuality.assess(dark, w, h)
        assertTrue(darkResult.tooDark)
        assertTrue(darkResult.tooBlurry)
        assertFalse(darkResult.ok)

        val brightFlat = IntArray(w * h) { 200 }
        val flatResult = PhotoQuality.assess(brightFlat, w, h)
        assertFalse(flatResult.tooDark)
        assertTrue(flatResult.tooBlurry)

        val checker = IntArray(w * h) { i -> if ((i / w + i % w) % 2 == 0) 230 else 20 }
        val sharpResult = PhotoQuality.assess(checker, w, h)
        assertFalse(sharpResult.tooDark)
        assertFalse(sharpResult.tooBlurry)
        assertTrue(sharpResult.ok)
    }

    @Test
    fun photoVerdictParserReadsFirstLineAndFailsOnDoubt() {
        assertEquals(true to "Grass is visible.", PhotoCheck.parseVerdict("PASS\nGrass is visible."))
        assertEquals(false to "No bed in photo.", PhotoCheck.parseVerdict("FAIL\nNo bed in photo."))
        assertEquals(true to "", PhotoCheck.parseVerdict("pass"))
        val firstWins = PhotoCheck.parseVerdict("PASS but not FAIL\nGood enough.").first
        assertTrue(firstWins)
        // Prose without a clear first-line verdict: PASS only when it is the only word present.
        assertFalse(PhotoCheck.parseVerdict("This is hard to judge, maybe fail.").first)
        assertEquals(false to "", PhotoCheck.parseVerdict(""))
        val (pass, note) = PhotoCheck.parseVerdict("FAIL\n" + "x".repeat(300))
        assertFalse(pass)
        assertEquals(120, note.length)
    }

    @Test
    fun groupCodeHelpers() {
        assertEquals("ABC234", GroupRepo.normalizeCode(" abc-234 "))
        assertTrue(GroupRepo.validCode("ABC234"))
        assertFalse(GroupRepo.validCode("abc234"))
        assertFalse(GroupRepo.validCode("ABC23"))
        val code = GroupRepo.newCode()
        assertEquals(6, code.length)
        assertTrue(GroupRepo.validCode(code))
    }
}
