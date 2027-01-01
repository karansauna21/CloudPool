package com.ksm.cloudpool.domain.model

enum class LockTimeout(val label: String, val millis: Long, val relockOnBackground: Boolean) {
    IMMEDIATE("Immediate", 0L, true),
    ONE_MINUTE("1 min", 60_000L, false),
    FIVE_MINUTES("5 min", 5 * 60_000L, false),
    AFTER_BACKGROUND("After backgrounding", 0L, true),
}

enum class LockScope(val label: String) {
    WHOLE_APP("Whole app"),
    SENSITIVE_TABS("Drives & Vault only"),
}

data class AppLockPreferences(
    val isEnabled: Boolean = false,
    val pinHash: String? = null,
    val timeout: LockTimeout = LockTimeout.IMMEDIATE,
    val scope: LockScope = LockScope.WHOLE_APP,
    val vaultWarningAccepted: Boolean = false,
    val vaultPassphraseVerifier: String? = null,
    val vaultRecoveryWrappedPassphrase: String? = null,
    val pinFailedAttempts: Int = 0,
    val pinLockedUntilMillis: Long = 0L,
) {
    val hasPinConfigured: Boolean
        get() = !pinHash.isNullOrBlank()

    val hasVaultConfigured: Boolean
        get() = !vaultPassphraseVerifier.isNullOrBlank()

    val hasVaultRecoveryKey: Boolean
        get() = !vaultRecoveryWrappedPassphrase.isNullOrBlank()
}

data class VaultItem(
    val id: String,
    val displayName: String,
    val obfuscatedName: String,
    val mimeType: String,
    val originalSizeBytes: Long,
    val encryptedSizeBytes: Long,
    val driveAccountEmail: String,
    val driveFileId: String,
    val createdAt: Long,
)
