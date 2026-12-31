package com.example

import com.example.data.security.LocalCipher
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.AEADBadTagException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class LocalCipherTest {

    private fun generateAes256Key(): SecretKey =
        KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test
    fun `encrypt and decrypt round-trip with distinct random IVs per call`() {
        val key = generateAes256Key()
        val plaintext = "private memory photo bytes".toByteArray(Charsets.UTF_8)

        val first = LocalCipher.encrypt(plaintext, key)
        val second = LocalCipher.encrypt(plaintext, key)

        assertTrue(LocalCipher.isEncrypted(first))
        assertTrue(LocalCipher.isEncrypted(second))
        assertFalse(first.contentEquals(second))
        assertArrayEquals(plaintext, LocalCipher.decrypt(first, key))
        assertArrayEquals(plaintext, LocalCipher.decrypt(second, key))
    }

    @Test(expected = AEADBadTagException::class)
    fun `decrypt rejects tampered ciphertext`() {
        val key = generateAes256Key()
        val encrypted = LocalCipher.encrypt("secret".toByteArray(Charsets.UTF_8), key)
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 0x01).toByte()
        LocalCipher.decrypt(encrypted, key)
    }

    @Test(expected = AEADBadTagException::class)
    fun `decrypt rejects wrong key`() {
        val encrypted = LocalCipher.encrypt("secret".toByteArray(Charsets.UTF_8), generateAes256Key())
        LocalCipher.decrypt(encrypted, generateAes256Key())
    }

    @Test
    fun `legacy unencrypted bytes pass through decrypt unchanged`() {
        val legacyJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3)
        assertFalse(LocalCipher.isEncrypted(legacyJpeg))
        assertArrayEquals(legacyJpeg, LocalCipher.decrypt(legacyJpeg, generateAes256Key()))
    }
}
