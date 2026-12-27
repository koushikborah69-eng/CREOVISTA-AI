package com.example.platform

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.example.data.local.SecureTokenStore
import com.example.domain.model.RecentMediaStat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class YouTubeChannelInfo(
    val channelId: String,
    val title: String,
    val handle: String,
    val subscriberCount: Long?,
    val videoCount: Long?,
    val viewCount: Long?,
    val subscribersHidden: Boolean,
    val uploadsPlaylistId: String? = null
)

data class YouTubeUploadResult(
    val videoId: String,
    val videoUrl: String,
    val privacyStatus: String,
    val thumbnailUploaded: Boolean = false,
    val thumbnailNote: String? = null
)

/**
 * Official Google OAuth 2.0 (PKCE) + YouTube Data API v3 client.
 * - Never embeds client secrets or private keys in the APK.
 * - Stores OAuth tokens encrypted in Android Keystore via SecureTokenStore.
 * - Supports recent video stats lookup and custom thumbnail uploads.
 */
class YouTubeOAuthClient(
    private val context: Context,
    private val tokenStore: SecureTokenStore
) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    fun isClientConfigured(): Boolean = tokenStore.getOAuthClientId().isNotBlank()

    fun saveClientId(clientId: String) {
        tokenStore.saveOAuthClientId(clientId)
    }

    fun getClientId(): String = tokenStore.getOAuthClientId()

    fun getTokenExpiry(): Long? = tokenStore.getYouTubeTokenExpiry()

    fun buildAuthorizationIntent(): Result<Intent> = runCatching {
        val clientId = tokenStore.getOAuthClientId()
        require(clientId.isNotBlank()) {
            "Configure your Google Cloud OAuth Client ID first before connecting."
        }
        val verifier = generateCodeVerifier()
        val challenge = generateCodeChallenge(verifier)
        val state = generateStateToken()
        tokenStore.saveSecret(SecureTokenStore.KEY_PKCE_VERIFIER, verifier)
        tokenStore.saveSecret(SecureTokenStore.KEY_OAUTH_STATE, state)
        tokenStore.setActiveOAuthProvider("YOUTUBE")

        val authUri = Uri.parse(AUTH_ENDPOINT).buildUpon()
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("scope", SCOPES)
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("state", state)
            .appendQueryParameter("access_type", "offline")
            .appendQueryParameter("prompt", "consent")
            .build()

        Intent(Intent.ACTION_VIEW, authUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    suspend fun handleOAuthRedirect(uri: Uri): Result<YouTubeChannelInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val error = uri.getQueryParameter("error")
            if (!error.isNullOrBlank()) {
                error("Google OAuth declined or failed: $error")
            }
            val code = uri.getQueryParameter("code")
                ?: error("Missing authorization code in OAuth redirect.")
            val returnedState = uri.getQueryParameter("state")
            val expectedState = tokenStore.getSecret(SecureTokenStore.KEY_OAUTH_STATE)
            if (expectedState.isNullOrBlank() || returnedState != expectedState) {
                error("OAuth state verification failed. Please retry connecting.")
            }
            val verifier = tokenStore.getSecret(SecureTokenStore.KEY_PKCE_VERIFIER)
                ?: error("Missing PKCE verifier. Please restart the sign-in flow.")
            val clientId = tokenStore.getOAuthClientId()
            require(clientId.isNotBlank()) { "OAuth Client ID is missing." }

            val form = FormBody.Builder()
                .add("client_id", clientId)
                .add("code", code)
                .add("code_verifier", verifier)
                .add("grant_type", "authorization_code")
                .add("redirect_uri", REDIRECT_URI)
                .build()

            val request = Request.Builder()
                .url(TOKEN_ENDPOINT)
                .post(form)
                .build()

            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("Token exchange failed (${response.code}). Verify OAuth redirect URI & SHA-1 in Google Cloud Console.")
                }
                val json = JSONObject(bodyStr)
                val accessToken = json.optString("access_token")
                val expiresIn = json.optLong("expires_in", 3600L)
                val refreshToken = json.optString("refresh_token")
                if (accessToken.isBlank()) {
                    error("OAuth token response did not include an access token.")
                }
                tokenStore.saveYouTubeAccessToken(accessToken, expiresIn)
                if (refreshToken.isNotBlank()) {
                    tokenStore.saveSecret(SecureTokenStore.KEY_YOUTUBE_REFRESH_TOKEN, refreshToken)
                }
                tokenStore.remove(SecureTokenStore.KEY_PKCE_VERIFIER)
                tokenStore.remove(SecureTokenStore.KEY_OAUTH_STATE)
            }

            fetchMyChannel().getOrThrow()
        }
    }

    suspend fun fetchMyChannel(): Result<YouTubeChannelInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val token = getValidAccessToken()
                ?: error("Not signed in to YouTube. Connect your Google account first.")
            val request = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics,contentDetails&mine=true")
                .header("Authorization", "Bearer $token")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throwYouTubeApiError(response.code, bodyStr, "Channel lookup failed")
                }
                val root = JSONObject(bodyStr)
                val items = root.optJSONArray("items") ?: JSONArray()
                if (items.length() == 0) {
                    error("No YouTube channel found on this Google account.")
                }
                val first = items.getJSONObject(0)
                val snippet = first.optJSONObject("snippet") ?: JSONObject()
                val stats = first.optJSONObject("statistics") ?: JSONObject()
                val uploadsPlaylistId = first.optJSONObject("contentDetails")
                    ?.optJSONObject("relatedPlaylists")
                    ?.optString("uploads")
                    ?.takeIf { it.isNotBlank() }
                val hiddenSubs = stats.optBoolean("hiddenSubscriberCount", false)
                YouTubeChannelInfo(
                    channelId = first.optString("id"),
                    title = snippet.optString("title", "smooth ff gaming"),
                    handle = snippet.optString("customUrl", "smooth_ff009"),
                    subscriberCount = if (hiddenSubs) null else stats.optString("subscriberCount").toLongOrNull(),
                    videoCount = stats.optString("videoCount").toLongOrNull(),
                    viewCount = stats.optString("viewCount").toLongOrNull(),
                    subscribersHidden = hiddenSubs,
                    uploadsPlaylistId = uploadsPlaylistId
                )
            }
        }
    }

    suspend fun fetchRecentVideos(maxResults: Int = 10): Result<List<RecentMediaStat>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = getValidAccessToken()
                ?: error("Not signed in to YouTube.")
            val channel = fetchMyChannel().getOrThrow()
            val playlistId = channel.uploadsPlaylistId ?: return@runCatching emptyList()

            val listReq = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/playlistItems?part=contentDetails&maxResults=${maxResults.coerceIn(1, 20)}&playlistId=$playlistId")
                .header("Authorization", "Bearer $token")
                .get()
                .build()

            val videoIds = client.newCall(listReq).execute().use { res ->
                val bodyStr = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throwYouTubeApiError(res.code, bodyStr, "Could not list recent uploads")
                }
                val items = JSONObject(bodyStr).optJSONArray("items") ?: JSONArray()
                buildList {
                    for (i in 0 until items.length()) {
                        val vid = items.getJSONObject(i)
                            .optJSONObject("contentDetails")
                            ?.optString("videoId")
                            .orEmpty()
                        if (vid.isNotBlank()) add(vid)
                    }
                }
            }
            if (videoIds.isEmpty()) return@runCatching emptyList()

            val statsReq = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/videos?part=snippet,statistics&id=${videoIds.joinToString(",")}")
                .header("Authorization", "Bearer $token")
                .get()
                .build()

            client.newCall(statsReq).execute().use { res ->
                val bodyStr = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throwYouTubeApiError(res.code, bodyStr, "Could not fetch video metrics")
                }
                val items = JSONObject(bodyStr).optJSONArray("items") ?: JSONArray()
                buildList {
                    for (i in 0 until items.length()) {
                        val v = items.getJSONObject(i)
                        val id = v.optString("id")
                        val snip = v.optJSONObject("snippet") ?: JSONObject()
                        val st = v.optJSONObject("statistics") ?: JSONObject()
                        add(
                            RecentMediaStat(
                                id = id,
                                platform = "YOUTUBE",
                                title = snip.optString("title", "Untitled Video"),
                                publishedAt = snip.optString("publishedAt").take(10),
                                views = st.optString("viewCount").toLongOrNull(),
                                likes = st.optString("likeCount").toLongOrNull(),
                                comments = st.optString("commentCount").toLongOrNull(),
                                permalink = "https://youtu.be/$id"
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun uploadVideo(
        file: File,
        title: String,
        description: String,
        tags: List<String>,
        privacyStatus: String = "private",
        categoryId: String = "20",
        thumbnailFile: File? = null,
        onProgress: (Int) -> Unit = {}
    ): Result<YouTubeUploadResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(file.exists() && file.length() > 0L) {
                "Video file does not exist or is empty."
            }
            val token = getValidAccessToken()
                ?: error("YouTube account not connected. Authorize via Google OAuth first.")

            val metadata = JSONObject().apply {
                put("snippet", JSONObject().apply {
                    put("title", title.trim().take(100))
                    put("description", description.trim().take(5000))
                    if (tags.isNotEmpty()) {
                        put("tags", JSONArray(tags.take(15)))
                    }
                    put("categoryId", categoryId.ifBlank { "20" })
                })
                put("status", JSONObject().apply {
                    put("privacyStatus", privacyStatus)
                })
            }

            onProgress(10)

            val initReq = Request.Builder()
                .url("https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status")
                .header("Authorization", "Bearer $token")
                .header("X-Upload-Content-Type", "video/mp4")
                .header("X-Upload-Content-Length", file.length().toString())
                .post(metadata.toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .build()

            val uploadUrl = client.newCall(initReq).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throwYouTubeApiError(response.code, bodyStr, "Upload initialization failed")
                }
                response.header("Location")
                    ?: error("YouTube API did not return a resumable upload session URL.")
            }

            onProgress(35)

            val uploadReq = Request.Builder()
                .url(uploadUrl)
                .header("Content-Type", "video/mp4")
                .put(file.asRequestBody("video/mp4".toMediaType()))
                .build()

            val videoId = client.newCall(uploadReq).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throwYouTubeApiError(response.code, bodyStr, "Video upload failed")
                }
                onProgress(85)
                val json = JSONObject(bodyStr)
                val id = json.optString("id")
                if (id.isBlank()) {
                    error("Upload completed without returning a video ID.")
                }
                id
            }

            var thumbUploaded = false
            var thumbNote: String? = null
            if (thumbnailFile != null && thumbnailFile.exists() && thumbnailFile.length() > 0L) {
                uploadThumbnail(videoId, thumbnailFile, token)
                    .onSuccess {
                        thumbUploaded = true
                        thumbNote = "Custom thumbnail uploaded."
                    }
                    .onFailure { err ->
                        thumbUploaded = false
                        thumbNote = "Video uploaded, but thumbnail failed (channel verification required for custom thumbnails): ${err.message}"
                    }
            }
            onProgress(100)

            YouTubeUploadResult(
                videoId = videoId,
                videoUrl = "https://youtu.be/$videoId",
                privacyStatus = privacyStatus,
                thumbnailUploaded = thumbUploaded,
                thumbnailNote = thumbNote
            )
        }
    }

    private fun uploadThumbnail(videoId: String, file: File, token: String): Result<Unit> = runCatching {
        val mime = if (file.name.lowercase().endsWith(".png")) "image/png" else "image/jpeg"
        val req = Request.Builder()
            .url("https://www.googleapis.com/upload/youtube/v3/thumbnails/set?videoId=$videoId")
            .header("Authorization", "Bearer $token")
            .header("Content-Type", mime)
            .post(file.asRequestBody(mime.toMediaType()))
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                throwYouTubeApiError(res.code, res.body?.string().orEmpty(), "Thumbnail upload failed")
            }
        }
    }

    fun disconnect() {
        tokenStore.clearYouTubeTokens()
    }

    private fun getValidAccessToken(): String? {
        if (tokenStore.isYouTubeTokenValid()) {
            return tokenStore.getYouTubeAccessToken()
        }
        val refreshToken = tokenStore.getSecret(SecureTokenStore.KEY_YOUTUBE_REFRESH_TOKEN)
            ?: return null
        val clientId = tokenStore.getOAuthClientId()
        if (clientId.isBlank()) return null

        return runCatching {
            val form = FormBody.Builder()
                .add("client_id", clientId)
                .add("refresh_token", refreshToken)
                .add("grant_type", "refresh_token")
                .build()
            val req = Request.Builder()
                .url(TOKEN_ENDPOINT)
                .post(form)
                .build()
            client.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val json = JSONObject(response.body?.string().orEmpty())
                val newAccess = json.optString("access_token")
                val expiresIn = json.optLong("expires_in", 3600L)
                if (newAccess.isNotBlank()) {
                    tokenStore.saveYouTubeAccessToken(newAccess, expiresIn)
                    newAccess
                } else null
            }
        }.getOrNull()
    }

    private fun throwYouTubeApiError(code: Int, body: String, prefix: String): Nothing {
        val reason = runCatching {
            val errObj = JSONObject(body).optJSONObject("error")
            val msg = errObj?.optString("message").orEmpty()
            val detail = errObj?.optJSONArray("errors")?.optJSONObject(0)?.optString("reason").orEmpty()
            when {
                detail.contains("quotaExceeded", ignoreCase = true) ->
                    "YouTube Data API daily quota exceeded. Try again after quota reset."
                code == 401 -> "OAuth session expired or revoked. Please reconnect."
                msg.isNotBlank() -> msg
                else -> "HTTP $code"
            }
        }.getOrDefault("HTTP $code")
        error("$prefix: $reason")
    }

    private fun generateCodeVerifier(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun generateCodeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun generateStateToken(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    companion object {
        const val REDIRECT_URI = "com.koushik.aisocialcreator://oauth2redirect"
        private const val AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth"
        private const val TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token"
        private const val SCOPES =
            "https://www.googleapis.com/auth/youtube.upload https://www.googleapis.com/auth/youtube.readonly"
    }
}
