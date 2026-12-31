package com.ksm.cloudpool.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.ksm.cloudpool.core.common.MimeTypes
import com.ksm.cloudpool.data.local.entity.DriveFileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DriveFileDao {
    @Query("SELECT * FROM drive_files WHERE isTrashed = 0 ORDER BY modifiedTimeMillis DESC")
    fun observeAll(): Flow<List<DriveFileEntity>>

    @Query(
        "SELECT * FROM drive_files " +
            "WHERE isTrashed = 0 AND mimeType != :folderMime " +
            "ORDER BY modifiedTimeMillis DESC LIMIT :limit",
    )
    fun observeRecent(
        limit: Int,
        folderMime: String = MimeTypes.GOOGLE_FOLDER,
    ): Flow<List<DriveFileEntity>>

    @Query(
        "SELECT * FROM drive_files " +
            "WHERE accountEmail = :accountEmail AND isTrashed = 0 " +
            "ORDER BY CASE WHEN mimeType = :folderMime THEN 0 ELSE 1 END, name COLLATE NOCASE ASC",
    )
    fun observeForAccount(
        accountEmail: String,
        folderMime: String = MimeTypes.GOOGLE_FOLDER,
    ): Flow<List<DriveFileEntity>>

    @Query(
        "SELECT * FROM drive_files " +
            "WHERE accountEmail = :accountEmail AND parentId = :parentId AND isTrashed = 0 " +
            "ORDER BY CASE WHEN mimeType = :folderMime THEN 0 ELSE 1 END, name COLLATE NOCASE ASC",
    )
    fun observeFolderContents(
        accountEmail: String,
        parentId: String,
        folderMime: String = MimeTypes.GOOGLE_FOLDER,
    ): Flow<List<DriveFileEntity>>

    @Query(
        "SELECT * FROM drive_files " +
            "WHERE accountEmail = :accountEmail AND mimeType = :folderMime AND isTrashed = 0 " +
            "ORDER BY name COLLATE NOCASE ASC",
    )
    fun observeFoldersForAccount(
        accountEmail: String,
        folderMime: String = MimeTypes.GOOGLE_FOLDER,
    ): Flow<List<DriveFileEntity>>

    @Query(
        "SELECT * FROM drive_files " +
            "WHERE isTrashed = 1 AND (:accountEmail IS NULL OR accountEmail = :accountEmail) " +
            "ORDER BY modifiedTimeMillis DESC",
    )
    fun observeTrashed(accountEmail: String?): Flow<List<DriveFileEntity>>

    @Query(
        "SELECT * FROM drive_files " +
            "WHERE isTrashed = 0 " +
            "AND (:accountEmail IS NULL OR accountEmail = :accountEmail) " +
            "AND name LIKE '%' || :query || '%' " +
            "ORDER BY modifiedTimeMillis DESC",
    )
    fun search(query: String, accountEmail: String?): Flow<List<DriveFileEntity>>

    @Query("SELECT * FROM drive_files WHERE accountEmail = :accountEmail AND id = :fileId LIMIT 1")
    suspend fun getById(accountEmail: String, fileId: String): DriveFileEntity?

    @Upsert
    suspend fun upsert(file: DriveFileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(files: List<DriveFileEntity>)

    @Query("DELETE FROM drive_files WHERE accountEmail = :accountEmail AND id = :fileId")
    suspend fun deleteById(accountEmail: String, fileId: String)

    @Query("DELETE FROM drive_files WHERE accountEmail = :accountEmail AND id IN (:fileIds)")
    suspend fun deleteByIds(accountEmail: String, fileIds: List<String>)

    @Query("DELETE FROM drive_files WHERE accountEmail = :accountEmail")
    suspend fun deleteForAccount(accountEmail: String)

    @Transaction
    suspend fun replaceForAccount(accountEmail: String, files: List<DriveFileEntity>) {
        deleteForAccount(accountEmail)
        if (files.isNotEmpty()) {
            insertAll(files)
        }
    }

    @Transaction
    suspend fun applyChanges(
        accountEmail: String,
        upserts: List<DriveFileEntity>,
        removedIds: List<String>,
    ) {
        if (removedIds.isNotEmpty()) {
            removedIds.chunked(500).forEach { chunk ->
                deleteByIds(accountEmail, chunk)
            }
        }
        if (upserts.isNotEmpty()) {
            insertAll(upserts)
        }
    }
}
