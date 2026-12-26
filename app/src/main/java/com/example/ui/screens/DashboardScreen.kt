package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeUp
import com.example.R
import com.example.ai.DeviceActionsEngine
import com.example.ai.ParsedToolCall
import com.example.ai.PromptContextBuilder
import com.example.data.AutoReplySettings
import com.example.data.AutoRuleCodec
import com.example.data.DashboardStats
import com.example.data.MessageLogEntity
import com.example.data.RemoteUpdateUiState
import com.example.data.ReplyStatus
import com.example.data.WhatsAppType
import com.example.service.DeviceDiagnostics
import com.example.service.SystemStatusHelper
import com.example.ui.components.AppTypeBadge
import com.example.ui.components.ClayCircleButton
import com.example.ui.components.LivingAiOrb
import com.example.ui.components.LiveStatusPill
import com.example.ui.components.OrbVisualState
import com.example.ui.components.ReplyStatusChip
import com.example.ui.components.RootxSurfaceCard
import com.example.ui.components.SectionTitle
import com.example.ui.components.claySurface
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.RootxTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun DashboardScreen(
    settings: AutoReplySettings,
    diagnostics: DeviceDiagnostics,
    stats: DashboardStats,
    recentLogs: List<MessageLogEntity>,
    processingSender: String?,
    lastEventSummary: String?,
    isSpeaking: Boolean,
    isBatchRetrying: Boolean,
    onToggleMaster: (Boolean) -> Unit,
    onToggleWhatsApp: (Boolean) -> Unit,
    onToggleWhatsAppBusiness: (Boolean) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onOpenAiLab: () -> Unit,
    onOpenBrain: () -> Unit,
    onOpenThread: (String) -> Unit,
    onOpenHistory: () -> Unit,
    hasSavedApiKey: Boolean,
    directModelName: String,
    queueDepth: Int,
    lastEventTimeMs: Long?,
    onSelectModel: (String) -> Unit,
    onSetCooldownSeconds: (Int) -> Unit,
    onStartAndRebind: () -> Unit,
    onSpeakStatus: () -> Unit,
    onStopSpeaking: () -> Unit,
    onExportAllLogs: () -> Unit,
    onRetryAllFailed: () -> Unit,
    onBuildPromptPreview: () -> String,
    onOpenDirectMessage: () -> Unit,
    onOpenSmartTools: () -> Unit,
    onOpenMediaCreator: () -> Unit,
    vaultFilesCount: Int = 0,
    onOpenFilesVault: () -> Unit = {},
    audioLevel: Float = 0f,
    memoriesCount: Int = 0,
    onOpenMemories: () -> Unit = {},
    onRunDeviceTool: (ParsedToolCall) -> Unit = {},
    remoteUpdateState: RemoteUpdateUiState = RemoteUpdateUiState(),
    onOpenRemoteUpdateDialog: () -> Unit = {},
    onDismissRemoteAnnouncement: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showPromptInspector by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(20_000L)
        }
    }
    if (showPromptInspector) {
        PromptInspectorDialog(
            promptText = remember(showPromptInspector, settings, nowMs) { onBuildPromptPreview() },
            onDismiss = { showPromptInspector = false }
        )
    }
    val liveClock = PromptContextBuilder.currentTimeSnapshot(
        timezoneId = settings.timezoneId,
        use24Hour = settings.use24HourFormat,
        nowMillis = nowMs
    )
    val scheduleActive = PromptContextBuilder.isWithinSchedule(settings, nowMs)
    val readyAndLive = settings.masterEnabled &&
        diagnostics.notificationAccessEnabled &&
        scheduleActive &&
        (settings.whatsappEnabled || settings.whatsappBusinessEnabled)
    val activeRulesCount = remember(settings.autoRulesJson) {
        AutoRuleCodec.decode(settings.autoRulesJson).count { it.enabled }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Minimal Pure-White Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = settings.botName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        LiveStatusPill(
                            label = when {
                                isSpeaking -> "SPEAKING"
                                processingSender != null -> "REPLYING"
                                readyAndLive -> "ONLINE"
                                else -> "IDLE"
                            },
                            color = when {
                                isSpeaking || processingSender != null -> RootxTheme.extended.aiCyan
                                readyAndLive -> RootxTheme.extended.whatsappAccent
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            pulsing = readyAndLive || isSpeaking || processingSender != null
                        )
                    }
                    Text(
                        text = "${liveClock.uiCompact} · ${settings.creatorTeam}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ClayCircleButton(
                        icon = if (settings.darkThemeEnabled) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = stringResource(R.string.cd_toggle_theme),
                        size = 48.dp,
                        containerColor = MaterialTheme.colorScheme.surface,
                        iconTint = RootxTheme.extended.aiCyan,
                        onClick = { onToggleDarkTheme(!settings.darkThemeEnabled) },
                        modifier = Modifier.testTag("theme_toggle_button")
                    )
                    ClayCircleButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Open AI Brain & Settings",
                        size = 48.dp,
                        containerColor = MaterialTheme.colorScheme.surface,
                        iconTint = MaterialTheme.colorScheme.onSurface,
                        onClick = onOpenBrain,
                        modifier = Modifier.testTag("dashboard_settings_button")
                    )
                }
            }
        }

        // Live Remote Update (OTA) / Announcement Banner (hidden when up to date or no real newer notice)
        val hasNewerAnnouncement = settings.remoteAnnouncement.isNotBlank() &&
            settings.remoteConfigVersion > com.example.BuildConfig.VERSION_CODE
        if (remoteUpdateState.hasOtaUpdate ||
            remoteUpdateState.hasAppReleaseUpdate ||
            hasNewerAnnouncement
        ) {
            item {
                RemoteUpdateDashboardBanner(
                    settings = settings,
                    updateState = remoteUpdateState,
                    onOpenUpdateDialog = onOpenRemoteUpdateDialog,
                    onDismissAnnouncement = onDismissRemoteAnnouncement
                )
            }
        }

        // 3D Clay / HUD Living Orb Centerpiece Hub
        item {
            PureWhiteOrbHub(
                botName = settings.botName,
                masterEnabled = settings.masterEnabled,
                readyAndLive = readyAndLive,
                needsPermission = !diagnostics.notificationAccessEnabled,
                processingSender = processingSender,
                isSpeaking = isSpeaking,
                audioLevel = audioLevel,
                lastEventSummary = lastEventSummary,
                lastEventTimeMs = lastEventTimeMs,
                personaTitle = settings.persona.title,
                engineBadge = if (hasSavedApiKey) "API · $directModelName".uppercase() else "GEMINI LIVE",
                activeRulesCount = activeRulesCount,
                onToggleMaster = onToggleMaster,
                onSpeakStatus = onSpeakStatus,
                onStopSpeaking = onStopSpeaking,
                onOpenAiLab = onOpenAiLab
            )
        }

        // Quick Real Device Tool Clay Pills (Torch, Battery, Time, Vol 50%, YouTube, Yaadein)
        item {
            QuickDeviceToolsRow(
                memoriesCount = memoriesCount,
                onRunDeviceTool = onRunDeviceTool,
                onOpenMemories = onOpenMemories
            )
        }

        // Power Command Deck (100% real actions: Export, Batch Retry, Rebind Shield, Prompt Inspector)
        item {
            PowerCommandDeck(
                failedCount = stats.totalFailed,
                vaultFilesCount = vaultFilesCount,
                isBatchRetrying = isBatchRetrying,
                onOpenDirectMessage = onOpenDirectMessage,
                onOpenSmartTools = onOpenSmartTools,
                onOpenMediaCreator = onOpenMediaCreator,
                onOpenFilesVault = onOpenFilesVault,
                onExportAllLogs = onExportAllLogs,
                onRetryAllFailed = onRetryAllFailed,
                onRebindShield = {
                    onStartAndRebind()
                    Toast.makeText(context, "Shield started & listener rebind requested", Toast.LENGTH_SHORT).show()
                },
                onOpenPromptInspector = { showPromptInspector = true }
            )
        }

        // Permission Banner or 3-Dot No-BIND Shield Health Card
        item {
            if (!diagnostics.notificationAccessEnabled) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = RootxTheme.extended.businessContainer,
                    border = BorderStroke(1.dp, RootxTheme.extended.businessAccent.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = RootxTheme.extended.businessAccent,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Notification Access Required",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "WhatsApp aur WA Business messages padhkar real auto-reply dene ke liye Notification Access allow karein.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { SystemStatusHelper.openNotificationListenerSettings(context) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("enable_notification_access_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RootxTheme.extended.businessAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Enable Notification Access")
                        }
                    }
                }
            } else {
                val allGood = diagnostics.listenerConnected &&
                    diagnostics.keepAliveRunning &&
                    diagnostics.ignoringBatteryOptimizations
                Surface(
                    onClick = {
                        if (!diagnostics.listenerConnected || !diagnostics.keepAliveRunning) {
                            onStartAndRebind()
                        } else if (!diagnostics.ignoringBatteryOptimizations) {
                            SystemStatusHelper.openBatteryOptimizationSettings(context)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_shield_health_card"),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = if (RootxTheme.extended.isDark) 0.dp else 2.dp,
                    border = BorderStroke(
                        1.dp,
                        if (allGood) {
                            RootxTheme.extended.whatsappAccent.copy(alpha = 0.4f)
                        } else {
                            RootxTheme.extended.businessAccent.copy(alpha = 0.45f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (allGood) Icons.Rounded.Shield else Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = if (allGood) RootxTheme.extended.whatsappAccent else RootxTheme.extended.businessAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        !diagnostics.listenerConnected -> "Listener disconnected · Tap to reconnect"
                                        !diagnostics.keepAliveRunning -> "Background Shield paused · Tap to start"
                                        !diagnostics.ignoringBatteryOptimizations -> "Battery restricted · Tap to unrestrict"
                                        else -> "No-BIND Shield Protected"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                MiniStatusDot("Listener", diagnostics.listenerConnected)
                                MiniStatusDot("Shield", diagnostics.keepAliveRunning)
                                MiniStatusDot("Battery", diagnostics.ignoringBatteryOptimizations)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    (if (allGood) RootxTheme.extended.whatsappAccent else RootxTheme.extended.businessAccent)
                                        .copy(alpha = 0.14f)
                                )
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = when {
                                    !diagnostics.listenerConnected -> "FIX"
                                    !diagnostics.keepAliveRunning -> "START"
                                    !diagnostics.ignoringBatteryOptimizations -> "ALLOW"
                                    else -> "LIVE"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (allGood) RootxTheme.extended.whatsappAccent else RootxTheme.extended.businessAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (!hasSavedApiKey) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    onClick = onOpenBrain,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_add_api_key_banner"),
                    shape = RoundedCornerShape(16.dp),
                    color = RootxTheme.extended.aiCyanContainer,
                    border = BorderStroke(1.dp, RootxTheme.extended.aiCyan.copy(alpha = 0.28f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Add your own Gemini API key for direct turbo replies",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "SET KEY",
                            style = MaterialTheme.typography.labelSmall,
                            color = RootxTheme.extended.aiCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Dual App Toggles
        item {
            SectionTitle(
                title = "Connected Channels",
                subtitle = "Choose which apps AI responds to automatically"
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TargetAppCard(
                    title = "WhatsApp",
                    packageLabel = "Personal",
                    icon = Icons.Rounded.Chat,
                    accent = RootxTheme.extended.whatsappAccent,
                    container = RootxTheme.extended.whatsappContainer,
                    isInstalled = diagnostics.whatsappInstalled,
                    isEnabled = settings.whatsappEnabled,
                    masterEnabled = settings.masterEnabled,
                    sentCount = stats.waSent,
                    onToggle = onToggleWhatsApp,
                    testTag = "whatsapp_toggle_switch",
                    modifier = Modifier.weight(1f)
                )
                TargetAppCard(
                    title = "WA Business",
                    packageLabel = "Business",
                    icon = Icons.Rounded.BusinessCenter,
                    accent = RootxTheme.extended.businessAccent,
                    container = RootxTheme.extended.businessContainer,
                    isInstalled = diagnostics.whatsappBusinessInstalled,
                    isEnabled = settings.whatsappBusinessEnabled,
                    masterEnabled = settings.masterEnabled,
                    sentCount = stats.waBusinessSent,
                    onToggle = onToggleWhatsAppBusiness,
                    testTag = "wa_business_toggle_switch",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Engine Speed Selector + Zero-Skip Mode
        item {
            val zeroSkipOn = settings.cooldownSeconds == 0
            Surface(
                onClick = { onSetCooldownSeconds(if (zeroSkipOn) 5 else 0) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("zero_skip_mode_card"),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (RootxTheme.extended.isDark) 0.dp else 2.dp,
                border = BorderStroke(
                    1.dp,
                    if (zeroSkipOn) RootxTheme.extended.aiCyan.copy(alpha = 0.4f) else RootxTheme.extended.cardBorder
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(RootxTheme.extended.aiCyanContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = RootxTheme.extended.aiCyan,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (zeroSkipOn) "Zero-Skip Queue ACTIVE" else "Cooldown ${settings.cooldownSeconds}s",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (zeroSkipOn) {
                                    "Har incoming SMS queue hoga & reply milega"
                                } else {
                                    "Tap to switch to instant 0s Zero-Skip replies"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    LiveStatusPill(
                        label = if (zeroSkipOn) "0S" else "${settings.cooldownSeconds}S",
                        color = if (zeroSkipOn) RootxTheme.extended.aiCyan else RootxTheme.extended.businessAccent
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpeedProfileChip(
                    title = "TURBO",
                    sub = "~0.5s",
                    selected = directModelName == "gemini-3.5-flash-lite",
                    accent = RootxTheme.extended.whatsappAccent,
                    onClick = { onSelectModel("gemini-3.5-flash-lite") },
                    modifier = Modifier.weight(1f)
                )
                SpeedProfileChip(
                    title = "BALANCED",
                    sub = "Smart",
                    selected = directModelName == "gemini-3.8-flash",
                    accent = RootxTheme.extended.aiCyan,
                    onClick = { onSelectModel("gemini-3.8-flash") },
                    modifier = Modifier.weight(1f)
                )
                SpeedProfileChip(
                    title = "GENIUS",
                    sub = "Deep AI",
                    selected = directModelName == "gemini-4-hydrogen",
                    accent = RootxTheme.extended.businessAccent,
                    onClick = { onSelectModel("gemini-4-hydrogen") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 2x2 Minimal Telemetry Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = "Avg Latency",
                        value = if (stats.avgLatencyMs > 0) "${stats.avgLatencyMs}ms" else "—",
                        icon = Icons.Rounded.Speed,
                        accent = RootxTheme.extended.aiCyan,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Sent Today",
                        value = stats.sentToday.toString(),
                        icon = Icons.AutoMirrored.Rounded.Send,
                        accent = RootxTheme.extended.whatsappAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = "Success Rate",
                        value = "${stats.successRatePercent}%",
                        icon = Icons.Rounded.TrendingUp,
                        accent = if (stats.successRatePercent >= 90) RootxTheme.extended.whatsappAccent else RootxTheme.extended.businessAccent,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Live Queue",
                        value = queueDepth.toString(),
                        icon = Icons.Rounded.Layers,
                        accent = if (queueDepth > 0) RootxTheme.extended.aiCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Real 7-Day Activity Analytics (100% live from Room DB — zero fake data)
        item {
            RealSevenDayAnalyticsCard(stats = stats)
        }

        // Quick Studio Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickActionCard(
                    title = "Voice AI Lab",
                    subtitle = "Mic + Speak Live",
                    icon = Icons.Rounded.Science,
                    accent = RootxTheme.extended.aiCyan,
                    container = RootxTheme.extended.aiCyanContainer,
                    onClick = onOpenAiLab,
                    testTag = "open_ai_lab_card",
                    modifier = Modifier.weight(1f)
                )
                QuickActionCard(
                    title = "Agent Brain",
                    subtitle = "$activeRulesCount rules · ${settings.persona.title}",
                    icon = Icons.Rounded.Psychology,
                    accent = RootxTheme.extended.whatsappAccent,
                    container = RootxTheme.extended.whatsappContainer,
                    onClick = onOpenBrain,
                    testTag = "open_brain_card",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Recent Activity
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionTitle(title = "Recent Auto-Replies")
                if (recentLogs.isNotEmpty()) {
                    Surface(
                        onClick = onOpenHistory,
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Transparent,
                        modifier = Modifier.testTag("view_all_history_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "View all",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        if (recentLogs.isEmpty()) {
            item {
                RootxSurfaceCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(RootxTheme.extended.aiCyanContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = RootxTheme.extended.aiCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ready for incoming chats",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Real WhatsApp & WA Business replies will appear here. Try Voice AI Lab to chat or speak with Gemini now.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(recentLogs, key = { it.id }) { log ->
                RecentActivityRow(
                    log = log,
                    onClick = { onOpenThread(log.contactKey) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun PureWhiteOrbHub(
    botName: String,
    masterEnabled: Boolean,
    readyAndLive: Boolean,
    needsPermission: Boolean,
    processingSender: String?,
    isSpeaking: Boolean,
    audioLevel: Float,
    lastEventSummary: String?,
    lastEventTimeMs: Long?,
    personaTitle: String,
    engineBadge: String,
    activeRulesCount: Int,
    onToggleMaster: (Boolean) -> Unit,
    onSpeakStatus: () -> Unit,
    onStopSpeaking: () -> Unit,
    onOpenAiLab: () -> Unit
) {
    val isDark = RootxTheme.extended.isDark
    val visualState = when {
        isSpeaking -> OrbVisualState.SPEAKING
        processingSender != null -> OrbVisualState.THINKING
        readyAndLive -> OrbVisualState.LISTENING
        else -> OrbVisualState.IDLE
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .claySurface(
                baseColor = if (isDark) Color(0xFF0C1423).copy(alpha = 0.85f) else Color(0xFFF6F9FF).copy(alpha = 0.78f),
                cornerRadius = 34.dp,
                depth = 10.dp,
                isDark = isDark,
                glowColor = if (isSpeaking || processingSender != null) RootxTheme.extended.aiCyan else null
            )
            .padding(horizontal = 18.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
            // Top badges + master switch row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .claySurface(
                            baseColor = RootxTheme.extended.aiCyanContainer,
                            cornerRadius = 999.dp,
                            depth = 3.dp,
                            isDark = isDark
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = engineBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = RootxTheme.extended.aiCyan,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Switch(
                    checked = masterEnabled,
                    onCheckedChange = onToggleMaster,
                    modifier = Modifier.testTag("master_auto_reply_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = RootxTheme.extended.aiCyan,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFFCBD5E1),
                        uncheckedBorderColor = Color.Transparent
                    )
                )
            }

            // Centerpiece Interactive 3D Clay / HUD AI Orb (tap to talk, drag to tilt!)
            LivingAiOrb(
                isLive = readyAndLive,
                isActive = isSpeaking || processingSender != null,
                size = 204.dp,
                interactive3D = true,
                audioLevel = audioLevel,
                visualState = visualState,
                onTap = onOpenAiLab,
                tapContentDescription = "Tap to start hands-free Voice Assistant",
                modifier = Modifier.testTag("dashboard_hero_orb")
            )
            Text(
                text = "TAP TO TALK · DRAG TO TILT",
                style = MaterialTheme.typography.labelSmall,
                color = RootxTheme.extended.aiCyan.copy(alpha = 0.82f),
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = when {
                    isSpeaking -> "$botName is speaking..."
                    processingSender != null -> "Replying to $processingSender..."
                    needsPermission -> "Setup Notification Access"
                    readyAndLive -> "How can I assist you?"
                    masterEnabled -> "Apps toggled OFF"
                    else -> "Assistant Paused"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = buildString {
                    append(
                        lastEventSummary
                            ?: "Real-time WhatsApp & WA Business AI in the sender's language."
                    )
                    if (lastEventTimeMs != null) {
                        append(" · ")
                        append(formatRelativeTime(lastEventTimeMs))
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Orb Quick Action Pills (Speak Status / Voice Talk / Rules count)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                Surface(
                    onClick = { if (isSpeaking) onStopSpeaking() else onSpeakStatus() },
                    shape = RoundedCornerShape(999.dp),
                    color = if (isSpeaking) RootxTheme.extended.aiCyan else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (isSpeaking) RootxTheme.extended.aiCyan else RootxTheme.extended.cardBorder
                    ),
                    modifier = Modifier.testTag("orb_speak_status_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = if (isSpeaking) Color.White else RootxTheme.extended.aiCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSpeaking) "Stop" else "Speak",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSpeaking) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Surface(
                    onClick = onOpenAiLab,
                    shape = RoundedCornerShape(999.dp),
                    color = RootxTheme.extended.aiCyan,
                    modifier = Modifier.testTag("orb_talk_ai_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Talk to AI",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniCapabilityTag("Vision")
                MiniCapabilityTag("PDF")
                MiniCapabilityTag("Voice")
                MiniCapabilityTag("Live Photos")
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "$personaTitle · $activeRulesCount Instant Rules",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
    }
}

@Composable
private fun QuickDeviceToolsRow(
    memoriesCount: Int,
    onRunDeviceTool: (ParsedToolCall) -> Unit,
    onOpenMemories: () -> Unit
) {
    var torchOn by remember { mutableStateOf(DeviceActionsEngine.isTorchLikelyOn()) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CommandPill(
            label = if (torchOn) "Torch ON" else "Torch",
            icon = if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
            accent = if (torchOn) RootxTheme.extended.businessAccent else RootxTheme.extended.aiCyan,
            onClick = {
                val next = !torchOn
                torchOn = next
                onRunDeviceTool(ParsedToolCall("set_torch", listOf(next.toString())))
            },
            testTag = "quick_tool_torch"
        )
        CommandPill(
            label = "Battery",
            icon = Icons.Rounded.BatteryChargingFull,
            accent = RootxTheme.extended.whatsappAccent,
            onClick = { onRunDeviceTool(ParsedToolCall("get_battery", emptyList())) },
            testTag = "quick_tool_battery"
        )
        CommandPill(
            label = "Time",
            icon = Icons.Rounded.Schedule,
            accent = RootxTheme.extended.aiCyan,
            onClick = { onRunDeviceTool(ParsedToolCall("get_time", emptyList())) },
            testTag = "quick_tool_time"
        )
        CommandPill(
            label = "Vol 50%",
            icon = Icons.Rounded.VolumeUp,
            accent = RootxTheme.extended.businessAccent,
            onClick = { onRunDeviceTool(ParsedToolCall("set_volume", listOf("50"))) },
            testTag = "quick_tool_volume"
        )
        CommandPill(
            label = "YouTube",
            icon = Icons.Rounded.PlayCircle,
            accent = MaterialTheme.colorScheme.error,
            onClick = { onRunDeviceTool(ParsedToolCall("open_app", listOf("YouTube"))) },
            testTag = "quick_tool_youtube"
        )
        CommandPill(
            label = if (memoriesCount > 0) "Yaadein ($memoriesCount)" else "Yaadein",
            icon = Icons.Rounded.Psychology,
            accent = RootxTheme.extended.aiCyan,
            onClick = onOpenMemories,
            testTag = "quick_tool_memories"
        )
    }
}

@Composable
private fun MiniCapabilityTag(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = RootxTheme.extended.aiCyan,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SpeedProfileChip(
    title: String,
    sub: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = RootxTheme.extended.isDark
    val fillBrush = if (selected) {
        Brush.verticalGradient(
            listOf(accent.copy(alpha = 0.16f), accent.copy(alpha = 0.08f))
        )
    } else if (isDark) {
        Brush.verticalGradient(
            listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface)
        )
    } else {
        Brush.verticalGradient(
            listOf(Color.White, Color(0xFFF6F9FF))
        )
    }
    Box(
        modifier = modifier
            .claySurface(
                baseColor = if (selected) accent.copy(alpha = if (isDark) 0.24f else 0.16f) else MaterialTheme.colorScheme.surface,
                cornerRadius = 22.dp,
                depth = if (selected) 3.dp else 6.dp,
                pressed = selected && !isDark,
                isDark = isDark,
                glowColor = if (selected) accent else null
            )
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("speed_profile_${title.lowercase()}")
            .padding(horizontal = 10.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TargetAppCard(
    title: String,
    packageLabel: String,
    icon: ImageVector,
    accent: Color,
    container: Color,
    isInstalled: Boolean,
    isEnabled: Boolean,
    masterEnabled: Boolean,
    sentCount: Int,
    onToggle: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val isDark = RootxTheme.extended.isDark
    val active = masterEnabled && isEnabled
    val borderBrush = if (active) {
        Brush.verticalGradient(listOf(accent.copy(alpha = 0.72f), accent.copy(alpha = 0.30f)))
    } else if (isDark) {
        Brush.verticalGradient(listOf(RootxTheme.extended.cardBorder, RootxTheme.extended.cardBorder))
    } else {
        Brush.verticalGradient(listOf(Color.White, RootxTheme.extended.cardBorder))
    }
    val cardFill = if (active && !isDark) {
        Brush.verticalGradient(listOf(Color.White, container.copy(alpha = 0.48f)))
    } else if (active && isDark) {
        Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surface, container.copy(alpha = 0.25f)))
    } else {
        Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface))
    }

    Column(
        modifier = modifier
            .claySurface(
                baseColor = if (active && !isDark) {
                    container.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surface
                },
                cornerRadius = 28.dp,
                depth = 8.dp,
                isDark = isDark,
                glowColor = if (active) accent else null
            )
            .padding(14.dp)
    ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(container),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Switch(
                    checked = isEnabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag(testTag),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = accent
                    )
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = packageLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isInstalled) accent else MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isInstalled) "Installed" else "Not found",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isInstalled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "$sentCount sent",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val isDark = RootxTheme.extended.isDark
    Row(
        modifier = modifier
            .claySurface(
                baseColor = MaterialTheme.colorScheme.surface,
                cornerRadius = 24.dp,
                depth = 7.dp,
                isDark = isDark
            )
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    container: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val isDark = RootxTheme.extended.isDark
    Row(
        modifier = modifier
            .claySurface(
                baseColor = MaterialTheme.colorScheme.surface,
                cornerRadius = 26.dp,
                depth = 7.dp,
                isDark = isDark
            )
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(container),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
}

@Composable
private fun RecentActivityRow(
    log: MessageLogEntity,
    onClick: () -> Unit
) {
    val isDark = RootxTheme.extended.isDark
    val appType = WhatsAppType.fromStorage(log.appType)
    val status = ReplyStatus.entries.firstOrNull { it.name == log.status } ?: ReplyStatus.THINKING

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .claySurface(
                baseColor = MaterialTheme.colorScheme.surface,
                cornerRadius = 26.dp,
                depth = 7.dp,
                isDark = isDark
            )
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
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
                    Text(
                        text = log.senderName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    AppTypeBadge(appType = appType)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatRelativeTime(log.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = log.incomingText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (log.replyText.isNotBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "AI: ${log.replyText}",
                    style = MaterialTheme.typography.bodySmall,
                    color = RootxTheme.extended.aiCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReplyStatusChip(status = status)
                log.modelUsed?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
}

@Composable
private fun MiniStatusDot(label: String, ok: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(
                    if (ok) RootxTheme.extended.whatsappAccent else RootxTheme.extended.businessAccent
                )
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PowerCommandDeck(
    failedCount: Int,
    vaultFilesCount: Int,
    isBatchRetrying: Boolean,
    onOpenDirectMessage: () -> Unit,
    onOpenSmartTools: () -> Unit,
    onOpenMediaCreator: () -> Unit,
    onOpenFilesVault: () -> Unit,
    onExportAllLogs: () -> Unit,
    onRetryAllFailed: () -> Unit,
    onRebindShield: () -> Unit,
    onOpenPromptInspector: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CommandPill(
            label = "File Studio",
            icon = Icons.Rounded.PictureAsPdf,
            accent = RootxTheme.extended.businessAccent,
            onClick = onOpenMediaCreator,
            testTag = "command_create_pdf_image"
        )
        CommandPill(
            label = if (vaultFilesCount > 0) "Vault ($vaultFilesCount)" else "Files Vault",
            icon = Icons.Rounded.Inventory2,
            accent = RootxTheme.extended.aiCyan,
            onClick = onOpenFilesVault,
            testTag = "command_files_vault"
        )
        CommandPill(
            label = "Send SMS/WA",
            icon = Icons.Rounded.Sms,
            accent = RootxTheme.extended.whatsappAccent,
            onClick = onOpenDirectMessage,
            testTag = "command_send_direct_sms_wa"
        )
        CommandPill(
            label = "AI Tools",
            icon = Icons.Rounded.Widgets,
            accent = RootxTheme.extended.aiCyan,
            onClick = onOpenSmartTools,
            testTag = "command_ai_tools"
        )
        CommandPill(
            label = "Export Logs",
            icon = Icons.Rounded.Share,
            accent = RootxTheme.extended.businessAccent,
            onClick = onExportAllLogs,
            testTag = "command_export_logs"
        )
        CommandPill(
            label = if (failedCount > 0) "Retry ($failedCount)" else "Retry Failed",
            icon = Icons.Rounded.Refresh,
            accent = if (failedCount > 0) RootxTheme.extended.businessAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            isLoading = isBatchRetrying,
            onClick = onRetryAllFailed,
            testTag = "command_retry_failed"
        )
        CommandPill(
            label = "Rebind Shield",
            icon = Icons.Rounded.Shield,
            accent = RootxTheme.extended.whatsappAccent,
            onClick = onRebindShield,
            testTag = "command_rebind_shield"
        )
        CommandPill(
            label = "Prompt View",
            icon = Icons.Rounded.Code,
            accent = RootxTheme.extended.aiCyan,
            onClick = onOpenPromptInspector,
            testTag = "command_prompt_view"
        )
    }
}

@Composable
private fun CommandPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    isLoading: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    val isDark = RootxTheme.extended.isDark
    Row(
        modifier = Modifier
            .claySurface(
                baseColor = MaterialTheme.colorScheme.surface,
                cornerRadius = 999.dp,
                depth = 5.dp,
                isDark = isDark
            )
            .clip(RoundedCornerShape(999.dp))
            .clickable(enabled = !isLoading, onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = accent
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun RealSevenDayAnalyticsCard(stats: DashboardStats) {
    val buckets = if (stats.last7DaysSent.size == 7) stats.last7DaysSent else List(7) { 0 }
    val maxCount = (buckets.maxOrNull() ?: 0).coerceAtLeast(1)
    val total7Days = buckets.sum()
    val dayLabels = remember {
        val fmt = SimpleDateFormat("EEE", Locale.ENGLISH)
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -6)
        List(7) {
            val label = fmt.format(cal.time).take(1)
            cal.add(Calendar.DAY_OF_YEAR, 1)
            label
        }
    }
    val barColor = RootxTheme.extended.aiCyan
    val trackColor = RootxTheme.extended.cardBorder.copy(alpha = 0.55f)
    val todayColor = RootxTheme.extended.whatsappAccent

    RootxSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "7-Day Reply Telemetry",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$total7Days real auto-replies in last 7 days",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (stats.fastestLatencyMs > 0) {
                LiveStatusPill(
                    label = "FAST ${stats.fastestLatencyMs}MS",
                    color = RootxTheme.extended.whatsappAccent
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
        ) {
            val slotWidth = size.width / 7f
            val barWidth = (slotWidth * 0.48f).coerceAtLeast(8f)
            val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
            val baselineH = 6.dp.toPx()

            buckets.forEachIndexed { idx, count ->
                val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                // Subtle baseline track
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = corner
                )
                val filledHeight = if (count > 0) {
                    ((count.toFloat() / maxCount.toFloat()) * (size.height - baselineH)).coerceAtLeast(baselineH) + baselineH
                } else {
                    baselineH
                }
                val top = size.height - filledHeight
                drawRoundRect(
                    color = when {
                        count == 0 -> trackColor
                        idx == 6 -> todayColor
                        else -> barColor
                    },
                    topLeft = Offset(x, top),
                    size = Size(barWidth, filledHeight),
                    cornerRadius = corner
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            dayLabels.forEachIndexed { idx, letter ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = letter,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (idx == 6) todayColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (idx == 6) FontWeight.Bold else FontWeight.Normal
                    )
                    Text(
                        text = buckets[idx].toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MiniCounter("Total Sent", stats.totalSent.toString(), RootxTheme.extended.whatsappAccent)
            MiniCounter("Skipped", stats.totalSkipped.toString(), MaterialTheme.colorScheme.onSurfaceVariant)
            MiniCounter("Failed", stats.totalFailed.toString(), MaterialTheme.colorScheme.error)
            MiniCounter(
                "Fastest",
                if (stats.fastestLatencyMs > 0) "${stats.fastestLatencyMs}ms" else "—",
                RootxTheme.extended.aiCyan
            )
        }
    }
}

@Composable
private fun MiniCounter(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = color,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun PromptInspectorDialog(
    promptText: String,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Code,
                    contentDescription = null,
                    tint = RootxTheme.extended.aiCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Live System Prompt")
            }
        },
        text = {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = RootxTheme.extended.softSurface,
                border = BorderStroke(1.dp, RootxTheme.extended.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
            ) {
                Text(
                    text = promptText,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    clipboard.setText(AnnotatedString(promptText))
                    Toast.makeText(context, "System prompt copied", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.testTag("copy_prompt_inspector_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

