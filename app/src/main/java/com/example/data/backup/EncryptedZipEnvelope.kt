package com.example.data.backup

import android.os.Build
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Optional passphrase-encrypted envelope around standard Chronicle ZIP backups (zero new deps).
 * Wire format:
 *   ["CHRNZIP1" (8 bytes)]
 *   [algo: 1=PBKDF2WithHmacSHA256, 2=PBKDF2WithHmacSHA1 (1 byte)]
 *   [salt (16 bytes)]
 *   [IV (12 bytes)]
 *   [AES-256-GCM ciphertext + 128-bit auth tag]
 *
 * Uses explicit Cipher.update/doFinal streaming so GCM tag authentication is strictly verified
 * on every Android API level before decrypted bytes are released to ZipBackupManager.
 */
object EncryptedZipEnvelope {
    private val MAGIC = "CHRNZIP1".toByteArray(Charsets.US_ASCII)
    private const val ALGO_PBKDF2_SHA256: Byte = 1
    private const val ALGO_PBKDF2_SHA1: Byte = 2
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val GCM_TAG_BITS = 128
    private const val KEY_BITS = 256
    private const val ITERATIONS = 120_000
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val BUFFER_SIZE = 16 * 1024
    private const val MAX_ENCRYPTED_BYTES = 540L * 1024L * 1024L
    const val HEADER_SIZE = 8 + 1 + SALT_LEN + IV_LEN
    const val MIN_PASSPHRASE_LENGTH = 6

    fun isEncryptedHeader(header: ByteArray): Boolean {
        if (header.size < MAGIC.size) return false
        for (i in MAGIC.indices) {
            if (header[i] != MAGIC[i]) return false
        }
        return true
    }

    fun isEncryptedStream(inputStream: InputStream): Boolean {
        val header = ByteArray(MAGIC.size)
        var offset = 0
        while (offset < MAGIC.size) {
            val read = inputStream.read(header, offset, MAGIC.size - offset)
            if (read <= 0) return false
            offset += read
        }
        return isEncryptedHeader(header)
    }

    fun encryptStream(
        plaintext: InputStream,
        output: OutputStream,
        passphrase: String
    ) {
        require(passphrase.length >= MIN_PASSPHRASE_LENGTH) {
            "Passphrase must be at least $MIN_PASSPHRASE_LENGTH characters"
        }
        val algoByte = preferredAlgoByte()
        val salt = ByteArray(SALT_LEN).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(passphrase, salt, algoByte)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))

        val out = output.buffered()
        out.write(MAGIC)
        out.write(algoByte.toInt())
        out.write(salt)
        out.write(iv)

        val buf = ByteArray(BUFFER_SIZE)
        while (true) {
            val read = plaintext.read(buf)
            if (read <= 0) break
            val chunk = cipher.update(buf, 0, read)
            if (chunk != null && chunk.isNotEmpty()) out.write(chunk)
        }
        val finalChunk = cipher.doFinal()
        if (finalChunk != null && finalChunk.isNotEmpty()) out.write(finalChunk)
        out.flush()
    }

    fun decryptStream(
        encrypted: InputStream,
        output: OutputStream,
        passphrase: String
    ) {
        require(passphrase.isNotEmpty()) { "Passphrase required" }
        val header = readExact(encrypted, HEADER_SIZE)
            ?: throw IllegalArgumentException("Backup file is truncated or invalid")
        require(isEncryptedHeader(header)) { "Not an encrypted Chronicle backup" }

        val algoByte = header[MAGIC.size]
        require(algoByte == ALGO_PBKDF2_SHA256 || algoByte == ALGO_PBKDF2_SHA1) {
            "Unsupported backup encryption version"
        }
        val saltStart = MAGIC.size + 1
        val ivStart = saltStart + SALT_LEN
        val salt = header.copyOfRange(saltStart, ivStart)
        val iv = header.copyOfRange(ivStart, HEADER_SIZE)
        val key = deriveKey(passphrase, salt, algoByte)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))

        val buf = ByteArray(BUFFER_SIZE)
        var totalBytes = HEADER_SIZE.toLong()
        val out = output.buffered()
        while (true) {
            val read = encrypted.read(buf)
            if (read <= 0) break
            totalBytes += read
            if (totalBytes > MAX_ENCRYPTED_BYTES) {
                error("Encrypted backup exceeds safety limit")
            }
            val chunk = cipher.update(buf, 0, read)
            if (chunk != null && chunk.isNotEmpty()) out.write(chunk)
        }
        // Throws AEADBadTagException on wrong passphrase or any tampered byte.
        val finalChunk = cipher.doFinal()
        if (finalChunk != null && finalChunk.isNotEmpty()) out.write(finalChunk)
        out.flush()
    }

    internal fun encryptBytes(plaintext: ByteArray, passphrase: String): ByteArray {
        val out = ByteArrayOutputStream()
        encryptStream(ByteArrayInputStream(plaintext), out, passphrase)
        return out.toByteArray()
    }

    internal fun decryptBytes(encrypted: ByteArray, passphrase: String): ByteArray {
        val out = ByteArrayOutputStream()
        decryptStream(ByteArrayInputStream(encrypted), out, passphrase)
        return out.toByteArray()
    }

    private fun preferredAlgoByte(): Byte =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ALGO_PBKDF2_SHA256 else ALGO_PBKDF2_SHA1

    private fun deriveKey(passphrase: String, salt: ByteArray, algoByte: Byte): SecretKeySpec {
        val algoName = if (algoByte == ALGO_PBKDF2_SHA256) "PBKDF2WithHmacSHA256" else "PBKDF2WithHmacSHA1"
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return try {
            val bytes = SecretKeyFactory.getInstance(algoName).generateSecret(spec).encoded
            SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun readExact(input: InputStream, count: Int): ByteArray? {
        val buffer = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(buffer, offset, count - offset)
            if (read == -1) {
                return if (offset == 0) throw EOFException("Empty backup stream") else null
            }
            offset += read
        }
        return buffer
    }
}
