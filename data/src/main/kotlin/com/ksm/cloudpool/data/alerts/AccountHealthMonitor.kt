package com.ksm.cloudpool.data.alerts

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ksm.cloudpool.core.common.AlertThrottlePolicy
import com.ksm.cloudpool.core.common.ByteFormat
import com.ksm.cloudpool.domain.model.AlertPreferences
import com.ksm.cloudpool.domain.model.DriveAccount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.alertsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cloudpool_account_alerts",
)

/**
 * Monitors connected Google Drive accounts for low free storage and re-consent failures,
 * emitting clean throttled notifications (12h cooldown per account & alert type).
 */
class AccountHealthMonitor(
    private val context: Context,
) {
    private object Keys {
        val LOW_QUOTA_THRESHOLD = longPreferencesKey("low_quota_threshold_bytes")
        fun lastLowQuota(email: String) = longPreferencesKey("last_low_${email.lowercase()}")
        fun lastReauth(email: String) = longPreferencesKey("last_reauth_${email.lowercase()}")
    }

    fun observePreferences(): Flow<AlertPreferences> = context.alertsDataStore.data.map { prefs ->
        AlertPreferences(
            lowQuotaThresholdBytes = prefs[Keys.LOW_QUOTA_THRESHOLD]
                ?: AlertPreferences.DEFAULT_LOW_QUOTA_BYTES,
        )
    }

    suspend fun setLowQuotaThresholdBytes(bytes: Long) {
        context.alertsDataStore.edit { prefs ->
            prefs[Keys.LOW_QUOTA_THRESHOLD] = bytes
        }
    }

    suspend fun evaluateAndNotify(accounts: List<DriveAccount>) {
        if (accounts.isEmpty()) return
        ensureChannel()
        val now = System.currentTimeMillis()
        val prefs = context.alertsDataStore.data.first()
        val threshold = prefs[Keys.LOW_QUOTA_THRESHOLD] ?: AlertPreferences.DEFAULT_LOW_QUOTA_BYTES

        for (account in accounts) {
            if (account.needsReauth) {
                val last = prefs[Keys.lastReauth(account.email)] ?: 0L
                if (AlertThrottlePolicy.shouldNotify(last, now)) {
                    postNotification(
                        id = ("reauth_" + account.email).hashCode(),
                        title = "Reconnect ${account.email.substringBefore("@")}",
                        text = "Google Drive access expired for ${account.email}. Tap to reconnect.",
                    )
                    context.alertsDataStore.edit { it[Keys.lastReauth(account.email)] = now }
                }
            }

            if (account.totalBytes > 0L && account.freeBytes < threshold) {
                val last = prefs[Keys.lastLowQuota(account.email)] ?: 0L
                if (AlertThrottlePolicy.shouldNotify(last, now)) {
                    postNotification(
                        id = ("low_" + account.email).hashCode(),
                        title = "Low Drive storage (${ByteFormat.format(account.freeBytes)} left)",
                        text = "${account.email} is almost full. Add another account or free up space.",
                    )
                    context.alertsDataStore.edit { it[Keys.lastLowQuota(account.email)] = now }
                }
            }
        }
    }

    private fun ensureChannel() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Account Health Alerts",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Alerts when a Google Drive account needs reconnection or is low on space"
        }
        manager.createNotificationChannel(channel)
    }

    private fun postNotification(id: Int, title: String, text: String) {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val pendingIntent = launchIntent?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            PendingIntent.getActivity(
                context,
                id,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(id, notification)
        }
    }

    companion object {
        private const val CHANNEL_ID = "cloudpool_account_alerts"
    }
}
