package com.example.ai

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.ContactsContract
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.service.RootxAccessibilityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

private const val TAG = "DeviceActionsEngine"

private val TOOL_DIRECTIVE_REGEX = Regex("""\[\[TOOL:\s*([^\]]+?)\s*\]\]""", RegexOption.IGNORE_CASE)

enum class ToolRunStatus {
    RUNNING,
    SUCCESS,
    FAILED
}

data class ToolCallChipData(
    val id: String,
    val toolName: String,
    val summary: String,
    val status: ToolRunStatus
)

data class ParsedToolCall(
    val name: String,
    val args: List<String>
)

data class ToolDirectiveParseResult(
    val cleanText: String,
    val toolCalls: List<ParsedToolCall>
)

data class ToolOutcome(
    val toolName: String,
    val success: Boolean,
    val message: String,
    val needsContactsPermission: Boolean = false
)

/**
 * Real Android device control engine covering all requested Jarvis Part 2 tools:
 * set_torch, get_time, get_battery, open_app, set_volume, whatsapp_message,
 * play_youtube, remember, forget, list_memories.
 */
object DeviceActionsEngine {

    @Volatile
    private var torchStateKnown: Boolean = false

    fun isTorchLikelyOn(): Boolean = torchStateKnown

    fun parseAndStripToolDirectives(rawText: String): ToolDirectiveParseResult {
        val calls = mutableListOf<ParsedToolCall>()
        TOOL_DIRECTIVE_REGEX.findAll(rawText).forEach { match ->
            val inside = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (inside.isBlank()) return@forEach
            val parts = inside.split("|").map { it.trim() }
            val name = parts.firstOrNull()?.lowercase(Locale.ENGLISH).orEmpty()
            if (name.isNotBlank()) {
                calls.add(ParsedToolCall(name = name, args = parts.drop(1)))
            }
        }
        val cleaned = rawText
            .replace(TOOL_DIRECTIVE_REGEX, "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
        return ToolDirectiveParseResult(cleanText = cleaned, toolCalls = calls)
    }

    fun stripToolTagsForStreaming(text: String): String {
        val openIdx = text.indexOf("[[TOOL:", ignoreCase = true)
        val trimmed = if (openIdx >= 0) {
            val closeIdx = text.indexOf("]]", startIndex = openIdx)
            if (closeIdx < 0) text.substring(0, openIdx).trimEnd() else text
        } else text
        return trimmed
            .replace(TOOL_DIRECTIVE_REGEX, "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    suspend fun execute(context: Context, call: ParsedToolCall): ToolOutcome = when (call.name) {
        "set_torch" -> {
            val arg = call.args.firstOrNull()?.lowercase(Locale.ENGLISH).orEmpty()
            val turnOn = arg in setOf("true", "on", "1", "yes", "jalao", "enable")
            setTorch(context, turnOn)
        }
        "get_time" -> ToolOutcome("get_time", true, getTime())
        "get_battery" -> ToolOutcome("get_battery", true, getBattery(context))
        "open_app" -> openApp(context, call.args.firstOrNull().orEmpty())
        "set_volume" -> {
            val pct = call.args.firstOrNull()?.filter { it.isDigit() || it == '-' }?.toIntOrNull() ?: 50
            setVolume(context, pct)
        }
        "whatsapp_message" -> {
            val targetName = call.args.getOrNull(0).orEmpty()
            val msg = call.args.drop(1).joinToString(" | ").ifBlank { call.args.getOrNull(1).orEmpty() }
            sendWhatsAppMessage(context, targetName, msg)
        }
        "play_youtube" -> playYouTube(context, call.args.joinToString(" ").trim())
        "remember" -> {
            val fact = call.args.joinToString(" | ").trim()
            val saved = DeviceMemoryStore.add(context, fact)
            if (saved != null) ToolOutcome("remember", true, "Yaad rakh liya: ${saved.text}")
            else ToolOutcome("remember", false, "Memory save nahi hui (khali text)")
        }
        "forget" -> {
            val about = call.args.joinToString(" ").trim()
            val count = DeviceMemoryStore.removeByQuery(context, about)
            if (count > 0) ToolOutcome("forget", true, "Bhool gaya ($count entry hata di): $about")
            else ToolOutcome("forget", false, "Aisi koi yaad nahi mili: $about")
        }
        "list_memories" -> {
            val list = DeviceMemoryStore.all(context)
            if (list.isEmpty()) ToolOutcome("list_memories", true, "Abhi koi yaad save nahi hai.")
            else ToolOutcome("list_memories", true, "${list.size} yaadein: " + list.takeLast(5).joinToString("; ") { it.text })
        }
        else -> ToolOutcome(call.name, false, "Unknown tool: ${call.name}")
    }

    /** Tool 1: Real camera torch control (zero permission needed). */
    fun setTorch(context: Context, on: Boolean): ToolOutcome = runCatching {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return ToolOutcome("set_torch", false, "Camera service unavailable")
        val cameraId = cm.cameraIdList.firstOrNull { id ->
            val chars = cm.getCameraCharacteristics(id)
            val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            val facing = chars.get(CameraCharacteristics.LENS_FACING)
            hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
        } ?: cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return ToolOutcome("set_torch", false, "Is device par rear torch flash nahi mili")

        cm.setTorchMode(cameraId, on)
        torchStateKnown = on
        ToolOutcome("set_torch", true, if (on) "torch on" else "torch off")
    }.getOrElse { e ->
        Log.e(TAG, "setTorch failed", e)
        ToolOutcome("set_torch", false, e.localizedMessage ?: "Torch toggle fail hui")
    }

    /** Tool 2A: Exact current time, day, and date. */
    fun getTime(): String =
        SimpleDateFormat("EEEE, d MMMM yyyy, h:mm a", Locale.ENGLISH).format(Date())

    /** Tool 2B: Accurate sticky ACTION_BATTERY_CHANGED status (handles USB/AC/Wireless/Full). */
    fun getBattery(context: Context): String {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return "Battery info abhi nahi mili"
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = if (level >= 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else -1
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)

        val source = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "wireless"
            else -> ""
        }
        val isFull = status == BatteryManager.BATTERY_STATUS_FULL || pct == 100 && plugged != 0
        val isCharging = plugged != 0 ||
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val stateLabel = when {
            isFull -> if (source.isNotBlank()) "poori charge ($source)" else "poori charge"
            isCharging -> if (source.isNotBlank()) "charging ho rahi hai ($source)" else "charging ho rahi hai"
            else -> "charging par nahi hai"
        }
        return if (pct >= 0) "$pct% — $stateLabel" else stateLabel
    }

    /** Tool 3: Fuzzy-match and open any installed launcher app (Android 11+ queries ready). */
    fun openApp(context: Context, requestedName: String): ToolOutcome {
        val query = requestedName.trim()
        if (query.isEmpty()) return ToolOutcome("open_app", false, "App ka naam khali hai")

        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
        if (resolveInfos.isEmpty()) {
            return ToolOutcome("open_app", false, "Apps ki list read nahi ho saki")
        }

        data class AppEntry(val label: String, val pkg: String, val score: Int)

        val qLower = query.lowercase(Locale.ENGLISH)
        val ranked = resolveInfos.mapNotNull { info ->
            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
            val pkg = info.activityInfo?.packageName.orEmpty()
            if (label.isBlank() || pkg.isBlank()) return@mapNotNull null
            val lLower = label.lowercase(Locale.ENGLISH)
            val score = when {
                lLower == qLower -> 1000
                lLower.startsWith(qLower) -> 800
                lLower.contains(qLower) || qLower.contains(lLower) -> 650
                else -> {
                    val dist = levenshtein(qLower, lLower)
                    val maxLen = maxOf(qLower.length, lLower.length).coerceAtLeast(1)
                    ((1.0 - dist.toDouble() / maxLen) * 500).roundToInt()
                }
            }
            AppEntry(label, pkg, score)
        }.distinctBy { it.pkg }.sortedByDescending { it.score }

        val best = ranked.firstOrNull()
        if (best != null && best.score >= 300) {
            val launch = pm.getLaunchIntentForPackage(best.pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return runCatching {
                    context.startActivity(launch)
                    ToolOutcome("open_app", true, "opened ${best.label}")
                }.getOrElse {
                    ToolOutcome("open_app", false, "App open karne mein error: ${best.label}")
                }
            }
        }
        val suggestions = ranked.take(3).joinToString(", ") { it.label }
        return ToolOutcome(
            "open_app",
            false,
            if (suggestions.isNotBlank()) "app nahi mili: $query (Shayad: $suggestions)" else "app nahi mili: $query"
        )
    }

    /** Tool 4: Clamp 0–100 and set BOTH STREAM_MUSIC & STREAM_VOICE_CALL proportionally. */
    fun setVolume(context: Context, percent: Int): ToolOutcome = runCatching {
        val clamped = percent.coerceIn(0, 100)
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return ToolOutcome("set_volume", false, "AudioManager unavailable")

        val musicMax = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val targetMusic = ((clamped / 100f) * musicMax).roundToInt().coerceIn(0, musicMax)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, targetMusic, AudioManager.FLAG_SHOW_UI)

        runCatching {
            val callMax = am.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL).coerceAtLeast(1)
            val targetCall = ((clamped / 100f) * callMax).roundToInt().coerceIn(0, callMax)
            am.setStreamVolume(AudioManager.STREAM_VOICE_CALL, targetCall, 0)
        }

        val actualPct = ((targetMusic * 100f) / musicMax).roundToInt()
        ToolOutcome("set_volume", true, "Volume $actualPct% set ho gaya")
    }.getOrElse { e ->
        ToolOutcome("set_volume", false, e.localizedMessage ?: "Volume change fail hui")
    }

    private data class CleanContact(
        val name: String,
        val fullNumber: String,
        val last10: String,
        val isWhatsAppAccount: Boolean
    )

    /**
     * Tool 5 (Bonus): WhatsApp message with deduplicated smart contact lookup (last 10 digits,
     * prefers com.whatsapp row, exact full-name priority) + flag-gated Accessibility auto-Send.
     */
    suspend fun sendWhatsAppMessage(
        context: Context,
        contactQuery: String,
        message: String
    ): ToolOutcome = withContext(Dispatchers.IO) {
        val query = contactQuery.trim()
        val body = message.trim()
        if (query.isEmpty() || body.isEmpty()) {
            return@withContext ToolOutcome("whatsapp_message", false, "Contact naam aur message dono zaroori hain")
        }

        val hasContactsPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasContactsPerm) {
            return@withContext ToolOutcome(
                toolName = "whatsapp_message",
                success = false,
                message = "Contacts permission chahiye — permission allow karke dobara bolein",
                needsContactsPermission = true
            )
        }

        val contacts = loadDeduplicatedContacts(context)
        if (contacts.isEmpty()) {
            return@withContext ToolOutcome("whatsapp_message", false, "Phone contacts khali hain ya read nahi hue")
        }

        val qLower = query.lowercase(Locale.ENGLISH)
        val exactMatches = contacts.filter { it.name.equals(qLower, ignoreCase = true) }

        val chosen = when {
            exactMatches.size == 1 -> exactMatches.first()
            exactMatches.size > 1 -> {
                val names = exactMatches.distinctBy { it.last10 }.joinToString(", ") { "${it.name} (…${it.last10.takeLast(4)})" }
                return@withContext ToolOutcome("whatsapp_message", false, "Multiple contacts mile: $names. Poora naam ya number confirm karein.")
            }
            else -> {
                val containsMatches = contacts.filter { it.name.lowercase(Locale.ENGLISH).contains(qLower) }
                when {
                    containsMatches.size == 1 -> containsMatches.first()
                    containsMatches.size > 1 -> {
                        val names = containsMatches.take(5).joinToString(", ") { it.name }
                        return@withContext ToolOutcome("whatsapp_message", false, "Multiple contacts mile: $names. Kis ko bhejna hai?")
                    }
                    else -> {
                        val closest = contacts
                            .map { it to levenshtein(qLower, it.name.lowercase(Locale.ENGLISH)) }
                            .sortedBy { it.second }
                            .take(3)
                            .joinToString(", ") { it.first.name }
                        return@withContext ToolOutcome(
                            "whatsapp_message",
                            false,
                            "contact nahi mila: $query" + if (closest.isNotBlank()) " (Shayad: $closest)" else ""
                        )
                    }
                }
            }
        }

        val waNumber = normalizeWhatsAppNumber(chosen.fullNumber)
        val last4 = waNumber.takeLast(4)
        val encodedMsg = URLEncoder.encode(body, "UTF-8")
        val uri = Uri.parse("https://wa.me/$waNumber?text=$encodedMsg")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val accessOn = RootxAccessibilityService.isEnabled(context)
        val sendDeferred = if (accessOn) RootxAccessibilityService.armWhatsAppSend() else null

        val launched = withContext(Dispatchers.Main) {
            runCatching {
                context.startActivity(intent)
                true
            }.getOrElse {
                // Fallback to WA Business if personal isn't installed
                runCatching {
                    intent.setPackage("com.whatsapp.w4b")
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
            }
        }

        if (!launched) {
            RootxAccessibilityService.clearWhatsAppFlag()
            return@withContext ToolOutcome("whatsapp_message", false, "WhatsApp open nahi hua (installed check karein)")
        }

        if (!accessOn || sendDeferred == null) {
            return@withContext ToolOutcome(
                "whatsapp_message",
                false,
                "Accessibility band hai, Settings me on karo, abhi Send khud dabao (${chosen.name} …$last4)"
            )
        }

        val clicked = RootxAccessibilityService.awaitWhatsAppSend(sendDeferred)
        return@withContext if (clicked) {
            ToolOutcome("whatsapp_message", true, "${chosen.name} (…$last4) ko message bhej diya")
        } else {
            ToolOutcome("whatsapp_message", false, "chat khol di (${chosen.name} …$last4) par Send nahi daba, khud dabao")
        }
    }

    /**
     * Tool 6: Opens YouTube search and uses flag-gated AccessibilityService to play
     * the first REAL non-Ad, non-Shorts video (15s timeout, 500ms polling).
     */
    suspend fun playYouTube(context: Context, query: String): ToolOutcome = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext ToolOutcome("play_youtube", false, "Gaane ya video ka naam khali hai")

        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val ytIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
            setPackage("com.google.android.youtube")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val accessOn = RootxAccessibilityService.isEnabled(context)
        val playDeferred = if (accessOn) RootxAccessibilityService.armYouTubeAutoPlay() else null

        val opened = withContext(Dispatchers.Main) {
            runCatching {
                context.startActivity(ytIntent)
                true
            }.getOrElse {
                runCatching {
                    val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(web)
                    true
                }.getOrDefault(false)
            }
        }

        if (!opened) {
            RootxAccessibilityService.clearYouTubeFlag()
            return@withContext ToolOutcome("play_youtube", false, "YouTube open nahi hua")
        }

        if (!accessOn || playDeferred == null) {
            return@withContext ToolOutcome("play_youtube", false, "search khol di, gaana khud chuno (Accessibility band hai)")
        }

        val playedTitle = RootxAccessibilityService.awaitYouTubeAutoPlay(playDeferred)
        return@withContext if (!playedTitle.isNullOrBlank()) {
            ToolOutcome("play_youtube", true, "chala diya: $playedTitle")
        } else {
            ToolOutcome("play_youtube", false, "search khol di, gaana khud chuno")
        }
    }

    private fun loadDeduplicatedContacts(context: Context): List<CleanContact> {
        val byLast10 = linkedMapOf<String, CleanContact>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.RawContacts.ACCOUNT_TYPE
        )
        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                null
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val acctIdx = cursor.getColumnIndex(ContactsContract.RawContacts.ACCOUNT_TYPE)
                while (cursor.moveToNext()) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                    val rawNum = if (numIdx >= 0) cursor.getString(numIdx)?.trim().orEmpty() else ""
                    val acct = if (acctIdx >= 0) cursor.getString(acctIdx)?.lowercase(Locale.ENGLISH).orEmpty() else ""
                    val digits = rawNum.filter { it.isDigit() }
                    if (name.isBlank() || digits.length < 7) continue
                    val last10 = digits.takeLast(10)
                    val isWa = acct.contains("whatsapp")
                    val existing = byLast10[last10]
                    if (existing == null || (!existing.isWhatsAppAccount && isWa)) {
                        byLast10[last10] = CleanContact(name, digits, last10, isWa)
                    }
                }
            }
        }.onFailure {
            Log.e(TAG, "Failed querying contacts", it)
        }
        return byLast10.values.toList()
    }

    /**
     * Resolves a WhatsApp JID ("9198xxxxxxxx@s.whatsapp.net") for a contact name ONLY when
     * READ_CONTACTS is granted and there is an unambiguous match (never guesses).
     */
    fun findWhatsAppJidByName(context: Context, contactName: String): String? {
        val query = contactName.trim()
        if (query.isEmpty()) return null
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return null

        val contacts = loadDeduplicatedContacts(context)
        if (contacts.isEmpty()) return null

        val qLower = query.lowercase(Locale.ENGLISH)
        val exact = contacts.filter { it.name.equals(qLower, ignoreCase = true) }
        val match = when {
            exact.size == 1 -> exact.first()
            exact.size > 1 -> return null
            else -> {
                val contains = contacts.filter {
                    it.name.lowercase(Locale.ENGLISH).contains(qLower) ||
                        qLower.contains(it.name.lowercase(Locale.ENGLISH))
                }
                if (contains.size == 1) contains.first() else return null
            }
        }
        val waNum = normalizeWhatsAppNumber(match.fullNumber)
        return if (waNum.length >= 10) "$waNum@s.whatsapp.net" else null
    }

    private fun normalizeWhatsAppNumber(digitsOnly: String): String {
        val cleaned = digitsOnly.filter { it.isDigit() }.trimStart('0')
        return if (cleaned.length == 10) "91$cleaned" else cleaned
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = i - 1
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = min(min(dp[j] + 1, dp[j - 1] + 1), prev + cost)
                prev = temp
            }
        }
        return dp[b.length]
    }
}
