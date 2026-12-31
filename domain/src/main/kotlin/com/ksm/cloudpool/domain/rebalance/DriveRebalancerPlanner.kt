package com.ksm.cloudpool.domain.rebalance

import com.ksm.cloudpool.domain.model.DriveAccount
import com.ksm.cloudpool.domain.model.DriveFile

data class RebalanceSuggestion(
    val file: DriveFile,
    val sourceAccount: DriveAccount?,
    val targetAccount: DriveAccount?,
    val canMove: Boolean,
)

object DriveRebalancerPlanner {

    fun findLargestFiles(
        files: List<DriveFile>,
        limit: Int = 50,
    ): List<DriveFile> = files
        .filter { !it.isFolder && !it.isTrashed && it.sizeBytes > 0L }
        .sortedByDescending { it.sizeBytes }
        .take(limit)

    /**
     * Picks the best destination Drive account for moving [file]:
     * - Must be a different account from the file's current account
     * - Must not require re-authentication
     * - Must have enough free space (at least `file.sizeBytes`)
     * - Prefers the account with the most free space
     */
    fun suggestTargetAccount(
        file: DriveFile,
        accounts: List<DriveAccount>,
    ): DriveAccount? {
        return accounts
            .filter { acc ->
                !acc.email.equals(file.accountEmail, ignoreCase = true) &&
                    !acc.needsReauth &&
                    acc.freeBytes >= file.sizeBytes
            }
            .maxByOrNull { it.freeBytes }
    }

    fun buildSuggestions(
        files: List<DriveFile>,
        accounts: List<DriveAccount>,
        limit: Int = 50,
    ): List<RebalanceSuggestion> {
        val byEmail = accounts.associateBy { it.email.lowercase() }
        return findLargestFiles(files, limit).map { file ->
            val target = suggestTargetAccount(file, accounts)
            RebalanceSuggestion(
                file = file,
                sourceAccount = byEmail[file.accountEmail.lowercase()],
                targetAccount = target,
                canMove = target != null,
            )
        }
    }
}
