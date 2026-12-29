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

    // Streak freeze tokens and the highest 7-day level already awarded.
    val STREAK_FREEZES = intPreferencesKey("streak_freezes")
    val STREAK_FREEZE_AWARD_LEVEL = intPreferencesKey("streak_freeze_award_level")

    // Onboarding answers: main goal, wake time and sleep time.
    val GOAL = stringPreferencesKey("onboarding_goal")
    val WAKE_TIME = stringPreferencesKey("onboarding_wake")
    val SLEEP_TIME = stringPreferencesKey("onboarding_sleep")

    // Local-only Wrapped stats. These never leave the phone.
    val APP_OPENS = intPreferencesKey("app_opens")
    val APP_OPEN_HOURS = stringPreferencesKey("app_open_hours")
    val REMINDER_TAPS = intPreferencesKey("reminder_taps")

    // Starter packs that already gave their streak freeze token.
    val STARTER_PACKS_AWARDED = stringSetPreferencesKey("starter_packs_awarded")

    // Local-only reminder copy learner: tone sent/tap scores, last tone, ignored
    // count and recently used lines. Never uploaded.
    val REMINDER_TONE_STATS = stringPreferencesKey("reminder_tone_stats")
    val REMINDER_LAST_TONE = stringPreferencesKey("reminder_last_tone")
    val REMINDER_IGNORED = intPreferencesKey("reminder_ignored")
    val REMINDER_RECENT_LINES = stringPreferencesKey("reminder_recent_lines")

    // LockItUp habit brain: local-only coach. Never uploaded.
    val HABIT_BRAIN_ENABLED = booleanPreferencesKey("habit_brain_enabled")
    val HABIT_BRAIN_STATE = stringPreferencesKey("habit_brain_state")

    // Daily missions claimed today: "yyyy-MM-dd|morning" / "yyyy-MM-dd|evening".
    val MISSIONS_CLAIMED = stringSetPreferencesKey("missions_claimed")
    // Study group code this phone joined (empty = no group).
    val GROUP_CODE = stringPreferencesKey("group_code")

    // Shield quick missions claimed today (max 2 a day): "yyyy-MM-dd|1", "yyyy-MM-dd|2".
    val QUICK_MISSIONS_CLAIMED = stringSetPreferencesKey("quick_missions_claimed")
    // Date of the last 2-minute emergency unlock (empty = never).
    val EMERGENCY_UNLOCK_DAY = stringPreferencesKey("emergency_unlock_day")
    // Local points history: "at|delta|reason". Stays on the phone.
    val POINTS_LEDGER = stringSetPreferencesKey("points_ledger")
    // Local photo-check counters. Stays on the phone.
    val PHOTO_STATS = stringPreferencesKey("photo_stats")
    // Last balances known to be on the server, used to keep unsynced local changes on sign-in.
    val SYNCED_TOKENS = intPreferencesKey("synced_tokens")
    val SYNCED_SCREEN = intPreferencesKey("synced_screen_minutes")

    // Loki mascot identity and expression stats. All stay on this phone.
    val LOKI_ID = stringPreferencesKey("loki_id")
    val LOKI_NAME = stringPreferencesKey("loki_name")
    val LOKI_FAV = stringPreferencesKey("loki_favorite")
    val LOKI_SINCE = longPreferencesKey("loki_since")
    val LOKI_NAME_SET_AT = longPreferencesKey("loki_name_set_at")
    val LOKI_USED_NAMES = stringSetPreferencesKey("loki_used_names")
    val LOKI_NAMES_WORN = intPreferencesKey("loki_names_worn")
    val LOKI_REACTION_COUNTS = stringPreferencesKey("loki_reaction_counts")
    val LOKI_REACTION_COUNT = intPreferencesKey("loki_reaction_count")
    val LOKI_FIRST_MET_DAY = stringPreferencesKey("loki_first_met_day")
    val LOKI_LAST_SEEN_AT = longPreferencesKey("loki_last_seen_at")
    val LOKI_LAST_OPEN_HOUR = intPreferencesKey("loki_last_open_hour")
    val LOKI_LAST_POINTS_MILESTONE = intPreferencesKey("loki_last_points_milestone")
    val LOKI_LAST_STREAK_MILESTONE = intPreferencesKey("loki_last_streak_milestone")

    // Loki notifications: categories, quiet hours, limits, and dedup state.
    val LOKI_NOTIF_MASTER = booleanPreferencesKey("loki_notif_master")
    val LOKI_NOTIF_HABIT = booleanPreferencesKey("loki_notif_habit")
    val LOKI_NOTIF_STUDY = booleanPreferencesKey("loki_notif_study")
    val LOKI_NOTIF_MISSION = booleanPreferencesKey("loki_notif_mission")
    val LOKI_NOTIF_REWARD = booleanPreferencesKey("loki_notif_reward")
    val LOKI_NOTIF_MOTIVATION = booleanPreferencesKey("loki_notif_motivation")
    val LOKI_QUIET_START = stringPreferencesKey("loki_quiet_start")
    val LOKI_QUIET_END = stringPreferencesKey("loki_quiet_end")
    val LOKI_NOTIF_DAILY_LIMIT = intPreferencesKey("loki_notif_daily_limit")
    val LOKI_NOTIF_COOLDOWN_MIN = intPreferencesKey("loki_notif_cooldown_min")
    val LOKI_STUDY_TIME = stringPreferencesKey("loki_study_time")
    val LOKI_NOTIF_DAY_KEY = stringPreferencesKey("loki_notif_day_key")
    val LOKI_NOTIF_SENT_TODAY = intPreferencesKey("loki_notif_sent_today")
    val LOKI_NOTIF_LAST_SENT_AT = longPreferencesKey("loki_notif_last_sent_at")
    val LOKI_NOTIF_RECENT_KEYS = stringSetPreferencesKey("loki_notif_recent_keys")
    val LOKI_NOTIF_UNANSWERED = intPreferencesKey("loki_notif_unanswered")
    val LOKI_LAST_REWARD_STREAK = intPreferencesKey("loki_last_reward_streak")
}
