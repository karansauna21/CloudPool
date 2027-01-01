package com.ksm.cloudpool.data.backup

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.ksm.cloudpool.core.common.BackupClassifier
import com.ksm.cloudpool.core.common.BackupFolder
import com.ksm.cloudpool.core.common.BackupFolderRuleFilter
import com.ksm.cloudpool.domain.model.BackupFolderRule
import com.ksm.cloudpool.domain.model.DetectedDeviceFolder
import java.io.IOException
import java.security.MessageDigest

data class LocalBackupCandidate(
    val contentUri: Uri,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val relativePath: String,
    val folderKey: String,
    val folder: BackupFolder,
    val modifiedSeconds: Long,
)

/**
 * Discovers phone files safely for 1,000+ items using lightweight MediaStore cursor
 * projections (no temporary staging copies and no file bytes loaded into memory),
 * and strictly honors user-configured [BackupFolderRule] inclusions/exclusions
 * including custom SAF folders.
 */
class DeviceMediaScanner(
    private val context: Context,
) {
    /**
     * Normalizes a relative path (or legacy absolute path) into a stable folder key.
     */
    fun normalizeFolderKey(rawPath: String): String =
        BackupFolderRuleFilter.normalizeFolderKey(rawPath)

    fun folderDisplayName(folderKey: String): String {
        val last = folderKey.substringAfterLast('/')
        return when {
            folderKey.equals("DCIM/Camera", ignoreCase = true) -> "Camera"
            last.equals("Screenshots", ignoreCase = true) -> "Screenshots"
            last.equals("Download", ignoreCase = true) -> "Downloads"
            last.isNotBlank() -> last
            else -> folderKey
        }
    }

    /**
     * Scans device MediaStore and returns eligible files filtered strictly by [folderRules]
     * and [onlySelectedFolders] (when true, only explicitly included folders are backed up).
     */
    fun scanEligibleFiles(
        folderRules: List<BackupFolderRule> = emptyList(),
        onlySelectedFolders: Boolean = false,
    ): List<LocalBackupCandidate> {
        val resolver = context.contentResolver
        val seenUris = LinkedHashMap<String, LocalBackupCandidate>()
        // MediaStore Images/Video/Audio are views over MediaStore.Files sharing the same _ID sequence.
        val seenMediaIds = HashSet<Long>()
        val ruleMap = folderRules.associateBy { it.folderKey.lowercase() }
        val inclusionMap = ruleMap.mapValues { (_, rule) -> rule.isIncluded }

        val sources = listOf(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            MediaStore.Files.getContentUri("external"),
        )

        for (collectionUri in sources) {
            scanCollection(resolver, collectionUri, inclusionMap, onlySelectedFolders, seenMediaIds, seenUris)
        }

        // Also include any enabled custom SAF folder trees.
        for (rule in folderRules) {
            if (rule.isCustomSaf && rule.isIncluded && !rule.safTreeUri.isNullOrBlank()) {
                scanSafTree(
                    resolver = resolver,
                    treeUri = Uri.parse(rule.safTreeUri),
                    folderKey = rule.folderKey,
                    output = seenUris,
                )
            }
        }

        return seenUris.values.sortedByDescending { it.modifiedSeconds }
    }

    /**
     * Groups detected MediaStore files by folder with approximate item count & total bytes,
     * merged with saved [folderRules] (including custom SAF folders).
     */
    fun detectDeviceFolders(
        folderRules: List<BackupFolderRule>,
        onlySelectedFolders: Boolean = false,
    ): List<DetectedDeviceFolder> {
        val allCandidates = scanEligibleFiles(folderRules = emptyList(), onlySelectedFolders = false)
        val ruleMap = folderRules.associateBy { it.folderKey.lowercase() }
        val grouped = LinkedHashMap<String, MutableList<LocalBackupCandidate>>()

        for (candidate in allCandidates) {
            grouped.getOrPut(candidate.folderKey) { mutableListOf() }.add(candidate)
        }

        val detected = mutableListOf<DetectedDeviceFolder>()
        for ((key, items) in grouped) {
            val rule = ruleMap[key.lowercase()]
            detected += DetectedDeviceFolder(
                folderKey = key,
                displayName = rule?.displayName ?: folderDisplayName(key),
                itemCount = items.size,
                totalBytes = items.sumOf { it.sizeBytes },
                isIncluded = rule?.isIncluded ?: !onlySelectedFolders,
                isCustomSaf = false,
            )
        }

        // Append custom SAF folders saved by user.
        for (rule in folderRules.filter { it.isCustomSaf && !it.safTreeUri.isNullOrBlank() }) {
            val safItems = LinkedHashMap<String, LocalBackupCandidate>()
            scanSafTree(
                resolver = context.contentResolver,
                treeUri = Uri.parse(rule.safTreeUri),
                folderKey = rule.folderKey,
                output = safItems,
            )
            detected += DetectedDeviceFolder(
                folderKey = rule.folderKey,
                displayName = rule.displayName,
                itemCount = safItems.size,
                totalBytes = safItems.values.sumOf { it.sizeBytes },
                isIncluded = rule.isIncluded,
                isCustomSaf = true,
                safTreeUri = rule.safTreeUri,
            )
        }

        return detected.sortedWith(
            compareByDescending<DetectedDeviceFolder> { it.isCustomSaf }
                .thenByDescending { it.itemCount },
        )
    }

    private fun scanCollection(
        resolver: ContentResolver,
        collectionUri: Uri,
        inclusionMap: Map<String, Boolean>,
        onlySelectedFolders: Boolean,
        seenMediaIds: HashSet<Long>,
        output: LinkedHashMap<String, LocalBackupCandidate>,
    ) {
        val pathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.MediaColumns.RELATIVE_PATH
        } else {
            @Suppress("DEPRECATION")
            MediaStore.MediaColumns.DATA
        }

        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            pathColumn,
        )

        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"

        runCatching {
            resolver.query(collectionUri, projection, null, null, sortOrder)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val modIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val pathIdx = cursor.getColumnIndex(pathColumn)

                if (idIdx < 0) return@use

                while (cursor.moveToNext()) {
                    if (cursor.isNull(idIdx)) continue
                    val id = cursor.getLong(idIdx)
                    if (id in seenMediaIds) continue
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                    if (size <= 0L) continue

                    val displayName = if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        cursor.getString(nameIdx).orEmpty()
                    } else {
                        continue
                    }
                    if (displayName.isBlank()) continue

                    val rawPath = if (pathIdx >= 0 && !cursor.isNull(pathIdx)) {
                        cursor.getString(pathIdx).orEmpty()
                    } else {
                        ""
                    }

                    val effectiveDirPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        rawPath
                    } else {
                        rawPath.substringBeforeLast('/', "")
                    }
                    val folderKey = normalizeFolderKey(effectiveDirPath)

                    // Strictly honor explicit include/exclude rules (whitelist or blacklist mode).
                    if (!BackupFolderRuleFilter.isFolderIncluded(effectiveDirPath, inclusionMap, onlySelectedFolders)) continue

                    val mimeType = if (mimeIdx >= 0 && !cursor.isNull(mimeIdx)) {
                        cursor.getString(mimeIdx).orEmpty()
                    } else {
                        "application/octet-stream"
                    }

                    val folder = BackupClassifier.classify(
                        mimeType = mimeType,
                        displayName = displayName,
                        relativePath = effectiveDirPath,
                    ) ?: continue

                    val contentUri = ContentUris.withAppendedId(collectionUri, id)
                    val key = contentUri.toString()
                    if (seenMediaIds.add(id) && !output.containsKey(key)) {
                        val modifiedSeconds = if (modIdx >= 0 && !cursor.isNull(modIdx)) {
                            cursor.getLong(modIdx)
                        } else {
                            0L
                        }
                        output[key] = LocalBackupCandidate(
                            contentUri = contentUri,
                            displayName = displayName,
                            mimeType = mimeType.ifBlank { "application/octet-stream" },
                            sizeBytes = size,
                            relativePath = effectiveDirPath,
                            folderKey = folderKey,
                            folder = folder,
                            modifiedSeconds = modifiedSeconds,
                        )
                    }
                }
            }
        }
    }

    private fun scanSafTree(
        resolver: ContentResolver,
        treeUri: Uri,
        folderKey: String,
        output: LinkedHashMap<String, LocalBackupCandidate>,
        parentDocId: String? = null,
        depth: Int = 0,
    ) {
        if (depth > 4) return
        val docId = parentDocId ?: runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )

        runCatching {
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    val childId = if (idIdx >= 0 && !cursor.isNull(idIdx)) cursor.getString(idIdx) else null
                    val name = if (nameIdx >= 0 && !cursor.isNull(nameIdx)) cursor.getString(nameIdx) else null
                    if (childId.isNullOrBlank() || name.isNullOrBlank()) continue
                    val mime = if (mimeIdx >= 0 && !cursor.isNull(mimeIdx)) {
                        cursor.getString(mimeIdx).orEmpty().ifBlank { "application/octet-stream" }
                    } else {
                        "application/octet-stream"
                    }
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (!BackupClassifier.shouldSkip(name, name)) {
                            scanSafTree(resolver, treeUri, folderKey, output, childId, depth + 1)
                        }
                        continue
                    }
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                    if (size <= 0L) continue
                    val folder = BackupClassifier.classify(mime, name, "") ?: continue
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                    val key = docUri.toString()
                    if (!output.containsKey(key)) {
                        val modMs = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                        output[key] = LocalBackupCandidate(
                            contentUri = docUri,
                            displayName = name,
                            mimeType = mime,
                            sizeBytes = size,
                            relativePath = name,
                            folderKey = folderKey,
                            folder = folder,
                            modifiedSeconds = modMs / 1000L,
                        )
                    }
                }
            }
        }
    }

    /**
     * Checks whether a local content URI still exists & is readable before offering
     * it in Free Up Space.
     */
    fun localUriExists(uriString: String): Boolean = runCatching {
        context.contentResolver.openAssetFileDescriptor(Uri.parse(uriString), "r")?.use { true } ?: false
    }.getOrDefault(false)

    /**
     * Streams the file directly through [MessageDigest] (64 KB chunks) with zero
     * temporary copy created on disk.
     */
    fun computeMd5Streaming(uri: Uri): String? = try {
        val digest = MessageDigest.getInstance("MD5")
        val input = context.contentResolver.openInputStream(uri) ?: return null
        input.use { stream ->
            val buffer = ByteArray(HASH_BUFFER_BYTES)
            while (true) {
                val read = stream.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }

    companion object {
        private const val HASH_BUFFER_BYTES = 64 * 1024
    }
}
