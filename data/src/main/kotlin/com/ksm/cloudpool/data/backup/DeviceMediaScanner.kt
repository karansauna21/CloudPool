package com.ksm.cloudpool.data.backup

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.ksm.cloudpool.core.common.BackupClassifier
import com.ksm.cloudpool.core.common.BackupFolder
import java.io.IOException
import java.security.MessageDigest

data class LocalBackupCandidate(
    val contentUri: Uri,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val relativePath: String,
    val folder: BackupFolder,
    val modifiedSeconds: Long,
)

/**
 * Discovers phone files safely for 1,000+ items using lightweight MediaStore cursor
 * projections (no temporary staging copies and no file bytes loaded into memory).
 */
class DeviceMediaScanner(
    private val context: Context,
) {
    fun scanEligibleFiles(): List<LocalBackupCandidate> {
        val resolver = context.contentResolver
        val seenUris = LinkedHashMap<String, LocalBackupCandidate>()

        val sources = listOf(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            MediaStore.Files.getContentUri("external"),
        )

        for (collectionUri in sources) {
            scanCollection(resolver, collectionUri, seenUris)
        }

        // Upload newest items first (photos/videos usually most important).
        return seenUris.values.sortedByDescending { it.modifiedSeconds }
    }

    private fun scanCollection(
        resolver: ContentResolver,
        collectionUri: Uri,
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
                    val id = cursor.getLong(idIdx)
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

                    val mimeType = if (mimeIdx >= 0 && !cursor.isNull(mimeIdx)) {
                        cursor.getString(mimeIdx).orEmpty()
                    } else {
                        "application/octet-stream"
                    }

                    val folder = BackupClassifier.classify(
                        mimeType = mimeType,
                        displayName = displayName,
                        relativePath = rawPath,
                    ) ?: continue

                    val contentUri = ContentUris.withAppendedId(collectionUri, id)
                    val key = contentUri.toString()
                    if (!output.containsKey(key)) {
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
                            relativePath = rawPath,
                            folder = folder,
                            modifiedSeconds = modifiedSeconds,
                        )
                    }
                }
            }
        }
    }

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
