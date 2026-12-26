package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.net.Uri
import com.example.ai.ApiKeyVault
import com.example.ai.CodeFileGenerator
import com.example.ai.ConversationTurn
import com.example.ai.DeviceActionsEngine
import com.example.ai.DeviceMemoryStore
import com.example.ai.DirectGeminiClient
import com.example.ai.GeminiReplyEngine
import com.example.ai.GeneratedFileItem
import com.example.ai.LiveWebPdf
import com.example.ai.LiveWebPhoto
import com.example.ai.MediaAttachment
import com.example.ai.MediaAttachmentLoader
import com.example.ai.MediaKind
import com.example.ai.MemoryEntry
import com.example.ai.ParsedToolCall
import com.example.ai.PromptContextBuilder
import com.example.ai.ToolCallChipData
import com.example.ai.ToolOutcome
import com.example.ai.ToolRunStatus
import com.example.ai.WebMediaFinder
import com.example.data.AiPersona
import com.example.data.AppDatabase
import com.example.data.AutoReplySettings
import com.example.data.AutoRule
import com.example.data.AutoRuleCodec
import com.example.data.ChatRepository
import com.example.data.ChatThreadEntity
import com.example.data.ContactNotesCodec
import com.example.data.DashboardStats
import com.example.data.DEFAULT_GITHUB_RAW_MANIFEST_URL
import com.example.data.MessageLogEntity
import com.example.data.RemoteUpdateManager
import com.example.data.RemoteUpdateManifest
import com.example.data.RemoteUpdateUiState
import com.example.data.ReplyLength
import com.example.data.ReplyScope
import com.example.data.ReplyStatus
import com.example.data.SettingsRepository
import com.example.data.WhatsAppType
import com.example.service.DeviceDiagnostics
import com.example.service.KeepAliveForegroundService
import com.example.service.ServiceRuntimeState
import com.example.service.SystemStatusHelper
import com.example.service.WhatsAppNotificationListenerService
import com.example.voice.RootxSpeechListener
import com.example.voice.RootxVoiceEngine
import com.example.voice.VoiceLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

private const val TAG = "MainViewModel"

enum class HistoryFilter(val label: String) {
    ALL("All"),
    WHATSAPP("WhatsApp"),
    WHATSAPP_BUSINESS("WA Business"),
    FAILED("Failed"),
    MUTED("Muted")
}

data class AiLabMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val modelUsed: String? = null,
    val latencyMs: Long? = null,
    val isError: Boolean = false,
    val attachmentBadge: String? = null,
    val livePhotos: List<LiveWebPhoto> = emptyList(),
    val livePdfs: List<LiveWebPdf> = emptyList(),
    val generatedFiles: List<GeneratedFileItem> = emptyList(),
    val toolCalls: List<ToolCallChipData> = emptyList(),
    val pdfExportTitle: String? = null
)

sealed interface AiLabState {
    data object Idle : AiLabState
    data object Loading : AiLabState
    data class Streaming(val partialText: String) : AiLabState
    data class Error(val message: String) : AiLabState
}

data class AiLabUiState(
    val simulatedApp: WhatsAppType = WhatsAppType.WHATSAPP,
    val simulatedSender: String = "Customer",
    val messages: List<AiLabMessage> = emptyList(),
    val generationState: AiLabState = AiLabState.Idle,
    val pendingAttachment: MediaAttachment? = null
)

data class ApiKeyUiState(
    val hasSavedKey: Boolean = false,
    val maskedPreview: String = "",
    val isVerifying: Boolean = false,
    val statusMessage: String? = null,
    val isStatusError: Boolean = false
)

data class VoiceAssistantUiState(
    val isSessionActive: Boolean = false,
    val isOverlayExpanded: Boolean = false,
    val isListening: Boolean = false,
    val isMuted: Boolean = false,
    val language: VoiceLanguage = VoiceLanguage.AUTO,
    val partialTranscript: String = "",
    val lastSpokenQuery: String = "",
    val errorMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val chatRepository = ChatRepository(database.chatThreadDao(), database.messageLogDao())
    private val settingsRepository = SettingsRepository(application)
    private val geminiEngine = GeminiReplyEngine()
    private val directGeminiClient = DirectGeminiClient()
    private val voiceEngine = RootxVoiceEngine(application)
    private val speechListener = RootxSpeechListener(
        context = application,
        onFinalResult = { transcript -> handleVoiceFinalTranscript(transcript) },
        onFatalError = { message -> handleVoiceFatalError(message) }
    )
    private var resumeListenJob: Job? = null

    private val _voiceUi = MutableStateFlow(VoiceAssistantUiState())
    val voiceAssistantState: StateFlow<VoiceAssistantUiState> = combine(
        _voiceUi,
        speechListener.isListening,
        speechListener.partialText
    ) { ui, listening, partial ->
        ui.copy(
            isListening = listening,
            partialTranscript = partial
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VoiceAssistantUiState())

    val isSpeaking: StateFlow<Boolean> = voiceEngine.isSpeaking
    val audioLevel: StateFlow<Float> = combine(
        voiceEngine.audioLevel,
        speechListener.micAudioLevel
    ) { ttsLevel, micLevel ->
        maxOf(ttsLevel, micLevel)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f)

    private val _diagnostics = MutableStateFlow(
        SystemStatusHelper.collectDiagnostics(application, ServiceRuntimeState.isListenerConnected.value)
    )
    val diagnostics: StateFlow<DeviceDiagnostics> = _diagnostics.asStateFlow()

    val settings: StateFlow<AutoReplySettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AutoReplySettings())

    val contactNotes: StateFlow<Map<String, String>> = settings
        .map { ContactNotesCodec.decode(it.contactNotesJson) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _isBatchRetrying = MutableStateFlow(false)
    val isBatchRetrying: StateFlow<Boolean> = _isBatchRetrying.asStateFlow()

    private val _vaultFiles = MutableStateFlow<List<GeneratedFileItem>>(emptyList())
    val vaultFiles: StateFlow<List<GeneratedFileItem>> = _vaultFiles.asStateFlow()

    private val _memories = MutableStateFlow<List<MemoryEntry>>(emptyList())
    val memories: StateFlow<List<MemoryEntry>> = _memories.asStateFlow()

    private val _contactsPermissionRequestTick = MutableStateFlow(0)
    val contactsPermissionRequestTick: StateFlow<Int> = _contactsPermissionRequestTick.asStateFlow()

    private val _remoteUpdateState = MutableStateFlow(RemoteUpdateUiState())
    val remoteUpdateState: StateFlow<RemoteUpdateUiState> = _remoteUpdateState.asStateFlow()
    private var didAutoCheckRemote = false

    val processingSender: StateFlow<String?> = ServiceRuntimeState.processingSender
    val queueDepth: StateFlow<Int> = ServiceRuntimeState.queueDepth
    val lastEventSummary: StateFlow<String?> = ServiceRuntimeState.lastEventSummary
    val lastEventTimeMs: StateFlow<Long?> = ServiceRuntimeState.lastEventTimeMs

    val dashboardStats: StateFlow<DashboardStats> = chatRepository
        .observeStats(startOfTodayMillis())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardStats())

    val recentLogs: StateFlow<List<MessageLogEntity>> = chatRepository
        .observeRecentLogs(5)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _historyFilter = MutableStateFlow(HistoryFilter.ALL)
    val historyFilter: StateFlow<HistoryFilter> = _historyFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val filteredThreads: StateFlow<List<ChatThreadEntity>> = combine(
        chatRepository.allThreads,
        _historyFilter,
        _searchQuery
    ) { threads, filter, query ->
        val trimmed = query.trim().lowercase()
        threads.filter { thread ->
            val matchesFilter = when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.WHATSAPP -> thread.appType == WhatsAppType.WHATSAPP.name
                HistoryFilter.WHATSAPP_BUSINESS -> thread.appType == WhatsAppType.WHATSAPP_BUSINESS.name
                HistoryFilter.FAILED -> thread.lastStatus == ReplyStatus.FAILED.name
                HistoryFilter.MUTED -> thread.isMuted
            }
            val matchesQuery = trimmed.isEmpty() ||
                thread.senderName.lowercase().contains(trimmed) ||
                thread.groupTitle.orEmpty().lowercase().contains(trimmed) ||
                thread.lastIncomingMessage.lowercase().contains(trimmed) ||
                thread.lastReplyMessage.lowercase().contains(trimmed)
            matchesFilter && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedContactKey = MutableStateFlow<String?>(null)
    val selectedContactKey: StateFlow<String?> = _selectedContactKey.asStateFlow()

    private val _selectedThread = MutableStateFlow<ChatThreadEntity?>(null)
    val selectedThread: StateFlow<ChatThreadEntity?> = _selectedThread.asStateFlow()

    private val _selectedMessages = MutableStateFlow<List<MessageLogEntity>>(emptyList())
    val selectedMessages: StateFlow<List<MessageLogEntity>> = _selectedMessages.asStateFlow()

    private val _retryingMessageId = MutableStateFlow<Long?>(null)
    val retryingMessageId: StateFlow<Long?> = _retryingMessageId.asStateFlow()

    private val _aiLabState = MutableStateFlow(AiLabUiState())
    val aiLabState: StateFlow<AiLabUiState> = _aiLabState.asStateFlow()

    private val _apiKeyState = MutableStateFlow(loadInitialApiKeyState())
    val apiKeyState: StateFlow<ApiKeyUiState> = _apiKeyState.asStateFlow()

    private var messageIdCounter = 1L

    private fun loadInitialApiKeyState(): ApiKeyUiState {
        val saved = ApiKeyVault.getApiKey(getApplication())
        return ApiKeyUiState(
            hasSavedKey = !saved.isNullOrBlank(),
            maskedPreview = ApiKeyVault.maskedPreview(saved)
        )
    }

    private var threadJob: kotlinx.coroutines.Job? = null
    private var messagesJob: kotlinx.coroutines.Job? = null

    init {
        viewModelScope.launch {
            combine(
                ServiceRuntimeState.isListenerConnected,
                ServiceRuntimeState.isKeepAliveRunning
            ) { connected, keepAliveRunning ->
                SystemStatusHelper.collectDiagnostics(getApplication(), connected, keepAliveRunning)
            }.collect { _diagnostics.value = it }
        }
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { current ->
                syncKeepAliveShield(current)
                if (!didAutoCheckRemote && current.remoteAutoCheck && current.remoteUpdateUrl.isNotBlank()) {
                    didAutoCheckRemote = true
                    checkRemoteUpdate(rawUrlOverride = current.remoteUpdateUrl, silent = true)
                }
            }
        }
        refreshVaultFiles()
        refreshMemories()
    }

    fun setRemoteUpdateUrl(url: String) = viewModelScope.launch {
        settingsRepository.setRemoteUpdateUrl(url)
    }

    fun setRemoteAutoCheck(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setRemoteAutoCheck(enabled)
    }

    fun dismissRemoteAnnouncement() = viewModelScope.launch {
        settingsRepository.dismissRemoteAnnouncement()
    }

    fun checkRemoteUpdateIfDue(minIntervalMs: Long = 10 * 60 * 1000L) {
        val current = settings.value
        if (!current.remoteAutoCheck || _remoteUpdateState.value.isChecking) return
        val elapsed = System.currentTimeMillis() - current.remoteLastCheckedMs
        if (elapsed >= minIntervalMs) {
            checkRemoteUpdate(rawUrlOverride = current.remoteUpdateUrl, silent = true)
        }
    }

    fun checkRemoteUpdate(rawUrlOverride: String? = null, silent: Boolean = false) {
        val targetUrl = (rawUrlOverride ?: settings.value.remoteUpdateUrl)
            .trim()
            .ifBlank { DEFAULT_GITHUB_RAW_MANIFEST_URL }
        val repoSlug = RemoteUpdateManager.extractRepoSlug(targetUrl)
        if (_remoteUpdateState.value.isChecking) return
        _remoteUpdateState.update {
            it.copy(
                isChecking = true,
                repoSlug = repoSlug,
                statusMessage = if (silent) it.statusMessage else "Checking for updates...",
                isError = false
            )
        }
        viewModelScope.launch {
            val result = RemoteUpdateManager.checkGitHubUpdates(targetUrl)
            settingsRepository.setRemoteLastCheckedMs(System.currentTimeMillis())
            result.onSuccess { (manifest, latency) ->
                val installedCfg = settings.value.remoteConfigVersion
                val hasOta = manifest.hasNewerOtaConfig(installedCfg)
                val hasApp = manifest.hasNewerAppRelease()
                val msg = when {
                    hasOta && hasApp -> "Update v${manifest.latestAppVersionName} and live improvements are ready."
                    hasOta -> "New live update ready (${manifest.configVersionName})."
                    hasApp -> "New version v${manifest.latestAppVersionName} is available."
                    else -> "You're on the latest version."
                }
                _remoteUpdateState.value = RemoteUpdateUiState(
                    isChecking = false,
                    availableManifest = manifest,
                    hasOtaUpdate = hasOta,
                    hasAppReleaseUpdate = hasApp,
                    statusMessage = msg,
                    isError = false,
                    latencyMs = latency,
                    repoSlug = repoSlug
                )
                if (!silent) {
                    Toast.makeText(getApplication(), msg, Toast.LENGTH_SHORT).show()
                }
            }.onFailure { err ->
                if (!silent) {
                    val errMsg = err.localizedMessage ?: "Couldn't check for updates right now."
                    _remoteUpdateState.update {
                        it.copy(
                            isChecking = false,
                            statusMessage = errMsg,
                            isError = true,
                            repoSlug = repoSlug
                        )
                    }
                    Toast.makeText(getApplication(), errMsg, Toast.LENGTH_SHORT).show()
                } else {
                    _remoteUpdateState.update { it.copy(isChecking = false, repoSlug = repoSlug) }
                }
            }
        }
    }

    fun applyRemoteUpdate(manifest: RemoteUpdateManifest) {
        viewModelScope.launch {
            settingsRepository.applyRemoteManifest(manifest)
            val stillHasApp = manifest.hasNewerAppRelease()
            _remoteUpdateState.update {
                it.copy(
                    hasOtaUpdate = false,
                    hasAppReleaseUpdate = stillHasApp,
                    statusMessage = "Update applied! Everything is up to date.",
                    isError = false
                )
            }
            Toast.makeText(
                getApplication(),
                "Update applied successfully!",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun clearRemotePatch() {
        viewModelScope.launch {
            settingsRepository.clearRemotePatch()
            _remoteUpdateState.update {
                it.copy(
                    hasOtaUpdate = false,
                    statusMessage = "Restored built-in defaults.",
                    isError = false
                )
            }
            Toast.makeText(getApplication(), "Built-in defaults restored.", Toast.LENGTH_SHORT).show()
        }
    }

    fun refreshMemories() {
        viewModelScope.launch {
            _memories.value = DeviceMemoryStore.all(getApplication())
        }
    }

    fun addMemory(text: String) {
        viewModelScope.launch {
            val saved = DeviceMemoryStore.add(getApplication(), text)
            _memories.value = DeviceMemoryStore.all(getApplication())
            if (saved != null) {
                Toast.makeText(getApplication(), "Yaad saved!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch {
            DeviceMemoryStore.removeById(getApplication(), id)
            _memories.value = DeviceMemoryStore.all(getApplication())
        }
    }

    fun runQuickDeviceTool(call: ParsedToolCall, onResult: (ToolOutcome) -> Unit = {}) {
        viewModelScope.launch {
            val outcome = DeviceActionsEngine.execute(getApplication(), call)
            if (outcome.needsContactsPermission) {
                _contactsPermissionRequestTick.update { it + 1 }
            }
            if (call.name in setOf("remember", "forget", "list_memories")) {
                _memories.value = DeviceMemoryStore.all(getApplication())
            }
            refreshDiagnostics()
            Toast.makeText(getApplication(), outcome.message, Toast.LENGTH_SHORT).show()
            onResult(outcome)
        }
    }

    private fun syncKeepAliveShield(current: AutoReplySettings) {
        val app = getApplication<Application>()
        if (current.keepAliveEnabled && current.masterEnabled) {
            if (!ServiceRuntimeState.isKeepAliveRunning.value) {
                KeepAliveForegroundService.start(app)
            }
        } else {
            if (ServiceRuntimeState.isKeepAliveRunning.value) {
                KeepAliveForegroundService.stop(app)
            }
        }
    }

    fun startKeepAliveAndRebind() {
        val app = getApplication<Application>()
        KeepAliveForegroundService.start(app)
        SystemStatusHelper.requestListenerRebind(app)
        refreshDiagnostics()
    }

    fun refreshDiagnostics() {
        val app = getApplication<Application>()
        val fresh = SystemStatusHelper.collectDiagnostics(
            app,
            ServiceRuntimeState.isListenerConnected.value,
            ServiceRuntimeState.isKeepAliveRunning.value
        )
        _diagnostics.value = fresh
        if (fresh.notificationAccessEnabled && !fresh.listenerConnected) {
            SystemStatusHelper.requestListenerRebind(app)
        }
        if (settings.value.keepAliveEnabled && settings.value.masterEnabled && !fresh.keepAliveRunning) {
            KeepAliveForegroundService.start(app)
        }
    }

    fun setHistoryFilter(filter: HistoryFilter) {
        _historyFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openThread(contactKey: String) {
        _selectedContactKey.value = contactKey
        threadJob?.cancel()
        messagesJob?.cancel()
        threadJob = viewModelScope.launch {
            chatRepository.observeThread(contactKey).collect { _selectedThread.value = it }
        }
        messagesJob = viewModelScope.launch {
            chatRepository.observeMessages(contactKey).collect { _selectedMessages.value = it }
        }
    }

    fun closeThread() {
        _selectedContactKey.value = null
        threadJob?.cancel()
        messagesJob?.cancel()
        _selectedThread.value = null
        _selectedMessages.value = emptyList()
    }

    fun toggleThreadMuted(contactKey: String, currentlyMuted: Boolean) {
        viewModelScope.launch {
            chatRepository.setContactMuted(contactKey, !currentlyMuted)
        }
    }

    fun deleteThread(contactKey: String) {
        viewModelScope.launch {
            chatRepository.deleteThread(contactKey)
            if (_selectedContactKey.value == contactKey) {
                closeThread()
            }
        }
    }

    fun retryMessageWithAi(log: MessageLogEntity) {
        if (_retryingMessageId.value != null) return
        viewModelScope.launch {
            _retryingMessageId.value = log.id
            try {
                val appType = WhatsAppType.fromStorage(log.appType)
                val currentSettings = settings.value
                val history = chatRepository.getRecentConversationHistory(log.contactKey, currentSettings.contextTurns)
                    .filter { it.id != log.id }
                val contactCustomNote = contactNotes.value[log.contactKey].orEmpty()
                val result = geminiEngine.generateReply(
                    context = getApplication(),
                    incomingMessage = log.incomingText,
                    senderName = log.senderName,
                    appType = appType,
                    isGroup = log.isGroup,
                    settings = currentSettings,
                    historyLogs = history,
                    contactCustomNote = contactCustomNote,
                    appendSignatureNow = false
                )
                val cleanReply = com.example.ai.GeminiReplyEngine.applySignatureSafe(
                    WebMediaFinder.parseAndStripDirectives(result.text).cleanText.ifBlank { result.text },
                    currentSettings
                )
                val sendError = WhatsAppNotificationListenerService.trySendCachedReply(
                    context = getApplication(),
                    contactKey = log.contactKey,
                    replyText = cleanReply
                )
                if (sendError == null) {
                    chatRepository.completeReply(
                        logId = log.id,
                        contactKey = log.contactKey,
                        replyText = cleanReply,
                        status = ReplyStatus.SENT,
                        errorMessage = null,
                        modelUsed = result.modelUsed,
                        latencyMs = result.latencyMs
                    )
                } else {
                    chatRepository.completeReply(
                        logId = log.id,
                        contactKey = log.contactKey,
                        replyText = cleanReply,
                        status = ReplyStatus.FAILED,
                        errorMessage = sendError,
                        modelUsed = result.modelUsed,
                        latencyMs = result.latencyMs
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Retry timed out", e)
                chatRepository.completeReply(
                    logId = log.id,
                    contactKey = log.contactKey,
                    replyText = log.replyText,
                    status = ReplyStatus.FAILED,
                    errorMessage = "Gemini reply timed out. Please try again.",
                    modelUsed = null,
                    latencyMs = null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Retry failed", e)
                chatRepository.completeReply(
                    logId = log.id,
                    contactKey = log.contactKey,
                    replyText = log.replyText,
                    status = ReplyStatus.FAILED,
                    errorMessage = e.localizedMessage ?: "AI retry failed.",
                    modelUsed = null,
                    latencyMs = null
                )
            } finally {
                _retryingMessageId.value = null
            }
        }
    }

    // Settings updates
    fun setMasterEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setMasterEnabled(enabled) }
    fun setWhatsAppEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setWhatsAppEnabled(enabled) }
    fun setWhatsAppBusinessEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setWhatsAppBusinessEnabled(enabled) }
    fun setReplyScope(scope: ReplyScope) = viewModelScope.launch { settingsRepository.setReplyScope(scope) }
    fun setCooldownSeconds(seconds: Int) = viewModelScope.launch { settingsRepository.setCooldownSeconds(seconds) }
    fun setPersona(persona: AiPersona) = viewModelScope.launch { settingsRepository.setPersona(persona) }
    fun setCustomInstructions(text: String) = viewModelScope.launch { settingsRepository.setCustomInstructions(text) }
    fun setOwnerDisplayName(name: String) = viewModelScope.launch { settingsRepository.setOwnerDisplayName(name) }
    fun setAppendSignature(enabled: Boolean) = viewModelScope.launch { settingsRepository.setAppendSignature(enabled) }
    fun setSignatureText(text: String) = viewModelScope.launch { settingsRepository.setSignatureText(text) }
    fun setContextTurns(turns: Int) = viewModelScope.launch { settingsRepository.setContextTurns(turns) }
    fun setDarkThemeEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setDarkThemeEnabled(enabled) }
    fun setDirectModelName(modelName: String) = viewModelScope.launch { settingsRepository.setDirectModelName(modelName) }
    fun setKeepAliveEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setKeepAliveEnabled(enabled)
        if (enabled && settings.value.masterEnabled) {
            KeepAliveForegroundService.start(getApplication())
        } else if (!enabled) {
            KeepAliveForegroundService.stop(getApplication())
        }
    }
    fun setAutoStartOnBoot(enabled: Boolean) = viewModelScope.launch { settingsRepository.setAutoStartOnBoot(enabled) }
    fun setDateTimeAwarenessEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setDateTimeAwarenessEnabled(enabled) }
    fun setUse24HourFormat(enabled: Boolean) = viewModelScope.launch { settingsRepository.setUse24HourFormat(enabled) }
    fun setTimezoneId(timezoneId: String) = viewModelScope.launch { settingsRepository.setTimezoneId(timezoneId) }
    fun saveIdentity(botName: String, creatorTeam: String, developerName: String, creatorBio: String) =
        viewModelScope.launch {
            settingsRepository.saveIdentity(botName, creatorTeam, developerName, creatorBio)
        }
    fun resetIdentityDefaults() = viewModelScope.launch { settingsRepository.resetIdentityDefaults() }
    fun setTemperature(temp: Float) = viewModelScope.launch { settingsRepository.setTemperature(temp) }
    fun setReplyLength(length: ReplyLength) = viewModelScope.launch { settingsRepository.setReplyLength(length) }
    fun setScheduleEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setScheduleEnabled(enabled) }
    fun setScheduleStartHour(hour: Int) = viewModelScope.launch { settingsRepository.setScheduleStartHour(hour) }
    fun setScheduleEndHour(hour: Int) = viewModelScope.launch { settingsRepository.setScheduleEndHour(hour) }
    fun setIgnoredKeywords(keywords: String) = viewModelScope.launch { settingsRepository.setIgnoredKeywords(keywords) }
    fun setBlockedContactsCsv(csv: String) = viewModelScope.launch { settingsRepository.setBlockedContactsCsv(csv) }
    fun setVoiceReadAloudEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setVoiceReadAloudEnabled(enabled)
        if (!enabled) voiceEngine.stop()
    }
    fun setVoiceSpeechRate(rate: Float) = viewModelScope.launch { settingsRepository.setVoiceSpeechRate(rate) }
    fun setVoicePitch(pitch: Float) = viewModelScope.launch { settingsRepository.setVoicePitch(pitch) }
    fun setAgentRulesEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setAgentRulesEnabled(enabled) }

    fun speakText(text: String) {
        val current = settings.value
        voiceEngine.speak(text, current.voiceSpeechRate, current.voicePitch)
    }

    fun stopSpeaking() {
        voiceEngine.stop()
    }

    fun startVoiceAssistant(expandOverlay: Boolean = true) {
        resumeListenJob?.cancel()
        voiceEngine.stop()
        val lang = _voiceUi.value.language
        _voiceUi.update {
            it.copy(
                isSessionActive = true,
                isOverlayExpanded = expandOverlay,
                errorMessage = null
            )
        }
        speechListener.startListening(lang)
    }

    fun stopVoiceAssistant() {
        resumeListenJob?.cancel()
        resumeListenJob = null
        speechListener.stopAndRelease()
        voiceEngine.stop()
        _voiceUi.update {
            it.copy(
                isSessionActive = false,
                isOverlayExpanded = false,
                partialTranscript = "",
                errorMessage = null
            )
        }
    }

    fun setVoiceOverlayExpanded(expanded: Boolean) {
        _voiceUi.update { it.copy(isOverlayExpanded = expanded) }
    }

    fun toggleVoiceAssistantMuted() {
        val nextMuted = !_voiceUi.value.isMuted
        _voiceUi.update { it.copy(isMuted = nextMuted) }
        if (nextMuted && voiceEngine.isSpeaking.value) {
            voiceEngine.stop()
            if (_voiceUi.value.isSessionActive) {
                scheduleResumeListening(300L)
            }
        }
    }

    fun cycleVoiceLanguage() {
        val nextLang = _voiceUi.value.language.next()
        _voiceUi.update { it.copy(language = nextLang, errorMessage = null) }
        if (_voiceUi.value.isSessionActive && !voiceEngine.isSpeaking.value) {
            speechListener.setLanguage(nextLang)
        }
    }

    fun onVoiceOrbTapped() {
        when {
            voiceEngine.isSpeaking.value -> {
                // Barge-in: stop AI speech immediately and listen again right away
                resumeListenJob?.cancel()
                voiceEngine.stop()
                _voiceUi.update { it.copy(isSessionActive = true, errorMessage = null) }
                speechListener.startListening(_voiceUi.value.language)
            }
            speechListener.isListening.value -> {
                resumeListenJob?.cancel()
                speechListener.pauseListening()
                _voiceUi.update { it.copy(errorMessage = null) }
            }
            else -> {
                startVoiceAssistant(expandOverlay = _voiceUi.value.isOverlayExpanded)
            }
        }
    }

    private fun scheduleResumeListening(delayMs: Long) {
        resumeListenJob?.cancel()
        resumeListenJob = viewModelScope.launch {
            delay(delayMs)
            val ui = _voiceUi.value
            val labState = _aiLabState.value.generationState
            val isBusy = labState is AiLabState.Loading || labState is AiLabState.Streaming
            if (ui.isSessionActive && !isBusy && !voiceEngine.isSpeaking.value) {
                speechListener.startListening(ui.language)
            }
        }
    }

    private fun handleVoiceFatalError(message: String) {
        resumeListenJob?.cancel()
        _voiceUi.update { it.copy(errorMessage = message) }
    }

    private fun handleVoiceFinalTranscript(transcript: String) {
        val clean = transcript.trim()
        if (clean.isEmpty()) {
            if (_voiceUi.value.isSessionActive) scheduleResumeListening(250L)
            return
        }
        val normalized = clean.lowercase(java.util.Locale.ROOT)
        val isStopCommand = normalized in setOf(
            "stop", "stop listening", "stop voice", "voice band", "voice band karo",
            "band karo", "band kar do", "chup", "ruko", "bye rootx", "exit voice", "exit"
        )
        if (isStopCommand) {
            speechListener.pauseListening()
            val cur = settings.value
            if (!_voiceUi.value.isMuted) {
                voiceEngine.speak(
                    text = "Theek hai, voice assistant band kar diya.",
                    speechRate = cur.voiceSpeechRate,
                    pitch = cur.voicePitch,
                    onFinished = { stopVoiceAssistant() }
                )
            } else {
                stopVoiceAssistant()
            }
            return
        }

        _voiceUi.update { it.copy(lastSpokenQuery = clean, errorMessage = null) }
        sendAiLabMessage(clean, fromVoiceAssistant = true)
    }

    fun speakLiveStatus() {
        val current = settings.value
        val diag = diagnostics.value
        val msg = when {
            !diag.notificationAccessEnabled ->
                "Notification access abhi off hai. Kripya settings mein jaakar enable karein."
            current.masterEnabled ->
                "${current.botName} active hai. WhatsApp aur Business par live auto-reply chal raha hai."
            else ->
                "${current.botName} abhi paused mode mein hai."
        }
        speakText(msg)
    }

    fun addAutoRule(title: String, triggersCsv: String, replyText: String) = viewModelScope.launch {
        val existing = AutoRuleCodec.decode(settings.value.autoRulesJson)
        val nextId = (existing.maxOfOrNull { it.id } ?: 0L) + 1L
        val updated = existing + AutoRule(
            id = nextId,
            title = title.trim().ifBlank { triggersCsv.substringBefore(",").trim() },
            triggersCsv = triggersCsv.trim(),
            replyText = replyText.trim(),
            enabled = true
        )
        settingsRepository.setAutoRulesJson(AutoRuleCodec.encode(updated))
    }

    fun toggleAutoRule(ruleId: Long, enabled: Boolean) = viewModelScope.launch {
        val existing = AutoRuleCodec.decode(settings.value.autoRulesJson)
        val updated = existing.map { if (it.id == ruleId) it.copy(enabled = enabled) else it }
        settingsRepository.setAutoRulesJson(AutoRuleCodec.encode(updated))
    }

    fun deleteAutoRule(ruleId: Long) = viewModelScope.launch {
        val existing = AutoRuleCodec.decode(settings.value.autoRulesJson)
        val updated = existing.filterNot { it.id == ruleId }
        settingsRepository.setAutoRulesJson(AutoRuleCodec.encode(updated))
    }

    fun clearAllHistory() = viewModelScope.launch { chatRepository.clearAllHistory() }

    fun saveContactNote(contactKey: String, note: String) = viewModelScope.launch {
        settingsRepository.setContactNote(contactKey, note)
    }

    fun buildLivePromptPreview(appType: WhatsAppType = _aiLabState.value.simulatedApp): String {
        val current = settings.value
        val sender = _aiLabState.value.simulatedSender.ifBlank { "Customer" }
        return PromptContextBuilder.buildSystemPrompt(
            settings = current,
            appType = appType,
            senderName = sender,
            isGroup = false,
            memoryPromptBlock = DeviceMemoryStore.formatForPrompt(getApplication())
        )
    }

    fun exportAllHistory(context: Context) {
        viewModelScope.launch {
            val logs = chatRepository.getAllLogsForExport()
            val text = chatRepository.buildExportText("All Auto-Reply Logs", logs)
            sharePlainText(context, "ROOTX WA AI — History Export", text)
        }
    }

    fun exportThread(context: Context, contactKey: String, title: String) {
        viewModelScope.launch {
            val logs = chatRepository.getLogsForContactSnapshot(contactKey)
            val text = chatRepository.buildExportText("Chat with $title", logs)
            sharePlainText(context, "ROOTX WA AI — $title", text)
        }
    }

    private fun sharePlainText(context: Context, subject: String, body: String) {
        runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
            }
            val chooser = Intent.createChooser(sendIntent, "Share logs via")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }.onFailure {
            Toast.makeText(context, "Could not open share sheet.", Toast.LENGTH_SHORT).show()
        }
    }

    fun retryAllFailed() {
        if (_isBatchRetrying.value) return
        viewModelScope.launch {
            _isBatchRetrying.value = true
            try {
                val failedLogs = chatRepository.getFailedLogsSnapshot().take(5)
                if (failedLogs.isEmpty()) {
                    Toast.makeText(getApplication(), "No failed replies to retry.", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                var recovered = 0
                val currentSettings = settings.value
                failedLogs.forEach { log ->
                    if (!ServiceRuntimeState.replyHandles.containsKey(log.contactKey)) {
                        return@forEach
                    }
                    runCatching {
                        val appType = WhatsAppType.fromStorage(log.appType)
                        val history = chatRepository.getRecentConversationHistory(log.contactKey, currentSettings.contextTurns)
                            .filter { it.id != log.id }
                        val contactCustomNote = contactNotes.value[log.contactKey].orEmpty()
                        val result = geminiEngine.generateReply(
                            context = getApplication(),
                            incomingMessage = log.incomingText,
                            senderName = log.senderName,
                            appType = appType,
                            isGroup = log.isGroup,
                            settings = currentSettings,
                            historyLogs = history,
                            contactCustomNote = contactCustomNote,
                            appendSignatureNow = false
                        )
                        val cleanReply = com.example.ai.GeminiReplyEngine.applySignatureSafe(
                            WebMediaFinder.parseAndStripDirectives(result.text).cleanText.ifBlank { result.text },
                            currentSettings
                        )
                        val sendError = WhatsAppNotificationListenerService.trySendCachedReply(
                            context = getApplication(),
                            contactKey = log.contactKey,
                            replyText = cleanReply
                        )
                        if (sendError == null) {
                            recovered++
                            chatRepository.completeReply(
                                logId = log.id,
                                contactKey = log.contactKey,
                                replyText = cleanReply,
                                status = ReplyStatus.SENT,
                                errorMessage = null,
                                modelUsed = result.modelUsed,
                                latencyMs = result.latencyMs
                            )
                        }
                    }
                }
                val summary = if (recovered > 0) {
                    "Retried & sent $recovered failed reply(ies)!"
                } else {
                    "No active WhatsApp reply session left for failed logs."
                }
                Toast.makeText(getApplication(), summary, Toast.LENGTH_SHORT).show()
            } finally {
                _isBatchRetrying.value = false
            }
        }
    }

    override fun onCleared() {
        resumeListenJob?.cancel()
        speechListener.stopAndRelease()
        voiceEngine.release()
        super.onCleared()
    }

    fun saveAndTestApiKey(rawKey: String) {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            _apiKeyState.update {
                it.copy(
                    statusMessage = "Please paste your Gemini API key first.",
                    isStatusError = true
                )
            }
            return
        }
        val savedOk = ApiKeyVault.saveApiKey(getApplication(), trimmed)
        if (!savedOk) {
            _apiKeyState.update {
                it.copy(
                    statusMessage = "Could not securely store key on this device.",
                    isStatusError = true
                )
            }
            return
        }
        _apiKeyState.value = ApiKeyUiState(
            hasSavedKey = true,
            maskedPreview = ApiKeyVault.maskedPreview(trimmed),
            isVerifying = true,
            statusMessage = "Key saved! Verifying with Gemini...",
            isStatusError = false
        )
        viewModelScope.launch {
            val result = directGeminiClient.verifyApiKey(trimmed, settings.value.directModelName)
            _apiKeyState.update {
                it.copy(
                    isVerifying = false,
                    statusMessage = result.message,
                    isStatusError = !result.success
                )
            }
        }
    }

    fun testSavedApiKey() {
        val saved = ApiKeyVault.getApiKey(getApplication())
        if (saved.isNullOrBlank()) {
            _apiKeyState.value = ApiKeyUiState(
                hasSavedKey = false,
                statusMessage = "No saved API key found.",
                isStatusError = true
            )
            return
        }
        _apiKeyState.update {
            it.copy(
                isVerifying = true,
                statusMessage = "Testing saved API key...",
                isStatusError = false
            )
        }
        viewModelScope.launch {
            val result = directGeminiClient.verifyApiKey(saved, settings.value.directModelName)
            _apiKeyState.update {
                it.copy(
                    isVerifying = false,
                    statusMessage = result.message,
                    isStatusError = !result.success
                )
            }
        }
    }

    fun removeApiKey() {
        ApiKeyVault.clearApiKey(getApplication())
        _apiKeyState.value = ApiKeyUiState(
            hasSavedKey = false,
            maskedPreview = "",
            isVerifying = false,
            statusMessage = "Saved API key removed. App will use Firebase AI Logic if available.",
            isStatusError = false
        )
    }

    // AI Lab real Gemini testing bench
    fun setAiLabApp(appType: WhatsAppType) {
        _aiLabState.update { it.copy(simulatedApp = appType) }
    }

    fun setAiLabSender(sender: String) {
        _aiLabState.update { it.copy(simulatedSender = sender) }
    }

    fun clearAiLab() {
        _aiLabState.update {
            it.copy(
                messages = emptyList(),
                generationState = AiLabState.Idle,
                pendingAttachment = null
            )
        }
    }

    fun attachMediaFromUri(uri: Uri, hintKind: MediaKind) {
        viewModelScope.launch {
            val loaded = MediaAttachmentLoader.loadFromUri(getApplication(), uri, hintKind)
            loaded.onSuccess { attachment ->
                _aiLabState.update { it.copy(pendingAttachment = attachment) }
                Toast.makeText(
                    getApplication(),
                    "${attachment.kind.label} attached: ${attachment.displayName}",
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure { err ->
                Toast.makeText(
                    getApplication(),
                    err.localizedMessage ?: "Could not attach selected file.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    fun clearPendingAttachment() {
        _aiLabState.update { it.copy(pendingAttachment = null) }
    }

    fun shareLivePhoto(context: Context, photo: LiveWebPhoto) {
        viewModelScope.launch {
            Toast.makeText(context, "Fetching live photo...", Toast.LENGTH_SHORT).show()
            WebMediaFinder.downloadAndSharePhoto(context, photo)
            refreshVaultFiles()
        }
    }

    fun exportAiReplyAsPdf(context: Context, title: String, contentText: String) {
        viewModelScope.launch {
            WebMediaFinder.createAndSharePdf(context, title, contentText)
            refreshVaultFiles()
        }
    }

    fun shareReplyAsPosterPng(
        context: Context,
        title: String,
        body: String,
        style: com.example.ai.PosterStyle = com.example.ai.PosterStyle.PURE_WHITE
    ) {
        viewModelScope.launch {
            com.example.ai.SmartMediaCreator.createAndSharePosterPng(context, title, body, style)
            refreshVaultFiles()
        }
    }

    fun searchLivePhotosDirectly(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        _aiLabState.update {
            it.copy(
                messages = it.messages + AiLabMessage(
                    id = messageIdCounter++,
                    isUser = true,
                    text = "Live photos: $trimmed"
                ),
                generationState = AiLabState.Loading
            )
        }
        viewModelScope.launch {
            val start = System.currentTimeMillis()
            val photos = WebMediaFinder.searchLivePhotos(trimmed, limit = 6)
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val replyText = if (photos.isNotEmpty()) {
                "Internet se '$trimmed' ki ${photos.size} real live photos mil gayi hain. Kisi bhi photo par tap karke preview ya Share to WA karein!"
            } else {
                "'$trimmed' ke liye abhi internet par koi public photo nahi mili — thoda alag English keyword try karein."
            }
            _aiLabState.update {
                it.copy(
                    messages = it.messages + AiLabMessage(
                        id = messageIdCounter++,
                        isUser = false,
                        text = replyText,
                        modelUsed = "Live Web Search",
                        latencyMs = latency,
                        livePhotos = photos
                    ),
                    generationState = AiLabState.Idle
                )
            }
        }
    }

    fun sendLiveMessageToContact(
        contactKey: String,
        message: String,
        onDone: (String?) -> Unit
    ) {
        viewModelScope.launch {
            val err = WhatsAppNotificationListenerService.trySendCachedReply(
                context = getApplication(),
                contactKey = contactKey,
                replyText = message
            )
            if (err == null) {
                val existing = chatRepository.getThread(contactKey)
                val appType = WhatsAppType.fromStorage(existing?.appType ?: WhatsAppType.WHATSAPP.name)
                val logId = chatRepository.recordIncoming(
                    contactKey = contactKey,
                    senderName = existing?.senderName ?: "Contact",
                    groupTitle = existing?.groupTitle,
                    packageName = appType.packageName,
                    appType = appType,
                    isGroup = existing?.isGroup ?: false,
                    incomingText = "[Direct message sent from app]",
                    notificationKey = null,
                    initialStatus = ReplyStatus.THINKING
                )
                chatRepository.completeReply(
                    logId = logId,
                    contactKey = contactKey,
                    replyText = message,
                    status = ReplyStatus.SENT,
                    errorMessage = null,
                    modelUsed = "Manual Direct",
                    latencyMs = 1L
                )
            }
            onDone(err)
        }
    }

    fun draftDirectMessageWithAi(
        recipientName: String,
        hint: String,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                val res = geminiEngine.generateReplyWithTurns(
                    context = getApplication(),
                    incomingMessage = "Write a single ready-to-send message to '$recipientName' about: $hint. Output ONLY the message text.",
                    senderName = recipientName,
                    appType = WhatsAppType.WHATSAPP,
                    isGroup = false,
                    settings = settings.value,
                    historyTurns = emptyList(),
                    appendSignatureNow = false
                )
                WebMediaFinder.parseAndStripDirectives(res.text).cleanText.trim()
            }.onSuccess { onDone(it) }
                .onFailure {
                    Toast.makeText(getApplication(), it.localizedMessage ?: "AI draft failed", Toast.LENGTH_SHORT).show()
                    onDone("")
                }
        }
    }

    fun generateMediaContentWithAi(
        topic: String,
        isPdf: Boolean,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                val prompt = if (isPdf) {
                    "Create complete, clean, well-structured, informative document content for a real A4 PDF titled '$topic'. Use clear headings, bullet points, and useful details in the same language as the title (Hinglish/Hindi/English). Do NOT include [[...]] tags or markdown code fences."
                } else {
                    "Write a crisp, impactful, visually balanced message/quote/card text for a poster image titled '$topic' in the same language as the title (Hinglish/Hindi/English). Keep it under 90 words. Do NOT include [[...]] tags."
                }
                val res = geminiEngine.generateReplyWithTurns(
                    context = getApplication(),
                    incomingMessage = prompt,
                    senderName = "Owner",
                    appType = WhatsAppType.WHATSAPP,
                    isGroup = false,
                    settings = settings.value,
                    historyTurns = emptyList(),
                    appendSignatureNow = false
                )
                WebMediaFinder.parseAndStripDirectives(res.text).cleanText.trim()
            }.onSuccess { onDone(it) }
                .onFailure {
                    Toast.makeText(getApplication(), it.localizedMessage ?: "AI writing failed", Toast.LENGTH_SHORT).show()
                    onDone("")
                }
        }
    }

    fun refreshVaultFiles() {
        viewModelScope.launch {
            _vaultFiles.value = CodeFileGenerator.listVaultFiles(getApplication())
        }
    }

    fun deleteVaultFile(item: GeneratedFileItem) {
        viewModelScope.launch {
            CodeFileGenerator.deleteVaultFile(item.file)
            _vaultFiles.value = CodeFileGenerator.listVaultFiles(getApplication())
        }
    }

    fun generateCodeFileWithAi(
        fileName: String,
        topic: String,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                val ext = fileName.substringAfterLast('.', "txt").lowercase()
                val prompt = "Write ONLY the complete, clean, runnable, well-commented source code/content for the real file '$fileName' (.$ext) about: $topic. Do NOT include explanations outside the file, do NOT wrap in markdown backticks, and do NOT include [[...]] tags."
                val res = geminiEngine.generateReplyWithTurns(
                    context = getApplication(),
                    incomingMessage = prompt,
                    senderName = "Developer",
                    appType = WhatsAppType.WHATSAPP,
                    isGroup = false,
                    settings = settings.value,
                    historyTurns = emptyList(),
                    appendSignatureNow = false
                )
                val parsedFiles = CodeFileGenerator.parseAndStripFileBlocks(res.text, fileName)
                val raw = if (parsedFiles.files.isNotEmpty()) {
                    parsedFiles.files.first().content
                } else {
                    res.text
                        .replace(Regex("""^```[a-zA-Z0-9_+#.-]*\s*\n"""), "")
                        .replace(Regex("""\n```\s*$"""), "")
                        .trim()
                }
                raw
            }.onSuccess { onDone(it) }
                .onFailure {
                    Toast.makeText(getApplication(), it.localizedMessage ?: "AI code generation failed", Toast.LENGTH_SHORT).show()
                    onDone("")
                }
        }
    }

    fun sendAiLabMessage(text: String, fromVoiceAssistant: Boolean = false) {
        val currentState = _aiLabState.value
        val attachment = currentState.pendingAttachment
        val trimmed = text.trim()
        if (trimmed.isEmpty() && attachment == null) {
            if (fromVoiceAssistant && _voiceUi.value.isSessionActive) scheduleResumeListening(300L)
            return
        }
        if (currentState.generationState is AiLabState.Loading || currentState.generationState is AiLabState.Streaming) {
            if (fromVoiceAssistant && _voiceUi.value.isSessionActive) scheduleResumeListening(800L)
            return
        }

        val displayUserText = trimmed.ifEmpty {
            when (attachment?.kind) {
                MediaKind.PHOTO -> "Is photo mein kya hai? Explain karo."
                MediaKind.PDF -> "Is PDF ko padhkar summary batao."
                MediaKind.AUDIO -> "Is voice/audio message ko suno aur jawab do."
                null -> ""
            }
        }

        val userMsg = AiLabMessage(
            id = messageIdCounter++,
            isUser = true,
            text = displayUserText,
            attachmentBadge = attachment?.let { "${it.kind.label} · ${it.displayName}" }
        )
        val priorTurns = buildConversationTurns(currentState.messages)
        val attachmentsToSend = listOfNotNull(attachment)

        _aiLabState.update {
            it.copy(
                messages = it.messages + userMsg,
                generationState = AiLabState.Loading,
                pendingAttachment = null
            )
        }
        if (fromVoiceAssistant) {
            resumeListenJob?.cancel()
            speechListener.pauseListening()
        }

        viewModelScope.launch {
            try {
                val liveFacts = runCatching {
                    com.example.ai.SmartToolsEngine.detectAndFetchLiveFacts(displayUserText)
                }.getOrNull()
                val enrichedLabInput = if (!liveFacts.isNullOrBlank()) {
                    "$displayUserText\n\n[$liveFacts Use these exact verified numbers naturally in your reply.]"
                } else {
                    displayUserText
                }
                val result = geminiEngine.generateReplyWithTurns(
                    context = getApplication(),
                    incomingMessage = enrichedLabInput,
                    senderName = currentState.simulatedSender.ifBlank { "Customer" },
                    appType = currentState.simulatedApp,
                    isGroup = false,
                    settings = settings.value,
                    historyTurns = priorTurns,
                    attachments = attachmentsToSend,
                    appendSignatureNow = false,
                    onStreamChunk = { partial ->
                        val noToolTags = DeviceActionsEngine.stripToolTagsForStreaming(partial)
                        val noFileTags = CodeFileGenerator.stripFileTagsForStreaming(noToolTags)
                        val cleanPartial = WebMediaFinder.parseAndStripDirectives(noFileTags).cleanText
                        _aiLabState.update { state ->
                            state.copy(generationState = AiLabState.Streaming(cleanPartial.ifBlank { "Working on it..." }))
                        }
                    }
                )

                // 0. Extract any real device tool directives ([[TOOL: ...]]) first
                val toolParse = DeviceActionsEngine.parseAndStripToolDirectives(result.text)

                // 1. Extract & immediately write any real code/text files (.py, .html, .css, .java, etc.)
                val fileParse = CodeFileGenerator.parseAndStripFileBlocks(toolParse.cleanText, displayUserText)
                val generatedFiles = mutableListOf<GeneratedFileItem>()
                for (pf in fileParse.files) {
                    CodeFileGenerator.writeFileToCache(getApplication(), pf.fileName, pf.content)?.let {
                        generatedFiles.add(it)
                    }
                }

                // 2. Parse live photo & PDF directives
                val rawDirectives = WebMediaFinder.parseAndStripDirectives(fileParse.cleanText)
                val directives = if (generatedFiles.isEmpty() && toolParse.toolCalls.isEmpty()) {
                    WebMediaFinder.mergeWithFallbackDirectives(displayUserText, rawDirectives)
                } else {
                    rawDirectives
                }

                // 3. Auto-create the REAL A4 PDF file when requested so it appears as a ready attachment card!
                val cleanBodyForPdf = directives.cleanText.ifBlank { fileParse.cleanText.trim() }
                if (!directives.makePdfTitle.isNullOrBlank() && cleanBodyForPdf.isNotBlank()) {
                    WebMediaFinder.generatePdfFile(
                        context = getApplication(),
                        title = directives.makePdfTitle,
                        contentText = cleanBodyForPdf
                    )?.let { pdfFile ->
                        generatedFiles.add(CodeFileGenerator.toVaultItem(pdfFile))
                    }
                }

                val livePhotos = if (!directives.photoQuery.isNullOrBlank()) {
                    WebMediaFinder.searchLivePhotos(directives.photoQuery, limit = 6)
                } else emptyList()
                val livePdfs = if (!directives.pdfQuery.isNullOrBlank() && directives.makePdfTitle.isNullOrBlank()) {
                    WebMediaFinder.searchLivePdfs(directives.pdfQuery, limit = 4)
                } else emptyList()

                if (generatedFiles.isNotEmpty()) {
                    _vaultFiles.value = CodeFileGenerator.listVaultFiles(getApplication())
                }

                val baseClean = directives.cleanText.ifBlank {
                    when {
                        generatedFiles.isNotEmpty() ->
                            "Real file${if (generatedFiles.size > 1) "s" else ""} ready! Niche preview, save ya direct WhatsApp par bhej sakte hain."
                        toolParse.toolCalls.isNotEmpty() ->
                            "Action chala raha hoon..."
                        else -> result.text.trim()
                    }
                }

                val finalReplyText = buildString {
                    append(baseClean)
                    if (!directives.photoQuery.isNullOrBlank() && livePhotos.isEmpty()) {
                        append("\n\n(Internet par '${directives.photoQuery}' ki koi live photo abhi nahi mili — dusra naam try karein.)")
                    }
                    if (!directives.pdfQuery.isNullOrBlank() && livePdfs.isEmpty() && directives.makePdfTitle.isNullOrBlank()) {
                        append("\n\n(Internet par '${directives.pdfQuery}' ki direct public PDF nahi mili — niche 'PDF' button se is answer ki real PDF bana sakte hain.)")
                    }
                }

                val initialChips = toolParse.toolCalls.mapIndexed { idx, call ->
                    ToolCallChipData(
                        id = "${messageIdCounter}_tool_$idx",
                        toolName = call.name,
                        summary = call.args.joinToString(" ").ifBlank { "running..." },
                        status = ToolRunStatus.RUNNING
                    )
                }

                val botMsgId = messageIdCounter++
                val botMsg = AiLabMessage(
                    id = botMsgId,
                    isUser = false,
                    text = finalReplyText,
                    modelUsed = result.modelUsed,
                    latencyMs = result.latencyMs,
                    livePhotos = livePhotos,
                    livePdfs = livePdfs,
                    generatedFiles = generatedFiles,
                    toolCalls = initialChips,
                    pdfExportTitle = directives.makePdfTitle
                )
                _aiLabState.update {
                    it.copy(
                        messages = it.messages + botMsg,
                        generationState = AiLabState.Idle
                    )
                }

                // Execute real device tools & update chips live from RUNNING -> SUCCESS/FAILED
                var textForSpeech = finalReplyText
                if (toolParse.toolCalls.isNotEmpty()) {
                    val liveChips = initialChips.toMutableList()
                    var memoryTouched = false
                    val outcomeLines = mutableListOf<String>()
                    toolParse.toolCalls.forEachIndexed { idx, call ->
                        val outcome = DeviceActionsEngine.execute(getApplication(), call)
                        if (outcome.needsContactsPermission) {
                            _contactsPermissionRequestTick.update { it + 1 }
                        }
                        if (call.name in setOf("remember", "forget", "list_memories")) {
                            memoryTouched = true
                        }
                        liveChips[idx] = liveChips[idx].copy(
                            summary = outcome.message,
                            status = if (outcome.success) ToolRunStatus.SUCCESS else ToolRunStatus.FAILED
                        )
                        outcomeLines.add(outcome.message)
                        _aiLabState.update { state ->
                            state.copy(
                                messages = state.messages.map { m ->
                                    if (m.id == botMsgId) m.copy(toolCalls = liveChips.toList()) else m
                                }
                            )
                        }
                    }
                    if (memoryTouched) {
                        _memories.value = DeviceMemoryStore.all(getApplication())
                    }
                    refreshDiagnostics()
                    val combinedOutcomes = outcomeLines.joinToString(" · ")
                    if (baseClean == "Action chala raha hoon...") {
                        _aiLabState.update { state ->
                            state.copy(
                                messages = state.messages.map { m ->
                                    if (m.id == botMsgId) m.copy(text = combinedOutcomes) else m
                                }
                            )
                        }
                        textForSpeech = combinedOutcomes
                    }
                }

                val voiceUi = _voiceUi.value
                val inContinuousVoice = fromVoiceAssistant || voiceUi.isSessionActive
                if (inContinuousVoice) {
                    if (!voiceUi.isMuted) {
                        val cur = settings.value
                        voiceEngine.speak(
                            text = textForSpeech,
                            speechRate = cur.voiceSpeechRate,
                            pitch = cur.voicePitch,
                            onFinished = { scheduleResumeListening(380L) }
                        )
                    } else {
                        scheduleResumeListening(420L)
                    }
                } else if (settings.value.voiceReadAloudEnabled) {
                    speakText(textForSpeech)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Lab generation timed out", e)
                val errText = "Gemini timed out while replying. Please try again."
                _aiLabState.update {
                    it.copy(
                        messages = it.messages + AiLabMessage(
                            id = messageIdCounter++,
                            isUser = false,
                            text = errText,
                            isError = true
                        ),
                        generationState = AiLabState.Error(errText)
                    )
                }
                if (_voiceUi.value.isSessionActive && !_voiceUi.value.isMuted) {
                    val cur = settings.value
                    voiceEngine.speak(errText, cur.voiceSpeechRate, cur.voicePitch) {
                        scheduleResumeListening(500L)
                    }
                } else if (_voiceUi.value.isSessionActive) {
                    scheduleResumeListening(900L)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Lab generation failed", e)
                val errText = e.localizedMessage ?: "Failed to generate reply from Gemini."
                _aiLabState.update {
                    it.copy(
                        messages = it.messages + AiLabMessage(
                            id = messageIdCounter++,
                            isUser = false,
                            text = errText,
                            isError = true
                        ),
                        generationState = AiLabState.Error(errText)
                    )
                }
                if (_voiceUi.value.isSessionActive) {
                    _voiceUi.update { it.copy(errorMessage = errText) }
                    scheduleResumeListening(1400L)
                }
            }
        }
    }

    private fun buildConversationTurns(messages: List<AiLabMessage>): List<ConversationTurn> {
        val turns = mutableListOf<ConversationTurn>()
        var pendingUser: String? = null
        for (msg in messages) {
            if (msg.isError) continue
            if (msg.isUser) {
                pendingUser = msg.text
            } else if (pendingUser != null) {
                turns.add(ConversationTurn(incoming = pendingUser, reply = msg.text))
                pendingUser = null
            }
        }
        return turns.takeLast(8)
    }

    private fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
