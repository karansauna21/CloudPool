package com.ksm.cloudpool.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.AEADBadTagException

class MasterIndexCryptoTest {

    @Test
    fun encryptAndDecryptRoundTrip() {
        val json = """{"version":1,"entries":[{"md5":"abc","size":123,"email":"a@gmail.com"}]}"""
        val encrypted1 = MasterIndexCrypto.encrypt(json, "strong-pass-123")
        val encrypted2 = MasterIndexCrypto.encrypt(json, "strong-pass-123")

        assertTrue(MasterIndexCrypto.isEncrypted(encrypted1))
        assertFalse(MasterIndexCrypto.isEncrypted(json))
        // Different random salt/IV per encryption
        assertTrue(encrypted1 != encrypted2)
        assertEquals(json, MasterIndexCrypto.decrypt(encrypted1, "strong-pass-123"))
        assertEquals(json, MasterIndexCrypto.decrypt(encrypted2, "strong-pass-123"))
    }

    @Test(expected = AEADBadTagException::class)
    fun wrongPassphraseFailsCleanly() {
        val encrypted = MasterIndexCrypto.encrypt("secret-index", "correct-pass")
        MasterIndexCrypto.decrypt(encrypted, "wrong-pass")
    }

    @Test
    fun plainJsonPassesThroughDecrypt() {
        val plain = """{"version":1,"entries":[]}"""
        assertEquals(plain, MasterIndexCrypto.decrypt(plain, ""))
    }
}
