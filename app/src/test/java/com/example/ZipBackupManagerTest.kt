package com.example

import com.example.data.backup.ZipBackupManager
import com.example.data.local.CategoryEntity
import com.example.data.local.JournalEntryEntity
import com.example.data.model.EntryType
import com.example.data.model.JournalEntryWithDetails
import com.example.data.security.LocalCipher
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.crypto.KeyGenerator

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ZipBackupManagerTest {

    @Test
    fun `exportZip and extractZip round-trip entry metadata and encrypted-at-rest photo bytes`() {
        val tempRoot = File.createTempFile("chronicle_zip_test_", "").apply { delete(); mkdirs() }
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val sourcePhoto = File(tempRoot, "memory.enc")
        val photoBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1, 2, 3, 4, 5)
        sourcePhoto.writeBytes(LocalCipher.encrypt(photoBytes, key))
        val restoreDir = File(tempRoot, "restored")

        try {
            val cat = CategoryEntity(id = 1, name = "Travel", colorHex = 0xFF0E9AA7, isBuiltIn = false)
            val entry = JournalEntryEntity(
                id = 7,
                dateEpochDay = 20810,
                type = EntryType.MEMORY,
                title = "Sunset walk",
                body = "Near the lake",
                categoryId = 1,
                attachmentPath = sourcePhoto.absolutePath
            )
            val zipBytes = ByteArrayOutputStream().also { out ->
                ZipBackupManager.exportZip(
                    outputStream = out,
                    categories = listOf(cat),
                    entries = listOf(JournalEntryWithDetails(entry, cat, emptyList())),
                    themeId = "COZY_PAPER",
                    weekStartsOnMonday = true,
                    hapticsEnabled = true,
                    readPhotoBytes = { f -> LocalCipher.decrypt(f.readBytes(), key) }
                )
            }.toByteArray()

            val extracted = ZipBackupManager.extractZip(
                inputStream = ByteArrayInputStream(zipBytes),
                attachmentsDir = restoreDir,
                writePhotoBytes = { bytes, dest -> dest.writeBytes(LocalCipher.encrypt(bytes, key)) }
            )
            assertEquals(1, extracted.payload.entries.size)
            val restoredPath = extracted.payload.entries.single().attachmentPath
            assertNotNull(restoredPath)
            val restoredFile = File(restoredPath!!)
            assertTrue(restoredFile.exists())
            assertTrue(restoredFile.name.endsWith(".enc"))
            val onDiskBytes = restoredFile.readBytes()
            assertTrue(LocalCipher.isEncrypted(onDiskBytes))
            assertArrayEquals(photoBytes, LocalCipher.decrypt(onDiskBytes, key))
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `extractZip ignores unsafe Zip Slip photo paths`() {
        val tempRoot = File.createTempFile("chronicle_zip_slip_", "").apply { delete(); mkdirs() }
        val restoreDir = File(tempRoot, "attachments")
        val escaped = File(tempRoot, "evil.jpg")

        try {
            val maliciousZip = ByteArrayOutputStream().also { out ->
                ZipOutputStream(out).use { zip ->
                    zip.putNextEntry(ZipEntry("backup.json"))
                    zip.write("""{"schemaVersion":2,"exportedAtMillis":1,"categories":[],"entries":[]}""".toByteArray())
                    zip.closeEntry()
                    zip.putNextEntry(ZipEntry("photos/../../evil.jpg"))
                    zip.write("bad".toByteArray())
                    zip.closeEntry()
                }
            }.toByteArray()

            val extracted = ZipBackupManager.extractZip(
                inputStream = ByteArrayInputStream(maliciousZip),
                attachmentsDir = restoreDir,
                writePhotoBytes = { bytes, dest -> dest.writeBytes(bytes) }
            )
            assertTrue(extracted.restoredPhotoPaths.isEmpty())
            assertFalse(escaped.exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `extractZip clears missing archive photo references and external paths`() {
        val tempRoot = File.createTempFile("chronicle_zip_missing_", "").apply { delete(); mkdirs() }
        val restoreDir = File(tempRoot, "attachments")
        try {
            val zipBytes = ByteArrayOutputStream().also { out ->
                ZipOutputStream(out).use { zip ->
                    zip.putNextEntry(ZipEntry("backup.json"))
                    zip.write(
                        """
                        {
                          "schemaVersion": 2,
                          "exportedAtMillis": 1,
                          "categories": [],
                          "entries": [
                            {"dateEpochDay":20810,"type":"MEMORY","title":"Missing","body":"","attachmentPath":"photos/missing.jpg","isCompleted":false,"isReminderActive":false,"createdAtMillis":1,"updatedAtMillis":1,"checklist":[]},
                            {"dateEpochDay":20810,"type":"NOTE","title":"External","body":"","attachmentPath":"/etc/passwd","isCompleted":false,"isReminderActive":false,"createdAtMillis":2,"updatedAtMillis":2,"checklist":[]}
                          ]
                        }
                        """.trimIndent().toByteArray()
                    )
                    zip.closeEntry()
                }
            }.toByteArray()

            val extracted = ZipBackupManager.extractZip(
                inputStream = ByteArrayInputStream(zipBytes),
                attachmentsDir = restoreDir,
                writePhotoBytes = { bytes, dest -> dest.writeBytes(bytes) }
            )
            assertEquals(2, extracted.payload.entries.size)
            assertTrue(extracted.payload.entries.all { it.attachmentPath == null })
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
