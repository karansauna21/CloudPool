package com.ksm.cloudpool.data.repository

import com.ksm.cloudpool.core.common.AppResult
import com.ksm.cloudpool.data.local.dao.DriveAccountDao
import com.ksm.cloudpool.data.local.dao.DriveFileDao
import com.ksm.cloudpool.data.local.entity.DriveFileEntity
import com.ksm.cloudpool.data.remote.DriveApiClient
import com.ksm.cloudpool.data.remote.DriveFileDto
import com.ksm.cloudpool.domain.model.DriveFile
import com.ksm.cloudpool.domain.model.SyncStats
import com.ksm.cloudpool.domain.repository.DriveFileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant

class DriveFileRepositoryImpl(
    private val fileDao: DriveFileDao,
    private val accountDao: DriveAccountDao,
    private val driveApiClient: DriveApiClient,
) : DriveFileRepository {

    override fun observeAllFiles(): Flow<List<DriveFile>> =
        fileDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override fun observeRecentFiles(limit: Int): Flow<List<DriveFile>> =
        fileDao.observeRecent(limit).map { entities -> entities.map { it.toDomain() } }

    override fun observeFilesForAccount(accountEmail: String): Flow<List<DriveFile>> =
        fileDao.observeForAccount(accountEmail).map { entities -> entities.map { it.toDomain() } }

    override fun observeFolderContents(
        accountEmail: String,
        parentId: String,
    ): Flow<List<DriveFile>> =
        fileDao.observeFolderContents(accountEmail, parentId)
            .map { entities -> entities.map { it.toDomain() } }

    override fun observeFoldersForAccount(accountEmail: String): Flow<List<DriveFile>> =
        fileDao.observeFoldersForAccount(accountEmail)
            .map { entities -> entities.map { it.toDomain() } }

    override fun observeTrashedFiles(accountEmail: String?): Flow<List<DriveFile>> =
        fileDao.observeTrashed(accountEmail)
            .map { entities -> entities.map { it.toDomain() } }

    override fun searchFiles(query: String, accountEmail: String?): Flow<List<DriveFile>> =
        fileDao.search(query, accountEmail).map { entities -> entities.map { it.toDomain() } }

    override suspend fun getFileById(accountEmail: String, fileId: String): DriveFile? =
        fileDao.getById(accountEmail, fileId)?.toDomain()

    override suspend fun syncAccountFiles(
        accountEmail: String,
        accessToken: String,
        forceFullSync: Boolean,
    ): AppResult<SyncStats> {
        val account = accountDao.getByEmail(accountEmail)
        if (account != null && account.rootFolderId.isNullOrBlank()) {
            val rootResult = driveApiClient.fetchRootFolderId(accessToken)
            if (rootResult is AppResult.Success) {
                accountDao.updateRootFolderId(accountEmail, rootResult.data)
            }
        }

        val savedToken = if (forceFullSync) null else account?.changesPageToken
        if (!savedToken.isNullOrBlank()) {
            when (val inc = performIncrementalSync(accountEmail, accessToken, savedToken)) {
                is AppResult.Success -> return inc
                is AppResult.Error -> {
                    // Expired/invalid pageToken -> fall back to full sync automatically.
                    if (inc.httpCode != 404 && inc.httpCode != 410) {
                        return inc
                    }
                }
            }
        }

        return performFullSync(accountEmail, accessToken)
    }

    private suspend fun performFullSync(
        accountEmail: String,
        accessToken: String,
    ): AppResult<SyncStats> {
        // Capture startPageToken before listing so no concurrent change is missed.
        val startToken = when (val res = driveApiClient.fetchStartPageToken(accessToken)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }

        val collected = mutableListOf<DriveFileEntity>()
        var nextPageToken: String? = null
        var pages = 0

        do {
            when (val page = driveApiClient.listFiles(accessToken, pageToken = nextPageToken)) {
                is AppResult.Success -> {
                    collected += page.data.files.map { dto -> dto.toEntity(accountEmail) }
                    nextPageToken = page.data.nextPageToken
                    pages++
                }

                is AppResult.Error -> return page
            }
        } while (!nextPageToken.isNullOrBlank() && pages < MAX_SYNC_PAGES)

        fileDao.replaceForAccount(accountEmail, collected)
        accountDao.updateSyncState(accountEmail, System.currentTimeMillis(), startToken)
        return AppResult.Success(
            SyncStats(
                upsertedCount = collected.size,
                removedCount = 0,
                isIncremental = false,
            ),
        )
    }

    private suspend fun performIncrementalSync(
        accountEmail: String,
        accessToken: String,
        initialPageToken: String,
    ): AppResult<SyncStats> {
        val upserts = mutableListOf<DriveFileEntity>()
        val removedIds = mutableListOf<String>()
        var pageToken: String? = initialPageToken
        var newStartPageToken: String? = null
        var pages = 0

        while (!pageToken.isNullOrBlank() && pages < MAX_SYNC_PAGES) {
            when (val page = driveApiClient.listChanges(accessToken, pageToken)) {
                is AppResult.Success -> {
                    for (change in page.data.changes) {
                        val fileId = change.fileId ?: change.file?.id ?: continue
                        if (change.removed || change.file == null) {
                            removedIds += fileId
                        } else {
                            upserts += change.file.toEntity(accountEmail)
                        }
                    }
                    pageToken = page.data.nextPageToken
                    if (!page.data.newStartPageToken.isNullOrBlank()) {
                        newStartPageToken = page.data.newStartPageToken
                    }
                    pages++
                }

                is AppResult.Error -> return page
            }
        }

        fileDao.applyChanges(accountEmail, upserts, removedIds)
        accountDao.updateSyncState(
            email = accountEmail,
            timestamp = System.currentTimeMillis(),
            pageToken = newStartPageToken ?: initialPageToken,
        )
        return AppResult.Success(
            SyncStats(
                upsertedCount = upserts.size,
                removedCount = removedIds.size,
                isIncremental = true,
            ),
        )
    }

    override suspend fun createFolder(
        accountEmail: String,
        accessToken: String,
        name: String,
        parentId: String?,
    ): AppResult<DriveFile> =
        driveApiClient.createFolder(accessToken, name, parentId).toCachedDomain(accountEmail)

    override suspend fun uploadFile(
        accountEmail: String,
        accessToken: String,
        name: String,
        mimeType: String,
        parentId: String?,
        sizeBytes: Long,
        openInputStream: () -> InputStream?,
    ): AppResult<DriveFile> =
        driveApiClient.uploadFile(accessToken, name, mimeType, parentId, openInputStream)
            .toCachedDomain(accountEmail)

    override suspend fun downloadFile(
        accessToken: String,
        file: DriveFile,
        openOutputStream: () -> OutputStream?,
    ): AppResult<Long> =
        driveApiClient.downloadFile(accessToken, file.id, file.mimeType, openOutputStream)

    override suspend fun renameFile(
        accountEmail: String,
        accessToken: String,
        fileId: String,
        newName: String,
    ): AppResult<DriveFile> =
        driveApiClient.updateFileMetadata(accessToken, fileId, newName = newName.trim())
            .toCachedDomain(accountEmail)

    override suspend fun moveFile(
        accountEmail: String,
        accessToken: String,
        fileId: String,
        oldParentId: String?,
        newParentId: String,
    ): AppResult<DriveFile> =
        driveApiClient.updateFileMetadata(
            accessToken = accessToken,
            fileId = fileId,
            addParents = newParentId,
            removeParents = oldParentId?.takeIf { it != newParentId },
        ).toCachedDomain(accountEmail)

    override suspend fun copyFile(
        accountEmail: String,
        accessToken: String,
        fileId: String,
        newName: String?,
        targetParentId: String?,
    ): AppResult<DriveFile> =
        driveApiClient.copyFile(accessToken, fileId, newName, targetParentId)
            .toCachedDomain(accountEmail)

    override suspend fun trashFile(
        accountEmail: String,
        accessToken: String,
        fileId: String,
    ): AppResult<DriveFile> =
        driveApiClient.updateFileMetadata(accessToken, fileId, trashed = true)
            .toCachedDomain(accountEmail)

    override suspend fun restoreFile(
        accountEmail: String,
        accessToken: String,
        fileId: String,
    ): AppResult<DriveFile> =
        driveApiClient.updateFileMetadata(accessToken, fileId, trashed = false)
            .toCachedDomain(accountEmail)

    override suspend fun deleteFilePermanently(
        accountEmail: String,
        accessToken: String,
        fileId: String,
    ): AppResult<Unit> = when (val res = driveApiClient.deleteFilePermanently(accessToken, fileId)) {
        is AppResult.Success -> {
            fileDao.deleteById(accountEmail, fileId)
            AppResult.Success(Unit)
        }

        is AppResult.Error -> res
    }

    override suspend fun fetchShareLink(
        accountEmail: String,
        accessToken: String,
        fileId: String,
    ): AppResult<String> {
        val existing = fileDao.getById(accountEmail, fileId)
        if (!existing?.webViewLink.isNullOrBlank()) {
            return AppResult.Success(existing!!.webViewLink!!)
        }
        return when (val res = driveApiClient.getFileMetadata(accessToken, fileId)) {
            is AppResult.Success -> {
                val entity = res.data.toEntity(accountEmail)
                fileDao.upsert(entity)
                val link = entity.webViewLink
                if (!link.isNullOrBlank()) {
                    AppResult.Success(link)
                } else {
                    AppResult.Error("No share link available for this item.")
                }
            }

            is AppResult.Error -> res
        }
    }

    override suspend fun deleteCachedFilesForAccount(accountEmail: String) {
        fileDao.deleteForAccount(accountEmail)
    }

    private suspend fun AppResult<DriveFileDto>.toCachedDomain(
        accountEmail: String,
    ): AppResult<DriveFile> = when (this) {
        is AppResult.Success -> {
            val entity = data.toEntity(accountEmail)
            fileDao.upsert(entity)
            AppResult.Success(entity.toDomain())
        }

        is AppResult.Error -> this
    }

    private fun DriveFileDto.toEntity(accountEmail: String): DriveFileEntity = DriveFileEntity(
        id = id,
        accountEmail = accountEmail,
        name = name,
        mimeType = mimeType,
        sizeBytes = size?.toLongOrNull() ?: 0L,
        modifiedTimeMillis = modifiedTime?.let(::parseIsoMillis) ?: 0L,
        thumbnailUrl = thumbnailLink,
        parentId = parents.firstOrNull(),
        webViewLink = webViewLink,
        isTrashed = trashed,
    )

    private fun parseIsoMillis(raw: String): Long =
        runCatching { Instant.parse(raw).toEpochMilli() }.getOrDefault(0L)

    companion object {
        // Caps initial sync to 1,500 items per account; Changes API keeps it fresh incrementally.
        private const val MAX_SYNC_PAGES = 15
    }
}
