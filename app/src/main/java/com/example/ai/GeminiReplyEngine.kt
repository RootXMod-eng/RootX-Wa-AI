package com.example.ai

import android.content.Context
import android.util.Log
import com.example.data.AutoReplySettings
import com.example.data.MessageLogEntity
import com.example.data.WhatsAppType
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiReplyEngine"
private const val TURBO_MODEL_NAME = "gemini-3.5-flash-lite"
private const val SMART_MODEL_NAME = "gemini-4-hydrogen"
private const val PRIMARY_TIMEOUT_MS = 15_000L
private const val FALLBACK_TIMEOUT_MS = 20_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiReplyResult(
    val text: String,
    val modelUsed: String,
    val latencyMs: Long
)

data class ConversationTurn(
    val incoming: String,
    val reply: String
)

class GeminiReplyEngine {

    private val directClient = DirectGeminiClient()

    private fun thinkingLevelFor(modelName: String): ThinkingLevel =
        if (modelName == TURBO_MODEL_NAME) ThinkingLevel.MINIMAL else ThinkingLevel.LOW

    private fun createModel(
        modelName: String,
        systemPrompt: String,
        temperatureValue: Float,
        maxTokensValue: Int
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            temperature = temperatureValue.coerceIn(0.1f, 1.0f)
            maxOutputTokens = maxTokensValue
            thinkingConfig = thinkingConfig {
                thinkingLevel = thinkingLevelFor(modelName)
            }
        },
        systemInstruction = content { text(systemPrompt) }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        preferredModel: String,
        systemPrompt: String,
        temperatureValue: Float,
        maxTokensValue: Int,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        val primaryName = preferredModel.ifBlank { TURBO_MODEL_NAME }
        val fallbackName = if (primaryName == TURBO_MODEL_NAME) SMART_MODEL_NAME else TURBO_MODEL_NAME

        val primary = createModel(primaryName, systemPrompt, temperatureValue, maxTokensValue)
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, primaryName) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model $primaryName timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model $primaryName transient failure; failing over to $fallbackName", e)
        }
        val fallback = createModel(fallbackName, systemPrompt, temperatureValue, maxTokensValue)
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, fallbackName) }
    }

    private fun buildHistory(turns: List<ConversationTurn>): List<Content> {
        val contents = mutableListOf<Content>()
        turns.forEach { turn ->
            if (turn.incoming.isNotBlank() && turn.reply.isNotBlank()) {
                contents.add(content("user") { text(turn.incoming) })
                contents.add(content("model") { text(turn.reply) })
            }
        }
        return contents
    }

    suspend fun generateReply(
        context: Context,
        incomingMessage: String,
        senderName: String,
        appType: WhatsAppType,
        isGroup: Boolean,
        settings: AutoReplySettings,
        historyLogs: List<MessageLogEntity>,
        contactCustomNote: String = "",
        attachments: List<MediaAttachment> = emptyList(),
        appendSignatureNow: Boolean = true,
        onStreamChunk: ((String) -> Unit)? = null
    ): AiReplyResult {
        val turns = historyLogs.map {
            ConversationTurn(
                incoming = it.incomingText,
                reply = stripTrailingSignature(it.replyText, settings.signatureText)
            )
        }
        return generateReplyWithTurns(
            context = context,
            incomingMessage = incomingMessage,
            senderName = senderName,
            appType = appType,
            isGroup = isGroup,
            settings = settings,
            historyTurns = turns,
            contactCustomNote = contactCustomNote,
            attachments = attachments,
            appendSignatureNow = appendSignatureNow,
            onStreamChunk = onStreamChunk
        )
    }

    suspend fun generateReplyWithTurns(
        context: Context,
        incomingMessage: String,
        senderName: String,
        appType: WhatsAppType,
        isGroup: Boolean,
        settings: AutoReplySettings,
        historyTurns: List<ConversationTurn>,
        contactCustomNote: String = "",
        attachments: List<MediaAttachment> = emptyList(),
        appendSignatureNow: Boolean = true,
        onStreamChunk: ((String) -> Unit)? = null
    ): AiReplyResult {
        val cleanHistoryTurns = historyTurns.map { turn ->
            ConversationTurn(
                incoming = turn.incoming,
                reply = stripTrailingSignature(turn.reply, settings.signatureText)
            )
        }
        val systemPrompt = PromptContextBuilder.buildSystemPrompt(
            settings = settings,
            appType = appType,
            senderName = senderName,
            isGroup = isGroup,
            contactCustomNote = contactCustomNote,
            memoryPromptBlock = DeviceMemoryStore.formatForPrompt(context)
        )
        val savedApiKey = ApiKeyVault.getApiKey(context)
        val effectivePrompt = incomingMessage.ifBlank {
            when (attachments.firstOrNull()?.kind) {
                MediaKind.PHOTO -> "Is photo ko samjho aur user ki bhasa mein clearly batao isme kya hai."
                MediaKind.PDF -> "Is PDF document ko padho aur clearly summarize/explain karo."
                MediaKind.AUDIO -> "Is voice/audio message ko dhyan se suno aur usi ki bhasa mein samajhkar jawab do."
                null -> incomingMessage
            }
        }

        // 1. Direct Gemini API Key (pooled HTTP/2 + real SSE streaming + multimodal inlineData!)
        if (!savedApiKey.isNullOrBlank()) {
            val directResult = directClient.generateReply(
                apiKey = savedApiKey,
                preferredModel = settings.directModelName,
                systemPrompt = systemPrompt,
                historyTurns = cleanHistoryTurns,
                incomingMessage = effectivePrompt,
                temperature = settings.temperature,
                maxOutputTokens = if (attachments.isNotEmpty()) maxOf(settings.replyLength.maxTokens, 1024) else settings.replyLength.maxTokens,
                attachments = attachments,
                onStreamChunk = onStreamChunk
            )
            val cleaned = stripTrailingSignature(directResult.text, settings.signatureText)
            val finalReply = if (appendSignatureNow) applySignatureSafe(cleaned, settings) else cleaned
            return directResult.copy(text = finalReply)
        }

        // 2. Firebase AI Logic fallback (supports text + multimodal Photo/PDF/Audio inlineData)
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val startTime = System.currentTimeMillis()
        val chatHistory = buildHistory(cleanHistoryTurns)
        val userMessageContent = content("user") {
            attachments.forEach { att ->
                inlineData(att.bytes, att.mimeType)
            }
            text(effectivePrompt)
        }

        val (rawReply, modelUsed) = try {
            runWithFallback(
                preferredModel = settings.directModelName,
                systemPrompt = systemPrompt,
                temperatureValue = settings.temperature,
                maxTokensValue = if (attachments.isNotEmpty()) maxOf(settings.replyLength.maxTokens, 1024) else settings.replyLength.maxTokens
            ) { model, modelName ->
                val chat = model.startChat(history = chatHistory)
                val buffer = StringBuilder()
                chat.sendMessageStream(userMessageContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onStreamChunk?.invoke(buffer.toString())
                    }
                }
                buffer.toString().trim() to modelName
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val rawMsg = e.localizedMessage ?: "Gemini request failed."
            val lower = rawMsg.lowercase()
            val needsKeyHint = "403" in lower || "app check" in lower || "attestation" in lower || "permission" in lower
            if (needsKeyHint) {
                throw IllegalStateException(
                    "$rawMsg\n\nTip: Brain → Gemini API Key mein apni API key save karein fast direct auto-reply ke liye.",
                    e
                )
            }
            throw e
        }

        if (rawReply.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }

        val latency = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
        val cleaned = stripTrailingSignature(rawReply, settings.signatureText)
        val finalReply = if (appendSignatureNow) applySignatureSafe(cleaned, settings) else cleaned
        return AiReplyResult(
            text = finalReply,
            modelUsed = modelUsed,
            latencyMs = latency
        )
    }

    companion object {
        private val TRAILING_SENT_BY_REGEX = Regex("(?:\\r?\\n\\s*)*(?:—|–|-)+\\s*sent\\s+by\\s+[^\\r\\n]+\\s*$", RegexOption.IGNORE_CASE)

        /**
         * Strips repeated trailing occurrences of the configured signature (or generic "— Sent by ..." lines)
         * so Gemini never mimics signatures from conversation history and signatures never duplicate.
         */
        fun stripTrailingSignature(text: String, signature: String): String {
            var current = text.trimEnd()
            val trimmedSig = signature.trim()
            var changed = true
            var guard = 0
            while (changed && guard < 6) {
                changed = false
                guard++
                if (trimmedSig.isNotEmpty() && current.endsWith(trimmedSig, ignoreCase = true)) {
                    current = current.dropLast(trimmedSig.length).trimEnd()
                    changed = true
                } else {
                    val match = TRAILING_SENT_BY_REGEX.find(current)
                    if (match != null && match.range.last == current.lastIndex) {
                        current = current.substring(0, match.range.first).trimEnd()
                        changed = true
                    }
                }
            }
            return current.trim()
        }

        /**
         * Collapses duplicate consecutive trailing signature lines when rendering historical logs.
         */
        fun dedupeTrailingSignatures(text: String): String {
            val lines = text.trimEnd().lines().toMutableList()
            while (lines.size >= 2) {
                val lastIdx = lines.indexOfLast { it.isNotBlank() }
                if (lastIdx <= 0) break
                val prevIdx = (lastIdx - 1 downTo 0).firstOrNull { lines[it].isNotBlank() } ?: break
                val lastLine = lines[lastIdx].trim()
                val prevLine = lines[prevIdx].trim()
                val looksLikeSig = lastLine.startsWith("—") || lastLine.startsWith("–") ||
                    lastLine.lowercase().contains("sent by ")
                if (looksLikeSig && lastLine.equals(prevLine, ignoreCase = true)) {
                    // Remove the duplicate trailing line and any blank lines right before it
                    lines.subList(prevIdx + 1, lines.size).clear()
                } else {
                    break
                }
            }
            return lines.joinToString("\n").trim()
        }

        /**
         * Appends the configured signature AT MOST ONCE, after removing any echoed/existing trailing signature.
         */
        fun applySignatureSafe(text: String, settings: AutoReplySettings): String {
            val clean = stripTrailingSignature(text, settings.signatureText)
            if (clean.isBlank()) return ""
            return if (settings.appendSignature && settings.signatureText.isNotBlank()) {
                "$clean\n\n${settings.signatureText.trim()}"
            } else {
                clean
            }
        }
    }
}
