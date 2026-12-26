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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AutoReplySettings
import com.example.data.AutoRuleCodec
import com.example.ui.components.LiveStatusPill
import com.example.ui.components.RootxSurfaceCard
import com.example.ui.theme.RootxTheme
import kotlin.math.roundToInt

/**
 * Voice Studio card for natural Hindi/English Android TextToSpeech read-aloud replies.
 */
@Composable
fun VoiceStudioCard(
    settings: AutoReplySettings,
    isSpeaking: Boolean,
    onSetVoiceReadAloud: (Boolean) -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onSetVoicePitch: (Float) -> Unit,
    onTestVoice: (String) -> Unit,
    onStopVoice: () -> Unit
) {
    var rateSlider by remember(settings.voiceSpeechRate) { mutableFloatStateOf(settings.voiceSpeechRate) }
    var pitchSlider by remember(settings.voicePitch) { mutableFloatStateOf(settings.voicePitch) }

    RootxSurfaceCard(
        borderColor = if (isSpeaking || settings.voiceReadAloudEnabled) {
            RootxTheme.extended.aiCyan.copy(alpha = 0.45f)
        } else {
            RootxTheme.extended.cardBorder
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(RootxTheme.extended.aiCyanContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = RootxTheme.extended.aiCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Voice Studio (TTS Engine)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "AI Lab replies ko Hindi / English mein bolkar sunayega",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Switch(
                checked = settings.voiceReadAloudEnabled,
                onCheckedChange = onSetVoiceReadAloud,
                modifier = Modifier.testTag("voice_read_aloud_switch")
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Speech Speed", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Text("${"%.2f".format(rateSlider)}x", style = MaterialTheme.typography.labelSmall, color = RootxTheme.extended.aiCyan)
        }
        Slider(
            value = rateSlider,
            onValueChange = { rateSlider = (it * 20f).roundToInt() / 20f },
            onValueChangeFinished = { onSetSpeechRate(rateSlider) },
            valueRange = 0.7f..1.5f,
            colors = SliderDefaults.colors(
                thumbColor = RootxTheme.extended.aiCyan,
                activeTrackColor = RootxTheme.extended.aiCyan
            ),
            modifier = Modifier.testTag("voice_speed_slider")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Voice Pitch", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Text("${"%.2f".format(pitchSlider)}x", style = MaterialTheme.typography.labelSmall, color = RootxTheme.extended.aiCyan)
        }
        Slider(
            value = pitchSlider,
            onValueChange = { pitchSlider = (it * 20f).roundToInt() / 20f },
            onValueChangeFinished = { onSetVoicePitch(pitchSlider) },
            valueRange = 0.7f..1.4f,
            colors = SliderDefaults.colors(
                thumbColor = RootxTheme.extended.aiCyan,
                activeTrackColor = RootxTheme.extended.aiCyan
            ),
            modifier = Modifier.testTag("voice_pitch_slider")
        )

        Spacer(modifier = Modifier.height(6.dp))
        OutlinedButton(
            onClick = {
                if (isSpeaking) {
                    onStopVoice()
                } else {
                    onTestVoice("Namaste! Main ${settings.botName} hoon, mujhe ${settings.creatorTeam} ke Developer ${settings.developerName} ne banaya hai.")
                }
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("test_voice_button")
        ) {
            Icon(
                imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (isSpeaking) "Stop Voice" else "Test AI Voice")
        }
    }
}

/**
 * Real Instant Agent Rules card for <10ms keyword replies before Gemini is invoked.
 */
@Composable
fun InstantAutoRulesCard(
    settings: AutoReplySettings,
    onSetAgentRulesEnabled: (Boolean) -> Unit,
    onAddRule: (title: String, triggersCsv: String, replyText: String) -> Unit,
    onToggleRule: (Long, Boolean) -> Unit,
    onDeleteRule: (Long) -> Unit
) {
    val rules = remember(settings.autoRulesJson) { AutoRuleCodec.decode(settings.autoRulesJson) }
    var showAddDialog by remember { mutableStateOf(false) }
    var titleDraft by remember { mutableStateOf("") }
    var triggersDraft by remember { mutableStateOf("") }
    var replyDraft by remember { mutableStateOf("") }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Instant Auto-Rule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                titleDraft = "Price"
                                triggersDraft = "price, rate, cost, kitne ka"
                                replyDraft = "Hamari service ke rate jaane ke liye apna plan batayein, turant detail bhej rahe hain."
                            },
                            label = { Text("Price") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                titleDraft = "Timing"
                                triggersDraft = "timing, open, band, kab"
                                replyDraft = "Hamara timing subah 10 AM se raat 8 PM tak hai."
                            },
                            label = { Text("Timing") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                titleDraft = "Location"
                                triggersDraft = "location, address, kahan"
                                replyDraft = "Aap hamse call ya message par exact location le sakte hain."
                            },
                            label = { Text("Location") }
                        )
                    }
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it },
                        label = { Text("Rule Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = triggersDraft,
                        onValueChange = { triggersDraft = it },
                        label = { Text("Trigger Keywords (comma separated)") },
                        placeholder = { Text("price, rate, cost") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = replyDraft,
                        onValueChange = { replyDraft = it },
                        label = { Text("Instant Reply Message") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (triggersDraft.isNotBlank() && replyDraft.isNotBlank()) {
                            onAddRule(titleDraft, triggersDraft, replyDraft)
                            titleDraft = ""
                            triggersDraft = ""
                            replyDraft = ""
                            showAddDialog = false
                        }
                    },
                    enabled = triggersDraft.isNotBlank() && replyDraft.isNotBlank()
                ) {
                    Text("Save Rule")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    RootxSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(RootxTheme.extended.whatsappContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = RootxTheme.extended.whatsappAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Instant Agent Rules (<10ms)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Keywords match hone par instant jawab, warna Gemini AI",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Switch(
                checked = settings.agentRulesEnabled,
                onCheckedChange = onSetAgentRulesEnabled,
                modifier = Modifier.testTag("agent_rules_switch")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (rules.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = RootxTheme.extended.softSurface,
                border = BorderStroke(1.dp, RootxTheme.extended.cardBorder)
            ) {
                Text(
                    text = "Abhi koi instant rule add nahi hai. Price, Timing ya Location jaise sawalon ke turant jawab ke liye rule jodein.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rules.forEach { rule ->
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
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = rule.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    LiveStatusPill(
                                        label = if (rule.enabled) "ON" else "OFF",
                                        color = if (rule.enabled) RootxTheme.extended.whatsappAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "Triggers: ${rule.triggersCsv}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RootxTheme.extended.aiCyan
                                )
                                Text(
                                    text = rule.replyText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                            Switch(
                                checked = rule.enabled,
                                onCheckedChange = { onToggleRule(rule.id, it) }
                            )
                            IconButton(
                                onClick = { onDeleteRule(rule.id) },
                                modifier = Modifier.testTag("delete_rule_${rule.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete rule",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = { showAddDialog = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_instant_rule_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add Instant Rule")
        }
    }
}
