package com.example.platform

import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.example.data.local.SecureTokenStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class FacebookPageInfo(
    val pageId: String,
    val name: String,
    val category: String,
    val followersCount: Long?,
    val fanCount: Long?,
    val accessToken: String
)

data class FacebookPublishResult(
    val postId: String,
    val pageName: String,
    val permalinkUrl: String?
)

data class FacebookPageInsights(
    val pageId: String,
    val pageName: String,
    val followersCount: Long?,
    val impressions: Long?,
    val engagements: Long?,
    val recentPosts: List<com.example.domain.model.RecentMediaStat>,
    val note: String
)

/**
 * Official Meta OAuth + Graph API v21.0 client for Facebook Pages ONLY.
 * - Never scrapes Facebook or embeds app secrets / access tokens in the APK.
 * - Uses official scopes (pages_show_list, pages_read_engagement, pages_manage_posts, read_insights).
 * - Clearly surfaces missing permissions / Meta App Review requirements.
 */
class FacebookGraphClient(
    private val tokenStore: SecureTokenStore
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    fun isAppConfigured(): Boolean = tokenStore.getMetaAppId().isNotBlank()

    fun saveAppId(appId: String) {
        tokenStore.saveMetaAppId(appId)
    }

    fun getAppId(): String = tokenStore.getMetaAppId()

    fun isConnected(): Boolean =
        tokenStore.isFacebookUserTokenValid() || !tokenStore.getSelectedFacebookPageToken().isNullOrBlank()

    fun buildAuthorizationIntent(): Result<Intent> = runCatching {
        val appId = tokenStore.getMetaAppId()
        require(appId.isNotBlank()) {
            "Configure your Meta App ID first in Facebook Studio or Account Manager."
        }
        val state = generateStateToken()
        tokenStore.saveSecret(SecureTokenStore.KEY_FB_OAUTH_STATE, state)
        tokenStore.setActiveOAuthProvider("FACEBOOK")

        // Implicit/token response flow avoids embedding Meta App Secret inside the Android APK.
        val authUri = Uri.parse("https://www.facebook.com/$GRAPH_VERSION/dialog/oauth").buildUpon()
            .appendQueryParameter("client_id", appId)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("state", state)
            .appendQueryParameter("response_type", "token")
            .appendQueryParameter("scope", SCOPES)
            .build()

        Intent(Intent.ACTION_VIEW, authUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    suspend fun handleOAuthRedirect(uri: Uri): Result<List<FacebookPageInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            val fragmentParams = parseFragmentOrQuery(uri)
            val error = fragmentParams["error_description"] ?: fragmentParams["error"]
            if (!error.isNullOrBlank()) {
                error("Meta OAuth declined or failed: $error")
            }
            val expectedState = tokenStore.getSecret(SecureTokenStore.KEY_FB_OAUTH_STATE)
            val returnedState = fragmentParams["state"]
            if (!expectedState.isNullOrBlank() && returnedState != expectedState) {
                error("Meta OAuth state verification failed. Please retry connecting.")
            }
            val accessToken = fragmentParams["access_token"]
                ?: error("No access token returned by Meta OAuth. Verify redirect URI ($REDIRECT_URI) and App Mode in Meta Developers.")
            val expiresIn = fragmentParams["expires_in"]?.toLongOrNull() ?: 3600L

            tokenStore.saveFacebookUserToken(accessToken, expiresIn)
            tokenStore.remove(SecureTokenStore.KEY_FB_OAUTH_STATE)

            fetchManagedPages().getOrThrow()
        }
    }

    suspend fun fetchManagedPages(): Result<List<FacebookPageInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            val userToken = tokenStore.getFacebookUserToken()
                ?: error("Connect your Meta account first to list Facebook Pages.")
            if (!tokenStore.isFacebookUserTokenValid()) {
                error("Facebook session expired. Please reconnect your Meta account.")
            }
            val url = "https://graph.facebook.com/$GRAPH_VERSION/me/accounts" +
                "?fields=id,name,category,followers_count,fan_count,access_token" +
                "&access_token=${Uri.encode(userToken)}"
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throwMetaError(response.code, bodyStr, "Could not load Facebook Pages")
                }
                val data = JSONObject(bodyStr).optJSONArray("data") ?: JSONArray()
                buildList {
                    for (i in 0 until data.length()) {
                        val obj = data.getJSONObject(i)
                        add(
                            FacebookPageInfo(
                                pageId = obj.optString("id"),
                                name = obj.optString("name", "Facebook Page"),
                                category = obj.optString("category", "Page"),
                                followersCount = obj.optLong("followers_count").takeIf { obj.has("followers_count") },
                                fanCount = obj.optLong("fan_count").takeIf { obj.has("fan_count") },
                                accessToken = obj.optString("access_token")
                            )
                        )
                    }
                }.also { pages ->
                    if (pages.isNotEmpty() && tokenStore.getSelectedFacebookPageId() == null) {
                        val first = pages.first()
                        tokenStore.saveSelectedFacebookPage(first.pageId, first.name, first.accessToken)
                    }
                }
            }
        }
    }

    fun selectPage(page: FacebookPageInfo) {
        tokenStore.saveSelectedFacebookPage(page.pageId, page.name, page.accessToken)
    }

    suspend fun fetchPageInsights(): Result<FacebookPageInsights> = withContext(Dispatchers.IO) {
        runCatching {
            val pageId = tokenStore.getSelectedFacebookPageId()
                ?: error("Select a Facebook Page first.")
            val pageName = tokenStore.getSelectedFacebookPageName() ?: "Facebook Page"
            val pageToken = tokenStore.getSelectedFacebookPageToken()
                ?: error("Missing Page access token. Please reconnect your Meta account.")

            // Fetch followers + recent posts
            val postsUrl = "https://graph.facebook.com/$GRAPH_VERSION/$pageId" +
                "?fields=followers_count,published_posts.limit(10){id,message,created_time,permalink_url,shares}" +
                "&access_token=${Uri.encode(pageToken)}"
            var followers: Long? = null
            val recent = mutableListOf<com.example.domain.model.RecentMediaStat>()
            client.newCall(Request.Builder().url(postsUrl).get().build()).execute().use { res ->
                val bodyStr = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throwMetaError(res.code, bodyStr, "Page lookup failed")
                }
                val json = JSONObject(bodyStr)
                if (json.has("followers_count")) followers = json.optLong("followers_count")
                val postsArr = json.optJSONObject("published_posts")?.optJSONArray("data") ?: JSONArray()
                for (i in 0 until postsArr.length()) {
                    val p = postsArr.getJSONObject(i)
                    val shares = p.optJSONObject("shares")?.optLong("count")
                    recent.add(
                        com.example.domain.model.RecentMediaStat(
                            id = p.optString("id"),
                            platform = "FACEBOOK_PAGE",
                            title = p.optString("message").ifBlank { "Page Post" }.take(64),
                            publishedAt = p.optString("created_time").take(10),
                            views = null,
                            likes = null,
                            comments = shares,
                            permalink = p.optString("permalink_url").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }

            // Optional insights metrics (requires read_insights + App Review on non-test roles)
            var impressions: Long? = null
            var engagements: Long? = null
            var insightNote = "Live data from Meta Graph API v21.0."
            val insightsUrl = "https://graph.facebook.com/$GRAPH_VERSION/$pageId/insights" +
                "?metric=page_impressions,page_post_engagements&period=day" +
                "&access_token=${Uri.encode(pageToken)}"
            runCatching {
                client.newCall(Request.Builder().url(insightsUrl).get().build()).execute().use { res ->
                    if (!res.isSuccessful) {
                        insightNote = "Followers loaded; impressions/engagement require read_insights permission & Meta App Review."
                        return@use
                    }
                    val data = JSONObject(res.body?.string().orEmpty()).optJSONArray("data") ?: JSONArray()
                    for (i in 0 until data.length()) {
                        val metric = data.getJSONObject(i)
                        val name = metric.optString("name")
                        val values = metric.optJSONArray("values")
                        val lastVal = if (values != null && values.length() > 0) {
                            values.getJSONObject(values.length() - 1).optLong("value")
                        } else null
                        when (name) {
                            "page_impressions" -> impressions = lastVal
                            "page_post_engagements" -> engagements = lastVal
                        }
                    }
                }
            }.onFailure {
                insightNote = "Page insights unavailable on current permissions."
            }

            FacebookPageInsights(
                pageId = pageId,
                pageName = pageName,
                followersCount = followers,
                impressions = impressions,
                engagements = engagements,
                recentPosts = recent,
                note = insightNote
            )
        }
    }

    suspend fun publishTextPost(message: String): Result<FacebookPublishResult> = withContext(Dispatchers.IO) {
        runCatching {
            val pageId = tokenStore.getSelectedFacebookPageId()
                ?: error("Select a Facebook Page first.")
            val pageName = tokenStore.getSelectedFacebookPageName() ?: "Facebook Page"
            val pageToken = tokenStore.getSelectedFacebookPageToken()
                ?: error("Missing Page access token. Reconnect Meta account.")
            val body = FormBody.Builder()
                .add("message", message.trim())
                .add("access_token", pageToken)
                .build()
            val req = Request.Builder()
                .url("https://graph.facebook.com/$GRAPH_VERSION/$pageId/feed")
                .post(body)
                .build()
            client.newCall(req).execute().use { res ->
                val bodyStr = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throwMetaError(res.code, bodyStr, "Page post publish failed")
                }
                val id = JSONObject(bodyStr).optString("id")
                if (id.isBlank()) error("Meta Graph API did not confirm a published post ID.")
                FacebookPublishResult(id, pageName, "https://www.facebook.com/$id")
            }
        }
    }

    suspend fun publishPhotoPost(file: File, caption: String): Result<FacebookPublishResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(file.exists() && file.length() > 0L) { "Photo file not found or empty." }
            val pageId = tokenStore.getSelectedFacebookPageId()
                ?: error("Select a Facebook Page first.")
            val pageName = tokenStore.getSelectedFacebookPageName() ?: "Facebook Page"
            val pageToken = tokenStore.getSelectedFacebookPageToken()
                ?: error("Missing Page access token. Reconnect Meta account.")

            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("caption", caption.trim())
                .addFormDataPart("access_token", pageToken)
                .addFormDataPart("source", file.name, file.asRequestBody("image/png".toMediaType()))
                .build()
            val req = Request.Builder()
                .url("https://graph.facebook.com/$GRAPH_VERSION/$pageId/photos")
                .post(body)
                .build()
            client.newCall(req).execute().use { res ->
                val bodyStr = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throwMetaError(res.code, bodyStr, "Page photo publish failed")
                }
                val json = JSONObject(bodyStr)
                val id = json.optString("post_id").ifBlank { json.optString("id") }
                if (id.isBlank()) error("Meta Graph API did not confirm a photo post ID.")
                FacebookPublishResult(id, pageName, "https://www.facebook.com/$id")
            }
        }
    }

    suspend fun publishVideoPost(
        file: File,
        title: String,
        description: String
    ): Result<FacebookPublishResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(file.exists() && file.length() > 0L) { "Video file not found or empty." }
            val pageId = tokenStore.getSelectedFacebookPageId()
                ?: error("Select a Facebook Page first.")
            val pageName = tokenStore.getSelectedFacebookPageName() ?: "Facebook Page"
            val pageToken = tokenStore.getSelectedFacebookPageToken()
                ?: error("Missing Page access token. Reconnect Meta account.")

            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("title", title.trim())
                .addFormDataPart("description", description.trim())
                .addFormDataPart("access_token", pageToken)
                .addFormDataPart("source", file.name, file.asRequestBody("video/mp4".toMediaType()))
                .build()
            val req = Request.Builder()
                .url("https://graph-video.facebook.com/$GRAPH_VERSION/$pageId/videos")
                .post(body)
                .build()
            client.newCall(req).execute().use { res ->
                val bodyStr = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throwMetaError(res.code, bodyStr, "Page video publish failed")
                }
                val id = JSONObject(bodyStr).optString("id")
                if (id.isBlank()) error("Meta Graph API did not confirm a video post ID.")
                FacebookPublishResult(id, pageName, "https://www.facebook.com/$pageId/videos/$id")
            }
        }
    }

    fun disconnect() {
        tokenStore.clearFacebookTokens()
    }

    private fun throwMetaError(code: Int, body: String, prefix: String): Nothing {
        val detail = runCatching {
            val err = JSONObject(body).optJSONObject("error")
            val msg = err?.optString("message").orEmpty()
            val errCode = err?.optInt("code", -1) ?: -1
            when {
                errCode == 190 || code == 401 -> "Session expired or token invalidated. Reconnect Meta account."
                errCode == 10 || errCode == 200 || code == 403 ->
                    "Missing Meta permission or App Review approval ($msg). Verify pages_manage_posts / read_insights."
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
                    val k = Uri.decode(pair.substring(0, idx))
                    val v = Uri.decode(pair.substring(idx + 1))
                    map[k] = v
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
        const val REDIRECT_URI = "com.koushik.aisocialcreator://oauth2redirect/facebook"
        const val SCOPES = "pages_show_list,pages_read_engagement,pages_manage_posts,read_insights"
    }
}
