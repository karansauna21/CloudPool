package com.ksm.cloudpool.core.common

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Pure Kotlin PIN hashing & verification using PBKDF2WithHmacSHA256 + random salt
 * and constant-time comparison. Plaintext PINs are never persisted.
 */
object PinSecurity {
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256
    private const val ITERATIONS = 100_000

    fun hashPin(pin: String, saltOverride: ByteArray? = null): String {
        require(pin.length >= 4) { "PIN must be at least 4 digits." }
        val salt = saltOverride ?: ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = derive(pin, salt)
        val enc = Base64.getEncoder()
        return "${enc.encodeToString(salt)}:${enc.encodeToString(hash)}"
    }

    fun verifyPin(pin: String, storedHash: String?): Boolean {
        if (pin.isBlank() || storedHash.isNullOrBlank()) return false
        val parts = storedHash.split(':')
        if (parts.size != 2) return false
        return runCatching {
            val dec = Base64.getDecoder()
            val salt = dec.decode(parts[0])
            val expected = dec.decode(parts[1])
            if (salt.size != SALT_BYTES || expected.size != KEY_BITS / 8) return@runCatching false
            val actual = derive(pin, salt)
            MessageDigest.isEqual(expected, actual)
        }.getOrDefault(false)
    }

    fun shouldRelock(
        appLockEnabled: Boolean,
        backgroundedAtMillis: Long,
        nowMillis: Long,
        timeoutMillis: Long,
        relockImmediatelyOnBackground: Boolean,
    ): Boolean {
        if (!appLockEnabled || backgroundedAtMillis <= 0L) return false
        if (relockImmediatelyOnBackground || timeoutMillis <= 0L) return true
        return (nowMillis - backgroundedAtMillis) >= timeoutMillis
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val chars = pin.toCharArray()
        val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }
}

/**
 * Pure Kotlin PIN brute-force cooldown policy (5 consecutive failed attempts -> 30s lock).
 */
object PinAttemptThrottle {
    const val MAX_FREE_ATTEMPTS = 5
    const val COOLDOWN_MILLIS = 30_000L

    fun nextLockoutUntilMillis(
        failedAttemptsAfterMiss: Int,
        nowMillis: Long,
    ): Long = if (failedAttemptsAfterMiss >= MAX_FREE_ATTEMPTS) {
        nowMillis + COOLDOWN_MILLIS
    } else {
        0L
    }

    fun remainingCooldownSeconds(
        lockedUntilMillis: Long,
        nowMillis: Long,
    ): Int {
        val remaining = lockedUntilMillis - nowMillis
        if (remaining <= 0L) return 0
        val seconds = if (remaining > Long.MAX_VALUE - 999L) Long.MAX_VALUE / 1000L else (remaining + 999L) / 1000L
        return seconds.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }
}
