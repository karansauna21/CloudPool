package com.ksm.cloudpool.feature.files

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ksm.cloudpool.core.common.ByteFormat
import com.ksm.cloudpool.core.common.FileCategory
import com.ksm.cloudpool.core.common.MimeTypes
import com.ksm.cloudpool.core.common.SafeArchiveExtractor
import com.ksm.cloudpool.core.designsystem.component.EmptyState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipInputStream

enum class LocalSortOrder(val label: String) {
    NAME_ASC("Name A–Z"),
    NAME_DESC("Name Z–A"),
    SIZE_DESC("Largest first"),
    DATE_DESC("Newest first"),
}

enum class ConflictResolution {
    REPLACE,
    KEEP_BOTH,
    SKIP,
}

data class LocalBrowserItem(
    val uri: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedMillis: Long,
    val isDirectory: Boolean,
    val filePath: String? = null,
) {
    val category: FileCategory
        get() = if (isDirectory) FileCategory.FOLDER else MimeTypes.categorize(mimeType)
}

data class LocalClipboard(
    val source: LocalBrowserItem,
    val isCut: Boolean,
)

@Composable
fun LocalFilesBrowser(
    safTreeUri: Uri?,
    onPickSafFolder: () -> Unit,
    onOpenLocalFile: (LocalBrowserItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentFolderUri by remember(safTreeUri) {
        mutableStateOf(
            safTreeUri?.let { tree ->
                DocumentsContract.buildChildDocumentsUriUsingTree(
                    tree,
                    DocumentsContract.getTreeDocumentId(tree),
                ).let { tree to DocumentsContract.getTreeDocumentId(tree) }
            },
        )
    }
    var breadcrumbs by remember(safTreeUri) {
        mutableStateOf(
            if (safTreeUri != null) {
                listOf(
                    FolderBreadcrumb(
                        id = DocumentsContract.getTreeDocumentId(safTreeUri),
                        name = DocumentsContract.getTreeDocumentId(safTreeUri).substringAfterLast(':', "Folder"),
                    ),
                )
            } else {
                emptyList()
            },
        )
    }

    var rawItems by remember { mutableStateOf<List<LocalBrowserItem>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var isGrid by remember { mutableStateOf(false) }
    var sortOrder by remember { mutableStateOf(LocalSortOrder.NAME_ASC) }
    var showSortMenu by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var clipboard by remember { mutableStateOf<LocalClipboard?>(null) }
    var conflictItem by remember { mutableStateOf<LocalClipboard?>(null) }
    var refreshTick by remember { mutableStateOf(0) }

    // 1-step folder back for SAF local browser on system Back button / gesture.
    BackHandler(enabled = searchQuery.isNotBlank() || breadcrumbs.size > 1) {
        when {
            searchQuery.isNotBlank() -> searchQuery = ""
            breadcrumbs.size > 1 -> {
                val next = breadcrumbs.dropLast(1)
                breadcrumbs = next
                currentFolderUri = safTreeUri?.let { it to next.last().id }
            }
        }
    }

    LaunchedEffect(safTreeUri, currentFolderUri, refreshTick) {
        val tree = safTreeUri
        val docId = currentFolderUri?.second
        rawItems = if (tree != null && docId != null) {
            withContext(Dispatchers.IO) {
                listSafChildren(context, tree, docId)
            }
        } else {
            emptyList()
        }
    }

    val displayed = remember(rawItems, searchQuery, sortOrder) {
        val filtered = if (searchQuery.isBlank()) {
            rawItems
        } else {
            rawItems.filter { it.name.contains(searchQuery.trim(), ignoreCase = true) }
        }
        val sorted = when (sortOrder) {
            LocalSortOrder.NAME_ASC -> filtered.sortedWith(
                compareByDescending<LocalBrowserItem> { it.isDirectory }
                    .thenBy { it.name.lowercase() },
            )
            LocalSortOrder.NAME_DESC -> filtered.sortedWith(
                compareByDescending<LocalBrowserItem> { it.isDirectory }
                    .thenByDescending { it.name.lowercase() },
            )
            LocalSortOrder.SIZE_DESC -> filtered.sortedWith(
                compareByDescending<LocalBrowserItem> { it.isDirectory }
                    .thenByDescending { it.sizeBytes },
            )
            LocalSortOrder.DATE_DESC -> filtered.sortedWith(
                compareByDescending<LocalBrowserItem> { it.isDirectory }
                    .thenByDescending { it.modifiedMillis },
            )
        }
        sorted
    }

    val performPaste: (LocalClipboard, ConflictResolution) -> Unit = { clip, resolution ->
        val tree = safTreeUri
        val targetDocId = currentFolderUri?.second
        if (tree != null && targetDocId != null) {
            scope.launch {
                val msg = withContext(Dispatchers.IO) {
                    pasteSafItem(context, tree, targetDocId, clip, resolution)
                }
                statusMessage = msg
                if (clip.isCut && resolution != ConflictResolution.SKIP) {
                    clipboard = null
                }
                refreshTick++
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (safTreeUri == null) {
            EmptyState(
                icon = Icons.Rounded.FolderOpen,
                title = "Open a local folder",
                subtitle = "Select any folder using Android Storage Access Framework (SAF) to browse, copy/cut/paste, and safely extract ZIP files.",
                action = {
                    Button(onClick = onPickSafFolder) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Choose folder")
                    }
                },
            )
            return@Column
        }

        // Search + Grid/List + Sort + Pick another folder
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Search local folder") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
            )
            IconButton(onClick = { isGrid = !isGrid }) {
                Icon(
                    imageVector = if (isGrid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = "Toggle grid/list",
                )
            }
            Box {
                IconButton(onClick = { showSortMenu = true }) {
                    Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort")
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    LocalSortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = { Text(if (sortOrder == order) "✓ ${order.label}" else order.label) },
                            onClick = {
                                sortOrder = order
                                showSortMenu = false
                            },
                        )
                    }
                }
            }
        }

        // Breadcrumbs + Paste / Switch folder bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (breadcrumbs.size > 1) {
                IconButton(
                    onClick = {
                        val next = breadcrumbs.dropLast(1)
                        breadcrumbs = next
                        currentFolderUri = safTreeUri to next.last().id
                    },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Up")
                }
            }
            LazyRow(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(breadcrumbs.size) { index ->
                    val crumb = breadcrumbs[index]
                    val isLast = index == breadcrumbs.lastIndex
                    Text(
                        text = if (isLast) crumb.name else "${crumb.name} / ",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isLast) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clickable {
                                val next = breadcrumbs.subList(0, index + 1)
                                breadcrumbs = next
                                currentFolderUri = safTreeUri to crumb.id
                            }
                            .padding(vertical = 4.dp),
                    )
                }
            }
            clipboard?.let { clip ->
                FilterChip(
                    selected = true,
                    onClick = {
                        val exists = rawItems.any { it.name.equals(clip.source.name, ignoreCase = true) }
                        if (exists) {
                            conflictItem = clip
                        } else {
                            performPaste(clip, ConflictResolution.KEEP_BOTH)
                        }
                    },
                    leadingIcon = { Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Paste") },
                )
            }
            IconButton(onClick = onPickSafFolder) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = "Switch folder")
            }
        }

        statusMessage?.takeIf { it.isNotBlank() }?.let { msg ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        if (displayed.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.Folder,
                title = "Folder is empty",
                subtitle = "No items match here.",
            )
        } else if (isGrid) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(displayed, key = { it.uri }) { item ->
                    LocalGridCard(
                        item = item,
                        onClick = {
                            if (item.isDirectory) {
                                val docId = DocumentsContract.getDocumentId(Uri.parse(item.uri))
                                breadcrumbs = breadcrumbs + FolderBreadcrumb(docId, item.name)
                                currentFolderUri = safTreeUri to docId
                            } else {
                                onOpenLocalFile(item)
                            }
                        },
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(displayed, key = { it.uri }) { item ->
                    LocalListRow(
                        item = item,
                        onClick = {
                            if (item.isDirectory) {
                                val docId = DocumentsContract.getDocumentId(Uri.parse(item.uri))
                                breadcrumbs = breadcrumbs + FolderBreadcrumb(docId, item.name)
                                currentFolderUri = safTreeUri to docId
                            } else {
                                onOpenLocalFile(item)
                            }
                        },
                        onCopy = {
                            clipboard = LocalClipboard(item, isCut = false)
                            statusMessage = "Copied \"${item.name}\". Navigate and tap Paste."
                        },
                        onCut = {
                            clipboard = LocalClipboard(item, isCut = true)
                            statusMessage = "Cut \"${item.name}\". Navigate and tap Paste."
                        },
                        onExtractZip = {
                            val targetDocId = currentFolderUri?.second ?: return@LocalListRow
                            scope.launch {
                                val msg = withContext(Dispatchers.IO) {
                                    extractZipSafely(context, safTreeUri, targetDocId, item)
                                }
                                statusMessage = msg
                                refreshTick++
                            }
                        },
                        onDelete = {
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    runCatching {
                                        DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(item.uri))
                                    }.getOrDefault(false)
                                }
                                statusMessage = if (ok) "Deleted \"${item.name}\"." else "Could not delete item."
                                refreshTick++
                            }
                        },
                    )
                }
            }
        }
    }

    conflictItem?.let { clip ->
        AlertDialog(
            onDismissRequest = { conflictItem = null },
            title = { Text("File already exists") },
            text = { Text("\"${clip.source.name}\" already exists in this folder. How should CloudPool resolve the conflict?") },
            confirmButton = {
                TextButton(onClick = {
                    conflictItem = null
                    performPaste(clip, ConflictResolution.REPLACE)
                }) {
                    Text("Replace")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        conflictItem = null
                        performPaste(clip, ConflictResolution.SKIP)
                    }) {
                        Text("Skip")
                    }
                    TextButton(onClick = {
                        conflictItem = null
                        performPaste(clip, ConflictResolution.KEEP_BOTH)
                    }) {
                        Text("Keep both")
                    }
                }
            },
        )
    }
}

@Composable
private fun LocalGridCard(item: LocalBrowserItem, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (!item.isDirectory && MimeTypes.isImage(item.mimeType)) {
                AsyncImage(
                    model = item.uri,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = categoryIcon(item.category),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = item.name,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LocalListRow(
    item: LocalBrowserItem,
    onClick: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onExtractZip: () -> Unit,
    onDelete: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val isZip = !item.isDirectory &&
        (item.name.endsWith(".zip", ignoreCase = true) || item.mimeType.equals("application/zip", ignoreCase = true))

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
            Icon(
                imageVector = categoryIcon(item.category),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (item.isDirectory) "Folder" else ByteFormat.format(item.sizeBytes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                IconButton(onClick = { expanded = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More")
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    if (!item.isDirectory) {
                        DropdownMenuItem(
                            text = { Text("Copy") },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                            onClick = { expanded = false; onCopy() },
                        )
                        DropdownMenuItem(
                            text = { Text("Cut") },
                            leadingIcon = { Icon(Icons.Rounded.ContentCut, contentDescription = null) },
                            onClick = { expanded = false; onCut() },
                        )
                    }
                    if (isZip) {
                        DropdownMenuItem(
                            text = { Text("Extract ZIP safely") },
                            leadingIcon = { Icon(Icons.Rounded.Unarchive, contentDescription = null) },
                            onClick = { expanded = false; onExtractZip() },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = { expanded = false; onDelete() },
                    )
                }
            }
        }
    }
}

private fun categoryIcon(category: FileCategory) = when (category) {
    FileCategory.FOLDER -> Icons.Rounded.Folder
    FileCategory.IMAGE -> Icons.Rounded.Image
    FileCategory.VIDEO -> Icons.Rounded.VideoFile
    FileCategory.AUDIO -> Icons.Rounded.AudioFile
    FileCategory.DOCUMENT -> Icons.Rounded.Description
    FileCategory.ARCHIVE -> Icons.Rounded.Archive
    FileCategory.OTHER -> Icons.AutoMirrored.Rounded.InsertDriveFile
}

private fun listSafChildren(
    context: Context,
    treeUri: Uri,
    parentDocId: String,
): List<LocalBrowserItem> {
    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
    val projection = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
        DocumentsContract.Document.COLUMN_SIZE,
        DocumentsContract.Document.COLUMN_LAST_MODIFIED,
    )
    val results = mutableListOf<LocalBrowserItem>()
    runCatching {
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            while (cursor.moveToNext()) {
                val docId = cursor.getString(idIdx) ?: continue
                val name = cursor.getString(nameIdx) ?: "Unnamed"
                val mime = cursor.getString(mimeIdx) ?: "application/octet-stream"
                val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                val modified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                results += LocalBrowserItem(
                    uri = docUri.toString(),
                    name = name,
                    mimeType = mime,
                    sizeBytes = size,
                    modifiedMillis = modified,
                    isDirectory = mime == DocumentsContract.Document.MIME_TYPE_DIR,
                )
            }
        }
    }
    return results
}

private fun pasteSafItem(
    context: Context,
    treeUri: Uri,
    targetParentDocId: String,
    clipboard: LocalClipboard,
    resolution: ConflictResolution,
): String {
    if (resolution == ConflictResolution.SKIP) {
        return "Skipped \"${clipboard.source.name}\"."
    }
    val resolver = context.contentResolver
    val targetParentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, targetParentDocId)
    val existing = listSafChildren(context, treeUri, targetParentDocId)
        .firstOrNull { it.name.equals(clipboard.source.name, ignoreCase = true) }

    if (existing != null && resolution == ConflictResolution.REPLACE && existing.uri == clipboard.source.uri) {
        return "Source and destination are the same file."
    }

    val isReplacingExisting = existing != null && resolution == ConflictResolution.REPLACE
    val base = clipboard.source.name.substringBeforeLast('.')
    val ext = clipboard.source.name.substringAfterLast('.', "")
    val suffix = if (ext.isNotEmpty() && ext != clipboard.source.name) ".$ext" else ""
    val targetName = when {
        existing == null -> clipboard.source.name
        isReplacingExisting -> "$base.tmp_${System.currentTimeMillis()}$suffix"
        else -> "$base (copy)$suffix"
    }

    var createdUri: Uri? = null
    return runCatching {
        val destUri = DocumentsContract.createDocument(
            resolver,
            targetParentUri,
            clipboard.source.mimeType,
            targetName,
        ) ?: return "Failed to create destination file."
        createdUri = destUri

        val input = resolver.openInputStream(Uri.parse(clipboard.source.uri))
            ?: run {
                runCatching { DocumentsContract.deleteDocument(resolver, destUri) }
                return "Unable to read source file."
            }
        input.use { src ->
            val output = resolver.openOutputStream(destUri)
                ?: run {
                    runCatching { DocumentsContract.deleteDocument(resolver, destUri) }
                    return "Unable to write destination file."
                }
            output.use { dst ->
                src.copyTo(dst, bufferSize = 64 * 1024)
            }
        }

        val finalDisplayName = if (isReplacingExisting && existing != null) {
            runCatching { DocumentsContract.deleteDocument(resolver, Uri.parse(existing.uri)) }
            runCatching { DocumentsContract.renameDocument(resolver, destUri, clipboard.source.name) }
            clipboard.source.name
        } else {
            targetName
        }

        if (clipboard.isCut) {
            runCatching { DocumentsContract.deleteDocument(resolver, Uri.parse(clipboard.source.uri)) }
            "Moved \"$finalDisplayName\"."
        } else {
            "Copied \"$finalDisplayName\"."
        }
    }.getOrElse { e ->
        createdUri?.let { uri -> runCatching { DocumentsContract.deleteDocument(resolver, uri) } }
        e.localizedMessage ?: "Paste failed."
    }
}

/**
 * Extracts a ZIP archive safely into a subfolder under the current SAF directory
 * with strict Zip-Slip path traversal protection and decompression caps.
 */
private fun extractZipSafely(
    context: Context,
    treeUri: Uri,
    targetParentDocId: String,
    zipItem: LocalBrowserItem,
): String {
    val resolver = context.contentResolver
    val targetParentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, targetParentDocId)
    val folderName = zipItem.name.removeSuffix(".zip").removeSuffix(".ZIP").ifBlank { "extracted" }
    val virtualRoot = File("/safe_root")
    val virtualRootCanonical = virtualRoot.canonicalPath

    return runCatching {
        val extractRootUri = DocumentsContract.createDocument(
            resolver,
            targetParentUri,
            DocumentsContract.Document.MIME_TYPE_DIR,
            folderName,
        ) ?: return "Failed to create extraction folder."

        val input = resolver.openInputStream(Uri.parse(zipItem.uri))
            ?: return "Unable to open ZIP archive."

        var extractedCount = 0
        var totalBytes = 0L
        val maxEntries = 500
        val maxTotalBytes = 512L * 1024L * 1024L // 512 MB zip-bomb safety cap
        val folderCache = mutableMapOf<String, Uri>("" to extractRootUri)

        input.use { raw ->
            ZipInputStream(raw).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (extractedCount >= maxEntries) {
                        return "Stopped safely after $maxEntries entries."
                    }

                    // Strict Zip-Slip protection via shared SafeArchiveExtractor helper.
                    val safeFile = SafeArchiveExtractor.resolveSafeEntryFile(virtualRoot, entry.name)
                    if (safeFile == null) {
                        zis.closeEntry()
                        continue
                    }
                    val canonical = safeFile.canonicalPath

                    val relPath = canonical.removePrefix(virtualRootCanonical + File.separator)
                        .replace(File.separatorChar, '/')
                    if (entry.isDirectory) {
                        ensureSafSubfolder(resolver, extractRootUri, relPath, folderCache)
                    } else {
                        val parentPath = relPath.substringBeforeLast('/', "")
                        val fileName = relPath.substringAfterLast('/')
                        val parentUri = ensureSafSubfolder(resolver, extractRootUri, parentPath, folderCache)
                        val outUri = DocumentsContract.createDocument(
                            resolver,
                            parentUri,
                            "application/octet-stream",
                            fileName,
                        )
                        if (outUri != null) {
                            resolver.openOutputStream(outUri)?.use { out ->
                                val buf = ByteArray(16 * 1024)
                                while (true) {
                                    val read = zis.read(buf)
                                    if (read == -1) break
                                    totalBytes += read
                                    if (totalBytes > maxTotalBytes) {
                                        return "Stopped safely (exceeded 512 MB zip limit)."
                                    }
                                    out.write(buf, 0, read)
                                }
                            }
                            extractedCount++
                        }
                    }
                    zis.closeEntry()
                }
            }
        }
        "Extracted $extractedCount file(s) into \"$folderName\"."
    }.getOrElse { e ->
        e.localizedMessage ?: "ZIP extraction failed."
    }
}

private fun ensureSafSubfolder(
    resolver: android.content.ContentResolver,
    rootUri: Uri,
    relPath: String,
    cache: MutableMap<String, Uri>,
): Uri {
    if (relPath.isBlank()) return rootUri
    cache[relPath]?.let { return it }

    var currentPath = ""
    var currentUri = rootUri
    for (segment in relPath.split('/').filter { it.isNotBlank() }) {
        currentPath = if (currentPath.isEmpty()) segment else "$currentPath/$segment"
        val existing = cache[currentPath]
        if (existing != null) {
            currentUri = existing
        } else {
            val created = DocumentsContract.createDocument(
                resolver,
                currentUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                segment,
            ) ?: currentUri
            cache[currentPath] = created
            currentUri = created
        }
    }
    return currentUri
}
