package com.ksm.cloudpool.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.ksm.cloudpool.domain.model.DriveAccount

/**
 * Persists only Google account identity, quota metadata, active state, and
 * incremental Drive Changes API cursor. OAuth access tokens are NEVER stored here.
 */
@Entity(tableName = "drive_accounts")
data class DriveAccountEntity(
    @PrimaryKey val email: String,
    val displayName: String,
    val photoUrl: String?,
    val totalBytes: Long,
    val usedBytes: Long,
    val driveUsageBytes: Long,
    val trashBytes: Long,
    val lastSyncedAt: Long,
    val needsReauth: Boolean,
    val isActive: Boolean = false,
    val rootFolderId: String? = null,
    val changesPageToken: String? = null,
) {
    fun toDomain(): DriveAccount = DriveAccount(
        email = email,
        displayName = displayName,
        photoUrl = photoUrl,
        totalBytes = totalBytes,
        usedBytes = usedBytes,
        driveUsageBytes = driveUsageBytes,
        trashBytes = trashBytes,
        lastSyncedAt = lastSyncedAt,
        needsReauth = needsReauth,
        isActive = isActive,
        rootFolderId = rootFolderId,
        changesPageToken = changesPageToken,
    )

    companion object {
        fun fromDomain(account: DriveAccount): DriveAccountEntity = DriveAccountEntity(
            email = account.email,
            displayName = account.displayName,
            photoUrl = account.photoUrl,
            totalBytes = account.totalBytes,
            usedBytes = account.usedBytes,
            driveUsageBytes = account.driveUsageBytes,
            trashBytes = account.trashBytes,
            lastSyncedAt = account.lastSyncedAt,
            needsReauth = account.needsReauth,
            isActive = account.isActive,
            rootFolderId = account.rootFolderId,
            changesPageToken = account.changesPageToken,
        )
    }
}
