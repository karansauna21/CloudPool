package com.ksm.cloudpool.domain.backup

import com.ksm.cloudpool.domain.model.BackupReceipt
import com.ksm.cloudpool.domain.repository.BackupRepository

/**
 * Checks the global (md5Hash, sizeBytes) receipt table regardless of which Google
 * account or backup job originally uploaded the file.
 */
class GlobalDedupChecker(
    private val backupRepository: BackupRepository,
) {
    /**
     * Returns the existing verified [BackupReceipt] if identical content is already
     * backed up on ANY connected Drive account, or null if it needs uploading.
     */
    suspend fun findExistingVerifiedCopy(
        md5Hash: String,
        sizeBytes: Long,
    ): BackupReceipt? {
        if (md5Hash.isBlank() || sizeBytes <= 0L) return null
        val receipt = backupRepository.findReceipt(md5Hash, sizeBytes) ?: return null
        return receipt.takeIf { it.verifiedOnDrive }
    }
}
