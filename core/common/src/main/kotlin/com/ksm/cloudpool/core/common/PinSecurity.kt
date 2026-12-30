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
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }
}
