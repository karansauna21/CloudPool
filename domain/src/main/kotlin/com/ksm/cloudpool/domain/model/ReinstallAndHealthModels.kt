package com.ksm.cloudpool.domain.model

data class MasterIndexEntry(
    val md5: String,
    val size: Long,
    val name: String,
    val folder: String,
    val email: String,
    val fileId: String,
    val ts: Long,
    val mime: String = "application/octet-stream",
    val uri: String = "",
)

data class MasterIndexCatalog(
    val version: Int = 1,
    val updatedAt: Long,
    val entries: List<MasterIndexEntry>,
)

data class CleanerMediaItem(
    val uri: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedTimeMillis: Long,
    val isVideo: Boolean,
)

data class DuplicateGroupUi(
    val groupId: String,
    val isSimilarMatch: Boolean,
    val keepItem: CleanerMediaItem,
    val extraItems: List<CleanerMediaItem>,
    val reclaimableBytes: Long,
)

data class AlertPreferences(
    val lowQuotaThresholdBytes: Long = DEFAULT_LOW_QUOTA_BYTES,
) {
    companion object {
        const val DEFAULT_LOW_QUOTA_BYTES = 1024L * 1024L * 1024L // 1 GB
    }
}
