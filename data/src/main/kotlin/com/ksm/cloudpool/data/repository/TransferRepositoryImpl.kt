package com.ksm.cloudpool.data.repository

import com.ksm.cloudpool.data.local.dao.TransferDao
import com.ksm.cloudpool.data.local.entity.TransferEntity
import com.ksm.cloudpool.domain.model.TransferItem
import com.ksm.cloudpool.domain.model.TransferStatus
import com.ksm.cloudpool.domain.repository.TransferRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TransferRepositoryImpl(
    private val transferDao: TransferDao,
) : TransferRepository {
    override fun observeAll(): Flow<List<TransferItem>> =
        transferDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun getById(id: String): TransferItem? =
        transferDao.getById(id)?.toDomain()

    override suspend fun upsert(item: TransferItem) {
        transferDao.upsert(TransferEntity.fromDomain(item))
    }

    override suspend fun updateStatus(
        id: String,
        status: TransferStatus,
        transferredBytes: Long?,
        errorMessage: String?,
    ) {
        transferDao.updateStatus(
            id = id,
            status = status.name,
            transferredBytes = transferredBytes,
            errorMessage = errorMessage,
            updatedAt = System.currentTimeMillis(),
        )
    }

    override suspend fun clearCompleted() {
        transferDao.clearCompleted()
    }

    override suspend fun deleteById(id: String) {
        transferDao.deleteById(id)
    }
}
