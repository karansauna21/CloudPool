package com.ksm.cloudpool.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ksm.cloudpool.domain.model.AppCardStyle
import com.ksm.cloudpool.domain.model.AppColorPalette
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
        val COLOR_PALETTE = stringPreferencesKey("color_palette")
        val CARD_STYLE = stringPreferencesKey("card_style")
        val LANGUAGE_TAG = stringPreferencesKey("language_tag")
        val HIDE_INTERNAL_RECENT = booleanPreferencesKey("hide_internal_recent_folders")
    }

    fun observe(): Flow<ThemePreferences> = context.settingsDataStore.data.map { prefs ->
        val rawMode = prefs[Keys.THEME_MODE]
        val mode = runCatching {
            if (rawMode != null) AppThemeMode.valueOf(rawMode) else AppThemeMode.SYSTEM
        }.getOrDefault(AppThemeMode.SYSTEM)

        val rawPalette = prefs[Keys.COLOR_PALETTE]
        val palette = runCatching {
            if (rawPalette != null) AppColorPalette.valueOf(rawPalette) else AppColorPalette.CLASSIC
        }.getOrDefault(AppColorPalette.CLASSIC)

        val rawCard = prefs[Keys.CARD_STYLE]
        val cardStyle = runCatching {
            if (rawCard != null) AppCardStyle.valueOf(rawCard) else AppCardStyle.GRADIENT_HERO
        }.getOrDefault(AppCardStyle.GRADIENT_HERO)

        ThemePreferences(
            themeMode = mode,
            useDynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            colorPalette = palette,
            cardStyle = cardStyle,
            languageTag = prefs[Keys.LANGUAGE_TAG].orEmpty(),
            hideInternalRecentFolders = prefs[Keys.HIDE_INTERNAL_RECENT] ?: true,
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.settingsDataStore.edit { prefs -> prefs[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.settingsDataStore.edit { prefs -> prefs[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setColorPalette(palette: AppColorPalette) {
        context.settingsDataStore.edit { prefs -> prefs[Keys.COLOR_PALETTE] = palette.name }
    }

    suspend fun setCardStyle(style: AppCardStyle) {
        context.settingsDataStore.edit { prefs -> prefs[Keys.CARD_STYLE] = style.name }
    }

    suspend fun setLanguageTag(tag: String) {
        context.settingsDataStore.edit { prefs -> prefs[Keys.LANGUAGE_TAG] = tag }
    }

    suspend fun setHideInternalRecentFolders(enabled: Boolean) {
        context.settingsDataStore.edit { prefs -> prefs[Keys.HIDE_INTERNAL_RECENT] = enabled }
    }
}
