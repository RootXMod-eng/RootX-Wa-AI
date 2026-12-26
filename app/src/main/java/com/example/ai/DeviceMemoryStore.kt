package com.example.ai

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "DeviceMemoryStore"
private const val MEMORY_FILE_NAME = "memory.json"
private const val MAX_MEMORY_ENTRIES = 50

data class MemoryEntry(
    val id: String,
    val text: String,
    val timeMs: Long
) {
    fun formattedTime(): String =
        SimpleDateFormat("dd MMM, h:mm a", Locale.ENGLISH).format(Date(timeMs))
}

/**
 * Layer 1 persistent JSON diary stored atomically in app private filesDir/memory.json.
 * Uses temp file + rename so entries are never half-written. Capped at 50 newest entries.
 */
object DeviceMemoryStore {

    private val lock = Any()

    private fun memoryFile(context: Context): File =
        File(context.applicationContext.filesDir, MEMORY_FILE_NAME)

    fun all(context: Context): List<MemoryEntry> = synchronized(lock) {
        val file = memoryFile(context)
        if (!file.exists()) return emptyList()
        runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val text = obj.optString("text").trim()
                    if (text.isBlank()) continue
                    val time = obj.optLong("time", System.currentTimeMillis())
                    val id = obj.optString("id").ifBlank { "${time}_$i" }
                    add(MemoryEntry(id = id, text = text, timeMs = time))
                }
            }
        }.onFailure {
            Log.e(TAG, "Failed to read memory.json", it)
        }.getOrDefault(emptyList())
    }

    private fun saveAtomic(context: Context, entries: List<MemoryEntry>): Boolean {
        val file = memoryFile(context)
        val temp = File(file.parentFile, "$MEMORY_FILE_NAME.tmp")
        return runCatching {
            val arr = JSONArray()
            entries.forEach { entry ->
                arr.put(
                    JSONObject().apply {
                        put("id", entry.id)
                        put("text", entry.text)
                        put("time", entry.timeMs)
                    }
                )
            }
            temp.writeText(arr.toString(2), Charsets.UTF_8)
            if (file.exists() && !file.delete()) {
                Log.w(TAG, "Could not delete old memory.json before rename")
            }
            if (!temp.renameTo(file)) {
                temp.copyTo(file, overwrite = true)
                temp.delete()
            }
            true
        }.onFailure {
            Log.e(TAG, "Atomic save of memory.json failed", it)
            runCatching { temp.delete() }
        }.getOrDefault(false)
    }

    fun add(context: Context, fact: String): MemoryEntry? = synchronized(lock) {
        val clean = fact.trim()
        if (clean.isEmpty()) return null
        val current = all(context).toMutableList()
        // Deduplicate exact/case-insensitive repeats by updating timestamp
        current.removeAll { it.text.equals(clean, ignoreCase = true) }
        val now = System.currentTimeMillis()
        val entry = MemoryEntry(id = "${now}_${clean.hashCode()}", text = clean, timeMs = now)
        current.add(entry)
        val trimmed = if (current.size > MAX_MEMORY_ENTRIES) {
            current.takeLast(MAX_MEMORY_ENTRIES)
        } else {
            current
        }
        return if (saveAtomic(context, trimmed)) entry else null
    }

    fun removeByQuery(context: Context, about: String): Int = synchronized(lock) {
        val query = about.trim().lowercase(Locale.ENGLISH)
        if (query.isEmpty()) return 0
        val current = all(context)
        val remaining = current.filterNot { it.text.lowercase(Locale.ENGLISH).contains(query) }
        val removed = current.size - remaining.size
        if (removed > 0) saveAtomic(context, remaining)
        return removed
    }

    fun removeById(context: Context, id: String): Boolean = synchronized(lock) {
        val current = all(context)
        val remaining = current.filterNot { it.id == id }
        if (remaining.size == current.size) return false
        return saveAtomic(context, remaining)
    }

    fun clearAll(context: Context): Boolean = synchronized(lock) {
        saveAtomic(context, emptyList())
    }

    fun formatForPrompt(context: Context): String {
        val entries = all(context)
        if (entries.isEmpty()) return ""
        return buildString {
            appendLine("User ke baare me jo tumhe yaad hai:")
            entries.forEach { appendLine("- ${it.text}") }
        }.trimEnd()
    }
}
