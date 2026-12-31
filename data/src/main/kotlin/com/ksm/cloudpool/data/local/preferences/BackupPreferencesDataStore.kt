package com.ksm.cloudpool.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ksm.cloudpool.domain.model.AutoBackupSchedule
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
        val REQUIRE_CHARGING = booleanPreferencesKey("require_charging")
        val AUTO_BACKUP_SCHEDULE = stringPreferencesKey("auto_backup_schedule")
        val LAST_AUTO_BACKUP_AT = longPreferencesKey("last_auto_backup_at")
        val NEXT_AUTO_BACKUP_AT = longPreferencesKey("next_auto_backup_at")
        val ONLY_SELECTED_FOLDERS = booleanPreferencesKey("only_selected_folders")
        val SKIP_VIDEOS_ON_MOBILE = booleanPreferencesKey("skip_videos_on_mobile_data")
    }

    fun observe(): Flow<BackupPreferences> = context.backupDataStore.data.map { prefs ->
        val rawSchedule = prefs[Keys.AUTO_BACKUP_SCHEDULE]
        val schedule = runCatching {
            if (rawSchedule != null) AutoBackupSchedule.valueOf(rawSchedule) else AutoBackupSchedule.OFF
        }.getOrDefault(AutoBackupSchedule.OFF)

        BackupPreferences(
            wifiOnly = prefs[Keys.WIFI_ONLY] ?: true,
            requireCharging = prefs[Keys.REQUIRE_CHARGING] ?: true,
            autoBackupSchedule = schedule,
            lastAutoBackupAt = prefs[Keys.LAST_AUTO_BACKUP_AT] ?: 0L,
            nextAutoBackupAt = prefs[Keys.NEXT_AUTO_BACKUP_AT] ?: 0L,
            onlySelectedFolders = prefs[Keys.ONLY_SELECTED_FOLDERS] ?: false,
            skipVideosOnMobileData = prefs[Keys.SKIP_VIDEOS_ON_MOBILE] ?: true,
        )
    }

    suspend fun setWifiOnly(enabled: Boolean) {
        context.backupDataStore.edit { prefs -> prefs[Keys.WIFI_ONLY] = enabled }
    }

    suspend fun setOnlySelectedFolders(enabled: Boolean) {
        context.backupDataStore.edit { prefs -> prefs[Keys.ONLY_SELECTED_FOLDERS] = enabled }
    }

    suspend fun setSkipVideosOnMobileData(enabled: Boolean) {
        context.backupDataStore.edit { prefs -> prefs[Keys.SKIP_VIDEOS_ON_MOBILE] = enabled }
    }

    suspend fun setRequireCharging(enabled: Boolean) {
        context.backupDataStore.edit { prefs -> prefs[Keys.REQUIRE_CHARGING] = enabled }
    }

    suspend fun setAutoBackupSchedule(schedule: AutoBackupSchedule) {
        context.backupDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_SCHEDULE] = schedule.name
            val intervalHours = schedule.intervalHours
            prefs[Keys.NEXT_AUTO_BACKUP_AT] = if (intervalHours != null) {
                System.currentTimeMillis() + intervalHours * 60L * 60L * 1000L
            } else {
                0L
            }
        }
    }

    suspend fun recordAutoBackupRun(completedAt: Long, nextScheduledAt: Long) {
        context.backupDataStore.edit { prefs ->
            prefs[Keys.LAST_AUTO_BACKUP_AT] = completedAt
            prefs[Keys.NEXT_AUTO_BACKUP_AT] = nextScheduledAt
        }
    }
}
