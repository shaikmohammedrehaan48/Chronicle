package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import com.example.data.security.LocalCipher
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

/**
 * Zero-permission local attachment storage backed by Android Photo Picker URIs.
 * Copies picked images into app-private filesDir/attachments (with EXIF orientation applied)
 * so they persist offline across reboots without requiring READ_MEDIA_IMAGES.
 * Uses a byte-sized LruCache so mixed thumbnail/preview sizes stay within a predictable memory cap.
 */
object AttachmentStore {
    private const val DIR_NAME = "attachments"
    private const val MAX_STORED_PX = 1600
    private const val MAX_CACHE_BYTES = 12 * 1024 * 1024 // 12 MB
    private val thumbCache = object : LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private fun attachmentsDir(context: Context): File {
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun copyFromPickerUri(context: Context, uri: Uri): String? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            runCatching {
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_STORED_PX)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val destFile = File(attachmentsDir(context), "${UUID.randomUUID()}.enc")
        val bitmap = applyExifOrientation(decoded, orientation)
        var saved = false
        try {
            val buffer = ByteArrayOutputStream()
            val compressed = bitmap.compress(Bitmap.CompressFormat.JPEG, 84, buffer)
            if (compressed) {
                LocalCipher.encryptToFile(destFile, buffer.toByteArray())
                saved = true
            }
        } finally {
            if (bitmap !== decoded) decoded.recycle()
            bitmap.recycle()
            if (!saved && destFile.exists()) destFile.delete()
        }
        if (saved) destFile.absolutePath else null
    }.getOrNull()

    fun getCachedThumbnail(path: String, reqSizePx: Int = 240): Bitmap? {
        if (path.isBlank()) return null
        val cached = thumbCache.get("$path@$reqSizePx") ?: return null
        return if (!cached.isRecycled) cached else null
    }

    fun loadThumbnail(path: String, reqSizePx: Int = 240): Bitmap? {
        if (path.isBlank()) return null
        val cacheKey = "$path@$reqSizePx"
        thumbCache.get(cacheKey)?.let { if (!it.isRecycled) return it }
        val file = File(path)
        if (!file.exists()) return null

        val imageBytes = runCatching { LocalCipher.decryptFile(file) }.getOrNull() ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, reqSizePx)
        }
        return BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, opts)?.also {
            thumbCache.put(cacheKey, it)
        }
    }

    fun deleteFileQuietly(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            // Only remove files stored directly inside the app-private attachments directory.
            if (file.parentFile?.name != DIR_NAME) return@runCatching
            if (file.exists()) file.delete()
            val snapshot = thumbCache.snapshot().keys
            for (k in snapshot) {
                if (k.startsWith("$path@")) thumbCache.remove(k)
            }
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        val largest = maxOf(width, height)
        if (largest <= maxDim || maxDim <= 0) return 1
        while ((largest / sample) > maxDim) {
            sample *= 2
        }
        return sample
    }
}
