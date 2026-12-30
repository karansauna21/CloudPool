package com.ksm.cloudpool.domain.backup

import com.ksm.cloudpool.domain.model.BackupReceipt

/**
 * Pure Kotlin eligibility filter for "Free Up Space".
 * Guarantees unverified or incomplete backup receipts are never marked for local deletion.
 */
object FreeUpEligibility {

    fun isEligibleForLocalRemoval(
        receipt: BackupReceipt,
        localFileExists: Boolean,
        localFileSizeBytes: Long? = receipt.sizeBytes,
    ): Boolean {
        if (!localFileExists) return false
        if (!receipt.isSafelyVerifiedForLocalRemoval) return false
        if (localFileSizeBytes != null && localFileSizeBytes != receipt.sizeBytes) return false
        return true
    }

    fun filterEligible(
        receipts: List<BackupReceipt>,
        localFileExists: (String) -> Boolean,
        localFileSize: ((String) -> Long?)? = null,
    ): List<BackupReceipt> = receipts
        .filter { receipt ->
            isEligibleForLocalRemoval(
                receipt = receipt,
                localFileExists = localFileExists(receipt.localUri),
                localFileSizeBytes = localFileSize?.invoke(receipt.localUri) ?: receipt.sizeBytes,
            )
        }
        .distinctBy { it.localUri }
}
