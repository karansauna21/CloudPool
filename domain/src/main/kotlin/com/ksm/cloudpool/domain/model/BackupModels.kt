package com.ksm.cloudpool.domain.model

enum class AutoBackupSchedule(val label: String, val intervalHours: Long?) {
    OFF("Off", null),
    DAILY("Daily", 24L),
    WEEKLY("Weekly", 24L * 7L),
}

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
) {
    /**
     * Strictly verified check required before "Free Up Space" may offer a local copy for deletion.
     */
    val isSafelyVerifiedForLocalRemoval: Boolean
        get() = verifiedOnDrive &&
            md5Hash.isNotBlank() &&
            sizeBytes > 0L &&
            driveFileId.isNotBlank() &&
            driveAccountEmail.isNotBlank() &&
            localUri.isNotBlank()
}

data class BackupPreferences(
    val wifiOnly: Boolean = true,
    val requireCharging: Boolean = true,
    val autoBackupSchedule: AutoBackupSchedule = AutoBackupSchedule.OFF,
    val lastAutoBackupAt: Long = 0L,
    val nextAutoBackupAt: Long = 0L,
    val onlySelectedFolders: Boolean = false,
    val skipVideosOnMobileData: Boolean = true,
)

data class BackupFolderRule(
    val folderKey: String,
    val displayName: String,
    val isIncluded: Boolean = true,
    val isCustomSaf: Boolean = false,
    val safTreeUri: String? = null,
)

data class DetectedDeviceFolder(
    val folderKey: String,
    val displayName: String,
    val itemCount: Int,
    val totalBytes: Long,
    val isIncluded: Boolean,
    val isCustomSaf: Boolean = false,
    val safTreeUri: String? = null,
)

data class FreeUpCandidate(
    val md5Hash: String,
    val sizeBytes: Long,
    val localUri: String,
    val displayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val driveAccountEmail: String,
    val driveFileId: String,
    val folderName: String,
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
