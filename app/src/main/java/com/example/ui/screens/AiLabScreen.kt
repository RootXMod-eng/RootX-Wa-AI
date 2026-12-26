package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.GeneratedFileItem
import com.example.ai.LiveWebPhoto
import com.example.ai.MediaKind
import com.example.ai.ParsedToolCall
import com.example.ai.PosterStyle
import com.example.ai.PromptContextBuilder
import com.example.ai.SmartToolsEngine
import com.example.data.AiPersona
import com.example.data.WhatsAppType
import com.example.ui.components.ClayCircleButton
import com.example.ui.components.ClayToolChip
import com.example.ui.components.LivingAiOrb
import com.example.ui.components.LiveStatusPill
import com.example.ui.components.OrbVisualState
import com.example.ui.components.claySurface
import com.example.ui.theme.RootxTheme
import com.example.ui.viewmodel.AiLabMessage
import com.example.ui.viewmodel.AiLabState
import com.example.ui.viewmodel.AiLabUiState
import com.example.ui.viewmodel.VoiceAssistantUiState

private val QUICK_LANGUAGE_PROMPTS = listOf(
    "Calculator ki real .py Python file banao",
    "Modern login page ki .html aur .css files banao",
    "Student management ka .java code file bhejo",
    "Taj Mahal ki live photo internet se do",
    "India ke 5 best places ki real PDF bana do",
    "Delhi ka live weather kya hai?",
    "100 USD in INR kitna hai?",
    "2500 + 18% GST kitna hoga?"
)

@Composable
fun AiLabScreen(
    state: AiLabUiState,
    activePersona: AiPersona,
    hasSavedApiKey: Boolean,
    dateTimeEnabled: Boolean,
    timezoneId: String,
    use24HourFormat: Boolean,
    voiceReadAloudEnabled: Boolean,
    isSpeaking: Boolean,
    onToggleVoiceReadAloud: (Boolean) -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onSelectApp: (WhatsAppType) -> Unit,
    onSendMessage: (String) -> Unit,
    onClear: () -> Unit,
    onBuildPromptPreview: () -> String,
    onAttachMedia: (Uri, MediaKind) -> Unit,
    onClearAttachment: () -> Unit,
    onShareLivePhoto: (LiveWebPhoto) -> Unit,
    onExportReplyAsPdf: (String, String) -> Unit,
    onSharePosterPng: (title: String, body: String, style: PosterStyle) -> Unit,
    onSearchLivePhotos: (String) -> Unit,
    onOpenSmartTools: () -> Unit,
    onOpenMediaCreator: () -> Unit,
    vaultCount: Int = 0,
    onOpenFilesVault: () -> Unit = {},
    audioLevel: Float = 0f,
    memoriesCount: Int = 0,
    contactsPermissionRequestTick: Int = 0,
    onOpenMemories: () -> Unit = {},
    onRunDeviceTool: (ParsedToolCall) -> Unit = {},
    onRefreshDiagnostics: () -> Unit = {},
    voiceAssistantState: VoiceAssistantUiState = VoiceAssistantUiState(),
    autoStartVoiceTick: Int = 0,
    onAutoStartVoiceConsumed: () -> Unit = {},
    onStartVoiceAssistant: () -> Unit = {},
    onStopVoiceAssistant: () -> Unit = {},
    onVoiceOrbTapped: () -> Unit = {},
    onExpandVoiceOverlay: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val liveSnap = remember(timezoneId, use24HourFormat) {
        PromptContextBuilder.currentTimeSnapshot(timezoneId, use24HourFormat)
    }
    var draft by remember { mutableStateOf("") }
    var showPromptInspector by remember { mutableStateOf(false) }
    var showLivePhotoDialog by remember { mutableStateOf(false) }
    var showLabMenu by remember { mutableStateOf(false) }
    var previewPhoto by remember { mutableStateOf<LiveWebPhoto?>(null) }
    var previewFile by remember { mutableStateOf<GeneratedFileItem?>(null) }
    var posterTargetMsg by remember { mutableStateOf<AiLabMessage?>(null) }
    val listState = rememberLazyListState()
    val isBusy = state.generationState is AiLabState.Loading || state.generationState is AiLabState.Streaming

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onAttachMedia(uri, MediaKind.PHOTO)
    }
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onAttachMedia(uri, MediaKind.PDF)
    }
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onAttachMedia(uri, MediaKind.AUDIO)
    }
    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshDiagnostics()
        if (granted) {
            Toast.makeText(context, "Contacts permission granted — ab WA message bol sakte hain!", Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(contactsPermissionRequestTick) {
        if (contactsPermissionRequestTick > 0) {
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    if (showPromptInspector) {
        PromptInspectorDialog(
            promptText = remember(showPromptInspector, state.simulatedApp) { onBuildPromptPreview() },
            onDismiss = { showPromptInspector = false }
        )
    }
    previewPhoto?.let { active ->
        LivePhotoPreviewDialog(
            photo = active,
            onDismiss = { previewPhoto = null },
            onShare = { onShareLivePhoto(it) }
        )
    }
    previewFile?.let { activeFile ->
        FilePreviewDialog(
            item = activeFile,
            onDismiss = { previewFile = null }
        )
    }
    posterTargetMsg?.let { target ->
        PosterCardCreatorDialog(
            defaultTitle = target.pdfExportTitle ?: "ROOTX WA AI Card",
            bodyText = target.text,
            onDismiss = { posterTargetMsg = null },
            onCreateAndShare = { title, style ->
                posterTargetMsg = null
                onSharePosterPng(title, target.text, style)
            }
        )
    }
    if (showLivePhotoDialog) {
        LivePhotoSearchDialog(
            onDismiss = { showLivePhotoDialog = false },
            onSearch = { query ->
                showLivePhotoDialog = false
                onSearchLivePhotos(query)
            }
        )
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onStartVoiceAssistant()
        } else {
            Toast.makeText(
                context,
                "Voice Assistant ke liye microphone permission allow karein.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val launchHandsFreeVoice = remember(context, onStartVoiceAssistant) {
        {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMic) {
                onStartVoiceAssistant()
            } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    LaunchedEffect(autoStartVoiceTick) {
        if (autoStartVoiceTick > 0) {
            onAutoStartVoiceConsumed()
            launchHandsFreeVoice()
        }
    }

    LaunchedEffect(state.messages.size, state.generationState) {
        val lastIdx = state.messages.size + if (isBusy) 0 else -1
        if (lastIdx >= 0) {
            listState.animateScrollToItem(lastIdx)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                LivingAiOrb(
                    isLive = voiceAssistantState.isListening || !isBusy,
                    isActive = isBusy || isSpeaking || voiceAssistantState.isListening,
                    size = 64.dp,
                    interactive3D = true,
                    audioLevel = audioLevel,
                    visualState = when {
                        isSpeaking -> OrbVisualState.SPEAKING
                        isBusy -> OrbVisualState.THINKING
                        voiceAssistantState.isListening -> OrbVisualState.LISTENING
                        else -> OrbVisualState.IDLE
                    },
                    onTap = {
                        if (voiceAssistantState.isSessionActive) {
                            onExpandVoiceOverlay()
                        } else {
                            launchHandsFreeVoice()
                        }
                    },
                    tapContentDescription = "Open hands-free Voice Assistant",
                    modifier = Modifier.testTag("ai_lab_header_orb")
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Voice AI Lab",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            voiceAssistantState.isListening -> "Hands-free ON · Sun raha hoon..."
                            isSpeaking -> "Bol raha hoon..."
                            else -> buildString {
                                append(if (hasSavedApiKey) "Tap orb for Voice" else "Gemini Live")
                                if (dateTimeEnabled) {
                                    append(" · ")
                                    append(liveSnap.uiCompact)
                                }
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (voiceAssistantState.isListening || isSpeaking) {
                            RootxTheme.extended.aiCyan
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onOpenSmartTools,
                modifier = Modifier.testTag("ai_lab_smart_tools_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Widgets,
                    contentDescription = "Open Live AI Power Tools",
                    tint = RootxTheme.extended.whatsappAccent
                )
            }
            Box {
                IconButton(
                    onClick = { showLabMenu = true },
                    modifier = Modifier.testTag("ai_lab_more_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More AI Lab options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = showLabMenu,
                    onDismissRequest = { showLabMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(if (vaultCount > 0) "Real Files Vault ($vaultCount)" else "Real Files Vault") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Inventory2,
                                contentDescription = null,
                                tint = RootxTheme.extended.aiCyan
                            )
                        },
                        onClick = {
                            showLabMenu = false
                            onOpenFilesVault()
                        },
                        modifier = Modifier.testTag("ai_lab_menu_vault_button")
                    )
                    DropdownMenuItem(
                        text = { Text(if (memoriesCount > 0) "Yaadein / Memory ($memoriesCount)" else "Yaadein / Memory") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Psychology,
                                contentDescription = null,
                                tint = RootxTheme.extended.aiCyan
                            )
                        },
                        onClick = {
                            showLabMenu = false
                            onOpenMemories()
                        },
                        modifier = Modifier.testTag("ai_lab_menu_memories_button")
                    )
                    DropdownMenuItem(
                        text = {
                            Text(if (voiceReadAloudEnabled) "Voice Read-Aloud: ON" else "Voice Read-Aloud: OFF")
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (voiceReadAloudEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                contentDescription = null,
                                tint = if (voiceReadAloudEnabled) RootxTheme.extended.aiCyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = {
                            showLabMenu = false
                            if (isSpeaking) onStopSpeaking()
                            onToggleVoiceReadAloud(!voiceReadAloudEnabled)
                        },
                        modifier = Modifier.testTag("ai_lab_voice_toggle_button")
                    )
                    DropdownMenuItem(
                        text = { Text("Inspect Live Prompt") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Code,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            showLabMenu = false
                            showPromptInspector = true
                        },
                        modifier = Modifier.testTag("ai_lab_prompt_inspector_button")
                    )
                    if (state.messages.isNotEmpty()) {
                        DropdownMenuItem(
                            text = { Text("Clear Lab Chat", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                showLabMenu = false
                                onStopSpeaking()
                                onClear()
                            },
                            modifier = Modifier.testTag("ai_lab_clear_button")
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Simulated App Selector & Persona badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WhatsAppType.entries.forEach { app ->
                val selected = state.simulatedApp == app
                FilterChip(
                    selected = selected,
                    onClick = { onSelectApp(app) },
                    label = { Text(app.shortLabel, style = MaterialTheme.typography.labelLarge) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (app == WhatsAppType.WHATSAPP_BUSINESS) {
                            RootxTheme.extended.businessContainer
                        } else {
                            RootxTheme.extended.whatsappContainer
                        },
                        selectedLabelColor = if (app == WhatsAppType.WHATSAPP_BUSINESS) {
                            RootxTheme.extended.businessAccent
                        } else {
                            RootxTheme.extended.whatsappAccent
                        }
                    ),
                    modifier = Modifier.testTag("ai_lab_app_${app.name.lowercase()}")
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            LiveStatusPill(
                label = activePersona.title.uppercase(),
                color = RootxTheme.extended.aiCyan
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Chat Feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.messages.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, RootxTheme.extended.cardBorder)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(RootxTheme.extended.aiCyanContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = RootxTheme.extended.aiCyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Try Real Gemini Brain",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Uses your exact Brain settings & instructions",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Send a message in Hindi, Hinglish, English, Marathi, Punjabi, or any language — watch Gemini detect the language and reply naturally just like it does on WhatsApp.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(state.messages, key = { it.id }) { msg ->
                LabBubble(
                    msg = msg,
                    onSpeak = { onSpeakText(msg.text) },
                    onPhotoClick = { previewPhoto = it },
                    onSharePhoto = { onShareLivePhoto(it) },
                    onExportPdf = { title -> onExportReplyAsPdf(title, msg.text) },
                    onCreatePoster = { posterTargetMsg = msg },
                    onPreviewFile = { previewFile = it }
                )
            }

            when (val genState = state.generationState) {
                is AiLabState.Loading -> {
                    item(key = "lab_loading") {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                            Row(
                                modifier = Modifier
                                    .claySurface(
                                        baseColor = RootxTheme.extended.incomingBubble,
                                        cornerRadius = 22.dp,
                                        depth = 5.dp,
                                        isDark = RootxTheme.extended.isDark
                                    )
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = RootxTheme.extended.aiCyan
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Gemini soch raha hai...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RootxTheme.extended.aiCyan
                                )
                            }
                        }
                    }
                }
                is AiLabState.Streaming -> {
                    item(key = "lab_streaming") {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 310.dp)
                                    .claySurface(
                                        baseColor = RootxTheme.extended.incomingBubble,
                                        cornerRadius = 24.dp,
                                        depth = 5.dp,
                                        isDark = RootxTheme.extended.isDark,
                                        glowColor = RootxTheme.extended.aiCyan
                                    )
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "${genState.partialText}▍",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                else -> Unit
            }
        }

        // Quick Language Prompt Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QUICK_LANGUAGE_PROMPTS.forEach { sample ->
                Surface(
                    onClick = { if (!isBusy) onSendMessage(sample) },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, RootxTheme.extended.cardBorder)
                ) {
                    Text(
                        text = sample,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Multimodal Dock: Create File / Vault / Live Web Photo / Photo AI / PDF Reader / Voice-Audio
        MultimodalDockRow(
            enabled = !isBusy,
            vaultCount = vaultCount,
            onPickPhoto = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPickPdf = {
                pdfPickerLauncher.launch(arrayOf("application/pdf"))
            },
            onPickAudio = {
                audioPickerLauncher.launch(arrayOf("audio/*"))
            },
            onQuickWebPhotoSearch = {
                val q = draft.trim()
                if (q.isNotEmpty()) {
                    draft = ""
                    onSearchLivePhotos(q)
                } else {
                    showLivePhotoDialog = true
                }
            },
            onOpenMediaCreator = onOpenMediaCreator,
            onOpenFilesVault = onOpenFilesVault,
            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
        )

        // Compact live hands-free Voice Assistant bar when minimized
        if (voiceAssistantState.isSessionActive && !voiceAssistantState.isOverlayExpanded) {
            Spacer(modifier = Modifier.height(6.dp))
            CompactVoiceAssistantStrip(
                state = voiceAssistantState,
                isThinking = isBusy,
                isSpeaking = isSpeaking,
                audioLevel = audioLevel,
                onExpand = onExpandVoiceOverlay,
                onTapOrb = onVoiceOrbTapped,
                onStop = onStopVoiceAssistant
            )
        }

        // Pending attachment preview right above composer
        state.pendingAttachment?.let { attached ->
            Spacer(modifier = Modifier.height(6.dp))
            PendingAttachmentBanner(
                attachment = attached,
                onRemove = onClearAttachment
            )
        }

        // Clay Text Composer Input
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            placeholder = {
                Text(
                    if (state.pendingAttachment != null) "Ask anything about this ${state.pendingAttachment.kind.label}..."
                    else "Bolo, type karo, ya torch/battery/WA message kaho..."
                )
            },
            maxLines = 3,
            shape = RoundedCornerShape(26.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = RootxTheme.extended.aiCyan,
                unfocusedBorderColor = RootxTheme.extended.cardBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .claySurface(
                    baseColor = MaterialTheme.colorScheme.surface,
                    cornerRadius = 26.dp,
                    depth = 5.dp,
                    isDark = RootxTheme.extended.isDark
                )
                .testTag("ai_lab_message_input")
        )

        // Signature 3-Button Tactile 3D Clay Dock (Prompt [11]): Mute/Voice | Big Glowing Mic/Send | Clear
        val canSend = draft.isNotBlank() || state.pendingAttachment != null
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally)
        ) {
            ClayCircleButton(
                icon = if (voiceReadAloudEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                contentDescription = if (voiceReadAloudEnabled) "Mute voice reply" else "Enable voice reply",
                size = 54.dp,
                containerColor = MaterialTheme.colorScheme.surface,
                iconTint = if (voiceReadAloudEnabled) RootxTheme.extended.aiCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = {
                    if (isSpeaking) onStopSpeaking()
                    onToggleVoiceReadAloud(!voiceReadAloudEnabled)
                },
                modifier = Modifier.testTag("ai_lab_dock_mute_button")
            )

            if (!canSend) {
                val voiceLive = voiceAssistantState.isSessionActive
                ClayCircleButton(
                    icon = if (voiceLive) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = if (voiceLive) "Stop hands-free Voice Assistant" else "Start continuous Voice Assistant",
                    size = 68.dp,
                    containerColor = if (voiceLive) MaterialTheme.colorScheme.error else RootxTheme.extended.aiCyan,
                    iconTint = Color.White,
                    glowColor = if (voiceLive) MaterialTheme.colorScheme.error else RootxTheme.extended.aiCyan,
                    enabled = true,
                    onClick = {
                        if (voiceLive) {
                            onStopVoiceAssistant()
                        } else {
                            launchHandsFreeVoice()
                        }
                    },
                    modifier = Modifier.testTag("ai_lab_mic_button")
                )
            } else {
                ClayCircleButton(
                    icon = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = stringResource(R.string.cd_send_message),
                    size = 68.dp,
                    containerColor = MaterialTheme.colorScheme.primary,
                    iconTint = MaterialTheme.colorScheme.onPrimary,
                    glowColor = MaterialTheme.colorScheme.primary,
                    enabled = !isBusy,
                    onClick = {
                        val toSend = draft.trim()
                        if ((toSend.isNotEmpty() || state.pendingAttachment != null) && !isBusy) {
                            draft = ""
                            onSendMessage(toSend)
                        }
                    },
                    modifier = Modifier.testTag("ai_lab_send_button")
                )
            }

            ClayCircleButton(
                icon = Icons.Rounded.DeleteSweep,
                contentDescription = "Clear chat",
                size = 54.dp,
                containerColor = MaterialTheme.colorScheme.surface,
                iconTint = if (state.messages.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                enabled = state.messages.isNotEmpty(),
                onClick = {
                    onStopSpeaking()
                    onClear()
                },
                modifier = Modifier.testTag("ai_lab_dock_clear_button")
            )
        }
    }
}

@Composable
private fun LabBubble(
    msg: AiLabMessage,
    onSpeak: () -> Unit,
    onPhotoClick: (LiveWebPhoto) -> Unit,
    onSharePhoto: (LiveWebPhoto) -> Unit,
    onExportPdf: (String) -> Unit,
    onCreatePoster: () -> Unit,
    onPreviewFile: (GeneratedFileItem) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val isDark = RootxTheme.extended.isDark
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 315.dp)
                .claySurface(
                    baseColor = when {
                        msg.isUser -> RootxTheme.extended.outgoingBubble
                        msg.isError -> MaterialTheme.colorScheme.errorContainer
                        else -> RootxTheme.extended.incomingBubble
                    },
                    cornerRadius = 24.dp,
                    depth = 6.dp,
                    isDark = isDark,
                    glowColor = if (msg.isError) MaterialTheme.colorScheme.error else null
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (!msg.attachmentBadge.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(RootxTheme.extended.aiCyanContainer)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "📎 ${msg.attachmentBadge}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RootxTheme.extended.aiCyan
                        )
                    }
                }
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (msg.isError) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                if (!msg.isUser) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        msg.modelUsed?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelSmall,
                                color = RootxTheme.extended.whatsappAccent
                            )
                        }
                        msg.latencyMs?.let {
                            Text(
                                text = "${it}ms",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!msg.isError) {
                        val context = LocalContext.current
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { SmartToolsEngine.shareTextToWhatsAppOrChooser(context, msg.text) },
                                modifier = Modifier.testTag("share_lab_reply_wa_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Send reply to WhatsApp",
                                    tint = RootxTheme.extended.whatsappAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = onCreatePoster,
                                modifier = Modifier.testTag("create_lab_poster_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Style,
                                    contentDescription = "Create Poster Card PNG",
                                    tint = RootxTheme.extended.aiCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onExportPdf(msg.pdfExportTitle ?: "ROOTX WA AI Note") },
                                modifier = Modifier.testTag("export_lab_pdf_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureAsPdf,
                                    contentDescription = "Save & Share as PDF",
                                    tint = RootxTheme.extended.businessAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = onSpeak,
                                modifier = Modifier.testTag("speak_lab_reply_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = "Speak reply aloud",
                                    tint = RootxTheme.extended.aiCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { clipboard.setText(AnnotatedString(msg.text)) },
                                modifier = Modifier.testTag("copy_lab_reply_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy reply",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live 3D Clay Tool Call Chips (yellow spinning -> mint green tick / rose red error)
        if (msg.toolCalls.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.widthIn(max = 315.dp)
            ) {
                msg.toolCalls.forEach { chip ->
                    ClayToolChip(chip = chip)
                }
            }
        }

        // Real Generated Code/Doc/PDF Attachment Cards (.py, .html, .css, .java, .pdf, etc.)
        if (msg.generatedFiles.isNotEmpty()) {
            GeneratedFilesCardList(
                files = msg.generatedFiles,
                onPreviewFile = onPreviewFile,
                modifier = Modifier.widthIn(max = 320.dp)
            )
        }

        // Prominent 1-Tap PDF Creation Banner when AI recommends exporting a PDF and no auto-PDF file was attached
        if (!msg.isUser && !msg.isError && !msg.pdfExportTitle.isNullOrBlank() &&
            msg.generatedFiles.none { it.extension == "pdf" }
        ) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                onClick = { onExportPdf(msg.pdfExportTitle) },
                shape = RoundedCornerShape(16.dp),
                color = RootxTheme.extended.businessContainer,
                border = BorderStroke(1.dp, RootxTheme.extended.businessAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .widthIn(max = 315.dp)
                    .testTag("lab_pdf_export_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        tint = RootxTheme.extended.businessAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Create & Share PDF: ${msg.pdfExportTitle}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Real Live Internet Photos Gallery (fetched from Wikimedia Commons / Openverse / Wikipedia!)
        if (msg.livePhotos.isNotEmpty()) {
            LivePhotoGalleryRow(
                photos = msg.livePhotos,
                onPhotoClick = onPhotoClick,
                onSharePhoto = onSharePhoto,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // Real Live Internet PDFs
        if (msg.livePdfs.isNotEmpty()) {
            LivePdfCardsList(
                pdfs = msg.livePdfs,
                modifier = Modifier.widthIn(max = 315.dp)
            )
        }
    }
}

@Composable
private fun PosterCardCreatorDialog(
    defaultTitle: String,
    bodyText: String,
    onDismiss: () -> Unit,
    onCreateAndShare: (title: String, style: PosterStyle) -> Unit
) {
    var titleDraft by remember(defaultTitle) { mutableStateOf(defaultTitle) }
    var selectedStyle by remember { mutableStateOf(PosterStyle.PURE_WHITE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Style,
                    contentDescription = null,
                    tint = RootxTheme.extended.aiCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Create Poster Card PNG")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Is AI reply ko studio-quality 1080×1350 PNG card mein convert karke WhatsApp par share karein.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    label = { Text("Card Heading") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("poster_title_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PosterStyle.entries.forEach { style ->
                        val selected = selectedStyle == style
                        val swatchBrush = Brush.verticalGradient(
                            listOf(Color(style.bgTop), Color(style.bgBottom))
                        )
                        Surface(
                            onClick = { selectedStyle = style },
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            border = BorderStroke(
                                if (selected) 2.dp else 1.dp,
                                if (selected) RootxTheme.extended.aiCyan else RootxTheme.extended.cardBorder
                            ),
                            modifier = Modifier.testTag("poster_style_${style.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .background(swatchBrush)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color(style.accentColor))
                                )
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(style.textColor),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
                Text(
                    text = bodyText.take(110).let { if (bodyText.length > 110) "$it…" else it },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreateAndShare(
                        titleDraft.trim().ifBlank { "ROOTX WA AI Card" },
                        selectedStyle
                    )
                },
                modifier = Modifier.testTag("confirm_create_poster_button")
            ) {
                Text("Create & Share")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun LivePhotoSearchDialog(
    onDismiss: () -> Unit,
    onSearch: (String) -> Unit
) {
    var queryDraft by remember { mutableStateOf("") }
    val suggestions = listOf("Taj Mahal", "Royal Enfield", "iPhone 16 Pro", "Himalayas", "Space Nebula", "Sports Car")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = RootxTheme.extended.aiCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Live Internet Photos")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Real public photos seedha internet (Wikimedia Commons / Wikipedia) se dhoondhein — bina fake AI image banaye.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = queryDraft,
                    onValueChange = { queryDraft = it },
                    placeholder = { Text("e.g. Golden Temple, Ferrari, Moon...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("live_photo_search_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    suggestions.forEach { sample ->
                        FilterChip(
                            selected = queryDraft.equals(sample, ignoreCase = true),
                            onClick = { queryDraft = sample },
                            label = { Text(sample, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val q = queryDraft.trim()
                    if (q.isNotEmpty()) onSearch(q)
                },
                enabled = queryDraft.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_live_photo_search_button")
            ) {
                Text("Search Live")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
