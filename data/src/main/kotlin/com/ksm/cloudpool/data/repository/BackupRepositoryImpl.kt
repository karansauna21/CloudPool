package com.ksm.cloudpool.data.repository

import com.ksm.cloudpool.data.local.dao.BackupFolderRuleDao
import com.ksm.cloudpool.data.local.dao.BackupReceiptDao
import com.ksm.cloudpool.data.local.entity.BackupFolderRuleEntity
import com.ksm.cloudpool.data.local.entity.BackupReceiptEntity
import com.ksm.cloudpool.data.local.preferences.BackupPreferencesDataStore
import com.ksm.cloudpool.domain.model.AccountBackupCount
import com.ksm.cloudpool.domain.model.AutoBackupSchedule
import com.ksm.cloudpool.domain.model.BackupFolderRule
import com.ksm.cloudpool.domain.model.BackupPreferences
import com.ksm.cloudpool.domain.model.BackupReceipt
import com.ksm.cloudpool.domain.model.BackupSummary
import com.ksm.cloudpool.domain.model.FolderBackupCount
import com.ksm.cloudpool.domain.repository.BackupRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class BackupRepositoryImpl(
    private val receiptDao: BackupReceiptDao,
    private val folderRuleDao: BackupFolderRuleDao,
    private val preferencesDataStore: BackupPreferencesDataStore,
) : BackupRepository {

    override fun observeReceipts(limit: Int): Flow<List<BackupReceipt>> =
        receiptDao.observeRecent(limit).map { rows -> rows.map { it.toDomain() } }

    override fun observeSummary(): Flow<BackupSummary> = combine(
        receiptDao.observeAccountCounts(),
        receiptDao.observeFolderCounts(),
    ) { accounts, folders ->
        BackupSummary(
            totalFiles = accounts.sumOf { it.fileCount },
            totalBytes = accounts.sumOf { it.totalBytes },
            byAccount = accounts.map {
                AccountBackupCount(
                    accountEmail = it.driveAccountEmail,
                    fileCount = it.fileCount,
                    totalBytes = it.totalBytes,
                )
            },
            byFolder = folders.map {
                FolderBackupCount(
                    folderName = it.folderName,
                    fileCount = it.fileCount,
                )
            },
        )
    }

    override fun observePreferences(): Flow<BackupPreferences> = preferencesDataStore.observe()

    override fun observeFolderRules(): Flow<List<BackupFolderRule>> =
        folderRuleDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun getFolderRules(): List<BackupFolderRule> =
        folderRuleDao.getAll().map { it.toDomain() }

    override suspend fun upsertFolderRule(rule: BackupFolderRule) {
        folderRuleDao.upsert(BackupFolderRuleEntity.fromDomain(rule))
    }

    override suspend fun upsertFolderRules(rules: List<BackupFolderRule>) {
        if (rules.isNotEmpty()) {
            folderRuleDao.upsertAll(rules.map(BackupFolderRuleEntity::fromDomain))
        }
    }

    override suspend fun deleteFolderRule(folderKey: String) {
        folderRuleDao.deleteByKey(folderKey)
    }

    override suspend fun setWifiOnly(enabled: Boolean) {
        preferencesDataStore.setWifiOnly(enabled)
    }

    override suspend fun setOnlySelectedFolders(enabled: Boolean) {
        preferencesDataStore.setOnlySelectedFolders(enabled)
    }

    override suspend fun setSkipVideosOnMobileData(enabled: Boolean) {
        preferencesDataStore.setSkipVideosOnMobileData(enabled)
    }

    override suspend fun setRequireCharging(enabled: Boolean) {
        preferencesDataStore.setRequireCharging(enabled)
    }

    override suspend fun setAutoBackupSchedule(schedule: AutoBackupSchedule) {
        preferencesDataStore.setAutoBackupSchedule(schedule)
    }

    override suspend fun recordAutoBackupRun(completedAt: Long, nextScheduledAt: Long) {
        preferencesDataStore.recordAutoBackupRun(completedAt, nextScheduledAt)
    }

    override suspend fun findReceipt(md5Hash: String, sizeBytes: Long): BackupReceipt? =
        receiptDao.findGlobal(md5Hash, sizeBytes)?.toDomain()

    override suspend fun findReceiptByDriveFile(
        accountEmail: String,
        driveFileId: String,
    ): BackupReceipt? = receiptDao.findByDriveFile(accountEmail, driveFileId)?.toDomain()

    override suspend fun getAllVerifiedReceipts(): List<BackupReceipt> =
        receiptDao.getAllVerified().map { it.toDomain() }

    override suspend fun saveReceipt(receipt: BackupReceipt) {
        receiptDao.upsert(BackupReceiptEntity.fromDomain(receipt))
    }

    override suspend fun clearReceiptsForAccount(accountEmail: String) {
        receiptDao.deleteForAccount(accountEmail)
    }

    override suspend fun deleteReceipt(md5Hash: String, sizeBytes: Long) {
        receiptDao.deleteByHashAndSize(md5Hash, sizeBytes)
    }
}
