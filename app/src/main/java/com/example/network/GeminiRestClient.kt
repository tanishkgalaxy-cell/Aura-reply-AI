package com.example.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

sealed interface GeminiResult {
    data class Success(val text: String, val latencyMs: Long) : GeminiResult
    data class Failure(val errorMessage: String) : GeminiResult
}

object GeminiRestClient {

    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    suspend fun generateReply(
        apiKey: String,
        modelName: String,
        systemPrompt: String,
        senderName: String,
        incomingMessage: String,
        appName: String
    ): GeminiResult {
        val cleanKey = apiKey.trim()
        val cleanModel = modelName.trim().ifEmpty { "gemini-2.5-flash" }

        if (cleanKey.isEmpty()) {
            return GeminiResult.Failure("Gemini API key is missing. Add it in Logs & API.")
        }

        val userPrompt = buildString {
            append("App: ").append(appName).append('\n')
            append("Sender: ").append(senderName).append('\n')
            append("Incoming message: ").append(incomingMessage).append('\n')
            append("Write the reply message now:")
        }

        return executeGenerateContent(
            apiKey = cleanKey,
            modelName = cleanModel,
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            maxOutputTokens = 220
        )
    }

    suspend fun testConnection(
        apiKey: String,
        modelName: String
    ): GeminiResult {
        val cleanKey = apiKey.trim()
        val cleanModel = modelName.trim().ifEmpty { "gemini-2.5-flash" }

        if (cleanKey.isEmpty()) {
            return GeminiResult.Failure("Please enter your Gemini API key first.")
        }

        return executeGenerateContent(
            apiKey = cleanKey,
            modelName = cleanModel,
            systemPrompt = "You are a connectivity check endpoint. Respond with 'Connected and ready!' in 4 words or fewer.",
            userPrompt = "Ping",
            maxOutputTokens = 32
        )
    }

    private suspend fun executeGenerateContent(
        apiKey: String,
        modelName: String,
        systemPrompt: String,
        userPrompt: String,
        maxOutputTokens: Int
    ): GeminiResult = withContext(Dispatchers.IO) {
        val startNanos = System.nanoTime()
        try {
            val encodedModel = URLEncoder.encode(modelName, "UTF-8").replace("+", "%20")
            val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
            val url = "$BASE_URL/$encodedModel:generateContent?key=$encodedKey"

            val payload = buildRequestPayload(
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                maxOutputTokens = maxOutputTokens
            )

            val request = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("Accept", "application/json")
                .build()

            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                val latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos)

                if (!response.isSuccessful) {
                    val parsedError = extractApiErrorMessage(rawBody, response.code)
                    return@withContext GeminiResult.Failure(parsedError)
                }

                val replyText = extractGeneratedText(rawBody)
                if (replyText.isNullOrBlank()) {
                    return@withContext GeminiResult.Failure(
                        "Gemini returned an empty response. Check safety filters or model name."
                    )
                }

                GeminiResult.Success(
                    text = sanitizeReplyText(replyText),
                    latencyMs = latencyMs
                )
            }
        } catch (e: IOException) {
            GeminiResult.Failure("Network error: ${e.localizedMessage ?: "Unable to reach Gemini API."}")
        } catch (e: Exception) {
            GeminiResult.Failure("Unexpected error: ${e.localizedMessage ?: e.javaClass.simpleName}")
        }
    }

    internal fun buildRequestPayload(
        systemPrompt: String,
        userPrompt: String,
        maxOutputTokens: Int = 220
    ): JSONObject {
        val systemPart = JSONObject().put("text", systemPrompt)
        val systemInstruction = JSONObject().put("parts", JSONArray().put(systemPart))

        val userPart = JSONObject().put("text", userPrompt)
        val userContent = JSONObject()
            .put("role", "user")
            .put("parts", JSONArray().put(userPart))

        val generationConfig = JSONObject()
            .put("temperature", 0.7)
            .put("maxOutputTokens", maxOutputTokens)

        return JSONObject()
            .put("systemInstruction", systemInstruction)
            .put("contents", JSONArray().put(userContent))
            .put("generationConfig", generationConfig)
    }

    internal fun extractGeneratedText(rawJson: String): String? {
        return runCatching {
            val root = JSONObject(rawJson)
            val candidates = root.optJSONArray("candidates") ?: return null
            if (candidates.length() == 0) return null
            val firstCandidate = candidates.optJSONObject(0) ?: return null
            val content = firstCandidate.optJSONObject("content") ?: return null
            val parts = content.optJSONArray("parts") ?: return null
            val collected = StringBuilder()
            for (i in 0 until parts.length()) {
                val partText = parts.optJSONObject(i)?.optString("text", "").orEmpty()
                if (partText.isNotEmpty()) {
                    if (collected.isNotEmpty()) collected.append('\n')
                    collected.append(partText)
                }
            }
            collected.toString().trim().ifEmpty { null }
        }.getOrNull()
    }

    internal fun extractApiErrorMessage(rawJson: String, httpCode: Int): String {
        val apiMessage = runCatching {
            val root = JSONObject(rawJson)
            root.optJSONObject("error")?.optString("message", "")?.takeIf { it.isNotBlank() }
        }.getOrNull()

        return when {
            apiMessage != null -> "HTTP $httpCode: $apiMessage"
            httpCode == 400 -> "HTTP 400: Invalid request or model name."
            httpCode == 401 || httpCode == 403 -> "HTTP $httpCode: Invalid or unauthorized Gemini API key."
            httpCode == 404 -> "HTTP 404: Model not found. Verify the model name (e.g. gemini-2.5-flash)."
            httpCode == 429 -> "HTTP 429: Rate limit or quota exceeded. Try again shortly."
            else -> "HTTP $httpCode: Gemini API request failed."
        }
    }

    private fun sanitizeReplyText(raw: String): String {
        return raw.trim()
            .removePrefix("\"")
            .removeSuffix("\"")
            .trim()
    }
}
