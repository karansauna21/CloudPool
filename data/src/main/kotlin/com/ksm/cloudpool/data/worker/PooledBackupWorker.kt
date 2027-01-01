package com.ksm.cloudpool.data.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.ksm.cloudpool.core.common.AppDispatchers
import com.ksm.cloudpool.core.common.AppResult
import com.ksm.cloudpool.core.common.BackupClassifier
import com.ksm.cloudpool.data.alerts.AccountHealthMonitor
import com.ksm.cloudpool.data.auth.AccessTokenCache
import com.ksm.cloudpool.data.auth.GoogleDriveAuthClient
import com.ksm.cloudpool.data.backup.DeviceMediaScanner
import com.ksm.cloudpool.data.backup.MasterIndexManager
import com.ksm.cloudpool.data.local.CloudPoolDatabase
import com.ksm.cloudpool.data.local.entity.BackupReceiptEntity
import com.ksm.cloudpool.data.local.entity.DriveFileEntity
import com.ksm.cloudpool.data.remote.DriveApiClient
import com.ksm.cloudpool.data.repository.BackupRepositoryImpl
import com.ksm.cloudpool.data.repository.DriveAccountRepositoryImpl
import com.ksm.cloudpool.data.local.preferences.BackupPreferencesDataStore
import com.ksm.cloudpool.domain.backup.BackupAccountPool
import com.ksm.cloudpool.domain.backup.GlobalDedupChecker
import com.ksm.cloudpool.domain.model.DriveAccount
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import java.io.IOException
import java.time.Instant

/**
 * Streams eligible phone files directly to Google Drive (`CloudPool Backup/<Subfolder>`)
 * with:
 * - Zero temporary staging copies on disk
 * - Global deduplication via Room `backup_receipts` indexed by (md5Hash, sizeBytes)
 * - Automatic failover to the next connected Google account when quota is exceeded
 * - Foreground progress notification (dataSync) + exponential backoff retry on network drops
 */
class PooledBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = backupMutex.withLock {
        val provider = applicationContext as? DriveSyncDependenciesProvider
        val database = provider?.database ?: CloudPoolDatabase.create(applicationContext)
        val tokenCache = provider?.tokenCache ?: AccessTokenCache()
        val authClient = provider?.authClient ?: GoogleDriveAuthClient(applicationContext, tokenCache)
        val apiClient = provider?.driveApiClient ?: DriveApiClient(OkHttpClient(), AppDispatchers())

        val accountDao = database.driveAccountDao()
        val fileDao = database.driveFileDao()
        val receiptDao = database.backupReceiptDao()
        val folderRuleDao = database.backupFolderRuleDao()
        val backupPrefsStore = BackupPreferencesDataStore(applicationContext)
        val accountRepo = DriveAccountRepositoryImpl(accountDao, apiClient, tokenCache)
        val backupRepo = BackupRepositoryImpl(receiptDao, folderRuleDao, backupPrefsStore)
        val dedupChecker = GlobalDedupChecker(backupRepo)
        val scanner = DeviceMediaScanner(applicationContext)
        val isScheduledRun = inputData.getBoolean(KEY_IS_SCHEDULED, false)

        ensureNotificationChannel()

        val initialAccounts = accountDao.getAll().map { it.toDomain() }
        if (initialAccounts.isEmpty()) {
            return@withLock Result.failure(
                workDataOf(KEY_STATUS to "Connect at least one Google Drive account first."),
            )
        }

        val pool = BackupAccountPool(initialAccounts)
        val folderRules = backupRepo.getFolderRules()
        val backupPrefs = backupPrefsStore.observe().first()
        val onUnmetered = BackupScheduler.isOnUnmeteredNetwork(applicationContext)

        val candidates = scanner.scanEligibleFiles(
            folderRules = folderRules,
            onlySelectedFolders = backupPrefs.onlySelectedFolders,
        ).filter { candidate ->
            // Data-saver: optionally skip videos while on metered mobile data.
            !(backupPrefs.skipVideosOnMobileData && !onUnmetered && candidate.mimeType.startsWith("video/"))
        }
        val total = candidates.size

        setForegroundSafely(
            createForegroundInfo(
                title = "CloudPool Backup",
                text = "Scanning $total files…",
                progress = 0,
                max = total.coerceAtLeast(1),
                indeterminate = total == 0,
            ),
        )

        var uploaded = 0
        var skipped = 0
        var failed = 0
        var shouldRetryTransient = false
        // Cache: (accountEmail, folderKey) -> driveFolderId
        val folderIdCache = mutableMapOf<Pair<String, String>, String>()

        for ((index, candidate) in candidates.withIndex()) {
            if (isStopped) break

            // 1. Streaming MD5 (no temp file written to disk).
            val md5 = scanner.computeMd5Streaming(candidate.contentUri)
            if (md5 == null) {
                failed++
                continue
            }

            // 2. Global deduplication check across ALL connected accounts & jobs.
            val existingReceipt = dedupChecker.findExistingVerifiedCopy(md5, candidate.sizeBytes)
            if (existingReceipt != null) {
                skipped++
                publishProgress(
                    uploaded = uploaded,
                    skipped = skipped,
                    failed = failed,
                    total = total,
                    currentFile = candidate.displayName,
                    currentAccount = existingReceipt.driveAccountEmail,
                    status = "Skipped duplicate (on ${existingReceipt.driveAccountEmail})",
                )
                continue
            }

            // 3. Upload with automatic account failover on quota exceeded.
            var uploadedSuccessfully = false
            var exhaustedAll = false

            while (!uploadedSuccessfully) {
                val targetAccount = pool.selectNextAccount(candidate.sizeBytes)

                if (targetAccount == null) {
                    exhaustedAll = !pool.hasAnyAvailableAccount()
                    break
                }

                val token = authClient.getOrRefreshAccessToken(targetAccount.email)
                if (token.isNullOrBlank()) {
                    accountRepo.markNeedsReauth(targetAccount.email, needsReauth = true)
                    pool.markNeedsReauth(targetAccount.email)
                    continue
                }

                publishProgress(
                    uploaded = uploaded,
                    skipped = skipped,
                    failed = failed,
                    total = total,
                    currentFile = candidate.displayName,
                    currentAccount = targetAccount.email,
                    status = "Uploading to ${targetAccount.email}",
                )
                setForegroundSafely(
                    createForegroundInfo(
                        title = "Backing up to ${targetAccount.email.substringBefore("@")}",
                        text = "${index + 1}/$total · ${candidate.displayName}",
                        progress = index,
                        max = total.coerceAtLeast(1),
                        indeterminate = false,
                    ),
                )

                val subfolderId = ensureBackupSubfolder(
                    apiClient = apiClient,
                    account = targetAccount,
                    accessToken = token,
                    subfolderName = candidate.folder.folderName,
                    cache = folderIdCache,
                )

                if (subfolderId is AppResult.Error) {
                    if (BackupAccountPool.isQuotaExceededError(
                            subfolderId.httpCode,
                            subfolderId.reason,
                            subfolderId.message,
                        )
                    ) {
                        pool.markQuotaExceeded(targetAccount.email)
                        continue
                    } else if (isTransientError(subfolderId)) {
                        shouldRetryTransient = true
                        break
                    } else {
                        failed++
                        break
                    }
                }

                val targetFolderId = (subfolderId as AppResult.Success).data
                val uploadResult = apiClient.uploadFile(
                    accessToken = token,
                    name = candidate.displayName,
                    mimeType = candidate.mimeType,
                    parentId = targetFolderId,
                    openInputStream = { applicationContext.contentResolver.openInputStream(candidate.contentUri) },
                )

                when (uploadResult) {
                    is AppResult.Success -> {
                        val dto = uploadResult.data
                        val verifiedHash = dto.md5Checksum?.lowercase()
                        if (verifiedHash != null && verifiedHash != md5.lowercase()) {
                            // Reject corrupt uploads instead of recording a verified backup receipt.
                            apiClient.updateFileMetadata(accessToken = token, fileId = dto.id, trashed = true)
                            shouldRetryTransient = true
                            break
                        }
                        val now = System.currentTimeMillis()
                        receiptDao.upsert(
                            BackupReceiptEntity(
                                md5Hash = md5.lowercase(),
                                sizeBytes = candidate.sizeBytes,
                                driveAccountEmail = targetAccount.email,
                                driveFileId = dto.id,
                                folderName = candidate.folder.folderName,
                                displayName = dto.name.ifBlank { candidate.displayName },
                                mimeType = dto.mimeType.ifBlank { candidate.mimeType },
                                localUri = candidate.contentUri.toString(),
                                backedUpAt = now,
                                verifiedOnDrive = verifiedHash == md5.lowercase() || dto.md5Checksum.isNullOrBlank(),
                            ),
                        )
                        // Also mirror the uploaded file in the offline Drive file index immediately.
                        fileDao.upsert(
                            DriveFileEntity(
                                id = dto.id,
                                accountEmail = targetAccount.email,
                                name = dto.name.ifBlank { candidate.displayName },
                                mimeType = dto.mimeType.ifBlank { candidate.mimeType },
                                sizeBytes = dto.size?.toLongOrNull() ?: candidate.sizeBytes,
                                modifiedTimeMillis = dto.modifiedTime?.let {
                                    runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
                                } ?: now,
                                thumbnailUrl = dto.thumbnailLink,
                                parentId = dto.parents.firstOrNull() ?: targetFolderId,
                                webViewLink = dto.webViewLink,
                                isTrashed = dto.trashed,
                            ),
                        )
                        pool.recordUpload(targetAccount.email, candidate.sizeBytes)
                        uploaded++
                        uploadedSuccessfully = true
                    }

                    is AppResult.Error -> {
                        when {
                            BackupAccountPool.isQuotaExceededError(
                                uploadResult.httpCode,
                                uploadResult.reason,
                                uploadResult.message,
                            ) -> {
                                // HTTP 403 storageQuotaExceeded -> mark full and auto-failover!
                                pool.markQuotaExceeded(targetAccount.email)
                                val nextEmail = pool.selectNextAccount(candidate.sizeBytes)?.email
                                if (nextEmail != null) {
                                    accountDao.setActiveAccount(nextEmail)
                                }
                            }

                            isTransientError(uploadResult) -> {
                                shouldRetryTransient = true
                                break
                            }

                            else -> {
                                failed++
                                break
                            }
                        }
                    }
                }
            }

            if (exhaustedAll) {
                val allFull = pool.allExhaustedByQuota()
                val msg = if (pool.hasReauthFailures() && !allFull) {
                    "Re-authorize Google Drive accounts to continue backup."
                } else {
                    "All connected Google accounts are full. Backup stopped safely."
                }
                publishProgress(
                    uploaded = uploaded,
                    skipped = skipped,
                    failed = failed,
                    total = total,
                    currentFile = "",
                    currentAccount = "",
                    status = msg,
                    allAccountsFull = allFull,
                )
                return@withLock Result.success(
                    workDataOf(
                        KEY_UPLOADED to uploaded,
                        KEY_SKIPPED to skipped,
                        KEY_FAILED to failed,
                        KEY_TOTAL to total,
                        KEY_STATUS to msg,
                        KEY_ALL_FULL to allFull,
                    ),
                )
            }

            if (shouldRetryTransient) {
                return@withLock Result.retry()
            }
        }

        // Refresh quotas for accounts that received uploads, sync Master Index, and evaluate health alerts.
        for (account in pool.accounts) {
            authClient.getOrRefreshAccessToken(account.email)?.let { token ->
                accountRepo.refreshAccountProfile(account.email, token)
            }
        }

        if (uploaded > 0) {
            val activeAccount = accountDao.getActive()?.toDomain() ?: pool.accounts.firstOrNull()
            if (activeAccount != null) {
                authClient.getOrRefreshAccessToken(activeAccount.email)?.let { token ->
                    MasterIndexManager(receiptDao, apiClient)
                        .exportAndUploadIndex(activeAccount, token, skipIfRemoteEncrypted = true)
                }
            }
        }

        AccountHealthMonitor(applicationContext).evaluateAndNotify(
            accountDao.getAll().map { it.toDomain() },
        )

        if (isScheduledRun) {
            val prefs = backupPrefsStore.observe().first()
            val now = System.currentTimeMillis()
            val nextAt = prefs.autoBackupSchedule.intervalHours?.let { hours ->
                now + hours * 60L * 60L * 1000L
            } ?: 0L
            backupPrefsStore.recordAutoBackupRun(completedAt = now, nextScheduledAt = nextAt)
        }

        val summaryText = "Backup complete: $uploaded uploaded, $skipped skipped duplicates, $failed failed."
        Result.success(
            workDataOf(
                KEY_UPLOADED to uploaded,
                KEY_SKIPPED to skipped,
                KEY_FAILED to failed,
                KEY_TOTAL to total,
                KEY_STATUS to summaryText,
                KEY_ALL_FULL to false,
            ),
        )
    }

    private suspend fun ensureBackupSubfolder(
        apiClient: DriveApiClient,
        account: DriveAccount,
        accessToken: String,
        subfolderName: String,
        cache: MutableMap<Pair<String, String>, String>,
    ): AppResult<String> {
        val rootKey = account.email to ROOT_CACHE_KEY
        val rootBackupId = cache[rootKey] ?: run {
            val parentId = account.rootFolderId
            val existingRoot = apiClient.findFolderByName(
                accessToken = accessToken,
                name = BackupClassifier.ROOT_BACKUP_FOLDER,
                parentId = parentId,
            )
            when (existingRoot) {
                is AppResult.Success -> {
                    val resolved = existingRoot.data?.id ?: when (
                        val created = apiClient.createFolder(
                            accessToken = accessToken,
                            name = BackupClassifier.ROOT_BACKUP_FOLDER,
                            parentId = parentId,
                        )
                    ) {
                        is AppResult.Success -> created.data.id
                        is AppResult.Error -> return created
                    }
                    cache[rootKey] = resolved
                    resolved
                }

                is AppResult.Error -> return existingRoot
            }
        }

        val subKey = account.email to subfolderName
        cache[subKey]?.let { return AppResult.Success(it) }

        return when (val existing = apiClient.findFolderByName(accessToken, subfolderName, rootBackupId)) {
            is AppResult.Success -> {
                val resolved = existing.data?.id ?: when (
                    val created = apiClient.createFolder(accessToken, subfolderName, rootBackupId)
                ) {
                    is AppResult.Success -> created.data.id
                    is AppResult.Error -> return created
                }
                cache[subKey] = resolved
                AppResult.Success(resolved)
            }

            is AppResult.Error -> existing
        }
    }

    private fun isTransientError(error: AppResult.Error): Boolean {
        val code = error.httpCode
        return error.cause is IOException ||
            code == null ||
            code == 408 ||
            code == 429 ||
            code in 500..599
    }

    private suspend fun publishProgress(
        uploaded: Int,
        skipped: Int,
        failed: Int,
        total: Int,
        currentFile: String,
        currentAccount: String,
        status: String,
        allAccountsFull: Boolean = false,
    ) {
        setProgress(
            workDataOf(
                KEY_UPLOADED to uploaded,
                KEY_SKIPPED to skipped,
                KEY_FAILED to failed,
                KEY_TOTAL to total,
                KEY_CURRENT_FILE to currentFile,
                KEY_CURRENT_ACCOUNT to currentAccount,
                KEY_STATUS to status,
                KEY_ALL_FULL to allAccountsFull,
            ),
        )
    }

    private fun ensureNotificationChannel() {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "CloudPool Backup",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shows progress for pooled phone backups to Google Drive"
        }
        manager.createNotificationChannel(channel)
    }

    private fun createForegroundInfo(
        title: String,
        text: String,
        progress: Int,
        max: Int,
        indeterminate: Boolean,
    ): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(max, progress, indeterminate)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    private suspend fun setForegroundSafely(info: ForegroundInfo) {
        runCatching { setForeground(info) }
    }

    companion object {
        private val backupMutex = Mutex()
        private const val CHANNEL_ID = "cloudpool_backup_channel"
        private const val NOTIFICATION_ID = 4102
        private const val ROOT_CACHE_KEY = "__root__"

        const val KEY_UPLOADED = "uploaded"
        const val KEY_SKIPPED = "skipped"
        const val KEY_FAILED = "failed"
        const val KEY_TOTAL = "total"
        const val KEY_CURRENT_FILE = "current_file"
        const val KEY_CURRENT_ACCOUNT = "current_account"
        const val KEY_STATUS = "status"
        const val KEY_ALL_FULL = "all_full"
        const val KEY_IS_SCHEDULED = "is_scheduled"
    }
}
