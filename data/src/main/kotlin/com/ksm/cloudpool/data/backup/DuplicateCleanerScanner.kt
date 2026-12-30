package com.ksm.cloudpool.data.backup

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import com.ksm.cloudpool.core.common.DHashEntry
import com.ksm.cloudpool.core.common.DuplicateCandidate
import com.ksm.cloudpool.core.common.DuplicateDetector
import com.ksm.cloudpool.domain.model.BackupFolderRule
import com.ksm.cloudpool.domain.model.CleanerMediaItem
import com.ksm.cloudpool.domain.model.DuplicateGroupUi
import java.io.IOException
import java.security.MessageDigest

/**
 * Off-main-thread duplicate & similar photo scanner:
 * - Exact duplicates: pre-filtered by byte size, then streamed SHA-256 (64 KB chunks).
 * - Similar photos: lightweight 64-bit dHash on downscaled 9x8 thumbnails.
 */
class DuplicateCleanerScanner(
    private val context: Context,
) {
    fun scanExactDuplicates(folderRules: List<BackupFolderRule> = emptyList()): List<DuplicateGroupUi> {
        val candidates = DeviceMediaScanner(context).scanEligibleFiles(folderRules).map { c ->
            val media = CleanerMediaItem(
                uri = c.contentUri.toString(),
                displayName = c.displayName,
                mimeType = c.mimeType,
                sizeBytes = c.sizeBytes,
                modifiedTimeMillis = c.modifiedSeconds * 1000L,
                isVideo = c.mimeType.startsWith("video/"),
            )
            DuplicateCandidate(
                item = media,
                id = media.uri,
                sizeBytes = media.sizeBytes,
                modifiedTimeMillis = media.modifiedTimeMillis,
            )
        }

        return DuplicateDetector.findExactDuplicates(candidates) { item ->
            computeSha256Streaming(Uri.parse(item.uri))
        }.map { cluster ->
            DuplicateGroupUi(
                groupId = cluster.groupId,
                isSimilarMatch = false,
                keepItem = cluster.keepItem,
                extraItems = cluster.duplicateItems,
                reclaimableBytes = cluster.reclaimableBytes,
            )
        }
    }

    fun scanSimilarPhotos(
        folderRules: List<BackupFolderRule> = emptyList(),
        maxHammingDistance: Int = DuplicateDetector.DEFAULT_SIMILAR_HAMMING_THRESHOLD,
    ): List<DuplicateGroupUi> {
        val photos = DeviceMediaScanner(context).scanEligibleFiles(folderRules)
            .filter { it.mimeType.startsWith("image/") }

        val entries = mutableListOf<DHashEntry<CleanerMediaItem>>()
        for (c in photos) {
            val dHash = computePhotoDHash(c.contentUri) ?: continue
            val item = CleanerMediaItem(
                uri = c.contentUri.toString(),
                displayName = c.displayName,
                mimeType = c.mimeType,
                sizeBytes = c.sizeBytes,
                modifiedTimeMillis = c.modifiedSeconds * 1000L,
                isVideo = false,
            )
            entries += DHashEntry(
                item = item,
                id = item.uri,
                sizeBytes = item.sizeBytes,
                dHash = dHash,
            )
        }

        return DuplicateDetector.findNearDuplicates(entries, maxDistance = maxHammingDistance)
            .map { cluster ->
                DuplicateGroupUi(
                    groupId = cluster.groupId,
                    isSimilarMatch = true,
                    keepItem = cluster.keepItem,
                    extraItems = cluster.duplicateItems,
                    reclaimableBytes = cluster.reclaimableBytes,
                )
            }
    }

    private fun computeSha256Streaming(uri: Uri): String? = try {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = context.contentResolver.openInputStream(uri) ?: return null
        input.use { stream ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val read = stream.read(buf)
                if (read == -1) break
                digest.update(buf, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }

    private fun computePhotoDHash(uri: Uri): Long? {
        return try {
            // First decode bounds only to pick a memory-safe sample size.
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            while (bounds.outWidth / sample > 128 && bounds.outHeight / sample > 128) {
                sample *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null

            val scaled = Bitmap.createScaledBitmap(decoded, 9, 8, true)
            if (scaled !== decoded) decoded.recycle()

            val luma = IntArray(72)
            for (row in 0 until 8) {
                for (col in 0 until 9) {
                    val pixel = scaled.getPixel(col, row)
                    val r = Color.red(pixel)
                    val g = Color.green(pixel)
                    val b = Color.blue(pixel)
                    luma[row * 9 + col] = (r * 299 + g * 587 + b * 114) / 1000
                }
            }
            scaled.recycle()

            DuplicateDetector.computeDHashFromLuma9x8(luma)
        } catch (_: Throwable) {
            null
        }
    }
}
