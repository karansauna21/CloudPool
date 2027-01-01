package com.ksm.cloudpool.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultRecoveryKeyTest {

    @Test
    fun generatesReadableGroupedKeyWithUnambiguousAlphabet() {
        val key = VaultRecoveryKey.generateKey()
        assertTrue(Regex("""^[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}$""").matches(key))
        assertFalse(key.contains('0'))
        assertFalse(key.contains('O'))
        assertFalse(key.contains('1'))
        assertFalse(key.contains('I'))
    }

    @Test
    fun wrapsAndUnwrapsPassphraseIgnoringDashesAndCase() {
        val key = VaultRecoveryKey.generateKey()
        val wrapped = VaultRecoveryKey.wrapPassphrase("my-vault-secret!", key)
        assertFalse(wrapped.contains("my-vault-secret!"))
        assertEquals("my-vault-secret!", VaultRecoveryKey.unwrapPassphrase(wrapped, key.lowercase().replace("-", " ")))
    }

    @Test
    fun wrongRecoveryKeyFailsAuthentication() {
        val key1 = VaultRecoveryKey.generateKey()
        val key2 = VaultRecoveryKey.generateKey()
        val wrapped = VaultRecoveryKey.wrapPassphrase("my-vault-secret!", key1)
        val failed = runCatching { VaultRecoveryKey.unwrapPassphrase(wrapped, key2) }.isFailure
        assertTrue(failed)
    }

    @Test
    fun pinAttemptThrottleLocksAfterFiveFailuresForThirtySeconds() {
        assertEquals(0L, PinAttemptThrottle.nextLockoutUntilMillis(4, 1_000L))
        assertEquals(31_000L, PinAttemptThrottle.nextLockoutUntilMillis(5, 1_000L))
        assertEquals(30, PinAttemptThrottle.remainingCooldownSeconds(31_000L, 1_000L))
        assertEquals(1, PinAttemptThrottle.remainingCooldownSeconds(31_000L, 30_500L))
        assertEquals(0, PinAttemptThrottle.remainingCooldownSeconds(31_000L, 31_000L))
    }
}
