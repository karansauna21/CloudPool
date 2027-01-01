package com.ksm.cloudpool.data.security

import android.content.Context
import android.net.Uri
import com.ksm.cloudpool.core.common.AppResult
import com.ksm.cloudpool.core.common.BackupClassifier
import com.ksm.cloudpool.core.common.VaultCrypto
import com.ksm.cloudpool.data.remote.DriveApiClient
import com.ksm.cloudpool.domain.model.DriveAccount
import com.ksm.cloudpool.domain.model.VaultItem
import kotlinx.coroutines.CancellationException
import java.io.File
import java.util.UUID

/**
 * Handles client-side streaming AES-256-GCM encryption before upload to
 * `CloudPool Backup/Vault/<obfuscated>.enc`, and streaming decryption into
 * temporary app cache that is immediately wiped when closing the viewer or locking.
 */
class VaultDriveManager(
    private val context: Context,
    private val driveApiClient: DriveApiClient,
) {
    private val vaultTempDir: File
        get() = File(context.cacheDir, "vault_decrypted_temp").apply { mkdirs() }

    private val encryptTempDir: File
        get() = File(context.cacheDir, "vault_encrypt_staging").apply { mkdirs() }

    suspend fun encryptAndUpload(
        account: DriveAccount,
        accessToken: String,
        sourceUri: Uri,
        displayName: String,
        mimeType: String,
        passphrase: String,
    ): AppResult<VaultItem> {
        val vaultFolderId = when (val res = ensureVaultFolder(account, accessToken)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }

        val obfuscatedName = VaultCrypto.obfuscateFileName()
        val encryptedStaging = File(encryptTempDir, obfuscatedName)

        return try {
            val input = context.contentResolver.openInputStream(sourceUri)
                ?: return AppResult.Error("Unable to open selected file.")

            val originalSize = input.use { src ->
                encryptedStaging.outputStream().use { out ->
                    VaultCrypto.encryptStream(src, out, passphrase)
                }
            }
            val encryptedSize = encryptedStaging.length()

            when (
                val uploadRes = driveApiClient.uploadFile(
                    accessToken = accessToken,
                    name = obfuscatedName,
                    mimeType = "application/octet-stream",
                    parentId = vaultFolderId,
                    openInputStream = { encryptedStaging.inputStream() },
                )
            ) {
                is AppResult.Success -> {
                    val item = VaultItem(
                        id = UUID.randomUUID().toString(),
                        displayName = displayName,
                        obfuscatedName = obfuscatedName,
                        mimeType = mimeType.ifBlank { "application/octet-stream" },
                        originalSizeBytes = originalSize,
                        encryptedSizeBytes = encryptedSize,
                        driveAccountEmail = account.email,
                        driveFileId = uploadRes.data.id,
                        createdAt = System.currentTimeMillis(),
                    )
                    AppResult.Success(item)
                }

                is AppResult.Error -> uploadRes
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppResult.Error(e.localizedMessage ?: "Failed to encrypt & upload Vault item.", cause = e)
        } finally {
            VaultCrypto.secureWipeFile(encryptedStaging)
        }
    }

    suspend fun downloadAndDecryptToTemp(
        item: VaultItem,
        accessToken: String,
        passphrase: String,
    ): AppResult<File> {
        val encryptedTemp = File(encryptTempDir, "dl_${UUID.randomUUID()}.enc")
        val safeExt = item.displayName
            .substringAfterLast('.', "")
            .filter { it.isLetterOrDigit() }
            .take(10)
            .takeIf { it.isNotBlank() }
            ?.let { ".$it" }
            .orEmpty()
        val decryptedFile = File(vaultTempDir, "view_${UUID.randomUUID()}$safeExt")
        val tempRootCanonical = vaultTempDir.canonicalPath + File.separator
        if (!decryptedFile.canonicalPath.startsWith(tempRootCanonical)) {
            return AppResult.Error("Invalid Vault filename.")
        }

        return try {
            val dl = driveApiClient.downloadFile(
                accessToken = accessToken,
                fileId = item.driveFileId,
                mimeType = "application/octet-stream",
                openOutputStream = { encryptedTemp.outputStream() },
            )
            if (dl is AppResult.Error) return dl

            encryptedTemp.inputStream().use { encIn ->
                decryptedFile.outputStream().use { decOut ->
                    VaultCrypto.decryptStream(encIn, decOut, passphrase)
                }
            }
            AppResult.Success(decryptedFile)
        } catch (e: CancellationException) {
            VaultCrypto.secureWipeFile(decryptedFile)
            throw e
        } catch (e: Exception) {
            VaultCrypto.secureWipeFile(decryptedFile)
            AppResult.Error("Wrong Vault passphrase or corrupted encrypted file.", cause = e)
        } finally {
            VaultCrypto.secureWipeFile(encryptedTemp)
        }
    }

    /**
     * Immediately wipes every decrypted temporary Vault file from app cache.
     */
    fun wipeAllDecryptedTempFiles() {
        runCatching {
            vaultTempDir.listFiles()?.forEach { VaultCrypto.secureWipeFile(it) }
            vaultTempDir.deleteRecursively()
        }
        runCatching {
            encryptTempDir.listFiles()?.forEach { VaultCrypto.secureWipeFile(it) }
        }
    }

    private suspend fun ensureVaultFolder(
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
            val existingVault = driveApiClient.findFolderByName(
                accessToken = accessToken,
                name = VAULT_FOLDER_NAME,
                parentId = rootBackupId,
            )
        ) {
            is AppResult.Success -> AppResult.Success(
                existingVault.data?.id ?: when (
                    val created = driveApiClient.createFolder(
                        accessToken = accessToken,
                        name = VAULT_FOLDER_NAME,
                        parentId = rootBackupId,
                    )
                ) {
                    is AppResult.Success -> created.data.id
                    is AppResult.Error -> return created
                },
            )

            is AppResult.Error -> existingVault
        }
    }

    companion object {
        const val VAULT_FOLDER_NAME = "Vault"
    }
}
