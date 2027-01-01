package com.example.data.sync

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Stores the Cloudflare bearer session encrypted with a key protected by Android Keystore. */
class CloudSyncSessionStore(context: Context) {
    private val preferences = context.getSharedPreferences("alawala_cloud_session", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_ALIAS = "alawala_cloud_sync_session_key"
        private const val TOKEN_KEY = "encrypted_session_token"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_LENGTH = 12
    }

    @Synchronized
    private fun encryptionKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    fun saveToken(token: String) {
        require(token.isNotBlank()) { "Cloud session token is empty." }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, encryptionKey())
        val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val combined = cipher.iv + encrypted
        preferences.edit().putString(TOKEN_KEY, Base64.encodeToString(combined, Base64.NO_WRAP)).apply()
    }

    fun readToken(): String? = runCatching {
        val stored = preferences.getString(TOKEN_KEY, null) ?: return null
        val combined = Base64.decode(stored, Base64.NO_WRAP)
        require(combined.size > IV_LENGTH) { "Stored cloud session is invalid." }
        val iv = combined.copyOfRange(0, IV_LENGTH)
        val encrypted = combined.copyOfRange(IV_LENGTH, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, encryptionKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }.getOrNull()

    fun saveDocumentQrUrl(key: String, url: String, expiresAtMillis: Long) {
        require(key.isNotBlank() && url.startsWith("https://") && expiresAtMillis > System.currentTimeMillis())
        val value = "$expiresAtMillis|$url"
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, encryptionKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val combined = cipher.iv + encrypted
        preferences.edit().putString("document_qr_" + key, Base64.encodeToString(combined, Base64.NO_WRAP)).apply()
    }

    fun readDocumentQrUrl(key: String): String? = runCatching {
        val stored = preferences.getString("document_qr_" + key, null) ?: return null
        val combined = Base64.decode(stored, Base64.NO_WRAP)
        require(combined.size > IV_LENGTH)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, encryptionKey(), GCMParameterSpec(128, combined.copyOfRange(0, IV_LENGTH)))
        val value = String(cipher.doFinal(combined.copyOfRange(IV_LENGTH, combined.size)), Charsets.UTF_8)
        val separator = value.indexOf('|')
        require(separator > 0)
        val expiry = value.substring(0, separator).toLong()
        if (expiry <= System.currentTimeMillis()) {
            clearDocumentQrUrl(key)
            null
        } else value.substring(separator + 1).takeIf { it.startsWith("https://") }
    }.getOrNull()

    fun clearDocumentQrUrl(key: String) {
        preferences.edit().remove("document_qr_" + key).apply()
    }


    fun saveRefreshToken(token: String) {
        require(token.isNotBlank()) { "Refresh token is empty." }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, encryptionKey())
        val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val combined = cipher.iv + encrypted
        preferences.edit().putString("encrypted_refresh_token", Base64.encodeToString(combined, Base64.NO_WRAP)).apply()
    }

    fun readRefreshToken(): String? = runCatching {
        val stored = preferences.getString("encrypted_refresh_token", null) ?: return null
        val combined = Base64.decode(stored, Base64.NO_WRAP)
        require(combined.size > IV_LENGTH) { "Stored refresh token is invalid." }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, encryptionKey(), GCMParameterSpec(128, combined.copyOfRange(0, IV_LENGTH)))
        String(cipher.doFinal(combined.copyOfRange(IV_LENGTH, combined.size)), Charsets.UTF_8)
    }.getOrNull()

    fun clearRefreshToken() {
        preferences.edit().remove("encrypted_refresh_token").apply()
    }

    fun clearToken() {
        preferences.edit().remove(TOKEN_KEY).apply()
    }
}
