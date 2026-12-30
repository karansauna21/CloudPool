package com.ksm.cloudpool.core.common

/**
 * Prevents notification spam for account health alerts (low quota & re-auth).
 */
object AlertThrottlePolicy {
    const val DEFAULT_COOLDOWN_MILLIS = 12L * 60L * 60L * 1000L // 12 hours

    fun shouldNotify(
        lastNotifiedAtMillis: Long,
        nowMillis: Long,
        cooldownMillis: Long = DEFAULT_COOLDOWN_MILLIS,
    ): Boolean {
        if (lastNotifiedAtMillis <= 0L) return true
        return (nowMillis - lastNotifiedAtMillis) >= cooldownMillis
    }
}
