package com.ksm.cloudpool.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class DuplicateDetectorTest {

    @Test
    fun exactDuplicatesPreFilterBySizeAndKeepOneOriginal() {
        val items = listOf(
            DuplicateCandidate("a", "1", sizeBytes = 100L, modifiedTimeMillis = 10L),
            DuplicateCandidate("b", "2", sizeBytes = 100L, modifiedTimeMillis = 20L),
            DuplicateCandidate("c", "3", sizeBytes = 100L, modifiedTimeMillis = 30L),
            DuplicateCandidate("unique", "4", sizeBytes = 999L, modifiedTimeMillis = 5L),
        )
        val hashed = mutableListOf<String>()
        val groups = DuplicateDetector.findExactDuplicates(items) { item ->
            hashed += item
            when (item) {
                "a", "b" -> "same-sha"
                "c" -> "diff-sha"
                else -> "unique-sha"
            }
        }

        // Size pre-filter must skip hashing unique 999-byte file!
        assertTrue("unique" !in hashed)
        assertEquals(1, groups.size)
        assertEquals("a", groups.first().keepItem)
        assertEquals(listOf("b"), groups.first().duplicateItems)
        assertEquals(100L, groups.first().reclaimableBytes)
    }

    @Test
    fun nearDuplicatesClusterByDHashAndKeepLargest() {
        val base = IntArray(72) { idx -> (idx % 9) * 20 }
        val h1 = DuplicateDetector.computeDHashFromLuma9x8(base)
        // Flip 2 bits -> distance 2 (within default threshold 8)
        val h2 = h1 xor 0b101L
        // Flip 20 bits -> distance 20 (NOT similar)
        val h3 = h1 xor 0xFFFFFL

        assertEquals(2, DuplicateDetector.hammingDistance(h1, h2))

        val groups = DuplicateDetector.findNearDuplicates(
            listOf(
                DHashEntry("small", "1", sizeBytes = 500L, dHash = h1),
                DHashEntry("large", "2", sizeBytes = 2000L, dHash = h2),
                DHashEntry("different", "3", sizeBytes = 1000L, dHash = h3),
            ),
            maxDistance = 8,
        )

        assertEquals(1, groups.size)
        assertEquals("large", groups.first().keepItem)
        assertEquals(listOf("small"), groups.first().duplicateItems)
        assertTrue(groups.first().isSimilarMatch)
    }

    @Test
    fun realSha256GroupingKeepsOldestOriginalAndMarksExtras() {
        val payloads = mapOf(
            "copy1" to "identical-photo-bytes".toByteArray(),
            "copy2" to "identical-photo-bytes".toByteArray(),
            "copy3" to "identical-photo-bytes".toByteArray(),
            "other" to "completely-different!".toByteArray(),
        )
        val items = listOf(
            DuplicateCandidate("copy2", "2", sizeBytes = 21L, modifiedTimeMillis = 200L),
            DuplicateCandidate("copy1", "1", sizeBytes = 21L, modifiedTimeMillis = 100L),
            DuplicateCandidate("copy3", "3", sizeBytes = 21L, modifiedTimeMillis = 300L),
            DuplicateCandidate("other", "4", sizeBytes = 21L, modifiedTimeMillis = 50L),
        )

        val groups = DuplicateDetector.findExactDuplicates(items) { item ->
            MessageDigest.getInstance("SHA-256")
                .digest(payloads.getValue(item))
                .joinToString("") { "%02x".format(it) }
        }

        assertEquals(1, groups.size)
        val group = groups.first()
        assertEquals("copy1", group.keepItem)
        assertEquals(listOf("copy2", "copy3"), group.duplicateItems)
        assertEquals(42L, group.reclaimableBytes)
        // Guarantees at least one original stays untouched.
        assertTrue(group.keepItem !in group.duplicateItems)
    }
}
