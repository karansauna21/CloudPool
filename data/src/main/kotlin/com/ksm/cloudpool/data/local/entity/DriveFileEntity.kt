package com.ksm.cloudpool.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import com.ksm.cloudpool.domain.model.DriveFile

@Entity(
    tableName = "drive_files",
    primaryKeys = ["accountEmail", "id"],
    foreignKeys = [
        ForeignKey(
            entity = DriveAccountEntity::class,
            parentColumns = ["email"],
            childColumns = ["accountEmail"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["accountEmail"]),
        Index(value = ["accountEmail", "parentId"]),
        Index(value = ["isTrashed"]),
        Index(value = ["modifiedTimeMillis"]),
        Index(value = ["name"]),
    ],
)
data class DriveFileEntity(
    val id: String,
    val accountEmail: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedTimeMillis: Long,
    val thumbnailUrl: String?,
    val parentId: String?,
    val webViewLink: String?,
    val isTrashed: Boolean = false,
) {
    fun toDomain(): DriveFile = DriveFile(
        id = id,
        accountEmail = accountEmail,
        name = name,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        modifiedTimeMillis = modifiedTimeMillis,
        thumbnailUrl = thumbnailUrl,
        parentId = parentId,
        webViewLink = webViewLink,
        isTrashed = isTrashed,
    )

    companion object {
        fun fromDomain(file: DriveFile): DriveFileEntity = DriveFileEntity(
            id = file.id,
            accountEmail = file.accountEmail,
            name = file.name,
            mimeType = file.mimeType,
            sizeBytes = file.sizeBytes,
            modifiedTimeMillis = file.modifiedTimeMillis,
            thumbnailUrl = file.thumbnailUrl,
            parentId = file.parentId,
            webViewLink = file.webViewLink,
            isTrashed = file.isTrashed,
        )
    }
}
