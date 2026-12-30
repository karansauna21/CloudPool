package com.ksm.cloudpool.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ksm.cloudpool.domain.model.AppLockPreferences
import com.ksm.cloudpool.domain.model.LockScope
import com.ksm.cloudpool.domain.model.LockTimeout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.securityDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cloudpool_security_prefs",
)

class AppLockPreferencesDataStore(
    private val context: Context,
) {
    private object Keys {
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val LOCK_TIMEOUT = stringPreferencesKey("lock_timeout")
        val LOCK_SCOPE = stringPreferencesKey("lock_scope")
        val VAULT_WARNING_ACCEPTED = booleanPreferencesKey("vault_warning_accepted")
        val VAULT_VERIFIER = stringPreferencesKey("vault_passphrase_verifier")
    }

    fun observe(): Flow<AppLockPreferences> = context.securityDataStore.data.map { prefs ->
        val timeout = runCatching {
            prefs[Keys.LOCK_TIMEOUT]?.let { LockTimeout.valueOf(it) } ?: LockTimeout.IMMEDIATE
        }.getOrDefault(LockTimeout.IMMEDIATE)
        val scope = runCatching {
            prefs[Keys.LOCK_SCOPE]?.let { LockScope.valueOf(it) } ?: LockScope.WHOLE_APP
        }.getOrDefault(LockScope.WHOLE_APP)

        AppLockPreferences(
            isEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            pinHash = prefs[Keys.PIN_HASH],
            timeout = timeout,
            scope = scope,
            vaultWarningAccepted = prefs[Keys.VAULT_WARNING_ACCEPTED] ?: false,
            vaultPassphraseVerifier = prefs[Keys.VAULT_VERIFIER],
        )
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setPinHash(pinHash: String?) {
        context.securityDataStore.edit {
            if (pinHash.isNullOrBlank()) it.remove(Keys.PIN_HASH) else it[Keys.PIN_HASH] = pinHash
        }
    }

    suspend fun setLockTimeout(timeout: LockTimeout) {
        context.securityDataStore.edit { it[Keys.LOCK_TIMEOUT] = timeout.name }
    }

    suspend fun setLockScope(scope: LockScope) {
        context.securityDataStore.edit { it[Keys.LOCK_SCOPE] = scope.name }
    }

    suspend fun setVaultWarningAccepted(accepted: Boolean) {
        context.securityDataStore.edit { it[Keys.VAULT_WARNING_ACCEPTED] = accepted }
    }

    suspend fun setVaultPassphraseVerifier(verifier: String) {
        context.securityDataStore.edit { it[Keys.VAULT_VERIFIER] = verifier }
    }
}
