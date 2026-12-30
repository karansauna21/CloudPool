package com.ksm.cloudpool.domain.backup

import com.ksm.cloudpool.domain.model.DriveAccount

/**
 * Pure Kotlin auto-failover pool manager for pooled backups (e.g., 15 + 15 + 15 = 45 GB).
 * Orders connected accounts with the active account first, followed by remaining accounts
 * sorted by largest available free space descending.
 */
class BackupAccountPool(
    accounts: List<DriveAccount>,
) {
    private val orderedAccounts: List<DriveAccount> = accounts.sortedWith(
        compareByDescending<DriveAccount> { it.isActive }
            .thenByDescending { if (it.totalBytes > 0L) it.freeBytes else Long.MAX_VALUE },
    )

    private val exhaustedEmails = mutableSetOf<String>()
    private val reauthNeededEmails = mutableSetOf<String>()
    private val estimatedFreeBytes = orderedAccounts.associate { acc ->
        acc.email to (if (acc.totalBytes > 0L) acc.freeBytes else Long.MAX_VALUE)
    }.toMutableMap()

    val accounts: List<DriveAccount>
        get() = orderedAccounts

    /**
     * Selects the next eligible account with enough estimated free space for [fileSizeBytes].
     * Falls back to accounts whose quota is unknown (totalBytes <= 0).
     */
    fun selectNextAccount(fileSizeBytes: Long): DriveAccount? =
        orderedAccounts.firstOrNull { acc ->
            acc.email !in exhaustedEmails &&
                acc.email !in reauthNeededEmails &&
                (estimatedFreeBytes[acc.email] ?: 0L) >= fileSizeBytes
        } ?: orderedAccounts.firstOrNull { acc ->
            acc.email !in exhaustedEmails &&
                acc.email !in reauthNeededEmails &&
                acc.totalBytes <= 0L
        }

    fun markQuotaExceeded(email: String) {
        exhaustedEmails += email
        estimatedFreeBytes[email] = 0L
    }

    fun markNeedsReauth(email: String) {
        reauthNeededEmails += email
    }

    fun recordUpload(email: String, uploadedBytes: Long) {
        val current = estimatedFreeBytes[email] ?: return
        if (current != Long.MAX_VALUE) {
            estimatedFreeBytes[email] = (current - uploadedBytes).coerceAtLeast(0L)
        }
    }

    fun hasAnyAvailableAccount(): Boolean =
        orderedAccounts.any { it.email !in exhaustedEmails && it.email !in reauthNeededEmails }

    fun allExhaustedByQuota(): Boolean =
        exhaustedEmails.isNotEmpty() && !hasAnyAvailableAccount()

    fun hasReauthFailures(): Boolean = reauthNeededEmails.isNotEmpty()

    companion object {
        fun isQuotaExceededError(
            httpCode: Int?,
            reason: String?,
            message: String,
        ): Boolean {
            val normalizedReason = reason?.lowercase().orEmpty()
            val normalizedMessage = message.lowercase()
            return httpCode == 507 ||
                (httpCode == 403 && (
                    normalizedReason.contains("storagequota") ||
                        normalizedReason.contains("quotaexceeded") ||
                        normalizedMessage.contains("storage quota") ||
                        normalizedMessage.contains("quota exceeded")
                    ))
        }
    }
}
