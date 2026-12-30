package com.ksm.cloudpool.feature.login

import com.ksm.cloudpool.domain.model.DriveAccount

data class LoginUiState(
    val isAuthorizing: Boolean = false,
    val errorMessage: String? = null,
    val connectedAccounts: List<DriveAccount> = emptyList(),
)
