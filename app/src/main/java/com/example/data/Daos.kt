package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatThreadDao {
    @Query("SELECT * FROM chat_threads ORDER BY lastTimestamp DESC")
    fun observeAllThreads(): Flow<List<ChatThreadEntity>>

    @Query("SELECT * FROM chat_threads WHERE contactKey = :contactKey LIMIT 1")
    fun observeThread(contactKey: String): Flow<ChatThreadEntity?>

    @Query("SELECT * FROM chat_threads WHERE contactKey = :contactKey LIMIT 1")
    suspend fun getThread(contactKey: String): ChatThreadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThread(thread: ChatThreadEntity)

    @Query("UPDATE chat_threads SET isMuted = :muted WHERE contactKey = :contactKey")
    suspend fun setMuted(contactKey: String, muted: Boolean)

    @Query("DELETE FROM chat_threads WHERE contactKey = :contactKey")
    suspend fun deleteThread(contactKey: String)

    @Query("DELETE FROM chat_threads")
    suspend fun clearAll()
}

@Dao
interface MessageLogDao {
    @Query("SELECT * FROM message_logs WHERE contactKey = :contactKey ORDER BY timestamp ASC")
    fun observeMessagesForContact(contactKey: String): Flow<List<MessageLogEntity>>

    @Query("SELECT * FROM message_logs WHERE contactKey = :contactKey AND status = 'SENT' ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentSentForContact(contactKey: String, limit: Int): List<MessageLogEntity>

    @Query("SELECT * FROM message_logs ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecentLogs(limit: Int): Flow<List<MessageLogEntity>>

    @Query("SELECT * FROM message_logs WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): MessageLogEntity?

    @Query("SELECT COUNT(*) FROM message_logs WHERE status = 'SENT' AND timestamp >= :sinceMs")
    fun observeSentCountSince(sinceMs: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM message_logs WHERE status = 'SENT'")
    fun observeTotalSentCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM message_logs WHERE status = 'FAILED'")
    fun observeTotalFailedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM message_logs WHERE status = 'SKIPPED'")
    fun observeTotalSkippedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM message_logs")
    fun observeTotalIncomingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM message_logs WHERE status = 'SENT' AND appType = :appType")
    fun observeSentCountByApp(appType: String): Flow<Int>

    @Query("SELECT COALESCE(AVG(latencyMs), 0) FROM message_logs WHERE status = 'SENT' AND latencyMs IS NOT NULL")
    fun observeAverageLatencyMs(): Flow<Int>

    @Query("SELECT COALESCE(MIN(latencyMs), 0) FROM message_logs WHERE status = 'SENT' AND latencyMs IS NOT NULL AND latencyMs > 0")
    fun observeFastestLatencyMs(): Flow<Int>

    @Query("SELECT timestamp FROM message_logs WHERE status = 'SENT' AND timestamp >= :sinceMs")
    fun observeSentTimestampsSince(sinceMs: Long): Flow<List<Long>>

    @Query("SELECT * FROM message_logs ORDER BY timestamp DESC LIMIT 1000")
    suspend fun getAllLogsForExport(): List<MessageLogEntity>

    @Query("SELECT * FROM message_logs WHERE contactKey = :contactKey ORDER BY timestamp ASC")
    suspend fun getLogsForContactSnapshot(contactKey: String): List<MessageLogEntity>

    @Query("SELECT * FROM message_logs WHERE status = 'FAILED' ORDER BY timestamp DESC LIMIT 10")
    suspend fun getFailedLogsSnapshot(): List<MessageLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: MessageLogEntity): Long

    @Query(
        """
        UPDATE message_logs
        SET replyText = :replyText, status = :status, errorMessage = :errorMessage,
            modelUsed = :modelUsed, latencyMs = :latencyMs
        WHERE id = :id
        """
    )
    suspend fun updateLogResult(
        id: Long,
        replyText: String,
        status: String,
        errorMessage: String?,
        modelUsed: String?,
        latencyMs: Long?
    )

    @Query("DELETE FROM message_logs WHERE contactKey = :contactKey")
    suspend fun deleteMessagesForContact(contactKey: String)

    @Query("DELETE FROM message_logs")
    suspend fun clearAll()
}
