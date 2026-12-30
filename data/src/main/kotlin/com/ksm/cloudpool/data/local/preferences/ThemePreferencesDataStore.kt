package com.ksm.cloudpool.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ksm.cloudpool.domain.model.AppThemeMode
import com.ksm.cloudpool.domain.model.ThemePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cloudpool_settings",
)

class ThemePreferencesDataStore(
    private val context: Context,
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    }

    fun observe(): Flow<ThemePreferences> = context.settingsDataStore.data.map { prefs ->
        val rawMode = prefs[Keys.THEME_MODE]
        val mode = runCatching {
            if (rawMode != null) AppThemeMode.valueOf(rawMode) else AppThemeMode.SYSTEM
        }.getOrDefault(AppThemeMode.SYSTEM)

        ThemePreferences(
            themeMode = mode,
            useDynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.DYNAMIC_COLOR] = enabled
        }
    }
}
