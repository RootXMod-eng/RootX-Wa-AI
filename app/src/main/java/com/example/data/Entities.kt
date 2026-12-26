package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class WhatsAppType(val packageName: String, val displayName: String, val shortLabel: String) {
    WHATSAPP("com.whatsapp", "WhatsApp", "WA"),
    WHATSAPP_BUSINESS("com.whatsapp.w4b", "WhatsApp Business", "WA Biz");

    companion object {
        fun fromPackage(packageName: String): WhatsAppType? = when (packageName) {
            WHATSAPP.packageName -> WHATSAPP
            WHATSAPP_BUSINESS.packageName -> WHATSAPP_BUSINESS
            else -> null
        }

        fun fromStorage(value: String): WhatsAppType =
            entries.firstOrNull { it.name == value } ?: WHATSAPP
    }
}

enum class ReplyStatus {
    THINKING,
    SENT,
    FAILED,
    SKIPPED
}

enum class ReplyScope(val label: String, val description: String) {
    ALL("All Chats", "Reply to personal chats & groups"),
    PERSONAL_ONLY("Personal Only", "Ignore group conversations"),
    GROUPS_ONLY("Groups Only", "Reply only inside groups")
}

enum class AiPersona(
    val title: String,
    val subtitle: String,
    val promptGuidance: String
) {
    NATURAL(
        title = "Natural Mirror",
        subtitle = "Matches sender's exact language, vibe & warmth",
        promptGuidance = "Mirror the sender's language, script, formality, and energy naturally. Sound like a real, helpful human — never robotic."
    ),
    BUSINESS(
        title = "Business Pro",
        subtitle = "Polite, crisp & helpful for customers",
        promptGuidance = "Be polite, trustworthy, concise, and customer-focused. Still reply strictly in the sender's language and script."
    ),
    FRIENDLY(
        title = "Friendly Casual",
        subtitle = "Warm everyday tone with light flair",
        promptGuidance = "Reply warmly like a helpful close friend in the sender's exact language. Keep it short, crisp, and natural."
    ),
    SHORT_DIRECT(
        title = "Short & Direct",
        subtitle = "Quick 1-2 line crisp answers",
        promptGuidance = "Give a very direct, accurate 1-2 sentence reply in the sender's exact language without filler words."
    ),
    CUSTOM(
        title = "Custom Brain",
        subtitle = "Strictly obeys your custom instructions",
        promptGuidance = "Prioritize the user's custom instructions completely while always matching the sender's language and script unless instructed otherwise."
    )
}

enum class ReplyLength(
    val label: String,
    val description: String,
    val maxTokens: Int,
    val promptRule: String
) {
    SHORT(
        label = "Short",
        description = "1-2 crisp lines",
        maxTokens = 320,
        promptRule = "Keep replies very short and crisp (1-2 sentences max)."
    ),
    BALANCED(
        label = "Balanced",
        description = "Natural chat length",
        maxTokens = 768,
        promptRule = "Give clear, natural WhatsApp-length replies without unnecessary fluff."
    ),
    DETAILED(
        label = "Detailed",
        description = "Complete helpful answers",
        maxTokens = 1400,
        promptRule = "Provide complete, well-explained, genuinely helpful replies when the user asks for details."
    )
}

@Entity(tableName = "chat_threads")
data class ChatThreadEntity(
    @PrimaryKey val contactKey: String,
    val senderName: String,
    val groupTitle: String? = null,
    val packageName: String,
    val appType: String,
    val isGroup: Boolean = false,
    val lastIncomingMessage: String,
    val lastReplyMessage: String = "",
    val lastStatus: String = ReplyStatus.THINKING.name,
    val lastTimestamp: Long = System.currentTimeMillis(),
    val messageCount: Int = 1,
    val isMuted: Boolean = false
)

@Entity(
    tableName = "message_logs",
    indices = [Index(value = ["contactKey", "timestamp"])]
)
data class MessageLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactKey: String,
    val senderName: String,
    val packageName: String,
    val appType: String,
    val isGroup: Boolean = false,
    val incomingText: String,
    val replyText: String = "",
    val status: String = ReplyStatus.THINKING.name,
    val errorMessage: String? = null,
    val modelUsed: String? = null,
    val latencyMs: Long? = null,
    val notificationKey: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)
