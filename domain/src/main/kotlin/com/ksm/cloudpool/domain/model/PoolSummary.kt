package com.ksm.cloudpool.domain.model

data class PoolSummary(
    val accountCount: Int,
    val totalBytes: Long,
    val usedBytes: Long,
    val fileCount: Int,
) {
    val freeBytes: Long
        get() = (totalBytes - usedBytes).coerceAtLeast(0L)
}
