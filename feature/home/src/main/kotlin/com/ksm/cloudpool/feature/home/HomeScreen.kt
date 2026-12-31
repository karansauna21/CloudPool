package com.ksm.cloudpool.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.ksm.cloudpool.core.common.ByteFormat
import com.ksm.cloudpool.core.common.FileCategory
import com.ksm.cloudpool.core.common.MimeTypes
import com.ksm.cloudpool.core.common.RecentFilesFilter
import com.ksm.cloudpool.core.designsystem.R as DsR
import com.ksm.cloudpool.core.designsystem.component.CloudPoolLogo
import com.ksm.cloudpool.core.designsystem.component.EmptyState
import com.ksm.cloudpool.core.designsystem.component.StorageQuotaBar
import com.ksm.cloudpool.domain.model.AppCardStyle
import com.ksm.cloudpool.domain.model.AutoBackupSchedule
import com.ksm.cloudpool.domain.model.BackupPreferences
import com.ksm.cloudpool.domain.model.BackupProgress
import com.ksm.cloudpool.domain.model.BackupSummary
import com.ksm.cloudpool.domain.model.DriveAccount
import com.ksm.cloudpool.domain.model.DriveFile
import com.ksm.cloudpool.domain.model.PoolSummary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class HomePhotoHighlight(
    val key: String,
    val title: String,
    val model: Any?,
    val isVideo: Boolean,
    val isBackedUp: Boolean,
    val modifiedTimeMillis: Long,
    val driveAccountEmail: String?,
    val driveFileId: String?,
    val localUri: String?,
    val mimeType: String,
)

@Composable
fun HomeScreen(
    summary: PoolSummary,
    accounts: List<DriveAccount>,
    backupSummary: BackupSummary,
    backupProgress: BackupProgress,
    backupPreferences: BackupPreferences = BackupPreferences(),
    activeTransferCount: Int,
    recentFiles: List<DriveFile>,
    photoHighlights: List<HomePhotoHighlight> = emptyList(),
    cardStyle: AppCardStyle = AppCardStyle.GRADIENT_HERO,
    hideInternalRecentFolders: Boolean = true,
    accountAlertCount: Int = 0,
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
    onOpenGlobalSearch: () -> Unit = {},
    onOpenLargeFiles: () -> Unit = {},
    onOpenBackupHealth: () -> Unit = {},
    onOpenAlertsDialog: () -> Unit = onOpenDrives,
    onPhotoHighlightClick: (HomePhotoHighlight) -> Unit = {},
    onFileClick: (DriveFile) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
    var showAccountMiniBars by remember { mutableStateOf(false) }

    val cleanRecentFiles = remember(recentFiles, hideInternalRecentFolders) {
        recentFiles.filter { file ->
            RecentFilesFilter.shouldShowOnHomeRecent(
                name = file.name,
                isFolder = file.isFolder,
                hideInternalNoise = hideInternalRecentFolders,
            )
        }
    }

    val currentMonth = remember { Calendar.getInstance().get(Calendar.MONTH) }
    val memoryPhotos = remember(photoHighlights, currentMonth) {
        photoHighlights.filter { item ->
            item.modifiedTimeMillis > 0L &&
                Calendar.getInstance().apply { timeInMillis = item.modifiedTimeMillis }
                    .get(Calendar.MONTH) == currentMonth
        }.take(6)
    }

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

    val cardBorder = if (cardStyle == AppCardStyle.OUTLINED) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    } else {
        null
    }
    val cardElevation = if (cardStyle == AppCardStyle.ELEVATED) {
        CardDefaults.cardElevation(defaultElevation = 2.dp)
    } else {
        CardDefaults.cardElevation(defaultElevation = 0.dp)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Option #4: Clean brand top bar with live status pill, alerts bell & avatar stack
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    CloudPoolLogo(size = 32.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "CloudPool",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // Compact pool/backup status pill -> opens Backup screen (live progress / network / start)
                    val pillText = if (backupProgress.isRunning) {
                        "↑ ${backupProgress.uploadedCount}/${backupProgress.totalDiscovered}"
                    } else {
                        "${summary.accountCount} · ${ByteFormat.format(summary.freeBytes)}"
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onOpenBackup),
                        shape = RoundedCornerShape(50),
                        color = if (backupProgress.isRunning) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            accountAlertCount > 0 -> MaterialTheme.colorScheme.error
                                            backupProgress.isRunning || isSyncing -> MaterialTheme.colorScheme.primary
                                            else -> Color(0xFF2E7D32)
                                        },
                                    ),
                            )
                            Text(
                                text = pillText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    // Alerts bell with red count badge -> opens Alerts & Health dialog
                    IconButton(
                        onClick = onOpenAlertsDialog,
                        modifier = Modifier.size(36.dp),
                    ) {
                        BadgedBox(
                            badge = {
                                if (accountAlertCount > 0) {
                                    Badge { Text(accountAlertCount.toString()) }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = "Account alerts",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }

                    // Compact overlapping account avatars (tap to manage/add Drives)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onOpenDrives)
                            .padding(end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val previewAccounts = accounts.take(2)
                        if (previewAccounts.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PersonAdd,
                                    contentDescription = "Add Drive account",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier.width(if (previewAccounts.size > 1) 46.dp else 30.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                previewAccounts.forEachIndexed { idx, acc ->
                                    val initial = acc.displayName.firstOrNull()?.uppercaseChar()
                                        ?: acc.email.firstOrNull()?.uppercaseChar()
                                        ?: 'G'
                                    val bg = if (idx == 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    }
                                    val fg = if (idx == 0) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSecondary
                                    }
                                    Box(
                                        modifier = Modifier
                                            .offset(x = (idx * 16).dp)
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(bg)
                                            .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = initial.toString(),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = fg,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Unified search bar shortcut (searches all Drives + phone)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(onClick = onOpenGlobalSearch),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = cardBorder,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(DsR.string.home_search_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Combined storage hero card (with optional gradient & expandable per-Drive mini bars)
        item {
            val heroModifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .clickable(onClick = onOpenDrives)
            val heroBrush = Brush.linearGradient(
                listOf(
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                    MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            )
            Card(
                modifier = heroModifier,
                shape = RoundedCornerShape(22.dp),
                border = cardBorder,
                elevation = cardElevation,
                colors = CardDefaults.cardColors(
                    containerColor = if (cardStyle == AppCardStyle.GRADIENT_HERO) {
                        Color.Transparent
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (cardStyle == AppCardStyle.GRADIENT_HERO) Modifier.background(heroBrush) else Modifier)
                        .padding(18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(DsR.string.home_pooled_storage),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${stringResource(DsR.string.home_drives_count, summary.accountCount)} · ${stringResource(DsR.string.home_files_indexed, summary.fileCount)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (accounts.size > 1) {
                            IconButton(onClick = { showAccountMiniBars = !showAccountMiniBars }) {
                                Icon(
                                    imageVector = if (showAccountMiniBars) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = "Toggle Drive breakdown",
                                )
                            }
                        }
                        IconButton(onClick = onSyncAll, enabled = !isSyncing) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = "Sync all",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "${ByteFormat.format(summary.freeBytes)} ${stringResource(DsR.string.home_free_suffix)}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!breakdown.isNullOrBlank()) {
                        Text(
                            text = breakdown,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    StorageQuotaBar(
                        usedBytes = summary.usedBytes,
                        totalBytes = summary.totalBytes,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${ByteFormat.format(summary.usedBytes)} ${stringResource(DsR.string.home_used_suffix)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${ByteFormat.format(summary.totalBytes)} ${stringResource(DsR.string.home_total_suffix)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    AnimatedVisibility(visible = showAccountMiniBars && accounts.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            accounts.forEach { acc ->
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = acc.email.substringBefore('@'),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${ByteFormat.format(acc.usedBytes)} / ${ByteFormat.format(acc.totalBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    StorageQuotaBar(
                                        usedBytes = acc.usedBytes,
                                        totalBytes = acc.totalBytes,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Backup status & Transfers row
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
                    border = cardBorder,
                    elevation = cardElevation,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Icon(
                            imageVector = if (backupProgress.isRunning) Icons.Rounded.CloudDone else Icons.Rounded.Backup,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(DsR.string.home_phone_backup),
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (backupProgress.isRunning) {
                                "Uploading ${backupProgress.uploadedCount}/${backupProgress.totalDiscovered}"
                            } else {
                                "${backupSummary.totalFiles} saved · ${ByteFormat.format(backupSummary.totalBytes)}"
                            },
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
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }

                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenTransfers),
                    shape = RoundedCornerShape(16.dp),
                    border = cardBorder,
                    elevation = cardElevation,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = null,
                            tint = if (activeTransferCount > 0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(DsR.string.home_transfers),
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (activeTransferCount > 0) {
                                "$activeTransferCount active job${if (activeTransferCount == 1) "" else "s"}"
                            } else {
                                stringResource(DsR.string.home_queue_idle)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }
            }
        }

        // Smart quick tools strip
        item {
            Text(
                text = stringResource(DsR.string.home_quick_actions),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    QuickToolChip(
                        icon = Icons.Rounded.CloudDone,
                        label = stringResource(DsR.string.home_tool_free_space),
                        onClick = onOpenFreeUpSpace,
                    )
                }
                item {
                    QuickToolChip(
                        icon = Icons.Rounded.CleaningServices,
                        label = stringResource(DsR.string.home_tool_cleaner),
                        onClick = onOpenCleaner,
                    )
                }
                item {
                    QuickToolChip(
                        icon = Icons.Rounded.EnhancedEncryption,
                        label = stringResource(DsR.string.home_tool_vault),
                        onClick = onOpenVault,
                    )
                }
                item {
                    QuickToolChip(
                        icon = Icons.Rounded.Storage,
                        label = stringResource(DsR.string.home_tool_large_files),
                        onClick = onOpenLargeFiles,
                    )
                }
                item {
                    QuickToolChip(
                        icon = Icons.Rounded.HealthAndSafety,
                        label = stringResource(DsR.string.home_tool_health),
                        onClick = onOpenBackupHealth,
                    )
                }
            }
        }

        // Google Photos-inspired Recent Photos thumbnail strip
        if (photoHighlights.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(DsR.string.home_recent_photos),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    TextButton(onClick = onOpenGallery) {
                        Text(stringResource(DsR.string.home_see_all))
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(photoHighlights.take(15), key = { it.key }) { item ->
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { onPhotoHighlightClick(item) },
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(item.model)
                                    .size(220)
                                    .crossfade(false)
                                    .build(),
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (item.isVideo) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.55f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            if (item.isBackedUp) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(5.dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudDone,
                                        contentDescription = "Backed up",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // On-device Memories highlight card (zero cloud AI upload)
        if (memoryPhotos.size >= 2) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenGallery),
                    shape = RoundedCornerShape(18.dp),
                    border = cardBorder,
                    elevation = cardElevation,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer),
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(memoryPhotos.first().model)
                                    .size(160)
                                    .crossfade(false)
                                    .build(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(DsR.string.home_memory_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = stringResource(DsR.string.home_memory_subtitle, memoryPhotos.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Clean recent files section (excludes folders & noisy internal names)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(DsR.string.home_recent_files),
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(onClick = onOpenFiles) {
                    Text(stringResource(DsR.string.home_see_all))
                }
            }
        }

        if (cleanRecentFiles.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.AutoMirrored.Rounded.InsertDriveFile,
                    title = stringResource(DsR.string.home_no_recent_files),
                    subtitle = stringResource(DsR.string.home_no_recent_subtitle),
                )
            }
        } else {
            items(
                items = cleanRecentFiles.take(15),
                key = { "${it.accountEmail}_${it.id}" },
            ) { file ->
                RecentFileRow(
                    file = file,
                    dateFmt = dateFmt,
                    cardBorder = cardBorder,
                    onClick = { onFileClick(file) },
                )
            }
        }
    }
}

@Composable
private fun QuickToolChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun RecentFileRow(
    file: DriveFile,
    dateFmt: SimpleDateFormat,
    cardBorder: BorderStroke?,
    onClick: () -> Unit,
) {
    val icon = when {
        file.isFolder -> Icons.Rounded.Folder
        else -> when (MimeTypes.categorize(file.mimeType)) {
            FileCategory.IMAGE -> Icons.Rounded.Image
            FileCategory.VIDEO -> Icons.Rounded.VideoFile
            FileCategory.AUDIO -> Icons.Rounded.AudioFile
            FileCategory.DOCUMENT -> Icons.Rounded.Description
            FileCategory.ARCHIVE -> Icons.Rounded.Archive
            else -> Icons.AutoMirrored.Rounded.InsertDriveFile
        }
    }
    val dateLabel = if (file.modifiedTimeMillis > 0L) {
        " · ${dateFmt.format(Date(file.modifiedTimeMillis))}"
    } else {
        ""
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = cardBorder,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sizeLabel = if (file.sizeBytes > 0L) ByteFormat.format(file.sizeBytes) else ""
                Text(
                    text = listOfNotNull(
                        sizeLabel.takeIf { it.isNotEmpty() },
                        file.accountEmail,
                    ).joinToString(" · ") + dateLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
