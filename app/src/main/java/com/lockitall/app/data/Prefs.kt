package com.lockitall.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore

// All data stays in one private file on this phone.
val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lockitall")

object Keys {
    val TOKENS = intPreferencesKey("tokens")
    // Screen time, in whole minutes, converted from scrn points.
    val SCREEN_MINUTES = intPreferencesKey("screen_minutes")
    // Old balance, in whole minutes. Read once to move it to tokens.
    val MINUTES = intPreferencesKey("minutes")
    // User-chosen daily goals.
    val PUSHUP_GOAL = intPreferencesKey("pushup_goal")
    val STEPS_GOAL = intPreferencesKey("steps_goal")
    val BLOCKED = stringSetPreferencesKey("blocked_apps")
    val SETUP_DONE = booleanPreferencesKey("setup_done")
    val AGE_13 = booleanPreferencesKey("age_13_plus")
    // "google" or "email": how the person signed in last time.
    val LAST_METHOD = stringPreferencesKey("last_signin_method")

    // Habit ids whose daily payment state is kept and synced.
    val HABIT_IDS = listOf("pushups", "grass", "bed", "room", "steps", "reading", "breathing", "journal", "gratitude")

    // Date (yyyy-MM-dd) when a once-a-day habit was last paid.
    fun habitLast(id: String) = stringPreferencesKey("habit_last_$id")

    // Daily steps: the day, the step count at the start of that day, and what was paid.
    val STEPS_DAY = stringPreferencesKey("steps_day")
    val STEPS_BASE = intPreferencesKey("steps_base")
    val STEPS_CLAIMED = intPreferencesKey("steps_claimed")
}
