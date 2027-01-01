package com.ksm.cloudpool.core.common

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Zero-knowledge Master Recovery Key helper for the Encrypted Vault.
 *
 * - Generates a human-readable 16-char key (`XXXX-XXXX-XXXX-XXXX`) using an
 *   unambiguous alphabet (no 0/O/1/I).
 * - Encrypts (wraps) the user's Vault passphrase with AES-256-GCM using a key
 *   derived from the Recovery Key via PBKDF2WithHmacSHA256 + random salt & IV.
 * - Neither the plaintext passphrase nor the plaintext recovery key is ever saved to disk.
 */
object VaultRecoveryKey {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val RAW_LENGTH = 16
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val KEY_BITS = 256
    private const val ITERATIONS = 100_000
    private const val MAGIC_PREFIX = "CVRK1:"

    fun generateKey(random: SecureRandom = SecureRandom()): String {
        val chars = CharArray(RAW_LENGTH) {
            ALPHABET[random.nextInt(ALPHABET.length)]
        }
        return chars.concatToString().chunked(4).joinToString("-")
    }

    fun normalizeKey(raw: String): String =
        raw.trim().uppercase().filter { it.isLetterOrDigit() }

    fun wrapPassphrase(
        vaultPassphrase: String,
        recoveryKey: String,
    ): String {
        val normKey = normalizeKey(recoveryKey)
        require(vaultPassphrase.length >= 6) { "Vault passphrase must be at least 6 characters." }
        require(normKey.length >= 12) { "Recovery key is too short." }

        val rng = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(rng::nextBytes)
        val iv = ByteArray(IV_BYTES).also(rng::nextBytes)
        val secretKey = deriveAesKey(normKey, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(vaultPassphrase.toByteArray(Charsets.UTF_8))

        val enc = Base64.getEncoder()
        return "$MAGIC_PREFIX${enc.encodeToString(salt)}:${enc.encodeToString(iv)}:${enc.encodeToString(ciphertext)}"
    }

    /**
     * Decrypts the stored recovery blob back into the original Vault passphrase so all
     * existing encrypted Drive files remain readable without re-uploading a single byte.
     */
    fun unwrapPassphrase(
        wrappedBlob: String?,
        recoveryKey: String,
    ): String {
        require(!wrappedBlob.isNullOrBlank() && wrappedBlob.startsWith(MAGIC_PREFIX)) {
            "No valid Vault Recovery Key configured."
        }
        val normKey = normalizeKey(recoveryKey)
        require(normKey.length >= 12) { "Enter your full Recovery Key (XXXX-XXXX-XXXX-XXXX)." }

        val parts = wrappedBlob.removePrefix(MAGIC_PREFIX).split(':')
        require(parts.size == 3) { "Corrupted recovery data." }

        val dec = Base64.getDecoder()
        val salt = dec.decode(parts[0])
        val iv = dec.decode(parts[1])
        val ciphertext = dec.decode(parts[2])
        val secretKey = deriveAesKey(normKey, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    private fun deriveAesKey(normalizedKey: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(normalizedKey.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val keyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }
}
