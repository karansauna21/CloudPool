package com.ksm.cloudpool.core.common

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

data class VerifiedCopyResult(
    val bytesCopied: Long,
    val md5Hex: String,
)

data class ArchiveExtractResult(
    val extractedFiles: Int,
    val totalBytes: Long,
    val rejectedUnsafeEntries: Int,
    val limitReached: Boolean,
)

/**
 * Pure Kotlin helpers for verified streaming copy and Zip-Slip-safe ZIP extraction.
 */
object SafeArchiveExtractor {
    const val DEFAULT_BUFFER_SIZE = 64 * 1024
    const val DEFAULT_MAX_ENTRIES = 500
    const val DEFAULT_MAX_TOTAL_BYTES = 512L * 1024L * 1024L // 512 MB

    /**
     * Streams [input] to [output] while computing an MD5 digest with zero temp files.
     * Optionally enforces [maxBytes] to guard against unbounded streams.
     */
    fun copyStreamVerified(
        input: InputStream,
        output: OutputStream,
        maxBytes: Long = Long.MAX_VALUE,
        bufferSize: Int = DEFAULT_BUFFER_SIZE,
    ): VerifiedCopyResult {
        val digest = MessageDigest.getInstance("MD5")
        val buffer = ByteArray(bufferSize)
        var total = 0L

        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw SecurityException("Stream exceeded maximum allowed size ($maxBytes bytes).")
            }
            output.write(buffer, 0, read)
            digest.update(buffer, 0, read)
        }

        val md5 = digest.digest().joinToString("") { byte -> "%02x".format(byte) }
        return VerifiedCopyResult(bytesCopied = total, md5Hex = md5)
    }

    /**
     * Resolves [entryName] safely inside [destDir].
     * Returns null if [entryName] attempts Zip-Slip traversal (e.g., `../`, absolute paths,
     * backslashes escaping root, or null bytes).
     */
    fun resolveSafeEntryFile(destDir: File, entryName: String): File? {
        if (entryName.isBlank() || entryName.contains('\u0000')) return null
        val sanitized = entryName.replace('\\', '/')
        if (sanitized.startsWith('/')) return null

        val destCanonical = destDir.canonicalPath
        val target = File(destDir, sanitized)
        val targetCanonical = target.canonicalPath

        return if (targetCanonical == destCanonical ||
            targetCanonical.startsWith(destCanonical + File.separator)
        ) {
            target
        } else {
            null
        }
    }

    /**
     * Safely extracts a ZIP stream into [destDir] with Zip-Slip protection, entry cap,
     * and uncompressed byte cap.
     */
    fun extractZipSafely(
        zipStream: InputStream,
        destDir: File,
        maxEntries: Int = DEFAULT_MAX_ENTRIES,
        maxTotalBytes: Long = DEFAULT_MAX_TOTAL_BYTES,
    ): ArchiveExtractResult {
        destDir.mkdirs()
        var extractedFiles = 0
        var totalBytes = 0L
        var rejectedUnsafe = 0
        var limitReached = false

        ZipInputStream(zipStream).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val target = resolveSafeEntryFile(destDir, entry.name)
                if (target == null) {
                    rejectedUnsafe++
                    zis.closeEntry()
                    continue
                }

                if (entry.isDirectory) {
                    target.mkdirs()
                    zis.closeEntry()
                    continue
                }

                if (extractedFiles >= maxEntries) {
                    limitReached = true
                    zis.closeEntry()
                    break
                }

                target.parentFile?.mkdirs()
                val remaining = (maxTotalBytes - totalBytes).coerceAtLeast(0L)
                val out = target.outputStream()
                try {
                    out.use { stream ->
                        val copied = copyStreamVerified(
                            input = zis,
                            output = stream,
                            maxBytes = remaining,
                        )
                        totalBytes += copied.bytesCopied
                    }
                    extractedFiles++
                } catch (_: SecurityException) {
                    target.delete()
                    limitReached = true
                    zis.closeEntry()
                    break
                }
                zis.closeEntry()
            }
        }

        return ArchiveExtractResult(
            extractedFiles = extractedFiles,
            totalBytes = totalBytes,
            rejectedUnsafeEntries = rejectedUnsafe,
            limitReached = limitReached,
        )
    }
}
