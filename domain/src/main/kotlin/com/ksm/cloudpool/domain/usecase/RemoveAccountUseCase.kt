package com.ksm.cloudpool.domain.usecase

import com.ksm.cloudpool.domain.repository.BackupRepository
import com.ksm.cloudpool.domain.repository.DriveAccountRepository
import com.ksm.cloudpool.domain.repository.DriveFileRepository

class RemoveAccountUseCase(
    private val accountRepository: DriveAccountRepository,
    private val fileRepository: DriveFileRepository,
    private val backupRepository: BackupRepository,
) {
    suspend operator fun invoke(email: String) {
        fileRepository.deleteCachedFilesForAccount(email)
        backupRepository.clearReceiptsForAccount(email)
        accountRepository.removeAccount(email)
    }
}
