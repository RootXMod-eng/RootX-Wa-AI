package com.example.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Real instant keyword-based Auto-Reply Rule.
 * Checked before calling Gemini when Agent Hybrid Mode is enabled,
 * delivering <10ms replies for frequent business queries (price, location, timing, etc.).
 */
data class AutoRule(
    val id: Long,
    val title: String,
    val triggersCsv: String,
    val replyText: String,
    val enabled: Boolean = true
)

object AutoRuleCodec {

    fun decode(rawJson: String): List<AutoRule> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optLong("id", i + 1L)
                    val title = obj.optString("title").trim()
                    val triggers = obj.optString("triggers").trim()
                    val reply = obj.optString("reply").trim()
                    val enabled = obj.optBoolean("enabled", true)
                    if (triggers.isNotBlank() && reply.isNotBlank()) {
                        add(
                            AutoRule(
                                id = id,
                                title = title.ifBlank { triggers.substringBefore(",").trim() },
                                triggersCsv = triggers,
                                replyText = reply,
                                enabled = enabled
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encode(rules: List<AutoRule>): String {
        val arr = JSONArray()
        rules.forEach { rule ->
            arr.put(
                JSONObject()
                    .put("id", rule.id)
                    .put("title", rule.title.trim())
                    .put("triggers", rule.triggersCsv.trim())
                    .put("reply", rule.replyText.trim())
                    .put("enabled", rule.enabled)
            )
        }
        return arr.toString()
    }

    fun findMatchingRule(messageText: String, rules: List<AutoRule>): AutoRule? {
        val normalized = messageText.trim().lowercase()
        if (normalized.isEmpty()) return null
        return rules.firstOrNull { rule ->
            if (!rule.enabled) return@firstOrNull false
            val triggers = rule.triggersCsv.split(",")
                .map { it.trim().lowercase() }
                .filter { it.length >= 2 }
            triggers.any { trig -> trig in normalized }
        }
    }
}
