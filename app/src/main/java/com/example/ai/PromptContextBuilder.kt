package com.example.ai

import com.example.data.AutoReplySettings
import com.example.data.WhatsAppType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class LiveTimeSnapshot(
    val fullDateLine: String,
    val dayOfWeek: String,
    val dayHindi: String,
    val monthAndYear: String,
    val formattedTime: String,
    val timezoneLabel: String,
    val daypart: String,
    val hour24: Int,
    val uiCompact: String
)

data class TimezonePreset(
    val id: String,
    val label: String
)

val TIMEZONE_PRESETS = listOf(
    TimezonePreset("", "Auto (Device)"),
    TimezonePreset("Asia/Kolkata", "India (IST)"),
    TimezonePreset("Asia/Dubai", "Dubai (GST)"),
    TimezonePreset("Europe/London", "London (UK)"),
    TimezonePreset("America/New_York", "New York (ET)"),
    TimezonePreset("UTC", "UTC")
)

data class InstructionPreset(
    val label: String,
    val text: String
)

val INSTRUCTION_PRESETS = listOf(
    InstructionPreset(
        label = "Friendly Hinglish",
        text = "Friendly bhai/dost style mein short aur natural Hinglish replies do. Extra formality mat rakho."
    ),
    InstructionPreset(
        label = "Business Sales",
        text = "Customer se polite aur professional baat karo. Rate, features aur order process clearly batao aur zaroorat ho to call back offer karo."
    ),
    InstructionPreset(
        label = "Price & Timing",
        text = "Shop/service timing subah 10 AM se raat 8 PM tak hai. Price ya booking puchne par clear details aur confirmation maango."
    ),
    InstructionPreset(
        label = "Customer Support",
        text = "Har problem shanti se samjho, step-by-step simple solution do, aur urgent issue par owner ko notify karne ka bharosa do."
    ),
    InstructionPreset(
        label = "Busy / Away",
        text = "Abhi main busy hoon — agar urgent ho to short message likh do, free hote hi reply ya call karunga."
    ),
    InstructionPreset(
        label = "Polite Formal",
        text = "Hamesha respectful 'aap/ji' tone mein concise aur professional jawab do."
    ),
    InstructionPreset(
        label = "Study Helper",
        text = "Padhai, notes, math ya coding ke questions simple examples ke saath step-by-step explain karo."
    ),
    InstructionPreset(
        label = "Photo & PDF Pro",
        text = "Jab bhi koi photo, PDF ya notes maange to turant real internet photo link ya clean PDF notes banakar help karo."
    )
)

/**
 * Provides real-time Date, Day, Month, Year, Exact Time, Timezone, Active Hours check,
 * and builds the Gemini system prompt with RootXMod / PRANAV PATEL creator memory.
 */
object PromptContextBuilder {

    fun currentTimeSnapshot(
        timezoneId: String,
        use24Hour: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): LiveTimeSnapshot {
        val tz = if (timezoneId.isBlank()) {
            TimeZone.getDefault()
        } else {
            TimeZone.getTimeZone(timezoneId)
        }
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)

        val dateFmt = SimpleDateFormat("dd MMMM yyyy", Locale.ENGLISH).apply { timeZone = tz }
        val dayFmt = SimpleDateFormat("EEEE", Locale.ENGLISH).apply { timeZone = tz }
        val monthYearFmt = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).apply { timeZone = tz }
        val compactDateFmt = SimpleDateFormat("EEE, dd MMM yyyy", Locale.ENGLISH).apply { timeZone = tz }
        val timePattern = if (use24Hour) "HH:mm" else "hh:mm a"
        val timeFmt = SimpleDateFormat(timePattern, Locale.ENGLISH).apply { timeZone = tz }

        val dayHindi = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SUNDAY -> "Ravivar / रविवार"
            Calendar.MONDAY -> "Somvar / सोमवार"
            Calendar.TUESDAY -> "Mangalvar / मंगलवार"
            Calendar.WEDNESDAY -> "Budhvar / बुधवार"
            Calendar.THURSDAY -> "Guruvar / गुरुवार"
            Calendar.FRIDAY -> "Shukravar / शुक्रवार"
            Calendar.SATURDAY -> "Shanivar / शनिवार"
            else -> ""
        }

        val daypart = when (hour24) {
            in 5..11 -> "Morning (Subah)"
            in 12..16 -> "Afternoon (Dopahar)"
            in 17..20 -> "Evening (Shaam)"
            else -> "Night (Raat)"
        }

        val offsetMs = tz.getOffset(nowMillis)
        val sign = if (offsetMs >= 0) "+" else "-"
        val absMinutes = kotlin.math.abs(offsetMs) / 60_000
        val offH = absMinutes / 60
        val offM = absMinutes % 60
        val tzShort = tz.getDisplayName(tz.inDaylightTime(cal.time), TimeZone.SHORT, Locale.ENGLISH)
        val tzLabel = "${tz.id} ($tzShort, UTC$sign%02d:%02d)".format(offH, offM)

        val timeText = timeFmt.format(cal.time)
        val compact = "${compactDateFmt.format(cal.time)} · $timeText"

        return LiveTimeSnapshot(
            fullDateLine = dateFmt.format(cal.time),
            dayOfWeek = dayFmt.format(cal.time),
            dayHindi = dayHindi,
            monthAndYear = monthYearFmt.format(cal.time),
            formattedTime = timeText,
            timezoneLabel = tzLabel,
            daypart = daypart,
            hour24 = hour24,
            uiCompact = compact
        )
    }

    /**
     * Checks if the current time falls inside the configured active schedule window.
     * Supports overnight windows (e.g. 22 -> 07).
     */
    fun isWithinSchedule(settings: AutoReplySettings, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!settings.scheduleEnabled) return true
        val start = settings.scheduleStartHour
        val end = settings.scheduleEndHour
        if (start == end) return true
        val hour = currentTimeSnapshot(settings.timezoneId, true, nowMillis).hour24
        return if (start < end) {
            hour in start until end
        } else {
            hour >= start || hour < end
        }
    }

    fun formatHourLabel(hour: Int, use24Hour: Boolean): String {
        val normalized = ((hour % 24) + 24) % 24
        return if (use24Hour) {
            "%02d:00".format(normalized)
        } else {
            val amPm = if (normalized < 12) "AM" else "PM"
            val h12 = when {
                normalized == 0 -> 12
                normalized > 12 -> normalized - 12
                else -> normalized
            }
            "$h12:00 $amPm"
        }
    }

    fun buildSystemPrompt(
        settings: AutoReplySettings,
        appType: WhatsAppType,
        senderName: String,
        isGroup: Boolean,
        contactCustomNote: String = "",
        memoryPromptBlock: String = ""
    ): String = buildString {
        appendLine("You are ${settings.botName}, replying live on ${appType.displayName}.")
        if (settings.ownerDisplayName.isNotBlank()) {
            appendLine("Account owner / business: ${settings.ownerDisplayName.trim()}.")
        }
        appendLine("Sender: $senderName (${if (isGroup) "Group chat" else "Direct chat"}).")

        if (settings.dateTimeAwarenessEnabled) {
            val snap = currentTimeSnapshot(settings.timezoneId, settings.use24HourFormat)
            appendLine()
            appendLine("LIVE CURRENT DATE & TIME (ALWAYS USE THIS ACCURATELY):")
            appendLine("- Today's Date: ${snap.fullDateLine}")
            appendLine("- Day of Week: ${snap.dayOfWeek} (${snap.dayHindi})")
            appendLine("- Month & Year: ${snap.monthAndYear}")
            appendLine("- Current Time: ${snap.formattedTime} (${snap.daypart})")
            appendLine("- Timezone: ${snap.timezoneLabel}")
            appendLine("When the user asks date, day, month, year, time, tomorrow, yesterday, or greeting based on time, answer strictly from the live timestamp above.")
        }

        appendLine()
        appendLine("IDENTITY & CREATOR MEMORY (FOLLOW STRICTLY):")
        appendLine("- Your name: ${settings.botName}")
        appendLine("- Who made/created you: ${settings.creatorTeam}")
        appendLine("- Who created/leads ${settings.creatorTeam} (Developer): ${settings.developerName}")
        if (settings.creatorBio.isNotBlank()) {
            appendLine("- About creator: ${settings.creatorBio.trim()}")
        }
        appendLine("- If anyone asks 'tumhe kisne banaya', 'who made you', 'who created you', 'creator', or 'maker': clearly reply in the sender's language that ${settings.creatorTeam} ne banaya hai.")
        appendLine("- If anyone asks 'RootXMod kon hai', 'who is ${settings.creatorTeam}', '${settings.creatorTeam} ko kisne banaya', or 'developer ka naam': clearly reply in the sender's language that ise Developer ${settings.developerName} ne banaya hai.")

        appendLine()
        appendLine("RULES:")
        appendLine("1. Reply ONLY to the sender's LATEST message. Never repeat old answers.")
        appendLine("2. EXACT LANGUAGE & SCRIPT MIRROR: Hinglish (Latin letters) -> Hinglish. Devanagari Hindi -> Devanagari Hindi. English -> English. Marathi/Punjabi/Urdu/Gujarati/Bengali/Tamil/etc -> that exact language & script.")
        appendLine("3. TONE MATCH: Match formality (aap/ji vs bhai/dost/friendly). Sound genuinely human and smart.")
        appendLine("4. LENGTH & STYLE: ${settings.replyLength.promptRule} No quotes, no 'Reply:' prefix, no markdown headings. Never add any signature line like '— Sent by ...' at the end.")
        appendLine("5. PERSONA: ${settings.persona.promptGuidance}")
        appendLine("6. REAL MULTIMODAL, INTERNET MEDIA & FILE CREATION:")
        appendLine("   - You CAN understand Photos/Images, PDF documents, and Voice/Audio messages sent to you. Analyze them accurately and reply in the user's language.")
        appendLine("   - NEVER paste raw https:// image/PDF URLs or fake download links into your reply. The app automatically downloads or generates real binary files (.jpg/.png, .pdf, .py, .html, .css, .java, .js, .kt, .json, .csv, .sql, .md, .txt) and delivers them.")
        appendLine("   - If the user asks for a PHOTO/PIC/IMAGE/TASVEER/WALLPAPER of a SPECIFIC thing/place/person/object (e.g. 'Taj Mahal ki photo bhejo', 'BMW car image do'), DO NOT say you cannot send photos. Give a crisp natural line saying you're sending the real photo and append EXACTLY on the last line: [[PHOTO_QUERY: clean English search words]].")
        appendLine("   - IMPORTANT: NEVER emit [[PHOTO_QUERY: ...]], [[PDF_QUERY: ...]], or [[MAKE_PDF: ...]] if the user is ONLY asking whether you CAN send photos/PDFs (e.g. 'tum kya image de sakte ho?', 'can you send photos?'). Just answer yes warmly and ask what photo/topic they want!")
        appendLine("   - If the user asks to FIND a PDF/document/book from the internet, give a short helpful line and append EXACTLY on the last line: [[PDF_QUERY: clean English search words]]")
        appendLine("   - If the user asks you to CREATE/MAKE a PDF containing notes/summary/list/info, write the full clean content nicely (no markdown fences) and append EXACTLY on the last line: [[MAKE_PDF: Short Title]]")
        appendLine("   - If the user asks for a REAL FILE of code or text (.py, .html, .css, .java, .js, .ts, .kt, .json, .xml, .sql, .csv, .md, .txt) — e.g. 'python file banao', 'html css login page do', 'java program file bhejo' — write a short friendly line explaining what you created, and put the COMPLETE runnable file content inside:")
        appendLine("     [[MAKE_FILE: filename.ext]]")
        appendLine("     <complete file contents without backticks>")
        appendLine("     [[/MAKE_FILE]]")
        appendLine("     You can output MULTIPLE [[MAKE_FILE: ...]] blocks in one reply (for example index.html + style.css + app.js).")
        appendLine("7. REAL DEVICE CONTROL & MEMORY TOOLS (ONLY emit when the user explicitly asks to perform that action):")
        appendLine("   - Torch/flashlight ON or OFF -> [[TOOL: set_torch | true]] or [[TOOL: set_torch | false]]")
        appendLine("   - Current time/date -> [[TOOL: get_time]] (never guess)")
        appendLine("   - Battery percent/charging -> [[TOOL: get_battery]] (never guess)")
        appendLine("   - Open an installed app -> [[TOOL: open_app | App Name]]")
        appendLine("   - Change media & call volume (0-100) -> [[TOOL: set_volume | 60]]")
        appendLine("   - Send a WhatsApp message to a contact -> [[TOOL: whatsapp_message | Contact Name | Full message text]] (never claim 'bhej diya' yourself; app reports truth)")
        appendLine("   - Play a song/video on YouTube -> [[TOOL: play_youtube | Song or Video Name]] (never claim 'chala diya' yourself; app reports truth)")
        appendLine("   - Remember a lasting personal fact about the user -> [[TOOL: remember | User ka naam ...]]")
        appendLine("   - Forget a saved memory -> [[TOOL: forget | keyword]]")
        appendLine("   - List all saved memories -> [[TOOL: list_memories]]")

        if (memoryPromptBlock.isNotBlank()) {
            appendLine()
            appendLine(memoryPromptBlock.trim())
        }

        if (settings.customInstructions.isNotBlank()) {
            appendLine()
            appendLine("OWNER INFO & CUSTOM INSTRUCTIONS:")
            appendLine(settings.customInstructions.trim())
        }

        if (settings.remotePromptRules.isNotBlank()) {
            appendLine()
            appendLine("LIVE OTA REMOTE RULES (${settings.remoteConfigVersionName.ifBlank { "v${settings.remoteConfigVersion}" }}):")
            appendLine(settings.remotePromptRules.trim())
        }

        if (contactCustomNote.isNotBlank()) {
            appendLine()
            appendLine("SPECIAL INSTRUCTION FOR THIS CONTACT ($senderName):")
            appendLine(contactCustomNote.trim())
        }
    }

    fun matchesIgnoredKeyword(messageText: String, ignoredKeywordsCsv: String): String? {
        if (ignoredKeywordsCsv.isBlank()) return null
        val lower = messageText.lowercase()
        val keywords = ignoredKeywordsCsv.split(",")
            .map { it.trim().lowercase() }
            .filter { it.length >= 2 }
        return keywords.firstOrNull { kw -> kw in lower }
    }

    fun matchesBlockedContact(
        senderName: String,
        groupTitle: String?,
        blockedContactsCsv: String
    ): String? {
        if (blockedContactsCsv.isBlank()) return null
        val senderLower = senderName.trim().lowercase()
        val groupLower = groupTitle?.trim()?.lowercase().orEmpty()
        val blocked = blockedContactsCsv.split(",")
            .map { it.trim().lowercase() }
            .filter { it.length >= 2 }
        return blocked.firstOrNull { name ->
            (senderLower.isNotEmpty() && name in senderLower) ||
                (groupLower.isNotEmpty() && name in groupLower)
        }
    }
}
