package com.lockitall.app

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lockitall.app.data.MinutesRepo
import com.lockitall.app.ui.LockItAllTheme
import com.lockitall.app.ui.TargetTapGame
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TargetTapTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun startGame() {
        MinutesRepo.init(rule.activity)
        rule.setContent {
            LockItAllTheme {
                TargetTapGame(modifier = Modifier.fillMaxSize(), onEarn = { MinutesRepo.addTokens(it) })
            }
        }
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Start").performClick()
        rule.mainClock.advanceTimeBy(64)
    }

    @Test
    fun twelveTapsInNineSecondsAwardsSixMinutes() {
        startGame()
        val before = MinutesRepo.minutes

        // Keep the game clock under 9 seconds while tapping all 12 targets.
        repeat(12) {
            rule.onNodeWithText("TAP").performClick()
            rule.mainClock.advanceTimeBy(64)
        }
        rule.mainClock.advanceTimeBy(2_000)

        rule.onNodeWithText("YOU WIN!").assertIsDisplayed()
        rule.onNodeWithText("+60 scrn points added").assertIsDisplayed()
        assertEquals(before + 6, MinutesRepo.minutes)
    }

    @Test
    fun runningOutOfTimeGivesNoMinutes() {
        startGame()
        val before = MinutesRepo.minutes
        rule.mainClock.advanceTimeBy(10_000)

        rule.onNodeWithText("TIME'S UP").assertIsDisplayed()
        rule.onNodeWithText("You tapped 0 of 12").assertIsDisplayed()
        assertEquals(before, MinutesRepo.minutes)
    }
}
