package com.ksm.cloudpool.domain.repository

import com.ksm.cloudpool.domain.model.AppThemeMode
import com.ksm.cloudpool.domain.model.ThemePreferences
import kotlinx.coroutines.flow.Flow

interface PreferencesRepository {
    fun observeThemePreferences(): Flow<ThemePreferences>
    suspend fun setThemeMode(mode: AppThemeMode)
    suspend fun setDynamicColor(enabled: Boolean)
}
