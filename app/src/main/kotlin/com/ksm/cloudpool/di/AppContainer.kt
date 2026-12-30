package com.ksm.cloudpool.di

import android.content.Context
import com.ksm.cloudpool.core.common.AppDispatchers
import com.ksm.cloudpool.data.alerts.AccountHealthMonitor
import com.ksm.cloudpool.data.auth.AccessTokenCache
import com.ksm.cloudpool.data.auth.GoogleDriveAuthClient
import com.ksm.cloudpool.data.backup.MasterIndexManager
import com.ksm.cloudpool.data.local.CloudPoolDatabase
import com.ksm.cloudpool.data.local.preferences.AppLockPreferencesDataStore
import com.ksm.cloudpool.data.local.preferences.BackupPreferencesDataStore
import com.ksm.cloudpool.data.local.preferences.ThemePreferencesDataStore
import com.ksm.cloudpool.data.local.preferences.UpdatePreferencesDataStore
import com.ksm.cloudpool.data.remote.DriveApiClient
import com.ksm.cloudpool.data.repository.BackupRepositoryImpl
import com.ksm.cloudpool.data.repository.DriveAccountRepositoryImpl
import com.ksm.cloudpool.data.repository.DriveFileRepositoryImpl
import com.ksm.cloudpool.data.repository.PreferencesRepositoryImpl
import com.ksm.cloudpool.data.repository.SecurityRepositoryImpl
import com.ksm.cloudpool.data.repository.TransferRepositoryImpl
import com.ksm.cloudpool.data.security.VaultDriveManager
import com.ksm.cloudpool.data.update.GitHubUpdateChecker
import com.ksm.cloudpool.domain.repository.BackupRepository
import com.ksm.cloudpool.domain.repository.DriveAccountRepository
import com.ksm.cloudpool.domain.repository.DriveFileRepository
import com.ksm.cloudpool.domain.repository.PreferencesRepository
import com.ksm.cloudpool.domain.repository.SecurityRepository
import com.ksm.cloudpool.domain.repository.TransferRepository
import com.ksm.cloudpool.domain.usecase.GetPoolSummaryUseCase
import com.ksm.cloudpool.domain.usecase.ObserveAccountsUseCase
import com.ksm.cloudpool.domain.usecase.ObserveFilesUseCase
import com.ksm.cloudpool.domain.usecase.RemoveAccountUseCase
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(
    context: Context,
    githubOwner: String,
    githubRepo: String,
) {
    private val appContext = context.applicationContext

    val dispatchers = AppDispatchers()

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    val tokenCache = AccessTokenCache()
    val authClient = GoogleDriveAuthClient(appContext, tokenCache)
    val database: CloudPoolDatabase = CloudPoolDatabase.create(appContext)
    val driveApiClient = DriveApiClient(okHttpClient, dispatchers)

    private val preferencesDataStore = ThemePreferencesDataStore(appContext)
    private val backupPreferencesDataStore = BackupPreferencesDataStore(appContext)
    private val appLockPreferencesDataStore = AppLockPreferencesDataStore(appContext)
    val updatePreferencesDataStore = UpdatePreferencesDataStore(appContext)

    val updateChecker = GitHubUpdateChecker(
        okHttpClient = okHttpClient,
        owner = githubOwner,
        repo = githubRepo,
    )

    val accountRepository: DriveAccountRepository = DriveAccountRepositoryImpl(
        accountDao = database.driveAccountDao(),
        driveApiClient = driveApiClient,
        tokenCache = tokenCache,
    )

    val fileRepository: DriveFileRepository = DriveFileRepositoryImpl(
        fileDao = database.driveFileDao(),
        accountDao = database.driveAccountDao(),
        driveApiClient = driveApiClient,
    )

    val backupRepository: BackupRepository = BackupRepositoryImpl(
        receiptDao = database.backupReceiptDao(),
        folderRuleDao = database.backupFolderRuleDao(),
        preferencesDataStore = backupPreferencesDataStore,
    )

    val masterIndexManager = MasterIndexManager(
        receiptDao = database.backupReceiptDao(),
        driveApiClient = driveApiClient,
    )

    val accountHealthMonitor = AccountHealthMonitor(appContext)

    val securityRepository: SecurityRepository = SecurityRepositoryImpl(
        dataStore = appLockPreferencesDataStore,
        vaultItemDao = database.vaultItemDao(),
    )

    val vaultDriveManager = VaultDriveManager(appContext, driveApiClient)

    val transferRepository: TransferRepository = TransferRepositoryImpl(
        transferDao = database.transferDao(),
    )

    val preferencesRepository: PreferencesRepository = PreferencesRepositoryImpl(
        dataStore = preferencesDataStore,
    )

    val observeAccountsUseCase = ObserveAccountsUseCase(accountRepository)
    val observeFilesUseCase = ObserveFilesUseCase(fileRepository)
    val getPoolSummaryUseCase = GetPoolSummaryUseCase(accountRepository, fileRepository)
    val removeAccountUseCase = RemoveAccountUseCase(
        accountRepository = accountRepository,
        fileRepository = fileRepository,
        backupRepository = backupRepository,
    )
}
