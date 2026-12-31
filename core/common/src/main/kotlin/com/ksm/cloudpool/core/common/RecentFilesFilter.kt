package com.ksm.cloudpool.core.common

/**
 * Keeps Home's "Recent files" strip meaningful by hiding folders and noisy
 * internal/cache/app-database names (which remain fully browsable in Files).
 */
object RecentFilesFilter {

    private val internalNoiseNames = setOf(
        "datastore",
        "mediastore",
        "db",
        "databases",
        "cache",
        "caches",
        "code_cache",
        "shared_prefs",
        "no_backup",
        "tmp",
        "temp",
        "thumbnails",
        ".thumbnails",
    )

    fun isInternalNoiseName(name: String): Boolean {
        val trimmed = name.trim().lowercase()
        if (trimmed.isEmpty()) return true
        if (trimmed.startsWith(".")) return true
        if (trimmed in internalNoiseNames) return true
        if (trimmed.endsWith(".db-wal") || trimmed.endsWith(".db-shm") || trimmed.endsWith(".tmp")) return true
        return false
    }

    fun shouldShowOnHomeRecent(
        name: String,
        isFolder: Boolean,
        hideInternalNoise: Boolean = true,
    ): Boolean {
        if (isFolder) return false
        if (hideInternalNoise && isInternalNoiseName(name)) return false
        return true
    }
}
