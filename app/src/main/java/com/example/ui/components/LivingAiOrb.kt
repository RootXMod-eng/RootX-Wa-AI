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
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class OrbVisualState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

/**
 * Upgraded Dual-Personality Living 3D AI Orb:
 * - Multi-layered clipped liquid aurora plasma lobes swirling organically inside the sphere
 * - Expanding acoustic sound-ripple rings driven by live mic RMS / TTS audioLevel
 * - Fresnel rim lighting, glossy specular highlight & 3D drag-tilt physics
 * - Supports optional direct tap callback (e.g., toggle Voice Assistant / barge-in)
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
    onTap: (() -> Unit)? = null,
    tapContentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    val isDark = RootxTheme.extended.isDark

    val targetTopColor = when (visualState) {
        OrbVisualState.IDLE -> if (isDark) Color(0xFF5A90E8) else ClayOrbCyan
        OrbVisualState.LISTENING -> if (isDark) ElectricCyan else Color(0xFF39D8FF)
        OrbVisualState.THINKING -> if (isDark) Color(0xFF9F7AFF) else ClayOrbThinkStart
        OrbVisualState.SPEAKING -> if (isDark) Color(0xFF3EF5B8) else ClayOrbSpeakStart
    }
    val targetMidColor = when (visualState) {
        OrbVisualState.IDLE -> if (isDark) Color(0xFF355DA8) else Color(0xFF6DA6FF)
        OrbVisualState.LISTENING -> if (isDark) Color(0xFF3A9BFF) else Color(0xFF4B96FF)
        OrbVisualState.THINKING -> if (isDark) Color(0xFF7B5CFA) else Color(0xFF9A7BFF)
        OrbVisualState.SPEAKING -> if (isDark) Color(0xFF1EC8D8) else Color(0xFF28D6B4)
    }
    val targetBottomColor = when (visualState) {
        OrbVisualState.IDLE -> if (isDark) Color(0xFF1B315E) else ClayOrbBlue
        OrbVisualState.LISTENING -> if (isDark) Color(0xFF5B72FF) else Color(0xFF4F6BFF)
        OrbVisualState.THINKING -> if (isDark) Color(0xFF4A36B8) else ClayOrbThinkEnd
        OrbVisualState.SPEAKING -> if (isDark) Color(0xFF1079A4) else ClayOrbSpeakEnd
    }
    val targetAccentColor = when (visualState) {
        OrbVisualState.IDLE -> if (isDark) Color(0xFF8EC5FF) else Color(0xFFD6B9FF)
        OrbVisualState.LISTENING -> if (isDark) Color(0xFF9CFFFF) else Color(0xFFA8E9FF)
        OrbVisualState.THINKING -> if (isDark) Color(0xFFFF8CEB) else Color(0xFFF6B7E8)
        OrbVisualState.SPEAKING -> if (isDark) Color(0xFFA6FFE0) else Color(0xFF9DF7D6)
    }

    val topColor by animateColorAsState(targetTopColor, tween(380), label = "orbTop")
    val midColor by animateColorAsState(targetMidColor, tween(380), label = "orbMid")
    val bottomColor by animateColorAsState(targetBottomColor, tween(380), label = "orbBottom")
    val accentColor by animateColorAsState(targetAccentColor, tween(380), label = "orbAccent")

    var targetTiltX by remember { mutableFloatStateOf(0f) }
    var targetTiltY by remember { mutableFloatStateOf(0f) }
    var isPressed by remember { mutableFloatStateOf(1f) }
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
    val pressScale by animateFloatAsState(
        targetValue = isPressed,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "pressScale"
    )

    val smoothLevel by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "orbAudioLevel"
    )

    val infinite = rememberInfiniteTransition(label = "livingOrbMotion")
    val breathe by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (visualState) {
                    OrbVisualState.THINKING -> 900
                    OrbVisualState.SPEAKING -> 1300
                    OrbVisualState.LISTENING -> 1700
                    OrbVisualState.IDLE -> 2600
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbBreathe"
    )
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (visualState) {
                    OrbVisualState.THINKING -> 2600
                    OrbVisualState.SPEAKING -> 3400
                    OrbVisualState.LISTENING -> 4800
                    OrbVisualState.IDLE -> 7600
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbSwirlPhase"
    )
    val ripple by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (visualState) {
                    OrbVisualState.SPEAKING -> 1400
                    OrbVisualState.LISTENING -> 1900
                    OrbVisualState.THINKING -> 1600
                    OrbVisualState.IDLE -> 3200
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbRipple"
    )
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (visualState) {
                    OrbVisualState.THINKING -> 2800
                    OrbVisualState.SPEAKING -> 3600
                    OrbVisualState.LISTENING -> 5800
                    OrbVisualState.IDLE -> 10500
                },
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
                    targetTiltY = (targetTiltY + dragAmount.x * 0.25f).coerceIn(-22f, 22f)
                    targetTiltX = (targetTiltX - dragAmount.y * 0.25f).coerceIn(-22f, 22f)
                }
            )
        }
    } else Modifier

    val tapModifier = if (onTap != null) {
        Modifier
            .semantics {
                role = Role.Button
                if (tapContentDescription != null) {
                    contentDescription = tapContentDescription
                }
            }
            .pointerInput(onTap) {
                detectTapGestures(
                    onPress = {
                        isPressed = 0.93f
                        tryAwaitRelease()
                        isPressed = 1f
                    },
                    onTap = { onTap() }
                )
            }
    } else Modifier

    val activePulse = when {
        isActive -> smoothLevel.coerceAtLeast(0.18f + breathe * 0.20f)
        visualState == OrbVisualState.LISTENING -> smoothLevel.coerceAtLeast(0.08f + breathe * 0.10f)
        else -> smoothLevel * 0.5f
    }

    val orbScaleX = 1f + (activePulse * 0.10f) + (breathe * 0.025f)
    val orbScaleY = 1f + (activePulse * 0.065f) + (breathe * 0.028f)
    val floatOffsetY = (-3.5f + breathe * 7f) - (activePulse * 4.5f)
    val clipPath = remember { Path() }
    val showRipples = visualState != OrbVisualState.IDLE || smoothLevel > 0.08f

    Box(
        modifier = modifier
            .size(size)
            .then(tapModifier)
            .then(dragModifier)
            .graphicsLayer {
                rotationX = animatedTiltX
                rotationY = animatedTiltY
                scaleX = pressScale
                scaleY = pressScale
                cameraDistance = 12f * density
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val maxR = this.size.minDimension / 2f
            val orbCenter = Offset(cx, cy - (if (isDark) 0f else maxR * 0.03f) + floatOffsetY)
            val rx = maxR * (if (isDark) 0.58f else 0.60f) * orbScaleX
            val ry = maxR * (if (isDark) 0.58f else 0.60f) * orbScaleY

            // Expanding dual acoustic sound-ripple waves (live mic / TTS energy)
            if (showRipples) {
                val baseRippleBoost = 0.72f + activePulse * 0.22f
                listOf(ripple, (ripple + 0.5f) % 1f).forEach { progress ->
                    val rr = maxR * (0.58f + progress * 0.40f)
                    val alpha = ((1f - progress) * (0.36f + activePulse * 0.26f) * baseRippleBoost)
                        .coerceIn(0f, 0.58f)
                    drawCircle(
                        color = (if (isDark) topColor else midColor).copy(alpha = alpha),
                        radius = rr,
                        center = orbCenter,
                        style = Stroke(width = ((1f - progress) * 2.8.dp.toPx() + 0.8.dp.toPx()))
                    )
                }
            }

            // Ground contact shadow in Light mode
            if (!isDark) {
                val shadowScale = (0.86f + breathe * 0.08f + activePulse * 0.14f)
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            bottomColor.copy(alpha = 0.28f),
                            Color(0xFF9FB0D8).copy(alpha = 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy + maxR * 0.77f),
                        radius = maxR * 0.56f * shadowScale
                    ),
                    topLeft = Offset(cx - maxR * 0.52f * shadowScale, cy + maxR * 0.65f),
                    size = Size(maxR * 1.04f * shadowScale, maxR * 0.23f)
                )
            }

            // Soft volumetric outer bloom halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        topColor.copy(alpha = (if (isDark) 0.44f else 0.30f) + activePulse * 0.20f),
                        midColor.copy(alpha = (if (isDark) 0.18f else 0.12f) + activePulse * 0.08f),
                        Color.Transparent
                    ),
                    center = orbCenter,
                    radius = maxR * 0.98f
                ),
                radius = maxR * 0.98f,
                center = orbCenter
            )

            // Dark HUD rotating orbital arcs + glowing orbiting dots
            if (isDark) {
                rotate(spin, orbCenter) {
                    val outerR = maxR * 0.86f
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                topColor.copy(alpha = 0.88f),
                                accentColor.copy(alpha = 0.95f),
                                Color.Transparent
                            ),
                            center = orbCenter
                        ),
                        startAngle = 0f,
                        sweepAngle = 155f,
                        useCenter = false,
                        topLeft = Offset(orbCenter.x - outerR, orbCenter.y - outerR),
                        size = Size(outerR * 2f, outerR * 2f),
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                    )
                    // Leading orbiting energy dot
                    val dotRad = (152f * PI / 180f)
                    val dotX = orbCenter.x + cos(dotRad).toFloat() * outerR
                    val dotY = orbCenter.y + sin(dotRad).toFloat() * outerR
                    drawCircle(
                        color = Color.White.copy(alpha = 0.95f),
                        radius = 3.2.dp.toPx(),
                        center = Offset(dotX, dotY)
                    )
                }
                rotate(-spin * 0.72f, orbCenter) {
                    val midR = maxR * 0.76f
                    drawArc(
                        color = midColor.copy(alpha = 0.65f),
                        startAngle = 35f,
                        sweepAngle = 145f,
                        useCenter = false,
                        topLeft = Offset(orbCenter.x - midR, orbCenter.y - midR),
                        size = Size(midR * 2f, midR * 2f),
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                rotate(spin * 1.25f, orbCenter) {
                    val innerR = maxR * 0.67f
                    drawArc(
                        color = Color.White.copy(alpha = 0.42f),
                        startAngle = 210f,
                        sweepAngle = 82f,
                        useCenter = false,
                        topLeft = Offset(orbCenter.x - innerR, orbCenter.y - innerR),
                        size = Size(innerR * 2f, innerR * 2f),
                        style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            } else if (visualState == OrbVisualState.THINKING || visualState == OrbVisualState.SPEAKING) {
                // Delicate translucent pearlescent halo arc in Light Mode when thinking/speaking
                rotate(spin, orbCenter) {
                    val arcR = maxR * 0.77f
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                topColor.copy(alpha = 0.62f),
                                accentColor.copy(alpha = 0.78f),
                                Color.Transparent
                            ),
                            center = orbCenter
                        ),
                        startAngle = 0f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(orbCenter.x - arcR, orbCenter.y - arcR),
                        size = Size(arcR * 2f, arcR * 2f),
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Main 3D sphere body + clipped swirling liquid aurora core
            val orbRect = Rect(
                left = orbCenter.x - rx,
                top = orbCenter.y - ry,
                right = orbCenter.x + rx,
                bottom = orbCenter.y + ry
            )
            clipPath.reset()
            clipPath.addOval(orbRect)

            clipPath(clipPath) {
                // Base volumetric gradient sphere
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.48f else 0.68f),
                            topColor,
                            midColor,
                            bottomColor
                        ),
                        center = Offset(orbCenter.x - rx * 0.30f, orbCenter.y - ry * 0.32f),
                        radius = maxOf(rx, ry) * 1.65f
                    ),
                    topLeft = Offset(orbRect.left, orbRect.top),
                    size = Size(orbRect.width, orbRect.height)
                )

                // Drifting aurora plasma lobe 1
                val p1x = orbCenter.x + sin(phase) * rx * 0.38f
                val p1y = orbCenter.y + cos(phase * 1.15f) * ry * 0.30f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.72f + activePulse * 0.18f),
                            topColor.copy(alpha = 0.25f),
                            Color.Transparent
                        ),
                        center = Offset(p1x, p1y),
                        radius = rx * (0.72f + activePulse * 0.16f)
                    ),
                    radius = rx * (0.72f + activePulse * 0.16f),
                    center = Offset(p1x, p1y)
                )

                // Drifting aurora plasma lobe 2 (counter-orbit)
                val p2x = orbCenter.x + cos(phase + 2.1f) * rx * 0.40f
                val p2y = orbCenter.y + sin(phase * 0.9f + 1.4f) * ry * 0.38f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            bottomColor.copy(alpha = 0.68f),
                            midColor.copy(alpha = 0.32f),
                            Color.Transparent
                        ),
                        center = Offset(p2x, p2y),
                        radius = rx * 0.80f
                    ),
                    radius = rx * 0.80f,
                    center = Offset(p2x, p2y)
                )

                // Drifting luminous core pearl (reacts strongly to voice energy)
                val p3x = orbCenter.x + sin(phase * 1.6f + 4.0f) * rx * 0.20f
                val p3y = orbCenter.y + cos(phase * 1.3f + 2.8f) * ry * 0.18f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = (if (isDark) 0.82f else 0.72f) + activePulse * 0.16f),
                            topColor.copy(alpha = 0.30f),
                            Color.Transparent
                        ),
                        center = Offset(p3x, p3y),
                        radius = rx * (0.44f + activePulse * 0.20f)
                    ),
                    radius = rx * (0.44f + activePulse * 0.20f),
                    center = Offset(p3x, p3y)
                )

                // Swirling translucent silk light wave ribbon inside the sphere
                rotate(degrees = spin * 0.45f, pivot = orbCenter) {
                    drawOval(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.0f),
                                Color.White.copy(alpha = 0.34f + activePulse * 0.16f),
                                accentColor.copy(alpha = 0.22f),
                                Color.Transparent
                            ),
                            start = Offset(orbRect.left, orbCenter.y),
                            end = Offset(orbRect.right, orbCenter.y)
                        ),
                        topLeft = Offset(orbCenter.x - rx * 1.1f, orbCenter.y - ry * 0.26f),
                        size = Size(rx * 2.2f, ry * 0.52f),
                        style = Stroke(width = maxOf(1.6f, rx * 0.09f))
                    )
                }

                // Soft bottom-right inner rim bounce light (gives plump 3D glass/clay volume)
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.36f),
                            Color.Transparent
                        ),
                        center = Offset(orbCenter.x + rx * 0.30f, orbCenter.y + ry * 0.56f),
                        radius = rx * 0.70f
                    ),
                    topLeft = Offset(orbRect.left, orbRect.top),
                    size = Size(orbRect.width, orbRect.height)
                )

                // Signature top-left glossy specular highlight blob (shifts with 3D drag tilt)
                val glintX = orbCenter.x - rx * 0.34f + (animatedTiltY * 0.7f)
                val glintY = orbCenter.y - ry * 0.37f - (animatedTiltX * 0.7f)
                rotate(degrees = -28f, pivot = Offset(glintX, glintY)) {
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.92f),
                                Color.White.copy(alpha = 0.32f),
                                Color.Transparent
                            ),
                            center = Offset(glintX, glintY),
                            radius = rx * 0.36f
                        ),
                        topLeft = Offset(glintX - rx * 0.29f, glintY - ry * 0.16f),
                        size = Size(rx * 0.58f, ry * 0.32f)
                    )
                }
                // Secondary pinpoint sparkle highlight
                drawCircle(
                    color = Color.White.copy(alpha = 0.78f),
                    radius = rx * 0.068f,
                    center = Offset(glintX - rx * 0.12f, glintY + ry * 0.24f)
                )
            }

            // Crisp delicate Fresnel outer rim ring so sphere pops off any surface
            drawOval(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.58f else 0.78f),
                        topColor.copy(alpha = 0.18f),
                        accentColor.copy(alpha = if (isDark) 0.48f else 0.42f)
                    ),
                    start = Offset(orbRect.left, orbRect.top),
                    end = Offset(orbRect.right, orbRect.bottom)
                ),
                topLeft = Offset(orbRect.left, orbRect.top),
                size = Size(orbRect.width, orbRect.height),
                style = Stroke(width = if (isDark) 1.5.dp.toPx() else 1.8.dp.toPx())
            )
        }
    }
}
