package com.ksm.cloudpool.domain.backup

import com.ksm.cloudpool.domain.model.BackupReceipt

data class BackupHealthReport(
    val totalReceipts: Int,
    val healthyCount: Int,
    val missingReceipts: List<BackupReceipt>,
    val unverifiedReceipts: List<BackupReceipt>,
    val connectedAccountsSkipped: Set<String>,
) {
    val healthPercent: Int
        get() = if (totalReceipts == 0) 100 else ((healthyCount * 100) / totalReceipts).coerceIn(0, 100)

    val issueCount: Int
        get() = missingReceipts.size + unverifiedReceipts.size
}

/**
 * Pure Kotlin evaluator comparing global backup receipts against the live synced
 * Drive file index so files accidentally deleted from Google Drive web are caught.
 */
object BackupHealthEvaluator {

    fun evaluate(
        receipts: List<BackupReceipt>,
        liveDriveFileKeys: Set<String>,
        syncedAccountEmails: Set<String>,
    ): BackupHealthReport {
        val syncedLower = syncedAccountEmails.map { it.lowercase() }.toSet()
        val missing = mutableListOf<BackupReceipt>()
        val unverified = mutableListOf<BackupReceipt>()
        val skippedAccounts = mutableSetOf<String>()
        var healthy = 0

        for (receipt in receipts) {
            if (!receipt.verifiedOnDrive || receipt.driveFileId.isBlank() || receipt.md5Hash.isBlank()) {
                unverified += receipt
                continue
            }
            val emailLower = receipt.driveAccountEmail.lowercase()
            if (emailLower !in syncedLower) {
                // Account isn't currently connected/synced — don't falsely mark its files missing!
                skippedAccounts += receipt.driveAccountEmail
                healthy++
                continue
            }
            val key = "${emailLower}_${receipt.driveFileId}"
            if (key in liveDriveFileKeys) {
                healthy++
            } else {
                missing += receipt
            }
        }

        return BackupHealthReport(
            totalReceipts = receipts.size,
            healthyCount = healthy,
            missingReceipts = missing,
            unverifiedReceipts = unverified,
            connectedAccountsSkipped = skippedAccounts,
        )
    }
}
