package com.example.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware/Keystore-backed AES-256-GCM encrypted token store.
 * Never logs token values or embeds secrets in APK resources.
 */
class SecureTokenStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val keyStore: KeyStore by lazy {
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    }

    fun saveSecret(key: String, value: String) {
        if (value.isBlank()) {
            remove(key)
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val encoded = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        prefs.edit().putString(key, encoded).apply()
    }

    fun getSecret(key: String): String? {
        val stored = prefs.getString(key, null) ?: return null
        val parts = stored.split(":")
        if (parts.size != 2) return null
        return runCatching {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrNull()
    }

    fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    fun clearYouTubeTokens() {
        remove(KEY_YOUTUBE_ACCESS_TOKEN)
        remove(KEY_YOUTUBE_REFRESH_TOKEN)
        prefs.edit().remove(KEY_YOUTUBE_TOKEN_EXPIRY).apply()
    }

    fun saveYouTubeAccessToken(token: String, expiresInSeconds: Long) {
        saveSecret(KEY_YOUTUBE_ACCESS_TOKEN, token)
        val expiry = System.currentTimeMillis() + (expiresInSeconds * 1000L) - 60_000L
        prefs.edit().putLong(KEY_YOUTUBE_TOKEN_EXPIRY, expiry).apply()
    }

    fun getYouTubeAccessToken(): String? = getSecret(KEY_YOUTUBE_ACCESS_TOKEN)

    fun isYouTubeTokenValid(): Boolean {
        val token = getYouTubeAccessToken()
        val expiry = prefs.getLong(KEY_YOUTUBE_TOKEN_EXPIRY, 0L)
        return !token.isNullOrBlank() && System.currentTimeMillis() < expiry
    }

    fun saveOAuthClientId(clientId: String) {
        prefs.edit().putString(KEY_OAUTH_CLIENT_ID, clientId.trim()).apply()
    }

    fun getOAuthClientId(): String = prefs.getString(KEY_OAUTH_CLIENT_ID, "").orEmpty()

    private fun getOrCreateSecretKey(): SecretKey {
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val PREFS_NAME = "secure_creator_vault"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "ai_social_creator_vault_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        const val KEY_YOUTUBE_ACCESS_TOKEN = "yt_access_token"
        const val KEY_YOUTUBE_REFRESH_TOKEN = "yt_refresh_token"
        const val KEY_YOUTUBE_TOKEN_EXPIRY = "yt_token_expiry"
        const val KEY_OAUTH_CLIENT_ID = "yt_oauth_client_id"
        const val KEY_PKCE_VERIFIER = "yt_pkce_verifier"
        const val KEY_OAUTH_STATE = "yt_oauth_state"
    }
}
