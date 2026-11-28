package com.yourname.arrowblast.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "arrow_blast_settings")
private const val SETTINGS_BACKUP_PREFS = "arrow_blast_settings_backup"

data class UserSettings(
    val soundOn: Boolean = true,
    val musicOn: Boolean = true,
    val hapticsOn: Boolean = true,
    val darkMode: Boolean = false,
    val colorfulArrows: Boolean = true,
    val mode3D: Boolean = false,
    val showGrid: Boolean = true,
    val performanceMode: Boolean = false,
    val dailyReminderEnabled: Boolean = false,
    val selectedThemeId: String = GameTheme.WarmPaper.id
) {
    fun resolveTheme(): GameTheme {
        val base = GameTheme.byId(selectedThemeId)
        return if (darkMode && !base.isDark && selectedThemeId == GameTheme.WarmPaper.id) {
            GameTheme.MidnightDark
        } else {
            base
        }
    }
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val SOUND_ON = booleanPreferencesKey("sound_on")
        val MUSIC_ON = booleanPreferencesKey("music_on")
        val HAPTICS_ON = booleanPreferencesKey("haptics_on")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val COLORFUL_ARROWS = booleanPreferencesKey("colorful_arrows")
        val MODE_3D = booleanPreferencesKey("mode_3d")
        val SHOW_GRID = booleanPreferencesKey("show_grid")
        val PERFORMANCE_MODE = booleanPreferencesKey("performance_mode")
        val DAILY_REMINDER = booleanPreferencesKey("daily_reminder")
        val THEME_ID = stringPreferencesKey("theme_id")
    }

    private val backupPrefs = context.getSharedPreferences(SETTINGS_BACKUP_PREFS, Context.MODE_PRIVATE)

    val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserSettings(
                soundOn = prefs[Keys.SOUND_ON] ?: backupPrefs.getBoolean("sound_on", true),
                musicOn = prefs[Keys.MUSIC_ON] ?: backupPrefs.getBoolean("music_on", true),
                hapticsOn = prefs[Keys.HAPTICS_ON] ?: backupPrefs.getBoolean("haptics_on", true),
                darkMode = prefs[Keys.DARK_MODE] ?: backupPrefs.getBoolean("dark_mode", false),
                colorfulArrows = prefs[Keys.COLORFUL_ARROWS] ?: backupPrefs.getBoolean("colorful_arrows", true),
                mode3D = prefs[Keys.MODE_3D] ?: backupPrefs.getBoolean("mode_3d", false),
                showGrid = prefs[Keys.SHOW_GRID] ?: backupPrefs.getBoolean("show_grid", true),
                performanceMode = prefs[Keys.PERFORMANCE_MODE] ?: backupPrefs.getBoolean("performance_mode", false),
                dailyReminderEnabled = prefs[Keys.DAILY_REMINDER] ?: backupPrefs.getBoolean("daily_reminder", false),
                selectedThemeId = prefs[Keys.THEME_ID] ?: backupPrefs.getString("theme_id", GameTheme.WarmPaper.id) ?: GameTheme.WarmPaper.id
            )
        }

    private fun backup(key: String, value: Boolean) {
        backupPrefs.edit().putBoolean(key, value).apply()
    }

    private fun backup(key: String, value: String) {
        backupPrefs.edit().putString(key, value).apply()
    }

    suspend fun setSoundOn(enabled: Boolean) {
        backup("sound_on", enabled)
        context.settingsDataStore.edit { it[Keys.SOUND_ON] = enabled }
    }

    suspend fun setMusicOn(enabled: Boolean) {
        backup("music_on", enabled)
        context.settingsDataStore.edit { it[Keys.MUSIC_ON] = enabled }
    }

    suspend fun setHapticsOn(enabled: Boolean) {
        backup("haptics_on", enabled)
        context.settingsDataStore.edit { it[Keys.HAPTICS_ON] = enabled }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        backup("dark_mode", enabled)
        context.settingsDataStore.edit {
            it[Keys.DARK_MODE] = enabled
            if (enabled && (it[Keys.THEME_ID] == null || it[Keys.THEME_ID] == GameTheme.WarmPaper.id)) {
                it[Keys.THEME_ID] = GameTheme.MidnightDark.id
                backup("theme_id", GameTheme.MidnightDark.id)
            } else if (!enabled && it[Keys.THEME_ID] == GameTheme.MidnightDark.id) {
                it[Keys.THEME_ID] = GameTheme.WarmPaper.id
                backup("theme_id", GameTheme.WarmPaper.id)
            }
        }
    }

    suspend fun setColorfulArrows(enabled: Boolean) {
        backup("colorful_arrows", enabled)
        context.settingsDataStore.edit { it[Keys.COLORFUL_ARROWS] = enabled }
    }

    suspend fun setMode3D(enabled: Boolean) {
        backup("mode_3d", enabled)
        context.settingsDataStore.edit { it[Keys.MODE_3D] = enabled }
    }

    suspend fun setShowGrid(enabled: Boolean) {
        backup("show_grid", enabled)
        context.settingsDataStore.edit { it[Keys.SHOW_GRID] = enabled }
    }

    suspend fun setPerformanceMode(enabled: Boolean) {
        backup("performance_mode", enabled)
        context.settingsDataStore.edit { it[Keys.PERFORMANCE_MODE] = enabled }
    }

    suspend fun setDailyReminder(enabled: Boolean) {
        backup("daily_reminder", enabled)
        context.settingsDataStore.edit { it[Keys.DAILY_REMINDER] = enabled }
    }

    suspend fun selectTheme(themeId: String) {
        val theme = GameTheme.byId(themeId)
        backup("theme_id", theme.id)
        backup("dark_mode", theme.isDark)
        context.settingsDataStore.edit {
            it[Keys.THEME_ID] = theme.id
            it[Keys.DARK_MODE] = theme.isDark
        }
    }
}
