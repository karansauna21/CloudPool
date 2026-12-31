package com.ksm.cloudpool.domain.rebalance

import com.ksm.cloudpool.domain.model.DriveAccount
import com.ksm.cloudpool.domain.model.DriveFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DriveRebalancerPlannerTest {

    private val full = DriveAccount(email = "full@gmail.com", displayName = "Full", totalBytes = 15_000L, usedBytes = 14_500L, isActive = true)
    private val mid = DriveAccount(email = "mid@gmail.com", displayName = "Mid", totalBytes = 15_000L, usedBytes = 10_000L)
    private val empty = DriveAccount(email = "empty@gmail.com", displayName = "Empty", totalBytes = 15_000L, usedBytes = 1_000L)
    private val reauth = DriveAccount(email = "reauth@gmail.com", displayName = "Reauth", totalBytes = 50_000L, usedBytes = 0L, needsReauth = true)

    private fun file(id: String, email: String, size: Long, folder: Boolean = false) = DriveFile(
        id = id,
        accountEmail = email,
        name = "$id.bin",
        mimeType = if (folder) "application/vnd.google-apps.folder" else "application/octet-stream",
        sizeBytes = size,
        modifiedTimeMillis = 100L,
        thumbnailUrl = null,
        parentId = "root",
        webViewLink = null,
        isTrashed = false,
    )

    @Test
    fun picksLargestHealthyOtherDriveWithEnoughSpace() {
        val bigFile = file("big", "full@gmail.com", 4_000L)
        val target = DriveRebalancerPlanner.suggestTargetAccount(bigFile, listOf(full, mid, empty, reauth))
        assertEquals("empty@gmail.com", target?.email)

        val tooBig = file("huge", "full@gmail.com", 20_000L)
        assertNull(DriveRebalancerPlanner.suggestTargetAccount(tooBig, listOf(full, mid, empty, reauth)))
    }

    @Test
    fun findsLargestNonFolderFilesDescending() {
        val files = listOf(
            file("small", "full@gmail.com", 100L),
            file("folder", "full@gmail.com", 99_999L, folder = true),
            file("big", "full@gmail.com", 8_000L),
            file("medium", "mid@gmail.com", 2_000L),
        )
        val suggestions = DriveRebalancerPlanner.buildSuggestions(files, listOf(full, mid, empty))
        assertEquals(listOf("big", "medium", "small"), suggestions.map { it.file.id })
    }
}
