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
 * Supports YouTube (Google OAuth), Facebook Pages (Meta Graph), Instagram Login API,
 * and an optional user-supplied AI API key.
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

    fun getTokenExpiry(expiryKey: String): Long? {
        val value = prefs.getLong(expiryKey, 0L)
        return value.takeIf { it > 0L }
    }

    fun setTokenExpiry(expiryKey: String, expiresInSeconds: Long) {
        val expiry = if (expiresInSeconds > 0L) {
            System.currentTimeMillis() + (expiresInSeconds * 1000L) - 60_000L
        } else {
            0L
        }
        prefs.edit().putLong(expiryKey, expiry).apply()
    }

    fun setActiveOAuthProvider(provider: String) {
        prefs.edit().putString(KEY_ACTIVE_OAUTH_PROVIDER, provider).apply()
    }

    fun getActiveOAuthProvider(): String? = prefs.getString(KEY_ACTIVE_OAUTH_PROVIDER, null)

    // ---- YouTube (Google OAuth) ----
    fun clearYouTubeTokens() {
        remove(KEY_YOUTUBE_ACCESS_TOKEN)
        remove(KEY_YOUTUBE_REFRESH_TOKEN)
        prefs.edit().remove(KEY_YOUTUBE_TOKEN_EXPIRY).apply()
    }

    fun saveYouTubeAccessToken(token: String, expiresInSeconds: Long) {
        saveSecret(KEY_YOUTUBE_ACCESS_TOKEN, token)
        setTokenExpiry(KEY_YOUTUBE_TOKEN_EXPIRY, expiresInSeconds)
    }

    fun getYouTubeAccessToken(): String? = getSecret(KEY_YOUTUBE_ACCESS_TOKEN)

    fun getYouTubeTokenExpiry(): Long? = getTokenExpiry(KEY_YOUTUBE_TOKEN_EXPIRY)

    fun isYouTubeTokenValid(): Boolean {
        val token = getYouTubeAccessToken()
        val expiry = prefs.getLong(KEY_YOUTUBE_TOKEN_EXPIRY, 0L)
        return !token.isNullOrBlank() && System.currentTimeMillis() < expiry
    }

    fun saveOAuthClientId(clientId: String) {
        prefs.edit().putString(KEY_OAUTH_CLIENT_ID, clientId.trim()).apply()
    }

    fun getOAuthClientId(): String = prefs.getString(KEY_OAUTH_CLIENT_ID, "").orEmpty()

    // ---- Facebook Pages (Meta Graph API) ----
    fun saveMetaAppId(appId: String) {
        prefs.edit().putString(KEY_META_APP_ID, appId.trim()).apply()
    }

    fun getMetaAppId(): String = prefs.getString(KEY_META_APP_ID, "").orEmpty()

    fun saveFacebookUserToken(token: String, expiresInSeconds: Long) {
        saveSecret(KEY_FB_USER_TOKEN, token)
        setTokenExpiry(KEY_FB_USER_TOKEN_EXPIRY, expiresInSeconds)
    }

    fun getFacebookUserToken(): String? = getSecret(KEY_FB_USER_TOKEN)

    fun getFacebookTokenExpiry(): Long? = getTokenExpiry(KEY_FB_USER_TOKEN_EXPIRY)

    fun isFacebookUserTokenValid(): Boolean {
        val token = getFacebookUserToken()
        val expiry = prefs.getLong(KEY_FB_USER_TOKEN_EXPIRY, 0L)
        return !token.isNullOrBlank() && (expiry == 0L || System.currentTimeMillis() < expiry)
    }

    fun saveSelectedFacebookPage(pageId: String, pageName: String, pageToken: String) {
        prefs.edit()
            .putString(KEY_FB_PAGE_ID, pageId.trim())
            .putString(KEY_FB_PAGE_NAME, pageName.trim())
            .apply()
        saveSecret(KEY_FB_PAGE_TOKEN, pageToken)
    }

    fun getSelectedFacebookPageId(): String? = prefs.getString(KEY_FB_PAGE_ID, null)?.takeIf { it.isNotBlank() }

    fun getSelectedFacebookPageName(): String? = prefs.getString(KEY_FB_PAGE_NAME, null)?.takeIf { it.isNotBlank() }

    fun getSelectedFacebookPageToken(): String? = getSecret(KEY_FB_PAGE_TOKEN)

    fun clearFacebookTokens() {
        remove(KEY_FB_USER_TOKEN)
        remove(KEY_FB_PAGE_TOKEN)
        remove(KEY_FB_OAUTH_STATE)
        prefs.edit()
            .remove(KEY_FB_USER_TOKEN_EXPIRY)
            .remove(KEY_FB_PAGE_ID)
            .remove(KEY_FB_PAGE_NAME)
            .apply()
    }

    // ---- Instagram Professional (Instagram Login API) ----
    fun saveInstagramAppId(appId: String) {
        prefs.edit().putString(KEY_IG_APP_ID, appId.trim()).apply()
    }

    fun getInstagramAppId(): String = prefs.getString(KEY_IG_APP_ID, "").orEmpty()

    fun saveInstagramToken(
        token: String,
        expiresInSeconds: Long,
        userId: String = "",
        username: String = "",
        accountType: String = ""
    ) {
        saveSecret(KEY_IG_ACCESS_TOKEN, token)
        setTokenExpiry(KEY_IG_TOKEN_EXPIRY, expiresInSeconds)
        prefs.edit().apply {
            if (userId.isNotBlank()) putString(KEY_IG_USER_ID, userId)
            if (username.isNotBlank()) putString(KEY_IG_USERNAME, username)
            if (accountType.isNotBlank()) putString(KEY_IG_ACCOUNT_TYPE, accountType)
            apply()
        }
    }

    fun getInstagramAccessToken(): String? = getSecret(KEY_IG_ACCESS_TOKEN)

    fun getInstagramTokenExpiry(): Long? = getTokenExpiry(KEY_IG_TOKEN_EXPIRY)

    fun isInstagramTokenValid(): Boolean {
        val token = getInstagramAccessToken()
        val expiry = prefs.getLong(KEY_IG_TOKEN_EXPIRY, 0L)
        return !token.isNullOrBlank() && (expiry == 0L || System.currentTimeMillis() < expiry)
    }

    fun getInstagramUserId(): String? = prefs.getString(KEY_IG_USER_ID, null)?.takeIf { it.isNotBlank() }

    fun getInstagramUsername(): String? = prefs.getString(KEY_IG_USERNAME, null)?.takeIf { it.isNotBlank() }

    fun getInstagramAccountType(): String = prefs.getString(KEY_IG_ACCOUNT_TYPE, "").orEmpty()

    fun clearInstagramTokens() {
        remove(KEY_IG_ACCESS_TOKEN)
        remove(KEY_IG_OAUTH_STATE)
        prefs.edit()
            .remove(KEY_IG_TOKEN_EXPIRY)
            .remove(KEY_IG_USER_ID)
            .remove(KEY_IG_USERNAME)
            .remove(KEY_IG_ACCOUNT_TYPE)
            .apply()
    }

    // ---- Optional User-Configured AI Provider (zero mandatory key) ----
    fun saveOptionalAiConfig(endpointUrl: String, model: String, apiKey: String) {
        prefs.edit()
            .putString(KEY_AI_ENDPOINT, endpointUrl.trim())
            .putString(KEY_AI_MODEL, model.trim())
            .apply()
        if (apiKey.isNotBlank()) {
            saveSecret(KEY_AI_API_KEY, apiKey.trim())
        }
    }

    fun clearOptionalAiConfig() {
        remove(KEY_AI_API_KEY)
        prefs.edit()
            .remove(KEY_AI_ENDPOINT)
            .remove(KEY_AI_MODEL)
            .apply()
    }

    fun getOptionalAiEndpoint(): String = prefs.getString(KEY_AI_ENDPOINT, "").orEmpty()

    fun getOptionalAiModel(): String = prefs.getString(KEY_AI_MODEL, "").orEmpty()

    fun getOptionalAiApiKey(): String? = getSecret(KEY_AI_API_KEY)

    fun isOptionalAiConfigured(): Boolean =
        getOptionalAiEndpoint().isNotBlank() && !getOptionalAiApiKey().isNullOrBlank()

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

        const val KEY_ACTIVE_OAUTH_PROVIDER = "active_oauth_provider"

        // YouTube
        const val KEY_YOUTUBE_ACCESS_TOKEN = "yt_access_token"
        const val KEY_YOUTUBE_REFRESH_TOKEN = "yt_refresh_token"
        const val KEY_YOUTUBE_TOKEN_EXPIRY = "yt_token_expiry"
        const val KEY_OAUTH_CLIENT_ID = "yt_oauth_client_id"
        const val KEY_PKCE_VERIFIER = "yt_pkce_verifier"
        const val KEY_OAUTH_STATE = "yt_oauth_state"

        // Facebook Page (Meta Graph)
        const val KEY_META_APP_ID = "meta_app_id"
        const val KEY_FB_USER_TOKEN = "fb_user_token"
        const val KEY_FB_USER_TOKEN_EXPIRY = "fb_user_token_expiry"
        const val KEY_FB_PAGE_ID = "fb_page_id"
        const val KEY_FB_PAGE_NAME = "fb_page_name"
        const val KEY_FB_PAGE_TOKEN = "fb_page_token"
        const val KEY_FB_OAUTH_STATE = "fb_oauth_state"

        // Instagram Professional (Instagram Login API)
        const val KEY_IG_APP_ID = "ig_app_id"
        const val KEY_IG_ACCESS_TOKEN = "ig_access_token"
        const val KEY_IG_TOKEN_EXPIRY = "ig_token_expiry"
        const val KEY_IG_USER_ID = "ig_user_id"
        const val KEY_IG_USERNAME = "ig_username"
        const val KEY_IG_ACCOUNT_TYPE = "ig_account_type"
        const val KEY_IG_OAUTH_STATE = "ig_oauth_state"

        // Optional User-Supplied AI Provider
        const val KEY_AI_ENDPOINT = "opt_ai_endpoint"
        const val KEY_AI_MODEL = "opt_ai_model"
        const val KEY_AI_API_KEY = "opt_ai_api_key"
    }
}
