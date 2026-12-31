package com.ksm.cloudpool.domain.repository

import com.ksm.cloudpool.domain.model.AppCardStyle
import com.ksm.cloudpool.domain.model.AppColorPalette
import com.ksm.cloudpool.domain.model.AppThemeMode
import com.ksm.cloudpool.domain.model.ThemePreferences
import kotlinx.coroutines.flow.Flow

interface PreferencesRepository {
    fun observeThemePreferences(): Flow<ThemePreferences>
    suspend fun setThemeMode(mode: AppThemeMode)
    suspend fun setDynamicColor(enabled: Boolean)
    suspend fun setColorPalette(palette: AppColorPalette)
    suspend fun setCardStyle(style: AppCardStyle)
    suspend fun setLanguageTag(tag: String)
    suspend fun setHideInternalRecentFolders(enabled: Boolean)
}
