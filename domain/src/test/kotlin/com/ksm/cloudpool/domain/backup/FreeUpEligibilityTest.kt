package com.ksm.cloudpool.domain.backup

import com.ksm.cloudpool.domain.model.BackupReceipt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeUpEligibilityTest {

    private fun receipt(
        md5: String = "d41d8cd98f00b204e9800998ecf8427e",
        size: Long = 2_048L,
        email: String = "drive1@gmail.com",
        fileId: String = "drive-file-123",
        localUri: String = "content://media/external/images/media/42",
        verified: Boolean = true,
    ) = BackupReceipt(
        md5Hash = md5,
        sizeBytes = size,
        driveAccountEmail = email,
        driveFileId = fileId,
        folderName = "Images",
        displayName = "photo.jpg",
        mimeType = "image/jpeg",
        localUri = localUri,
        backedUpAt = 1_700_000_000_000L,
        verifiedOnDrive = verified,
    )

    @Test
    fun allowsOnlyFullyVerifiedExistingReceipt() {
        assertTrue(FreeUpEligibility.isEligibleForLocalRemoval(receipt(), localFileExists = true))
    }

    @Test
    fun neverMarksUnverifiedOrIncompleteReceiptsForDeletion() {
        assertFalse(FreeUpEligibility.isEligibleForLocalRemoval(receipt(verified = false), localFileExists = true))
        assertFalse(FreeUpEligibility.isEligibleForLocalRemoval(receipt(md5 = ""), localFileExists = true))
        assertFalse(FreeUpEligibility.isEligibleForLocalRemoval(receipt(size = 0L), localFileExists = true))
        assertFalse(FreeUpEligibility.isEligibleForLocalRemoval(receipt(fileId = " "), localFileExists = true))
        assertFalse(FreeUpEligibility.isEligibleForLocalRemoval(receipt(email = ""), localFileExists = true))
        assertFalse(FreeUpEligibility.isEligibleForLocalRemoval(receipt(localUri = ""), localFileExists = true))
        assertFalse(FreeUpEligibility.isEligibleForLocalRemoval(receipt(), localFileExists = false))
    }

    @Test
    fun rejectsLocalFileWhenSizeNoLongerMatchesReceipt() {
        assertFalse(
            FreeUpEligibility.isEligibleForLocalRemoval(
                receipt = receipt(size = 2_048L),
                localFileExists = true,
                localFileSizeBytes = 4_096L,
            ),
        )
    }

    @Test
    fun filterEligibleKeepsOnlySafeUniqueLocalUris() {
        val good = receipt(localUri = "content://media/1", size = 100L)
        val duplicateUri = receipt(localUri = "content://media/1", size = 100L, fileId = "other")
        val unverified = receipt(localUri = "content://media/2", verified = false)
        val missingDriveId = receipt(localUri = "content://media/3", fileId = "")
        val deletedLocally = receipt(localUri = "content://media/4")

        val eligible = FreeUpEligibility.filterEligible(
            receipts = listOf(good, duplicateUri, unverified, missingDriveId, deletedLocally),
            localFileExists = { uri -> uri != "content://media/4" },
        )

        assertEquals(listOf(good), eligible)
    }
}
