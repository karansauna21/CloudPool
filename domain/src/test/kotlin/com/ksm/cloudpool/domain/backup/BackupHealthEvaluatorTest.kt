package com.ksm.cloudpool.domain.backup

import com.ksm.cloudpool.domain.model.BackupReceipt
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupHealthEvaluatorTest {

    private fun receipt(md5: String, email: String, fileId: String, verified: Boolean = true) = BackupReceipt(
        md5Hash = md5,
        sizeBytes = 1024L,
        driveAccountEmail = email,
        driveFileId = fileId,
        folderName = "Images",
        displayName = "$fileId.jpg",
        mimeType = "image/jpeg",
        localUri = "content://media/$fileId",
        backedUpAt = 100L,
        verifiedOnDrive = verified,
    )

    @Test
    fun detectsMissingOnSyncedDrivesAndSkipsDisconnectedAccounts() {
        val receipts = listOf(
            receipt("m1", "a@gmail.com", "ok1"),
            receipt("m2", "a@gmail.com", "deleted1"),
            receipt("m3", "offline@gmail.com", "saved_on_offline"),
            receipt("m4", "a@gmail.com", "unv", verified = false),
        )
        val liveKeys = setOf("a@gmail.com_ok1")
        val synced = setOf("a@gmail.com")

        val report = BackupHealthEvaluator.evaluate(receipts, liveKeys, synced)
        assertEquals(4, report.totalReceipts)
        assertEquals(2, report.healthyCount) // ok1 + offline (not falsely flagged!)
        assertEquals(listOf("deleted1"), report.missingReceipts.map { it.driveFileId })
        assertEquals(listOf("unv"), report.unverifiedReceipts.map { it.driveFileId })
        assertEquals(setOf("offline@gmail.com"), report.connectedAccountsSkipped)
        assertEquals(50, report.healthPercent)
    }
}
