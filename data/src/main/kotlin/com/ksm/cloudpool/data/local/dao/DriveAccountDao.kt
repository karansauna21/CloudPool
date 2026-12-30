package com.ksm.cloudpool.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.ksm.cloudpool.data.local.entity.DriveAccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DriveAccountDao {
    @Query("SELECT * FROM drive_accounts ORDER BY isActive DESC, email ASC")
    fun observeAll(): Flow<List<DriveAccountEntity>>

    @Query("SELECT * FROM drive_accounts ORDER BY isActive DESC, email ASC")
    suspend fun getAll(): List<DriveAccountEntity>

    @Query("SELECT * FROM drive_accounts WHERE isActive = 1 LIMIT 1")
    suspend fun getActive(): DriveAccountEntity?

    @Query("SELECT * FROM drive_accounts WHERE email = :email LIMIT 1")
    suspend fun getByEmail(email: String): DriveAccountEntity?

    @Upsert
    suspend fun upsert(account: DriveAccountEntity)

    @Query("UPDATE drive_accounts SET isActive = CASE WHEN email = :email THEN 1 ELSE 0 END")
    suspend fun markOnlyActive(email: String)

    @Transaction
    suspend fun setActiveAccount(email: String) {
        if (getByEmail(email) != null) {
            markOnlyActive(email)
        }
    }

    @Query("UPDATE drive_accounts SET needsReauth = :needsReauth WHERE email = :email")
    suspend fun setNeedsReauth(email: String, needsReauth: Boolean)

    @Query("UPDATE drive_accounts SET lastSyncedAt = :timestamp, changesPageToken = :pageToken WHERE email = :email")
    suspend fun updateSyncState(email: String, timestamp: Long, pageToken: String?)

    @Query("UPDATE drive_accounts SET rootFolderId = :rootFolderId WHERE email = :email")
    suspend fun updateRootFolderId(email: String, rootFolderId: String)

    @Query("DELETE FROM drive_accounts WHERE email = :email")
    suspend fun deleteByEmail(email: String)

    @Transaction
    suspend fun disconnectAccount(email: String) {
        val wasActive = getByEmail(email)?.isActive == true
        deleteByEmail(email)
        if (wasActive) {
            val next = getAll().firstOrNull()
            if (next != null) {
                markOnlyActive(next.email)
            }
        }
    }
}
