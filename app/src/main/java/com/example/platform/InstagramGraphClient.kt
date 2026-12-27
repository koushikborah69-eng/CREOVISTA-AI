package com.example.platform

import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.example.data.local.SecureTokenStore
import com.example.domain.model.RecentMediaStat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class InstagramProfileInfo(
    val userId: String,
    val username: String,
    val accountType: String,
    val followersCount: Long?,
    val mediaCount: Long?,
    val recentMedia: List<RecentMediaStat>,
    val note: String
)

data class InstagramPublishResult(
    val mediaId: String,
    val mediaType: String,
    val statusMessage: String
)

/**
 * Official Instagram API with Instagram Login (graph.instagram.com) client.
 * - Supports Creator & Business accounts WITHOUT requiring a linked Facebook Page.
 * - Never embeds app secrets or access tokens inside the APK.
 * - Note on public URL publishing: Meta's Instagram Content Publishing API requires a publicly
 *   reachable HTTPS media_url for image/video/Reel containers. When publishing local-only files,
 *   the app honestly falls back to the official Instagram Share Intent.
 */
class InstagramGraphClient(
    private val tokenStore: SecureTokenStore
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    fun isAppConfigured(): Boolean = tokenStore.getInstagramAppId().isNotBlank()

    fun saveAppId(appId: String) {
        tokenStore.saveInstagramAppId(appId)
    }

    fun getAppId(): String = tokenStore.getInstagramAppId()

    fun isConnected(): Boolean = tokenStore.isInstagramTokenValid()

    fun buildAuthorizationIntent(): Result<Intent> = runCatching {
        val appId = tokenStore.getInstagramAppId()
        require(appId.isNotBlank()) {
            "Configure your Instagram App ID first in Instagram Studio or Account Manager."
        }
        val state = generateStateToken()
        tokenStore.saveSecret(SecureTokenStore.KEY_IG_OAUTH_STATE, state)
        tokenStore.setActiveOAuthProvider("INSTAGRAM")

        val authUri = Uri.parse("https://www.instagram.com/oauth/authorize").buildUpon()
            .appendQueryParameter("enable_fb_login", "0")
            .appendQueryParameter("force_authentication", "1")
            .appendQueryParameter("client_id", appId)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("response_type", "token")
            .appendQueryParameter("scope", SCOPES)
            .appendQueryParameter("state", state)
            .build()

        Intent(Intent.ACTION_VIEW, authUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /**
     * Allows user to manually paste a valid short/long-lived Instagram Login User Access Token
     * (generated from Meta Developer App Dashboard for testing) into the encrypted Android Keystore vault.
     */
    suspend fun saveUserAccessTokenAndVerify(token: String, expiresInDays: Long = 60L): Result<InstagramProfileInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleaned = token.trim()
                require(cleaned.length >= 20) { "Enter a valid Instagram User Access Token." }
                tokenStore.saveInstagramToken(
                    token = cleaned,
                    expiresInSeconds = expiresInDays * 24L * 3600L
                )
                fetchProfileAndMedia().getOrElse { err ->
                    tokenStore.clearInstagramTokens()
                    throw err
                }
            }
        }

    suspend fun handleOAuthRedirect(uri: Uri): Result<InstagramProfileInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val params = parseFragmentOrQuery(uri)
            val error = params["error_description"] ?: params["error"]
            if (!error.isNullOrBlank()) {
                error("Instagram OAuth declined or failed: $error")
            }
            val expectedState = tokenStore.getSecret(SecureTokenStore.KEY_IG_OAUTH_STATE)
            val returnedState = params["state"]
            if (!expectedState.isNullOrBlank() && returnedState != expectedState) {
                error("Instagram OAuth state verification failed. Please retry.")
            }
            val token = params["access_token"]
            if (token.isNullOrBlank()) {
                error("Instagram returned no access token (authorization-code exchange requires a secure backend to keep App Secret off-device). You can paste a valid Instagram User Access Token in Instagram Studio.")
            }
            val expiresIn = params["expires_in"]?.toLongOrNull() ?: 3600L
            tokenStore.saveInstagramToken(token, expiresIn)
            tokenStore.remove(SecureTokenStore.KEY_IG_OAUTH_STATE)

            fetchProfileAndMedia().getOrThrow()
        }
    }

    suspend fun fetchProfileAndMedia(): Result<InstagramProfileInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val token = tokenStore.getInstagramAccessToken()
                ?: error("Instagram account not connected. Authorize or add your token first.")
            if (!tokenStore.isInstagramTokenValid()) {
                error("Instagram access token expired. Please reconnect.")
            }

            val meUrl = "https://graph.instagram.com/$GRAPH_VERSION/me" +
                "?fields=user_id,username,account_type,followers_count,media_count" +
                "&access_token=${Uri.encode(token)}"

            val userId: String
            val username: String
            val accountType: String
            var followersCount: Long? = null
            var mediaCount: Long? = null

            client.newCall(Request.Builder().url(meUrl).get().build()).execute().use { res ->
                val bodyStr = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throwInstagramError(res.code, bodyStr, "Instagram profile lookup failed")
                }
                val json = JSONObject(bodyStr)
                userId = json.optString("user_id").ifBlank { json.optString("id") }
                username = json.optString("username", "creator")
                accountType = json.optString("account_type", "PROFESSIONAL")
                if (json.has("followers_count")) followersCount = json.optLong("followers_count")
                if (json.has("media_count")) mediaCount = json.optLong("media_count")
            }

            tokenStore.saveInstagramToken(
                token = token,
                expiresInSeconds = 60L * 24L * 3600L,
                userId = userId,
                username = username,
                accountType = accountType
            )

            val recent = mutableListOf<RecentMediaStat>()
            var note = "Synced via official Instagram Login API ($GRAPH_VERSION)."
            val mediaUrl = "https://graph.instagram.com/$GRAPH_VERSION/me/media" +
                "?fields=id,caption,media_type,timestamp,permalink,like_count,comments_count" +
                "&limit=10&access_token=${Uri.encode(token)}"
            runCatching {
                client.newCall(Request.Builder().url(mediaUrl).get().build()).execute().use { res ->
                    if (!res.isSuccessful) {
                        note = "Profile loaded; media insights require instagram_business_basic / manage_insights permissions."
                        return@use
                    }
                    val arr = JSONObject(res.body?.string().orEmpty()).optJSONArray("data") ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val m = arr.getJSONObject(i)
                        recent.add(
                            RecentMediaStat(
                                id = m.optString("id"),
                                platform = "INSTAGRAM",
                                title = m.optString("caption").ifBlank { m.optString("media_type", "Media") }.take(64),
                                publishedAt = m.optString("timestamp").take(10),
                                views = null,
                                likes = if (m.has("like_count")) m.optLong("like_count") else null,
                                comments = if (m.has("comments_count")) m.optLong("comments_count") else null,
                                permalink = m.optString("permalink").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
            }

            InstagramProfileInfo(
                userId = userId,
                username = username,
                accountType = accountType,
                followersCount = followersCount,
                mediaCount = mediaCount,
                recentMedia = recent,
                note = note
            )
        }
    }

    /**
     * Publishes an Image or Reel via official Instagram Content Publishing API.
     * Requires a public HTTPS URL (`https://...`). Local-only files cannot be ingested
     * directly by Meta's servers — use InstagramShareHelper for local MP4/PNG files.
     */
    suspend fun publishHostedMedia(
        publicHttpsMediaUrl: String,
        caption: String,
        isReelVideo: Boolean
    ): Result<InstagramPublishResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanedUrl = publicHttpsMediaUrl.trim()
            require(cleanedUrl.startsWith("https://")) {
                "Instagram Graph API requires a public HTTPS media URL. For local phone files, use Official Instagram Share Intent instead."
            }
            val token = tokenStore.getInstagramAccessToken()
                ?: error("Instagram account not connected.")
            val userId = tokenStore.getInstagramUserId() ?: "me"

            val createForm = FormBody.Builder().apply {
                add("caption", caption.trim().take(2200))
                add("access_token", token)
                if (isReelVideo) {
                    add("media_type", "REELS")
                    add("video_url", cleanedUrl)
                } else {
                    add("image_url", cleanedUrl)
                }
            }.build()

            val containerId = client.newCall(
                Request.Builder()
                    .url("https://graph.instagram.com/$GRAPH_VERSION/$userId/media")
                    .post(createForm)
                    .build()
            ).execute().use { res ->
                val bodyStr = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throwInstagramError(res.code, bodyStr, "Instagram container creation failed")
                }
                JSONObject(bodyStr).optString("id").ifBlank {
                    error("Instagram API did not return a media container ID.")
                }
            }

            val publishForm = FormBody.Builder()
                .add("creation_id", containerId)
                .add("access_token", token)
                .build()

            val publishedId = client.newCall(
                Request.Builder()
                    .url("https://graph.instagram.com/$GRAPH_VERSION/$userId/media_publish")
                    .post(publishForm)
                    .build()
            ).execute().use { res ->
                val bodyStr = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throwInstagramError(res.code, bodyStr, "Instagram publish failed (video may still be processing or missing permissions)")
                }
                JSONObject(bodyStr).optString("id").ifBlank {
                    error("Instagram API did not confirm the published media ID.")
                }
            }

            InstagramPublishResult(
                mediaId = publishedId,
                mediaType = if (isReelVideo) "REELS" else "IMAGE",
                statusMessage = "Published to Instagram Professional (Media ID: $publishedId)"
            )
        }
    }

    fun disconnect() {
        tokenStore.clearInstagramTokens()
    }

    private fun throwInstagramError(code: Int, body: String, prefix: String): Nothing {
        val detail = runCatching {
            val err = JSONObject(body).optJSONObject("error")
            val msg = err?.optString("message").orEmpty()
            val errCode = err?.optInt("code", -1) ?: -1
            when {
                errCode == 190 || code == 401 -> "Instagram token expired or revoked. Please reconnect."
                errCode == 10 || errCode == 200 || code == 403 ->
                    "Missing Instagram permission or App Review approval ($msg). Verify instagram_business_content_publish."
                msg.isNotBlank() -> msg
                else -> "HTTP $code"
            }
        }.getOrDefault("HTTP $code")
        error("$prefix: $detail")
    }

    private fun parseFragmentOrQuery(uri: Uri): Map<String, String> {
        val map = mutableMapOf<String, String>()
        uri.queryParameterNames.forEach { key ->
            uri.getQueryParameter(key)?.let { map[key] = it }
        }
        val fragment = uri.encodedFragment.orEmpty()
        if (fragment.isNotBlank()) {
            fragment.split("&").forEach { pair ->
                val idx = pair.indexOf('=')
                if (idx > 0) {
                    map[Uri.decode(pair.substring(0, idx))] = Uri.decode(pair.substring(idx + 1))
                }
            }
        }
        return map
    }

    private fun generateStateToken(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    companion object {
        const val GRAPH_VERSION = "v21.0"
        const val REDIRECT_URI = "com.koushik.aisocialcreator://oauth2redirect/instagram"
        const val SCOPES = "instagram_business_basic,instagram_business_content_publish,instagram_business_manage_insights"
    }
}
