package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.Coil
import coil.ImageLoader
import com.example.ai.WebMediaFinder
import com.example.ai.configureAppCheck
import com.example.data.ChatThreadEntity
import com.example.ui.components.ClayBackdrop
import com.example.ui.components.claySurface
import com.example.ui.screens.AiLabScreen
import com.example.ui.screens.BrainSettingsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DirectMessageDialog
import com.example.ui.screens.FilesVaultDialog
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MediaCreatorDialog
import com.example.ui.screens.MemoriesDialog
import com.example.ui.screens.RemoteUpdateDialog
import com.example.ui.screens.SmartToolsDialog
import com.example.ui.screens.ThreadDetailScreen
import com.example.ui.screens.VoiceAssistantOverlay
import com.example.ui.theme.RootxTheme
import com.example.ui.theme.RootxWaAiTheme
import com.example.ui.viewmodel.MainViewModel

enum class RootxTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    CONTROL(R.string.tab_control, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_tab_control"),
    HISTORY(R.string.tab_history, Icons.Rounded.Forum, Icons.Outlined.Forum, "nav_tab_history"),
    AI_LAB(R.string.tab_ai_lab, Icons.Rounded.Science, Icons.Outlined.Science, "nav_tab_ai_lab"),
    BRAIN(R.string.tab_brain, Icons.Rounded.Psychology, Icons.Outlined.Psychology, "nav_tab_brain")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        // STEP 2: Install Coil ImageLoader with proper User-Agent so Wikimedia Commons & Openverse images load reliably
        Coil.setImageLoader {
            ImageLoader.Builder(applicationContext)
                .okHttpClient(WebMediaFinder.mediaHttpClient)
                .crossfade(true)
                .build()
        }

        enableEdgeToEdge()

        setContent {
            val viewModel: MainViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            RootxWaAiTheme(darkTheme = settings.darkThemeEnabled) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    RootxAppShell(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun RootxAppShell(viewModel: MainViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val stats by viewModel.dashboardStats.collectAsStateWithLifecycle()
    val recentLogs by viewModel.recentLogs.collectAsStateWithLifecycle()
    val processingSender by viewModel.processingSender.collectAsStateWithLifecycle()
    val queueDepth by viewModel.queueDepth.collectAsStateWithLifecycle()
    val lastEventSummary by viewModel.lastEventSummary.collectAsStateWithLifecycle()
    val lastEventTimeMs by viewModel.lastEventTimeMs.collectAsStateWithLifecycle()
    val filteredThreads by viewModel.filteredThreads.collectAsStateWithLifecycle()
    val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedThread by viewModel.selectedThread.collectAsStateWithLifecycle()
    val selectedMessages by viewModel.selectedMessages.collectAsStateWithLifecycle()
    val retryingMessageId by viewModel.retryingMessageId.collectAsStateWithLifecycle()
    val aiLabState by viewModel.aiLabState.collectAsStateWithLifecycle()
    val apiKeyState by viewModel.apiKeyState.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val contactNotes by viewModel.contactNotes.collectAsStateWithLifecycle()
    val isBatchRetrying by viewModel.isBatchRetrying.collectAsStateWithLifecycle()
    val vaultFiles by viewModel.vaultFiles.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val contactsPermissionTick by viewModel.contactsPermissionRequestTick.collectAsStateWithLifecycle()
    val remoteUpdateState by viewModel.remoteUpdateState.collectAsStateWithLifecycle()
    val voiceAssistantState by viewModel.voiceAssistantState.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(RootxTab.CONTROL) }
    var autoStartVoiceTick by remember { mutableStateOf(0) }
    var showDirectMessageDialog by remember { mutableStateOf(false) }
    var showSmartToolsDialog by remember { mutableStateOf(false) }
    var showMediaCreatorDialog by remember { mutableStateOf(false) }
    var showFilesVaultDialog by remember { mutableStateOf(false) }
    var showMemoriesDialog by remember { mutableStateOf(false) }
    var showRemoteUpdateDialog by remember { mutableStateOf(false) }
    var directMessageInitialThread by remember { mutableStateOf<ChatThreadEntity?>(null) }

    if (showDirectMessageDialog) {
        DirectMessageDialog(
            knownThreads = filteredThreads,
            initialThread = directMessageInitialThread,
            onSendLiveToThread = viewModel::sendLiveMessageToContact,
            onDraftWithAi = viewModel::draftDirectMessageWithAi,
            onDismiss = {
                showDirectMessageDialog = false
                directMessageInitialThread = null
            }
        )
    }

    if (showSmartToolsDialog) {
        SmartToolsDialog(
            onDismiss = { showSmartToolsDialog = false },
            onAskInAiLab = { prompt ->
                currentTab = RootxTab.AI_LAB
                viewModel.sendAiLabMessage(prompt)
            }
        )
    }

    if (showMediaCreatorDialog) {
        MediaCreatorDialog(
            onGenerateWithAi = viewModel::generateMediaContentWithAi,
            onGenerateCodeWithAi = viewModel::generateCodeFileWithAi,
            onFileCreated = viewModel::refreshVaultFiles,
            onDismiss = { showMediaCreatorDialog = false }
        )
    }

    if (showFilesVaultDialog) {
        FilesVaultDialog(
            files = vaultFiles,
            onRefresh = viewModel::refreshVaultFiles,
            onDelete = viewModel::deleteVaultFile,
            onOpenCreator = { showMediaCreatorDialog = true },
            onDismiss = { showFilesVaultDialog = false }
        )
    }

    if (showMemoriesDialog) {
        MemoriesDialog(
            memories = memories,
            onAddMemory = viewModel::addMemory,
            onDeleteMemory = viewModel::deleteMemory,
            onDismiss = { showMemoriesDialog = false }
        )
    }

    val pendingRemoteManifest = remoteUpdateState.availableManifest
    if (showRemoteUpdateDialog && pendingRemoteManifest != null) {
        RemoteUpdateDialog(
            settings = settings,
            manifest = pendingRemoteManifest,
            hasOtaUpdate = remoteUpdateState.hasOtaUpdate,
            hasAppReleaseUpdate = remoteUpdateState.hasAppReleaseUpdate,
            onApplyOta = viewModel::applyRemoteUpdate,
            onDismiss = { showRemoteUpdateDialog = false }
        )
    }

    // Refresh Notification Access & WhatsApp install status every time the user returns from Settings
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDiagnostics()
                viewModel.checkRemoteUpdateIfDue()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // If a thread detail screen is open, show it full-screen with proper BackHandler
    val activeThread = selectedThread
    if (activeThread != null) {
        val context = androidx.compose.ui.platform.LocalContext.current
        ThreadDetailScreen(
            thread = activeThread,
            messages = selectedMessages,
            retryingMessageId = retryingMessageId,
            contactNote = contactNotes[activeThread.contactKey].orEmpty(),
            onSaveContactNote = { note -> viewModel.saveContactNote(activeThread.contactKey, note) },
            onExportThread = {
                viewModel.exportThread(
                    context = context,
                    contactKey = activeThread.contactKey,
                    title = activeThread.groupTitle ?: activeThread.senderName
                )
            },
            onBack = { viewModel.closeThread() },
            onToggleMute = { viewModel.toggleThreadMuted(activeThread.contactKey, activeThread.isMuted) },
            onDeleteThread = { viewModel.deleteThread(activeThread.contactKey) },
            onRetryMessage = { viewModel.retryMessageWithAi(it) },
            onOpenDirectMessage = {
                directMessageInitialThread = activeThread
                showDirectMessageDialog = true
            }
        )
        return
    }

    if (currentTab != RootxTab.CONTROL) {
        BackHandler { currentTab = RootxTab.CONTROL }
    }

    ClayBackdrop {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            val useNavigationRail = maxWidth >= 700.dp

        if (useNavigationRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    RootxTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes)
                                )
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
                TabContent(
                    currentTab = currentTab,
                    settings = settings,
                    diagnostics = diagnostics,
                    stats = stats,
                    recentLogs = recentLogs,
                    processingSender = processingSender,
                    queueDepth = queueDepth,
                    lastEventSummary = lastEventSummary,
                    lastEventTimeMs = lastEventTimeMs,
                    filteredThreads = filteredThreads,
                    historyFilter = historyFilter,
                    searchQuery = searchQuery,
                    aiLabState = aiLabState,
                    apiKeyState = apiKeyState,
                    isSpeaking = isSpeaking,
                    isBatchRetrying = isBatchRetrying,
                    viewModel = viewModel,
                    onSwitchTab = { currentTab = it },
                    onOpenDirectMessage = {
                        directMessageInitialThread = null
                        showDirectMessageDialog = true
                    },
                    onOpenSmartTools = { showSmartToolsDialog = true },
                    onOpenMediaCreator = { showMediaCreatorDialog = true },
                    vaultFilesCount = vaultFiles.size,
                    onOpenFilesVault = {
                        viewModel.refreshVaultFiles()
                        showFilesVaultDialog = true
                    },
                    audioLevel = audioLevel,
                    memoriesCount = memories.size,
                    contactsPermissionTick = contactsPermissionTick,
                    onOpenMemories = {
                        viewModel.refreshMemories()
                        showMemoriesDialog = true
                    },
                    remoteUpdateState = remoteUpdateState,
                    onOpenRemoteUpdateDialog = { showRemoteUpdateDialog = true },
                    voiceAssistantState = voiceAssistantState,
                    autoStartVoiceTick = autoStartVoiceTick,
                    onOpenVoiceAssistant = {
                        currentTab = RootxTab.AI_LAB
                        autoStartVoiceTick++
                    },
                    onAutoStartVoiceConsumed = { autoStartVoiceTick = 0 },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    FloatingGlassBottomDock(
                        currentTab = currentTab,
                        onSelectTab = { currentTab = it }
                    )
                }
            ) { innerPadding ->
                TabContent(
                    currentTab = currentTab,
                    settings = settings,
                    diagnostics = diagnostics,
                    stats = stats,
                    recentLogs = recentLogs,
                    processingSender = processingSender,
                    queueDepth = queueDepth,
                    lastEventSummary = lastEventSummary,
                    lastEventTimeMs = lastEventTimeMs,
                    filteredThreads = filteredThreads,
                    historyFilter = historyFilter,
                    searchQuery = searchQuery,
                    aiLabState = aiLabState,
                    apiKeyState = apiKeyState,
                    isSpeaking = isSpeaking,
                    isBatchRetrying = isBatchRetrying,
                    viewModel = viewModel,
                    onSwitchTab = { currentTab = it },
                    onOpenDirectMessage = {
                        directMessageInitialThread = null
                        showDirectMessageDialog = true
                    },
                    onOpenSmartTools = { showSmartToolsDialog = true },
                    onOpenMediaCreator = { showMediaCreatorDialog = true },
                    vaultFilesCount = vaultFiles.size,
                    onOpenFilesVault = {
                        viewModel.refreshVaultFiles()
                        showFilesVaultDialog = true
                    },
                    audioLevel = audioLevel,
                    memoriesCount = memories.size,
                    contactsPermissionTick = contactsPermissionTick,
                    onOpenMemories = {
                        viewModel.refreshMemories()
                        showMemoriesDialog = true
                    },
                    remoteUpdateState = remoteUpdateState,
                    onOpenRemoteUpdateDialog = { showRemoteUpdateDialog = true },
                    voiceAssistantState = voiceAssistantState,
                    autoStartVoiceTick = autoStartVoiceTick,
                    onOpenVoiceAssistant = {
                        currentTab = RootxTab.AI_LAB
                        autoStartVoiceTick++
                    },
                    onAutoStartVoiceConsumed = { autoStartVoiceTick = 0 },
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }

        // Full-focus Hands-Free Voice Assistant Overlay (covers dock for a pure live voice stage)
        val isAiThinking = aiLabState.generationState is com.example.ui.viewmodel.AiLabState.Loading ||
            aiLabState.generationState is com.example.ui.viewmodel.AiLabState.Streaming
        val lastAiReplyText = aiLabState.messages.lastOrNull { !it.isUser && !it.isError }?.text
        AnimatedVisibility(
            visible = voiceAssistantState.isOverlayExpanded,
            enter = fadeIn(tween(220)) + slideInVertically(tween(280)) { it / 10 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 10 }
        ) {
            VoiceAssistantOverlay(
                state = voiceAssistantState,
                isThinking = isAiThinking,
                isSpeaking = isSpeaking,
                audioLevel = audioLevel,
                lastAiReply = lastAiReplyText,
                onTapOrb = viewModel::onVoiceOrbTapped,
                onCycleLanguage = viewModel::cycleVoiceLanguage,
                onToggleMute = viewModel::toggleVoiceAssistantMuted,
                onMinimize = { viewModel.setVoiceOverlayExpanded(false) },
                onClose = viewModel::stopVoiceAssistant,
                onQuickPrompt = { prompt ->
                    viewModel.sendAiLabMessage(prompt, fromVoiceAssistant = true)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            )
        }
    }
    }
}

@Composable
private fun TabContent(
    currentTab: RootxTab,
    settings: com.example.data.AutoReplySettings,
    diagnostics: com.example.service.DeviceDiagnostics,
    stats: com.example.data.DashboardStats,
    recentLogs: List<com.example.data.MessageLogEntity>,
    processingSender: String?,
    queueDepth: Int,
    lastEventSummary: String?,
    lastEventTimeMs: Long?,
    filteredThreads: List<com.example.data.ChatThreadEntity>,
    historyFilter: com.example.ui.viewmodel.HistoryFilter,
    searchQuery: String,
    aiLabState: com.example.ui.viewmodel.AiLabUiState,
    apiKeyState: com.example.ui.viewmodel.ApiKeyUiState,
    isSpeaking: Boolean,
    isBatchRetrying: Boolean,
    viewModel: MainViewModel,
    onSwitchTab: (RootxTab) -> Unit,
    onOpenDirectMessage: () -> Unit,
    onOpenSmartTools: () -> Unit,
    onOpenMediaCreator: () -> Unit,
    vaultFilesCount: Int,
    onOpenFilesVault: () -> Unit,
    audioLevel: Float,
    memoriesCount: Int,
    contactsPermissionTick: Int,
    onOpenMemories: () -> Unit,
    remoteUpdateState: com.example.data.RemoteUpdateUiState,
    onOpenRemoteUpdateDialog: () -> Unit,
    voiceAssistantState: com.example.ui.viewmodel.VoiceAssistantUiState,
    autoStartVoiceTick: Int,
    onOpenVoiceAssistant: () -> Unit,
    onAutoStartVoiceConsumed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    AnimatedContent(
        targetState = currentTab,
        transitionSpec = {
            (fadeIn(animationSpec = tween(220)) +
                slideInVertically(animationSpec = tween(220)) { it / 28 }) togetherWith
                fadeOut(animationSpec = tween(140))
        },
        modifier = modifier,
        label = "tab_content_transition"
    ) { tab ->
        when (tab) {
        RootxTab.CONTROL -> DashboardScreen(
            settings = settings,
            diagnostics = diagnostics,
            stats = stats,
            recentLogs = recentLogs,
            processingSender = processingSender,
            lastEventSummary = lastEventSummary,
            isSpeaking = isSpeaking,
            isBatchRetrying = isBatchRetrying,
            onToggleMaster = viewModel::setMasterEnabled,
            onToggleWhatsApp = viewModel::setWhatsAppEnabled,
            onToggleWhatsAppBusiness = viewModel::setWhatsAppBusinessEnabled,
            onToggleDarkTheme = viewModel::setDarkThemeEnabled,
            onOpenAiLab = onOpenVoiceAssistant,
            onOpenBrain = { onSwitchTab(RootxTab.BRAIN) },
            onOpenThread = { contactKey -> viewModel.openThread(contactKey) },
            onOpenHistory = { onSwitchTab(RootxTab.HISTORY) },
            hasSavedApiKey = apiKeyState.hasSavedKey,
            directModelName = settings.directModelName,
            queueDepth = queueDepth,
            lastEventTimeMs = lastEventTimeMs,
            onSelectModel = viewModel::setDirectModelName,
            onSetCooldownSeconds = viewModel::setCooldownSeconds,
            onStartAndRebind = viewModel::startKeepAliveAndRebind,
            onSpeakStatus = viewModel::speakLiveStatus,
            onStopSpeaking = viewModel::stopSpeaking,
            onExportAllLogs = { viewModel.exportAllHistory(context) },
            onRetryAllFailed = viewModel::retryAllFailed,
            onBuildPromptPreview = { viewModel.buildLivePromptPreview() },
            onOpenDirectMessage = onOpenDirectMessage,
            onOpenSmartTools = onOpenSmartTools,
            onOpenMediaCreator = onOpenMediaCreator,
            vaultFilesCount = vaultFilesCount,
            onOpenFilesVault = onOpenFilesVault,
            audioLevel = audioLevel,
            memoriesCount = memoriesCount,
            onOpenMemories = onOpenMemories,
            onRunDeviceTool = { call -> viewModel.runQuickDeviceTool(call) },
            remoteUpdateState = remoteUpdateState,
            onOpenRemoteUpdateDialog = onOpenRemoteUpdateDialog,
            onDismissRemoteAnnouncement = viewModel::dismissRemoteAnnouncement,
            modifier = Modifier.fillMaxSize()
        )

        RootxTab.HISTORY -> HistoryScreen(
            threads = filteredThreads,
            activeFilter = historyFilter,
            searchQuery = searchQuery,
            notificationAccessEnabled = diagnostics.notificationAccessEnabled,
            onFilterChange = viewModel::setHistoryFilter,
            onSearchChange = viewModel::setSearchQuery,
            onThreadClick = { contactKey -> viewModel.openThread(contactKey) },
            onOpenAiLab = { onSwitchTab(RootxTab.AI_LAB) },
            onExportAllLogs = { viewModel.exportAllHistory(context) },
            onToggleThreadMute = viewModel::toggleThreadMuted,
            onOpenDirectMessage = onOpenDirectMessage,
            modifier = Modifier.fillMaxSize()
        )

        RootxTab.AI_LAB -> AiLabScreen(
            state = aiLabState,
            activePersona = settings.persona,
            hasSavedApiKey = apiKeyState.hasSavedKey,
            dateTimeEnabled = settings.dateTimeAwarenessEnabled,
            timezoneId = settings.timezoneId,
            use24HourFormat = settings.use24HourFormat,
            voiceReadAloudEnabled = settings.voiceReadAloudEnabled,
            isSpeaking = isSpeaking,
            onToggleVoiceReadAloud = viewModel::setVoiceReadAloudEnabled,
            onSpeakText = viewModel::speakText,
            onStopSpeaking = viewModel::stopSpeaking,
            onSelectApp = viewModel::setAiLabApp,
            onSendMessage = viewModel::sendAiLabMessage,
            onClear = viewModel::clearAiLab,
            onBuildPromptPreview = { viewModel.buildLivePromptPreview(aiLabState.simulatedApp) },
            onAttachMedia = { uri, kind -> viewModel.attachMediaFromUri(uri, kind) },
            onClearAttachment = viewModel::clearPendingAttachment,
            onShareLivePhoto = { photo -> viewModel.shareLivePhoto(context, photo) },
            onExportReplyAsPdf = { title, body -> viewModel.exportAiReplyAsPdf(context, title, body) },
            onSharePosterPng = { title, body, style -> viewModel.shareReplyAsPosterPng(context, title, body, style) },
            onSearchLivePhotos = viewModel::searchLivePhotosDirectly,
            onOpenSmartTools = onOpenSmartTools,
            onOpenMediaCreator = onOpenMediaCreator,
            vaultCount = vaultFilesCount,
            onOpenFilesVault = onOpenFilesVault,
            audioLevel = audioLevel,
            memoriesCount = memoriesCount,
            contactsPermissionRequestTick = contactsPermissionTick,
            onOpenMemories = onOpenMemories,
            onRunDeviceTool = { call -> viewModel.runQuickDeviceTool(call) },
            onRefreshDiagnostics = viewModel::refreshDiagnostics,
            voiceAssistantState = voiceAssistantState,
            autoStartVoiceTick = autoStartVoiceTick,
            onAutoStartVoiceConsumed = onAutoStartVoiceConsumed,
            onStartVoiceAssistant = { viewModel.startVoiceAssistant(expandOverlay = true) },
            onStopVoiceAssistant = viewModel::stopVoiceAssistant,
            onVoiceOrbTapped = viewModel::onVoiceOrbTapped,
            onExpandVoiceOverlay = { viewModel.setVoiceOverlayExpanded(true) },
            modifier = Modifier.fillMaxSize()
        )

        RootxTab.BRAIN -> BrainSettingsScreen(
            settings = settings,
            diagnostics = diagnostics,
            apiKeyState = apiKeyState,
            onSaveAndTestApiKey = viewModel::saveAndTestApiKey,
            onTestSavedApiKey = viewModel::testSavedApiKey,
            onRemoveApiKey = viewModel::removeApiKey,
            onSetDirectModelName = viewModel::setDirectModelName,
            onSetPersona = viewModel::setPersona,
            onSetOwnerName = viewModel::setOwnerDisplayName,
            onSetCustomInstructions = viewModel::setCustomInstructions,
            onSetReplyScope = viewModel::setReplyScope,
            onSetCooldownSeconds = viewModel::setCooldownSeconds,
            onSetContextTurns = viewModel::setContextTurns,
            onSetAppendSignature = viewModel::setAppendSignature,
            onSetSignatureText = viewModel::setSignatureText,
            onSetDarkTheme = viewModel::setDarkThemeEnabled,
            onSetKeepAliveEnabled = viewModel::setKeepAliveEnabled,
            onSetAutoStartOnBoot = viewModel::setAutoStartOnBoot,
            onStartKeepAliveAndRebind = viewModel::startKeepAliveAndRebind,
            onSetDateTimeAwareness = viewModel::setDateTimeAwarenessEnabled,
            onSetUse24HourFormat = viewModel::setUse24HourFormat,
            onSetTimezoneId = viewModel::setTimezoneId,
            onSaveIdentity = viewModel::saveIdentity,
            onResetIdentityDefaults = viewModel::resetIdentityDefaults,
            onSetTemperature = viewModel::setTemperature,
            onSetReplyLength = viewModel::setReplyLength,
            onSetScheduleEnabled = viewModel::setScheduleEnabled,
            onSetScheduleStartHour = viewModel::setScheduleStartHour,
            onSetScheduleEndHour = viewModel::setScheduleEndHour,
            onSetIgnoredKeywords = viewModel::setIgnoredKeywords,
            onSetBlockedContactsCsv = viewModel::setBlockedContactsCsv,
            isSpeaking = isSpeaking,
            onSetVoiceReadAloud = viewModel::setVoiceReadAloudEnabled,
            onSetSpeechRate = viewModel::setVoiceSpeechRate,
            onSetVoicePitch = viewModel::setVoicePitch,
            onTestVoice = viewModel::speakText,
            onStopVoice = viewModel::stopSpeaking,
            onSetAgentRulesEnabled = viewModel::setAgentRulesEnabled,
            onAddAutoRule = viewModel::addAutoRule,
            onToggleAutoRule = viewModel::toggleAutoRule,
            onDeleteAutoRule = viewModel::deleteAutoRule,
            onClearAllHistory = viewModel::clearAllHistory,
            onRefreshDiagnostics = viewModel::refreshDiagnostics,
            memoriesCount = memoriesCount,
            contactsPermissionRequestTick = contactsPermissionTick,
            onOpenMemories = onOpenMemories,
            onRunDeviceTool = { call -> viewModel.runQuickDeviceTool(call) },
            remoteUpdateState = remoteUpdateState,
            onSaveRemoteUpdateUrl = viewModel::setRemoteUpdateUrl,
            onSetRemoteAutoCheck = viewModel::setRemoteAutoCheck,
            onCheckRemoteUpdate = { url -> viewModel.checkRemoteUpdate(url, silent = false) },
            onApplyRemoteUpdate = viewModel::applyRemoteUpdate,
            onClearRemotePatch = viewModel::clearRemotePatch,
            onOpenRemoteUpdateDialog = onOpenRemoteUpdateDialog,
            modifier = Modifier.fillMaxSize()
        )
        }
    }
}

@Composable
private fun FloatingGlassBottomDock(
    currentTab: RootxTab,
    onSelectTab: (RootxTab) -> Unit
) {
    val isDark = RootxTheme.extended.isDark
    val dockColor = if (isDark) Color(0xFF0C1423).copy(alpha = 0.94f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .claySurface(
                    baseColor = dockColor,
                    cornerRadius = 32.dp,
                    depth = 9.dp,
                    isDark = isDark
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RootxTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) RootxTheme.extended.aiCyanContainer else Color.Transparent,
                        animationSpec = tween(220),
                        label = "dock_pill_color"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) RootxTheme.extended.aiCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(200),
                        label = "dock_content_color"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.12f else 1.0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "dock_icon_scale"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(pillColor)
                            .clickable { onSelectTab(tab) }
                            .testTag(tab.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = stringResource(tab.labelRes),
                                tint = contentColor,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(tab.labelRes),
                                style = MaterialTheme.typography.labelSmall,
                                color = contentColor,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
