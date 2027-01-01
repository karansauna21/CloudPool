package com.ksm.cloudpool.feature.backup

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.ksm.cloudpool.domain.model.CleanerMediaItem
import com.ksm.cloudpool.domain.model.DuplicateGroupUi

enum class CleanerTab(val label: String) {
    EXACT("Exact (SHA-256)"),
    SIMILAR("Similar (dHash)"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanerScreen(
    exactGroups: List<DuplicateGroupUi>,
    similarGroups: List<DuplicateGroupUi>,
    isScanning: Boolean,
    statusMessage: String?,
    onBack: () -> Unit,
    onRescan: (CleanerTab) -> Unit,
    onDeleteSelected: (List<CleanerMediaItem>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableStateOf(CleanerTab.EXACT) }
    val activeGroups = if (selectedTab == CleanerTab.EXACT) exactGroups else similarGroups
    var selectedUris by remember(selectedTab, activeGroups) {
        // Pre-select exact SHA-256 duplicates only; leave heuristic SIMILAR photos opt-in.
        mutableStateOf(
            if (selectedTab == CleanerTab.EXACT) {
                activeGroups.flatMap { g -> g.extraItems.map { it.uri } }.toSet()
            } else {
                emptySet()
            },
        )
    }
    var showConfirm by remember { mutableStateOf(false) }

    val allExtraItems = remember(activeGroups) {
        activeGroups.flatMap { it.extraItems }
    }
    val selectedItems = remember(allExtraItems, selectedUris) {
        allExtraItems.filter { it.uri in selectedUris }
    }
    val savedBytes = remember(selectedItems) { selectedItems.sumOf { it.sizeBytes } }

    LaunchedEffect(selectedTab) {
        onRescan(selectedTab)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Duplicate Cleaner") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { onRescan(selectedTab) }, enabled = !isScanning) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Rescan")
                    }
                },
            )
        },
        bottomBar = {
            if (!isScanning && selectedItems.isNotEmpty()) {
                Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Button(
                            onClick = { showConfirm = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Delete ${selectedItems.size} duplicates (Save ${ByteFormat.format(savedBytes)})")
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            TabRow(selectedTabIndex = selectedTab.ordinal) {
                CleanerTab.entries.forEach { tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        text = { Text(tab.label) },
                    )
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            when {
                isScanning -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (selectedTab == CleanerTab.EXACT) {
                                    "Scanning exact SHA-256 duplicates…"
                                } else {
                                    "Comparing thumbnails with dHash…"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }

                activeGroups.isEmpty() -> {
                    EmptyState(
                        icon = if (selectedTab == CleanerTab.EXACT) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.AutoAwesome
                        },
                        title = if (selectedTab == CleanerTab.EXACT) {
                            "No exact duplicates found"
                        } else {
                            "No similar photos found"
                        },
                        subtitle = "At least one original copy is always kept safe in every group.",
                    )
                }

                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 10.dp,
                            bottom = 88.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(items = activeGroups, key = { it.groupId }) { group ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = if (group.isSimilarMatch) {
                                            "Similar group · Save ${ByteFormat.format(group.reclaimableBytes)}"
                                        } else {
                                            "Exact match · Save ${ByteFormat.format(group.reclaimableBytes)}"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))

                                    // Safe original (always kept, no checkbox)
                                    CleanerItemRow(
                                        item = group.keepItem,
                                        isKeepOriginal = true,
                                        checked = false,
                                        onToggle = {},
                                    )

                                    group.extraItems.forEach { extra ->
                                        val isChecked = extra.uri in selectedUris
                                        CleanerItemRow(
                                            item = extra,
                                            isKeepOriginal = false,
                                            checked = isChecked,
                                            onToggle = {
                                                selectedUris = if (isChecked) {
                                                    selectedUris - extra.uri
                                                } else {
                                                    selectedUris + extra.uri
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Delete ${selectedItems.size} duplicate(s)?") },
            text = {
                Text(
                    "This removes ${ByteFormat.format(savedBytes)} of extra local copies. " +
                        "One original copy in every group is kept safe.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirm = false
                        onDeleteSelected(selectedItems)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun CleanerItemRow(
    item: CleanerMediaItem,
    isKeepOriginal: Boolean,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isKeepOriginal, onClick = onToggle)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = item.uri,
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isKeepOriginal) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = ByteFormat.format(item.sizeBytes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isKeepOriginal) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.VerifiedUser,
                        contentDescription = "Keep safe",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Keep",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        } else {
            Checkbox(checked = checked, onCheckedChange = { onToggle() })
        }
    }
}
