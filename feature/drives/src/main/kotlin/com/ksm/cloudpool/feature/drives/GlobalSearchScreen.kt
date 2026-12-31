package com.ksm.cloudpool.feature.drives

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
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ksm.cloudpool.core.common.ByteFormat
import com.ksm.cloudpool.core.common.FileCategory
import com.ksm.cloudpool.core.common.MimeTypes
import com.ksm.cloudpool.core.designsystem.component.EmptyState
import com.ksm.cloudpool.domain.model.DriveAccount
import com.ksm.cloudpool.domain.search.GlobalSearchMatcher
import com.ksm.cloudpool.domain.search.SearchMinSizeFilter
import com.ksm.cloudpool.domain.search.UnifiedSearchEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GlobalSearchScreen(
    allEntries: List<UnifiedSearchEntry>,
    accounts: List<DriveAccount>,
    onBack: () -> Unit,
    onEntryClick: (UnifiedSearchEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<FileCategory?>(null) }
    var selectedMinSize by remember { mutableStateOf(SearchMinSizeFilter.ANY) }
    var selectedAccount by remember { mutableStateOf<String?>(null) }

    val filtered = remember(allEntries, query, selectedCategory, selectedMinSize, selectedAccount) {
        GlobalSearchMatcher.filter(
            items = allEntries,
            query = query,
            category = selectedCategory,
            minSize = selectedMinSize,
            accountEmailFilter = selectedAccount,
            includeFolders = true,
        ).take(250)
    }

    val dateFmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search all Drives & phone…") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
            )
        }

        // File type chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All") },
                )
            }
            items(
                listOf(
                    FileCategory.IMAGE to "Images",
                    FileCategory.VIDEO to "Videos",
                    FileCategory.AUDIO to "Audio",
                    FileCategory.DOCUMENT to "Docs/PDF",
                    FileCategory.ARCHIVE to "Archives",
                ),
            ) { (cat, label) ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                    label = { Text(label) },
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Size & Drive account filters
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(SearchMinSizeFilter.entries) { sizeFilter ->
                FilterChip(
                    selected = selectedMinSize == sizeFilter,
                    onClick = { selectedMinSize = sizeFilter },
                    label = { Text(sizeFilter.label) },
                )
            }
            items(accounts, key = { it.email }) { account ->
                val shortName = account.email.substringBefore('@')
                FilterChip(
                    selected = selectedAccount == account.email,
                    onClick = {
                        selectedAccount = if (selectedAccount == account.email) null else account.email
                    },
                    label = { Text(shortName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }

        Text(
            text = "${filtered.size} result${if (filtered.size == 1) "" else "s"} across ${accounts.size} Drive(s) & phone",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )

        if (filtered.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.Search,
                title = "No matching items",
                subtitle = "Try a shorter keyword or clear one of the filters.",
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.key }) { entry ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEntryClick(entry) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = searchEntryIcon(entry),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val source = when {
                                    entry.isLocal && !entry.accountEmail.isNullOrBlank() -> "Phone · ${entry.accountEmail}"
                                    entry.isLocal -> "Phone"
                                    else -> entry.accountEmail ?: "Google Drive"
                                }
                                val sizeStr = if (entry.isFolder) "Folder" else ByteFormat.format(entry.sizeBytes)
                                val dateStr = if (entry.modifiedTimeMillis > 0L) {
                                    " · ${dateFmt.format(Date(entry.modifiedTimeMillis))}"
                                } else {
                                    ""
                                }
                                Text(
                                    text = "$sizeStr$dateStr · $source",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (entry.isLocal) {
                                Icon(
                                    imageVector = Icons.Rounded.PhoneAndroid,
                                    contentDescription = "Local",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun searchEntryIcon(entry: UnifiedSearchEntry) = when {
    entry.isFolder -> Icons.Rounded.Folder
    else -> when (MimeTypes.categorize(entry.mimeType)) {
        FileCategory.IMAGE -> Icons.Rounded.Image
        FileCategory.VIDEO -> Icons.Rounded.VideoFile
        FileCategory.AUDIO -> Icons.Rounded.AudioFile
        FileCategory.DOCUMENT -> Icons.Rounded.Description
        FileCategory.ARCHIVE -> Icons.Rounded.Archive
        else -> Icons.AutoMirrored.Rounded.InsertDriveFile
    }
}
