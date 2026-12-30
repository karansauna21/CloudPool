package com.ksm.cloudpool.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ksm.cloudpool.core.common.ByteFormat
import com.ksm.cloudpool.core.common.FileCategory
import com.ksm.cloudpool.core.designsystem.component.EmptyState
import com.ksm.cloudpool.core.designsystem.component.StorageQuotaBar
import com.ksm.cloudpool.domain.model.AutoBackupSchedule
import com.ksm.cloudpool.domain.model.BackupPreferences
import com.ksm.cloudpool.domain.model.BackupProgress
import com.ksm.cloudpool.domain.model.BackupSummary
import com.ksm.cloudpool.domain.model.DriveAccount
import com.ksm.cloudpool.domain.model.DriveFile
import com.ksm.cloudpool.domain.model.PoolSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    summary: PoolSummary,
    accounts: List<DriveAccount>,
    backupSummary: BackupSummary,
    backupProgress: BackupProgress,
    backupPreferences: BackupPreferences = BackupPreferences(),
    activeTransferCount: Int,
    recentFiles: List<DriveFile>,
    isSyncing: Boolean,
    onSyncAll: () -> Unit,
    onOpenDrives: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenFreeUpSpace: () -> Unit = {},
    onOpenCleaner: () -> Unit = {},
    onOpenVault: () -> Unit = {},
    onOpenGallery: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenTransfers: () -> Unit,
    onFileClick: (DriveFile) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dateFmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
    val lastAutoText = if (backupPreferences.lastAutoBackupAt > 0L) {
        "Last auto: ${dateFmt.format(Date(backupPreferences.lastAutoBackupAt))}"
    } else if (backupPreferences.autoBackupSchedule != AutoBackupSchedule.OFF) {
        "Auto: ${backupPreferences.autoBackupSchedule.label} (pending)"
    } else {
        "Auto-backup: Off"
    }
    val breakdown = if (accounts.size > 1 && accounts.all { it.totalBytes > 0L }) {
        accounts.joinToString(" + ") { ByteFormat.format(it.totalBytes) } +
            " = ${ByteFormat.format(summary.totalBytes)}"
    } else {
        null
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Combined storage overview card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenDrives),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pooled Storage",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${summary.accountCount} Drive${if (summary.accountCount == 1) "" else "s"} · ${summary.fileCount} files indexed",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = onSyncAll, enabled = !isSyncing) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = "Sync all drives",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = if (summary.totalBytes > 0L) {
                            "${ByteFormat.format(summary.freeBytes)} free"
                        } else {
                            "Sync to load quota"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    if (breakdown != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = breakdown,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    StorageQuotaBar(
                        usedBytes = summary.usedBytes,
                        totalBytes = summary.totalBytes,
                    )
                }
            }
        }

        // Backup & Transfers status row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenBackup),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    ),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Backup,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (backupProgress.isRunning) "Backing up…" else "Phone Backup",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "${backupSummary.totalFiles} saved · ${ByteFormat.format(backupSummary.totalBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = lastAutoText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (backupProgress.isRunning) {
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                            )
                        }
                    }
                }

                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenTransfers),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    ),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Transfers",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = if (activeTransferCount > 0) {
                                "$activeTransferCount active"
                            } else {
                                "Queue idle"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Quick category shortcuts
        item {
            Text(
                text = "Quick access",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    QuickShortcutChip("Photos", Icons.Rounded.PhotoLibrary, onOpenGallery)
                }
                item {
                    QuickShortcutChip("Videos", Icons.Rounded.VideoFile, onOpenGallery)
                }
                item {
                    QuickShortcutChip("Music", Icons.Rounded.AudioFile, onOpenFiles)
                }
                item {
                    QuickShortcutChip("Docs", Icons.Rounded.Description, onOpenFiles)
                }
                item {
                    QuickShortcutChip("Archives", Icons.Rounded.Archive, onOpenFiles)
                }
                item {
                    QuickShortcutChip("Backup", Icons.Rounded.Backup, onOpenBackup)
                }
                item {
                    QuickShortcutChip("Free Space", Icons.Rounded.CleaningServices, onOpenFreeUpSpace)
                }
                item {
                    QuickShortcutChip("Cleaner", Icons.Rounded.CleaningServices, onOpenCleaner)
                }
                item {
                    QuickShortcutChip("Vault", Icons.Rounded.EnhancedEncryption, onOpenVault)
                }
            }
        }

        item {
            Text(
                text = "Recent files",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
            )
        }

        if (recentFiles.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.CloudDone,
                    title = "No files synced yet",
                    subtitle = "Tap sync to index files from your connected Google Drives.",
                )
            }
        } else {
            items(
                items = recentFiles,
                key = { "${it.accountEmail}_${it.id}" },
            ) { file ->
                RecentFileRow(file = file, onClick = { onFileClick(file) })
            }
        }
    }
}

@Composable
private fun QuickShortcutChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun RecentFileRow(
    file: DriveFile,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = when (file.category) {
                    FileCategory.FOLDER -> Icons.Rounded.Folder
                    FileCategory.IMAGE -> Icons.Rounded.Image
                    FileCategory.VIDEO -> Icons.Rounded.VideoFile
                    FileCategory.AUDIO -> Icons.Rounded.AudioFile
                    FileCategory.DOCUMENT -> Icons.Rounded.Description
                    FileCategory.ARCHIVE -> Icons.Rounded.Archive
                    FileCategory.OTHER -> Icons.AutoMirrored.Rounded.InsertDriveFile
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        if (file.sizeBytes > 0L) {
                            append(ByteFormat.format(file.sizeBytes))
                            append(" · ")
                        }
                        append(file.accountEmail)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
