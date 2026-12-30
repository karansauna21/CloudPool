package com.ksm.cloudpool.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SafeArchiveExtractorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun copyStreamVerifiedCopiesExactBytesAndMd5() {
        val payload = "CloudPool verified streaming test".toByteArray(Charsets.UTF_8)
        val output = ByteArrayOutputStream()

        val result = SafeArchiveExtractor.copyStreamVerified(
            input = ByteArrayInputStream(payload),
            output = output,
        )

        assertEquals(payload.size.toLong(), result.bytesCopied)
        assertEquals(String(payload, Charsets.UTF_8), output.toString(Charsets.UTF_8.name()))
        assertEquals(32, result.md5Hex.length)
        // Verify deterministic hash
        val second = SafeArchiveExtractor.copyStreamVerified(
            input = ByteArrayInputStream(payload),
            output = ByteArrayOutputStream(),
        )
        assertEquals(result.md5Hex, second.md5Hex)
    }

    @Test(expected = SecurityException::class)
    fun copyStreamVerifiedEnforcesMaxBytes() {
        val payload = ByteArray(1024) { 1 }
        SafeArchiveExtractor.copyStreamVerified(
            input = ByteArrayInputStream(payload),
            output = ByteArrayOutputStream(),
            maxBytes = 512,
        )
    }

    @Test
    fun resolveSafeEntryFileBlocksZipSlipAttacks() {
        val dest = tempFolder.newFolder("extract")

        assertNotNull(SafeArchiveExtractor.resolveSafeEntryFile(dest, "docs/hello.txt"))
        assertNull(SafeArchiveExtractor.resolveSafeEntryFile(dest, "../evil.txt"))
        assertNull(SafeArchiveExtractor.resolveSafeEntryFile(dest, "docs/../../evil.txt"))
        assertNull(SafeArchiveExtractor.resolveSafeEntryFile(dest, "/etc/passwd"))
        assertNull(SafeArchiveExtractor.resolveSafeEntryFile(dest, "..\\evil.txt"))
        assertNull(SafeArchiveExtractor.resolveSafeEntryFile(dest, "bad\u0000name.txt"))
    }

    @Test
    fun extractZipSafelyExtractsValidEntriesAndRejectsTraversal() {
        val zipBytes = ByteArrayOutputStream()
        ZipOutputStream(zipBytes).use { zos ->
            zos.putNextEntry(ZipEntry("folder/ok.txt"))
            zos.write("safe-content".toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("../../escaped.txt"))
            zos.write("malicious".toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("/absolute.txt"))
            zos.write("bad-abs".toByteArray())
            zos.closeEntry()
        }

        val dest = tempFolder.newFolder("out")
        val result = SafeArchiveExtractor.extractZipSafely(
            zipStream = ByteArrayInputStream(zipBytes.toByteArray()),
            destDir = dest,
        )

        assertEquals(1, result.extractedFiles)
        assertEquals(2, result.rejectedUnsafeEntries)
        assertFalse(result.limitReached)
        val okFile = File(dest, "folder/ok.txt")
        assertTrue(okFile.exists())
        assertEquals("safe-content", okFile.readText())
        assertFalse(File(dest.parentFile?.parentFile, "escaped.txt").exists())
    }

    @Test
    fun extractZipSafelyStopsAtEntryCap() {
        val zipBytes = ByteArrayOutputStream()
        ZipOutputStream(zipBytes).use { zos ->
            repeat(5) { idx ->
                zos.putNextEntry(ZipEntry("f$idx.txt"))
                zos.write("x".toByteArray())
                zos.closeEntry()
            }
        }

        val dest = tempFolder.newFolder("capped")
        val result = SafeArchiveExtractor.extractZipSafely(
            zipStream = ByteArrayInputStream(zipBytes.toByteArray()),
            destDir = dest,
            maxEntries = 3,
        )

        assertEquals(3, result.extractedFiles)
        assertTrue(result.limitReached)
    }
}
