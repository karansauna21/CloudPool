package com.ksm.cloudpool.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupFolderRuleFilterTest {

    @Test
    fun normalizesSlashesAndEmulatedPrefix() {
        assertEquals("DCIM/Camera", BackupFolderRuleFilter.normalizeFolderKey("/storage/emulated/0/DCIM/Camera/"))
        assertEquals("Pictures/Screenshots", BackupFolderRuleFilter.normalizeFolderKey("Pictures\\Screenshots\\"))
        assertEquals("Root", BackupFolderRuleFilter.normalizeFolderKey("///"))
    }

    @Test
    fun defaultsToIncludedWhenNoRuleMatches() {
        assertTrue(BackupFolderRuleFilter.isFolderIncluded("DCIM/Camera", emptyMap()))
        assertTrue(BackupFolderRuleFilter.isFolderIncluded("Download", mapOf("Pictures/Memes" to false)))
    }

    @Test
    fun excludesExplicitlyDisabledFoldersCaseInsensitively() {
        val rules = mapOf(
            "DCIM/Camera" to true,
            "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Video" to false,
            "Pictures/Screenshots" to false,
        )
        assertTrue(BackupFolderRuleFilter.isFolderIncluded("dcim/camera/", rules))
        assertFalse(BackupFolderRuleFilter.isFolderIncluded("pictures/screenshots", rules))
        assertFalse(
            BackupFolderRuleFilter.isFolderIncluded(
                "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Video",
                rules,
            ),
        )
    }

    @Test
    fun appliesParentExclusionAndMoreSpecificChildOverride() {
        val rules = mapOf(
            "Pictures" to false,
            "Pictures/Family" to true,
        )
        assertFalse(BackupFolderRuleFilter.isFolderIncluded("Pictures/Memes", rules))
        assertTrue(BackupFolderRuleFilter.isFolderIncluded("Pictures/Family", rules))
        assertTrue(BackupFolderRuleFilter.isFolderIncluded("Pictures/Family/Trip2026", rules))
    }

    @Test
    fun filtersListOfCandidatePathsStrictly() {
        val rules = mapOf(
            "Download" to false,
            "DCIM/Camera" to true,
        )
        val filtered = BackupFolderRuleFilter.filterPaths(
            listOf("DCIM/Camera", "Download", "Download/Invoices", "Movies"),
            rules,
        )
        assertEquals(listOf("DCIM/Camera", "Movies"), filtered)
    }

    @Test
    fun whitelistModeOnlyIncludesExplicitlySelectedFolders() {
        val rules = mapOf(
            "DCIM/Camera" to true,
            "Pictures/Screenshots" to true,
        )
        assertTrue(BackupFolderRuleFilter.isFolderIncluded("DCIM/Camera", rules, onlySelectedMode = true))
        assertTrue(BackupFolderRuleFilter.isFolderIncluded("DCIM/Camera/Burst", rules, onlySelectedMode = true))
        assertFalse(BackupFolderRuleFilter.isFolderIncluded("Download", rules, onlySelectedMode = true))
        assertFalse(BackupFolderRuleFilter.isFolderIncluded("RandomNewApp", rules, onlySelectedMode = true))
    }
}
