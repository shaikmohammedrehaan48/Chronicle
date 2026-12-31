package com.example

import com.example.data.security.DatabaseKeyManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseKeyManagerTest {

    @Test
    fun `generatePassphraseBytes creates unique 256-bit Base64 ASCII passphrases`() {
        val first = DatabaseKeyManager.generatePassphraseBytes()
        val second = DatabaseKeyManager.generatePassphraseBytes()
        assertEquals(44, first.size)
        assertEquals(44, second.size)
        assertFalse(first.contentEquals(second))
        assertTrue(first.all { it in 32..126 })
    }

    @Test
    fun `isPlaintextSqlite distinguishes SQLite 3 headers from encrypted bytes`() {
        val tempDir = File.createTempFile("chronicle_db_hdr_", "").apply { delete(); mkdirs() }
        try {
            val plain = File(tempDir, "plain.db").apply {
                writeBytes("SQLite format 3\u0000more-bytes".toByteArray(Charsets.US_ASCII))
            }
            val encrypted = File(tempDir, "enc.db").apply {
                writeBytes(ByteArray(32) { (it * 7 + 3).toByte() })
            }
            val shortFile = File(tempDir, "short.db").apply {
                writeBytes(byteArrayOf(1, 2, 3))
            }
            val missing = File(tempDir, "missing.db")

            assertTrue(DatabaseKeyManager.isPlaintextSqlite(plain))
            assertFalse(DatabaseKeyManager.isPlaintextSqlite(encrypted))
            assertFalse(DatabaseKeyManager.isPlaintextSqlite(shortFile))
            assertFalse(DatabaseKeyManager.isPlaintextSqlite(missing))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
