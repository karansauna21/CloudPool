package com.ksm.cloudpool.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import com.ksm.cloudpool.domain.model.BackupReceipt

/**
 * Global deduplication receipt table indexed strictly by (md5Hash, sizeBytes).
 * NOT scoped per Google account or backup job: once a file is verified on any
 * connected Drive (e.g., Drive 1), Drive 2 and Drive 3 automatically skip it.
 */
@Entity(
    tableName = "backup_receipts",
    primaryKeys = ["md5Hash", "sizeBytes"],
    indices = [
        Index(value = ["driveAccountEmail"]),
        Index(value = ["driveAccountEmail", "driveFileId"]),
        Index(value = ["folderName"]),
        Index(value = ["backedUpAt"]),
    ],
)
data class BackupReceiptEntity(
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
    fun toDomain(): BackupReceipt = BackupReceipt(
        md5Hash = md5Hash,
        sizeBytes = sizeBytes,
        driveAccountEmail = driveAccountEmail,
        driveFileId = driveFileId,
        folderName = folderName,
        displayName = displayName,
        mimeType = mimeType,
        localUri = localUri,
        backedUpAt = backedUpAt,
        verifiedOnDrive = verifiedOnDrive,
    )

    companion object {
        fun fromDomain(receipt: BackupReceipt): BackupReceiptEntity = BackupReceiptEntity(
            md5Hash = receipt.md5Hash,
            sizeBytes = receipt.sizeBytes,
            driveAccountEmail = receipt.driveAccountEmail,
            driveFileId = receipt.driveFileId,
            folderName = receipt.folderName,
            displayName = receipt.displayName,
            mimeType = receipt.mimeType,
            localUri = receipt.localUri,
            backedUpAt = receipt.backedUpAt,
            verifiedOnDrive = receipt.verifiedOnDrive,
        )
    }
}
