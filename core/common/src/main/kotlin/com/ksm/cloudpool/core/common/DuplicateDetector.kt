package com.ksm.cloudpool.core.common

data class DuplicateCandidate<T>(
    val item: T,
    val id: String,
    val sizeBytes: Long,
    val modifiedTimeMillis: Long = 0L,
)

data class DuplicateCluster<T>(
    val groupId: String,
    val keepItem: T,
    val duplicateItems: List<T>,
    val isSimilarMatch: Boolean,
    val reclaimableBytes: Long,
)

data class DHashEntry<T>(
    val item: T,
    val id: String,
    val sizeBytes: Long,
    val dHash: Long,
)

/**
 * Pure Kotlin exact duplicate (size pre-filter + SHA-256) and near-duplicate
 * perceptual hash (64-bit dHash + Hamming distance) grouping engine.
 * Always keeps at least one original copy safe per group.
 */
object DuplicateDetector {
    const val DEFAULT_SIMILAR_HAMMING_THRESHOLD = 8

    /**
     * Groups exact duplicates by pre-filtering on [DuplicateCandidate.sizeBytes] first
     * so SHA-256 is computed ONLY when two or more files share the exact same byte size.
     */
    fun <T> findExactDuplicates(
        candidates: List<DuplicateCandidate<T>>,
        computeSha256: (T) -> String?,
    ): List<DuplicateCluster<T>> {
        val bySize = candidates
            .filter { it.sizeBytes > 0L }
            .groupBy { it.sizeBytes }
            .filterValues { it.size >= 2 }

        val clusters = mutableListOf<DuplicateCluster<T>>()
        for ((sizeBytes, sameSizeList) in bySize) {
            val byHash = LinkedHashMap<String, MutableList<DuplicateCandidate<T>>>()
            for (candidate in sameSizeList) {
                val sha = computeSha256(candidate.item) ?: continue
                byHash.getOrPut(sha) { mutableListOf() }.add(candidate)
            }
            for ((sha, matches) in byHash) {
                if (matches.size < 2) continue
                // Keep oldest/earliest item safe (or deterministic first if timestamps match).
                val ordered = matches.sortedWith(
                    compareBy<DuplicateCandidate<T>> { it.modifiedTimeMillis }
                        .thenBy { it.id },
                )
                val keep = ordered.first()
                val extras = ordered.drop(1)
                clusters += DuplicateCluster(
                    groupId = "sha_${sha}_${sizeBytes}",
                    keepItem = keep.item,
                    duplicateItems = extras.map { it.item },
                    isSimilarMatch = false,
                    reclaimableBytes = extras.sumOf { it.sizeBytes },
                )
            }
        }
        return clusters.sortedByDescending { it.reclaimableBytes }
    }

    /**
     * Computes a 64-bit difference hash (dHash) from a 9x8 row-major grayscale luminance array.
     */
    fun computeDHashFromLuma9x8(luma: IntArray): Long {
        require(luma.size == 72) { "Expected 9x8 (72) grayscale luma pixels, got ${luma.size}." }
        var hash = 0L
        var bit = 0
        for (row in 0 until 8) {
            val rowOffset = row * 9
            for (col in 0 until 8) {
                if (luma[rowOffset + col] > luma[rowOffset + col + 1]) {
                    hash = hash or (1L shl bit)
                }
                bit++
            }
        }
        return hash
    }

    fun hammingDistance(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    /**
     * Clusters near-duplicate photos whose 64-bit dHash Hamming distance is within [maxDistance].
     * Always keeps the highest-size copy safe inside each cluster.
     */
    fun <T> findNearDuplicates(
        entries: List<DHashEntry<T>>,
        maxDistance: Int = DEFAULT_SIMILAR_HAMMING_THRESHOLD,
    ): List<DuplicateCluster<T>> {
        val visited = BooleanArray(entries.size)
        val clusters = mutableListOf<DuplicateCluster<T>>()

        for (i in entries.indices) {
            if (visited[i]) continue
            val seed = entries[i]
            val group = mutableListOf(seed)
            visited[i] = true

            for (j in (i + 1) until entries.size) {
                if (visited[j]) continue
                val other = entries[j]
                if (hammingDistance(seed.dHash, other.dHash) <= maxDistance) {
                    visited[j] = true
                    group += other
                }
            }

            if (group.size >= 2) {
                // Keep largest (highest quality) copy safe; mark smaller near-duplicates for review.
                val ordered = group.sortedWith(
                    compareByDescending<DHashEntry<T>> { it.sizeBytes }
                        .thenBy { it.id },
                )
                val keep = ordered.first()
                val extras = ordered.drop(1)
                clusters += DuplicateCluster(
                    groupId = "dhash_${keep.id}",
                    keepItem = keep.item,
                    duplicateItems = extras.map { it.item },
                    isSimilarMatch = true,
                    reclaimableBytes = extras.sumOf { it.sizeBytes },
                )
            }
        }
        return clusters.sortedByDescending { it.reclaimableBytes }
    }
}
