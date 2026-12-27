package com.lockitall.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore

// All data stays in one private file on this phone, and account data is synced
// to the signed-in user's private Firestore record.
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

    // Habit ids whose daily payment state is kept and synced (built-in list).
    val HABIT_IDS = listOf("pushups", "grass", "bed", "room", "steps", "reading", "breathing", "journal", "gratitude")

    // Date (yyyy-MM-dd) when a once-a-day habit was last paid.
    fun habitLast(id: String) = stringPreferencesKey("habit_last_$id")

    // Daily steps: the day, the step count at the start of that day, and what was paid.
    val STEPS_DAY = stringPreferencesKey("steps_day")
    val STEPS_BASE = intPreferencesKey("steps_base")
    val STEPS_CLAIMED = intPreferencesKey("steps_claimed")

    // Profile and consent.
    val NAME = stringPreferencesKey("profile_name")
    val DOB = stringPreferencesKey("profile_dob")
    val CONSENT_AT = longPreferencesKey("consent_at")
    val BDAY_ACK_YEAR = stringPreferencesKey("birthday_ack_year")

    // Chosen habits for each month: JSON map {"2026-12": ["pushups","bed"]}.
    val MONTH_HABITS = stringPreferencesKey("month_habits")

    // Reminder switch: "08:00" = on (every 2 hours), empty = off.
    val REMINDER_TIME = stringPreferencesKey("reminder_time")

    // Random id for this phone, used to count installs for the admin overview.
    val INSTALL_ID = stringPreferencesKey("install_id")
    val INSTALL_FIRST = longPreferencesKey("install_first_at")

    // Shared custom habits from the admin, cached as a JSON array for offline use.
    val CUSTOM_HABITS = stringPreferencesKey("custom_habits")

    // Local-first logs. Each item is one JSON object.
    val PENDING_EVENTS = stringSetPreferencesKey("pending_events")
    val HABIT_LOG = stringSetPreferencesKey("habit_log")
    val WRITE_ENTRIES = stringSetPreferencesKey("write_entries")
    // Days (yyyy-MM-dd) with at least one completed habit, used for streaks.
    val DONE_DAYS = stringSetPreferencesKey("done_days")
}
