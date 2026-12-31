package com.example.data.preferences

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.chronicleDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "chronicle_prefs"
)

@Immutable
data class AppPreferences(
    val themeId: String = "COZY_PAPER",
    val followSystemTheme: Boolean = false,
    val weekStartsOnMonday: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val hideScreenPreview: Boolean = false
)

class ThemePreferences(private val context: Context) {
    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_template_id")
        val FOLLOW_SYSTEM_THEME = booleanPreferencesKey("follow_system_theme")
        val WEEK_STARTS_MONDAY = booleanPreferencesKey("week_starts_monday")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val HIDE_SCREEN_PREVIEW = booleanPreferencesKey("hide_screen_preview")
    }

    val preferences: Flow<AppPreferences> = context.chronicleDataStore.data.map { prefs ->
        AppPreferences(
            themeId = prefs[Keys.THEME_ID] ?: "COZY_PAPER",
            followSystemTheme = prefs[Keys.FOLLOW_SYSTEM_THEME] ?: false,
            weekStartsOnMonday = prefs[Keys.WEEK_STARTS_MONDAY] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            hideScreenPreview = prefs[Keys.HIDE_SCREEN_PREVIEW] ?: false
        )
    }

    suspend fun setThemeId(themeId: String) {
        context.chronicleDataStore.edit { it[Keys.THEME_ID] = themeId }
    }

    suspend fun setFollowSystemTheme(follow: Boolean) {
        context.chronicleDataStore.edit { it[Keys.FOLLOW_SYSTEM_THEME] = follow }
    }

    suspend fun setWeekStartsOnMonday(monday: Boolean) {
        context.chronicleDataStore.edit { it[Keys.WEEK_STARTS_MONDAY] = monday }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.chronicleDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setHideScreenPreview(hide: Boolean) {
        context.chronicleDataStore.edit { it[Keys.HIDE_SCREEN_PREVIEW] = hide }
    }
}
