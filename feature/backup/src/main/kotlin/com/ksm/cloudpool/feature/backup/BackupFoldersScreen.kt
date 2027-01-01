package com.ksm.cloudpool.feature.backup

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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ksm.cloudpool.core.common.ByteFormat
import com.ksm.cloudpool.core.designsystem.component.EmptyState
import com.ksm.cloudpool.domain.model.DetectedDeviceFolder

private enum class FolderFilterTab(val label: String) {
    ALL("All"),
    SELECTED("Selected"),
    LARGE("≥ 5 MB"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupFoldersScreen(
    folders: List<DetectedDeviceFolder>,
    onlySelectedMode: Boolean = false,
    onToggleOnlySelectedMode: (Boolean) -> Unit = {},
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onToggleFolder: (DetectedDeviceFolder, Boolean) -> Unit,
    onBulkSetIncluded: (List<DetectedDeviceFolder>, Boolean) -> Unit = { list, inc ->
        list.forEach { onToggleFolder(it, inc) }
    },
    onApplyPreset: (Set<String>) -> Unit = {},
    onAddPreset: (Set<String>) -> Unit = {},
    onAddCustomSafFolder: () -> Unit,
    onRemoveCustomSafFolder: (DetectedDeviceFolder) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterTab by remember { mutableStateOf(FolderFilterTab.ALL) }

    val includedCount = folders.count { it.isIncluded }
    val includedBytes = folders.filter { it.isIncluded }.sumOf { it.totalBytes }
    val minLargeBytes = 5L * 1024L * 1024L

    val displayedFolders = remember(folders, searchQuery, filterTab) {
        val needle = searchQuery.trim().lowercase()
        folders
            .filter { f ->
                val matchesQuery = needle.isEmpty() ||
                    f.displayName.lowercase().contains(needle) ||
                    f.folderKey.lowercase().contains(needle)
                val matchesTab = when (filterTab) {
                    FolderFilterTab.ALL -> true
                    FolderFilterTab.SELECTED -> f.isIncluded
                    FolderFilterTab.LARGE -> f.totalBytes >= minLargeBytes || f.isIncluded
                }
                matchesQuery && matchesTab
            }
            // Pin selected folders to the top so users immediately see what will be backed up.
            .sortedWith(
                compareByDescending<DetectedDeviceFolder> { it.isIncluded }
                    .thenByDescending { it.isCustomSaf }
                    .thenByDescending { it.totalBytes },
            )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Backup folders")
                        Text(
                            text = "$includedCount / ${folders.size} selected · ${ByteFormat.format(includedBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Rescan folders")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddCustomSafFolder,
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Add custom SAF folder")
            }
        },
    ) { innerPadding ->
        if (folders.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.Folder,
                title = "No folders detected",
                subtitle = "Grant media permissions and refresh, or tap + to add a custom SAF folder.",
                modifier = Modifier.padding(innerPadding),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Backup mode switcher: All except excluded vs Only selected (whitelist)
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleOnlySelectedMode(!onlySelectedMode) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (onlySelectedMode) "Mode: Only selected folders" else "Mode: All except turned off",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = if (onlySelectedMode) {
                                        "New random app folders will NOT auto-backup."
                                    } else {
                                        "All new folders default ON unless excluded."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = onlySelectedMode,
                                onCheckedChange = onToggleOnlySelectedMode,
                            )
                        }
                    }
                }

                // Search bar
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search ${folders.size} folders…") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // 1-tap Select All / Deselect All + Quick Presets
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            AssistChip(
                                onClick = { onBulkSetIncluded(folders, true) },
                                label = { Text("Select All") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.SelectAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                            )
                        }
                        item {
                            AssistChip(
                                onClick = { onBulkSetIncluded(folders, false) },
                                label = { Text("Deselect All") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Deselect, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                            )
                        }
                        item {
                            AssistChip(
                                onClick = { onApplyPreset(setOf("camera")) },
                                label = { Text("Camera Only") },
                            )
                        }
                        item {
                            AssistChip(
                                onClick = { onApplyPreset(setOf("camera", "screenshots")) },
                                label = { Text("Camera + Shots") },
                            )
                        }
                        item {
                            AssistChip(
                                onClick = { onAddPreset(setOf("whatsapp images", "whatsapp video")) },
                                label = { Text("+ WhatsApp") },
                            )
                        }
                    }
                }

                // Filter tabs (All / Selected / >= 5 MB)
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FolderFilterTab.entries.forEach { tab ->
                            val label = when (tab) {
                                FolderFilterTab.ALL -> "${tab.label} (${folders.size})"
                                FolderFilterTab.SELECTED -> "${tab.label} ($includedCount)"
                                FolderFilterTab.LARGE -> tab.label
                            }
                            FilterChip(
                                selected = filterTab == tab,
                                onClick = { filterTab = tab },
                                label = { Text(label, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                }

                if (displayedFolders.isEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No folders match your current search or filter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(items = displayedFolders, key = { it.folderKey }) { folder ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (folder.isIncluded) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleFolder(folder, !folder.isIncluded) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (folder.isCustomSaf) {
                                        Icons.Rounded.FolderSpecial
                                    } else {
                                        Icons.Rounded.Folder
                                    },
                                    contentDescription = null,
                                    tint = if (folder.isIncluded) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    },
                                    modifier = Modifier.size(26.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder.displayName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${folder.itemCount} item${if (folder.itemCount == 1) "" else "s"} · ${ByteFormat.format(folder.totalBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = if (folder.isCustomSaf) "Custom SAF folder" else folder.folderKey,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (folder.isCustomSaf) {
                                    IconButton(onClick = { onRemoveCustomSafFolder(folder) }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove custom folder",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                                Switch(
                                    checked = folder.isIncluded,
                                    onCheckedChange = { checked -> onToggleFolder(folder, checked) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
