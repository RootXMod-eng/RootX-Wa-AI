package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

object ContactNotesCodec {
    fun decode(json: String): Map<String, String> {
        if (json.isBlank() || json == "{}") return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            val result = linkedMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k).trim()
                if (v.isNotEmpty()) result[k] = v
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun encode(map: Map<String, String>): String {
        val obj = JSONObject()
        map.forEach { (k, v) ->
            val trimmed = v.trim()
            if (trimmed.isNotEmpty()) obj.put(k, trimmed)
        }
        return obj.toString()
    }
}

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "rootx_wa_ai_prefs")

const val DEFAULT_BOT_NAME = "ROOTX WA AI"
const val DEFAULT_CREATOR_TEAM = "RootXMod team"
const val DEFAULT_DEVELOPER_NAME = "PRANAV PATEL"
const val DEFAULT_CREATOR_BIO =
    "RootXMod ek advanced tech aur automation team hai jise Developer PRANAV PATEL ne banaya hai."
const val DEFAULT_IGNORED_KEYWORDS = "otp, verification code, one time password"

data class AutoReplySettings(
    val masterEnabled: Boolean = true,
    val whatsappEnabled: Boolean = true,
    val whatsappBusinessEnabled: Boolean = true,
    val replyScope: ReplyScope = ReplyScope.ALL,
    val cooldownSeconds: Int = 0,
    val persona: AiPersona = AiPersona.NATURAL,
    val customInstructions: String = "",
    val ownerDisplayName: String = "",
    val appendSignature: Boolean = false,
    val signatureText: String = "— Sent by ROOTX WA AI",
    val contextTurns: Int = 4,
    val darkThemeEnabled: Boolean = false,
    val directModelName: String = "gemini-3.5-flash-lite",
    // Background Shield & Reliability
    val keepAliveEnabled: Boolean = true,
    val autoStartOnBoot: Boolean = true,
    // Live Date, Day, Year & Time Awareness
    val dateTimeAwarenessEnabled: Boolean = true,
    val use24HourFormat: Boolean = false,
    val timezoneId: String = "",
    // Official Locked Identity & Creator Memory (cannot be changed in-app)
    val botName: String = DEFAULT_BOT_NAME,
    val creatorTeam: String = DEFAULT_CREATOR_TEAM,
    val developerName: String = DEFAULT_DEVELOPER_NAME,
    val creatorBio: String = DEFAULT_CREATOR_BIO,
    // Advanced AI Tuning & Rules
    val temperature: Float = 0.65f,
    val replyLength: ReplyLength = ReplyLength.BALANCED,
    val scheduleEnabled: Boolean = false,
    val scheduleStartHour: Int = 9,
    val scheduleEndHour: Int = 22,
    val ignoredKeywords: String = DEFAULT_IGNORED_KEYWORDS,
    val blockedContactsCsv: String = "",
    // Voice Studio & Instant Agent Rules
    val voiceReadAloudEnabled: Boolean = false,
    val voiceSpeechRate: Float = 1.0f,
    val voicePitch: Float = 1.0f,
    val agentRulesEnabled: Boolean = true,
    val autoRulesJson: String = "[]",
    // Per-contact custom AI Brain instructions (stored as JSON map in DataStore)
    val contactNotesJson: String = "{}",
    // Live Remote Update (OTA Brain & Config) — pre-wired to GitHub RootXMod-eng/RootX-Wa-AI
    val remoteUpdateUrl: String = DEFAULT_GITHUB_RAW_MANIFEST_URL,
    val remoteAutoCheck: Boolean = true,
    val remoteConfigVersion: Int = 0,
    val remoteConfigVersionName: String = "",
    val remotePromptRules: String = "",
    val remoteAnnouncement: String = "",
    val remoteExtraKeywords: String = "",
    val remoteAutoRulesJson: String = "[]",
    val remoteLastCheckedMs: Long = 0L
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val MASTER_ENABLED = booleanPreferencesKey("master_enabled")
        val WHATSAPP_ENABLED = booleanPreferencesKey("whatsapp_enabled")
        val WHATSAPP_BUSINESS_ENABLED = booleanPreferencesKey("whatsapp_business_enabled")
        val REPLY_SCOPE = stringPreferencesKey("reply_scope")
        val COOLDOWN_SECONDS = intPreferencesKey("cooldown_seconds")
        val PERSONA = stringPreferencesKey("persona")
        val CUSTOM_INSTRUCTIONS = stringPreferencesKey("custom_instructions")
        val OWNER_NAME = stringPreferencesKey("owner_name")
        val APPEND_SIGNATURE = booleanPreferencesKey("append_signature")
        val SIGNATURE_TEXT = stringPreferencesKey("signature_text")
        val CONTEXT_TURNS = intPreferencesKey("context_turns")
        val DARK_THEME = booleanPreferencesKey("dark_theme_pure_white_v2")
        val DIRECT_MODEL_NAME = stringPreferencesKey("direct_model_name")

        val KEEP_ALIVE_ENABLED = booleanPreferencesKey("keep_alive_enabled")
        val AUTO_START_ON_BOOT = booleanPreferencesKey("auto_start_on_boot")
        val DATE_TIME_AWARENESS = booleanPreferencesKey("date_time_awareness")
        val USE_24_HOUR_FORMAT = booleanPreferencesKey("use_24_hour_format")
        val TIMEZONE_ID = stringPreferencesKey("timezone_id")
        val BOT_NAME = stringPreferencesKey("bot_name")
        val CREATOR_TEAM = stringPreferencesKey("creator_team")
        val DEVELOPER_NAME = stringPreferencesKey("developer_name")
        val CREATOR_BIO = stringPreferencesKey("creator_bio")
        val TEMPERATURE = floatPreferencesKey("temperature")
        val REPLY_LENGTH = stringPreferencesKey("reply_length")
        val SCHEDULE_ENABLED = booleanPreferencesKey("schedule_enabled")
        val SCHEDULE_START_HOUR = intPreferencesKey("schedule_start_hour")
        val SCHEDULE_END_HOUR = intPreferencesKey("schedule_end_hour")
        val IGNORED_KEYWORDS = stringPreferencesKey("ignored_keywords")
        val BLOCKED_CONTACTS_CSV = stringPreferencesKey("blocked_contacts_csv")

        val VOICE_READ_ALOUD = booleanPreferencesKey("voice_read_aloud")
        val VOICE_SPEECH_RATE = floatPreferencesKey("voice_speech_rate")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val AGENT_RULES_ENABLED = booleanPreferencesKey("agent_rules_enabled")
        val AUTO_RULES_JSON = stringPreferencesKey("auto_rules_json")
        val CONTACT_NOTES_JSON = stringPreferencesKey("contact_notes_json")

        val REMOTE_UPDATE_URL = stringPreferencesKey("remote_update_url")
        val REMOTE_AUTO_CHECK = booleanPreferencesKey("remote_auto_check")
        val REMOTE_CONFIG_VERSION = intPreferencesKey("remote_config_version")
        val REMOTE_CONFIG_VERSION_NAME = stringPreferencesKey("remote_config_version_name")
        val REMOTE_PROMPT_RULES = stringPreferencesKey("remote_prompt_rules")
        val REMOTE_ANNOUNCEMENT = stringPreferencesKey("remote_announcement")
        val REMOTE_EXTRA_KEYWORDS = stringPreferencesKey("remote_extra_keywords")
        val REMOTE_AUTO_RULES_JSON = stringPreferencesKey("remote_auto_rules_json")
        val REMOTE_LAST_CHECKED_MS = longPreferencesKey("remote_last_checked_ms")
    }

    val settingsFlow: Flow<AutoReplySettings> = context.settingsDataStore.data.map { prefs ->
        AutoReplySettings(
            masterEnabled = prefs[Keys.MASTER_ENABLED] ?: true,
            whatsappEnabled = prefs[Keys.WHATSAPP_ENABLED] ?: true,
            whatsappBusinessEnabled = prefs[Keys.WHATSAPP_BUSINESS_ENABLED] ?: true,
            replyScope = prefs[Keys.REPLY_SCOPE]?.let { raw ->
                ReplyScope.entries.firstOrNull { it.name == raw }
            } ?: ReplyScope.ALL,
            cooldownSeconds = prefs[Keys.COOLDOWN_SECONDS] ?: 0,
            persona = prefs[Keys.PERSONA]?.let { raw ->
                AiPersona.entries.firstOrNull { it.name == raw }
            } ?: AiPersona.NATURAL,
            customInstructions = prefs[Keys.CUSTOM_INSTRUCTIONS].orEmpty(),
            ownerDisplayName = prefs[Keys.OWNER_NAME].orEmpty(),
            appendSignature = prefs[Keys.APPEND_SIGNATURE] ?: false,
            signatureText = prefs[Keys.SIGNATURE_TEXT] ?: "— Sent by ROOTX WA AI",
            contextTurns = prefs[Keys.CONTEXT_TURNS] ?: 4,
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: false,
            directModelName = prefs[Keys.DIRECT_MODEL_NAME] ?: "gemini-3.5-flash-lite",
            keepAliveEnabled = prefs[Keys.KEEP_ALIVE_ENABLED] ?: true,
            autoStartOnBoot = prefs[Keys.AUTO_START_ON_BOOT] ?: true,
            dateTimeAwarenessEnabled = prefs[Keys.DATE_TIME_AWARENESS] ?: true,
            use24HourFormat = prefs[Keys.USE_24_HOUR_FORMAT] ?: false,
            timezoneId = prefs[Keys.TIMEZONE_ID].orEmpty(),
            botName = DEFAULT_BOT_NAME,
            creatorTeam = DEFAULT_CREATOR_TEAM,
            developerName = DEFAULT_DEVELOPER_NAME,
            creatorBio = DEFAULT_CREATOR_BIO,
            temperature = (prefs[Keys.TEMPERATURE] ?: 0.65f).coerceIn(0.1f, 1.0f),
            replyLength = prefs[Keys.REPLY_LENGTH]?.let { raw ->
                ReplyLength.entries.firstOrNull { it.name == raw }
            } ?: ReplyLength.BALANCED,
            scheduleEnabled = prefs[Keys.SCHEDULE_ENABLED] ?: false,
            scheduleStartHour = (prefs[Keys.SCHEDULE_START_HOUR] ?: 9).coerceIn(0, 23),
            scheduleEndHour = (prefs[Keys.SCHEDULE_END_HOUR] ?: 22).coerceIn(0, 23),
            ignoredKeywords = prefs[Keys.IGNORED_KEYWORDS] ?: DEFAULT_IGNORED_KEYWORDS,
            blockedContactsCsv = prefs[Keys.BLOCKED_CONTACTS_CSV].orEmpty(),
            voiceReadAloudEnabled = prefs[Keys.VOICE_READ_ALOUD] ?: false,
            voiceSpeechRate = (prefs[Keys.VOICE_SPEECH_RATE] ?: 1.0f).coerceIn(0.6f, 1.6f),
            voicePitch = (prefs[Keys.VOICE_PITCH] ?: 1.0f).coerceIn(0.6f, 1.5f),
            agentRulesEnabled = prefs[Keys.AGENT_RULES_ENABLED] ?: true,
            autoRulesJson = prefs[Keys.AUTO_RULES_JSON] ?: "[]",
            contactNotesJson = prefs[Keys.CONTACT_NOTES_JSON] ?: "{}",
            remoteUpdateUrl = prefs[Keys.REMOTE_UPDATE_URL]?.takeIf { it.isNotBlank() }
                ?: DEFAULT_GITHUB_RAW_MANIFEST_URL,
            remoteAutoCheck = prefs[Keys.REMOTE_AUTO_CHECK] ?: true,
            remoteConfigVersion = prefs[Keys.REMOTE_CONFIG_VERSION] ?: 0,
            remoteConfigVersionName = prefs[Keys.REMOTE_CONFIG_VERSION_NAME].orEmpty(),
            remotePromptRules = prefs[Keys.REMOTE_PROMPT_RULES].orEmpty(),
            remoteAnnouncement = prefs[Keys.REMOTE_ANNOUNCEMENT].orEmpty(),
            remoteExtraKeywords = prefs[Keys.REMOTE_EXTRA_KEYWORDS].orEmpty(),
            remoteAutoRulesJson = prefs[Keys.REMOTE_AUTO_RULES_JSON] ?: "[]",
            remoteLastCheckedMs = prefs[Keys.REMOTE_LAST_CHECKED_MS] ?: 0L
        )
    }

    suspend fun setMasterEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.MASTER_ENABLED] = enabled }
    }

    suspend fun setWhatsAppEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.WHATSAPP_ENABLED] = enabled }
    }

    suspend fun setWhatsAppBusinessEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.WHATSAPP_BUSINESS_ENABLED] = enabled }
    }

    suspend fun setReplyScope(scope: ReplyScope) {
        context.settingsDataStore.edit { it[Keys.REPLY_SCOPE] = scope.name }
    }

    suspend fun setCooldownSeconds(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.COOLDOWN_SECONDS] = seconds.coerceIn(0, 120) }
    }

    suspend fun setPersona(persona: AiPersona) {
        context.settingsDataStore.edit { it[Keys.PERSONA] = persona.name }
    }

    suspend fun setCustomInstructions(text: String) {
        context.settingsDataStore.edit { it[Keys.CUSTOM_INSTRUCTIONS] = text }
    }

    suspend fun setOwnerDisplayName(name: String) {
        context.settingsDataStore.edit { it[Keys.OWNER_NAME] = name }
    }

    suspend fun setAppendSignature(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.APPEND_SIGNATURE] = enabled }
    }

    suspend fun setSignatureText(text: String) {
        context.settingsDataStore.edit { it[Keys.SIGNATURE_TEXT] = text }
    }

    suspend fun setContextTurns(turns: Int) {
        context.settingsDataStore.edit { it[Keys.CONTEXT_TURNS] = turns.coerceIn(2, 16) }
    }

    suspend fun setDarkThemeEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setDirectModelName(modelName: String) {
        context.settingsDataStore.edit { it[Keys.DIRECT_MODEL_NAME] = modelName }
    }

    suspend fun setKeepAliveEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.KEEP_ALIVE_ENABLED] = enabled }
    }

    suspend fun setAutoStartOnBoot(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_START_ON_BOOT] = enabled }
    }

    suspend fun setDateTimeAwarenessEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DATE_TIME_AWARENESS] = enabled }
    }

    suspend fun setUse24HourFormat(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.USE_24_HOUR_FORMAT] = enabled }
    }

    suspend fun setTimezoneId(timezoneId: String) {
        context.settingsDataStore.edit { it[Keys.TIMEZONE_ID] = timezoneId.trim() }
    }

    suspend fun saveIdentity(
        @Suppress("UNUSED_PARAMETER") botName: String,
        @Suppress("UNUSED_PARAMETER") creatorTeam: String,
        @Suppress("UNUSED_PARAMETER") developerName: String,
        @Suppress("UNUSED_PARAMETER") creatorBio: String
    ) {
        // Locked by product policy: app name, team name, and developer name cannot be modified.
        context.settingsDataStore.edit {
            it[Keys.BOT_NAME] = DEFAULT_BOT_NAME
            it[Keys.CREATOR_TEAM] = DEFAULT_CREATOR_TEAM
            it[Keys.DEVELOPER_NAME] = DEFAULT_DEVELOPER_NAME
            it[Keys.CREATOR_BIO] = DEFAULT_CREATOR_BIO
        }
    }

    suspend fun resetIdentityDefaults() {
        context.settingsDataStore.edit {
            it[Keys.BOT_NAME] = DEFAULT_BOT_NAME
            it[Keys.CREATOR_TEAM] = DEFAULT_CREATOR_TEAM
            it[Keys.DEVELOPER_NAME] = DEFAULT_DEVELOPER_NAME
            it[Keys.CREATOR_BIO] = DEFAULT_CREATOR_BIO
        }
    }

    suspend fun setTemperature(temperature: Float) {
        context.settingsDataStore.edit { it[Keys.TEMPERATURE] = temperature.coerceIn(0.1f, 1.0f) }
    }

    suspend fun setReplyLength(replyLength: ReplyLength) {
        context.settingsDataStore.edit { it[Keys.REPLY_LENGTH] = replyLength.name }
    }

    suspend fun setScheduleEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SCHEDULE_ENABLED] = enabled }
    }

    suspend fun setScheduleStartHour(hour: Int) {
        context.settingsDataStore.edit { it[Keys.SCHEDULE_START_HOUR] = hour.coerceIn(0, 23) }
    }

    suspend fun setScheduleEndHour(hour: Int) {
        context.settingsDataStore.edit { it[Keys.SCHEDULE_END_HOUR] = hour.coerceIn(0, 23) }
    }

    suspend fun setIgnoredKeywords(keywords: String) {
        context.settingsDataStore.edit { it[Keys.IGNORED_KEYWORDS] = keywords.trim() }
    }

    suspend fun setBlockedContactsCsv(csv: String) {
        context.settingsDataStore.edit { it[Keys.BLOCKED_CONTACTS_CSV] = csv.trim() }
    }

    suspend fun setVoiceReadAloudEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.VOICE_READ_ALOUD] = enabled }
    }

    suspend fun setVoiceSpeechRate(rate: Float) {
        context.settingsDataStore.edit { it[Keys.VOICE_SPEECH_RATE] = rate.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setVoicePitch(pitch: Float) {
        context.settingsDataStore.edit { it[Keys.VOICE_PITCH] = pitch.coerceIn(0.6f, 1.5f) }
    }

    suspend fun setAgentRulesEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AGENT_RULES_ENABLED] = enabled }
    }

    suspend fun setAutoRulesJson(json: String) {
        context.settingsDataStore.edit { it[Keys.AUTO_RULES_JSON] = json }
    }

    suspend fun setContactNote(contactKey: String, note: String) {
        context.settingsDataStore.edit { prefs ->
            val current = ContactNotesCodec.decode(prefs[Keys.CONTACT_NOTES_JSON] ?: "{}").toMutableMap()
            val trimmed = note.trim()
            if (trimmed.isEmpty()) {
                current.remove(contactKey)
            } else {
                current[contactKey] = trimmed
            }
            prefs[Keys.CONTACT_NOTES_JSON] = ContactNotesCodec.encode(current)
        }
    }

    suspend fun setRemoteUpdateUrl(url: String) {
        val cleaned = url.trim().ifBlank { DEFAULT_GITHUB_RAW_MANIFEST_URL }
        context.settingsDataStore.edit { it[Keys.REMOTE_UPDATE_URL] = cleaned }
    }

    suspend fun setRemoteAutoCheck(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.REMOTE_AUTO_CHECK] = enabled }
    }

    suspend fun setRemoteLastCheckedMs(timestampMs: Long) {
        context.settingsDataStore.edit { it[Keys.REMOTE_LAST_CHECKED_MS] = timestampMs }
    }

    suspend fun dismissRemoteAnnouncement() {
        context.settingsDataStore.edit { it[Keys.REMOTE_ANNOUNCEMENT] = "" }
    }

    suspend fun applyRemoteManifest(manifest: RemoteUpdateManifest) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.REMOTE_CONFIG_VERSION] = manifest.configVersion
            prefs[Keys.REMOTE_CONFIG_VERSION_NAME] = manifest.configVersionName
            prefs[Keys.REMOTE_PROMPT_RULES] = manifest.promptRules
            prefs[Keys.REMOTE_ANNOUNCEMENT] = manifest.announcement
            prefs[Keys.REMOTE_EXTRA_KEYWORDS] = manifest.extraIgnoredKeywords
            prefs[Keys.REMOTE_AUTO_RULES_JSON] = AutoRuleCodec.encode(manifest.autoRules)
            if (!manifest.recommendedModel.isNullOrBlank()) {
                prefs[Keys.DIRECT_MODEL_NAME] = manifest.recommendedModel
            }
            prefs[Keys.REMOTE_LAST_CHECKED_MS] = System.currentTimeMillis()
        }
    }

    suspend fun clearRemotePatch() {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.REMOTE_CONFIG_VERSION] = 0
            prefs[Keys.REMOTE_CONFIG_VERSION_NAME] = ""
            prefs[Keys.REMOTE_PROMPT_RULES] = ""
            prefs[Keys.REMOTE_ANNOUNCEMENT] = ""
            prefs[Keys.REMOTE_EXTRA_KEYWORDS] = ""
            prefs[Keys.REMOTE_AUTO_RULES_JSON] = "[]"
        }
    }
}
