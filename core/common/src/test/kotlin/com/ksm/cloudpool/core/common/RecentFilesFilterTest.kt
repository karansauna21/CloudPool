package com.ksm.cloudpool.core.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentFilesFilterTest {

    @Test
    fun hidesFoldersAndInternalNoiseByDefault() {
        assertFalse(RecentFilesFilter.shouldShowOnHomeRecent("datastore", isFolder = true))
        assertFalse(RecentFilesFilter.shouldShowOnHomeRecent("Vacation", isFolder = true))
        assertFalse(RecentFilesFilter.shouldShowOnHomeRecent("datastore", isFolder = false))
        assertFalse(RecentFilesFilter.shouldShowOnHomeRecent("mediastore", isFolder = false))
        assertFalse(RecentFilesFilter.shouldShowOnHomeRecent("db", isFolder = false))
        assertFalse(RecentFilesFilter.shouldShowOnHomeRecent(".nomedia", isFolder = false))
        assertFalse(RecentFilesFilter.shouldShowOnHomeRecent("app.db-wal", isFolder = false))
    }

    @Test
    fun showsRealFilesAndRespectsToggleForNoiseNames() {
        assertTrue(RecentFilesFilter.shouldShowOnHomeRecent("Punjab_Report.pdf", isFolder = false))
        assertTrue(RecentFilesFilter.shouldShowOnHomeRecent("IMG_2026.jpg", isFolder = false))
        assertTrue(RecentFilesFilter.shouldShowOnHomeRecent("datastore", isFolder = false, hideInternalNoise = false))
        // Folders stay hidden on Home recent files even if hideInternalNoise is false.
        assertFalse(RecentFilesFilter.shouldShowOnHomeRecent("datastore", isFolder = true, hideInternalNoise = false))
    }
}
