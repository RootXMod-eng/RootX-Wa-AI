package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ClayOrbBlue
import com.example.ui.theme.ClayOrbCyan
import com.example.ui.theme.ClayOrbSpeakEnd
import com.example.ui.theme.ClayOrbSpeakStart
import com.example.ui.theme.ClayOrbThinkEnd
import com.example.ui.theme.ClayOrbThinkStart
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.RootxTheme

enum class OrbVisualState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

/**
 * Dual-personality flagship 3D Orb:
 * - Light mode (default): Puffy 3D Clay ball (Prompt [11]) with radial pastel gradient,
 *   top-left glossy white specular blob, soft dynamic ground shadow, and real audioLevel squash-and-stretch!
 *   No rotating rings in clay mode.
 * - Dark mode: Glowing JARVIS HUD orb (Prompt [10]) with 3 thin rotating rings and radiant core.
 */
@Composable
fun LivingAiOrb(
    isLive: Boolean,
    isActive: Boolean,
    size: Dp = 186.dp,
    interactive3D: Boolean = true,
    audioLevel: Float = 0f,
    visualState: OrbVisualState = when {
        isActive -> OrbVisualState.SPEAKING
        isLive -> OrbVisualState.LISTENING
        else -> OrbVisualState.IDLE
    },
    modifier: Modifier = Modifier
) {
    val isDark = RootxTheme.extended.isDark

    val targetTopColor = when (visualState) {
        OrbVisualState.IDLE -> if (isDark) Color(0xFF4F78B8) else ClayOrbCyan
        OrbVisualState.LISTENING -> if (isDark) ElectricCyan else ClayOrbCyan
        OrbVisualState.THINKING -> if (isDark) Color(0xFF8B6CFF) else ClayOrbThinkStart
        OrbVisualState.SPEAKING -> if (isDark) Color(0xFF36F0B2) else ClayOrbSpeakStart
    }
    val targetBottomColor = when (visualState) {
        OrbVisualState.IDLE -> if (isDark) Color(0xFF1F3868) else ClayOrbBlue
        OrbVisualState.LISTENING -> if (isDark) Color(0xFF5B8CFF) else ClayOrbBlue
        OrbVisualState.THINKING -> if (isDark) Color(0xFF4D42B8) else ClayOrbThinkEnd
        OrbVisualState.SPEAKING -> if (isDark) Color(0xFF1388A8) else ClayOrbSpeakEnd
    }

    val topColor by animateColorAsState(targetTopColor, tween(350), label = "orbTop")
    val bottomColor by animateColorAsState(targetBottomColor, tween(350), label = "orbBottom")

    var targetTiltX by remember { mutableFloatStateOf(0f) }
    var targetTiltY by remember { mutableFloatStateOf(0f) }
    val animatedTiltX by animateFloatAsState(
        targetValue = targetTiltX,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "tiltX"
    )
    val animatedTiltY by animateFloatAsState(
        targetValue = targetTiltY,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "tiltY"
    )

    val smoothLevel by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "orbAudioLevel"
    )

    val infinite = rememberInfiniteTransition(label = "livingOrbMotion")
    val breathe by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (visualState == OrbVisualState.THINKING) 950 else 2500,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbBreathe"
    )
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (visualState == OrbVisualState.SPEAKING || visualState == OrbVisualState.THINKING) 3200 else 9000,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "hudSpin"
    )

    val dragModifier = if (interactive3D) {
        Modifier.pointerInput(Unit) {
            detectDragGestures(
                onDragEnd = {
                    targetTiltX = 0f
                    targetTiltY = 0f
                },
                onDragCancel = {
                    targetTiltX = 0f
                    targetTiltY = 0f
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    targetTiltY = (targetTiltY + dragAmount.x * 0.25f).coerceIn(-20f, 20f)
                    targetTiltX = (targetTiltX - dragAmount.y * 0.25f).coerceIn(-20f, 20f)
                }
            )
        }
    } else Modifier

    val activePulse = if (isActive) smoothLevel.coerceAtLeast(0.18f + breathe * 0.22f) else smoothLevel
    // Squash & stretch physics driven by live audio level
    val scaleX = 1f + (activePulse * 0.11f) + (breathe * 0.025f)
    val scaleY = 1f - (activePulse * 0.045f) + (activePulse * 0.08f) + (breathe * 0.03f)
    val floatOffsetY = (-4f + breathe * 8f) - (activePulse * 5f)

    Box(
        modifier = modifier
            .size(size)
            .then(dragModifier)
            .graphicsLayer {
                rotationX = animatedTiltX
                rotationY = animatedTiltY
                cameraDistance = 12f * density
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val maxR = this.size.minDimension / 2f

            if (isDark) {
                // Dark HUD Mode (Prompt [10]): glowing cyan orb + 3 thin rotating rings
                val hudR = maxR * (0.58f + activePulse * 0.08f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(topColor.copy(alpha = 0.42f), bottomColor.copy(alpha = 0.12f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = maxR
                    ),
                    radius = maxR,
                    center = Offset(cx, cy)
                )
                rotate(spin, Offset(cx, cy)) {
                    drawArc(
                        color = topColor.copy(alpha = 0.72f),
                        startAngle = 0f,
                        sweepAngle = 120f,
                        useCenter = false,
                        topLeft = Offset(cx - maxR * 0.88f, cy - maxR * 0.88f),
                        size = Size(maxR * 1.76f, maxR * 1.76f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                rotate(-spin * 0.75f, Offset(cx, cy)) {
                    drawArc(
                        color = bottomColor.copy(alpha = 0.65f),
                        startAngle = 40f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(cx - maxR * 0.77f, cy - maxR * 0.77f),
                        size = Size(maxR * 1.54f, maxR * 1.54f),
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                rotate(spin * 1.3f, Offset(cx, cy)) {
                    drawArc(
                        color = Color.White.copy(alpha = 0.4f),
                        startAngle = 210f,
                        sweepAngle = 70f,
                        useCenter = false,
                        topLeft = Offset(cx - maxR * 0.67f, cy - maxR * 0.67f),
                        size = Size(maxR * 1.34f, maxR * 1.34f),
                        style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.92f), topColor, bottomColor),
                        center = Offset(cx - hudR * 0.28f, cy - hudR * 0.28f),
                        radius = hudR * 1.3f
                    ),
                    radius = hudR,
                    center = Offset(cx, cy)
                )
            } else {
                // Light 3D Clay Mode (Prompt [11]): puffy clay ball + soft ground shadow + white specular blob
                val shadowScale = (0.86f + breathe * 0.08f + activePulse * 0.14f)
                // Ground contact shadow that grows/shrinks with the orb
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            bottomColor.copy(alpha = 0.26f),
                            Color(0xFF9FB0D8).copy(alpha = 0.22f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy + maxR * 0.78f),
                        radius = maxR * 0.56f * shadowScale
                    ),
                    topLeft = Offset(cx - maxR * 0.52f * shadowScale, cy + maxR * 0.66f),
                    size = Size(maxR * 1.04f * shadowScale, maxR * 0.24f)
                )

                // Soft pastel outer bloom halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            topColor.copy(alpha = 0.26f + activePulse * 0.16f),
                            bottomColor.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy + floatOffsetY),
                        radius = maxR * 0.95f
                    ),
                    radius = maxR * 0.95f,
                    center = Offset(cx, cy + floatOffsetY)
                )

                val rx = maxR * 0.62f * scaleX
                val ry = maxR * 0.62f * scaleY
                val ballCenter = Offset(cx, cy - maxR * 0.04f + floatOffsetY)

                // Main puffy 3D Clay sphere body
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.55f),
                            topColor,
                            bottomColor,
                            bottomColor.copy(alpha = 0.95f)
                        ),
                        center = Offset(ballCenter.x - rx * 0.34f, ballCenter.y - ry * 0.34f),
                        radius = maxOf(rx, ry) * 1.52f
                    ),
                    topLeft = Offset(ballCenter.x - rx, ballCenter.y - ry),
                    size = Size(rx * 2f, ry * 2f)
                )

                // Soft bottom inner rim bounce light (makes clay look plump & backlit)
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.28f),
                            Color.Transparent
                        ),
                        center = Offset(ballCenter.x + rx * 0.28f, ballCenter.y + ry * 0.58f),
                        radius = rx * 0.68f
                    ),
                    topLeft = Offset(ballCenter.x - rx, ballCenter.y - ry),
                    size = Size(rx * 2f, ry * 2f)
                )

                // Signature top-left glossy white specular clay highlight blob (reacts to 3D drag tilt)
                val glintX = ballCenter.x - rx * 0.36f + (animatedTiltY * 0.7f)
                val glintY = ballCenter.y - ry * 0.38f - (animatedTiltX * 0.7f)
                rotate(degrees = -28f, pivot = Offset(glintX, glintY)) {
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.86f),
                                Color.White.copy(alpha = 0.24f),
                                Color.Transparent
                            ),
                            center = Offset(glintX, glintY),
                            radius = rx * 0.34f
                        ),
                        topLeft = Offset(glintX - rx * 0.28f, glintY - ry * 0.16f),
                        size = Size(rx * 0.56f, ry * 0.32f)
                    )
                }
                // Secondary tiny pinpoint highlight dot
                drawCircle(
                    color = Color.White.copy(alpha = 0.68f),
                    radius = rx * 0.065f,
                    center = Offset(glintX - rx * 0.12f, glintY + ry * 0.24f)
                )
            }
        }
    }
}
