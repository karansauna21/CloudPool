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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ksm.cloudpool.core.designsystem.component.EmptyState

enum class GalleryTab(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
}

data class GalleryMediaItem(
    val key: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedTimeMillis: Long,
    val isVideo: Boolean,
    val localUri: String? = null,
    val driveAccountEmail: String? = null,
    val driveFileId: String? = null,
    val thumbnailUrl: String? = null,
) {
    val isBackedUp: Boolean
        get() = !driveAccountEmail.isNullOrBlank()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(
    items: List<GalleryMediaItem>,
    selectedTab: GalleryTab,
    onSelectTab: (GalleryTab) -> Unit,
    onRefresh: () -> Unit,
    onItemClick: (GalleryMediaItem) -> Unit,
    onShareItems: (List<GalleryMediaItem>) -> Unit,
    onDeleteItems: (List<GalleryMediaItem>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedKeys by remember { mutableStateOf(setOf<String>()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val filteredItems = remember(items, selectedTab) {
        when (selectedTab) {
            GalleryTab.ALL -> items
            GalleryTab.PHOTOS -> items.filter { !it.isVideo }
            GalleryTab.VIDEOS -> items.filter { it.isVideo }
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
                    )
                    val backedUpCount = items.count { it.isBackedUp }
                    Text(
                        text = "${items.size} items · $backedUpCount backed up",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh gallery")
                }
            }
        }

        TabRow(selectedTabIndex = selectedTab.ordinal) {
            GalleryTab.entries.forEach { tab ->
                Tab(
                    selected = selectedTab == tab,
                    onClick = { onSelectTab(tab) },
                    text = { Text(tab.label) },
                )
            }
        }

        if (filteredItems.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.PhotoLibrary,
                title = "No media found",
                subtitle = "Grant media permission or sync your Google Drives to view photos & videos.",
                action = {
                    FilterChip(
                        selected = false,
                        onClick = onRefresh,
                        label = { Text("Refresh gallery") },
                    )
                },
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(items = filteredItems, key = { it.key }) { item ->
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
                            AsyncImage(
                                model = imageModel,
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
                                if (item.isBackedUp) {
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = item.driveAccountEmail!!.substringBefore("@").take(8),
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
