package com.ksm.cloudpool.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ksm.cloudpool.domain.model.UpdatePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.updateDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cloudpool_update_prefs",
)

class UpdatePreferencesDataStore(
    private val context: Context,
) {
    private object Keys {
        val AUTO_CHECK_ENABLED = booleanPreferencesKey("auto_check_enabled")
        val LAST_CHECKED_AT = longPreferencesKey("last_checked_at_millis")
        val DISMISSED_TAG = stringPreferencesKey("dismissed_tag")
    }

    fun observe(): Flow<UpdatePreferences> = context.updateDataStore.data.map { prefs ->
        UpdatePreferences(
            autoCheckEnabled = prefs[Keys.AUTO_CHECK_ENABLED] ?: true,
            lastCheckedAtMillis = prefs[Keys.LAST_CHECKED_AT] ?: 0L,
            dismissedTag = prefs[Keys.DISMISSED_TAG],
        )
    }

    suspend fun setAutoCheckEnabled(enabled: Boolean) {
        context.updateDataStore.edit { prefs -> prefs[Keys.AUTO_CHECK_ENABLED] = enabled }
    }

    suspend fun recordCheckTime(checkedAtMillis: Long) {
        context.updateDataStore.edit { prefs -> prefs[Keys.LAST_CHECKED_AT] = checkedAtMillis }
    }

    suspend fun dismissTag(tag: String?) {
        context.updateDataStore.edit { prefs ->
            if (tag.isNullOrBlank()) {
                prefs.remove(Keys.DISMISSED_TAG)
            } else {
                prefs[Keys.DISMISSED_TAG] = tag
            }
        }
    }
}
