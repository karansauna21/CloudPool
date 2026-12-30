package com.ksm.cloudpool.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.ksm.cloudpool.domain.model.TransferDirection
import com.ksm.cloudpool.domain.model.TransferItem
import com.ksm.cloudpool.domain.model.TransferStatus

@Entity(
    tableName = "transfer_queue",
    indices = [
        Index(value = ["status"]),
        Index(value = ["updatedAt"]),
    ],
)
data class TransferEntity(
    @PrimaryKey val id: String,
    val direction: String,
    val status: String,
    val fileName: String,
    val mimeType: String,
    val accountEmail: String,
    val localUri: String,
    val driveFileId: String?,
    val parentFolderId: String?,
    val totalBytes: Long,
    val transferredBytes: Long,
    val errorMessage: String?,
    val createdAt: Long,
    val updatedAt: Long,
) {
    fun toDomain(): TransferItem = TransferItem(
        id = id,
        direction = runCatching { TransferDirection.valueOf(direction) }
            .getOrDefault(TransferDirection.UPLOAD),
        status = runCatching { TransferStatus.valueOf(status) }
            .getOrDefault(TransferStatus.QUEUED),
        fileName = fileName,
        mimeType = mimeType,
        accountEmail = accountEmail,
        localUri = localUri,
        driveFileId = driveFileId,
        parentFolderId = parentFolderId,
        totalBytes = totalBytes,
        transferredBytes = transferredBytes,
        errorMessage = errorMessage,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    companion object {
        fun fromDomain(item: TransferItem): TransferEntity = TransferEntity(
            id = item.id,
            direction = item.direction.name,
            status = item.status.name,
            fileName = item.fileName,
            mimeType = item.mimeType,
            accountEmail = item.accountEmail,
            localUri = item.localUri,
            driveFileId = item.driveFileId,
            parentFolderId = item.parentFolderId,
            totalBytes = item.totalBytes,
            transferredBytes = item.transferredBytes,
            errorMessage = item.errorMessage,
            createdAt = item.createdAt,
            updatedAt = item.updatedAt,
        )
    }
}
