package com.ksm.cloudpool.core.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertThrottlePolicyTest {

    @Test
    fun throttlesDuplicateAlertsWithinCooldown() {
        val cooldown = 12L * 60L * 60L * 1000L
        val t0 = 1_000_000L

        assertTrue(AlertThrottlePolicy.shouldNotify(0L, t0, cooldown))
        assertFalse(AlertThrottlePolicy.shouldNotify(t0, t0 + 60_000L, cooldown))
        assertFalse(AlertThrottlePolicy.shouldNotify(t0, t0 + cooldown - 1L, cooldown))
        assertTrue(AlertThrottlePolicy.shouldNotify(t0, t0 + cooldown, cooldown))
    }
}
