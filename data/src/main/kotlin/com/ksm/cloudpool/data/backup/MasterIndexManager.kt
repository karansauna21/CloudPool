package com.ksm.cloudpool.data.backup

import com.ksm.cloudpool.core.common.AppResult
import com.ksm.cloudpool.core.common.BackupClassifier
import com.ksm.cloudpool.core.common.MasterIndexCrypto
import com.ksm.cloudpool.data.local.dao.BackupReceiptDao
import com.ksm.cloudpool.data.local.entity.BackupReceiptEntity
import com.ksm.cloudpool.data.remote.DriveApiClient
import com.ksm.cloudpool.domain.model.DriveAccount
import com.ksm.cloudpool.domain.model.MasterIndexCatalog
import com.ksm.cloudpool.domain.model.MasterIndexEntry
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/**
 * Syncs the compact global backup receipt catalog to `CloudPool Backup/.index/master_index.json`
 * (optionally encrypted with AES-256-GCM using a user passphrase) so a fresh install or new
 * phone immediately remembers every file already verified across Drive 1, Drive 2, and Drive 3.
 */
class MasterIndexManager(
    private val receiptDao: BackupReceiptDao,
    private val driveApiClient: DriveApiClient,
    private val codec: MasterIndexCodec = MasterIndexCodec(),
) {
    suspend fun exportAndUploadIndex(
        account: DriveAccount,
        accessToken: String,
        passphrase: String? = null,
        skipIfRemoteEncrypted: Boolean = false,
    ): AppResult<Int> {
        val receipts = receiptDao.getAllVerified()
        val catalog = MasterIndexCatalog(
            version = 1,
            updatedAt = System.currentTimeMillis(),
            entries = receipts.map { r ->
                MasterIndexEntry(
                    md5 = r.md5Hash,
                    size = r.sizeBytes,
                    name = r.displayName,
                    folder = r.folderName,
                    email = r.driveAccountEmail,
                    fileId = r.driveFileId,
                    ts = r.backedUpAt,
                    mime = r.mimeType,
                    uri = r.localUri,
                )
            },
        )
        val rawJson = codec.encode(catalog)
        val payload = if (!passphrase.isNullOrBlank()) {
            MasterIndexCrypto.encrypt(rawJson, passphrase)
        } else {
            rawJson
        }
        val bytes = payload.toByteArray(Charsets.UTF_8)

        val indexFolderId = when (val folder = ensureIndexFolder(account, accessToken)) {
            is AppResult.Success -> folder.data
            is AppResult.Error -> return folder
        }

        val existingId = when (
            val existing = driveApiClient.findFileByNameInFolder(
                accessToken = accessToken,
                name = INDEX_FILE_NAME,
                parentId = indexFolderId,
            )
        ) {
            is AppResult.Success -> existing.data?.id
            // Abort on transient lookup error instead of creating duplicate master_index.json files.
            is AppResult.Error -> return existing
        }

        // Never silently overwrite an encrypted remote Master Index with plaintext JSON.
        if (skipIfRemoteEncrypted && passphrase.isNullOrBlank() && !existingId.isNullOrBlank()) {
            val out = ByteArrayOutputStream()
            val dl = driveApiClient.downloadFile(
                accessToken = accessToken,
                fileId = existingId,
                mimeType = INDEX_MIME_TYPE,
                openOutputStream = { out },
            )
            if (dl is AppResult.Error) return dl
            val remotePayload = String(out.toByteArray(), Charsets.UTF_8)
            if (MasterIndexCrypto.isEncrypted(remotePayload)) {
                return AppResult.Success(0)
            }
        }

        val result = if (!existingId.isNullOrBlank()) {
            driveApiClient.updateFileBytes(
                accessToken = accessToken,
                fileId = existingId,
                mimeType = INDEX_MIME_TYPE,
                bytes = bytes,
            )
        } else {
            driveApiClient.uploadFile(
                accessToken = accessToken,
                name = INDEX_FILE_NAME,
                mimeType = INDEX_MIME_TYPE,
                parentId = indexFolderId,
                openInputStream = { ByteArrayInputStream(bytes) },
            )
        }

        return when (result) {
            is AppResult.Success -> AppResult.Success(receipts.size)
            is AppResult.Error -> result
        }
    }

    suspend fun findAndRestoreIndex(
        accounts: List<DriveAccount>,
        getAccessToken: suspend (String) -> String?,
        passphrase: String? = null,
    ): AppResult<Int> {
        var foundAnyFile = false
        var lastError: AppResult.Error? = null

        for (account in accounts) {
            val token = getAccessToken(account.email) ?: continue
            val rootBackup = driveApiClient.findFolderByName(
                accessToken = token,
                name = BackupClassifier.ROOT_BACKUP_FOLDER,
                parentId = account.rootFolderId,
            )
            if (rootBackup is AppResult.Error) {
                lastError = rootBackup
                continue
            }
            val rootBackupId = (rootBackup as AppResult.Success).data?.id ?: continue

            val indexFolder = driveApiClient.findFolderByName(
                accessToken = token,
                name = INDEX_FOLDER_NAME,
                parentId = rootBackupId,
            )
            if (indexFolder is AppResult.Error) {
                lastError = indexFolder
                continue
            }
            val indexFolderId = (indexFolder as AppResult.Success).data?.id ?: continue

            val fileRes = driveApiClient.findFileByNameInFolder(
                accessToken = token,
                name = INDEX_FILE_NAME,
                parentId = indexFolderId,
            )
            if (fileRes is AppResult.Error) {
                lastError = fileRes
                continue
            }
            val fileDto = (fileRes as AppResult.Success).data ?: continue
            foundAnyFile = true

            val out = ByteArrayOutputStream()
            val dl = driveApiClient.downloadFile(
                accessToken = token,
                fileId = fileDto.id,
                mimeType = INDEX_MIME_TYPE,
                openOutputStream = { out },
            )
            if (dl is AppResult.Error) {
                lastError = dl
                continue
            }

            val rawPayload = String(out.toByteArray(), Charsets.UTF_8)
            val jsonText = if (MasterIndexCrypto.isEncrypted(rawPayload)) {
                if (passphrase.isNullOrBlank()) {
                    return AppResult.Error(
                        message = "This Master Index is encrypted. Enter your passphrase to restore.",
                        reason = REASON_PASSPHRASE_REQUIRED,
                    )
                }
                runCatching {
                    MasterIndexCrypto.decrypt(rawPayload, passphrase)
                }.getOrElse {
                    return AppResult.Error(
                        message = "Incorrect passphrase or corrupted encrypted index.",
                        reason = REASON_BAD_PASSPHRASE,
                    )
                }
            } else {
                rawPayload
            }

            val catalog = runCatching {
                codec.decode(jsonText)
            }.getOrElse { err ->
                lastError = AppResult.Error(err.localizedMessage ?: "Invalid master index JSON.")
                continue
            }

            val existingLocal = receiptDao.getAllVerified().map { r ->
                MasterIndexEntry(
                    md5 = r.md5Hash,
                    size = r.sizeBytes,
                    name = r.displayName,
                    folder = r.folderName,
                    email = r.driveAccountEmail,
                    fileId = r.driveFileId,
                    ts = r.backedUpAt,
                    mime = r.mimeType,
                    uri = r.localUri,
                )
            }
            val merged = codec.merge(local = existingLocal, remote = catalog.entries)

            var restored = 0
            for (entry in merged) {
                receiptDao.upsert(
                    BackupReceiptEntity(
                        md5Hash = entry.md5.lowercase(),
                        sizeBytes = entry.size,
                        driveAccountEmail = entry.email,
                        driveFileId = entry.fileId,
                        folderName = entry.folder,
                        displayName = entry.name,
                        mimeType = entry.mime,
                        localUri = entry.uri,
                        backedUpAt = entry.ts,
                        verifiedOnDrive = true,
                    ),
                )
                restored++
            }
            return AppResult.Success(restored)
        }

        return lastError ?: if (!foundAnyFile) {
            AppResult.Error("No CloudPool Master Index found on your connected Google Drives.")
        } else {
            AppResult.Error("Could not restore Master Index.")
        }
    }

    private suspend fun ensureIndexFolder(
        account: DriveAccount,
        accessToken: String,
    ): AppResult<String> {
        val rootBackupId = when (
            val existing = driveApiClient.findFolderByName(
                accessToken = accessToken,
                name = BackupClassifier.ROOT_BACKUP_FOLDER,
                parentId = account.rootFolderId,
            )
        ) {
            is AppResult.Success -> existing.data?.id ?: when (
                val created = driveApiClient.createFolder(
                    accessToken = accessToken,
                    name = BackupClassifier.ROOT_BACKUP_FOLDER,
                    parentId = account.rootFolderId,
                )
            ) {
                is AppResult.Success -> created.data.id
                is AppResult.Error -> return created
            }

            is AppResult.Error -> return existing
        }

        return when (
            val existingIdx = driveApiClient.findFolderByName(
                accessToken = accessToken,
                name = INDEX_FOLDER_NAME,
                parentId = rootBackupId,
            )
        ) {
            is AppResult.Success -> AppResult.Success(
                existingIdx.data?.id ?: when (
                    val created = driveApiClient.createFolder(
                        accessToken = accessToken,
                        name = INDEX_FOLDER_NAME,
                        parentId = rootBackupId,
                    )
                ) {
                    is AppResult.Success -> created.data.id
                    is AppResult.Error -> return created
                },
            )

            is AppResult.Error -> existingIdx
        }
    }

    companion object {
        const val INDEX_FOLDER_NAME = ".index"
        const val INDEX_FILE_NAME = "master_index.json"
        const val INDEX_MIME_TYPE = "application/json"
        const val REASON_PASSPHRASE_REQUIRED = "PASSPHRASE_REQUIRED"
        const val REASON_BAD_PASSPHRASE = "BAD_PASSPHRASE"
    }
}
