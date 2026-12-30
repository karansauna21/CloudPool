package com.ksm.cloudpool.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.ksm.cloudpool.data.local.entity.TransferEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransferDao {
    @Query("SELECT * FROM transfer_queue ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<TransferEntity>>

    @Query("SELECT * FROM transfer_queue WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TransferEntity?

    @Upsert
    suspend fun upsert(entity: TransferEntity)

    @Query(
        "UPDATE transfer_queue " +
            "SET status = :status, " +
            "transferredBytes = COALESCE(:transferredBytes, transferredBytes), " +
            "errorMessage = :errorMessage, " +
            "updatedAt = :updatedAt " +
            "WHERE id = :id",
    )
    suspend fun updateStatus(
        id: String,
        status: String,
        transferredBytes: Long?,
        errorMessage: String?,
        updatedAt: Long,
    )

    @Query("DELETE FROM transfer_queue WHERE status IN ('COMPLETED', 'CANCELLED')")
    suspend fun clearCompleted()

    @Query("DELETE FROM transfer_queue WHERE id = :id")
    suspend fun deleteById(id: String)
}
