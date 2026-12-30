package com.ksm.cloudpool.data.update

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import com.ksm.cloudpool.core.common.SemanticVersion
import com.ksm.cloudpool.domain.model.AppUpdateInfo
import com.ksm.cloudpool.domain.model.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("published_at") val publishedAt: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
private data class GitHubAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url") val downloadUrl: String = "",
    val digest: String? = null,
)

/**
 * Zero-tracking update checker that queries only the public GitHub Releases API:
 * `https://api.github.com/repos/<owner>/<repo>/releases/latest`.
 * No backend servers, no cookies, no user identifiers, and no analytics.
 */
class GitHubUpdateChecker(
    private val okHttpClient: OkHttpClient,
    private val owner: String,
    private val repo: String,
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    val releasesPageUrl: String
        get() = "https://github.com/$owner/$repo/releases/latest"

    suspend fun checkForUpdate(currentVersionName: String): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            if (owner.isBlank() || repo.isBlank()) {
                return@withContext UpdateCheckResult.Error("GitHub repository is not configured.")
            }

            val url = "https://api.github.com/repos/$owner/$repo/releases/latest"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "CloudPool-Android/$currentVersionName")
                .get()
                .build()

            try {
                okHttpClient.newCall(request).execute().use { response ->
                    when {
                        response.code == 404 -> {
                            return@withContext UpdateCheckResult.UpToDate(
                                currentVersion = currentVersionName,
                                latestTag = null,
                            )
                        }

                        !response.isSuccessful -> {
                            return@withContext UpdateCheckResult.Error(
                                "GitHub returned HTTP ${response.code}. Try again later.",
                            )
                        }
                    }

                    val bodyString = response.body?.string().orEmpty()
                    if (bodyString.isBlank()) {
                        return@withContext UpdateCheckResult.Error("Empty response from GitHub.")
                    }

                    val release = runCatching {
                        json.decodeFromString<GitHubReleaseDto>(bodyString)
                    }.getOrElse {
                        return@withContext UpdateCheckResult.Error("Could not parse release metadata.")
                    }

                    if (release.draft || release.tagName.isBlank()) {
                        return@withContext UpdateCheckResult.UpToDate(
                            currentVersion = currentVersionName,
                            latestTag = null,
                        )
                    }

                    val isNewer = SemanticVersion.isNewer(
                        currentVersion = currentVersionName,
                        candidateVersion = release.tagName,
                    )
                    if (!isNewer) {
                        return@withContext UpdateCheckResult.UpToDate(
                            currentVersion = currentVersionName,
                            latestTag = release.tagName,
                        )
                    }

                    val apkAsset = pickBestApkAsset(release.assets)
                    val checksumAsset = release.assets.firstOrNull { asset ->
                        val lower = asset.name.lowercase()
                        lower.endsWith(".sha256") || lower.endsWith(".sha256sum")
                    }

                    val sha256 = SemanticVersion.extractSha256(apkAsset?.digest)
                        ?: checksumAsset?.let { fetchChecksumAsset(it.downloadUrl, currentVersionName) }
                        ?: SemanticVersion.extractSha256(release.body)

                    val versionLabel = release.tagName.trimStart('v', 'V')
                    UpdateCheckResult.UpdateAvailable(
                        AppUpdateInfo(
                            tagName = release.tagName,
                            versionName = versionLabel,
                            title = release.name.ifBlank { "CloudPool ${release.tagName}" },
                            releaseNotes = release.body.trim().ifBlank { "No release notes provided." },
                            htmlUrl = release.htmlUrl.ifBlank { releasesPageUrl },
                            apkName = apkAsset?.name,
                            apkDownloadUrl = apkAsset?.downloadUrl?.takeIf { it.isNotBlank() },
                            apkSizeBytes = apkAsset?.size ?: 0L,
                            sha256Checksum = sha256,
                            publishedAt = release.publishedAt,
                        ),
                    )
                }
            } catch (_: IOException) {
                UpdateCheckResult.Error("Network unavailable while checking for updates.")
            }
        }

    private fun pickBestApkAsset(assets: List<GitHubAssetDto>): GitHubAssetDto? {
        val apks = assets.filter { it.name.lowercase().endsWith(".apk") && it.downloadUrl.isNotBlank() }
        return apks.firstOrNull { !it.name.lowercase().contains("debug") } ?: apks.firstOrNull()
    }

    private fun fetchChecksumAsset(downloadUrl: String, currentVersionName: String): String? {
        if (downloadUrl.isBlank()) return null
        return runCatching {
            val req = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "CloudPool-Android/$currentVersionName")
                .get()
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                SemanticVersion.extractSha256(resp.body?.string())
            }
        }.getOrNull()
    }

    companion object {
        /**
         * Enqueues the release APK download via Android's system [DownloadManager]
         * into the public Downloads directory with a completion notification.
         */
        fun enqueueApkDownload(context: Context, info: AppUpdateInfo): Long? {
            val url = info.apkDownloadUrl ?: return null
            val fileName = (info.apkName ?: "CloudPool-${info.tagName}.apk")
                .replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                ?: return null
            val request = DownloadManager.Request(Uri.parse(url))
                .setTitle("CloudPool ${info.tagName}")
                .setDescription("Downloading release APK…")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
            return runCatching { dm.enqueue(request) }.getOrNull()
        }
    }
}
