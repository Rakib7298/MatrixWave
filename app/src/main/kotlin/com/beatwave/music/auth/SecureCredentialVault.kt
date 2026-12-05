/**
 * Matrix Wave — Secure Credential Vault (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.auth

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import timber.log.Timber
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

data class StoredAuthCredentials(
    val cookie: String = "",
    val visitorData: String = "",
    val dataSyncId: String = "",
    val googleSubjectId: String = "",
)

/**
 * Hardware-backed Android Keystore (AES-256-GCM) vault for encrypting sensitive
 * authentication cookies and tokens before persistence into Preferences DataStore.
 *
 * Never logs plaintext secrets, cookies, or tokens.
 */
@Singleton
class SecureCredentialVault @Inject constructor() {

    fun encryptCredentials(credentials: StoredAuthCredentials): String? = runCatching {
        val payload = JSONObject().apply {
            put("c", credentials.cookie)
            put("v", credentials.visitorData)
            put("d", credentials.dataSyncId)
            put("g", credentials.googleSubjectId)
        }.toString().toByteArray(Charsets.UTF_8)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(payload)

        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        Base64.encodeToString(combined, Base64.NO_WRAP)
    }.onFailure {
        Timber.w(it, "SecureCredentialVault: encryption failed")
    }.getOrNull()

    fun decryptCredentials(encoded: String?): StoredAuthCredentials? {
        if (encoded.isNullOrBlank()) return null
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size < 14) return null
            val ivLen = combined[0].toInt() and 0xFF
            if (ivLen <= 0 || combined.size <= 1 + ivLen) return null
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val ciphertext = combined.copyOfRange(1 + ivLen, combined.size)

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            val plain = cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
            val obj = JSONObject(plain)
            StoredAuthCredentials(
                cookie = obj.optString("c", ""),
                visitorData = obj.optString("v", ""),
                dataSyncId = obj.optString("d", ""),
                googleSubjectId = obj.optString("g", ""),
            )
        }.onFailure {
            Timber.w("SecureCredentialVault: could not decrypt stored session (key rotated or corrupted)")
        }.getOrNull()
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "matrix_wave_auth_aes_gcm_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
    }
}
