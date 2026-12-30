package com.ksm.cloudpool.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class DriveAboutResponse(
    val user: DriveUserDto? = null,
    val storageQuota: DriveStorageQuotaDto? = null,
)

@Serializable
data class DriveUserDto(
    val displayName: String? = null,
    val emailAddress: String? = null,
    val photoLink: String? = null,
)

@Serializable
data class DriveStorageQuotaDto(
    val limit: String? = null,
    val usage: String? = null,
    val usageInDrive: String? = null,
    val usageInDriveTrash: String? = null,
)

@Serializable
data class DriveFileListResponse(
    val files: List<DriveFileDto> = emptyList(),
    val nextPageToken: String? = null,
)

@Serializable
data class DriveFileDto(
    val id: String,
    val name: String = "",
    val mimeType: String = "application/octet-stream",
    val size: String? = null,
    val modifiedTime: String? = null,
    val thumbnailLink: String? = null,
    val parents: List<String> = emptyList(),
    val webViewLink: String? = null,
    val trashed: Boolean = false,
    val md5Checksum: String? = null,
)

@Serializable
data class DriveErrorEnvelope(
    val error: DriveErrorBody? = null,
)

@Serializable
data class DriveErrorBody(
    val code: Int? = null,
    val message: String? = null,
    val errors: List<DriveErrorDetail> = emptyList(),
)

@Serializable
data class DriveErrorDetail(
    val domain: String? = null,
    val reason: String? = null,
    val message: String? = null,
)

@Serializable
data class DriveStartPageTokenResponse(
    val startPageToken: String,
)

@Serializable
data class DriveChangeListResponse(
    val nextPageToken: String? = null,
    val newStartPageToken: String? = null,
    val changes: List<DriveChangeDto> = emptyList(),
)

@Serializable
data class DriveChangeDto(
    val fileId: String? = null,
    val removed: Boolean = false,
    val file: DriveFileDto? = null,
)

@Serializable
data class DriveCreateMetadataRequest(
    val name: String,
    val mimeType: String? = null,
    val parents: List<String>? = null,
)

@Serializable
data class DriveUpdateMetadataRequest(
    val name: String? = null,
    val trashed: Boolean? = null,
)

@Serializable
data class DriveCopyRequest(
    val name: String? = null,
    val parents: List<String>? = null,
)
