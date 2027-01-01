package com.ksm.cloudpool.domain.repository

import com.ksm.cloudpool.domain.model.AppLockPreferences
import com.ksm.cloudpool.domain.model.LockScope
import com.ksm.cloudpool.domain.model.LockTimeout
import com.ksm.cloudpool.domain.model.VaultItem
import kotlinx.coroutines.flow.Flow

interface SecurityRepository {
    fun observePreferences(): Flow<AppLockPreferences>
    fun observeVaultItems(): Flow<List<VaultItem>>
    suspend fun setAppLockEnabled(enabled: Boolean)
    suspend fun setPinHash(pinHash: String?)
    suspend fun setLockTimeout(timeout: LockTimeout)
    suspend fun setLockScope(scope: LockScope)
    suspend fun setVaultWarningAccepted(accepted: Boolean)
    suspend fun setVaultPassphraseVerifier(verifier: String)
    suspend fun setVaultRecoveryWrappedPassphrase(wrapped: String?)
    suspend fun setVaultPassphraseAndRecovery(verifier: String, wrapped: String?)
    suspend fun setPinAttemptState(failedAttempts: Int, lockedUntilMillis: Long)
    suspend fun saveVaultItem(item: VaultItem)
    suspend fun deleteVaultItem(id: String)
}
