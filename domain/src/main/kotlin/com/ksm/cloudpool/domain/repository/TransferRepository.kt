package com.ksm.cloudpool.domain.repository

import com.ksm.cloudpool.domain.model.TransferItem
import com.ksm.cloudpool.domain.model.TransferStatus
import kotlinx.coroutines.flow.Flow

interface TransferRepository {
    fun observeAll(): Flow<List<TransferItem>>
    suspend fun getById(id: String): TransferItem?
    suspend fun upsert(item: TransferItem)
    suspend fun updateStatus(
        id: String,
        status: TransferStatus,
        transferredBytes: Long? = null,
        errorMessage: String? = null,
    )
    suspend fun clearCompleted()
    suspend fun deleteById(id: String)
}
