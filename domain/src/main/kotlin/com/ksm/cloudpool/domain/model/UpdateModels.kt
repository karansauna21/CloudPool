package com.ksm.cloudpool.domain.model

data class AppUpdateInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkName: String?,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val sha256Checksum: String?,
    val publishedAt: String?,
)

data class UpdatePreferences(
    val autoCheckEnabled: Boolean = true,
    val lastCheckedAtMillis: Long = 0L,
    val dismissedTag: String? = null,
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String, val latestTag: String?) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
    data object Skipped : UpdateCheckResult
}
