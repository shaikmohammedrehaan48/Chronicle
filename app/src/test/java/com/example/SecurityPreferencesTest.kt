package com.example

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.SecurityPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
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
    fun `hashPin produces distinct digests for different salts`() {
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

            assertTrue(hashA1.contentEquals(hashA2))
            assertFalse(hashA1.contentEquals(hashB))
        } finally {
            scope.cancel()
            tempFile.delete()
        }
    }
}
