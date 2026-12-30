package com.ksm.cloudpool.data.repository

import com.ksm.cloudpool.core.common.AppResult
import com.ksm.cloudpool.data.auth.AccessTokenCache
import com.ksm.cloudpool.data.local.dao.DriveAccountDao
import com.ksm.cloudpool.data.local.entity.DriveAccountEntity
import com.ksm.cloudpool.data.remote.DriveApiClient
import com.ksm.cloudpool.domain.model.DriveAccount
import com.ksm.cloudpool.domain.repository.DriveAccountRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DriveAccountRepositoryImpl(
    private val accountDao: DriveAccountDao,
    private val driveApiClient: DriveApiClient,
    private val tokenCache: AccessTokenCache,
) : DriveAccountRepository {

    override fun observeAccounts(): Flow<List<DriveAccount>> =
        accountDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun getAccounts(): List<DriveAccount> =
        accountDao.getAll().map { it.toDomain() }

    override suspend fun getActiveAccount(): DriveAccount? =
        accountDao.getActive()?.toDomain()

    override suspend fun upsertAccount(account: DriveAccount) {
        accountDao.upsert(DriveAccountEntity.fromDomain(account))
    }

    override suspend fun setActiveAccount(email: String) {
        accountDao.setActiveAccount(email)
    }

    override suspend fun refreshAccountProfile(
        emailHint: String?,
        accessToken: String,
    ): AppResult<DriveAccount> {
        return when (val result = driveApiClient.fetchAbout(accessToken)) {
            is AppResult.Success -> {
                val about = result.data
                val resolvedEmail = about.user?.emailAddress?.takeIf { it.isNotBlank() }
                    ?: emailHint?.takeIf { it.isNotBlank() }
                    ?: return AppResult.Error("Could not determine Google account email.")

                // Keep access token strictly in memory — never persisted to Room/disk.
                tokenCache.put(resolvedEmail, accessToken)

                val existing = accountDao.getByEmail(resolvedEmail)
                val hasAnyActive = accountDao.getActive() != null
                val rootFolderId = existing?.rootFolderId
                    ?: when (val root = driveApiClient.fetchRootFolderId(accessToken)) {
                        is AppResult.Success -> root.data
                        is AppResult.Error -> null
                    }

                val quota = about.storageQuota
                val account = DriveAccount(
                    email = resolvedEmail,
                    displayName = about.user?.displayName?.takeIf { it.isNotBlank() }
                        ?: existing?.displayName
                        ?: resolvedEmail.substringBefore("@"),
                    photoUrl = about.user?.photoLink ?: existing?.photoUrl,
                    totalBytes = quota?.limit?.toLongOrNull() ?: existing?.totalBytes ?: 0L,
                    usedBytes = quota?.usage?.toLongOrNull() ?: existing?.usedBytes ?: 0L,
                    driveUsageBytes = quota?.usageInDrive?.toLongOrNull() ?: existing?.driveUsageBytes ?: 0L,
                    trashBytes = quota?.usageInDriveTrash?.toLongOrNull() ?: existing?.trashBytes ?: 0L,
                    lastSyncedAt = existing?.lastSyncedAt ?: 0L,
                    needsReauth = false,
                    isActive = existing?.isActive ?: !hasAnyActive,
                    rootFolderId = rootFolderId,
                    changesPageToken = existing?.changesPageToken,
                )
                accountDao.upsert(DriveAccountEntity.fromDomain(account))
                AppResult.Success(account)
            }

            is AppResult.Error -> result
        }
    }

    override suspend fun markNeedsReauth(email: String, needsReauth: Boolean) {
        accountDao.setNeedsReauth(email, needsReauth)
    }

    /**
     * Disconnects locally only: removes the in-memory token and deletes the local
     * account record (cascading local cached files). Never modifies Google Drive.
     */
    override suspend fun removeAccount(email: String) {
        tokenCache.remove(email)
        accountDao.disconnectAccount(email)
    }
}
