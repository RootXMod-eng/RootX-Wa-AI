package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.ClayCircleButton
import com.example.ui.components.LivingAiOrb
import com.example.ui.components.OrbVisualState
import com.example.ui.components.claySurface
import com.example.ui.theme.RootxTheme
import com.example.ui.viewmodel.VoiceAssistantUiState
import com.example.voice.VoiceLanguage
import kotlin.math.abs
import kotlin.math.sin

/**
 * Full-focus Hands-Free Voice Assistant stage:
 * - Giant living 3D AI Orb driven directly by mic RMS & TTS amplitude
 * - Tap the orb to interrupt AI speech (barge-in) or pause/resume continuous listening
 * - Streams live user transcript + latest AI reply without ever needing repeated mic taps
 */
@Composable
fun VoiceAssistantOverlay(
    state: VoiceAssistantUiState,
    isThinking: Boolean,
    isSpeaking: Boolean,
    audioLevel: Float,
    lastAiReply: String?,
    onTapOrb: () -> Unit,
    onCycleLanguage: () -> Unit,
    onToggleMute: () -> Unit,
    onMinimize: () -> Unit,
    onClose: () -> Unit,
    onQuickPrompt: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler { onMinimize() }

    val isDark = RootxTheme.extended.isDark
    val visualState = when {
        isSpeaking -> OrbVisualState.SPEAKING
        isThinking -> OrbVisualState.THINKING
        state.isListening -> OrbVisualState.LISTENING
        else -> OrbVisualState.IDLE
    }

    val statusColor by animateColorAsState(
        targetValue = when (visualState) {
            OrbVisualState.LISTENING -> RootxTheme.extended.aiCyan
            OrbVisualState.THINKING -> Color(0xFF8B6CFF)
            OrbVisualState.SPEAKING -> RootxTheme.extended.whatsappAccent
            OrbVisualState.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(280),
        label = "voiceStatusColor"
    )

    val statusHeadline = when {
        !state.errorMessage.isNullOrBlank() && !state.isListening && !isThinking && !isSpeaking ->
            "Tap orb to retry"
        isSpeaking -> "Bol raha hoon..."
        isThinking -> "Soch raha hoon..."
        state.isListening -> "Sun raha hoon..."
        state.isSessionActive -> "Ready — bolna shuru karein"
        else -> "Voice Assistant Ready"
    }

    val statusSubtext = when {
        !state.errorMessage.isNullOrBlank() -> state.errorMessage
        isSpeaking -> "Bolne ke liye gola par tap karke beech mein rok sakte hain"
        isThinking -> "Gemini aapki baat samajh raha hai..."
        state.isListening -> "Hands-free ON · bolna khatam hote hi apne aap jawab milega"
        else -> "Ek baar tap karein — lagatar sunta rahega"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    if (isDark) {
                        listOf(
                            Color(0xFF060B16),
                            Color(0xFF0A1429),
                            Color(0xFF05080F)
                        )
                    } else {
                        listOf(
                            Color(0xFFEEF3FF),
                            Color(0xFFE1EAFF),
                            Color(0xFFE9EEFC)
                        )
                    }
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Minimize | Hands-Free pill | Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onMinimize,
                    modifier = Modifier.testTag("voice_assistant_minimize_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Minimize to chat",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = if (isDark) 0.18f else 0.12f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = if (state.isSessionActive) "HANDS-FREE LIVE" else "VOICE ASSISTANT",
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("voice_assistant_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Stop & close voice assistant",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.55f))

            // Centerpiece Interactive 3D Voice Orb ("gola")
            LivingAiOrb(
                isLive = state.isListening || state.isSessionActive,
                isActive = isSpeaking || isThinking,
                size = 236.dp,
                interactive3D = true,
                audioLevel = audioLevel,
                visualState = visualState,
                onTap = onTapOrb,
                tapContentDescription = when {
                    isSpeaking -> "Interrupt speaking and listen"
                    state.isListening -> "Pause listening"
                    else -> "Start continuous voice listening"
                },
                modifier = Modifier.testTag("voice_assistant_main_orb")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Animated voice equalizer bar strip
            VoiceWaveEqualizer(
                active = state.isListening || isSpeaking,
                thinking = isThinking,
                audioLevel = audioLevel,
                color = statusColor
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = statusHeadline,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = statusSubtext,
                style = MaterialTheme.typography.bodySmall,
                color = if (!state.errorMessage.isNullOrBlank()) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 310.dp)
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Live User Transcript & Last AI Reply Card
            val displayUserText = state.partialTranscript.ifBlank { state.lastSpokenQuery }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (displayUserText.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .claySurface(
                                baseColor = RootxTheme.extended.outgoingBubble.copy(alpha = if (isDark) 0.85f else 0.92f),
                                cornerRadius = 22.dp,
                                depth = 5.dp,
                                isDark = isDark,
                                glowColor = if (state.partialTranscript.isNotBlank()) RootxTheme.extended.aiCyan else null
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Column {
                            Text(
                                text = if (state.partialTranscript.isNotBlank()) "AAP BOL RAHE HAIN..." else "AAPNE KAHA",
                                style = MaterialTheme.typography.labelSmall,
                                color = RootxTheme.extended.aiCyan,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = displayUserText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (!lastAiReply.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .claySurface(
                                baseColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.88f else 0.94f),
                                cornerRadius = 22.dp,
                                depth = 5.dp,
                                isDark = isDark,
                                glowColor = if (isSpeaking) RootxTheme.extended.whatsappAccent else null
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Column {
                            Text(
                                text = "ROOTX AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = RootxTheme.extended.whatsappAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = lastAiReply,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 8,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // v1.3 Quick Voice Command Chips (1-tap inside Voice Assistant)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(
                    "Time?" to "Abhi exact time aur date kya hai?",
                    "Battery?" to "Mere phone ki battery kitni hai?",
                    "Torch" to "Torch on karo"
                ).forEach { (label, prompt) ->
                    Surface(
                        onClick = { if (!isThinking) onQuickPrompt(prompt) },
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.72f else 0.90f),
                        border = BorderStroke(1.dp, RootxTheme.extended.cardBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("voice_quick_${label.lowercase().trimEnd('?')}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Bottom Tactile Dock: Language Toggle | Big Stop/Resume Button | Mute Auto-Speak
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally)
            ) {
                Surface(
                    onClick = onCycleLanguage,
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, RootxTheme.extended.cardBorder),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("voice_assistant_language_button")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = state.language.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = RootxTheme.extended.aiCyan
                        )
                    }
                }

                ClayCircleButton(
                    icon = when {
                        isSpeaking -> Icons.Rounded.Pause
                        state.isSessionActive -> Icons.Rounded.Stop
                        else -> Icons.Rounded.Mic
                    },
                    contentDescription = when {
                        isSpeaking -> "Stop speaking and listen again"
                        state.isSessionActive -> "Stop hands-free voice assistant"
                        else -> "Start hands-free voice assistant"
                    },
                    size = 72.dp,
                    containerColor = when {
                        isSpeaking -> RootxTheme.extended.whatsappAccent
                        state.isSessionActive -> MaterialTheme.colorScheme.error
                        else -> RootxTheme.extended.aiCyan
                    },
                    iconTint = Color.White,
                    glowColor = when {
                        isSpeaking -> RootxTheme.extended.whatsappAccent
                        state.isSessionActive -> MaterialTheme.colorScheme.error
                        else -> RootxTheme.extended.aiCyan
                    },
                    onClick = if (isSpeaking) onTapOrb else if (state.isSessionActive) onClose else onTapOrb,
                    modifier = Modifier.testTag("voice_assistant_toggle_button")
                )

                ClayCircleButton(
                    icon = if (state.isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    contentDescription = if (state.isMuted) "Unmute voice replies" else "Mute voice replies",
                    size = 54.dp,
                    containerColor = MaterialTheme.colorScheme.surface,
                    iconTint = if (state.isMuted) MaterialTheme.colorScheme.error else RootxTheme.extended.aiCyan,
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("voice_assistant_mute_button")
                )
            }

            Text(
                text = "Band karne ke liye \"band karo\" ya \"stop\" bol sakte hain",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

/**
 * Compact live hands-free strip shown above the chat composer when Voice Assistant is minimized.
 */
@Composable
fun CompactVoiceAssistantStrip(
    state: VoiceAssistantUiState,
    isThinking: Boolean,
    isSpeaking: Boolean,
    audioLevel: Float,
    onExpand: () -> Unit,
    onTapOrb: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = RootxTheme.extended.isDark
    val visualState = when {
        isSpeaking -> OrbVisualState.SPEAKING
        isThinking -> OrbVisualState.THINKING
        state.isListening -> OrbVisualState.LISTENING
        else -> OrbVisualState.IDLE
    }
    val label = when {
        isSpeaking -> "Speaking... (tap orb to interrupt)"
        isThinking -> "Thinking..."
        state.partialTranscript.isNotBlank() -> state.partialTranscript
        state.isListening -> "Hands-free ON · Sun raha hoon..."
        else -> "Voice mode paused"
    }
    val accent = when (visualState) {
        OrbVisualState.SPEAKING -> RootxTheme.extended.whatsappAccent
        OrbVisualState.THINKING -> Color(0xFF8B6CFF)
        OrbVisualState.LISTENING -> RootxTheme.extended.aiCyan
        OrbVisualState.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onExpand,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.92f else 0.96f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("compact_voice_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LivingAiOrb(
                isLive = state.isListening,
                isActive = isSpeaking || isThinking,
                size = 48.dp,
                interactive3D = false,
                audioLevel = audioLevel,
                visualState = visualState,
                onTap = onTapOrb,
                tapContentDescription = "Toggle voice listening"
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Voice Assistant Live",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onStop,
                modifier = Modifier.testTag("compact_voice_stop_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = "Stop hands-free voice assistant",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun VoiceWaveEqualizer(
    active: Boolean,
    thinking: Boolean,
    audioLevel: Float,
    color: Color
) {
    val infinite = rememberInfiniteTransition(label = "voiceEq")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (thinking) 700 else 950),
            repeatMode = RepeatMode.Restart
        ),
        label = "eqPhase"
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(28.dp)
    ) {
        val barCount = 9
        for (i in 0 until barCount) {
            val wave = abs(sin(phase + i * 0.65f))
            val energy = when {
                active -> (audioLevel.coerceAtLeast(0.22f) * (0.45f + 0.55f * wave))
                thinking -> (0.25f + 0.35f * wave)
                else -> 0.14f
            }
            val heightDp = (5f + energy * 22f).dp
            Box(
                modifier = Modifier
                    .width(4.5.dp)
                    .height(heightDp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(color.copy(alpha = if (active || thinking) 0.85f else 0.35f))
            )
        }
    }
}
