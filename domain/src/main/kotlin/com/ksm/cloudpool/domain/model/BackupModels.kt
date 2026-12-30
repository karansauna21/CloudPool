package com.ksm.cloudpool.domain.model

/**
 * Global deduplication receipt indexed by (md5Hash, sizeBytes).
 * Not restricted per email or backup job: once verified on Drive 1,
 * Drives 2 and 3 automatically skip the exact same content.
 */
data class BackupReceipt(
    val md5Hash: String,
    val sizeBytes: Long,
    val driveAccountEmail: String,
    val driveFileId: String,
    val folderName: String,
    val displayName: String,
    val mimeType: String,
    val localUri: String,
    val backedUpAt: Long,
    val verifiedOnDrive: Boolean = true,
)

data class BackupPreferences(
    val wifiOnly: Boolean = true,
)

data class AccountBackupCount(
    val accountEmail: String,
    val fileCount: Int,
    val totalBytes: Long,
)

data class FolderBackupCount(
    val folderName: String,
    val fileCount: Int,
)

data class BackupSummary(
    val totalFiles: Int = 0,
    val totalBytes: Long = 0L,
    val byAccount: List<AccountBackupCount> = emptyList(),
    val byFolder: List<FolderBackupCount> = emptyList(),
)

data class BackupProgress(
    val isRunning: Boolean = false,
    val uploadedCount: Int = 0,
    val skippedDuplicates: Int = 0,
    val failedCount: Int = 0,
    val totalDiscovered: Int = 0,
    val currentFileName: String = "",
    val currentAccountEmail: String = "",
    val statusText: String = "",
    val allAccountsFull: Boolean = false,
)
