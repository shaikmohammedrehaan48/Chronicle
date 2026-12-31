package com.example.data.security

import android.content.Context
import android.database.sqlite.SQLiteDatabase as AndroidSqliteDatabase
import android.util.Base64
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.io.File
import java.io.IOException
import java.security.SecureRandom

/**
 * Manages the per-device 256-bit SQLCipher passphrase wrapped with AndroidKeyStore AES-256-GCM
 * via [LocalCipher], and safely migrates existing plaintext Room databases in place.
 */
object DatabaseKeyManager {
    private const val SECURITY_DIR = "security"
    private const val KEY_FILE_NAME = "db_key.enc"
    private const val SQLITE_HEADER = "SQLite format 3\u0000"
    private val keyLock = Any()

    @Volatile
    private var nativeLoaded = false

    fun loadNativeLibrary() {
        if (!nativeLoaded) {
            synchronized(keyLock) {
                if (!nativeLoaded) {
                    System.loadLibrary("sqlcipher")
                    nativeLoaded = true
                }
            }
        }
    }

    internal fun generatePassphraseBytes(): ByteArray {
        val raw = ByteArray(32).also { SecureRandom().nextBytes(it) }
        // Base64 ASCII ensures identical byte representation between SupportOpenHelperFactory and SQL KEY pragma.
        return Base64.encodeToString(raw, Base64.NO_WRAP).toByteArray(Charsets.UTF_8)
    }

    internal fun isPlaintextSqliteHeader(header: ByteArray): Boolean {
        val magic = SQLITE_HEADER.toByteArray(Charsets.US_ASCII)
        if (header.size < magic.size) return false
        for (i in magic.indices) {
            if (header[i] != magic[i]) return false
        }
        return true
    }

    internal fun isPlaintextSqlite(dbFile: File): Boolean {
        if (!dbFile.exists() || dbFile.length() < 16L) return false
        return runCatching {
            val header = ByteArray(16)
            dbFile.inputStream().use { input ->
                var read = 0
                while (read < header.size) {
                    val n = input.read(header, read, header.size - read)
                    if (n <= 0) return@runCatching false
                    read += n
                }
            }
            isPlaintextSqliteHeader(header)
        }.getOrDefault(false)
    }

    fun getOrCreatePassphrase(context: Context): ByteArray = synchronized(keyLock) {
        val dir = File(context.filesDir, SECURITY_DIR).apply { if (!exists()) mkdirs() }
        val keyFile = File(dir, KEY_FILE_NAME)
        if (keyFile.exists()) {
            return@synchronized LocalCipher.decryptFile(keyFile)
        }
        val passphrase = generatePassphraseBytes()
        LocalCipher.encryptToFile(keyFile, passphrase)
        passphrase
    }

    /**
     * Migrates an existing unencrypted Room SQLite file to SQLCipher without losing data.
     * Flushes any WAL journal first, exports into a temp encrypted DB, preserves user_version,
     * and atomically swaps via a backup file.
     */
    @Throws(IOException::class)
    fun migratePlaintextIfNeeded(context: Context, dbName: String, passphrase: ByteArray) {
        val dbFile = context.getDatabasePath(dbName)
        if (!isPlaintextSqlite(dbFile)) return

        loadNativeLibrary()

        val plainVersion = checkpointAndReadVersion(dbFile)
        val tempEncrypted = File(dbFile.parentFile, "$dbName.encrypting.tmp")
        val backupPlain = File(dbFile.parentFile, "$dbName.plaintext.bak")
        if (tempEncrypted.exists()) tempEncrypted.delete()
        if (backupPlain.exists()) backupPlain.delete()

        val keyAscii = String(passphrase, Charsets.UTF_8)
        val escapedPlainPath = dbFile.absolutePath.replace("'", "''")

        try {
            val encryptedDb = SQLiteDatabase.openOrCreateDatabase(tempEncrypted, keyAscii, null, null)
            try {
                encryptedDb.rawExecSQL("ATTACH DATABASE '$escapedPlainPath' AS plaintext KEY '';")
                encryptedDb.rawExecSQL("SELECT sqlcipher_export('main', 'plaintext');")
                encryptedDb.rawExecSQL("DETACH DATABASE plaintext;")
                encryptedDb.version = plainVersion
            } finally {
                encryptedDb.close()
            }

            if (!dbFile.renameTo(backupPlain)) {
                throw IOException("Could not back up plaintext database before encryption swap.")
            }
            if (!tempEncrypted.renameTo(dbFile)) {
                backupPlain.renameTo(dbFile)
                throw IOException("Could not move encrypted database into place.")
            }

            backupPlain.delete()
            File(dbFile.parentFile, "$dbName-wal").delete()
            File(dbFile.parentFile, "$dbName-shm").delete()
            File(dbFile.parentFile, "$dbName-journal").delete()
        } catch (t: Throwable) {
            if (tempEncrypted.exists()) tempEncrypted.delete()
            if (!dbFile.exists() && backupPlain.exists()) {
                backupPlain.renameTo(dbFile)
            }
            throw if (t is IOException) t else IOException("SQLCipher migration failed", t)
        }
    }

    private fun checkpointAndReadVersion(dbFile: File): Int {
        val plainDb = AndroidSqliteDatabase.openDatabase(
            dbFile.absolutePath,
            null,
            AndroidSqliteDatabase.OPEN_READWRITE
        )
        return try {
            plainDb.rawQuery("PRAGMA wal_checkpoint(FULL)", null)?.use { cursor ->
                cursor.moveToFirst()
            }
            plainDb.version
        } finally {
            plainDb.close()
        }
    }
}
