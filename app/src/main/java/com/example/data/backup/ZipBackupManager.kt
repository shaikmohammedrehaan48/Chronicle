package com.example.data.backup

import com.example.data.local.CategoryEntity
import com.example.data.model.JournalEntryWithDetails
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Zero-dependency full ZIP backup (backup.json + photos/) with Zip-Slip protection
 * and bounded extraction size so Memory photo attachments move cleanly across devices.
 */
object ZipBackupManager {
    private const val JSON_ENTRY_NAME = "backup.json"
    private const val PHOTOS_PREFIX = "photos/"
    private const val MAX_JSON_BYTES = 32L * 1024L * 1024L // 32 MB
    private const val MAX_PHOTO_BYTES = 20L * 1024L * 1024L // 20 MB per photo

    fun exportZip(
        outputStream: OutputStream,
        categories: List<CategoryEntity>,
        entries: List<JournalEntryWithDetails>,
        themeId: String,
        weekStartsOnMonday: Boolean,
        hapticsEnabled: Boolean
    ) {
        val photoFilesByOriginalPath = linkedMapOf<String, Pair<String, File>>()
        val remappedEntries = entries.map { details ->
            val origPath = details.entry.attachmentPath
            if (!origPath.isNullOrBlank()) {
                val src = File(origPath)
                if (src.isFile && src.exists()) {
                    val archiveName = photoFilesByOriginalPath.getOrPut(origPath) {
                        val safeExt = src.extension.lowercase().takeIf { it in setOf("jpg", "jpeg", "png", "webp") } ?: "jpg"
                        "$PHOTOS_PREFIX${UUID.randomUUID()}.$safeExt" to src
                    }.first
                    details.copy(entry = details.entry.copy(attachmentPath = archiveName))
                } else {
                    details
                }
            } else {
                details
            }
        }

        val json = BackupManager.exportJson(
            categories = categories,
            entries = remappedEntries,
            themeId = themeId,
            weekStartsOnMonday = weekStartsOnMonday,
            hapticsEnabled = hapticsEnabled
        )

        ZipOutputStream(outputStream.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(JSON_ENTRY_NAME))
            zip.write(json.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            for ((archiveName, file) in photoFilesByOriginalPath.values) {
                zip.putNextEntry(ZipEntry(archiveName))
                file.inputStream().buffered().use { input -> input.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    data class ExtractedZipBackup(
        val payload: BackupPayload,
        val restoredPhotoPaths: Map<String, String>
    )

    fun extractZip(inputStream: InputStream, attachmentsDir: File): ExtractedZipBackup {
        if (!attachmentsDir.exists()) attachmentsDir.mkdirs()
        val canonicalBase = attachmentsDir.canonicalPath + File.separator

        var rawJson: String? = null
        val restoredPhotos = mutableMapOf<String, String>()

        ZipInputStream(inputStream.buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                if (!entry.isDirectory) {
                    when {
                        name == JSON_ENTRY_NAME -> {
                            rawJson = readBoundedBytes(zip, MAX_JSON_BYTES).toString(Charsets.UTF_8)
                        }
                        name.startsWith(PHOTOS_PREFIX) && !name.contains("..") && !name.contains('\\') -> {
                            val fileName = name.removePrefix(PHOTOS_PREFIX)
                            if (fileName.isNotBlank() && '/' !in fileName) {
                                val target = File(attachmentsDir, "${UUID.randomUUID()}-${fileName.take(40)}")
                                require(target.canonicalPath.startsWith(canonicalBase)) {
                                    "Unsafe archive path"
                                }
                                target.outputStream().buffered().use { out ->
                                    copyBounded(zip, out, MAX_PHOTO_BYTES)
                                }
                                restoredPhotos[name] = target.absolutePath
                            }
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val jsonText = rawJson ?: error("Backup archive is missing $JSON_ENTRY_NAME")
        val payload = BackupManager.parseJson(jsonText)
        val remappedPayload = payload.copy(
            entries = payload.entries.map { e ->
                val mapped = e.attachmentPath?.let { restoredPhotos[it] ?: it }
                e.copy(attachmentPath = mapped)
            }
        )
        return ExtractedZipBackup(payload = remappedPayload, restoredPhotoPaths = restoredPhotos)
    }

    private fun readBoundedBytes(input: InputStream, maxBytes: Long): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        copyBounded(input, out, maxBytes)
        return out.toByteArray()
    }

    private fun copyBounded(input: InputStream, output: OutputStream, maxBytes: Long) {
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) error("Backup entry exceeds safety limit")
            output.write(buffer, 0, read)
        }
    }
}
