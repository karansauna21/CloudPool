package com.ksm.cloudpool.domain.search

import com.ksm.cloudpool.core.common.FileCategory
import org.junit.Assert.assertEquals
import org.junit.Test

class GlobalSearchMatcherTest {

    private val entries = listOf(
        UnifiedSearchEntry("1", "Punjab_Trip.mp4", "video/mp4", 150L * 1024 * 1024, 500L, false, false, "a@gmail.com", "f1", null),
        UnifiedSearchEntry("2", "punjab_notes.pdf", "application/pdf", 2L * 1024 * 1024, 400L, false, false, "b@gmail.com", "f2", null),
        UnifiedSearchEntry("3", "Invoice.pdf", "application/pdf", 20L * 1024 * 1024, 600L, false, false, "a@gmail.com", "f3", null),
        UnifiedSearchEntry("4", "IMG_Camera.jpg", "image/jpeg", 4L * 1024 * 1024, 700L, true, false, "a@gmail.com", "f4", "content://1"),
        UnifiedSearchEntry("5", "TripFolder", "application/vnd.google-apps.folder", 0L, 800L, false, true, "b@gmail.com", "f5", null),
    )

    @Test
    fun filtersByQueryCategorySizeAndAccount() {
        val byQuery = GlobalSearchMatcher.filter(entries, query = "punjab")
        assertEquals(listOf("1", "2"), byQuery.map { it.key })

        val byVideoAndLarge = GlobalSearchMatcher.filter(
            entries,
            query = "",
            category = FileCategory.VIDEO,
            minSize = SearchMinSizeFilter.OVER_100_MB,
        )
        assertEquals(listOf("1"), byVideoAndLarge.map { it.key })

        val byAccountDocs = GlobalSearchMatcher.filter(
            entries,
            query = "",
            category = FileCategory.DOCUMENT,
            accountEmailFilter = "a@gmail.com",
        )
        assertEquals(listOf("3"), byAccountDocs.map { it.key })

        val noFolders = GlobalSearchMatcher.filter(entries, query = "trip", includeFolders = false)
        assertEquals(listOf("1"), noFolders.map { it.key })
    }
}
