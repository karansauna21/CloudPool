package com.ksm.cloudpool.core.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinSecurityTest {

    @Test
    fun hashesAndVerifiesPinWithRandomSalt() {
        val h1 = PinSecurity.hashPin("4829")
        val h2 = PinSecurity.hashPin("4829")

        assertNotEquals("4829", h1)
        assertNotEquals(h1, h2)
        assertTrue(PinSecurity.verifyPin("4829", h1))
        assertTrue(PinSecurity.verifyPin("4829", h2))
        assertFalse(PinSecurity.verifyPin("1234", h1))
        assertFalse(PinSecurity.verifyPin("", h1))
    }

    @Test
    fun respectsLockTimeouts() {
        val t0 = 10_000L
        assertFalse(PinSecurity.shouldRelock(false, t0, t0 + 999_999L, 0L, true))
        assertTrue(PinSecurity.shouldRelock(true, t0, t0 + 10L, 0L, true))
        assertFalse(PinSecurity.shouldRelock(true, t0, t0 + 30_000L, 60_000L, false))
        assertTrue(PinSecurity.shouldRelock(true, t0, t0 + 60_000L, 60_000L, false))
    }
}
