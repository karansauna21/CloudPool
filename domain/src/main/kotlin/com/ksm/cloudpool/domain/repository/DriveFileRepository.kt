package com.ksm.cloudpool.domain.repository

import com.ksm.cloudpool.core.common.AppResult
import com.ksm.cloudpool.domain.model.DriveFile
import com.ksm.cloudpool.domain.model.SyncStats
import kotlinx.coroutines.flow.Flow
import java.io.InputStream
import java.io.OutputStream

interface DriveFileRepository {
    fun observeAllFiles(): Flow<List<DriveFile>>
    fun observeRecentFiles(limit: Int = 20): Flow<List<DriveFile>>
    fun observeFilesForAccount(accountEmail: String): Flow<List<DriveFile>>
    fun observeFolderContents(accountEmail: String, parentId: String): Flow<List<DriveFile>>
    fun observeFoldersForAccount(accountEmail: String): Flow<List<DriveFile>>
    fun observeTrashedFiles(accountEmail: String? = null): Flow<List<DriveFile>>
    fun searchFiles(query: String, accountEmail: String? = null): Flow<List<DriveFile>>
    suspend fun getFileById(accountEmail: String, fileId: String): DriveFile?

    /**
     * Syncs file index incrementally using the Google Drive Changes API when a
     * saved pageToken exists, falling back to a full sync on first run or token expiry.
     */
    suspend fun syncAccountFiles(
        accountEmail: String,
        accessToken: String,
        forceFullSync: Boolean = false,
    ): AppResult<SyncStats>

    suspend fun createFolder(
        accountEmail: String,
        accessToken: String,
        name: String,
        parentId: String?,
    ): AppResult<DriveFile>

    suspend fun uploadFile(
        accountEmail: String,
        accessToken: String,
        name: String,
        mimeType: String,
        parentId: String?,
        sizeBytes: Long,
        openInputStream: () -> InputStream?,
    ): AppResult<DriveFile>

    suspend fun downloadFile(
        accessToken: String,
        file: DriveFile,
        openOutputStream: () -> OutputStream?,
    ): AppResult<Long>

    suspend fun renameFile(
        accountEmail: String,
        accessToken: String,
        fileId: String,
        newName: String,
    ): AppResult<DriveFile>

    suspend fun moveFile(
        accountEmail: String,
        accessToken: String,
        fileId: String,
        oldParentId: String?,
        newParentId: String,
    ): AppResult<DriveFile>

    suspend fun copyFile(
        accountEmail: String,
        accessToken: String,
        fileId: String,
        newName: String?,
        targetParentId: String?,
    ): AppResult<DriveFile>

    suspend fun trashFile(
        accountEmail: String,
        accessToken: String,
        fileId: String,
    ): AppResult<DriveFile>

    suspend fun restoreFile(
        accountEmail: String,
        accessToken: String,
        fileId: String,
    ): AppResult<DriveFile>

    suspend fun deleteFilePermanently(
        accountEmail: String,
        accessToken: String,
        fileId: String,
    ): AppResult<Unit>

    suspend fun fetchShareLink(
        accountEmail: String,
        accessToken: String,
        fileId: String,
    ): AppResult<String>

    suspend fun deleteCachedFilesForAccount(accountEmail: String)
}
