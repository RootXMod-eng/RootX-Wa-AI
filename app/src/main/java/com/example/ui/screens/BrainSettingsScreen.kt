package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VolumeUp
import com.example.ai.INSTRUCTION_PRESETS
import com.example.ai.ParsedToolCall
import com.example.ai.SUPPORTED_DIRECT_MODELS
import com.example.data.AiPersona
import com.example.data.AutoReplySettings
import com.example.data.RemoteUpdateManifest
import com.example.data.RemoteUpdateUiState
import com.example.data.ReplyLength
import com.example.data.ReplyScope
import com.example.service.DeviceDiagnostics
import com.example.service.RootxAccessibilityService
import com.example.service.SystemStatusHelper
import com.example.ui.components.LiveStatusPill
import com.example.ui.components.RootxSurfaceCard
import com.example.ui.components.SectionTitle
import com.example.ui.components.claySurface
import com.example.ui.theme.RootxTheme
import com.example.ui.viewmodel.ApiKeyUiState

@Composable
fun BrainSettingsScreen(
    settings: AutoReplySettings,
    diagnostics: DeviceDiagnostics,
    apiKeyState: ApiKeyUiState,
    onSaveAndTestApiKey: (String) -> Unit,
    onTestSavedApiKey: () -> Unit,
    onRemoveApiKey: () -> Unit,
    onSetDirectModelName: (String) -> Unit,
    onSetPersona: (AiPersona) -> Unit,
    onSetOwnerName: (String) -> Unit,
    onSetCustomInstructions: (String) -> Unit,
    onSetReplyScope: (ReplyScope) -> Unit,
    onSetCooldownSeconds: (Int) -> Unit,
    onSetContextTurns: (Int) -> Unit,
    onSetAppendSignature: (Boolean) -> Unit,
    onSetSignatureText: (String) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetKeepAliveEnabled: (Boolean) -> Unit,
    onSetAutoStartOnBoot: (Boolean) -> Unit,
    onStartKeepAliveAndRebind: () -> Unit,
    onSetDateTimeAwareness: (Boolean) -> Unit,
    onSetUse24HourFormat: (Boolean) -> Unit,
    onSetTimezoneId: (String) -> Unit,
    onSaveIdentity: (String, String, String, String) -> Unit,
    onResetIdentityDefaults: () -> Unit,
    onSetTemperature: (Float) -> Unit,
    onSetReplyLength: (ReplyLength) -> Unit,
    onSetScheduleEnabled: (Boolean) -> Unit,
    onSetScheduleStartHour: (Int) -> Unit,
    onSetScheduleEndHour: (Int) -> Unit,
    onSetIgnoredKeywords: (String) -> Unit,
    onSetBlockedContactsCsv: (String) -> Unit,
    isSpeaking: Boolean,
    onSetVoiceReadAloud: (Boolean) -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onSetVoicePitch: (Float) -> Unit,
    onTestVoice: (String) -> Unit,
    onStopVoice: () -> Unit,
    onSetAgentRulesEnabled: (Boolean) -> Unit,
    onAddAutoRule: (String, String, String) -> Unit,
    onToggleAutoRule: (Long, Boolean) -> Unit,
    onDeleteAutoRule: (Long) -> Unit,
    onClearAllHistory: () -> Unit,
    onRefreshDiagnostics: () -> Unit,
    memoriesCount: Int = 0,
    contactsPermissionRequestTick: Int = 0,
    onOpenMemories: () -> Unit = {},
    onRunDeviceTool: (ParsedToolCall) -> Unit = {},
    remoteUpdateState: RemoteUpdateUiState = RemoteUpdateUiState(),
    onSaveRemoteUpdateUrl: (String) -> Unit = {},
    onSetRemoteAutoCheck: (Boolean) -> Unit = {},
    onCheckRemoteUpdate: (String) -> Unit = {},
    onApplyRemoteUpdate: (RemoteUpdateManifest) -> Unit = {},
    onClearRemotePatch: () -> Unit = {},
    onOpenRemoteUpdateDialog: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var apiKeyDraft by remember { mutableStateOf("") }
    var apiKeyVisible by remember { mutableStateOf(false) }
    var showRemoveKeyDialog by remember { mutableStateOf(false) }
    var ownerDraft by remember { mutableStateOf(settings.ownerDisplayName) }
    var instructionsDraft by remember { mutableStateOf(settings.customInstructions) }
    var signatureDraft by remember { mutableStateOf(settings.signatureText) }
    var blockedContactsDraft by remember(settings.blockedContactsCsv) { mutableStateOf(settings.blockedContactsCsv) }
    var blockedSaved by remember { mutableStateOf(false) }
    var savedBanner by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    LaunchedEffect(settings.ownerDisplayName) {
        if (ownerDraft.isEmpty() && settings.ownerDisplayName.isNotEmpty()) {
            ownerDraft = settings.ownerDisplayName
        }
    }
    LaunchedEffect(settings.customInstructions) {
        if (instructionsDraft.isEmpty() && settings.customInstructions.isNotEmpty()) {
            instructionsDraft = settings.customInstructions
        }
    }
    LaunchedEffect(settings.signatureText) {
        if (signatureDraft != settings.signatureText && !savedBanner) {
            signatureDraft = settings.signatureText
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onRefreshDiagnostics()
    }
    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onRefreshDiagnostics()
    }
    LaunchedEffect(contactsPermissionRequestTick) {
        if (contactsPermissionRequestTick > 0) {
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear all chat history?") },
            text = { Text("This deletes every saved WhatsApp & WA Business conversation log stored locally on this phone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearAllHistory()
                    }
                ) {
                    Text("Clear All", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showRemoveKeyDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveKeyDialog = false },
            title = { Text("Remove saved API key?") },
            text = { Text("Your encrypted Gemini API key will be removed from this phone. Replies will fall back to Firebase AI Logic if available.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveKeyDialog = false
                        apiKeyDraft = ""
                        onRemoveApiKey()
                    }
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveKeyDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "AI Brain & Rules",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "API key, No-BIND Shield, live date/time, identity & advanced tuning",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Background Shield (fixes BIND on screen lock / swipe away)
        item {
            BackgroundShieldCard(
                settings = settings,
                diagnostics = diagnostics,
                onSetKeepAliveEnabled = onSetKeepAliveEnabled,
                onSetAutoStartOnBoot = onSetAutoStartOnBoot,
                onStartAndRebind = onStartKeepAliveAndRebind
            )
        }

        // Live Remote Update (OTA Brain & Config — zero APK reinstall needed)
        item {
            RemoteUpdateCard(
                settings = settings,
                updateState = remoteUpdateState,
                onSaveUrl = onSaveRemoteUpdateUrl,
                onSetAutoCheck = onSetRemoteAutoCheck,
                onCheckNow = onCheckRemoteUpdate,
                onApplyOta = onApplyRemoteUpdate,
                onClearRemotePatch = onClearRemotePatch,
                onOpenUpdateDialog = onOpenRemoteUpdateDialog
            )
        }

        // Yaadein (Memory Diary — atomic memory.json, max 50 entries)
        item {
            val isDark = RootxTheme.extended.isDark
            RootxSurfaceCard(
                borderColor = RootxTheme.extended.aiCyan.copy(alpha = 0.35f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .claySurface(
                                    baseColor = RootxTheme.extended.aiCyanContainer,
                                    cornerRadius = 14.dp,
                                    depth = 4.dp,
                                    isDark = isDark
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Psychology,
                                contentDescription = null,
                                tint = RootxTheme.extended.aiCyan,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Yaadein (Memory Diary)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$memoriesCount/50 saved · AI ko har baar yaad rehta hai",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    LiveStatusPill(
                        label = "$memoriesCount/50",
                        color = RootxTheme.extended.aiCyan
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onOpenMemories,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_open_memories_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Psychology,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Yaadein Dekho / Jodo")
                }
            }
        }

        // Flag-Gated Accessibility Service (Opt-In: WA auto-Send & YT auto-Play)
        item {
            val isDark = RootxTheme.extended.isDark
            val accessOn = diagnostics.accessibilityEnabled
            RootxSurfaceCard(
                borderColor = if (accessOn) {
                    RootxTheme.extended.whatsappAccent.copy(alpha = 0.45f)
                } else {
                    RootxTheme.extended.businessAccent.copy(alpha = 0.45f)
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .claySurface(
                                    baseColor = if (accessOn) RootxTheme.extended.whatsappContainer else RootxTheme.extended.businessContainer,
                                    cornerRadius = 14.dp,
                                    depth = 4.dp,
                                    isDark = isDark
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccessibilityNew,
                                contentDescription = null,
                                tint = if (accessOn) RootxTheme.extended.whatsappAccent else RootxTheme.extended.businessAccent,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Accessibility Automation",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Sirf WhatsApp Send (10s flag) & YouTube first video play (15s flag) ke liye",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    LiveStatusPill(
                        label = if (accessOn) "ON" else "OFF",
                        color = if (accessOn) RootxTheme.extended.whatsappAccent else RootxTheme.extended.businessAccent
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { RootxAccessibilityService.openAccessibilitySettings(context) },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_accessibility_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccessibilityNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (accessOn) "Accessibility Manage Karo" else "Accessibility on karo")
                }
            }
        }

        // Real Device Controls Quick Test Card
        item {
            RootxSurfaceCard {
                SectionTitle(
                    title = "Device Controls Test",
                    subtitle = "Seedha real phone hardware aur tools test karein"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { onRunDeviceTool(ParsedToolCall("set_torch", listOf("true"))) },
                        leadingIcon = { Icon(Icons.Rounded.FlashlightOn, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Torch ON") },
                        modifier = Modifier.testTag("test_tool_torch_on")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { onRunDeviceTool(ParsedToolCall("set_torch", listOf("false"))) },
                        leadingIcon = { Icon(Icons.Rounded.FlashlightOff, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Torch OFF") },
                        modifier = Modifier.testTag("test_tool_torch_off")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { onRunDeviceTool(ParsedToolCall("get_battery", emptyList())) },
                        leadingIcon = { Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Battery") },
                        modifier = Modifier.testTag("test_tool_battery")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { onRunDeviceTool(ParsedToolCall("get_time", emptyList())) },
                        leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Time") },
                        modifier = Modifier.testTag("test_tool_time")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { onRunDeviceTool(ParsedToolCall("set_volume", listOf("50"))) },
                        leadingIcon = { Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Vol 50%") },
                        modifier = Modifier.testTag("test_tool_volume_50")
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                DiagnosticRow(
                    title = "Contacts Permission",
                    subtitle = if (diagnostics.contactsPermissionGranted) {
                        "Granted — WhatsApp message contact lookup ready"
                    } else {
                        "Allow karein taaki AI contact naam se WA message bhej sake"
                    },
                    isOk = diagnostics.contactsPermissionGranted,
                    actionLabel = if (diagnostics.contactsPermissionGranted) "Ready" else "Allow",
                    icon = Icons.Rounded.Contacts,
                    onClick = {
                        if (!diagnostics.contactsPermissionGranted) {
                            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                        }
                    }
                )
            }
        }

        // Gemini API Key Vault Card
        item {
            RootxSurfaceCard(
                borderColor = if (apiKeyState.hasSavedKey) {
                    RootxTheme.extended.whatsappAccent.copy(alpha = 0.5f)
                } else {
                    RootxTheme.extended.businessAccent.copy(alpha = 0.5f)
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    if (apiKeyState.hasSavedKey) {
                                        RootxTheme.extended.whatsappContainer
                                    } else {
                                        RootxTheme.extended.businessContainer
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = if (apiKeyState.hasSavedKey) {
                                    RootxTheme.extended.whatsappAccent
                                } else {
                                    RootxTheme.extended.businessAccent
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Gemini API Key",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (apiKeyState.hasSavedKey) {
                                    "Saved securely · ${apiKeyState.maskedPreview}"
                                } else {
                                    "Save your key for direct real auto-reply"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    LiveStatusPill(
                        label = if (apiKeyState.hasSavedKey) "ACTIVE" else "NOT SET",
                        color = if (apiKeyState.hasSavedKey) {
                            RootxTheme.extended.whatsappAccent
                        } else {
                            RootxTheme.extended.businessAccent
                        }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = apiKeyDraft,
                    onValueChange = { apiKeyDraft = it },
                    label = {
                        Text(
                            if (apiKeyState.hasSavedKey) "Paste new key to replace" else "Paste Gemini API Key (AIza...)"
                        )
                    },
                    placeholder = { Text("AIzaSy...") },
                    singleLine = true,
                    visualTransformation = if (apiKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { apiKeyVisible = !apiKeyVisible }) {
                            Icon(
                                imageVector = if (apiKeyVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (apiKeyVisible) "Hide API key" else "Show API key"
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gemini_api_key_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Direct API Model",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SUPPORTED_DIRECT_MODELS.forEach { modelId ->
                        FilterChip(
                            selected = settings.directModelName == modelId,
                            onClick = { onSetDirectModelName(modelId) },
                            label = { Text(modelId, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RootxTheme.extended.whatsappContainer,
                                selectedLabelColor = RootxTheme.extended.whatsappAccent
                            ),
                            modifier = Modifier.testTag("direct_model_chip_$modelId")
                        )
                    }
                }

                if (!apiKeyState.statusMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = if (apiKeyState.isStatusError) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            RootxTheme.extended.whatsappContainer.copy(alpha = 0.65f)
                        }
                    ) {
                        Text(
                            text = apiKeyState.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (apiKeyState.isStatusError) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        val toSave = apiKeyDraft.trim()
                        if (toSave.isNotEmpty()) {
                            onSaveAndTestApiKey(toSave)
                            apiKeyDraft = ""
                        } else if (apiKeyState.hasSavedKey) {
                            onTestSavedApiKey()
                        } else {
                            onSaveAndTestApiKey("")
                        }
                    },
                    enabled = !apiKeyState.isVerifying,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_test_api_key_button")
                ) {
                    if (apiKeyState.isVerifying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Verifying with Gemini...")
                    } else {
                        Icon(
                            imageVector = if (apiKeyDraft.isNotBlank() || !apiKeyState.hasSavedKey) Icons.Rounded.Save else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (apiKeyDraft.isNotBlank() || !apiKeyState.hasSavedKey) {
                                "Save & Test API Key"
                            } else {
                                "Test Saved API Key"
                            }
                        )
                    }
                }

                if (apiKeyState.hasSavedKey) {
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = { showRemoveKeyDialog = true },
                        modifier = Modifier
                            .align(Alignment.End)
                            .testTag("remove_api_key_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Remove Saved Key", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Language Mirror Highlight
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = RootxTheme.extended.aiCyanContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, RootxTheme.extended.aiCyan.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(RootxTheme.extended.aiCyan.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = null,
                            tint = RootxTheme.extended.aiCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto Language & Tone Mirror ON",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Gemini automatically detects Hindi, Hinglish, English, Marathi, Punjabi, Urdu & more, matching the sender's exact script & formality.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Live Date, Day, Month, Year & Time Awareness
        item {
            LiveDateTimeCard(
                settings = settings,
                onSetDateTimeAwareness = onSetDateTimeAwareness,
                onSetUse24HourFormat = onSetUse24HourFormat,
                onSetTimezoneId = onSetTimezoneId
            )
        }

        // AI Identity & Creator Memory (RootXMod team / Developer PRANAV PATEL)
        item {
            IdentityCreatorCard(
                settings = settings,
                onSaveIdentity = onSaveIdentity,
                onResetDefaults = onResetIdentityDefaults
            )
        }

        // Advanced AI Tuning, Active Schedule & Smart Skip Keywords
        item {
            AdvancedTuningAndScheduleCard(
                settings = settings,
                onSetTemperature = onSetTemperature,
                onSetReplyLength = onSetReplyLength,
                onSetScheduleEnabled = onSetScheduleEnabled,
                onSetScheduleStartHour = onSetScheduleStartHour,
                onSetScheduleEndHour = onSetScheduleEndHour,
                onSetIgnoredKeywords = onSetIgnoredKeywords
            )
        }

        // Voice Studio (Real Android TTS)
        item {
            VoiceStudioCard(
                settings = settings,
                isSpeaking = isSpeaking,
                onSetVoiceReadAloud = onSetVoiceReadAloud,
                onSetSpeechRate = onSetSpeechRate,
                onSetVoicePitch = onSetVoicePitch,
                onTestVoice = onTestVoice,
                onStopVoice = onStopVoice
            )
        }

        // Instant Agent Rules (<10ms keyword replies before Gemini)
        item {
            InstantAutoRulesCard(
                settings = settings,
                onSetAgentRulesEnabled = onSetAgentRulesEnabled,
                onAddRule = onAddAutoRule,
                onToggleRule = onToggleAutoRule,
                onDeleteRule = onDeleteAutoRule
            )
        }

        // Knowledge Base & Owner Name
        item {
            RootxSurfaceCard {
                SectionTitle(
                    title = "Owner Info & Knowledge Base",
                    subtitle = "Tell Gemini about you or your business so it gives accurate answers"
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = ownerDraft,
                    onValueChange = {
                        ownerDraft = it
                        savedBanner = false
                    },
                    label = { Text("Your Name / Business Name") },
                    placeholder = { Text("e.g. Rootx Store / Rahul") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("brain_owner_name_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = instructionsDraft,
                    onValueChange = {
                        instructionsDraft = it
                        savedBanner = false
                    },
                    label = { Text("Custom Instructions / FAQ / Pricing") },
                    placeholder = { Text("e.g. Shop timing 10 AM - 8 PM. Delivery free above ₹499. Be polite and offer callback when asked.") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("brain_instructions_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Quick Instruction Presets (tap to add)",
                    style = MaterialTheme.typography.labelMedium,
                    color = RootxTheme.extended.aiCyan
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    INSTRUCTION_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = instructionsDraft.contains(preset.text, ignoreCase = true),
                            onClick = {
                                instructionsDraft = if (instructionsDraft.isBlank()) {
                                    preset.text
                                } else if (instructionsDraft.contains(preset.text, ignoreCase = true)) {
                                    instructionsDraft
                                } else {
                                    "${instructionsDraft.trim()}\n${preset.text}"
                                }
                                savedBanner = false
                            },
                            label = { Text(preset.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RootxTheme.extended.aiCyanContainer,
                                selectedLabelColor = RootxTheme.extended.aiCyan
                            ),
                            modifier = Modifier.testTag("preset_${preset.label.lowercase().replace(" ", "_")}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        onSetOwnerName(ownerDraft.trim())
                        onSetCustomInstructions(instructionsDraft.trim())
                        onSetSignatureText(signatureDraft.trim())
                        savedBanner = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("brain_save_button")
                ) {
                    Icon(
                        imageVector = if (savedBanner) Icons.Rounded.CheckCircle else Icons.Rounded.Save,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (savedBanner) "Brain Saved" else "Save Brain Instructions")
                }
            }
        }

        // Persona Selector
        item {
            RootxSurfaceCard {
                SectionTitle(
                    title = "Reply Persona",
                    subtitle = "Choose how Gemini speaks while keeping the sender's language"
                )
                Spacer(modifier = Modifier.height(8.dp))
                AiPersona.entries.forEach { persona ->
                    val selected = settings.persona == persona
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSetPersona(persona) }
                            .padding(vertical = 6.dp, horizontal = 4.dp)
                            .testTag("persona_option_${persona.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSetPersona(persona) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = MaterialTheme.colorScheme.primary
                            )
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = persona.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = persona.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Behavior Rules
        item {
            RootxSurfaceCard {
                SectionTitle(
                    title = "Auto-Reply Behavior",
                    subtitle = "Control chats, cooldowns & memory window"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Reply Scope",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReplyScope.entries.forEach { scope ->
                        FilterChip(
                            selected = settings.replyScope == scope,
                            onClick = { onSetReplyScope(scope) },
                            label = { Text(scope.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RootxTheme.extended.whatsappContainer,
                                selectedLabelColor = RootxTheme.extended.whatsappAccent
                            ),
                            modifier = Modifier.testTag("scope_chip_${scope.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Contact Cooldown (seconds)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 5, 15, 30, 60).forEach { seconds ->
                        FilterChip(
                            selected = settings.cooldownSeconds == seconds,
                            onClick = { onSetCooldownSeconds(seconds) },
                            label = {
                                Text(if (seconds == 0) "0s (Zero-Skip)" else "${seconds}s")
                            },
                            modifier = Modifier.testTag("cooldown_chip_$seconds")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Conversation Memory (previous turns)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(4, 8, 12, 16).forEach { turns ->
                        FilterChip(
                            selected = settings.contextTurns == turns,
                            onClick = { onSetContextTurns(turns) },
                            label = { Text("$turns") }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Append Signature",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Off by default for natural human replies",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.appendSignature,
                        onCheckedChange = onSetAppendSignature,
                        modifier = Modifier.testTag("signature_toggle_switch")
                    )
                }
                if (settings.appendSignature) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = signatureDraft,
                        onValueChange = {
                            signatureDraft = it
                            onSetSignatureText(it)
                        },
                        label = { Text("Signature Line") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Turn OFF Auto-Reply for Specific Chats",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Comma-separated contact or group names (e.g. Mom, Boss, Family)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = blockedContactsDraft,
                    onValueChange = { blockedContactsDraft = it; blockedSaved = false },
                    label = { Text("Blocked Names / Groups") },
                    placeholder = { Text("Mom, Boss, Family Group") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("blocked_contacts_input")
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        onSetBlockedContactsCsv(blockedContactsDraft)
                        blockedSaved = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_blocked_contacts_button")
                ) {
                    Text(if (blockedSaved) "Blocked List Saved" else "Save Auto-Reply OFF List")
                }
            }
        }

        // Device & Permissions Diagnostics
        item {
            RootxSurfaceCard {
                SectionTitle(
                    title = "Device & Permissions",
                    subtitle = "Required for reliable background replies"
                )
                Spacer(modifier = Modifier.height(10.dp))

                DiagnosticRow(
                    title = "Notification Listener Access",
                    subtitle = if (diagnostics.notificationAccessEnabled) {
                        if (diagnostics.listenerConnected) "Active & connected" else "Enabled — tap Reconnect to bind service"
                    } else {
                        "Not enabled yet"
                    },
                    isOk = diagnostics.notificationAccessEnabled && diagnostics.listenerConnected,
                    actionLabel = when {
                        !diagnostics.notificationAccessEnabled -> "Enable"
                        !diagnostics.listenerConnected -> "Reconnect"
                        else -> "Manage"
                    },
                    icon = Icons.Rounded.NotificationsActive,
                    onClick = {
                        if (diagnostics.notificationAccessEnabled && !diagnostics.listenerConnected) {
                            SystemStatusHelper.requestListenerRebind(context)
                            onRefreshDiagnostics()
                        } else {
                            SystemStatusHelper.openNotificationListenerSettings(context)
                        }
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                DiagnosticRow(
                    title = "Battery Optimization",
                    subtitle = if (diagnostics.ignoringBatteryOptimizations) {
                        "Unrestricted (best for auto-reply)"
                    } else {
                        "Restricted — may pause replies in background"
                    },
                    isOk = diagnostics.ignoringBatteryOptimizations,
                    actionLabel = "Configure",
                    icon = Icons.Rounded.BatterySaver,
                    onClick = { SystemStatusHelper.openBatteryOptimizationSettings(context) }
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !diagnostics.postNotificationsGranted) {
                    Spacer(modifier = Modifier.height(10.dp))
                    DiagnosticRow(
                        title = "App Notifications Permission",
                        subtitle = "Optional — for status & error alerts",
                        isOk = false,
                        actionLabel = "Allow",
                        icon = Icons.Rounded.NotificationsActive,
                        onClick = {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "JARVIS HUD Dark Mode",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Switch between 3D Clay light & Cyan HUD dark",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.darkThemeEnabled,
                        onCheckedChange = onSetDarkTheme
                    )
                }
            }
        }

        // AI Engine Info
        item {
            RootxSurfaceCard(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = RootxTheme.extended.whatsappAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (apiKeyState.hasSavedKey) {
                            "Active Engine: Your Gemini API Key"
                        } else {
                            "Active Engine: Firebase AI Logic"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (apiKeyState.hasSavedKey) {
                        "Your API key is encrypted with Android Keystore AES-256-GCM on this device and streams directly via HTTP/2 (${settings.directModelName}, automatic failover to gemini-3.5-flash-lite / gemini-3.8-flash)."
                    } else {
                        "Using Firebase AI Logic in Turbo mode (gemini-3.5-flash-lite, automatic failover to gemini-3.8-flash). If you see any error on an installed APK, save your own Gemini API key above."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Clear History
        item {
            OutlinedButton(
                onClick = { showClearDialog = true },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clear_all_history_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Clear All Chat History", color = MaterialTheme.colorScheme.error)
            }
        }

        // Credits Footer
        item {
            Text(
                text = "${settings.botName} · Crafted by ${settings.creatorTeam} (Dev: ${settings.developerName})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun DiagnosticRow(
    title: String,
    subtitle: String,
    isOk: Boolean,
    actionLabel: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isOk) RootxTheme.extended.whatsappAccent else RootxTheme.extended.businessAccent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        TextButton(onClick = onClick) {
            Text(actionLabel)
        }
    }
}
