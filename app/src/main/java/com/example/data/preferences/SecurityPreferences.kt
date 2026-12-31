package com.example.data.preferences

import android.content.Context
import android.os.Build
import android.util.Base64
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Dedicated security DataStore (excluded from backup in backup_rules.xml & data_extraction_rules.xml).
 * Stores a 16-byte random salt + PBKDF2-derived digest (120,000 iterations) with constant-time compare,
 * transparently migrates legacy SHA-256 hashes on unlock, and persists exponential brute-force cooldowns.
 */
private val Context.chronicleSecurityDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "chronicle_security"
)

@Immutable
data class SecurityState(
    val isPinEnabled: Boolean = false,
    val isBiometricEnabled: Boolean = false,
    val failedAttempts: Int = 0,
    val lockoutUntilMillis: Long = 0L
)

class SecurityPreferences(
    private val context: Context,
    private val dataStore: DataStore<Preferences> = context.chronicleSecurityDataStore,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private object Keys {
        val PIN_ENABLED = booleanPreferencesKey("pin_lock_enabled")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_unlock_enabled")
        val PIN_SALT = stringPreferencesKey("pin_salt_b64")
        val PIN_HASH = stringPreferencesKey("pin_hash_b64")
        val PIN_ALGO = stringPreferencesKey("pin_hash_algo")
        val FAILED_ATTEMPTS = intPreferencesKey("pin_failed_attempts")
        val LOCKOUT_UNTIL = longPreferencesKey("pin_lockout_until_ms")
    }

    companion object {
        internal const val ALGO_SHA256_LEGACY = "SHA-256"
        internal const val ALGO_PBKDF2_SHA256 = "PBKDF2WithHmacSHA256"
        internal const val ALGO_PBKDF2_SHA1 = "PBKDF2WithHmacSHA1"
        private const val PBKDF2_ITERATIONS = 120_000
        private const val PBKDF2_KEY_BITS = 256
        internal const val LOCKOUT_THRESHOLD = 5

        internal fun cooldownMillisForAttempts(attempts: Int): Long = when {
            attempts < LOCKOUT_THRESHOLD -> 0L
            attempts == LOCKOUT_THRESHOLD -> 30_000L
            attempts == LOCKOUT_THRESHOLD + 1 -> 60_000L
            attempts == LOCKOUT_THRESHOLD + 2 -> 120_000L
            else -> 300_000L
        }
    }

    private fun preferredPbkdf2Algo(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ALGO_PBKDF2_SHA256 else ALGO_PBKDF2_SHA1

    val securityState: Flow<SecurityState> = dataStore.data.map { prefs ->
        val enabled = prefs[Keys.PIN_ENABLED] == true &&
            !prefs[Keys.PIN_SALT].isNullOrBlank() &&
            !prefs[Keys.PIN_HASH].isNullOrBlank()
        SecurityState(
            isPinEnabled = enabled,
            isBiometricEnabled = enabled && prefs[Keys.BIOMETRIC_ENABLED] == true,
            failedAttempts = prefs[Keys.FAILED_ATTEMPTS] ?: 0,
            lockoutUntilMillis = prefs[Keys.LOCKOUT_UNTIL] ?: 0L
        )
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_ENABLED] = enabled
        }
    }

    suspend fun setPin(pin: String) {
        require(pin.length == 4 && pin.all { it.isDigit() }) { "PIN must be 4 digits" }
        val algo = preferredPbkdf2Algo()
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val digest = withContext(Dispatchers.Default) {
            hashPinWithAlgo(pin, salt, algo)
        }
        dataStore.edit { prefs ->
            prefs[Keys.PIN_SALT] = Base64.encodeToString(salt, Base64.NO_WRAP)
            prefs[Keys.PIN_HASH] = Base64.encodeToString(digest, Base64.NO_WRAP)
            prefs[Keys.PIN_ALGO] = algo
            prefs[Keys.PIN_ENABLED] = true
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val now = clock()
        val prefs = dataStore.data.first()
        val lockoutUntil = prefs[Keys.LOCKOUT_UNTIL] ?: 0L
        if (now < lockoutUntil) return false

        val saltB64 = prefs[Keys.PIN_SALT] ?: return false
        val hashB64 = prefs[Keys.PIN_HASH] ?: return false
        val storedAlgo = prefs[Keys.PIN_ALGO] ?: ALGO_SHA256_LEGACY
        val salt = runCatching { Base64.decode(saltB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val expected = runCatching { Base64.decode(hashB64, Base64.NO_WRAP) }.getOrNull() ?: return false

        val actual = withContext(Dispatchers.Default) {
            hashPinWithAlgo(pin, salt, storedAlgo)
        }
        val matches = MessageDigest.isEqual(expected, actual)

        if (matches) {
            val targetAlgo = preferredPbkdf2Algo()
            val upgradedPair = if (storedAlgo == ALGO_SHA256_LEGACY) {
                val upgradedSalt = ByteArray(16).also { SecureRandom().nextBytes(it) }
                val upgradedHash = withContext(Dispatchers.Default) {
                    hashPinWithAlgo(pin, upgradedSalt, targetAlgo)
                }
                upgradedSalt to upgradedHash
            } else null

            dataStore.edit { mutable ->
                mutable[Keys.FAILED_ATTEMPTS] = 0
                mutable[Keys.LOCKOUT_UNTIL] = 0L
                if (upgradedPair != null) {
                    mutable[Keys.PIN_SALT] = Base64.encodeToString(upgradedPair.first, Base64.NO_WRAP)
                    mutable[Keys.PIN_HASH] = Base64.encodeToString(upgradedPair.second, Base64.NO_WRAP)
                    mutable[Keys.PIN_ALGO] = targetAlgo
                }
            }
            return true
        }

        val nextAttempts = (prefs[Keys.FAILED_ATTEMPTS] ?: 0) + 1
        val cooldown = cooldownMillisForAttempts(nextAttempts)
        dataStore.edit { mutable ->
            mutable[Keys.FAILED_ATTEMPTS] = nextAttempts
            mutable[Keys.LOCKOUT_UNTIL] = if (cooldown > 0L) now + cooldown else 0L
        }
        return false
    }

    suspend fun disablePin() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.PIN_SALT)
            prefs.remove(Keys.PIN_HASH)
            prefs.remove(Keys.PIN_ALGO)
            prefs[Keys.PIN_ENABLED] = false
            prefs[Keys.BIOMETRIC_ENABLED] = false
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL] = 0L
        }
    }

    internal fun hashPin(pin: String, salt: ByteArray): ByteArray =
        hashPinWithAlgo(pin, salt, preferredPbkdf2Algo())

    internal fun hashLegacySha256(pin: String, salt: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        return md.digest(pin.toByteArray(Charsets.UTF_8))
    }

    private fun hashPinWithAlgo(pin: String, salt: ByteArray, algo: String): ByteArray {
        if (algo == ALGO_SHA256_LEGACY) {
            return hashLegacySha256(pin, salt)
        }
        return runCatching {
            val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
            try {
                SecretKeyFactory.getInstance(algo).generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        }.getOrElse {
            val fallbackSpec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
            try {
                SecretKeyFactory.getInstance(ALGO_PBKDF2_SHA1).generateSecret(fallbackSpec).encoded
            } finally {
                fallbackSpec.clearPassword()
            }
        }
    }
}
