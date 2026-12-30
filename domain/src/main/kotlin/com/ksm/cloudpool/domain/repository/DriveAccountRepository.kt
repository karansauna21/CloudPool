package com.ksm.cloudpool.domain.repository

import com.ksm.cloudpool.core.common.AppResult
import com.ksm.cloudpool.domain.model.DriveAccount
import kotlinx.coroutines.flow.Flow

interface DriveAccountRepository {
    fun observeAccounts(): Flow<List<DriveAccount>>
    suspend fun getAccounts(): List<DriveAccount>
    suspend fun getActiveAccount(): DriveAccount?
    suspend fun upsertAccount(account: DriveAccount)
    suspend fun setActiveAccount(email: String)
    suspend fun refreshAccountProfile(
        emailHint: String?,
        accessToken: String,
    ): AppResult<DriveAccount>
    suspend fun markNeedsReauth(email: String, needsReauth: Boolean)
    /**
     * Disconnects an account locally only (clears local record/index/token cache).
     * Never deletes any file on Google Drive.
     */
    suspend fun removeAccount(email: String)
}
