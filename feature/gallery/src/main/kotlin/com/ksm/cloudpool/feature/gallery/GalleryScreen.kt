package com.ksm.cloudpool.feature.gallery

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.ksm.cloudpool.core.designsystem.component.EmptyState
import com.ksm.cloudpool.domain.model.DriveAccount
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class GalleryTab(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    CAMERA("Camera"),
    SCREENSHOTS("Screenshots"),
    WHATSAPP("WhatsApp"),
    BACKED_UP("Backed Up"),
    NOT_BACKED_UP("Not Backed Up"),
}

data class GalleryMediaItem(
    val key: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedTimeMillis: Long,
    val isVideo: Boolean,
    val localUri: String? = null,
    val relativePath: String = "",
    val driveAccountEmail: String? = null,
    val driveFileId: String? = null,
    val thumbnailUrl: String? = null,
) {
    val isBackedUp: Boolean
        get() = !driveAccountEmail.isNullOrBlank()
}

private sealed interface TimelineGridEntry {
    val key: String

    data class Header(override val key: String, val label: String) : TimelineGridEntry
    data class Media(override val key: String, val item: GalleryMediaItem, val monthLabel: String) : TimelineGridEntry
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(
    items: List<GalleryMediaItem>,
    selectedTab: GalleryTab,
    accounts: List<DriveAccount> = emptyList(),
    selectedAccountEmail: String? = null,
    onSelectAccountFilter: (String?) -> Unit = {},
    onSelectTab: (GalleryTab) -> Unit,
    onRefresh: () -> Unit,
    onItemClick: (GalleryMediaItem) -> Unit,
    onShareItems: (List<GalleryMediaItem>) -> Unit,
    onDeleteItems: (List<GalleryMediaItem>) -> Unit,
    onOpenFreeUpSpace: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val gridState = rememberLazyGridState()
    var selectedKeys by remember { mutableStateOf(setOf<String>()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val filteredItems = remember(items, selectedTab, selectedAccountEmail) {
        items.filter { item ->
            val pathLower = "${item.relativePath.lowercase()}/${item.displayName.lowercase()}"
            val matchesFilter = when (selectedTab) {
                GalleryTab.ALL -> true
                GalleryTab.PHOTOS -> !item.isVideo
                GalleryTab.VIDEOS -> item.isVideo
                GalleryTab.CAMERA -> pathLower.contains("camera") || pathLower.contains("dcim/camera")
                GalleryTab.SCREENSHOTS -> pathLower.contains("screenshot")
                GalleryTab.WHATSAPP -> pathLower.contains("whatsapp")
                GalleryTab.BACKED_UP -> item.isBackedUp
                GalleryTab.NOT_BACKED_UP -> !item.isBackedUp
            }
            val matchesAccount = selectedAccountEmail == null ||
                item.driveAccountEmail.equals(selectedAccountEmail, ignoreCase = true)
            matchesFilter && matchesAccount
        }
    }

    // Group items by Month & Year timeline header (e.g., "December 2026")
    val timelineEntries = remember(filteredItems) {
        val fmt = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        val out = ArrayList<TimelineGridEntry>(filteredItems.size + 12)
        var currentHeader: String? = null
        for (item in filteredItems) {
            val label = if (item.modifiedTimeMillis > 0L) {
                fmt.format(Date(item.modifiedTimeMillis))
            } else {
                "Earlier"
            }
            if (label != currentHeader) {
                currentHeader = label
                out += TimelineGridEntry.Header(key = "hdr_$label", label = label)
            }
            out += TimelineGridEntry.Media(key = item.key, item = item, monthLabel = label)
        }
        out
    }

    // Floating date indicator synced to scroll position
    val currentVisibleMonth by remember(timelineEntries) {
        derivedStateOf {
            if (!gridState.isScrollInProgress && gridState.firstVisibleItemIndex == 0) {
                null
            } else {
                when (val entry = timelineEntries.getOrNull(gridState.firstVisibleItemIndex)) {
                    is TimelineGridEntry.Header -> entry.label
                    is TimelineGridEntry.Media -> entry.monthLabel
                    null -> null
                }
            }
        }
    }

    val isSelecting = selectedKeys.isNotEmpty()
    val selectedItems = remember(filteredItems, selectedKeys) {
        filteredItems.filter { it.key in selectedKeys }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (isSelecting) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { selectedKeys = emptySet() }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                    }
                    Text(
                        text = "${selectedKeys.size} selected",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = {
                        selectedKeys = filteredItems.map { it.key }.toSet()
                    }) {
                        Icon(Icons.Rounded.SelectAll, contentDescription = "Select all")
                    }
                    IconButton(onClick = {
                        onShareItems(selectedItems)
                        selectedKeys = emptySet()
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share selected")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete selected",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gallery",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val backedUpCount = items.count { it.isBackedUp }
                    Text(
                        text = "${filteredItems.size} shown · $backedUpCount backed up",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onOpenFreeUpSpace) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = "Free up space")
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh gallery")
                }
            }
        }

        // Smart horizontal filter chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(GalleryTab.entries) { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { onSelectTab(tab) },
                    label = {
                        Text(
                            text = tab.label,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }

        // Optional connected Drive account chips
        if (accounts.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(
                        selected = selectedAccountEmail == null,
                        onClick = { onSelectAccountFilter(null) },
                        label = {
                            Text(
                                text = "All Drives",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
                items(items = accounts, key = { "acc_${it.email}" }) { account ->
                    FilterChip(
                        selected = selectedAccountEmail.equals(account.email, ignoreCase = true),
                        onClick = { onSelectAccountFilter(account.email) },
                        label = {
                            Text(
                                text = account.email.substringBefore("@"),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }

        if (filteredItems.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.PhotoLibrary,
                title = "No media found",
                subtitle = "Try another filter, grant media permission, or sync your Google Drives.",
                action = {
                    FilterChip(
                        selected = false,
                        onClick = onRefresh,
                        label = { Text("Refresh gallery") },
                    )
                },
            )
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(
                        items = timelineEntries,
                        key = { it.key },
                        span = { entry ->
                            when (entry) {
                                is TimelineGridEntry.Header -> GridItemSpan(3)
                                is TimelineGridEntry.Media -> GridItemSpan(1)
                            }
                        },
                    ) { entry ->
                        when (entry) {
                            is TimelineGridEntry.Header -> {
                                Text(
                                    text = entry.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                )
                            }

                            is TimelineGridEntry.Media -> {
                                val item = entry.item
                                val isSelected = item.key in selectedKeys
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .combinedClickable(
                                            onClick = {
                                                if (isSelecting) {
                                                    selectedKeys = if (isSelected) {
                                                        selectedKeys - item.key
                                                    } else {
                                                        selectedKeys + item.key
                                                    }
                                                } else {
                                                    onItemClick(item)
                                                }
                                            },
                                            onLongClick = {
                                                selectedKeys = selectedKeys + item.key
                                            },
                                        ),
                                ) {
                                    val imageModel = item.localUri ?: item.thumbnailUrl
                                    if (!imageModel.isNullOrBlank()) {
                                        val request = remember(imageModel) {
                                            ImageRequest.Builder(context)
                                                .data(imageModel)
                                                .size(240)
                                                .crossfade(false)
                                                .build()
                                        }
                                        AsyncImage(
                                            model = request,
                                            contentDescription = item.displayName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }

                                    if (item.isVideo) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.55f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Video",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }

                                    // Backup status + account badge
                                    Surface(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(4.dp),
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (item.isBackedUp) {
                                            Color.Black.copy(alpha = 0.72f)
                                        } else {
                                            Color.Black.copy(alpha = 0.52f)
                                        },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = if (item.isBackedUp) {
                                                    Icons.Rounded.CloudDone
                                                } else {
                                                    Icons.Rounded.CloudOff
                                                },
                                                contentDescription = if (item.isBackedUp) "Backed up" else "Local only",
                                                tint = if (item.isBackedUp) Color(0xFF7CF5B8) else Color.White.copy(alpha = 0.85f),
                                                modifier = Modifier.size(12.dp),
                                            )
                                            val acctEmail = item.driveAccountEmail
                                            if (!acctEmail.isNullOrBlank()) {
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(
                                                    text = acctEmail.substringBefore("@").take(8),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }

                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(22.dp)
                                                .background(Color.White, CircleShape),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating fast-scroll date indicator pill
                currentVisibleMonth?.let { month ->
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 12.dp, end = 12.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.88f),
                        shadowElevation = 4.dp,
                    ) {
                        Text(
                            text = month,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete ${selectedItems.size} item(s)?") },
            text = {
                Text(
                    "Drive items will be moved to Trash. Local device items will be removed if permitted by Android.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        val toDelete = selectedItems
                        selectedKeys = emptySet()
                        onDeleteItems(toDelete)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}
