package com.lockitall.app.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/**
 * Local JVM tests for pure LockItAll rules.
 * Run: ./gradlew :app:testDebugUnitTest
 */
class BrainRulesTest {

    @Test
    fun difficultyStartsGentleWhenLastWeekIsQuiet() {
        assertEquals(HabitBrain.Difficulty.GENTLE, HabitBrain.difficultyFor(activeLast7 = 0, streak = 0))
        assertEquals(HabitBrain.Difficulty.GENTLE, HabitBrain.difficultyFor(activeLast7 = 1, streak = 4))
    }

    @Test
    fun difficultyIsSteadyInTheMiddle() {
        assertEquals(HabitBrain.Difficulty.STEADY, HabitBrain.difficultyFor(activeLast7 = 3, streak = 3))
        assertEquals(HabitBrain.Difficulty.STEADY, HabitBrain.difficultyFor(activeLast7 = 5, streak = 2))
    }

    @Test
    fun difficultyIsChallengingOnlyWithBothPaceAndStreak() {
        assertEquals(HabitBrain.Difficulty.CHALLENGING, HabitBrain.difficultyFor(activeLast7 = 5, streak = 5))
        assertEquals(HabitBrain.Difficulty.CHALLENGING, HabitBrain.difficultyFor(activeLast7 = 7, streak = 12))
    }

    @Test
    fun streakCountsDaysEndingTodayOrYesterday() {
        val today = LocalDate.of(2026, 12, 29)
        val days = setOf("2026-12-27", "2026-12-28", "2026-12-29")
        assertEquals(3 to 3, UserData.streak(days, freezes = 0, now = today))

        val noToday = setOf("2026-12-26", "2026-12-27", "2026-12-28")
        assertEquals(3 to 3, UserData.streak(noToday, freezes = 0, now = today))
    }

    @Test
    fun streakUsesOneFreezeForASingleGap() {
        val today = LocalDate.of(2026, 12, 29)
        val days = setOf("2026-12-26", "2026-12-27", "2026-12-29")
        // Current streak bridges the gap with the freeze; best streak is the longest unbroken run.
        assertEquals(3 to 2, UserData.streak(days, freezes = 1, now = today))
        assertEquals(1 to 2, UserData.streak(days, freezes = 0, now = today))
    }

    @Test
    fun streakIsZeroWithNoDays() {
        assertEquals(0 to 0, UserData.streak(emptySet(), freezes = 2, now = LocalDate.of(2026, 12, 29)))
    }
}
