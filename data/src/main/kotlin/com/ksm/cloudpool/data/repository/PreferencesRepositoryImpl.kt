package com.ksm.cloudpool.data.repository

import com.ksm.cloudpool.data.local.preferences.ThemePreferencesDataStore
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
}
