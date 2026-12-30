package com.ksm.cloudpool.core.common

enum class FileCategory {
    FOLDER,
    IMAGE,
    VIDEO,
    AUDIO,
    DOCUMENT,
    ARCHIVE,
    OTHER,
}

object MimeTypes {
    const val GOOGLE_FOLDER = "application/vnd.google-apps.folder"
    const val GOOGLE_DOC = "application/vnd.google-apps.document"
    const val GOOGLE_SHEET = "application/vnd.google-apps.spreadsheet"
    const val GOOGLE_SLIDES = "application/vnd.google-apps.presentation"

    fun categorize(mimeType: String): FileCategory = when {
        mimeType == GOOGLE_FOLDER -> FileCategory.FOLDER
        mimeType.startsWith("image/") -> FileCategory.IMAGE
        mimeType.startsWith("video/") -> FileCategory.VIDEO
        mimeType.startsWith("audio/") -> FileCategory.AUDIO
        mimeType == "application/pdf" ||
            mimeType == GOOGLE_DOC ||
            mimeType == GOOGLE_SHEET ||
            mimeType == GOOGLE_SLIDES ||
            mimeType.startsWith("text/") ||
            mimeType.contains("word") ||
            mimeType.contains("excel") ||
            mimeType.contains("powerpoint") -> FileCategory.DOCUMENT
        mimeType.contains("zip") ||
            mimeType.contains("rar") ||
            mimeType.contains("tar") ||
            mimeType.contains("7z") ||
            mimeType.contains("gzip") -> FileCategory.ARCHIVE
        else -> FileCategory.OTHER
    }

    fun isPlayableMedia(mimeType: String): Boolean =
        mimeType.startsWith("video/") || mimeType.startsWith("audio/")

    fun isImage(mimeType: String): Boolean = mimeType.startsWith("image/")

    private val textCodeExtensions = setOf(
        "txt", "md", "json", "xml", "kt", "kts", "java", "py", "js", "jsx", "ts", "tsx",
        "html", "htm", "css", "scss", "csv", "tsv", "log", "yml", "yaml", "toml", "ini",
        "properties", "sh", "bash", "sql", "c", "h", "cpp", "hpp", "cs", "go", "rs",
        "gradle", "env", "gitignore", "cfg", "conf",
    )

    fun isTextOrCode(mimeType: String, fileName: String = ""): Boolean {
        val mime = mimeType.lowercase()
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return mime.startsWith("text/") ||
            mime == "application/json" ||
            mime == "application/xml" ||
            mime == "application/javascript" ||
            mime == "application/x-yaml" ||
            mime == "application/sql" ||
            ext in textCodeExtensions
    }
}
