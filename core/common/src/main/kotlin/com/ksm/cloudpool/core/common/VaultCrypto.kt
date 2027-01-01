package com.ksm.cloudpool.core.common

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Streaming client-side AES-256-GCM encryption/decryption for CloudPool Vault.
 *
 * File format:
 *   [4 bytes magic "CPV1"] [16 bytes random salt] [12 bytes random IV] [AES-256-GCM ciphertext + 128-bit tag]
 *
 * Uses streaming CipherInputStream / CipherOutputStream (64 KB buffer) so large videos
 * never get loaded entirely into RAM.
 */
object VaultCrypto {
    private val MAGIC = byteArrayOf('C'.code.toByte(), 'P'.code.toByte(), 'V'.code.toByte(), '1'.code.toByte())
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 120_000
    private const val BUFFER_BYTES = 64 * 1024

    fun encryptStream(
        input: InputStream,
        output: OutputStream,
        passphrase: String,
    ): Long {
        require(passphrase.isNotBlank()) { "Vault passphrase must not be blank." }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)

        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))

        output.write(MAGIC)
        output.write(salt)
        output.write(iv)

        var plainBytes = 0L
        CipherOutputStream(output, cipher).use { cipherOut ->
            val buf = ByteArray(BUFFER_BYTES)
            while (true) {
                val read = input.read(buf)
                if (read == -1) break
                cipherOut.write(buf, 0, read)
                plainBytes += read
            }
        }
        return plainBytes
    }

    fun decryptStream(
        input: InputStream,
        output: OutputStream,
        passphrase: String,
    ): Long {
        require(passphrase.isNotBlank()) { "Vault passphrase is required." }

        val magic = ByteArray(MAGIC.size)
        readFully(input, magic)
        require(magic.contentEquals(MAGIC)) { "Invalid CloudPool Vault file header." }

        val salt = ByteArray(SALT_BYTES)
        readFully(input, salt)

        val iv = ByteArray(IV_BYTES)
        readFully(input, iv)

        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))

        var written = 0L
        CipherInputStream(input, cipher).use { cipherIn ->
            val buf = ByteArray(BUFFER_BYTES)
            while (true) {
                val read = cipherIn.read(buf)
                if (read == -1) break
                output.write(buf, 0, read)
                written += read
            }
        }
        return written
    }

    /**
     * Generates a generic obfuscated Drive filename so original file names (e.g. "passport.pdf")
     * are never exposed on Google Drive.
     */
    fun obfuscateFileName(): String =
        "vault_${UUID.randomUUID().toString().replace("-", "").take(16)}.enc"

    /**
     * Overwrites a temporary decrypted file with zeros (capped for very large files) and deletes it.
     */
    fun secureWipeFile(file: File?) {
        if (file == null || !file.exists()) return
        runCatching {
            val length = file.length()
            if (length in 1L..(16L * 1024L * 1024L)) {
                val zeros = ByteArray(minOf(length.toInt(), BUFFER_BYTES))
                RandomAccessFile(file, "rws").use { raf ->
                    raf.seek(0L)
                    var remaining = length
                    while (remaining > 0L) {
                        val chunk = minOf(remaining, zeros.size.toLong()).toInt()
                        raf.write(zeros, 0, chunk)
                        remaining -= chunk
                    }
                }
            }
        }
        runCatching { file.delete() }
    }

    private fun readFully(input: InputStream, target: ByteArray) {
        var offset = 0
        while (offset < target.size) {
            val read = input.read(target, offset, target.size - offset)
            if (read == -1) throw IllegalArgumentException("Unexpected end of encrypted Vault stream.")
            offset += read
        }
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val chars = passphrase.toCharArray()
        val spec = PBEKeySpec(chars, salt, PBKDF2_ITERATIONS, KEY_BITS)
        var encoded: ByteArray? = null
        return try {
            encoded = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            SecretKeySpec(encoded, "AES")
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
            encoded?.fill(0)
        }
    }
}
