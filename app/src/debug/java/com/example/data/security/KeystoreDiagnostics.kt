package com.example.data.security

import android.os.Build
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory

/**
 * Debug-only diagnostic helper to inspect whether the AndroidKeyStore master key is backed by
 * secure hardware (TEE / StrongBox). Not compiled into release APKs and never gates app behavior.
 */
object KeystoreDiagnostics {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "chronicle_attachment_master_key_v1"

    fun inspectMasterKey(): String = runCatching {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val key = ks.getKey(KEY_ALIAS, null) as? SecretKey
            ?: return "Key '$KEY_ALIAS' not generated yet."
        val factory = SecretKeyFactory.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val info = factory.getKeySpec(key, KeyInfo::class.java) as KeyInfo
        val hwBacked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            "securityLevel=${info.securityLevel}"
        } else {
            @Suppress("DEPRECATION")
            "isInsideSecureHardware=${info.isInsideSecureHardware}"
        }
        "alias=${info.keystoreAlias} keySize=${info.keySize} $hwBacked"
    }.getOrElse { err -> "Keystore inspection failed: ${err.javaClass.simpleName}: ${err.message}" }
}
