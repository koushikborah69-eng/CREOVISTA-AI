package com.example.domain.engine

import com.example.data.local.SecureTokenStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Strictly opt-in REST AI client for users who choose to supply their own
 * OpenAI-compatible API endpoint + key (stored encrypted in SecureTokenStore).
 * Zero hardcoded keys and zero mandatory paid services.
 */
class OptionalAiClient(
    private val tokenStore: SecureTokenStore
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()

    fun isConfigured(): Boolean = tokenStore.isOptionalAiConfigured()

    suspend fun generateReply(prompt: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val endpoint = tokenStore.getOptionalAiEndpoint()
            val apiKey = tokenStore.getOptionalAiApiKey()
            val model = tokenStore.getOptionalAiModel().ifBlank { "gpt-4o-mini" }

            require(endpoint.startsWith("https://")) {
                "Configure a valid HTTPS AI endpoint in Settings or Account Manager."
            }
            require(!apiKey.isNullOrBlank()) {
                "Configure your personal API key first."
            }

            val payload = JSONObject().apply {
                put("model", model)
                put(
                    "messages",
                    JSONArray().apply {
                        put(
                            JSONObject()
                                .put("role", "system")
                                .put("content", "You are a helpful social media creator assistant for YouTube, Instagram, and Facebook. Reply concisely and honestly. Never claim you already published a post.")
                        )
                        put(
                            JSONObject()
                                .put("role", "user")
                                .put("content", prompt.take(2000))
                        )
                    }
                )
            }

            val req = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .build()

            client.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    error("AI provider returned HTTP ${res.code}. Falling back to offline rule engine.")
                }
                val json = JSONObject(body)
                val choiceText = json.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    .orEmpty()
                    .trim()
                if (choiceText.isBlank()) error("Empty response from AI provider.")
                choiceText
            }
        }
    }
}
