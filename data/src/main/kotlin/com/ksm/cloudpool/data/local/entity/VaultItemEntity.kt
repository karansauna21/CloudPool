package com.ksm.cloudpool.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.ksm.cloudpool.domain.model.VaultItem

/**
 * Local metadata for client-side AES-256-GCM encrypted files stored under
 * `CloudPool Backup/Vault/` with obfuscated filenames. Passphrases and raw keys
 * are NEVER stored here.
 */
@Entity(tableName = "vault_items")
data class VaultItemEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val obfuscatedName: String,
    val mimeType: String,
    val originalSizeBytes: Long,
    val encryptedSizeBytes: Long,
    val driveAccountEmail: String,
    val driveFileId: String,
    val createdAt: Long,
) {
    fun toDomain(): VaultItem = VaultItem(
        id = id,
        displayName = displayName,
        obfuscatedName = obfuscatedName,
        mimeType = mimeType,
        originalSizeBytes = originalSizeBytes,
        encryptedSizeBytes = encryptedSizeBytes,
        driveAccountEmail = driveAccountEmail,
        driveFileId = driveFileId,
        createdAt = createdAt,
    )

    companion object {
        fun fromDomain(item: VaultItem): VaultItemEntity = VaultItemEntity(
            id = item.id,
            displayName = item.displayName,
            obfuscatedName = item.obfuscatedName,
            mimeType = item.mimeType,
            originalSizeBytes = item.originalSizeBytes,
            encryptedSizeBytes = item.encryptedSizeBytes,
            driveAccountEmail = item.driveAccountEmail,
            driveFileId = item.driveFileId,
            createdAt = item.createdAt,
        )
    }
}
