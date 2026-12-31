package com.example.data.preferences

import android.content.Context
import android.util.Base64
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Dedicated security DataStore (excluded from cloud backup in backup_rules.xml & data_extraction_rules.xml).
 * Never stores a plaintext PIN — stores only a random 16-byte salt + SHA-256 digest with constant-time compare.
 */
private val Context.chronicleSecurityDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "chronicle_security"
)

@Immutable
data class SecurityState(
    val isPinEnabled: Boolean = false
)

class SecurityPreferences(
    private val context: Context,
    private val dataStore: DataStore<Preferences> = context.chronicleSecurityDataStore
) {
    private object Keys {
        val PIN_ENABLED = booleanPreferencesKey("pin_lock_enabled")
        val PIN_SALT = stringPreferencesKey("pin_salt_b64")
        val PIN_HASH = stringPreferencesKey("pin_hash_b64")
    }

    val securityState: Flow<SecurityState> = dataStore.data.map { prefs ->
        val enabled = prefs[Keys.PIN_ENABLED] == true &&
            !prefs[Keys.PIN_SALT].isNullOrBlank() &&
            !prefs[Keys.PIN_HASH].isNullOrBlank()
        SecurityState(isPinEnabled = enabled)
    }

    suspend fun setPin(pin: String) {
        require(pin.length == 4 && pin.all { it.isDigit() }) { "PIN must be 4 digits" }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val digest = hashPin(pin, salt)
        dataStore.edit { prefs ->
            prefs[Keys.PIN_SALT] = Base64.encodeToString(salt, Base64.NO_WRAP)
            prefs[Keys.PIN_HASH] = Base64.encodeToString(digest, Base64.NO_WRAP)
            prefs[Keys.PIN_ENABLED] = true
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val prefs = dataStore.data.first()
        val saltB64 = prefs[Keys.PIN_SALT] ?: return false
        val hashB64 = prefs[Keys.PIN_HASH] ?: return false
        val salt = runCatching { Base64.decode(saltB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val expected = runCatching { Base64.decode(hashB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val actual = hashPin(pin, salt)
        return MessageDigest.isEqual(expected, actual)
    }

    suspend fun disablePin() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.PIN_SALT)
            prefs.remove(Keys.PIN_HASH)
            prefs[Keys.PIN_ENABLED] = false
        }
    }

    internal fun hashPin(pin: String, salt: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        return md.digest(pin.toByteArray(Charsets.UTF_8))
    }
}
