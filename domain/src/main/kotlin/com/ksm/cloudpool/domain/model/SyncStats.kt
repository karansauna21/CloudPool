package com.ksm.cloudpool.domain.model

data class SyncStats(
    val upsertedCount: Int,
    val removedCount: Int,
    val isIncremental: Boolean,
)
