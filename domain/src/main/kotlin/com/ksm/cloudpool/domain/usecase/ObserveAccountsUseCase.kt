package com.ksm.cloudpool.domain.usecase

import com.ksm.cloudpool.domain.model.DriveAccount
import com.ksm.cloudpool.domain.repository.DriveAccountRepository
import kotlinx.coroutines.flow.Flow

class ObserveAccountsUseCase(
    private val accountRepository: DriveAccountRepository,
) {
    operator fun invoke(): Flow<List<DriveAccount>> = accountRepository.observeAccounts()
}
