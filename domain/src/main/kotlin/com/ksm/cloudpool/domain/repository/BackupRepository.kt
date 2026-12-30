package com.ksm.cloudpool.domain.repository

import com.ksm.cloudpool.domain.model.BackupPreferences
import com.ksm.cloudpool.domain.model.BackupReceipt
import com.ksm.cloudpool.domain.model.BackupSummary
import kotlinx.coroutines.flow.Flow

interface BackupRepository {
    fun observeReceipts(limit: Int = 200): Flow<List<BackupReceipt>>
    fun observeSummary(): Flow<BackupSummary>
    fun observePreferences(): Flow<BackupPreferences>
    suspend fun setWifiOnly(enabled: Boolean)
    suspend fun findReceipt(md5Hash: String, sizeBytes: Long): BackupReceipt?
    suspend fun findReceiptByDriveFile(accountEmail: String, driveFileId: String): BackupReceipt?
    suspend fun saveReceipt(receipt: BackupReceipt)
    suspend fun clearReceiptsForAccount(accountEmail: String)
}
