package com.ksm.cloudpool.domain.model

data class DriveAccount(
    val email: String,
    val displayName: String,
    val photoUrl: String? = null,
    val totalBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val driveUsageBytes: Long = 0L,
    val trashBytes: Long = 0L,
    val lastSyncedAt: Long = 0L,
    val needsReauth: Boolean = false,
    val isActive: Boolean = false,
    val rootFolderId: String? = null,
    val changesPageToken: String? = null,
) {
    val freeBytes: Long
        get() = (totalBytes - usedBytes).coerceAtLeast(0L)
}
