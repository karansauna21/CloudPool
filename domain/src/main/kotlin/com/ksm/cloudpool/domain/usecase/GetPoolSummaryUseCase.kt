package com.ksm.cloudpool.domain.usecase

import com.ksm.cloudpool.domain.model.PoolSummary
import com.ksm.cloudpool.domain.repository.DriveAccountRepository
import com.ksm.cloudpool.domain.repository.DriveFileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class GetPoolSummaryUseCase(
    private val accountRepository: DriveAccountRepository,
    private val fileRepository: DriveFileRepository,
) {
    operator fun invoke(): Flow<PoolSummary> = combine(
        accountRepository.observeAccounts(),
        fileRepository.observeAllFiles(),
    ) { accounts, files ->
        PoolSummary(
            accountCount = accounts.size,
            totalBytes = accounts.sumOf { it.totalBytes },
            usedBytes = accounts.sumOf { it.usedBytes },
            fileCount = files.size,
        )
    }
}
