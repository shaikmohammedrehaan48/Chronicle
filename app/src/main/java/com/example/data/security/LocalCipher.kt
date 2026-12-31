package com.example.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed (when available) AES-256-GCM encryption at rest using AndroidKeyStore.
 * Wire format: ["CHRN" (4 bytes)] [version=1 (1 byte)] [IV (12 bytes)] [ciphertext + 128-bit GCM tag].
 * Reads legacy unencrypted files transparently while ensuring new writes never hit disk in plaintext.
 */
object LocalCipher {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "chronicle_attachment_master_key_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_LENGTH = 12
    private const val VERSION_1: Byte = 1
    private val MAGIC = byteArrayOf('C'.code.toByte(), 'H'.code.toByte(), 'R'.code.toByte(), 'N'.code.toByte())
    private const val HEADER_SIZE = 4 + 1 + IV_LENGTH
    private const val MIN_ENCRYPTED_SIZE = HEADER_SIZE + (GCM_TAG_BITS / 8)

    private val keyLock = Any()

    fun isEncrypted(data: ByteArray): Boolean {
        if (data.size < MIN_ENCRYPTED_SIZE) return false
        for (i in MAGIC.indices) {
            if (data[i] != MAGIC[i]) return false
        }
        return data[4] == VERSION_1
    }

    fun encryptToFile(target: File, plaintext: ByteArray) {
        val encrypted = encrypt(plaintext, getOrCreateKey())
        target.parentFile?.let { if (!it.exists()) it.mkdirs() }
        val tmp = File(target.parentFile, "${target.name}.tmp")
        var moved = false
        try {
            tmp.outputStream().buffered().use { out -> out.write(encrypted) }
            moved = tmp.renameTo(target)
            if (!moved) {
                target.outputStream().buffered().use { out -> out.write(encrypted) }
                moved = true
            }
        } finally {
            if (tmp.exists()) tmp.delete()
            if (!moved && target.exists()) target.delete()
        }
    }

    fun decryptFile(source: File): ByteArray {
        val raw = source.readBytes()
        return if (isEncrypted(raw)) {
            decrypt(raw, getOrCreateKey())
        } else {
            // Backward compatibility for legacy plaintext attachments written before encryption at rest.
            raw
        }
    }

    internal fun encrypt(plaintext: ByteArray, key: SecretKey): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        // Do not pass a caller-supplied IV: AndroidKeyStore requires randomized encryption.
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        require(iv.size == IV_LENGTH) { "Unexpected GCM IV length: ${iv.size}" }
        val ciphertext = cipher.doFinal(plaintext)
        return ByteArray(HEADER_SIZE + ciphertext.size).apply {
            System.arraycopy(MAGIC, 0, this, 0, MAGIC.size)
            this[4] = VERSION_1
            System.arraycopy(iv, 0, this, 5, IV_LENGTH)
            System.arraycopy(ciphertext, 0, this, HEADER_SIZE, ciphertext.size)
        }
    }

    internal fun decrypt(data: ByteArray, key: SecretKey): ByteArray {
        if (!isEncrypted(data)) return data
        val iv = data.copyOfRange(5, HEADER_SIZE)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(data, HEADER_SIZE, data.size - HEADER_SIZE)
    }

    private fun getOrCreateKey(): SecretKey = synchronized(keyLock) {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return@synchronized it }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        keyGenerator.generateKey()
    }
}
