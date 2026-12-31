package com.example

import com.example.data.backup.ZipBackupManager
import com.example.data.local.CategoryEntity
import com.example.data.local.JournalEntryEntity
import com.example.data.model.EntryType
import com.example.data.model.JournalEntryWithDetails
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ZipBackupManagerTest {

    @Test
    fun `exportZip and extractZip round-trip entry metadata and embedded photo bytes`() {
        val tempRoot = File.createTempFile("chronicle_zip_test_", "").apply { delete(); mkdirs() }
        val sourcePhoto = File(tempRoot, "memory.jpg")
        val photoBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1, 2, 3, 4, 5)
        sourcePhoto.writeBytes(photoBytes)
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
                    hapticsEnabled = true
                )
            }.toByteArray()

            val extracted = ZipBackupManager.extractZip(ByteArrayInputStream(zipBytes), restoreDir)
            assertEquals(1, extracted.payload.entries.size)
            val restoredPath = extracted.payload.entries.single().attachmentPath
            assertNotNull(restoredPath)
            val restoredFile = File(restoredPath!!)
            assertTrue(restoredFile.exists())
            assertArrayEquals(photoBytes, restoredFile.readBytes())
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

            val extracted = ZipBackupManager.extractZip(ByteArrayInputStream(maliciousZip), restoreDir)
            assertTrue(extracted.restoredPhotoPaths.isEmpty())
            assertFalse(escaped.exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
