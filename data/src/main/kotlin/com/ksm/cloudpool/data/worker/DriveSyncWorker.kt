package com.ksm.cloudpool.data.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ksm.cloudpool.core.common.AppDispatchers
import com.ksm.cloudpool.core.common.AppResult
import com.ksm.cloudpool.data.alerts.AccountHealthMonitor
import com.ksm.cloudpool.data.auth.AccessTokenCache
import com.ksm.cloudpool.data.auth.GoogleDriveAuthClient
import com.ksm.cloudpool.data.local.CloudPoolDatabase
import com.ksm.cloudpool.data.remote.DriveApiClient
import com.ksm.cloudpool.data.repository.DriveAccountRepositoryImpl
import com.ksm.cloudpool.data.repository.DriveFileRepositoryImpl
import okhttp3.OkHttpClient

/**
 * Dependency provider implemented by the Application class so WorkManager workers
 * can share the app's repositories and token cache without Hilt/Dagger overhead.
 */
interface DriveSyncDependenciesProvider {
    val authClient: GoogleDriveAuthClient
    val driveApiClient: DriveApiClient
    val database: CloudPoolDatabase
    val tokenCache: AccessTokenCache
}

class DriveSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val provider = applicationContext as? DriveSyncDependenciesProvider
        val database = provider?.database ?: CloudPoolDatabase.create(applicationContext)
        val tokenCache = provider?.tokenCache ?: AccessTokenCache()
        val authClient = provider?.authClient ?: GoogleDriveAuthClient(applicationContext, tokenCache)
        val apiClient = provider?.driveApiClient ?: DriveApiClient(OkHttpClient(), AppDispatchers())

        val accountRepo = DriveAccountRepositoryImpl(
            accountDao = database.driveAccountDao(),
            driveApiClient = apiClient,
            tokenCache = tokenCache,
        )
        val fileRepo = DriveFileRepositoryImpl(
            fileDao = database.driveFileDao(),
            accountDao = database.driveAccountDao(),
            driveApiClient = apiClient,
        )

        val accounts = accountRepo.getAccounts()
        if (accounts.isEmpty()) return Result.success()

        var anyTransientFailure = false
        for (account in accounts) {
            val token = authClient.getOrRefreshAccessToken(account.email)
            if (token.isNullOrBlank()) {
                accountRepo.markNeedsReauth(account.email, needsReauth = true)
                continue
            }

            when (accountRepo.refreshAccountProfile(account.email, token)) {
                is AppResult.Success -> Unit
                is AppResult.Error -> anyTransientFailure = true
            }

            when (fileRepo.syncAccountFiles(account.email, token, forceFullSync = false)) {
                is AppResult.Success -> accountRepo.markNeedsReauth(account.email, needsReauth = false)
                is AppResult.Error -> anyTransientFailure = true
            }
        }

        AccountHealthMonitor(applicationContext).evaluateAndNotify(accountRepo.getAccounts())

        return if (anyTransientFailure) Result.retry() else Result.success()
    }
}
