package com.ksm.cloudpool.domain.backup

import com.ksm.cloudpool.domain.model.AutoBackupSchedule
import com.ksm.cloudpool.domain.model.BackupFolderRule
import com.ksm.cloudpool.domain.model.BackupPreferences
import com.ksm.cloudpool.domain.model.BackupReceipt
import com.ksm.cloudpool.domain.model.BackupSummary
import com.ksm.cloudpool.domain.repository.BackupRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GlobalDedupCheckerTest {

    private class FakeBackupRepository : BackupRepository {
        private val receipts = LinkedHashMap<Pair<String, Long>, BackupReceipt>()
        private val rules = LinkedHashMap<String, BackupFolderRule>()
        private val prefs = MutableStateFlow(BackupPreferences())

        override fun observeReceipts(limit: Int): Flow<List<BackupReceipt>> = flowOf(receipts.values.toList())
        override fun observeSummary(): Flow<BackupSummary> = flowOf(BackupSummary())
        override fun observePreferences(): Flow<BackupPreferences> = prefs
        override fun observeFolderRules(): Flow<List<BackupFolderRule>> = flowOf(rules.values.toList())
        override suspend fun getFolderRules(): List<BackupFolderRule> = rules.values.toList()
        override suspend fun upsertFolderRule(rule: BackupFolderRule) { rules[rule.folderKey] = rule }
        override suspend fun upsertFolderRules(rules: List<BackupFolderRule>) {
            rules.forEach { this.rules[it.folderKey] = it }
        }
        override suspend fun deleteFolderRule(folderKey: String) { rules.remove(folderKey) }
        override suspend fun setWifiOnly(enabled: Boolean) { prefs.value = prefs.value.copy(wifiOnly = enabled) }
        override suspend fun setOnlySelectedFolders(enabled: Boolean) {
            prefs.value = prefs.value.copy(onlySelectedFolders = enabled)
        }
        override suspend fun setSkipVideosOnMobileData(enabled: Boolean) {
            prefs.value = prefs.value.copy(skipVideosOnMobileData = enabled)
        }
        override suspend fun setRequireCharging(enabled: Boolean) { prefs.value = prefs.value.copy(requireCharging = enabled) }
        override suspend fun setAutoBackupSchedule(schedule: AutoBackupSchedule) {
            prefs.value = prefs.value.copy(autoBackupSchedule = schedule)
        }
        override suspend fun recordAutoBackupRun(completedAt: Long, nextScheduledAt: Long) {
            prefs.value = prefs.value.copy(lastAutoBackupAt = completedAt, nextAutoBackupAt = nextScheduledAt)
        }

        override suspend fun findReceipt(md5Hash: String, sizeBytes: Long): BackupReceipt? =
            receipts[md5Hash to sizeBytes]

        override suspend fun findReceiptByDriveFile(accountEmail: String, driveFileId: String): BackupReceipt? =
            receipts.values.firstOrNull { it.driveAccountEmail == accountEmail && it.driveFileId == driveFileId }

        override suspend fun getAllVerifiedReceipts(): List<BackupReceipt> =
            receipts.values.filter { it.verifiedOnDrive }

        override suspend fun saveReceipt(receipt: BackupReceipt) {
            receipts[receipt.md5Hash to receipt.sizeBytes] = receipt
        }

        override suspend fun clearReceiptsForAccount(accountEmail: String) {
            receipts.entries.removeAll { it.value.driveAccountEmail == accountEmail }
        }

        override suspend fun deleteReceipt(md5Hash: String, sizeBytes: Long) {
            receipts.remove(md5Hash to sizeBytes)
        }
    }

    @Test
    fun photoVerifiedOnAccount1IsSkippedForAccount2AndAccount3() = runTest {
        val repo = FakeBackupRepository()
        val dedup = GlobalDedupChecker(repo)

        val photo1Md5 = "d41d8cd98f00b204e9800998ecf8427e"
        val photo1Size = 2_450_000L

        // Initially not backed up anywhere
        assertNull(dedup.findExistingVerifiedCopy(photo1Md5, photo1Size))

        // Verified on Drive 1
        repo.saveReceipt(
            BackupReceipt(
                md5Hash = photo1Md5,
                sizeBytes = photo1Size,
                driveAccountEmail = "account1@gmail.com",
                driveFileId = "drive-id-1",
                folderName = "Images",
                displayName = "photo1.jpg",
                mimeType = "image/jpeg",
                localUri = "content://media/external/images/1",
                backedUpAt = 1_000L,
                verifiedOnDrive = true,
            ),
        )

        // When Drive 2 or Drive 3 checks the exact same MD5 + size, it MUST skip
        val found = dedup.findExistingVerifiedCopy(photo1Md5, photo1Size)
        assertNotNull(found)
        assertEquals("account1@gmail.com", found?.driveAccountEmail)

        // Different size or MD5 is NOT skipped
        assertNull(dedup.findExistingVerifiedCopy(photo1Md5, photo1Size + 1L))
        assertNull(dedup.findExistingVerifiedCopy("0123456789abcdef0123456789abcdef", photo1Size))
    }

    @Test
    fun unverifiedReceiptIsNotSkipped() = runTest {
        val repo = FakeBackupRepository()
        val dedup = GlobalDedupChecker(repo)

        repo.saveReceipt(
            BackupReceipt(
                md5Hash = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
                sizeBytes = 500L,
                driveAccountEmail = "account1@gmail.com",
                driveFileId = "id-temp",
                folderName = "Images",
                displayName = "partial.jpg",
                mimeType = "image/jpeg",
                localUri = "content://media/2",
                backedUpAt = 100L,
                verifiedOnDrive = false,
            ),
        )

        assertNull(dedup.findExistingVerifiedCopy("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", 500L))
    }
}
