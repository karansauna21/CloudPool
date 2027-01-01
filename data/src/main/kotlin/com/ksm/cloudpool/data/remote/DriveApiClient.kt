package com.ksm.cloudpool.data.remote

import com.ksm.cloudpool.core.common.AppDispatchers
import com.ksm.cloudpool.core.common.AppResult
import com.ksm.cloudpool.core.common.MimeTypes
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

class DriveApiClient(
    private val okHttpClient: OkHttpClient,
    private val dispatchers: AppDispatchers,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        explicitNulls = false
    },
) {
    suspend fun fetchAbout(accessToken: String): AppResult<DriveAboutResponse> =
        withContext(dispatchers.io) {
            val url = "$BASE_URL/about".toHttpUrl()
                .newBuilder()
                .addQueryParameter(
                    "fields",
                    "user(displayName,emailAddress,photoLink),storageQuota(limit,usage,usageInDrive,usageInDriveTrash)",
                )
                .build()
            val request = authedRequest(url.toString(), accessToken).get().build()
            executeJson(request) { body -> json.decodeFromString<DriveAboutResponse>(body) }
        }

    suspend fun fetchRootFolderId(accessToken: String): AppResult<String> =
        withContext(dispatchers.io) {
            val url = "$BASE_URL/files/root".toHttpUrl()
                .newBuilder()
                .addQueryParameter("fields", "id")
                .build()
            val request = authedRequest(url.toString(), accessToken).get().build()
            executeJson(request) { body -> json.decodeFromString<DriveFileDto>(body).id }
        }

    suspend fun fetchStartPageToken(accessToken: String): AppResult<String> =
        withContext(dispatchers.io) {
            val url = "$BASE_URL/changes/startPageToken".toHttpUrl()
                .newBuilder()
                .addQueryParameter("spaces", "drive")
                .build()
            val request = authedRequest(url.toString(), accessToken).get().build()
            executeJson(request) { body ->
                json.decodeFromString<DriveStartPageTokenResponse>(body).startPageToken
            }
        }

    suspend fun listFiles(
        accessToken: String,
        pageToken: String? = null,
        pageSize: Int = 100,
    ): AppResult<DriveFileListResponse> = withContext(dispatchers.io) {
        val urlBuilder = "$BASE_URL/files".toHttpUrl()
            .newBuilder()
            .addQueryParameter("pageSize", pageSize.toString())
            .addQueryParameter("spaces", "drive")
            .addQueryParameter("orderBy", "modifiedTime desc")
            .addQueryParameter("fields", "nextPageToken,files($FILE_FIELDS)")

        if (!pageToken.isNullOrBlank()) {
            urlBuilder.addQueryParameter("pageToken", pageToken)
        }

        val request = authedRequest(urlBuilder.build().toString(), accessToken).get().build()
        executeJson(request) { body -> json.decodeFromString<DriveFileListResponse>(body) }
    }

    suspend fun listChanges(
        accessToken: String,
        pageToken: String,
        pageSize: Int = 100,
    ): AppResult<DriveChangeListResponse> = withContext(dispatchers.io) {
        val url = "$BASE_URL/changes".toHttpUrl()
            .newBuilder()
            .addQueryParameter("pageToken", pageToken)
            .addQueryParameter("pageSize", pageSize.toString())
            .addQueryParameter("spaces", "drive")
            .addQueryParameter("includeRemoved", "true")
            .addQueryParameter(
                "fields",
                "nextPageToken,newStartPageToken,changes(fileId,removed,file($FILE_FIELDS))",
            )
            .build()

        val request = authedRequest(url.toString(), accessToken).get().build()
        executeJson(request) { body -> json.decodeFromString<DriveChangeListResponse>(body) }
    }

    suspend fun getFileMetadata(
        accessToken: String,
        fileId: String,
    ): AppResult<DriveFileDto> = withContext(dispatchers.io) {
        val url = "$BASE_URL/files/$fileId".toHttpUrl()
            .newBuilder()
            .addQueryParameter("fields", FILE_FIELDS)
            .build()
        val request = authedRequest(url.toString(), accessToken).get().build()
        executeJson(request) { body -> json.decodeFromString<DriveFileDto>(body) }
    }

    suspend fun findFolderByName(
        accessToken: String,
        name: String,
        parentId: String?,
    ): AppResult<DriveFileDto?> = withContext(dispatchers.io) {
        val escapedName = name.replace("\\", "\\\\").replace("'", "\\'")
        val query = buildString {
            append("mimeType = '${MimeTypes.GOOGLE_FOLDER}' and name = '$escapedName' and trashed = false")
            if (!parentId.isNullOrBlank()) {
                val escapedParentId = parentId.replace("\\", "\\\\").replace("'", "\\'")
                append(" and '$escapedParentId' in parents")
            }
        }
        val url = "$BASE_URL/files".toHttpUrl()
            .newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("pageSize", "1")
            .addQueryParameter("spaces", "drive")
            .addQueryParameter("fields", "files($FILE_FIELDS)")
            .build()
        val request = authedRequest(url.toString(), accessToken).get().build()
        when (val res = executeJson(request) { body -> json.decodeFromString<DriveFileListResponse>(body) }) {
            is AppResult.Success -> AppResult.Success(res.data.files.firstOrNull())
            is AppResult.Error -> res
        }
    }

    suspend fun createFolder(
        accessToken: String,
        name: String,
        parentId: String?,
    ): AppResult<DriveFileDto> = withContext(dispatchers.io) {
        val url = "$BASE_URL/files".toHttpUrl()
            .newBuilder()
            .addQueryParameter("fields", FILE_FIELDS)
            .build()
        val payload = DriveCreateMetadataRequest(
            name = name.trim(),
            mimeType = MimeTypes.GOOGLE_FOLDER,
            parents = parentId?.takeIf { it.isNotBlank() }?.let { listOf(it) },
        )
        val body = json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE)
        val request = authedRequest(url.toString(), accessToken).post(body).build()
        executeJson(request) { responseBody -> json.decodeFromString<DriveFileDto>(responseBody) }
    }

    suspend fun uploadFile(
        accessToken: String,
        name: String,
        mimeType: String,
        parentId: String?,
        openInputStream: () -> InputStream?,
    ): AppResult<DriveFileDto> = withContext(dispatchers.io) {
        val boundary = "cloudpool_${UUID.randomUUID()}"
        val metadataJson = json.encodeToString(
            DriveCreateMetadataRequest(
                name = name.trim().ifBlank { "upload" },
                mimeType = mimeType.ifBlank { "application/octet-stream" },
                parents = parentId?.takeIf { it.isNotBlank() }?.let { listOf(it) },
            ),
        )
        val safeMime = mimeType
            .replace("\r", "")
            .replace("\n", "")
            .trim()
            .ifBlank { "application/octet-stream" }

        val multipartBody = object : RequestBody() {
            override fun contentType() = "multipart/related; boundary=$boundary".toMediaType()

            override fun writeTo(sink: BufferedSink) {
                sink.writeUtf8("--$boundary\r\n")
                sink.writeUtf8("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                sink.writeUtf8(metadataJson)
                sink.writeUtf8("\r\n--$boundary\r\n")
                sink.writeUtf8("Content-Type: $safeMime\r\n\r\n")

                val stream = openInputStream()
                    ?: throw IOException("Unable to read selected file.")
                stream.use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_BYTES)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        sink.write(buffer, 0, read)
                    }
                }
                sink.writeUtf8("\r\n--$boundary--\r\n")
            }
        }

        val url = "$UPLOAD_BASE_URL/files".toHttpUrl()
            .newBuilder()
            .addQueryParameter("uploadType", "multipart")
            .addQueryParameter("fields", FILE_FIELDS)
            .build()

        val request = authedRequest(url.toString(), accessToken).post(multipartBody).build()
        executeJson(request) { responseBody -> json.decodeFromString<DriveFileDto>(responseBody) }
    }

    suspend fun updateFileBytes(
        accessToken: String,
        fileId: String,
        mimeType: String,
        bytes: ByteArray,
    ): AppResult<DriveFileDto> = withContext(dispatchers.io) {
        val url = "$UPLOAD_BASE_URL/files/$fileId".toHttpUrl()
            .newBuilder()
            .addQueryParameter("uploadType", "media")
            .addQueryParameter("fields", FILE_FIELDS)
            .build()
        val body = bytes.toRequestBody(mimeType.ifBlank { "application/octet-stream" }.toMediaType())
        val request = authedRequest(url.toString(), accessToken).patch(body).build()
        executeJson(request) { responseBody -> json.decodeFromString<DriveFileDto>(responseBody) }
    }

    suspend fun findFileByNameInFolder(
        accessToken: String,
        name: String,
        parentId: String?,
    ): AppResult<DriveFileDto?> = withContext(dispatchers.io) {
        val escapedName = name.replace("\\", "\\\\").replace("'", "\\'")
        val query = buildString {
            append("name = '$escapedName' and trashed = false")
            if (!parentId.isNullOrBlank()) {
                val escapedParentId = parentId.replace("\\", "\\\\").replace("'", "\\'")
                append(" and '$escapedParentId' in parents")
            }
        }
        val url = "$BASE_URL/files".toHttpUrl()
            .newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("pageSize", "1")
            .addQueryParameter("spaces", "drive")
            .addQueryParameter("fields", "files($FILE_FIELDS)")
            .build()
        val request = authedRequest(url.toString(), accessToken).get().build()
        when (val res = executeJson(request) { body -> json.decodeFromString<DriveFileListResponse>(body) }) {
            is AppResult.Success -> AppResult.Success(res.data.files.firstOrNull())
            is AppResult.Error -> res
        }
    }

    suspend fun downloadFile(
        accessToken: String,
        fileId: String,
        mimeType: String,
        openOutputStream: () -> OutputStream?,
    ): AppResult<Long> = withContext(dispatchers.io) {
        val url = when (mimeType) {
            MimeTypes.GOOGLE_DOC ->
                "$BASE_URL/files/$fileId/export?mimeType=application/pdf"
            MimeTypes.GOOGLE_SLIDES ->
                "$BASE_URL/files/$fileId/export?mimeType=application/pdf"
            MimeTypes.GOOGLE_SHEET ->
                "$BASE_URL/files/$fileId/export?mimeType=application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            else ->
                "$BASE_URL/files/$fileId?alt=media"
        }

        val request = authedRequest(url, accessToken).get().build()
        try {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext AppResult.Error(
                        message = "Download failed (HTTP ${response.code}).",
                        httpCode = response.code,
                    )
                }
                val body = response.body
                    ?: return@withContext AppResult.Error("Empty response from Google Drive.")
                val output = openOutputStream()
                    ?: return@withContext AppResult.Error("Could not open destination file.")

                var totalWritten = 0L
                output.use { out ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(DEFAULT_BUFFER_BYTES)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            out.write(buffer, 0, read)
                            totalWritten += read
                        }
                    }
                }
                AppResult.Success(totalWritten)
            }
        } catch (e: IOException) {
            AppResult.Error(message = "Network error while downloading file.", cause = e)
        } catch (e: Exception) {
            AppResult.Error(message = e.localizedMessage ?: "Download failed.", cause = e)
        }
    }

    suspend fun updateFileMetadata(
        accessToken: String,
        fileId: String,
        newName: String? = null,
        trashed: Boolean? = null,
        addParents: String? = null,
        removeParents: String? = null,
    ): AppResult<DriveFileDto> = withContext(dispatchers.io) {
        val urlBuilder = "$BASE_URL/files/$fileId".toHttpUrl()
            .newBuilder()
            .addQueryParameter("fields", FILE_FIELDS)

        if (!addParents.isNullOrBlank()) {
            urlBuilder.addQueryParameter("addParents", addParents)
        }
        if (!removeParents.isNullOrBlank()) {
            urlBuilder.addQueryParameter("removeParents", removeParents)
        }

        val payload = DriveUpdateMetadataRequest(name = newName, trashed = trashed)
        val body = json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE)
        val request = authedRequest(urlBuilder.build().toString(), accessToken).patch(body).build()
        executeJson(request) { responseBody -> json.decodeFromString<DriveFileDto>(responseBody) }
    }

    suspend fun copyFile(
        accessToken: String,
        fileId: String,
        newName: String? = null,
        targetParentId: String? = null,
    ): AppResult<DriveFileDto> = withContext(dispatchers.io) {
        val url = "$BASE_URL/files/$fileId/copy".toHttpUrl()
            .newBuilder()
            .addQueryParameter("fields", FILE_FIELDS)
            .build()
        val payload = DriveCopyRequest(
            name = newName?.takeIf { it.isNotBlank() },
            parents = targetParentId?.takeIf { it.isNotBlank() }?.let { listOf(it) },
        )
        val body = json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE)
        val request = authedRequest(url.toString(), accessToken).post(body).build()
        executeJson(request) { responseBody -> json.decodeFromString<DriveFileDto>(responseBody) }
    }

    suspend fun deleteFilePermanently(
        accessToken: String,
        fileId: String,
    ): AppResult<Unit> = withContext(dispatchers.io) {
        val url = "$BASE_URL/files/$fileId"
        val request = authedRequest(url, accessToken).delete().build()
        try {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext AppResult.Error(
                        message = "Permanent delete failed (HTTP ${response.code}).",
                        httpCode = response.code,
                    )
                }
                AppResult.Success(Unit)
            }
        } catch (e: IOException) {
            AppResult.Error(message = "Network error while deleting file.", cause = e)
        }
    }

    private fun authedRequest(url: String, accessToken: String): Request.Builder =
        Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")

    private fun <T> executeJson(
        request: Request,
        parser: (String) -> T,
    ): AppResult<T> = try {
        okHttpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val parsedError = runCatching {
                    json.decodeFromString<DriveErrorEnvelope>(body).error
                }.getOrNull()
                val reason = parsedError?.errors?.firstOrNull()?.reason
                val message = parsedError?.message?.takeIf { it.isNotBlank() }
                    ?: "Google Drive request failed (HTTP ${response.code})."
                return AppResult.Error(
                    message = message,
                    httpCode = response.code,
                    reason = reason,
                )
            }
            AppResult.Success(parser(body))
        }
    } catch (e: IOException) {
        AppResult.Error(message = "Network error while contacting Google Drive.", cause = e)
    } catch (e: Exception) {
        AppResult.Error(message = e.localizedMessage ?: "Failed to parse Drive response.", cause = e)
    }

    companion object {
        private const val BASE_URL = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD_BASE_URL = "https://www.googleapis.com/upload/drive/v3"
        private const val FILE_FIELDS =
            "id,name,mimeType,size,modifiedTime,thumbnailLink,parents,webViewLink,trashed,md5Checksum"
        private const val DEFAULT_BUFFER_BYTES = 64 * 1024
        private val JSON_MEDIA_TYPE = "application/json; charset=UTF-8".toMediaType()
    }
}
