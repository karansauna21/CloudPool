package com.ksm.cloudpool.feature.transfers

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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ksm.cloudpool.core.common.ByteFormat
import com.ksm.cloudpool.core.designsystem.component.EmptyState
import com.ksm.cloudpool.domain.model.TransferDirection
import com.ksm.cloudpool.domain.model.TransferItem
import com.ksm.cloudpool.domain.model.TransferStatus

enum class TransferFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    COMPLETED("Completed"),
    FAILED("Failed"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransfersScreen(
    transfers: List<TransferItem>,
    onBack: () -> Unit,
    onPause: (TransferItem) -> Unit,
    onResumeOrRetry: (TransferItem) -> Unit,
    onCancel: (TransferItem) -> Unit,
    onClearCompleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var filter by remember { mutableStateOf(TransferFilter.ALL) }

    val filtered = remember(transfers, filter) {
        when (filter) {
            TransferFilter.ALL -> transfers
            TransferFilter.ACTIVE -> transfers.filter {
                it.status == TransferStatus.ACTIVE ||
                    it.status == TransferStatus.QUEUED ||
                    it.status == TransferStatus.PAUSED
            }
            TransferFilter.COMPLETED -> transfers.filter { it.status == TransferStatus.COMPLETED }
            TransferFilter.FAILED -> transfers.filter {
                it.status == TransferStatus.FAILED || it.status == TransferStatus.CANCELLED
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Transfers") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (transfers.any {
                            it.status == TransferStatus.COMPLETED || it.status == TransferStatus.CANCELLED
                        }
                    ) {
                        IconButton(onClick = onClearCompleted) {
                            Icon(Icons.Rounded.ClearAll, contentDescription = "Clear completed")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(TransferFilter.entries) { item ->
                    FilterChip(
                        selected = filter == item,
                        onClick = { filter = item },
                        label = { Text(item.label) },
                    )
                }
            }

            if (filtered.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.SwapVert,
                    title = "No transfers",
                    subtitle = "Uploads and downloads queued via WorkManager appear here.",
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(items = filtered, key = { it.id }) { transfer ->
                        TransferCard(
                            item = transfer,
                            onPause = { onPause(transfer) },
                            onResumeOrRetry = { onResumeOrRetry(transfer) },
                            onCancel = { onCancel(transfer) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransferCard(
    item: TransferItem,
    onPause: () -> Unit,
    onResumeOrRetry: () -> Unit,
    onCancel: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when {
                        item.status == TransferStatus.COMPLETED -> Icons.Rounded.CheckCircle
                        item.status == TransferStatus.FAILED -> Icons.Rounded.ErrorOutline
                        item.direction == TransferDirection.UPLOAD -> Icons.Rounded.CloudUpload
                        else -> Icons.Rounded.CloudDownload
                    },
                    contentDescription = null,
                    tint = when (item.status) {
                        TransferStatus.FAILED -> MaterialTheme.colorScheme.error
                        TransferStatus.COMPLETED -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.secondary
                    },
                    modifier = Modifier.size(28.dp),
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.fileName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${item.direction.name.lowercase().replaceFirstChar(Char::uppercase)} · ${item.accountEmail}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                when (item.status) {
                    TransferStatus.ACTIVE, TransferStatus.QUEUED -> {
                        IconButton(onClick = onPause) {
                            Icon(Icons.Rounded.Pause, contentDescription = "Pause")
                        }
                        IconButton(onClick = onCancel) {
                            Icon(
                                Icons.Rounded.Cancel,
                                contentDescription = "Cancel",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    TransferStatus.PAUSED -> {
                        IconButton(onClick = onResumeOrRetry) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume")
                        }
                        IconButton(onClick = onCancel) {
                            Icon(
                                Icons.Rounded.Cancel,
                                contentDescription = "Cancel",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    TransferStatus.FAILED, TransferStatus.CANCELLED -> {
                        IconButton(onClick = onResumeOrRetry) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Retry")
                        }
                    }

                    TransferStatus.COMPLETED -> Unit
                }
            }

            if (item.status == TransferStatus.ACTIVE || item.status == TransferStatus.QUEUED) {
                Spacer(modifier = Modifier.height(8.dp))
                if (item.totalBytes > 0L && item.transferredBytes > 0L) {
                    LinearProgressIndicator(
                        progress = { item.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        drawStopIndicator = {},
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = buildString {
                    append(item.status.name.lowercase().replaceFirstChar(Char::uppercase))
                    if (item.totalBytes > 0L) {
                        append(" · ")
                        append(ByteFormat.format(item.totalBytes))
                    }
                    if (!item.errorMessage.isNullOrBlank()) {
                        append(" · ")
                        append(item.errorMessage)
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (item.status == TransferStatus.FAILED) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}
