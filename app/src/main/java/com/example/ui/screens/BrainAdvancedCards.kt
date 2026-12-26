package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.PromptContextBuilder
import com.example.ai.TIMEZONE_PRESETS
import com.example.data.AutoReplySettings
import com.example.data.ReplyLength
import com.example.service.DeviceDiagnostics
import com.example.service.SystemStatusHelper
import com.example.ui.components.LiveStatusPill
import com.example.ui.components.RootxSurfaceCard
import com.example.ui.components.SectionTitle
import com.example.ui.theme.RootxTheme
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Background Shield card to fix BIND disconnects on swipe-away or screen lock.
 */
@Composable
fun BackgroundShieldCard(
    settings: AutoReplySettings,
    diagnostics: DeviceDiagnostics,
    onSetKeepAliveEnabled: (Boolean) -> Unit,
    onSetAutoStartOnBoot: (Boolean) -> Unit,
    onStartAndRebind: () -> Unit
) {
    val context = LocalContext.current
    val shieldActive = diagnostics.keepAliveRunning

    RootxSurfaceCard(
        borderColor = if (shieldActive && diagnostics.listenerConnected) {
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
                            if (shieldActive) RootxTheme.extended.whatsappContainer
                            else RootxTheme.extended.businessContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (shieldActive) RootxTheme.extended.whatsappAccent else RootxTheme.extended.businessAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Background Shield (No-BIND Fix)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Phone lock ya side se hatane par bhi active rakhe",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            LiveStatusPill(
                label = if (shieldActive) "ON" else "OFF",
                color = if (shieldActive) RootxTheme.extended.whatsappAccent else RootxTheme.extended.businessAccent,
                pulsing = shieldActive
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Keep-Alive Foreground Shield",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "60s auto-reconnect watchdog + swipe recovery",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = settings.keepAliveEnabled,
                onCheckedChange = onSetKeepAliveEnabled,
                modifier = Modifier.testTag("keep_alive_shield_switch")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Auto-Start on Phone Reboot",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Restart ke baad Shield & Listener apne aap ON",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = settings.autoStartOnBoot,
                onCheckedChange = onSetAutoStartOnBoot,
                modifier = Modifier.testTag("auto_start_boot_switch")
            )
        }

        if (diagnostics.oemProtectionTip.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, RootxTheme.extended.cardBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "${diagnostics.oemManufacturer.ifBlank { "Phone" }} Swipe-Lock Tip",
                        style = MaterialTheme.typography.labelLarge,
                        color = RootxTheme.extended.aiCyan
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = diagnostics.oemProtectionTip,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onStartAndRebind,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("shield_reconnect_button")
            ) {
                Text("Start & Rebind")
            }
            OutlinedButton(
                onClick = { SystemStatusHelper.openAppDetailsSettings(context) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("open_app_info_button")
            ) {
                Text("App Info")
            }
        }
    }
}

/**
 * Live Date, Day, Month, Year & Time Awareness card with timezone & 12h/24h controls.
 */
@Composable
fun LiveDateTimeCard(
    settings: AutoReplySettings,
    onSetDateTimeAwareness: (Boolean) -> Unit,
    onSetUse24HourFormat: (Boolean) -> Unit,
    onSetTimezoneId: (String) -> Unit
) {
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    val snap = PromptContextBuilder.currentTimeSnapshot(
        timezoneId = settings.timezoneId,
        use24Hour = settings.use24HourFormat,
        nowMillis = nowMs
    )

    RootxSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(RootxTheme.extended.aiCyanContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = RootxTheme.extended.aiCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Live Date, Day & Year",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "AI ko aaj ki date, din, saal aur exact time pata rahega",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Switch(
                checked = settings.dateTimeAwarenessEnabled,
                onCheckedChange = onSetDateTimeAwareness,
                modifier = Modifier.testTag("datetime_awareness_switch")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = RootxTheme.extended.aiCyanContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, RootxTheme.extended.aiCyan.copy(alpha = 0.35f))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "${snap.dayOfWeek} (${snap.dayHindi})",
                    style = MaterialTheme.typography.titleSmall,
                    color = RootxTheme.extended.aiCyan,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${snap.fullDateLine} · ${snap.formattedTime}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${snap.daypart} · ${snap.timezoneLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "24-Hour Clock Format",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Switch(
                checked = settings.use24HourFormat,
                onCheckedChange = onSetUse24HourFormat,
                modifier = Modifier.testTag("clock_24h_switch")
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Timezone",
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
            TIMEZONE_PRESETS.forEach { preset ->
                FilterChip(
                    selected = settings.timezoneId == preset.id,
                    onClick = { onSetTimezoneId(preset.id) },
                    label = { Text(preset.label, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RootxTheme.extended.aiCyanContainer,
                        selectedLabelColor = RootxTheme.extended.aiCyan
                    ),
                    modifier = Modifier.testTag("timezone_chip_${preset.id.ifBlank { "auto" }}")
                )
            }
        }
    }
}

/**
 * Locked Official Identity & Creator Card — permanently locked to ROOTX WA AI / RootXMod team / PRANAV PATEL.
 * Cannot be edited or renamed inside the app.
 */
@Composable
fun IdentityCreatorCard(
    settings: AutoReplySettings,
    @Suppress("UNUSED_PARAMETER") onSaveIdentity: (botName: String, creatorTeam: String, developerName: String, creatorBio: String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onResetDefaults: () -> Unit
) {
    RootxSurfaceCard(
        borderColor = RootxTheme.extended.whatsappAccent.copy(alpha = 0.4f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(RootxTheme.extended.whatsappContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Badge,
                        contentDescription = null,
                        tint = RootxTheme.extended.whatsappAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Official Identity",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Permanently locked · Cannot be modified",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            LiveStatusPill(
                label = "LOCKED",
                color = RootxTheme.extended.whatsappAccent
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        LockedIdentityRow(label = "App Name", value = settings.botName)
        Spacer(modifier = Modifier.height(8.dp))
        LockedIdentityRow(label = "Creator Team", value = settings.creatorTeam)
        Spacer(modifier = Modifier.height(8.dp))
        LockedIdentityRow(label = "Developer Name", value = settings.developerName)
        Spacer(modifier = Modifier.height(8.dp))
        LockedIdentityRow(label = "Verified Bio", value = settings.creatorBio)
    }
}

@Composable
private fun LockedIdentityRow(label: String, value: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = RootxTheme.extended.softSurface,
        border = BorderStroke(1.dp, RootxTheme.extended.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Locked",
                tint = RootxTheme.extended.whatsappAccent.copy(alpha = 0.8f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Advanced AI Tuning (Temperature slider, Reply Length, Active Hours Schedule, Keyword Skip Filter).
 */
@Composable
fun AdvancedTuningAndScheduleCard(
    settings: AutoReplySettings,
    onSetTemperature: (Float) -> Unit,
    onSetReplyLength: (ReplyLength) -> Unit,
    onSetScheduleEnabled: (Boolean) -> Unit,
    onSetScheduleStartHour: (Int) -> Unit,
    onSetScheduleEndHour: (Int) -> Unit,
    onSetIgnoredKeywords: (String) -> Unit
) {
    var tempSlider by remember(settings.temperature) { mutableFloatStateOf(settings.temperature) }
    var keywordDraft by remember(settings.ignoredKeywords) { mutableStateOf(settings.ignoredKeywords) }
    var keywordsSaved by remember { mutableStateOf(false) }

    val tempLabel = when {
        tempSlider <= 0.35f -> "Precise"
        tempSlider <= 0.72f -> "Balanced"
        else -> "Creative"
    }

    RootxSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(RootxTheme.extended.businessContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = RootxTheme.extended.businessAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            SectionTitle(
                title = "Advanced AI Tuning & Schedule",
                subtitle = "Creativity, reply length, active hours & keyword filter"
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Creativity (Temperature)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${"%.2f".format(tempSlider)} · $tempLabel",
                style = MaterialTheme.typography.labelSmall,
                color = RootxTheme.extended.aiCyan
            )
        }
        Slider(
            value = tempSlider,
            onValueChange = { tempSlider = (it * 20f).roundToInt() / 20f },
            onValueChangeFinished = { onSetTemperature(tempSlider) },
            valueRange = 0.1f..1.0f,
            colors = SliderDefaults.colors(
                thumbColor = RootxTheme.extended.whatsappAccent,
                activeTrackColor = RootxTheme.extended.whatsappAccent
            ),
            modifier = Modifier.testTag("temperature_slider")
        )

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Reply Length",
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
            ReplyLength.entries.forEach { len ->
                FilterChip(
                    selected = settings.replyLength == len,
                    onClick = { onSetReplyLength(len) },
                    label = { Text("${len.label} (${len.description})", maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RootxTheme.extended.whatsappContainer,
                        selectedLabelColor = RootxTheme.extended.whatsappAccent
                    ),
                    modifier = Modifier.testTag("reply_length_chip_${len.name.lowercase()}")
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
                    text = "Custom Active Hours Schedule",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (settings.scheduleEnabled) {
                        val s = PromptContextBuilder.formatHourLabel(settings.scheduleStartHour, settings.use24HourFormat)
                        val e = PromptContextBuilder.formatHourLabel(settings.scheduleEndHour, settings.use24HourFormat)
                        "Active only between $s and $e"
                    } else {
                        "OFF = Replies 24×7 non-stop"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = settings.scheduleEnabled,
                onCheckedChange = onSetScheduleEnabled,
                modifier = Modifier.testTag("schedule_enabled_switch")
            )
        }

        if (settings.scheduleEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HourStepper(
                    label = "Start Hour",
                    hour = settings.scheduleStartHour,
                    use24Hour = settings.use24HourFormat,
                    onChange = onSetScheduleStartHour,
                    testTagPrefix = "schedule_start",
                    modifier = Modifier.weight(1f)
                )
                HourStepper(
                    label = "End Hour",
                    hour = settings.scheduleEndHour,
                    use24Hour = settings.use24HourFormat,
                    onChange = onSetScheduleEndHour,
                    testTagPrefix = "schedule_end",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.FilterAlt,
                contentDescription = null,
                tint = RootxTheme.extended.businessAccent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Smart Skip Keywords (OTP / Private)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = keywordDraft,
            onValueChange = { keywordDraft = it; keywordsSaved = false },
            label = { Text("Comma-separated skip words") },
            placeholder = { Text("otp, verification code, password") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ignored_keywords_input")
        )
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedButton(
            onClick = {
                onSetIgnoredKeywords(keywordDraft)
                keywordsSaved = true
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("save_keywords_button")
        ) {
            Text(if (keywordsSaved) "Skip Keywords Saved" else "Save Skip Keywords")
        }
    }
}

@Composable
private fun HourStepper(
    label: String,
    hour: Int,
    use24Hour: Boolean,
    onChange: (Int) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, RootxTheme.extended.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                IconButton(
                    onClick = { onChange((hour + 23) % 24) },
                    modifier = Modifier.testTag("${testTagPrefix}_minus")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Decrease $label",
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = PromptContextBuilder.formatHourLabel(hour, use24Hour),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = { onChange((hour + 1) % 24) },
                    modifier = Modifier.testTag("${testTagPrefix}_plus")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Increase $label",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
