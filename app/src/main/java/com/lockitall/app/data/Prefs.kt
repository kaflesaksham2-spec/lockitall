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
    val MINUTES = intPreferencesKey("minutes")
    val BLOCKED = stringSetPreferencesKey("blocked_apps")
    val SETUP_DONE = booleanPreferencesKey("setup_done")
    val AGE_13 = booleanPreferencesKey("age_13_plus")
    // "google" or "email": how the person signed in last time.
    val LAST_METHOD = stringPreferencesKey("last_signin_method")
}
