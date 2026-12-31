package com.example.data.backup

import com.example.data.local.CategoryEntity
import com.example.data.model.JournalEntryWithDetails
import com.example.data.security.LocalCipher
import java.io.ByteArrayOutputStream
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
    private const val MAX_TOTAL_PHOTO_BYTES = 500L * 1024L * 1024L // 500 MB per archive
    private const val MAX_ZIP_ENTRIES = 2_000

    fun exportZip(
        outputStream: OutputStream,
        categories: List<CategoryEntity>,
        entries: List<JournalEntryWithDetails>,
        themeId: String,
        weekStartsOnMonday: Boolean,
        hapticsEnabled: Boolean,
        readPhotoBytes: (File) -> ByteArray = LocalCipher::decryptFile
    ) {
        val photoBytesByOriginalPath = linkedMapOf<String, Pair<String, ByteArray>>()
        val remappedEntries = entries.map { details ->
            val origPath = details.entry.attachmentPath
            if (!origPath.isNullOrBlank()) {
                val src = File(origPath)
                if (src.isFile && src.exists()) {
                    val cached = photoBytesByOriginalPath[origPath]
                    if (cached != null) {
                        details.copy(entry = details.entry.copy(attachmentPath = cached.first))
                    } else {
                        val plainBytes = runCatching { readPhotoBytes(src) }.getOrNull()
                        if (plainBytes != null) {
                            val rawExt = src.extension.lowercase()
                            val safeExt = when {
                                rawExt in setOf("jpg", "jpeg", "png", "webp") -> rawExt
                                else -> "jpg"
                            }
                            val archiveName = "$PHOTOS_PREFIX${UUID.randomUUID()}.$safeExt"
                            photoBytesByOriginalPath[origPath] = archiveName to plainBytes
                            details.copy(entry = details.entry.copy(attachmentPath = archiveName))
                        } else {
                            details.copy(entry = details.entry.copy(attachmentPath = null))
                        }
                    }
                } else {
                    details.copy(entry = details.entry.copy(attachmentPath = null))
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

            for ((archiveName, bytes) in photoBytesByOriginalPath.values) {
                zip.putNextEntry(ZipEntry(archiveName))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }

    data class ExtractedZipBackup(
        val payload: BackupPayload,
        val restoredPhotoPaths: Map<String, String>
    )

    fun extractZip(
        inputStream: InputStream,
        attachmentsDir: File,
        writePhotoBytes: (ByteArray, File) -> Unit = { bytes, dest -> LocalCipher.encryptToFile(dest, bytes) }
    ): ExtractedZipBackup {
        if (!attachmentsDir.exists()) attachmentsDir.mkdirs()
        val canonicalBase = attachmentsDir.canonicalPath + File.separator

        var rawJson: String? = null
        var entryCount = 0
        var totalPhotoBytes = 0L
        val restoredPhotos = mutableMapOf<String, String>()

        try {
            ZipInputStream(inputStream.buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    entryCount++
                    if (entryCount > MAX_ZIP_ENTRIES) error("Backup archive has too many entries")
                    val name = entry.name
                    if (!entry.isDirectory) {
                        when {
                            name == JSON_ENTRY_NAME -> {
                                rawJson = readBoundedBytes(zip, MAX_JSON_BYTES).toString(Charsets.UTF_8)
                            }
                            name.startsWith(PHOTOS_PREFIX) && !name.contains("..") && !name.contains('\\') -> {
                                val fileName = name.removePrefix(PHOTOS_PREFIX)
                                if (fileName.isNotBlank() && '/' !in fileName) {
                                    // Random UUID filename with no untrusted archive name; encrypted in memory before disk write.
                                    val target = File(attachmentsDir, "${UUID.randomUUID()}.enc")
                                    require(target.canonicalPath.startsWith(canonicalBase)) {
                                        "Unsafe archive path"
                                    }
                                    val remainingBudget = MAX_TOTAL_PHOTO_BYTES - totalPhotoBytes
                                    if (remainingBudget <= 0L) error("Backup photos exceed total safety limit")
                                    val photoBytes = readBoundedBytes(zip, minOf(MAX_PHOTO_BYTES, remainingBudget))
                                    totalPhotoBytes += photoBytes.size
                                    writePhotoBytes(photoBytes, target)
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
                    val mapped = e.attachmentPath?.let { restoredPhotos[it] }
                    e.copy(attachmentPath = mapped)
                }
            )
            return ExtractedZipBackup(payload = remappedPayload, restoredPhotoPaths = restoredPhotos)
        } catch (t: Throwable) {
            restoredPhotos.values.forEach { path -> runCatching { File(path).delete() } }
            throw t
        }
    }

    private fun readBoundedBytes(input: InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        copyBounded(input, out, maxBytes)
        return out.toByteArray()
    }

    private fun copyBounded(input: InputStream, output: OutputStream, maxBytes: Long): Long {
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) error("Backup entry exceeds safety limit")
            output.write(buffer, 0, read)
        }
        return total
    }
}
