package com.example

import com.example.data.backup.EncryptedZipEnvelope
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.security.GeneralSecurityException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EncryptedZipEnvelopeTest {

    @Test
    fun `encryptBytes and decryptBytes round-trip payload cleanly`() {
        val original = "PK\u0003\u0004synthetic-chronicle-zip-payload-1234567890".toByteArray(Charsets.UTF_8)
        val encrypted = EncryptedZipEnvelope.encryptBytes(original, "correct-horse-battery")

        assertTrue(EncryptedZipEnvelope.isEncryptedHeader(encrypted))
        assertTrue(EncryptedZipEnvelope.isEncryptedStream(ByteArrayInputStream(encrypted)))

        val decrypted = EncryptedZipEnvelope.decryptBytes(encrypted, "correct-horse-battery")
        assertArrayEquals(original, decrypted)
    }

    @Test
    fun `plain ZIP header is not detected as encrypted`() {
        val plainZip = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x00, 0x00, 0x08, 0x00)
        assertFalse(EncryptedZipEnvelope.isEncryptedHeader(plainZip))
        assertFalse(EncryptedZipEnvelope.isEncryptedStream(ByteArrayInputStream(plainZip)))
    }

    @Test(expected = GeneralSecurityException::class)
    fun `wrong passphrase fails GCM authentication`() {
        val encrypted = EncryptedZipEnvelope.encryptBytes("secret-journal".toByteArray(), "right-pass-99")
        EncryptedZipEnvelope.decryptBytes(encrypted, "wrong-pass-99")
    }

    @Test(expected = GeneralSecurityException::class)
    fun `tampered ciphertext byte fails GCM authentication`() {
        val encrypted = EncryptedZipEnvelope.encryptBytes("secret-journal".toByteArray(), "right-pass-99")
        encrypted[encrypted.lastIndex] = (encrypted[encrypted.lastIndex].toInt() xor 0xFF).toByte()
        EncryptedZipEnvelope.decryptBytes(encrypted, "right-pass-99")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `short passphrase is rejected`() {
        EncryptedZipEnvelope.encryptBytes("secret".toByteArray(), "12345")
    }
}
