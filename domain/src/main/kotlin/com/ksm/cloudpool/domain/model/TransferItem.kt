package com.ksm.cloudpool.domain.model

enum class TransferDirection {
    UPLOAD,
    DOWNLOAD,
}

enum class TransferStatus {
    QUEUED,
    ACTIVE,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED,
}

data class TransferItem(
    val id: String,
    val direction: TransferDirection,
    val status: TransferStatus,
    val fileName: String,
    val mimeType: String,
    val accountEmail: String,
    val localUri: String,
    val driveFileId: String? = null,
    val parentFolderId: String? = null,
    val totalBytes: Long = 0L,
    val transferredBytes: Long = 0L,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) {
            (transferredBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
        } else if (status == TransferStatus.COMPLETED) {
            1f
        } else {
            0f
        }
}
