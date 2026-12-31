package com.ksm.cloudpool.feature.files

import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ksm.cloudpool.core.common.ByteFormat
import com.ksm.cloudpool.core.common.FileCategory
import com.ksm.cloudpool.core.common.MimeTypes
import com.ksm.cloudpool.core.designsystem.component.EmptyState
import com.ksm.cloudpool.domain.model.DriveAccount
import com.ksm.cloudpool.domain.model.DriveFile

enum class FilesSourceTab(val label: String) {
    DRIVE("Google Drive"),
    LOCAL("Local / SAF"),
}

enum class FilesViewMode(val label: String) {
    BROWSE("Browse"),
    ALL("All"),
    TRASH("Trash"),
}

data class FolderBreadcrumb(
    val id: String,
    val name: String,
)

@Composable
fun FilesScreen(
    files: List<DriveFile>,
    accounts: List<DriveAccount>,
    activeAccount: DriveAccount?,
    foldersForMove: List<DriveFile>,
    viewMode: FilesViewMode,
    breadcrumbs: List<FolderBreadcrumb>,
    searchQuery: String,
    selectedAccountEmail: String?,
    statusMessage: String?,
    onViewModeChange: (FilesViewMode) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectAccount: (String?) -> Unit,
    onOpenFolder: (DriveFile) -> Unit,
    onNavigateBreadcrumb: (Int) -> Unit,
    onNavigateUp: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onUploadFileClick: () -> Unit,
    onDownloadFile: (DriveFile) -> Unit,
    onRenameFile: (DriveFile, String) -> Unit,
    onMoveFile: (DriveFile, String) -> Unit,
    onCopyFile: (DriveFile, String, String?) -> Unit,
    onTrashFile: (DriveFile) -> Unit,
    onRestoreFile: (DriveFile) -> Unit,
    onDeletePermanently: (DriveFile) -> Unit,
    onShareLink: (DriveFile) -> Unit,
    onFileClick: (DriveFile) -> Unit,
    safTreeUri: Uri? = null,
    onPickSafFolder: () -> Unit = {},
    onOpenLocalFile: (LocalBrowserItem) -> Unit = {},
    onOpenCleaner: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var sourceTab by remember { mutableStateOf(FilesSourceTab.DRIVE) }
    var showCreateMenu by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<DriveFile?>(null) }
    var moveTarget by remember { mutableStateOf<DriveFile?>(null) }
    var copyTarget by remember { mutableStateOf<DriveFile?>(null) }
    var deleteTarget by remember { mutableStateOf<DriveFile?>(null) }
    var detailsTarget by remember { mutableStateOf<DriveFile?>(null) }

    // 1-step folder back on system Back button / gesture:
    // Priority: clear search -> step up 1 folder -> switch back to Drive tab -> allow exit to Home.
    BackHandler(
        enabled = sourceTab == FilesSourceTab.DRIVE && (searchQuery.isNotBlank() || breadcrumbs.size > 1),
    ) {
        when {
            searchQuery.isNotBlank() -> onSearchQueryChange("")
            viewMode != FilesViewMode.BROWSE -> onViewModeChange(FilesViewMode.BROWSE)
            breadcrumbs.size > 1 -> onNavigateUp()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TabRow(selectedTabIndex = sourceTab.ordinal) {
                FilesSourceTab.entries.forEach { tab ->
                    Tab(
                        selected = sourceTab == tab,
                        onClick = { sourceTab = tab },
                        text = { Text(tab.label) },
                    )
                }
            }

            if (sourceTab == FilesSourceTab.LOCAL) {
                LocalFilesBrowser(
                    safTreeUri = safTreeUri,
                    onPickSafFolder = onPickSafFolder,
                    onOpenLocalFile = onOpenLocalFile,
                    modifier = Modifier.fillMaxSize(),
                )
                return@Column
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                placeholder = { Text("Search across all Drives") },
                leadingIcon = {
                    Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(imageVector = Icons.Rounded.Clear, contentDescription = "Clear search")
                            }
                        }
                        IconButton(onClick = onOpenCleaner) {
                            Icon(imageVector = Icons.Rounded.CleaningServices, contentDescription = "Duplicate cleaner")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
            )

            // Mode switcher: Browse / All / Trash
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(FilesViewMode.entries) { mode ->
                    FilterChip(
                        selected = viewMode == mode,
                        onClick = { onViewModeChange(mode) },
                        label = { Text(mode.label) },
                    )
                }
            }

            if (viewMode != FilesViewMode.BROWSE && accounts.size > 1) {
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = selectedAccountEmail == null,
                            onClick = { onSelectAccount(null) },
                            label = { Text("All Drives") },
                        )
                    }
                    items(items = accounts, key = { it.email }) { account ->
                        FilterChip(
                            selected = selectedAccountEmail == account.email,
                            onClick = { onSelectAccount(account.email) },
                            label = {
                                Text(
                                    text = account.email.substringBefore("@"),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }
            }

            if (viewMode == FilesViewMode.BROWSE && searchQuery.isBlank() && activeAccount != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (breadcrumbs.size > 1) {
                        IconButton(onClick = onNavigateUp, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Parent folder",
                            )
                        }
                    }
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(breadcrumbs.size) { index ->
                            val crumb = breadcrumbs[index]
                            val isLast = index == breadcrumbs.lastIndex
                            Text(
                                text = if (isLast) crumb.name else "${crumb.name} /",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isLast) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onNavigateBreadcrumb(index) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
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

            if (files.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.FolderOff,
                    title = when {
                        searchQuery.isNotBlank() -> "No matching files"
                        viewMode == FilesViewMode.TRASH -> "Trash is empty"
                        viewMode == FilesViewMode.BROWSE -> "This folder is empty"
                        else -> "No files found"
                    },
                    subtitle = when {
                        searchQuery.isNotBlank() -> "Try a different search query."
                        viewMode == FilesViewMode.TRASH -> "Items moved to Trash appear here and can be restored."
                        viewMode == FilesViewMode.BROWSE -> "Create a folder or upload a file with the + button."
                        else -> "Sync your Drives to index files across all accounts."
                    },
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = 88.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = files,
                        key = { "${it.accountEmail}_${it.id}" },
                    ) { file ->
                        FileListItem(
                            file = file,
                            isTrashView = viewMode == FilesViewMode.TRASH || file.isTrashed,
                            onClick = {
                                if (file.category == FileCategory.FOLDER && !file.isTrashed) {
                                    onOpenFolder(file)
                                } else {
                                    onFileClick(file)
                                }
                            },
                            onDownload = { onDownloadFile(file) },
                            onRename = { renameTarget = file },
                            onMove = { moveTarget = file },
                            onCopy = { copyTarget = file },
                            onShareLink = { onShareLink(file) },
                            onDetails = { detailsTarget = file },
                            onTrash = { onTrashFile(file) },
                            onRestore = { onRestoreFile(file) },
                            onDeletePermanently = { deleteTarget = file },
                        )
                    }
                }
            }
        }

        if (sourceTab == FilesSourceTab.DRIVE && activeAccount != null && viewMode != FilesViewMode.TRASH) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
            ) {
                FloatingActionButton(
                    onClick = { showCreateMenu = true },
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(imageVector = Icons.Rounded.Add, contentDescription = "New item")
                }
                DropdownMenu(
                    expanded = showCreateMenu,
                    onDismissRequest = { showCreateMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Create folder") },
                        leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null) },
                        onClick = {
                            showCreateMenu = false
                            showCreateFolderDialog = true
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Upload file") },
                        leadingIcon = { Icon(Icons.Rounded.UploadFile, contentDescription = null) },
                        onClick = {
                            showCreateMenu = false
                            onUploadFileClick()
                        },
                    )
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        TextInputDialog(
            title = "New folder",
            initialValue = "",
            placeholder = "Folder name",
            confirmLabel = "Create",
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name ->
                showCreateFolderDialog = false
                onCreateFolder(name)
            },
        )
    }

    renameTarget?.let { target ->
        TextInputDialog(
            title = "Rename",
            initialValue = target.name,
            placeholder = "New name",
            confirmLabel = "Rename",
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                renameTarget = null
                onRenameFile(target, newName)
            },
        )
    }

    copyTarget?.let { target ->
        TextInputDialog(
            title = "Copy file",
            initialValue = "Copy of ${target.name}",
            placeholder = "Copy name",
            confirmLabel = "Copy",
            onDismiss = { copyTarget = null },
            onConfirm = { copyName ->
                copyTarget = null
                onCopyFile(target, copyName, target.parentId)
            },
        )
    }

    moveTarget?.let { target ->
        val rootId = accounts.firstOrNull { it.email == target.accountEmail }?.rootFolderId ?: "root"
        MoveFolderDialog(
            fileName = target.name,
            rootId = rootId,
            currentParentId = target.parentId,
            folders = foldersForMove.filter { it.accountEmail == target.accountEmail && it.id != target.id },
            onDismiss = { moveTarget = null },
            onSelectFolder = { destinationId ->
                moveTarget = null
                onMoveFile(target, destinationId)
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete permanently?") },
            text = {
                Text("\"${target.name}\" will be permanently deleted from Google Drive. This cannot be undone.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteTarget = null
                        onDeletePermanently(target)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("Delete forever")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    detailsTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { detailsTarget = null },
            title = { Text("File details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = target.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Held on Google account: ${target.accountEmail}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Size: ${ByteFormat.format(target.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "Type: ${target.mimeType}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Status: ${if (target.isTrashed) "In Trash" else "Active on Drive"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { detailsTarget = null }) {
                    Text("Close")
                }
            },
        )
    }
}

@Composable
private fun FileListItem(
    file: DriveFile,
    isTrashView: Boolean,
    onClick: () -> Unit,
    onDownload: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onCopy: () -> Unit,
    onShareLink: () -> Unit,
    onDetails: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeletePermanently: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                if (!file.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = file.thumbnailUrl,
                        contentDescription = file.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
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
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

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
                        if (file.category != FileCategory.FOLDER && file.sizeBytes > 0L) {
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

            if (!isTrashView && MimeTypes.isPlayableMedia(file.mimeType)) {
                Icon(
                    imageVector = Icons.Rounded.PlayCircle,
                    contentDescription = "Play media",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More actions",
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    if (isTrashView) {
                        DropdownMenuItem(
                            text = { Text("Restore") },
                            leadingIcon = { Icon(Icons.Rounded.RestoreFromTrash, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onRestore()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete permanently") },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.DeleteForever,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDeletePermanently()
                            },
                        )
                    } else {
                        if (file.category != FileCategory.FOLDER) {
                            DropdownMenuItem(
                                text = { Text("Download") },
                                leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onDownload()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Rename") },
                            leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onRename()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Move") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onMove()
                            },
                        )
                        if (file.category != FileCategory.FOLDER) {
                            DropdownMenuItem(
                                text = { Text("Copy") },
                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onCopy()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Share link") },
                            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onShareLink()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Details & account") },
                            leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onDetails()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Move to Trash") },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onTrash()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TextInputDialog(
    title: String,
    initialValue: String,
    placeholder: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(placeholder) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text.trim()) },
                enabled = text.isNotBlank(),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun MoveFolderDialog(
    fileName: String,
    rootId: String,
    currentParentId: String?,
    folders: List<DriveFile>,
    onDismiss: () -> Unit,
    onSelectFolder: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move \"$fileName\"") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = currentParentId != rootId) {
                                onSelectFolder(rootId)
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = if (currentParentId == rootId) "My Drive (current)" else "My Drive (root)",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
                items(items = folders, key = { it.id }) { folder ->
                    val isCurrent = folder.id == currentParentId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isCurrent) {
                                onSelectFolder(folder.id)
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = if (isCurrent) "${folder.name} (current)" else folder.name,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
