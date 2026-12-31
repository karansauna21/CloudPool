package com.ksm.cloudpool.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.ksm.cloudpool.data.local.entity.BackupReceiptEntity
import kotlinx.coroutines.flow.Flow

data class AccountBackupAggregation(
    val driveAccountEmail: String,
    val fileCount: Int,
    val totalBytes: Long,
)

data class FolderBackupAggregation(
    val folderName: String,
    val fileCount: Int,
)

@Dao
interface BackupReceiptDao {
    @Query("SELECT * FROM backup_receipts ORDER BY backedUpAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<BackupReceiptEntity>>

    @Query(
        "SELECT driveAccountEmail, COUNT(*) AS fileCount, COALESCE(SUM(sizeBytes), 0) AS totalBytes " +
            "FROM backup_receipts WHERE verifiedOnDrive = 1 " +
            "GROUP BY driveAccountEmail ORDER BY fileCount DESC",
    )
    fun observeAccountCounts(): Flow<List<AccountBackupAggregation>>

    @Query(
        "SELECT folderName, COUNT(*) AS fileCount " +
            "FROM backup_receipts WHERE verifiedOnDrive = 1 " +
            "GROUP BY folderName ORDER BY fileCount DESC",
    )
    fun observeFolderCounts(): Flow<List<FolderBackupAggregation>>

    @Query("SELECT * FROM backup_receipts WHERE verifiedOnDrive = 1 ORDER BY backedUpAt DESC")
    suspend fun getAllVerified(): List<BackupReceiptEntity>

    @Query("SELECT * FROM backup_receipts WHERE md5Hash = :md5Hash AND sizeBytes = :sizeBytes LIMIT 1")
    suspend fun findGlobal(md5Hash: String, sizeBytes: Long): BackupReceiptEntity?

    @Query(
        "SELECT * FROM backup_receipts " +
            "WHERE driveAccountEmail = :accountEmail AND driveFileId = :driveFileId LIMIT 1",
    )
    suspend fun findByDriveFile(accountEmail: String, driveFileId: String): BackupReceiptEntity?

    @Upsert
    suspend fun upsert(receipt: BackupReceiptEntity)

    @Query("DELETE FROM backup_receipts WHERE driveAccountEmail = :accountEmail")
    suspend fun deleteForAccount(accountEmail: String)

    @Query("DELETE FROM backup_receipts WHERE md5Hash = :md5Hash AND sizeBytes = :sizeBytes")
    suspend fun deleteByHashAndSize(md5Hash: String, sizeBytes: Long)
}
