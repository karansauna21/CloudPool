package com.ksm.cloudpool.data.worker

import android.content.Context
import android.net.Uri
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.ksm.cloudpool.core.common.AppDispatchers
import com.ksm.cloudpool.core.common.AppResult
import com.ksm.cloudpool.data.auth.AccessTokenCache
import com.ksm.cloudpool.data.auth.GoogleDriveAuthClient
import com.ksm.cloudpool.data.local.CloudPoolDatabase
import com.ksm.cloudpool.data.remote.DriveApiClient
import com.ksm.cloudpool.data.repository.DriveFileRepositoryImpl
import com.ksm.cloudpool.domain.model.TransferDirection
import com.ksm.cloudpool.domain.model.TransferStatus
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit

object TransferScheduler {
    fun uniqueWorkName(transferId: String): String = "cloudpool_transfer_$transferId"

    fun enqueue(context: Context, transferId: String) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<TransferWorker>()
            .setConstraints(constraints)
            .setInputData(workDataOf(TransferWorker.KEY_TRANSFER_ID to transferId))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 20, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueWorkName(transferId),
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancel(context: Context, transferId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(uniqueWorkName(transferId))
    }
}

class TransferWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val transferId = inputData.getString(KEY_TRANSFER_ID) ?: return Result.failure()

        val provider = applicationContext as? DriveSyncDependenciesProvider
        val database = provider?.database ?: CloudPoolDatabase.create(applicationContext)
        val tokenCache = provider?.tokenCache ?: AccessTokenCache()
        val authClient = provider?.authClient ?: GoogleDriveAuthClient(applicationContext, tokenCache)
        val apiClient = provider?.driveApiClient ?: DriveApiClient(OkHttpClient(), AppDispatchers())

        val transferDao = database.transferDao()
        val entity = transferDao.getById(transferId) ?: return Result.success()
        val item = entity.toDomain()

        if (item.status == TransferStatus.PAUSED || item.status == TransferStatus.CANCELLED) {
            return Result.success()
        }

        val token = authClient.getOrRefreshAccessToken(item.accountEmail)
        if (token.isNullOrBlank()) {
            database.driveAccountDao().setNeedsReauth(item.accountEmail, true)
            transferDao.updateStatus(
                id = transferId,
                status = TransferStatus.FAILED.name,
                transferredBytes = null,
                errorMessage = "Re-authorize ${item.accountEmail} in Drives.",
                updatedAt = System.currentTimeMillis(),
            )
            return Result.failure()
        }

        transferDao.updateStatus(
            id = transferId,
            status = TransferStatus.ACTIVE.name,
            transferredBytes = 0L,
            errorMessage = null,
            updatedAt = System.currentTimeMillis(),
        )

        val fileRepo = DriveFileRepositoryImpl(
            fileDao = database.driveFileDao(),
            accountDao = database.driveAccountDao(),
            driveApiClient = apiClient,
        )
        val uri = Uri.parse(item.localUri)

        val result = when (item.direction) {
            TransferDirection.UPLOAD -> fileRepo.uploadFile(
                accountEmail = item.accountEmail,
                accessToken = token,
                name = item.fileName,
                mimeType = item.mimeType,
                parentId = item.parentFolderId,
                sizeBytes = item.totalBytes,
                openInputStream = { applicationContext.contentResolver.openInputStream(uri) },
            ).let { res ->
                when (res) {
                    is AppResult.Success -> AppResult.Success(res.data.sizeBytes.coerceAtLeast(item.totalBytes))
                    is AppResult.Error -> res
                }
            }

            TransferDirection.DOWNLOAD -> {
                val fileId = item.driveFileId
                    ?: return Result.failure().also {
                        transferDao.updateStatus(
                            id = transferId,
                            status = TransferStatus.FAILED.name,
                            transferredBytes = null,
                            errorMessage = "Missing Drive file ID.",
                            updatedAt = System.currentTimeMillis(),
                        )
                    }
                val cachedFile = fileRepo.getFileById(item.accountEmail, fileId)
                if (cachedFile == null) {
                    AppResult.Error("File not found in local index.")
                } else {
                    fileRepo.downloadFile(
                        accessToken = token,
                        file = cachedFile,
                        openOutputStream = { applicationContext.contentResolver.openOutputStream(uri) },
                    )
                }
            }
        }

        return when (result) {
            is AppResult.Success -> {
                transferDao.updateStatus(
                    id = transferId,
                    status = TransferStatus.COMPLETED.name,
                    transferredBytes = result.data,
                    errorMessage = null,
                    updatedAt = System.currentTimeMillis(),
                )
                Result.success()
            }

            is AppResult.Error -> {
                val transient = result.cause is IOException ||
                    (result.httpCode != null && result.httpCode in 500..599) ||
                    result.httpCode == 429
                if (transient && runAttemptCount < 3) {
                    Result.retry()
                } else {
                    transferDao.updateStatus(
                        id = transferId,
                        status = TransferStatus.FAILED.name,
                        transferredBytes = null,
                        errorMessage = result.message,
                        updatedAt = System.currentTimeMillis(),
                    )
                    Result.failure()
                }
            }
        }
    }

    companion object {
        const val KEY_TRANSFER_ID = "transfer_id"
    }
}
