package com.ksm.cloudpool.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ksm.cloudpool.domain.model.AppLockPreferences
import com.ksm.cloudpool.domain.model.LockScope
import com.ksm.cloudpool.domain.model.LockTimeout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.securityDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cloudpool_security_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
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
        val VAULT_RECOVERY_WRAPPED = stringPreferencesKey("vault_recovery_wrapped_passphrase")
        val PIN_FAILED_ATTEMPTS = intPreferencesKey("pin_failed_attempts")
        val PIN_LOCKED_UNTIL_MILLIS = longPreferencesKey("pin_locked_until_millis")
    }

    fun observe(): Flow<AppLockPreferences> = context.securityDataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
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
                vaultRecoveryWrappedPassphrase = prefs[Keys.VAULT_RECOVERY_WRAPPED],
                pinFailedAttempts = prefs[Keys.PIN_FAILED_ATTEMPTS] ?: 0,
                pinLockedUntilMillis = prefs[Keys.PIN_LOCKED_UNTIL_MILLIS] ?: 0L,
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

    suspend fun setVaultRecoveryWrappedPassphrase(wrapped: String?) {
        context.securityDataStore.edit {
            if (wrapped.isNullOrBlank()) it.remove(Keys.VAULT_RECOVERY_WRAPPED)
            else it[Keys.VAULT_RECOVERY_WRAPPED] = wrapped
        }
    }

    suspend fun setVaultPassphraseAndRecovery(verifier: String, wrapped: String?) {
        context.securityDataStore.edit {
            it[Keys.VAULT_VERIFIER] = verifier
            if (wrapped.isNullOrBlank()) it.remove(Keys.VAULT_RECOVERY_WRAPPED)
            else it[Keys.VAULT_RECOVERY_WRAPPED] = wrapped
        }
    }

    suspend fun setPinAttemptState(failedAttempts: Int, lockedUntilMillis: Long) {
        context.securityDataStore.edit {
            it[Keys.PIN_FAILED_ATTEMPTS] = failedAttempts.coerceAtLeast(0)
            it[Keys.PIN_LOCKED_UNTIL_MILLIS] = lockedUntilMillis.coerceAtLeast(0L)
        }
    }
}
