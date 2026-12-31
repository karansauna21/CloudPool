package com.ksm.cloudpool.domain.model

import com.ksm.cloudpool.core.common.FileCategory
import com.ksm.cloudpool.core.common.MimeTypes

data class DriveFile(
    val id: String,
    val accountEmail: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedTimeMillis: Long,
    val thumbnailUrl: String? = null,
    val parentId: String? = null,
    val webViewLink: String? = null,
    val isTrashed: Boolean = false,
) {
    val category: FileCategory
        get() = MimeTypes.categorize(mimeType)

    val isFolder: Boolean
        get() = mimeType == MimeTypes.GOOGLE_FOLDER

    val streamUrl: String
        get() = "https://www.googleapis.com/drive/v3/files/$id?alt=media"
}
