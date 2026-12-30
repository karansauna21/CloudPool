package com.ksm.cloudpool.core.common

enum class BackupFolder(val folderName: String) {
    SCREENSHOTS("Screenshots"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    MUSIC("Music"),
    PDFS("PDFs"),
    DOCS("Docs"),
    APPS("Apps"),
    ARCHIVES("Archives"),
}

object BackupClassifier {
    const val ROOT_BACKUP_FOLDER = "CloudPool Backup"

    private val docExtensions = setOf(
        "doc", "docx", "xls", "xlsx", "ppt", "pptx",
        "odt", "ods", "odp", "txt", "rtf", "csv", "md", "epub",
    )

    private val appExtensions = setOf("apk", "apks", "xapk", "aab")

    private val archiveExtensions = setOf(
        "zip", "rar", "7z", "tar", "gz", "gzip", "bz2", "xz",
    )

    private val cacheSegments = setOf(
        "cache", "caches", "code_cache", ".cache", "tmp", "temp",
    )

    /**
     * Returns true if this file/path MUST be excluded from phone backup:
     * hidden dot-folders/files, caches, Android/data, Android/obb.
     */
    fun shouldSkip(relativePath: String, displayName: String): Boolean {
        val nameLower = displayName.lowercase()
        if (nameLower.startsWith(".")) return true

        val normalized = relativePath.replace('\\', '/').trim('/').lowercase()
        if (normalized.isEmpty()) return false

        if (normalized == "android/data" || normalized.startsWith("android/data/")) return true
        if (normalized == "android/obb" || normalized.startsWith("android/obb/")) return true
        if (normalized.contains("/android/data/") || normalized.contains("/android/obb/")) return true

        val segments = normalized.split('/')
        for (segment in segments) {
            if (segment.isBlank()) continue
            if (segment.startsWith(".")) return true
            if (segment in cacheSegments) return true
        }
        return false
    }

    /**
     * Maps a device file into its target `CloudPool Backup/` subfolder,
     * or returns null if it should be skipped/ignored.
     */
    fun classify(
        mimeType: String,
        displayName: String,
        relativePath: String,
    ): BackupFolder? {
        if (shouldSkip(relativePath, displayName)) return null

        val mime = mimeType.lowercase()
        val ext = displayName.substringAfterLast('.', "").lowercase()
        val pathAndName = "${relativePath.lowercase()}/${displayName.lowercase()}"

        return when {
            mime.startsWith("image/") && pathAndName.contains("screenshot") ->
                BackupFolder.SCREENSHOTS
            mime.startsWith("image/") ->
                BackupFolder.IMAGES
            mime.startsWith("video/") ->
                BackupFolder.VIDEOS
            mime.startsWith("audio/") ->
                BackupFolder.MUSIC
            mime == "application/pdf" || ext == "pdf" ->
                BackupFolder.PDFS
            mime == "application/vnd.android.package-archive" || ext in appExtensions ->
                BackupFolder.APPS
            ext in archiveExtensions ||
                mime.contains("zip") ||
                mime.contains("rar") ||
                mime.contains("7z") ||
                mime.contains("tar") ||
                mime.contains("gzip") ->
                BackupFolder.ARCHIVES
            ext in docExtensions ||
                mime.startsWith("text/") ||
                mime.contains("word") ||
                mime.contains("excel") ||
                mime.contains("powerpoint") ||
                mime.contains("opendocument") ->
                BackupFolder.DOCS
            else -> null
        }
    }
}
