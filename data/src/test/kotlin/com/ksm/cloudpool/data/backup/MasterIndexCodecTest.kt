package com.ksm.cloudpool.data.backup

import com.ksm.cloudpool.domain.model.MasterIndexCatalog
import com.ksm.cloudpool.domain.model.MasterIndexEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MasterIndexCodecTest {

    private val codec = MasterIndexCodec()

    @Test
    fun jsonRoundTripPreservesEntriesAndFiltersInvalidOnes() {
        val original = MasterIndexCatalog(
            version = 1,
            updatedAt = 1_750_000_000_000L,
            entries = listOf(
                MasterIndexEntry(
                    md5 = "abc123",
                    size = 4_096L,
                    name = "IMG_001.jpg",
                    folder = "Images",
                    email = "drive1@gmail.com",
                    fileId = "file-1",
                    ts = 1_700_000_000_000L,
                    mime = "image/jpeg",
                    uri = "content://media/1",
                ),
                MasterIndexEntry(
                    md5 = "", // invalid — must be filtered out on decode
                    size = 100L,
                    name = "bad.jpg",
                    folder = "Images",
                    email = "drive1@gmail.com",
                    fileId = "file-bad",
                    ts = 1L,
                ),
            ),
        )

        val encoded = codec.encode(original)
        assertTrue(encoded.contains("IMG_001.jpg"))

        val decoded = codec.decode(encoded)
        assertEquals(1, decoded.version)
        assertEquals(1_750_000_000_000L, decoded.updatedAt)
        assertEquals(1, decoded.entries.size)
        assertEquals(original.entries.first(), decoded.entries.first())
    }

    @Test
    fun decodeIgnoresUnknownFutureFields() {
        val futureJson = """
            {
              "version": 2,
              "updatedAt": 12345,
              "futureFlag": true,
              "entries": [
                {
                  "md5": "deadbeef",
                  "size": 512,
                  "name": "doc.pdf",
                  "folder": "PDFs",
                  "email": "drive2@gmail.com",
                  "fileId": "f2",
                  "ts": 999,
                  "extraField": "ignored"
                }
              ]
            }
        """.trimIndent()

        val decoded = codec.decode(futureJson)
        assertEquals(2, decoded.version)
        assertEquals(1, decoded.entries.size)
        assertEquals("doc.pdf", decoded.entries.first().name)
    }

    @Test
    fun mergeResolvesConflictsWithoutDroppingEntriesOrLocalUri() {
        val local = listOf(
            MasterIndexEntry(
                md5 = "AAA",
                size = 100L,
                name = "shared.jpg",
                folder = "Images",
                email = "drive1@gmail.com",
                fileId = "old-id",
                ts = 100L,
                uri = "content://local/shared",
            ),
            MasterIndexEntry(
                md5 = "bbb",
                size = 200L,
                name = "local-only.mp4",
                folder = "Videos",
                email = "drive1@gmail.com",
                fileId = "local-id",
                ts = 150L,
                uri = "content://local/only",
            ),
        )
        val remote = listOf(
            MasterIndexEntry(
                md5 = "aaa", // same content key (case-insensitive) with newer timestamp
                size = 100L,
                name = "shared.jpg",
                folder = "",
                email = "drive2@gmail.com",
                fileId = "newer-remote-id",
                ts = 500L,
                uri = "", // restored from another phone
            ),
            MasterIndexEntry(
                md5 = "ccc",
                size = 300L,
                name = "remote-only.pdf",
                folder = "PDFs",
                email = "drive3@gmail.com",
                fileId = "remote-id",
                ts = 400L,
                uri = "",
            ),
        )

        val merged = codec.merge(local, remote)
        assertEquals(3, merged.size)
        val byKey = merged.associateBy { it.md5.lowercase() to it.size }

        val shared = byKey.getValue("aaa" to 100L)
        assertEquals("newer-remote-id", shared.fileId)
        assertEquals("drive2@gmail.com", shared.email)
        assertEquals("content://local/shared", shared.uri)
        assertEquals("Images", shared.folder)

        assertTrue(byKey.containsKey("bbb" to 200L))
        assertTrue(byKey.containsKey("ccc" to 300L))
    }
}
