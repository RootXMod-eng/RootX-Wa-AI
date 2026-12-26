package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DashboardStats(
    val totalIncoming: Int = 0,
    val totalSent: Int = 0,
    val totalFailed: Int = 0,
    val totalSkipped: Int = 0,
    val sentToday: Int = 0,
    val waSent: Int = 0,
    val waBusinessSent: Int = 0,
    val avgLatencyMs: Int = 0,
    val fastestLatencyMs: Int = 0,
    val last7DaysSent: List<Int> = List(7) { 0 }
) {
    val successRatePercent: Int
        get() {
            val attempts = totalSent + totalFailed
            return if (attempts <= 0) 100 else ((totalSent * 100f) / attempts).toInt().coerceIn(0, 100)
        }
}

class ChatRepository(
    private val threadDao: ChatThreadDao,
    private val messageLogDao: MessageLogDao
) {
    val allThreads: Flow<List<ChatThreadEntity>> = threadDao.observeAllThreads()

    fun observeRecentLogs(limit: Int = 6): Flow<List<MessageLogEntity>> =
        messageLogDao.observeRecentLogs(limit)

    fun observeThread(contactKey: String): Flow<ChatThreadEntity?> =
        threadDao.observeThread(contactKey)

    fun observeMessages(contactKey: String): Flow<List<MessageLogEntity>> =
        messageLogDao.observeMessagesForContact(contactKey)

    fun observeStats(startOfTodayMs: Long): Flow<DashboardStats> {
        val sevenDaysAgoMs = startOfTodayMs - (6L * 86_400_000L)
        val coreCounts = combine(
            messageLogDao.observeTotalIncomingCount(),
            messageLogDao.observeTotalSentCount(),
            messageLogDao.observeTotalFailedCount(),
            messageLogDao.observeTotalSkippedCount(),
            messageLogDao.observeSentCountSince(startOfTodayMs)
        ) { incoming, sent, failed, skipped, today ->
            listOf(incoming, sent, failed, skipped, today)
        }
        val extraStats = combine(
            messageLogDao.observeSentCountByApp(WhatsAppType.WHATSAPP.name),
            messageLogDao.observeSentCountByApp(WhatsAppType.WHATSAPP_BUSINESS.name),
            messageLogDao.observeAverageLatencyMs(),
            messageLogDao.observeFastestLatencyMs(),
            messageLogDao.observeSentTimestampsSince(sevenDaysAgoMs)
        ) { wa, biz, avgMs, fastMs, timestamps ->
            val buckets = IntArray(7)
            timestamps.forEach { ts ->
                val dayOffset = ((ts - sevenDaysAgoMs) / 86_400_000L).toInt()
                if (dayOffset in 0..6) {
                    buckets[dayOffset]++
                }
            }
            Triple(Triple(wa, biz, avgMs), fastMs, buckets.toList())
        }
        return combine(coreCounts, extraStats) { core, extra ->
            DashboardStats(
                totalIncoming = core[0],
                totalSent = core[1],
                totalFailed = core[2],
                totalSkipped = core[3],
                sentToday = core[4],
                waSent = extra.first.first,
                waBusinessSent = extra.first.second,
                avgLatencyMs = extra.first.third,
                fastestLatencyMs = extra.second,
                last7DaysSent = extra.third
            )
        }
    }

    suspend fun getThread(contactKey: String): ChatThreadEntity? =
        threadDao.getThread(contactKey)

    suspend fun getRecentConversationHistory(contactKey: String, limit: Int = 8): List<MessageLogEntity> =
        messageLogDao.getRecentSentForContact(contactKey, limit).asReversed()

    suspend fun getMessageById(id: Long): MessageLogEntity? =
        messageLogDao.getById(id)

    suspend fun getAllLogsForExport(): List<MessageLogEntity> =
        messageLogDao.getAllLogsForExport()

    suspend fun getLogsForContactSnapshot(contactKey: String): List<MessageLogEntity> =
        messageLogDao.getLogsForContactSnapshot(contactKey)

    suspend fun getFailedLogsSnapshot(): List<MessageLogEntity> =
        messageLogDao.getFailedLogsSnapshot()

    fun buildExportText(title: String, logs: List<MessageLogEntity>): String = buildString {
        val dateFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
        appendLine("ROOTX WA AI — $title")
        appendLine("Exported: ${dateFmt.format(Date())}")
        appendLine("Total records: ${logs.size}")
        appendLine("----------------------------------------")
        if (logs.isEmpty()) {
            appendLine("No logged messages yet.")
        } else {
            logs.forEach { log ->
                val appLabel = WhatsAppType.fromStorage(log.appType).shortLabel
                appendLine("[${dateFmt.format(Date(log.timestamp))}] [$appLabel] ${log.senderName}")
                appendLine("IN: ${log.incomingText}")
                if (log.replyText.isNotBlank()) {
                    appendLine("AI: ${log.replyText}")
                }
                val meta = buildList {
                    add(log.status)
                    log.modelUsed?.takeIf { it.isNotBlank() }?.let { add(it) }
                    log.latencyMs?.let { add("${it}ms") }
                }.joinToString(" · ")
                appendLine("Status: $meta")
                if (!log.errorMessage.isNullOrBlank()) {
                    appendLine("Note: ${log.errorMessage}")
                }
                appendLine()
            }
        }
    }

    suspend fun recordIncoming(
        contactKey: String,
        senderName: String,
        groupTitle: String?,
        packageName: String,
        appType: WhatsAppType,
        isGroup: Boolean,
        incomingText: String,
        notificationKey: String?,
        initialStatus: ReplyStatus = ReplyStatus.THINKING,
        errorMessage: String? = null
    ): Long {
        val now = System.currentTimeMillis()
        val existing = threadDao.getThread(contactKey)
        val count = (existing?.messageCount ?: 0) + 1
        threadDao.upsertThread(
            ChatThreadEntity(
                contactKey = contactKey,
                senderName = senderName,
                groupTitle = groupTitle ?: existing?.groupTitle,
                packageName = packageName,
                appType = appType.name,
                isGroup = isGroup,
                lastIncomingMessage = incomingText,
                lastReplyMessage = existing?.lastReplyMessage.orEmpty(),
                lastStatus = initialStatus.name,
                lastTimestamp = now,
                messageCount = count,
                isMuted = existing?.isMuted ?: false
            )
        )
        return messageLogDao.insertLog(
            MessageLogEntity(
                contactKey = contactKey,
                senderName = senderName,
                packageName = packageName,
                appType = appType.name,
                isGroup = isGroup,
                incomingText = incomingText,
                status = initialStatus.name,
                errorMessage = errorMessage,
                notificationKey = notificationKey,
                timestamp = now
            )
        )
    }

    suspend fun completeReply(
        logId: Long,
        contactKey: String,
        replyText: String,
        status: ReplyStatus,
        errorMessage: String?,
        modelUsed: String?,
        latencyMs: Long?
    ) {
        messageLogDao.updateLogResult(
            id = logId,
            replyText = replyText,
            status = status.name,
            errorMessage = errorMessage,
            modelUsed = modelUsed,
            latencyMs = latencyMs
        )
        val existing = threadDao.getThread(contactKey)
        if (existing != null) {
            threadDao.upsertThread(
                existing.copy(
                    lastReplyMessage = if (replyText.isNotBlank()) replyText else existing.lastReplyMessage,
                    lastStatus = status.name
                )
            )
        }
    }

    suspend fun setContactMuted(contactKey: String, muted: Boolean) {
        threadDao.setMuted(contactKey, muted)
    }

    suspend fun deleteThread(contactKey: String) {
        messageLogDao.deleteMessagesForContact(contactKey)
        threadDao.deleteThread(contactKey)
    }

    suspend fun clearAllHistory() {
        messageLogDao.clearAll()
        threadDao.clearAll()
    }
}
