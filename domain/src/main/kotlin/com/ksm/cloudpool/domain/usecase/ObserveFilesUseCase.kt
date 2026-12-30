package com.ksm.cloudpool.domain.usecase

import com.ksm.cloudpool.domain.model.DriveFile
import com.ksm.cloudpool.domain.repository.DriveFileRepository
import kotlinx.coroutines.flow.Flow

class ObserveFilesUseCase(
    private val fileRepository: DriveFileRepository,
) {
    operator fun invoke(
        query: String = "",
        accountEmail: String? = null,
    ): Flow<List<DriveFile>> = when {
        query.isNotBlank() -> fileRepository.searchFiles(query.trim(), accountEmail)
        accountEmail != null -> fileRepository.observeFilesForAccount(accountEmail)
        else -> fileRepository.observeAllFiles()
    }
}
