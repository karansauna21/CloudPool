package com.ksm.cloudpool.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.ksm.cloudpool.domain.model.BackupPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.backupDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cloudpool_backup_prefs",
)

class BackupPreferencesDataStore(
    private val context: Context,
) {
    private object Keys {
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
    }

    fun observe(): Flow<BackupPreferences> = context.backupDataStore.data.map { prefs ->
        BackupPreferences(
            wifiOnly = prefs[Keys.WIFI_ONLY] ?: true,
        )
    }

    suspend fun setWifiOnly(enabled: Boolean) {
        context.backupDataStore.edit { prefs ->
            prefs[Keys.WIFI_ONLY] = enabled
        }
    }
}
