package com.ksm.cloudpool.domain.repository

import com.ksm.cloudpool.domain.model.AutoBackupSchedule
import com.ksm.cloudpool.domain.model.BackupFolderRule
import com.ksm.cloudpool.domain.model.BackupPreferences
import com.ksm.cloudpool.domain.model.BackupReceipt
import com.ksm.cloudpool.domain.model.BackupSummary
import kotlinx.coroutines.flow.Flow

interface BackupRepository {
    fun observeReceipts(limit: Int = 200): Flow<List<BackupReceipt>>
    fun observeSummary(): Flow<BackupSummary>
    fun observePreferences(): Flow<BackupPreferences>
    fun observeFolderRules(): Flow<List<BackupFolderRule>>
    suspend fun getFolderRules(): List<BackupFolderRule>
    suspend fun upsertFolderRule(rule: BackupFolderRule)
    suspend fun upsertFolderRules(rules: List<BackupFolderRule>)
    suspend fun deleteFolderRule(folderKey: String)
    suspend fun setWifiOnly(enabled: Boolean)
    suspend fun setOnlySelectedFolders(enabled: Boolean)
    suspend fun setSkipVideosOnMobileData(enabled: Boolean)
    suspend fun setRequireCharging(enabled: Boolean)
    suspend fun setAutoBackupSchedule(schedule: AutoBackupSchedule)
    suspend fun recordAutoBackupRun(completedAt: Long, nextScheduledAt: Long)
    suspend fun findReceipt(md5Hash: String, sizeBytes: Long): BackupReceipt?
    suspend fun findReceiptByDriveFile(accountEmail: String, driveFileId: String): BackupReceipt?
    suspend fun getAllVerifiedReceipts(): List<BackupReceipt>
    suspend fun saveReceipt(receipt: BackupReceipt)
    suspend fun clearReceiptsForAccount(accountEmail: String)
    suspend fun deleteReceipt(md5Hash: String, sizeBytes: Long)
}
