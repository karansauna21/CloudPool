package com.ksm.cloudpool.data.repository

import com.ksm.cloudpool.data.local.preferences.ThemePreferencesDataStore
import com.ksm.cloudpool.domain.model.AppCardStyle
import com.ksm.cloudpool.domain.model.AppColorPalette
import com.ksm.cloudpool.domain.model.AppThemeMode
import com.ksm.cloudpool.domain.model.ThemePreferences
import com.ksm.cloudpool.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow

class PreferencesRepositoryImpl(
    private val dataStore: ThemePreferencesDataStore,
) : PreferencesRepository {

    override fun observeThemePreferences(): Flow<ThemePreferences> = dataStore.observe()

    override suspend fun setThemeMode(mode: AppThemeMode) {
        dataStore.setThemeMode(mode)
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.setDynamicColor(enabled)
    }

    override suspend fun setColorPalette(palette: AppColorPalette) {
        dataStore.setColorPalette(palette)
    }

    override suspend fun setCardStyle(style: AppCardStyle) {
        dataStore.setCardStyle(style)
    }

    override suspend fun setLanguageTag(tag: String) {
        dataStore.setLanguageTag(tag)
    }

    override suspend fun setHideInternalRecentFolders(enabled: Boolean) {
        dataStore.setHideInternalRecentFolders(enabled)
    }
}
