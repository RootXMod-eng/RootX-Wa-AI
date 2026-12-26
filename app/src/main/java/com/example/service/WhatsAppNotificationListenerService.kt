package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.ai.CodeFileGenerator
import com.example.ai.DeviceActionsEngine
import com.example.ai.GeminiReplyEngine
import com.example.ai.MediaAttachment
import com.example.ai.MediaAttachmentLoader
import com.example.ai.MediaKind
import com.example.ai.PromptContextBuilder
import com.example.ai.SmartToolsEngine
import com.example.ai.WebMediaFinder
import com.example.data.AppDatabase
import com.example.data.AutoRuleCodec
import com.example.data.ChatRepository
import com.example.data.ContactNotesCodec
import com.example.data.ReplyScope
import com.example.data.ReplyStatus
import com.example.data.SettingsRepository
import com.example.data.WhatsAppType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

private const val TAG = "RootxWAListener"
private const val EXACT_REPOST_DEDUP_MS = 12_000L
private const val MAX_DEDUP_ENTRIES = 300
private const val WAKELOCK_TIMEOUT_MS = 45_000L

data class ReplyHandle(
    val actionIntent: PendingIntent,
    val remoteInputs: Array<RemoteInput>,
    val postedAt: Long = System.currentTimeMillis()
)

object ServiceRuntimeState {
    private val _isListenerConnected = MutableStateFlow(false)
    val isListenerConnected: StateFlow<Boolean> = _isListenerConnected.asStateFlow()

    private val _isKeepAliveRunning = MutableStateFlow(false)
    val isKeepAliveRunning: StateFlow<Boolean> = _isKeepAliveRunning.asStateFlow()

    private val _processingSender = MutableStateFlow<String?>(null)
    val processingSender: StateFlow<String?> = _processingSender.asStateFlow()

    private val _queueDepth = MutableStateFlow(0)
    val queueDepth: StateFlow<Int> = _queueDepth.asStateFlow()

    private val _lastEventSummary = MutableStateFlow<String?>(null)
    val lastEventSummary: StateFlow<String?> = _lastEventSummary.asStateFlow()

    private val _lastEventTimeMs = MutableStateFlow<Long?>(null)
    val lastEventTimeMs: StateFlow<Long?> = _lastEventTimeMs.asStateFlow()

    val replyHandles = ConcurrentHashMap<String, ReplyHandle>()
    val lastSentReplyByContact = ConcurrentHashMap<String, String>()

    private val pendingCounter = AtomicInteger(0)
    private val activeSenders = ConcurrentHashMap.newKeySet<String>()

    fun setConnected(connected: Boolean) {
        _isListenerConnected.value = connected
    }

    fun setKeepAliveRunning(running: Boolean) {
        _isKeepAliveRunning.value = running
    }

    fun markProcessingStarted(sender: String) {
        activeSenders.add(sender)
        _processingSender.value = sender
    }

    fun markProcessingFinished(sender: String) {
        activeSenders.remove(sender)
        _processingSender.value = activeSenders.firstOrNull()
    }

    fun incrementQueue() {
        _queueDepth.value = pendingCounter.incrementAndGet()
    }

    fun decrementQueue() {
        _queueDepth.value = pendingCounter.decrementAndGet().coerceAtLeast(0)
    }

    fun setLastEvent(summary: String) {
        _lastEventSummary.value = summary
        _lastEventTimeMs.value = System.currentTimeMillis()
    }
}

private data class ParsedNotification(
    val contactKey: String,
    val senderName: String,
    val groupTitle: String?,
    val isGroup: Boolean,
    val messageText: String,
    val messageTimeMs: Long,
    val packageName: String,
    val notificationKey: String?,
    val appType: WhatsAppType,
    val replyHandle: ReplyHandle,
    val attachments: List<MediaAttachment> = emptyList()
)

class WhatsAppNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var chatRepository: ChatRepository
    private lateinit var settingsRepository: SettingsRepository
    private val geminiEngine = GeminiReplyEngine()

    private val recentFingerprints = ConcurrentHashMap<String, Long>()
    private val lastProcessedByContact = ConcurrentHashMap<String, Pair<Long, String>>()
    private val lastReplyTimeByContact = ConcurrentHashMap<String, Long>()
    private val contactChannels = ConcurrentHashMap<String, Channel<ParsedNotification>>()
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        val db = AppDatabase.getInstance(applicationContext)
        chatRepository = ChatRepository(db.chatThreadDao(), db.messageLogDao())
        settingsRepository = SettingsRepository(applicationContext)
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "rootx:auto_reply_lock")?.apply {
            setReferenceCounted(true)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        ServiceRuntimeState.setConnected(true)
        ServiceRuntimeState.setLastEvent("Connected · Turbo Zero-Skip ready")
        serviceScope.launch {
            val settings = settingsRepository.settingsFlow.first()
            if (settings.keepAliveEnabled && settings.masterEnabled) {
                KeepAliveForegroundService.start(applicationContext)
            }
            // Catch up any fresh (<3 min old) unread notifications that arrived during a brief disconnect
            runCatching {
                val cutoffMs = System.currentTimeMillis() - 180_000L
                activeNotifications?.forEach { sbn ->
                    if (sbn != null && sbn.postTime >= cutoffMs) {
                        onNotificationPosted(sbn)
                    }
                }
            }
        }
        Log.d(TAG, "ROOTX WA AI NotificationListener connected.")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        ServiceRuntimeState.setConnected(false)
        // Ask Android to rebind cleanly if permission is still enabled, plus retry after 3s
        runCatching {
            requestRebind(ComponentName(this, WhatsAppNotificationListenerService::class.java))
        }
        serviceScope.launch {
            delay(3_000L)
            if (!ServiceRuntimeState.isListenerConnected.value &&
                SystemStatusHelper.isNotificationListenerEnabled(applicationContext)
            ) {
                SystemStatusHelper.requestListenerRebind(applicationContext)
            }
        }
        Log.d(TAG, "ROOTX WA AI NotificationListener disconnected; requested rebind.")
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        KeepAliveForegroundService.scheduleRestart(applicationContext, 1_500L)
        SystemStatusHelper.requestListenerRebind(applicationContext)
    }

    override fun onDestroy() {
        ServiceRuntimeState.setConnected(false)
        contactChannels.values.forEach { it.close() }
        contactChannels.clear()
        runCatching {
            while (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val appType = WhatsAppType.fromPackage(sbn.packageName) ?: return

        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val parsed = parseWhatsAppNotification(sbn, appType) ?: return
        if (parsed.attachments.isEmpty() && isSystemOrNoiseMessage(parsed.messageText)) return

        // Always cache the freshest inline reply handle for this contact
        ServiceRuntimeState.replyHandles[parsed.contactKey] = parsed.replyHandle

        // 1. Self-echo guard: ignore when WhatsApp re-posts our own sent AI reply (with or without signature)
        val lastSent = ServiceRuntimeState.lastSentReplyByContact[parsed.contactKey]
        if (!lastSent.isNullOrBlank()) {
            val norm = parsed.messageText.trim()
            val lastSentCore = GeminiReplyEngine.stripTrailingSignature(lastSent, "— Sent by ROOTX WA AI")
            if (norm.equals(lastSent, ignoreCase = true) ||
                norm.equals(lastSentCore, ignoreCase = true) ||
                (norm.length > 8 && lastSent.startsWith(norm, ignoreCase = true)) ||
                (norm.length > 8 && lastSentCore.startsWith(norm, ignoreCase = true))
            ) {
                Log.d(TAG, "Ignored own reply echo for ${parsed.contactKey}")
                return
            }
        }

        // 2. Stale/already-processed exact message guard (prevents replying to older bundled messages)
        val lastProcessed = lastProcessedByContact[parsed.contactKey]
        if (lastProcessed != null &&
            parsed.messageTimeMs > 0L &&
            parsed.messageTimeMs <= lastProcessed.first &&
            parsed.messageText.trim().equals(lastProcessed.second, ignoreCase = true)
        ) {
            return
        }

        // 3. Short exact-repost notification guard (avoids double-firing Android notification updates)
        if (isDuplicateRepost(parsed.contactKey, parsed.messageText, parsed.messageTimeMs)) {
            return
        }

        lastProcessedByContact[parsed.contactKey] = parsed.messageTimeMs to parsed.messageText.trim()

        // Enqueue into per-contact FIFO channel so NO message is ever dropped!
        enqueueMessage(parsed)
    }

    private fun enqueueMessage(parsed: ParsedNotification) {
        val channel = contactChannels.computeIfAbsent(parsed.contactKey) {
            Channel<ParsedNotification>(Channel.UNLIMITED).also { ch ->
                serviceScope.launch {
                    for (item in ch) {
                        handleQueuedMessage(item)
                    }
                }
            }
        }
        val sent = channel.trySend(parsed)
        if (sent.isSuccess) {
            ServiceRuntimeState.incrementQueue()
        }
    }

    private suspend fun handleQueuedMessage(parsed: ParsedNotification) {
        val lock = wakeLock
        try {
            runCatching { lock?.acquire(WAKELOCK_TIMEOUT_MS) }
            processIncomingMessage(parsed)
        } finally {
            ServiceRuntimeState.decrementQueue()
            runCatching {
                if (lock?.isHeld == true) lock.release()
            }
        }
    }

    private suspend fun processIncomingMessage(parsed: ParsedNotification) {
        val settings = settingsRepository.settingsFlow.first()

        // 1. Master & per-app toggle
        if (!settings.masterEnabled) {
            ServiceRuntimeState.setLastEvent("Paused — skipped ${parsed.senderName}")
            return
        }
        val appEnabled = when (parsed.appType) {
            WhatsAppType.WHATSAPP -> settings.whatsappEnabled
            WhatsAppType.WHATSAPP_BUSINESS -> settings.whatsappBusinessEnabled
        }
        if (!appEnabled) {
            ServiceRuntimeState.setLastEvent("${parsed.appType.shortLabel} OFF — skipped ${parsed.senderName}")
            return
        }

        // 2. Active hours schedule check
        if (!PromptContextBuilder.isWithinSchedule(settings)) {
            val startLabel = PromptContextBuilder.formatHourLabel(settings.scheduleStartHour, settings.use24HourFormat)
            val endLabel = PromptContextBuilder.formatHourLabel(settings.scheduleEndHour, settings.use24HourFormat)
            ServiceRuntimeState.setLastEvent("Outside active hours ($startLabel–$endLabel)")
            return
        }

        // 3. Smart keyword skip filter (local + live OTA remote keywords)
        val combinedIgnored = listOf(settings.ignoredKeywords, settings.remoteExtraKeywords)
            .filter { it.isNotBlank() }
            .joinToString(",")
        val matchedKeyword = PromptContextBuilder.matchesIgnoredKeyword(parsed.messageText, combinedIgnored)
        if (matchedKeyword != null) {
            chatRepository.recordIncoming(
                contactKey = parsed.contactKey,
                senderName = parsed.senderName,
                groupTitle = parsed.groupTitle,
                packageName = parsed.packageName,
                appType = parsed.appType,
                isGroup = parsed.isGroup,
                incomingText = parsed.messageText,
                notificationKey = parsed.notificationKey,
                initialStatus = ReplyStatus.SKIPPED,
                errorMessage = "Skipped sensitive/filtered keyword: \"$matchedKeyword\""
            )
            ServiceRuntimeState.setLastEvent("Filtered keyword '$matchedKeyword'")
            return
        }

        // 4. Scope check
        when (settings.replyScope) {
            ReplyScope.PERSONAL_ONLY -> if (parsed.isGroup) return
            ReplyScope.GROUPS_ONLY -> if (!parsed.isGroup) return
            ReplyScope.ALL -> Unit
        }

        // 3. Per-contact mute OR blocked contact name list
        val blockedMatch = PromptContextBuilder.matchesBlockedContact(
            senderName = parsed.senderName,
            groupTitle = parsed.groupTitle,
            blockedContactsCsv = settings.blockedContactsCsv
        )
        val existingThread = chatRepository.getThread(parsed.contactKey)
        if (existingThread?.isMuted == true || blockedMatch != null) {
            chatRepository.recordIncoming(
                contactKey = parsed.contactKey,
                senderName = parsed.senderName,
                groupTitle = parsed.groupTitle,
                packageName = parsed.packageName,
                appType = parsed.appType,
                isGroup = parsed.isGroup,
                incomingText = parsed.messageText,
                notificationKey = parsed.notificationKey,
                initialStatus = ReplyStatus.SKIPPED,
                errorMessage = if (blockedMatch != null) {
                    "Auto-reply OFF (blocked name: \"$blockedMatch\")."
                } else {
                    "Auto-reply muted for this contact."
                }
            )
            ServiceRuntimeState.setLastEvent("Auto-reply OFF: ${parsed.senderName}")
            return
        }

        // 4. Optional cooldown (default is 0s = Zero-Skip Turbo!)
        val now = System.currentTimeMillis()
        val lastReplyAt = lastReplyTimeByContact[parsed.contactKey] ?: 0L
        if (settings.cooldownSeconds > 0 && (now - lastReplyAt) < settings.cooldownSeconds * 1000L) {
            chatRepository.recordIncoming(
                contactKey = parsed.contactKey,
                senderName = parsed.senderName,
                groupTitle = parsed.groupTitle,
                packageName = parsed.packageName,
                appType = parsed.appType,
                isGroup = parsed.isGroup,
                incomingText = parsed.messageText,
                notificationKey = parsed.notificationKey,
                initialStatus = ReplyStatus.SKIPPED,
                errorMessage = "Cooldown ${settings.cooldownSeconds}s active. Set Cooldown to 0s for Zero-Skip."
            )
            ServiceRuntimeState.setLastEvent("Cooldown skipped ${parsed.senderName}")
            return
        }

        val logId = chatRepository.recordIncoming(
            contactKey = parsed.contactKey,
            senderName = parsed.senderName,
            groupTitle = parsed.groupTitle,
            packageName = parsed.packageName,
            appType = parsed.appType,
            isGroup = parsed.isGroup,
            incomingText = parsed.messageText,
            notificationKey = parsed.notificationKey,
            initialStatus = ReplyStatus.THINKING
        )

        val displayLabel = parsed.groupTitle ?: parsed.senderName
        ServiceRuntimeState.markProcessingStarted(displayLabel)
        ServiceRuntimeState.setLastEvent("Replying to ${parsed.senderName} (${parsed.appType.shortLabel})...")

        // 5. Instant Agent Keyword Auto-Rules (<10ms reply — local rules take priority over OTA remote rules)
        if (settings.agentRulesEnabled) {
            val localRules = AutoRuleCodec.decode(settings.autoRulesJson)
            val remoteRules = AutoRuleCodec.decode(settings.remoteAutoRulesJson)
            val rules = localRules + remoteRules
            val matchedRule = AutoRuleCodec.findMatchingRule(parsed.messageText, rules)
            if (matchedRule != null) {
                val ruleStart = System.currentTimeMillis()
                val ruleReply = GeminiReplyEngine.applySignatureSafe(matchedRule.replyText, settings)
                val handle = ServiceRuntimeState.replyHandles[parsed.contactKey] ?: parsed.replyHandle
                ServiceRuntimeState.lastSentReplyByContact[parsed.contactKey] = ruleReply
                val sendError = sendDirectReply(applicationContext, handle, ruleReply)
                val latency = (System.currentTimeMillis() - ruleStart).coerceAtLeast(1L)
                if (sendError == null) {
                    lastReplyTimeByContact[parsed.contactKey] = System.currentTimeMillis()
                    chatRepository.completeReply(
                        logId = logId,
                        contactKey = parsed.contactKey,
                        replyText = ruleReply,
                        status = ReplyStatus.SENT,
                        errorMessage = null,
                        modelUsed = "Rule · ${matchedRule.title}",
                        latencyMs = latency
                    )
                    ServiceRuntimeState.setLastEvent("Instant Rule '${matchedRule.title}' → ${parsed.senderName}")
                } else {
                    ServiceRuntimeState.lastSentReplyByContact.remove(parsed.contactKey)
                    chatRepository.completeReply(
                        logId = logId,
                        contactKey = parsed.contactKey,
                        replyText = ruleReply,
                        status = ReplyStatus.FAILED,
                        errorMessage = sendError,
                        modelUsed = "Rule · ${matchedRule.title}",
                        latencyMs = latency
                    )
                    ServiceRuntimeState.setLastEvent("Rule send failed for ${parsed.senderName}")
                }
                ServiceRuntimeState.markProcessingFinished(displayLabel)
                return
            }
        }

        try {
            val history = chatRepository.getRecentConversationHistory(
                contactKey = parsed.contactKey,
                limit = settings.contextTurns
            )

            // Include sender attribution in group chats so Gemini knows exactly who asked
            val promptMessage = if (parsed.isGroup) {
                "[${parsed.senderName}]: ${parsed.messageText}"
            } else {
                parsed.messageText
            }

            val contactCustomNote = ContactNotesCodec
                .decode(settings.contactNotesJson)[parsed.contactKey]
                .orEmpty()

            // Fetch real verified live weather / currency / exact GST / math facts if requested
            val liveFacts = runCatching {
                SmartToolsEngine.detectAndFetchLiveFacts(parsed.messageText)
            }.getOrNull()
            val enrichedMessage = if (!liveFacts.isNullOrBlank()) {
                "$promptMessage\n\n[$liveFacts Use these exact verified numbers in your natural reply.]"
            } else {
                promptMessage
            }

            val result = geminiEngine.generateReply(
                context = applicationContext,
                incomingMessage = enrichedMessage,
                senderName = parsed.senderName,
                appType = parsed.appType,
                isGroup = parsed.isGroup,
                settings = settings,
                historyLogs = history,
                contactCustomNote = contactCustomNote,
                attachments = parsed.attachments,
                appendSignatureNow = false
            )

            // 1. Extract any generated code/doc files (.py, .html, .css, .java, .js, .kt, .json, .csv, etc.)
            val fileParse = CodeFileGenerator.parseAndStripFileBlocks(result.text, parsed.messageText)

            // 2. Parse photo/PDF directives + deterministic Hinglish/English fallback
            val rawDirectives = WebMediaFinder.parseAndStripDirectives(fileParse.cleanText)
            val directives = if (fileParse.files.isEmpty()) {
                WebMediaFinder.mergeWithFallbackDirectives(parsed.messageText, rawDirectives)
            } else {
                rawDirectives
            }
            val cleanBody = CodeFileGenerator.stripTrailingUrlsNote(
                directives.cleanText.ifBlank { fileParse.cleanText.trim() }
            ).ifBlank {
                if (fileParse.files.isNotEmpty()) {
                    "Bhai ${fileParse.files.joinToString(", ") { it.fileName }} real file ready hai!"
                } else {
                    result.text.trim()
                }
            }
            val replyBuffer = StringBuilder(cleanBody)
            val autoSendEnabled = RootxAccessibilityService.isEnabled(applicationContext)

            data class PendingMediaFile(
                val file: java.io.File,
                val mimeType: String,
                val caption: String,
                val title: String,
                val notifId: Int
            )
            val pendingMediaFiles = mutableListOf<PendingMediaFile>()

            // 3. Write real generated code/doc files (or bundle as .zip if 2+ files!)
            if (fileParse.files.isNotEmpty()) {
                val writtenItems = fileParse.files.mapNotNull { pf ->
                    CodeFileGenerator.writeFileToCache(applicationContext, pf.fileName, pf.content)
                }
                if (writtenItems.isNotEmpty()) {
                    val fileNamesList = writtenItems.joinToString(", ") { it.displayName }
                    if (!autoSendEnabled) {
                        replyBuffer.append("\n\n📁 Real file ready: ").append(fileNamesList)
                    }
                    if (writtenItems.size == 1) {
                        val single = writtenItems.first()
                        pendingMediaFiles.add(
                            PendingMediaFile(
                                file = single.file,
                                mimeType = single.mimeType,
                                caption = single.displayName,
                                title = "File: ${single.displayName.take(36)}",
                                notifId = 6100 + (parsed.contactKey.hashCode() and 0x3FF)
                            )
                        )
                    } else {
                        val zipItem = CodeFileGenerator.createZipBundle(
                            context = applicationContext,
                            zipTitle = "ROOTX_${writtenItems.size}_Files",
                            files = writtenItems.map { it.file }
                        )
                        val notifyItem = zipItem ?: writtenItems.first()
                        pendingMediaFiles.add(
                            PendingMediaFile(
                                file = notifyItem.file,
                                mimeType = notifyItem.mimeType,
                                caption = "Real files: $fileNamesList",
                                title = "${writtenItems.size} Files (${notifyItem.extension.uppercase()})",
                                notifId = 6100 + (parsed.contactKey.hashCode() and 0x3FF)
                            )
                        )
                    }
                }
            }

            // 4. Real Live Internet Photo: download actual binary image (NO raw https:// link spam!)
            if (!directives.photoQuery.isNullOrBlank()) {
                val livePhotos = WebMediaFinder.searchLivePhotos(directives.photoQuery, limit = 3)
                if (livePhotos.isNotEmpty()) {
                    val topPhoto = livePhotos.first()
                    val cachedPhoto = WebMediaFinder.downloadPhotoToCache(applicationContext, topPhoto)
                    if (cachedPhoto != null) {
                        val mime = CodeFileGenerator.mimeTypeFor(cachedPhoto.extension)
                        if (!autoSendEnabled) {
                            replyBuffer.append("\n\n📸 Real photo ready: ").append(topPhoto.title.take(40))
                        }
                        pendingMediaFiles.add(
                            PendingMediaFile(
                                file = cachedPhoto,
                                mimeType = mime,
                                caption = topPhoto.title.take(80),
                                title = "Photo: ${topPhoto.title.take(32)}",
                                notifId = 4100 + (parsed.contactKey.hashCode() and 0x3FF)
                            )
                        )
                    }
                }
            }

            // 5. Real A4 PDF generation OR real live internet PDF download (NO raw URL spam!)
            if (!directives.makePdfTitle.isNullOrBlank()) {
                val pdfFile = WebMediaFinder.generatePdfFile(
                    context = applicationContext,
                    title = directives.makePdfTitle,
                    contentText = cleanBody
                )
                if (pdfFile != null) {
                    if (!autoSendEnabled) {
                        replyBuffer.append("\n\n📄 Real A4 PDF ready: ").append(directives.makePdfTitle)
                    }
                    pendingMediaFiles.add(
                        PendingMediaFile(
                            file = pdfFile,
                            mimeType = "application/pdf",
                            caption = directives.makePdfTitle,
                            title = "PDF: ${directives.makePdfTitle.take(36)}",
                            notifId = 5100 + (parsed.contactKey.hashCode() and 0x3FF)
                        )
                    )
                }
            } else if (!directives.pdfQuery.isNullOrBlank()) {
                val livePdfs = WebMediaFinder.searchLivePdfs(directives.pdfQuery, limit = 2)
                if (livePdfs.isNotEmpty()) {
                    val topPdf = livePdfs.first()
                    val cachedPdf = WebMediaFinder.downloadPdfToCache(applicationContext, topPdf)
                    if (cachedPdf != null) {
                        if (!autoSendEnabled) {
                            replyBuffer.append("\n\n📄 Real PDF ready: ").append(topPdf.title.take(42))
                        }
                        pendingMediaFiles.add(
                            PendingMediaFile(
                                file = cachedPdf,
                                mimeType = "application/pdf",
                                caption = topPdf.title.take(80),
                                title = "PDF: ${topPdf.title.take(32)}",
                                notifId = 5200 + (parsed.contactKey.hashCode() and 0x3FF)
                            )
                        )
                    }
                }
            }
            val finalReplyText = GeminiReplyEngine.applySignatureSafe(replyBuffer.toString(), settings)

            val handle = ServiceRuntimeState.replyHandles[parsed.contactKey] ?: parsed.replyHandle

            // Store BEFORE sending to catch instant WhatsApp echo notifications
            ServiceRuntimeState.lastSentReplyByContact[parsed.contactKey] = finalReplyText

            val sendError = sendDirectReply(applicationContext, handle, finalReplyText)
            if (sendError == null) {
                lastReplyTimeByContact[parsed.contactKey] = System.currentTimeMillis()
                chatRepository.completeReply(
                    logId = logId,
                    contactKey = parsed.contactKey,
                    replyText = finalReplyText,
                    status = ReplyStatus.SENT,
                    errorMessage = null,
                    modelUsed = result.modelUsed,
                    latencyMs = result.latencyMs
                )
                ServiceRuntimeState.setLastEvent("Sent to ${parsed.senderName} in ${result.latencyMs}ms")
            } else {
                ServiceRuntimeState.lastSentReplyByContact.remove(parsed.contactKey)
                chatRepository.completeReply(
                    logId = logId,
                    contactKey = parsed.contactKey,
                    replyText = finalReplyText,
                    status = ReplyStatus.FAILED,
                    errorMessage = sendError,
                    modelUsed = result.modelUsed,
                    latencyMs = result.latencyMs
                )
                ServiceRuntimeState.setLastEvent("Send failed for ${parsed.senderName}")
            }

            // 6. Deliver real photo/PDF/code file(s) AUTOMATICALLY via Accessibility (no heads-up popup!)
            if (pendingMediaFiles.isNotEmpty()) {
                val targetName = parsed.groupTitle ?: parsed.senderName
                val directJid = if (!parsed.isGroup) {
                    DeviceActionsEngine.findWhatsAppJidByName(applicationContext, parsed.senderName)
                } else null

                if (autoSendEnabled) {
                    // Brief pause so text reply lands first, then real photo/PDF/file follows cleanly
                    delay(650L)
                    for (item in pendingMediaFiles) {
                        val deferred = RootxAccessibilityService.armWhatsAppMediaSend(
                            targetContactName = targetName,
                            directJidUsed = !directJid.isNullOrBlank(),
                            timeoutMs = 18_000L
                        )
                        val launched = withContext(Dispatchers.Main) {
                            WebMediaFinder.launchDirectWhatsAppMediaIntent(
                                context = applicationContext,
                                file = item.file,
                                mimeType = item.mimeType,
                                caption = item.caption,
                                targetPackage = parsed.appType.packageName,
                                jid = directJid
                            )
                        }
                        if (!launched) {
                            RootxAccessibilityService.clearWhatsAppMediaFlag()
                            postReadyMediaNotification(
                                title = item.title,
                                body = "Auto-send failed — tap to send to ${parsed.senderName}",
                                file = item.file,
                                mimeType = item.mimeType,
                                caption = item.caption,
                                notifId = item.notifId
                            )
                            continue
                        }
                        val sent = RootxAccessibilityService.awaitWhatsAppMediaSend(deferred, 18_000L)
                        if (sent) {
                            ServiceRuntimeState.setLastEvent("Auto-sent ${item.title} → ${parsed.senderName}")
                        } else {
                            // Keep fallback SILENT so it never pops up over WhatsApp
                            ServiceRuntimeState.setLastEvent("Opened ${item.title} in WA (tap Send if needed)")
                            postReadyMediaNotification(
                                title = item.title,
                                body = "Tap to finish sending to ${parsed.senderName}",
                                file = item.file,
                                mimeType = item.mimeType,
                                caption = item.caption,
                                notifId = item.notifId
                            )
                        }
                        delay(450L)
                    }
                } else {
                    // Accessibility OFF: post silent low-priority fallback notification (no heads-up banner!)
                    for (item in pendingMediaFiles) {
                        postReadyMediaNotification(
                            title = item.title,
                            body = "Auto-send ke liye Settings mein 'Accessibility on karo' enable karein",
                            file = item.file,
                            mimeType = item.mimeType,
                            caption = item.caption,
                            notifId = item.notifId
                        )
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini reply timed out for ${parsed.contactKey}", e)
            chatRepository.completeReply(
                logId = logId,
                contactKey = parsed.contactKey,
                replyText = "",
                status = ReplyStatus.FAILED,
                errorMessage = "Timed out. Check internet or switch to Turbo model.",
                modelUsed = null,
                latencyMs = null
            )
            ServiceRuntimeState.setLastEvent("Timeout for ${parsed.senderName}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Auto-reply failed for ${parsed.contactKey}", e)
            chatRepository.completeReply(
                logId = logId,
                contactKey = parsed.contactKey,
                replyText = "",
                status = ReplyStatus.FAILED,
                errorMessage = e.localizedMessage ?: "Failed to generate AI reply.",
                modelUsed = null,
                latencyMs = null
            )
            ServiceRuntimeState.setLastEvent("Error for ${parsed.senderName}")
        } finally {
            ServiceRuntimeState.markProcessingFinished(displayLabel)
        }
    }

    /**
     * Strictly parses the ACTUAL LATEST message in the notification.
     * Never walks backward to an older unread message when the newest message is from self!
     */
    private fun parseWhatsAppNotification(
        sbn: StatusBarNotification,
        appType: WhatsAppType
    ): ParsedNotification? {
        val notification = sbn.notification ?: return null
        val extras = notification.extras ?: return null

        val replyHandle = extractReplyHandle(notification) ?: return null

        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val rawConvTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
        val isGroupFlag = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)

        val messagingStyle = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        val ownName = messagingStyle?.user?.name?.toString()?.trim()
        val ownKey = messagingStyle?.user?.key?.trim()

        // Inspect ONLY the newest message in MessagingStyle to avoid replying to old messages
        val newestMsg = messagingStyle?.messages?.lastOrNull()
        if (newestMsg != null) {
            val person = newestMsg.person
            val senderName = person?.name?.toString()?.trim()
            val senderKey = person?.key?.trim()
            val isSelf = when {
                person == null && messagingStyle.messages.size > 1 -> true
                !ownKey.isNullOrBlank() && senderKey == ownKey -> true
                !ownName.isNullOrBlank() && senderName.equals(ownName, ignoreCase = true) -> true
                senderName.equals("You", ignoreCase = true) -> true
                else -> false
            }
            if (isSelf) {
                return null
            }
        }

        val messageText = when {
            newestMsg?.text != null -> newestMsg.text.toString().trim()
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT) != null ->
                extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString().trim()
            extras.getCharSequence(Notification.EXTRA_TEXT) != null ->
                extras.getCharSequence(Notification.EXTRA_TEXT).toString().trim()
            else -> ""
        }

        if (messageText.isBlank()) return null

        val styleSender = newestMsg?.person?.name?.toString()?.trim()
        val groupTitleFromStyle = messagingStyle?.conversationTitle?.toString()?.trim()

        val hasGroupSeparator = rawTitle.contains(": ") && (isGroupFlag || !rawConvTitle.isNullOrBlank())
        val isGroup = isGroupFlag || !groupTitleFromStyle.isNullOrBlank() || !rawConvTitle.isNullOrBlank() || hasGroupSeparator

        val resolvedGroupTitle = when {
            !isGroup -> null
            !groupTitleFromStyle.isNullOrBlank() -> groupTitleFromStyle
            !rawConvTitle.isNullOrBlank() -> rawConvTitle
            hasGroupSeparator -> rawTitle.substringBefore(": ")
                .replace(Regex("\\s*\\(\\d+\\s+messages?\\)$"), "")
                .trim()
            else -> rawTitle.ifBlank { "Group Chat" }
        }

        val resolvedSender = when {
            !styleSender.isNullOrBlank() -> styleSender
            isGroup && rawTitle.contains(": ") -> rawTitle.substringAfter(": ").trim()
            rawTitle.isNotBlank() -> rawTitle
            else -> "Contact"
        }

        if (resolvedSender.equals("You", ignoreCase = true) ||
            (!ownName.isNullOrBlank() && resolvedSender.equals(ownName, ignoreCase = true))
        ) {
            return null
        }

        val threadId = resolvedGroupTitle ?: resolvedSender
        val contactKey = "${appType.packageName}|${threadId.lowercase()}"
        val messageTimeMs = newestMsg?.timestamp?.takeIf { it > 0L } ?: sbn.postTime

        // Extract real inline media bytes when Android/WhatsApp provides them (bitmap preview or readable dataUri)
        val extractedAttachments = mutableListOf<MediaAttachment>()
        val dataUri: Uri? = newestMsg?.dataUri
        val dataMime: String? = newestMsg?.dataMimeType
        if (dataUri != null) {
            val hint = when {
                dataMime?.startsWith("image/") == true -> MediaKind.PHOTO
                dataMime?.startsWith("audio/") == true -> MediaKind.AUDIO
                dataMime?.equals("application/pdf", ignoreCase = true) == true -> MediaKind.PDF
                else -> MediaKind.PHOTO
            }
            MediaAttachmentLoader.loadFromUri(applicationContext, dataUri, hint)
                .getOrNull()
                ?.let { extractedAttachments.add(it) }
        }
        if (extractedAttachments.isEmpty()) {
            @Suppress("DEPRECATION")
            val pictureBitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_PICTURE, Bitmap::class.java)
            } else {
                extras.getParcelable(Notification.EXTRA_PICTURE)
            }
            if (pictureBitmap != null && !pictureBitmap.isRecycled) {
                extractedAttachments.add(MediaAttachmentLoader.fromBitmap(pictureBitmap))
            }
        }

        return ParsedNotification(
            contactKey = contactKey,
            senderName = resolvedSender,
            groupTitle = resolvedGroupTitle,
            isGroup = isGroup,
            messageText = messageText,
            messageTimeMs = messageTimeMs,
            packageName = sbn.packageName,
            notificationKey = sbn.key,
            appType = appType,
            replyHandle = replyHandle,
            attachments = extractedAttachments
        )
    }

    private fun extractReplyHandle(notification: Notification): ReplyHandle? {
        val candidates = mutableListOf<Pair<Int, ReplyHandle>>()

        notification.actions?.forEach { action ->
            val remoteInputs = action.remoteInputs
            val actionIntent = action.actionIntent
            if (!remoteInputs.isNullOrEmpty() && actionIntent != null) {
                val title = action.title?.toString()?.lowercase().orEmpty()
                val score = when {
                    action.semanticAction == Notification.Action.SEMANTIC_ACTION_REPLY -> 100
                    "reply" in title || "उत्तर" in title || "जवाब" in title -> 80
                    else -> 50
                }
                candidates.add(score to ReplyHandle(actionIntent, remoteInputs))
            }
        }

        runCatching {
            val wearableExtender = NotificationCompat.WearableExtender(notification)
            wearableExtender.actions.forEach { compatAction ->
                val compatInputs = compatAction.remoteInputs
                val actionIntent = compatAction.actionIntent
                if (!compatInputs.isNullOrEmpty() && actionIntent != null) {
                    val frameworkInputs = compatInputs.map { ci ->
                        RemoteInput.Builder(ci.resultKey)
                            .setLabel(ci.label)
                            .setChoices(ci.choices)
                            .setAllowFreeFormInput(ci.allowFreeFormInput)
                            .build()
                    }.toTypedArray()
                    val title = compatAction.title?.toString()?.lowercase().orEmpty()
                    val score = if ("reply" in title) 45 else 20
                    candidates.add(score to ReplyHandle(actionIntent, frameworkInputs))
                }
            }
        }

        return candidates.maxByOrNull { it.first }?.second
    }

    private fun isSystemOrNoiseMessage(text: String): Boolean {
        val normalized = text.trim().lowercase()
        if (normalized.isEmpty()) return true
        val exactNoise = setOf(
            "checking for new messages",
            "new message",
            "this message was deleted",
            "you deleted this message",
            "waiting for this message. this may take a while.",
            "incoming voice call",
            "incoming video call",
            "ongoing voice call",
            "ongoing video call",
            "missed voice call",
            "missed video call",
            "end-to-end encrypted",
            "recording audio...",
            "photo",
            "video",
            "voice message",
            "document",
            "sticker",
            "gif",
            "audio",
            "📷 photo",
            "🎥 video",
            "🎤 voice message",
            "📄 document",
            "📍 location",
            "👤 contact"
        )
        if (normalized in exactNoise) return true
        // Skip bare uncaptioned voice message durations like "🎤 voice message (0:14)"
        if (Regex("^(?:🎤\\s*)?voice message\\s*\\(\\d+:\\d+\\)$").matches(normalized)) return true
        if (Regex("^(?:🎵\\s*)?audio\\s*\\(\\d+:\\d+\\)$").matches(normalized)) return true
        if (Regex("^\\d+\\s+new\\s+messages?$").matches(normalized)) return true
        if (Regex("^\\d+\\s+messages?\\s+from\\s+\\d+\\s+chats?$").matches(normalized)) return true
        return false
    }

    private fun isDuplicateRepost(contactKey: String, messageText: String, messageTimeMs: Long): Boolean {
        val now = System.currentTimeMillis()
        if (recentFingerprints.size > MAX_DEDUP_ENTRIES) {
            val cutoff = now - EXACT_REPOST_DEDUP_MS
            recentFingerprints.entries.removeIf { it.value < cutoff }
        }
        val fingerprint = "$contactKey|$messageTimeMs|${messageText.trim().lowercase()}"
        val previous = recentFingerprints.put(fingerprint, now)
        return previous != null && (now - previous) < EXACT_REPOST_DEDUP_MS
    }

    private fun postReadyMediaNotification(
        title: String,
        body: String,
        file: java.io.File,
        mimeType: String,
        caption: String,
        notifId: Int
    ) {
        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channelId = "rootx_media_silent"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val ch = NotificationChannel(
                    channelId,
                    "Media Send Status (Silent)",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Silent fallback when Accessibility auto-send is disabled"
                    setSound(null, null)
                    enableVibration(false)
                }
                nm.createNotificationChannel(ch)
            }
            val pi = WebMediaFinder.buildSharePendingIntent(
                context = applicationContext,
                file = file,
                mimeType = mimeType,
                caption = caption,
                title = title,
                requestCode = notifId
            )
            val notif = NotificationCompat.Builder(this, channelId)
                .setSmallIcon(com.example.R.drawable.ic_qs_rootx)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(pi)
                .addAction(0, "Send to WhatsApp", pi)
                .build()
            nm.notify(notifId, notif)
        }.onFailure {
            Log.w(TAG, "postReadyMediaNotification failed", it)
        }
    }

    companion object {
        fun sendDirectReply(
            context: Context,
            handle: ReplyHandle,
            replyText: String
        ): String? {
            return try {
                val replyIntent = Intent().apply {
                    addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                }
                val bundle = Bundle()
                for (input in handle.remoteInputs) {
                    bundle.putCharSequence(input.resultKey, replyText)
                }
                RemoteInput.addResultsToIntent(handle.remoteInputs, replyIntent, bundle)
                RemoteInput.setResultsSource(replyIntent, RemoteInput.SOURCE_FREE_FORM_INPUT)
                handle.actionIntent.send(context.applicationContext, 0, replyIntent)
                null
            } catch (e: PendingIntent.CanceledException) {
                Log.e(TAG, "Reply PendingIntent was canceled", e)
                "WhatsApp notification closed before reply could be sent."
            } catch (e: SecurityException) {
                Log.e(TAG, "SecurityException sending direct reply", e)
                "Android blocked sending reply for this notification."
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error sending direct reply", e)
                e.localizedMessage ?: "Could not deliver direct reply."
            }
        }

        fun trySendCachedReply(
            context: Context,
            contactKey: String,
            replyText: String
        ): String? {
            val handle = ServiceRuntimeState.replyHandles[contactKey]
                ?: return "No active WhatsApp notification reply session found for this chat."
            ServiceRuntimeState.lastSentReplyByContact[contactKey] = replyText.trim()
            val error = sendDirectReply(context, handle, replyText)
            if (error != null) {
                ServiceRuntimeState.lastSentReplyByContact.remove(contactKey)
            }
            return error
        }
    }
}
