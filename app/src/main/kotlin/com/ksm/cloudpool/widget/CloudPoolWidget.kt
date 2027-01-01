package com.ksm.cloudpool.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.ksm.cloudpool.CloudPoolApp
import com.ksm.cloudpool.MainActivity
import com.ksm.cloudpool.R
import com.ksm.cloudpool.core.common.ByteFormat
import com.ksm.cloudpool.data.local.preferences.BackupPreferencesDataStore
import com.ksm.cloudpool.data.worker.BackupScheduler
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class WidgetSnapshot(
    val accountCount: Int,
    val usedBytes: Long,
    val totalBytes: Long,
    val lastBackupAt: Long,
    val isBackupRunning: Boolean,
)

class CloudPoolWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context)
        provideContent {
            GlanceTheme {
                WidgetContent(context = context, snapshot = snapshot)
            }
        }
    }

    private suspend fun loadSnapshot(context: Context): WidgetSnapshot {
        val db = (context.applicationContext as? CloudPoolApp)?.container?.database
        val accounts = runCatching { db?.driveAccountDao()?.getAll().orEmpty() }.getOrDefault(emptyList())
        val prefs = runCatching { BackupPreferencesDataStore(context).observe().first() }.getOrNull()
        val lastBackup = prefs?.lastAutoBackupAt ?: 0L
        return WidgetSnapshot(
            accountCount = accounts.size,
            usedBytes = accounts.sumOf { it.usedBytes },
            totalBytes = accounts.sumOf { it.totalBytes },
            lastBackupAt = lastBackup,
            isBackupRunning = false,
        )
    }

    @Composable
    private fun WidgetContent(
        context: Context,
        snapshot: WidgetSnapshot,
    ) {
        val progress = ByteFormat.ratio(snapshot.usedBytes, snapshot.totalBytes)
        val usageText = if (snapshot.totalBytes > 0L) {
            context.getString(
                R.string.widget_usage_format,
                ByteFormat.format(snapshot.usedBytes),
                ByteFormat.format(snapshot.totalBytes),
            )
        } else {
            context.getString(R.string.widget_no_accounts)
        }

        val lastLabel = if (snapshot.lastBackupAt > 0L) {
            val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
            context.getString(R.string.widget_last_backup, fmt.format(Date(snapshot.lastBackupAt)))
        } else {
            context.getString(R.string.widget_last_backup, context.getString(R.string.widget_never))
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.surface)
                .cornerRadius(20.dp)
                .clickable(actionStartActivity<MainActivity>())
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = context.getString(R.string.widget_title),
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                    Text(
                        text = context.getString(R.string.widget_accounts_count, snapshot.accountCount) + " · " + lastLabel,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp,
                        ),
                        maxLines = 1,
                    )
                }
                Button(
                    text = context.getString(R.string.action_backup_now),
                    onClick = actionRunCallback<BackupNowActionCallback>(),
                )
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            LinearProgressIndicator(
                progress = progress,
                modifier = GlanceModifier.fillMaxWidth().height(8.dp),
                color = GlanceTheme.colors.primary,
                backgroundColor = GlanceTheme.colors.surfaceVariant,
            )

            Spacer(modifier = GlanceModifier.height(6.dp))

            Text(
                text = usageText,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
    }
}

class CloudPoolWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CloudPoolWidget()
}

class BackupNowActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val prefs = runCatching { BackupPreferencesDataStore(context).observe().first() }.getOrNull()
        val wifiOnly = prefs?.wifiOnly ?: true
        BackupScheduler.startBackup(context, wifiOnly = wifiOnly)
        runCatching { CloudPoolWidget().updateAll(context) }
    }
}

object CloudPoolWidgetUpdater {
    suspend fun refresh(context: Context) {
        runCatching { CloudPoolWidget().updateAll(context) }
    }
}
