package com.ksm.cloudpool.data.worker

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.ksm.cloudpool.domain.model.AutoBackupSchedule
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.TimeUnit

object BackupScheduler {
    const val UNIQUE_BACKUP_WORK_NAME = "cloudpool_pooled_backup"
    const val UNIQUE_AUTO_BACKUP_WORK_NAME = "cloudpool_scheduled_auto_backup"

    fun isOnUnmeteredNetwork(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    fun startBackup(
        context: Context,
        wifiOnly: Boolean,
        replaceExisting: Boolean = false,
    ) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(
                if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED,
            )
            .build()

        val request = OneTimeWorkRequestBuilder<PooledBackupWorker>()
            .setConstraints(constraints)
            .setInputData(workDataOf(PooledBackupWorker.KEY_IS_SCHEDULED to false))
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                30,
                TimeUnit.SECONDS,
            )
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_BACKUP_WORK_NAME,
            if (replaceExisting) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request,
        )
    }

    fun stopBackup(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_BACKUP_WORK_NAME)
    }

    fun configureAutoBackup(
        context: Context,
        schedule: AutoBackupSchedule,
        wifiOnly: Boolean,
        requireCharging: Boolean,
    ) {
        val wm = WorkManager.getInstance(context)
        val intervalHours = schedule.intervalHours
        if (intervalHours == null) {
            wm.cancelUniqueWork(UNIQUE_AUTO_BACKUP_WORK_NAME)
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(
                if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED,
            )
            .setRequiresCharging(requireCharging)
            .setRequiresBatteryNotLow(true)
            .build()

        val request = PeriodicWorkRequestBuilder<PooledBackupWorker>(intervalHours, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setInputData(workDataOf(PooledBackupWorker.KEY_IS_SCHEDULED to true))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()

        wm.enqueueUniquePeriodicWork(
            UNIQUE_AUTO_BACKUP_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun observeBackupWork(context: Context): Flow<List<WorkInfo>> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(UNIQUE_BACKUP_WORK_NAME)

    fun observeAutoBackupWork(context: Context): Flow<List<WorkInfo>> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(UNIQUE_AUTO_BACKUP_WORK_NAME)
}
