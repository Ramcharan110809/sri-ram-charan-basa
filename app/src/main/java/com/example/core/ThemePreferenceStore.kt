package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.trackStackPrefs: DataStore<Preferences> by preferencesDataStore(name = "trackstack_prefs")

sealed interface SessionState {
    data object Loading : SessionState
    data object SignedOut : SessionState
    data class SignedIn(val userId: String) : SessionState
}

class ThemePreferenceStore(private val context: Context) {
    private val darkModeKey = booleanPreferencesKey("dark_mode_enabled")
    private val activeUserIdKey = stringPreferencesKey("active_user_id")

    val darkModeFlow: Flow<Boolean> = context.trackStackPrefs.data.map { prefs ->
        prefs[darkModeKey] ?: true
    }

    val sessionFlow: Flow<SessionState> = context.trackStackPrefs.data.map { prefs ->
        val uid = prefs[activeUserIdKey].orEmpty()
        if (uid.isBlank()) SessionState.SignedOut else SessionState.SignedIn(uid)
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.trackStackPrefs.edit { prefs ->
            prefs[darkModeKey] = enabled
        }
    }

    suspend fun setActiveUserId(userId: String?) {
        context.trackStackPrefs.edit { prefs ->
            if (userId.isNullOrBlank()) {
                prefs.remove(activeUserIdKey)
            } else {
                prefs[activeUserIdKey] = userId
            }
        }
    }
}
