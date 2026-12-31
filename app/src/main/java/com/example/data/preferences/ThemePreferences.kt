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

private const val BOOT_CACHE_PREFS = "chronicle_boot_cache"
private const val BOOT_KEY_THEME_ID = "theme_template_id"
private const val BOOT_KEY_FOLLOW_SYSTEM = "follow_system_theme"
private const val BOOT_KEY_APP_ICON_ID = "app_icon_id"
private const val BOOT_KEY_PENDING_ICON_ID = "pending_app_icon_id"
private const val BOOT_KEY_SHOW_TAG_EMOJIS = "show_tag_emojis"

@Immutable
data class AppPreferences(
    val themeId: String = "COZY_PAPER",
    val followSystemTheme: Boolean = false,
    val weekStartsOnMonday: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val hideScreenPreview: Boolean = false,
    val appIconId: String = "EMBER",
    val pendingAppIconId: String? = null,
    val showTagEmojis: Boolean = true
)

class ThemePreferences(private val context: Context) {
    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_template_id")
        val FOLLOW_SYSTEM_THEME = booleanPreferencesKey("follow_system_theme")
        val WEEK_STARTS_MONDAY = booleanPreferencesKey("week_starts_monday")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val HIDE_SCREEN_PREVIEW = booleanPreferencesKey("hide_screen_preview")
        val APP_ICON_ID = stringPreferencesKey("app_icon_id")
        val PENDING_APP_ICON_ID = stringPreferencesKey("pending_app_icon_id")
        val SHOW_TAG_EMOJIS = booleanPreferencesKey("show_tag_emojis")
    }

    private val bootCache by lazy {
        context.applicationContext.getSharedPreferences(BOOT_CACHE_PREFS, Context.MODE_PRIVATE)
    }

    /**
     * Synchronous ~0.1ms read used before first Compose frame so cold launch opens
     * directly in the user's selected theme without flashing Cozy Paper.
     */
    fun readBootPreferences(): AppPreferences = runCatching {
        AppPreferences(
            themeId = bootCache.getString(BOOT_KEY_THEME_ID, "COZY_PAPER") ?: "COZY_PAPER",
            followSystemTheme = bootCache.getBoolean(BOOT_KEY_FOLLOW_SYSTEM, false),
            appIconId = bootCache.getString(BOOT_KEY_APP_ICON_ID, "EMBER") ?: "EMBER",
            pendingAppIconId = bootCache.getString(BOOT_KEY_PENDING_ICON_ID, null),
            showTagEmojis = bootCache.getBoolean(BOOT_KEY_SHOW_TAG_EMOJIS, true)
        )
    }.getOrDefault(AppPreferences())

    fun readPendingAppIconId(): String? = runCatching {
        bootCache.getString(BOOT_KEY_PENDING_ICON_ID, null)
    }.getOrNull()

    /**
     * Commits the newly applied launcher alias synchronously to the boot cache so Android
     * never re-applies the alias switch in a loop if it stops the process right after onStop().
     */
    fun commitPendingAppIconToBootCache(iconId: String) {
        runCatching {
            bootCache.edit()
                .putString(BOOT_KEY_APP_ICON_ID, iconId)
                .remove(BOOT_KEY_PENDING_ICON_ID)
                .commit()
        }
    }

    fun syncBootCache(prefs: AppPreferences) {
        runCatching {
            val currentTheme = bootCache.getString(BOOT_KEY_THEME_ID, null)
            val currentFollow = if (bootCache.contains(BOOT_KEY_FOLLOW_SYSTEM)) {
                bootCache.getBoolean(BOOT_KEY_FOLLOW_SYSTEM, false)
            } else null
            val currentIcon = bootCache.getString(BOOT_KEY_APP_ICON_ID, null)
            val currentShowEmojis = if (bootCache.contains(BOOT_KEY_SHOW_TAG_EMOJIS)) {
                bootCache.getBoolean(BOOT_KEY_SHOW_TAG_EMOJIS, true)
            } else null
            if (currentTheme != prefs.themeId ||
                currentFollow != prefs.followSystemTheme ||
                currentIcon != prefs.appIconId ||
                currentShowEmojis != prefs.showTagEmojis
            ) {
                bootCache.edit()
                    .putString(BOOT_KEY_THEME_ID, prefs.themeId)
                    .putBoolean(BOOT_KEY_FOLLOW_SYSTEM, prefs.followSystemTheme)
                    .putString(BOOT_KEY_APP_ICON_ID, prefs.appIconId)
                    .putBoolean(BOOT_KEY_SHOW_TAG_EMOJIS, prefs.showTagEmojis)
                    .apply()
            }
        }
    }

    val preferences: Flow<AppPreferences> = context.chronicleDataStore.data.map { prefs ->
        AppPreferences(
            themeId = prefs[Keys.THEME_ID] ?: "COZY_PAPER",
            followSystemTheme = prefs[Keys.FOLLOW_SYSTEM_THEME] ?: false,
            weekStartsOnMonday = prefs[Keys.WEEK_STARTS_MONDAY] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            hideScreenPreview = prefs[Keys.HIDE_SCREEN_PREVIEW] ?: false,
            appIconId = prefs[Keys.APP_ICON_ID] ?: "EMBER",
            pendingAppIconId = prefs[Keys.PENDING_APP_ICON_ID],
            showTagEmojis = prefs[Keys.SHOW_TAG_EMOJIS] ?: true
        )
    }

    suspend fun setThemeId(themeId: String) {
        runCatching { bootCache.edit().putString(BOOT_KEY_THEME_ID, themeId).apply() }
        context.chronicleDataStore.edit { it[Keys.THEME_ID] = themeId }
    }

    suspend fun setFollowSystemTheme(follow: Boolean) {
        runCatching { bootCache.edit().putBoolean(BOOT_KEY_FOLLOW_SYSTEM, follow).apply() }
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

    suspend fun setShowTagEmojis(show: Boolean) {
        runCatching { bootCache.edit().putBoolean(BOOT_KEY_SHOW_TAG_EMOJIS, show).apply() }
        context.chronicleDataStore.edit { it[Keys.SHOW_TAG_EMOJIS] = show }
    }

    suspend fun setPendingAppIconId(iconId: String?) {
        runCatching {
            val editor = bootCache.edit()
            if (iconId.isNullOrBlank()) editor.remove(BOOT_KEY_PENDING_ICON_ID)
            else editor.putString(BOOT_KEY_PENDING_ICON_ID, iconId)
            editor.apply()
        }
        context.chronicleDataStore.edit {
            if (iconId.isNullOrBlank()) it.remove(Keys.PENDING_APP_ICON_ID)
            else it[Keys.PENDING_APP_ICON_ID] = iconId
        }
    }

    suspend fun commitAppIconId(iconId: String) {
        commitPendingAppIconToBootCache(iconId)
        context.chronicleDataStore.edit {
            it[Keys.APP_ICON_ID] = iconId
            it.remove(Keys.PENDING_APP_ICON_ID)
        }
    }

    suspend fun setAppIconId(iconId: String) {
        runCatching { bootCache.edit().putString(BOOT_KEY_APP_ICON_ID, iconId).apply() }
        context.chronicleDataStore.edit { it[Keys.APP_ICON_ID] = iconId }
    }
}
