package com.ksm.cloudpool.domain.search

import com.ksm.cloudpool.core.common.FileCategory
import com.ksm.cloudpool.core.common.MimeTypes

enum class SearchMinSizeFilter(val minBytes: Long, val label: String) {
    ANY(0L, "Any size"),
    OVER_10_MB(10L * 1024L * 1024L, "> 10 MB"),
    OVER_100_MB(100L * 1024L * 1024L, "> 100 MB"),
}

data class UnifiedSearchEntry(
    val key: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedTimeMillis: Long,
    val isLocal: Boolean,
    val isFolder: Boolean,
    val accountEmail: String?,
    val fileId: String?,
    val localUri: String?,
)

object GlobalSearchMatcher {

    fun filter(
        items: List<UnifiedSearchEntry>,
        query: String,
        category: FileCategory? = null,
        minSize: SearchMinSizeFilter = SearchMinSizeFilter.ANY,
        accountEmailFilter: String? = null,
        includeFolders: Boolean = true,
    ): List<UnifiedSearchEntry> {
        val needle = query.trim().lowercase()
        val acct = accountEmailFilter?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

        return items.filter { entry ->
            if (!includeFolders && entry.isFolder) return@filter false
            if (acct != null && entry.accountEmail?.lowercase() != acct) return@filter false
            if (minSize.minBytes > 0L && entry.sizeBytes < minSize.minBytes) return@filter false
            if (category != null) {
                val entryCat = MimeTypes.categorize(entry.mimeType)
                if (entryCat != category) return@filter false
            }
            if (needle.isNotEmpty()) {
                val matchesName = entry.name.lowercase().contains(needle)
                val matchesAccount = entry.accountEmail?.lowercase()?.contains(needle) == true
                if (!matchesName && !matchesAccount) return@filter false
            }
            true
        }.sortedWith(
            compareByDescending<UnifiedSearchEntry> {
                needle.isNotEmpty() && it.name.lowercase().startsWith(needle)
            }.thenByDescending { it.modifiedTimeMillis },
        )
    }
}
