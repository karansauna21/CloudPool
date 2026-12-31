package com.ksm.cloudpool.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.ksm.cloudpool.data.local.entity.BackupFolderRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BackupFolderRuleDao {
    @Query("SELECT * FROM backup_folder_rules ORDER BY isCustomSaf ASC, displayName COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<BackupFolderRuleEntity>>

    @Query("SELECT * FROM backup_folder_rules ORDER BY isCustomSaf ASC, displayName COLLATE NOCASE ASC")
    suspend fun getAll(): List<BackupFolderRuleEntity>

    @Upsert
    suspend fun upsert(rule: BackupFolderRuleEntity)

    @Upsert
    suspend fun upsertAll(rules: List<BackupFolderRuleEntity>)

    @Query("DELETE FROM backup_folder_rules WHERE folderKey = :folderKey")
    suspend fun deleteByKey(folderKey: String)
}
