package com.ksm.cloudpool.core.common

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pure Kotlin AES-256-GCM + PBKDF2WithHmacSHA256 helper for optional passphrase
 * encryption of CloudPool's Master Index JSON stored on Google Drive.
 */
object MasterIndexCrypto {
    private const val HEADER = "CLOUDPOOL_ENC_V1:"
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 120_000

    fun isEncrypted(payload: String): Boolean = payload.startsWith(HEADER)

    fun encrypt(plainText: String, passphrase: String): String {
        require(passphrase.isNotBlank()) { "Passphrase must not be blank." }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)

        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))

        val encoder = Base64.getEncoder()
        return buildString {
            append(HEADER)
            append(encoder.encodeToString(salt))
            append(':')
            append(encoder.encodeToString(iv))
            append(':')
            append(encoder.encodeToString(cipherBytes))
        }
    }

    fun decrypt(payload: String, passphrase: String): String {
        if (!isEncrypted(payload)) return payload
        require(passphrase.isNotBlank()) { "Passphrase is required to decrypt this index." }

        val parts = payload.removePrefix(HEADER).split(':')
        require(parts.size == 3) { "Corrupted encrypted index format." }

        val decoder = Base64.getDecoder()
        val salt = decoder.decode(parts[0])
        val iv = decoder.decode(parts[1])
        val cipherBytes = decoder.decode(parts[2])

        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val plainBytes = cipher.doFinal(cipherBytes)
        return String(plainBytes, Charsets.UTF_8)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }
}
