package com.ksm.cloudpool.domain.backup

import com.ksm.cloudpool.domain.model.DriveAccount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupAccountPoolTest {

    @Test
    fun failsOverFromAccount1ToAccount2OnQuotaExceededAndStopsWhenAllFull() {
        val acc1 = DriveAccount(
            email = "acc1@gmail.com",
            displayName = "Acc 1",
            totalBytes = 15_000L,
            usedBytes = 14_000L,
            isActive = true,
        )
        val acc2 = DriveAccount(
            email = "acc2@gmail.com",
            displayName = "Acc 2",
            totalBytes = 15_000L,
            usedBytes = 2_000L,
            isActive = false,
        )
        val acc3 = DriveAccount(
            email = "acc3@gmail.com",
            displayName = "Acc 3",
            totalBytes = 15_000L,
            usedBytes = 10_000L,
            isActive = false,
        )

        val pool = BackupAccountPool(listOf(acc3, acc1, acc2))

        // Active account picked first when it has space
        assertEquals("acc1@gmail.com", pool.selectNextAccount(500L)?.email)

        // Simulate HTTP 403 storageQuotaExceeded on Account 1
        assertTrue(
            BackupAccountPool.isQuotaExceededError(
                httpCode = 403,
                reason = "storageQuotaExceeded",
                message = "The user's Drive storage quota has been exceeded.",
            ),
        )
        pool.markQuotaExceeded("acc1@gmail.com")

        // Automatically switches to Account 2 (largest free space: 13,000 > 5,000)
        assertEquals("acc2@gmail.com", pool.selectNextAccount(500L)?.email)

        // Exhaust Account 2 -> switches to Account 3
        pool.markQuotaExceeded("acc2@gmail.com")
        assertEquals("acc3@gmail.com", pool.selectNextAccount(500L)?.email)

        // Exhaust Account 3 -> stops gracefully with allExhaustedByQuota() == true
        pool.markQuotaExceeded("acc3@gmail.com")
        assertNull(pool.selectNextAccount(500L))
        assertTrue(pool.allExhaustedByQuota())
        assertFalse(pool.hasAnyAvailableAccount())
    }

    @Test
    fun distinguishesRateLimitFromQuotaExceeded() {
        assertFalse(
            BackupAccountPool.isQuotaExceededError(
                httpCode = 429,
                reason = "rateLimitExceeded",
                message = "Too many requests",
            ),
        )
        assertFalse(
            BackupAccountPool.isQuotaExceededError(
                httpCode = 403,
                reason = "userRateLimitExceeded",
                message = "User rate limit exceeded.",
            ),
        )
        assertTrue(
            BackupAccountPool.isQuotaExceededError(
                httpCode = 507,
                reason = null,
                message = "Insufficient storage",
            ),
        )
    }
}
