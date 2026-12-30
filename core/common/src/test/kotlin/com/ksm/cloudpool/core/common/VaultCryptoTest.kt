package com.ksm.cloudpool.core.common

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException

class VaultCryptoTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun streamingEncryptDecryptRoundTripMultiChunk() {
        // Larger than 64 KB buffer to exercise true multi-chunk streaming.
        val original = ByteArray(150 * 1024) { idx -> (idx % 251).toByte() }
        val encryptedOut = ByteArrayOutputStream()
        val decryptedOut = ByteArrayOutputStream()

        val encCount = VaultCrypto.encryptStream(
            input = ByteArrayInputStream(original),
            output = encryptedOut,
            passphrase = "my-vault-passphrase!",
        )
        assertEquals(original.size.toLong(), encCount)

        val encryptedBytes = encryptedOut.toByteArray()
        assertTrue(encryptedBytes.size > original.size)

        val decCount = VaultCrypto.decryptStream(
            input = ByteArrayInputStream(encryptedBytes),
            output = decryptedOut,
            passphrase = "my-vault-passphrase!",
        )
        assertEquals(original.size.toLong(), decCount)
        assertArrayEquals(original, decryptedOut.toByteArray())
    }

    @Test
    fun wrongPassphraseOrTamperingFailsAuthentication() {
        val original = "Top secret ID scan".toByteArray(Charsets.UTF_8)
        val encryptedOut = ByteArrayOutputStream()
        VaultCrypto.encryptStream(ByteArrayInputStream(original), encryptedOut, "correct-pass")
        val cipherBytes = encryptedOut.toByteArray()

        val wrongPassFailed = runCatching {
            VaultCrypto.decryptStream(ByteArrayInputStream(cipherBytes), ByteArrayOutputStream(), "wrong-pass")
        }.isFailure
        assertTrue(wrongPassFailed)

        val tampered = cipherBytes.copyOf()
        tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0xFF).toByte()
        val tamperedFailed = runCatching {
            VaultCrypto.decryptStream(ByteArrayInputStream(tampered), ByteArrayOutputStream(), "correct-pass")
        }.isFailure
        assertTrue(tamperedFailed)
    }

    @Test
    fun obfuscatedFileNameAndSecureWipe() {
        val name1 = VaultCrypto.obfuscateFileName()
        val name2 = VaultCrypto.obfuscateFileName()
        assertTrue(name1.startsWith("vault_") && name1.endsWith(".enc"))
        assertFalse(name1 == name2)

        val tempFile = tempFolder.newFile("decrypted_secret.tmp")
        tempFile.writeText("sensitive-data")
        assertTrue(tempFile.exists())
        VaultCrypto.secureWipeFile(tempFile)
        assertFalse(tempFile.exists())
    }

    @Test
    fun rejectsCorruptedHeaderAndEmptyPassphrase() {
        val garbage = "NOT_A_VAULT_FILE_12345".toByteArray(Charsets.UTF_8)
        val badHeaderFailed = runCatching {
            VaultCrypto.decryptStream(ByteArrayInputStream(garbage), ByteArrayOutputStream(), "pass")
        }.isFailure
        assertTrue(badHeaderFailed)

        val emptyPassFailed = runCatching {
            VaultCrypto.encryptStream(ByteArrayInputStream(garbage), ByteArrayOutputStream(), "")
        }.isFailure
        assertTrue(emptyPassFailed)
    }
}
