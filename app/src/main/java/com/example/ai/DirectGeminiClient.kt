package com.example.ai

import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "DirectGeminiClient"
private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
const val DEFAULT_DIRECT_MODEL = "gemini-3.5-flash-lite"
const val FALLBACK_DIRECT_MODEL = "gemini-4-hydrogen"

val SUPPORTED_DIRECT_MODELS = listOf(
    "gemini-3.5-flash-lite",
    "gemini-3.8-flash",
    "gemini-4-hydrogen"
)

private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

data class DirectVerifyResult(
    val success: Boolean,
    val modelUsed: String? = null,
    val latencyMs: Long = 0L,
    val message: String
)

private class DirectApiException(
    val statusCode: Int,
    override val message: String
) : Exception(message)

/**
 * High-speed OkHttp HTTP/2 pooled client calling Google Gemini API directly with the user's saved key.
 * Reuses TLS connections (zero cold-handshake delay per message) and supports real SSE token streaming.
 * API key is sent strictly via the x-goog-api-key header.
 */
class DirectGeminiClient {

    companion object {
        // Shared connection pool keeps TLS sockets alive across rapid WhatsApp auto-replies
        private val sharedHttpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectionPool(ConnectionPool(6, 5, TimeUnit.MINUTES))
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(10, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build()
        }
    }

    private fun thinkingLevelFor(modelName: String): String = when (modelName) {
        "gemini-3.5-flash-lite" -> "minimal"
        else -> "low"
    }

    private fun shouldFailover(code: Int, message: String): Boolean {
        if (code == 404 || code == 429 || code == 503 || code == 504) return true
        val lower = message.lowercase()
        return "overloaded" in lower ||
            "high demand" in lower ||
            "unavailable" in lower ||
            "quota" in lower ||
            "not found" in lower ||
            "not supported for generatecontent" in lower
    }

    private fun isThinkingConfigRejected(code: Int, message: String): Boolean {
        if (code != 400) return false
        val lower = message.lowercase()
        return "thinkingconfig" in lower ||
            "thinkinglevel" in lower ||
            "thinking_config" in lower ||
            "thinking_level" in lower
    }

    private fun candidateModels(preferredModel: String): List<String> {
        val primary = preferredModel.ifBlank { DEFAULT_DIRECT_MODEL }
        return listOf(primary, "gemini-3.5-flash-lite", "gemini-3.8-flash", "gemini-4-hydrogen").distinct()
    }

    suspend fun generateReply(
        apiKey: String,
        preferredModel: String,
        systemPrompt: String,
        historyTurns: List<ConversationTurn>,
        incomingMessage: String,
        temperature: Float = 0.65f,
        maxOutputTokens: Int = 768,
        attachments: List<MediaAttachment> = emptyList(),
        onStreamChunk: ((String) -> Unit)? = null
    ): AiReplyResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        var lastError: Exception? = null

        for (modelName in candidateModels(preferredModel)) {
            try {
                val text = executeWithThinkingFallback(
                    apiKey = apiKey,
                    modelName = modelName,
                    systemPrompt = systemPrompt,
                    historyTurns = historyTurns,
                    incomingMessage = incomingMessage,
                    temperature = temperature,
                    maxOutputTokens = maxOutputTokens,
                    attachments = attachments,
                    onStreamChunk = onStreamChunk
                )
                return@withContext AiReplyResult(
                    text = text,
                    modelUsed = "API · $modelName",
                    latencyMs = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                )
            } catch (e: DirectApiException) {
                lastError = e
                if (!shouldFailover(e.statusCode, e.message)) {
                    throw e
                }
                Log.w(TAG, "Model $modelName failed (${e.statusCode}); trying next fast fallback")
            }
        }
        throw lastError ?: DirectApiException(500, "All Gemini models failed to respond.")
    }

    suspend fun verifyApiKey(
        apiKey: String,
        preferredModel: String
    ): DirectVerifyResult = withContext(Dispatchers.IO) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            return@withContext DirectVerifyResult(
                success = false,
                message = "Please enter a Gemini API key first."
            )
        }
        val start = System.currentTimeMillis()
        var lastMessage = "API key verification failed."

        for (modelName in candidateModels(preferredModel)) {
            try {
                executeWithThinkingFallback(
                    apiKey = trimmed,
                    modelName = modelName,
                    systemPrompt = "Connectivity test. Reply with exactly: OK",
                    historyTurns = emptyList(),
                    incomingMessage = "Ping",
                    temperature = 0.2f,
                    maxOutputTokens = 128,
                    attachments = emptyList(),
                    onStreamChunk = null
                )
                val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                return@withContext DirectVerifyResult(
                    success = true,
                    modelUsed = modelName,
                    latencyMs = latency,
                    message = "Verified with $modelName in ${latency}ms"
                )
            } catch (e: DirectApiException) {
                lastMessage = e.message
                if (!shouldFailover(e.statusCode, e.message)) {
                    return@withContext DirectVerifyResult(
                        success = false,
                        message = e.message
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "API key verification network error", e)
                return@withContext DirectVerifyResult(
                    success = false,
                    message = e.localizedMessage ?: "Network error while verifying key."
                )
            }
        }

        DirectVerifyResult(success = false, message = lastMessage)
    }

    private fun executeWithThinkingFallback(
        apiKey: String,
        modelName: String,
        systemPrompt: String,
        historyTurns: List<ConversationTurn>,
        incomingMessage: String,
        temperature: Float,
        maxOutputTokens: Int,
        attachments: List<MediaAttachment>,
        onStreamChunk: ((String) -> Unit)?
    ): String {
        return try {
            if (onStreamChunk != null) {
                executeStreamSse(
                    apiKey, modelName, systemPrompt, historyTurns, incomingMessage,
                    temperature, maxOutputTokens, attachments, includeThinkingConfig = true, onStreamChunk = onStreamChunk
                )
            } else {
                executeGenerateContent(
                    apiKey, modelName, systemPrompt, historyTurns, incomingMessage,
                    temperature, maxOutputTokens, attachments, includeThinkingConfig = true
                )
            }
        } catch (e: DirectApiException) {
            if (isThinkingConfigRejected(e.statusCode, e.message)) {
                Log.w(TAG, "Model $modelName rejected thinkingConfig; retrying without it")
                if (onStreamChunk != null) {
                    executeStreamSse(
                        apiKey, modelName, systemPrompt, historyTurns, incomingMessage,
                        temperature, maxOutputTokens, attachments, includeThinkingConfig = false, onStreamChunk = onStreamChunk
                    )
                } else {
                    executeGenerateContent(
                        apiKey, modelName, systemPrompt, historyTurns, incomingMessage,
                        temperature, maxOutputTokens, attachments, includeThinkingConfig = false
                    )
                }
            } else {
                throw e
            }
        }
    }

    private fun buildPayload(
        modelName: String,
        systemPrompt: String,
        historyTurns: List<ConversationTurn>,
        incomingMessage: String,
        temperature: Float,
        maxOutputTokens: Int,
        attachments: List<MediaAttachment>,
        includeThinkingConfig: Boolean
    ): String {
        val payload = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            )
            val contentsArray = JSONArray()
            for (turn in historyTurns) {
                if (turn.incoming.isNotBlank() && turn.reply.isNotBlank()) {
                    contentsArray.put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", turn.incoming)))
                    )
                    contentsArray.put(
                        JSONObject()
                            .put("role", "model")
                            .put("parts", JSONArray().put(JSONObject().put("text", turn.reply)))
                    )
                }
            }
            val userParts = JSONArray()
            for (att in attachments) {
                userParts.put(
                    JSONObject().put(
                        "inlineData",
                        JSONObject()
                            .put("mimeType", att.mimeType)
                            .put("data", Base64.encodeToString(att.bytes, Base64.NO_WRAP))
                    )
                )
            }
            userParts.put(JSONObject().put("text", incomingMessage))
            contentsArray.put(
                JSONObject()
                    .put("role", "user")
                    .put("parts", userParts)
            )
            put("contents", contentsArray)
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", temperature.coerceIn(0.1f, 1.0f).toDouble())
                    put("maxOutputTokens", maxOutputTokens)
                    if (includeThinkingConfig) {
                        put(
                            "thinkingConfig",
                            JSONObject().put("thinkingLevel", thinkingLevelFor(modelName))
                        )
                    }
                }
            )
        }
        return payload.toString()
    }

    private fun executeStreamSse(
        apiKey: String,
        modelName: String,
        systemPrompt: String,
        historyTurns: List<ConversationTurn>,
        incomingMessage: String,
        temperature: Float,
        maxOutputTokens: Int,
        attachments: List<MediaAttachment>,
        includeThinkingConfig: Boolean,
        onStreamChunk: (String) -> Unit
    ): String {
        val bodyJson = buildPayload(
            modelName, systemPrompt, historyTurns, incomingMessage, temperature, maxOutputTokens, attachments, includeThinkingConfig
        )
        val request = Request.Builder()
            .url("$BASE_URL/$modelName:streamGenerateContent?alt=sse")
            .header("Content-Type", "application/json; charset=UTF-8")
            .header("x-goog-api-key", apiKey)
            .header("Accept", "text/event-stream")
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        sharedHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = response.body?.string().orEmpty()
                val parsed = extractApiErrorMessage(errBody) ?: "Gemini API error (HTTP ${response.code})"
                throw DirectApiException(response.code, parsed)
            }
            val source = response.body?.source()
                ?: throw DirectApiException(500, "Empty response stream from Gemini.")
            val accumulated = StringBuilder()
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (line.startsWith("data:")) {
                    val jsonText = line.removePrefix("data:").trim()
                    if (jsonText.isEmpty() || jsonText == "[DONE]") continue
                    val delta = extractTextFromResponseJson(jsonText, allowEmpty = true)
                    if (delta.isNotEmpty()) {
                        accumulated.append(delta)
                        onStreamChunk(accumulated.toString())
                    }
                }
            }
            val finalText = accumulated.toString().trim()
            if (finalText.isBlank()) {
                throw DirectApiException(500, "Gemini returned an empty stream.")
            }
            return finalText
        }
    }

    private fun executeGenerateContent(
        apiKey: String,
        modelName: String,
        systemPrompt: String,
        historyTurns: List<ConversationTurn>,
        incomingMessage: String,
        temperature: Float,
        maxOutputTokens: Int,
        attachments: List<MediaAttachment>,
        includeThinkingConfig: Boolean
    ): String {
        val bodyJson = buildPayload(
            modelName, systemPrompt, historyTurns, incomingMessage, temperature, maxOutputTokens, attachments, includeThinkingConfig
        )
        val request = Request.Builder()
            .url("$BASE_URL/$modelName:generateContent")
            .header("Content-Type", "application/json; charset=UTF-8")
            .header("x-goog-api-key", apiKey)
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        sharedHttpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val parsed = extractApiErrorMessage(body) ?: "Gemini API error (HTTP ${response.code})"
                throw DirectApiException(response.code, parsed)
            }
            return extractTextFromResponseJson(body, allowEmpty = false)
        }
    }

    private fun extractTextFromResponseJson(body: String, allowEmpty: Boolean): String {
        val json = JSONObject(body)
        val candidates = json.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            if (allowEmpty) return ""
            throw DirectApiException(500, "Gemini returned no candidates.")
        }
        val firstCandidate = candidates.getJSONObject(0)
        val finishReason = firstCandidate.optString("finishReason", "")
        val parts = firstCandidate.optJSONObject("content")?.optJSONArray("parts")
        val builder = StringBuilder()
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (part.optBoolean("thought", false)) continue
                val text = part.optString("text", "")
                if (text.isNotEmpty()) builder.append(text)
            }
        }
        val result = builder.toString()
        if (!allowEmpty && result.isBlank()) {
            val hint = if (finishReason.isNotBlank()) " ($finishReason)" else ""
            throw DirectApiException(500, "Gemini returned empty text$hint.")
        }
        return result
    }

    private fun extractApiErrorMessage(body: String): String? = try {
        JSONObject(body).optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }
}
