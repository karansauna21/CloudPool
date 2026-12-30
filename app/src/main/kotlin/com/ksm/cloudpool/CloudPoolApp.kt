package com.ksm.cloudpool

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.ksm.cloudpool.data.auth.AccessTokenCache
import com.ksm.cloudpool.data.auth.GoogleDriveAuthClient
import com.ksm.cloudpool.data.local.CloudPoolDatabase
import com.ksm.cloudpool.data.remote.DriveApiClient
import com.ksm.cloudpool.data.worker.DriveSyncDependenciesProvider
import com.ksm.cloudpool.data.worker.DriveSyncScheduler
import com.ksm.cloudpool.di.AppContainer

class CloudPoolApp :
    Application(),
    DriveSyncDependenciesProvider,
    SingletonImageLoader.Factory {

    lateinit var container: AppContainer
        private set

    override val authClient: GoogleDriveAuthClient
        get() = container.authClient

    override val driveApiClient: DriveApiClient
        get() = container.driveApiClient

    override val database: CloudPoolDatabase
        get() = container.database

    override val tokenCache: AccessTokenCache
        get() = container.tokenCache

    override fun onCreate() {
        super.onCreate()
        val owner = BuildConfig.GITHUB_OWNER.ifBlank { getString(R.string.github_owner) }
        val repo = BuildConfig.GITHUB_REPO.ifBlank { getString(R.string.github_repo) }
        container = AppContainer(
            context = this,
            githubOwner = owner,
            githubRepo = repo,
        )
        DriveSyncScheduler.schedulePeriodicSync(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_thumbnails"))
                    .maxSizeBytes(256L * 1024L * 1024L)
                    .build()
            }
            .components {
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { container.okHttpClient },
                    ),
                )
            }
            .build()
}
