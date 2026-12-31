package com.example

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.SecurityPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityPreferencesTest {

    @Test
    fun `setPin enables lock, verifies matching PIN only, and disablePin clears it`() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val tempFile = File.createTempFile("chronicle_sec_test_", ".preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store = PreferenceDataStoreFactory.create(scope = scope) { tempFile }
            val security = SecurityPreferences(context, store)

            assertFalse(security.securityState.first().isPinEnabled)

            security.setPin("4829")
            assertTrue(security.securityState.first().isPinEnabled)
            assertTrue(security.verifyPin("4829"))
            assertFalse(security.verifyPin("0000"))
            assertFalse(security.verifyPin("4828"))

            security.disablePin()
            assertFalse(security.securityState.first().isPinEnabled)
            assertFalse(security.verifyPin("4829"))
        } finally {
            scope.cancel()
            tempFile.delete()
        }
    }

    @Test
    fun `hashPin produces distinct PBKDF2 digests for different salts and differs from legacy SHA-256`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val tempFile = File.createTempFile("chronicle_sec_hash_", ".preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store = PreferenceDataStoreFactory.create(scope = scope) { tempFile }
            val security = SecurityPreferences(context, store)
            val saltA = ByteArray(16) { it.toByte() }
            val saltB = ByteArray(16) { (it + 1).toByte() }
            val hashA1 = security.hashPin("1234", saltA)
            val hashA2 = security.hashPin("1234", saltA)
            val hashB = security.hashPin("1234", saltB)
            val legacy = security.hashLegacySha256("1234", saltA)

            assertTrue(hashA1.contentEquals(hashA2))
            assertFalse(hashA1.contentEquals(hashB))
            assertFalse(hashA1.contentEquals(legacy))
        } finally {
            scope.cancel()
            tempFile.delete()
        }
    }

    @Test
    fun `legacy SHA-256 PIN verifies once and upgrades transparently to PBKDF2`() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val tempFile = File.createTempFile("chronicle_sec_upgrade_", ".preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store = PreferenceDataStoreFactory.create(scope = scope) { tempFile }
            val security = SecurityPreferences(context, store)
            val salt = ByteArray(16) { (it + 7).toByte() }
            val legacyHash = security.hashLegacySha256("7391", salt)

            store.edit { prefs ->
                prefs[booleanPreferencesKey("pin_lock_enabled")] = true
                prefs[stringPreferencesKey("pin_salt_b64")] = Base64.encodeToString(salt, Base64.NO_WRAP)
                prefs[stringPreferencesKey("pin_hash_b64")] = Base64.encodeToString(legacyHash, Base64.NO_WRAP)
            }

            assertTrue(security.verifyPin("7391"))
            val upgradedAlgo = store.data.first()[stringPreferencesKey("pin_hash_algo")]
            assertNotEquals(SecurityPreferences.ALGO_SHA256_LEGACY, upgradedAlgo)
            assertTrue(security.verifyPin("7391"))
        } finally {
            scope.cancel()
            tempFile.delete()
        }
    }

    @Test
    fun `repeated wrong PINs trigger persistent exponential cooldown that resets on success`() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val tempFile = File.createTempFile("chronicle_sec_lockout_", ".preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        var fakeNow = 1_000_000L
        try {
            val store = PreferenceDataStoreFactory.create(scope = scope) { tempFile }
            val security = SecurityPreferences(context, store, clock = { fakeNow })
            security.setPin("2580")

            repeat(5) {
                assertFalse(security.verifyPin("1111"))
            }
            val lockedState = security.securityState.first()
            assertEquals(5, lockedState.failedAttempts)
            assertEquals(fakeNow + 30_000L, lockedState.lockoutUntilMillis)

            // Even the right PIN is blocked until cooldown elapses
            fakeNow += 10_000L
            assertFalse(security.verifyPin("2580"))

            // Once cooldown expires, valid PIN succeeds and resets failure counter
            fakeNow += 25_000L
            assertTrue(security.verifyPin("2580"))
            val resetState = security.securityState.first()
            assertEquals(0, resetState.failedAttempts)
            assertEquals(0L, resetState.lockoutUntilMillis)
        } finally {
            scope.cancel()
            tempFile.delete()
        }
    }
}
