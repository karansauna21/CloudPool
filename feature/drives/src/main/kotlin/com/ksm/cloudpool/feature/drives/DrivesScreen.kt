package com.ksm.cloudpool.feature.drives

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ksm.cloudpool.core.common.ByteFormat
import com.ksm.cloudpool.core.designsystem.component.EmptyState
import com.ksm.cloudpool.core.designsystem.component.StorageQuotaBar
import com.ksm.cloudpool.domain.model.DriveAccount
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DrivesScreen(
    accounts: List<DriveAccount>,
    isAuthorizing: Boolean,
    isSyncing: Boolean,
    statusMessage: String?,
    onAddGoogleAccount: () -> Unit,
    onSetActiveAccount: (DriveAccount) -> Unit,
    onReauthorizeAccount: (DriveAccount) -> Unit,
    onSyncAccount: (DriveAccount) -> Unit,
    onSyncAll: () -> Unit,
    onDisconnectAccount: (DriveAccount) -> Unit,
    lowQuotaThresholdBytes: Long = 1024L * 1024L * 1024L,
    modifier: Modifier = Modifier,
) {
    var pendingDisconnect by remember { mutableStateOf<DriveAccount?>(null) }

    val totalPoolBytes = accounts.sumOf { it.totalBytes }
    val usedPoolBytes = accounts.sumOf { it.usedBytes }
    val freePoolBytes = (totalPoolBytes - usedPoolBytes).coerceAtLeast(0L)
    val poolEquation = remember(accounts) {
        if (accounts.size > 1 && accounts.all { it.totalBytes > 0L }) {
            val parts = accounts.joinToString(" + ") { ByteFormat.format(it.totalBytes) }
            "$parts = ${ByteFormat.format(totalPoolBytes)}"
        } else {
            null
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Connected Drives",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "${accounts.size} account${if (accounts.size == 1) "" else "s"} · Tokens cached in memory only",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onAddGoogleAccount,
                    enabled = !isAuthorizing,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    if (isAuthorizing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add")
                }
            }
        }

        if (accounts.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    ),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Combined Total Storage",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (totalPoolBytes > 0L) {
                                        "${ByteFormat.format(freePoolBytes)} free across ${accounts.size} Drive${if (accounts.size == 1) "" else "s"}"
                                    } else {
                                        "Sync drives to load combined quota"
                                    },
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

                        Spacer(modifier = Modifier.height(10.dp))

                        if (poolEquation != null) {
                            Text(
                                text = poolEquation,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        StorageQuotaBar(
                            usedBytes = usedPoolBytes,
                            totalBytes = totalPoolBytes,
                        )
                    }
                }
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }

        if (accounts.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.CloudQueue,
                    title = "No Google Drives connected",
                    subtitle = "Add one or more Google accounts to pool storage together.",
                    action = {
                        Button(onClick = onAddGoogleAccount, enabled = !isAuthorizing) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add Google account")
                        }
                    },
                )
            }
        } else {
            items(items = accounts, key = { it.email }) { account ->
                DriveAccountCard(
                    account = account,
                    isSyncing = isSyncing,
                    onSetActive = { onSetActiveAccount(account) },
                    onReauthorize = { onReauthorizeAccount(account) },
                    onSync = { onSyncAccount(account) },
                    onDisconnect = { pendingDisconnect = account },
                    isLowQuota = account.totalBytes > 0L && account.freeBytes < lowQuotaThresholdBytes,
                )
            }
        }
    }

    pendingDisconnect?.let { account ->
        AlertDialog(
            onDismissRequest = { pendingDisconnect = null },
            title = { Text("Disconnect ${account.displayName}?") },
            text = {
                Text(
                    "This clears only the local cache, file index, and account record for " +
                        "${account.email} from CloudPool. Your files on Google Drive will NOT be deleted.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDisconnect = null
                        onDisconnectAccount(account)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("Disconnect")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDisconnect = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun DriveAccountCard(
    account: DriveAccount,
    isSyncing: Boolean,
    onSetActive: () -> Unit,
    onReauthorize: () -> Unit,
    onSync: () -> Unit,
    onDisconnect: () -> Unit,
    isLowQuota: Boolean = false,
) {
    val lastSyncedLabel = remember(account.lastSyncedAt) {
        if (account.lastSyncedAt > 0L) {
            val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
            "Synced ${fmt.format(Date(account.lastSyncedAt))}"
        } else {
            "Not synced yet"
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !account.isActive, onClick = onSetActive),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (account.isActive) {
                MaterialTheme.colorScheme.surfaceContainerHighest
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!account.photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = account.photoUrl,
                            contentDescription = account.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = account.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (account.isActive) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Active account",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Text(
                        text = account.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (account.isActive) "Active · $lastSyncedLabel" else lastSyncedLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                IconButton(onClick = onSync, enabled = !isSyncing) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Sync drive",
                    )
                }
                IconButton(onClick = onDisconnect) {
                    Icon(
                        imageVector = Icons.Rounded.LinkOff,
                        contentDescription = "Disconnect account",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            StorageQuotaBar(
                usedBytes = account.usedBytes,
                totalBytes = account.totalBytes,
            )

            if (!account.isActive) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSetActive,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Switch to this Drive")
                }
            }

            if (isLowQuota) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Low space (${ByteFormat.format(account.freeBytes)} left) — add a Drive or free up space",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            if (account.needsReauth) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onReauthorize,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Tap to Reconnect Drive access")
                }
            }
        }
    }
}
