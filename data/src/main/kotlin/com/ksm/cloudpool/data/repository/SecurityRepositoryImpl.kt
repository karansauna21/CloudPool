package com.ksm.cloudpool.data.repository

import com.ksm.cloudpool.data.local.dao.VaultItemDao
import com.ksm.cloudpool.data.local.entity.VaultItemEntity
import com.ksm.cloudpool.data.local.preferences.AppLockPreferencesDataStore
import com.ksm.cloudpool.domain.model.AppLockPreferences
import com.ksm.cloudpool.domain.model.LockScope
import com.ksm.cloudpool.domain.model.LockTimeout
import com.ksm.cloudpool.domain.model.VaultItem
import com.ksm.cloudpool.domain.repository.SecurityRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SecurityRepositoryImpl(
    private val dataStore: AppLockPreferencesDataStore,
    private val vaultItemDao: VaultItemDao,
) : SecurityRepository {
    override fun observePreferences(): Flow<AppLockPreferences> = dataStore.observe()

    override fun observeVaultItems(): Flow<List<VaultItem>> =
        vaultItemDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun setAppLockEnabled(enabled: Boolean) = dataStore.setAppLockEnabled(enabled)
    override suspend fun setPinHash(pinHash: String?) = dataStore.setPinHash(pinHash)
    override suspend fun setLockTimeout(timeout: LockTimeout) = dataStore.setLockTimeout(timeout)
    override suspend fun setLockScope(scope: LockScope) = dataStore.setLockScope(scope)
    override suspend fun setVaultWarningAccepted(accepted: Boolean) = dataStore.setVaultWarningAccepted(accepted)
    override suspend fun setVaultPassphraseVerifier(verifier: String) = dataStore.setVaultPassphraseVerifier(verifier)
    override suspend fun setVaultRecoveryWrappedPassphrase(wrapped: String?) =
        dataStore.setVaultRecoveryWrappedPassphrase(wrapped)
    override suspend fun setVaultPassphraseAndRecovery(verifier: String, wrapped: String?) =
        dataStore.setVaultPassphraseAndRecovery(verifier, wrapped)
    override suspend fun setPinAttemptState(failedAttempts: Int, lockedUntilMillis: Long) =
        dataStore.setPinAttemptState(failedAttempts, lockedUntilMillis)
    override suspend fun saveVaultItem(item: VaultItem) = vaultItemDao.upsert(VaultItemEntity.fromDomain(item))
    override suspend fun deleteVaultItem(id: String) = vaultItemDao.deleteById(id)
}
