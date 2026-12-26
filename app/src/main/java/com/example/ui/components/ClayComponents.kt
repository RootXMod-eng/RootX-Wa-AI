package com.example.ui.components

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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ai.ToolCallChipData
import com.example.ai.ToolRunStatus
import com.example.ui.theme.ClayBgBottom
import com.example.ui.theme.ClayBgTop
import com.example.ui.theme.ClayBlobLavender
import com.example.ui.theme.ClayBlobPink
import com.example.ui.theme.ClayBlobSky
import com.example.ui.theme.ClayShadowDark
import com.example.ui.theme.ClayToolGreen
import com.example.ui.theme.ClayToolGreenInk
import com.example.ui.theme.ClayToolRed
import com.example.ui.theme.ClayToolRedInk
import com.example.ui.theme.ClayToolYellow
import com.example.ui.theme.ClayToolYellowInk
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RootxTheme

/**
 * Full-screen atmospheric backdrop:
 * - Light mode (default): Soft 3D Clay pastel gradient (#EEF1FB -> #DCE3F6) with 3 floating translucent orbs
 *   (#F7C9DD pink, #BFE3FF sky blue, #D3C8FF lavender).
 * - Dark mode: Deep JARVIS HUD midnight (#05080F) with subtle cyan radial horizon glow.
 */
@Composable
fun ClayBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = RootxTheme.extended.isDark
    val infinite = rememberInfiniteTransition(label = "clayBackdropDrift")
    val drift by infinite.animateFloat(
        initialValue = -14f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "blobDrift"
    )

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (isDark) {
                drawRect(color = ObsidianBg)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ElectricCyan.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.18f),
                        radius = size.width * 0.9f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF5B8CFF).copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.82f),
                        radius = size.width * 0.72f
                    )
                )
            } else {
                drawRect(
                    brush = Brush.verticalGradient(colors = listOf(ClayBgTop, ClayBgBottom))
                )
                // Soft pastel pink floating sphere (top-left)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ClayBlobPink.copy(alpha = 0.58f), Color.Transparent),
                        center = Offset(size.width * 0.12f + drift, size.height * 0.14f),
                        radius = size.width * 0.62f
                    )
                )
                // Soft pastel sky blue floating sphere (top-right)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ClayBlobSky.copy(alpha = 0.65f), Color.Transparent),
                        center = Offset(size.width * 0.88f - drift * 0.8f, size.height * 0.28f + drift * 0.5f),
                        radius = size.width * 0.66f
                    )
                )
                // Soft pastel lavender floating sphere (bottom-center)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ClayBlobLavender.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(size.width * 0.38f + drift * 0.6f, size.height * 0.84f),
                        radius = size.width * 0.72f
                    )
                )
            }
        }
        content()
    }
}

/**
 * Genuine puffy 3D Claymorphism surface modifier (also adapts cleanly to HUD dark cards):
 * - Outer bottom-right soft depth shadow + outer top-left crisp white rim highlight
 * - Inner bevel top-left specular light + bottom-right soft shade
 * - Automatically inverts when pressed = true for realistic sunken tactile feel!
 */
fun Modifier.claySurface(
    baseColor: Color,
    cornerRadius: Dp = 28.dp,
    depth: Dp = 8.dp,
    pressed: Boolean = false,
    isDark: Boolean = false,
    glowColor: Color? = null
): Modifier = this.drawBehind {
    val r = cornerRadius.toPx()
    val cr = CornerRadius(r, r)
    val d = depth.toPx()

    if (isDark) {
        if (glowColor != null) {
            drawRoundRect(
                color = glowColor.copy(alpha = if (pressed) 0.16f else 0.28f),
                topLeft = Offset(-d * 0.3f, -d * 0.3f),
                size = Size(size.width + d * 0.6f, size.height + d * 0.6f),
                cornerRadius = CornerRadius(r + d * 0.3f, r + d * 0.3f)
            )
        }
        drawRoundRect(
            color = baseColor,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = cr
        )
        drawRoundRect(
            color = (glowColor ?: ElectricCyan).copy(alpha = if (pressed) 0.45f else 0.22f),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = cr,
            style = Stroke(width = 1.2.dp.toPx())
        )
        return@drawBehind
    }

    if (!pressed) {
        // Optional subtle aura glow (e.g. active Start/Stop button)
        if (glowColor != null) {
            drawRoundRect(
                color = glowColor.copy(alpha = 0.32f),
                topLeft = Offset(-d * 0.45f, -d * 0.25f),
                size = Size(size.width + d * 0.9f, size.height + d * 0.9f),
                cornerRadius = CornerRadius(r + d * 0.4f, r + d * 0.4f)
            )
        }
        // Soft bottom-right outer clay shadow
        drawRoundRect(
            color = ClayShadowDark.copy(alpha = 0.42f),
            topLeft = Offset(d * 0.48f, d * 0.68f),
            size = size,
            cornerRadius = cr
        )
        // Outer top-left bright white clay highlight
        drawRoundRect(
            color = Color.White.copy(alpha = 0.85f),
            topLeft = Offset(-d * 0.34f, -d * 0.38f),
            size = size,
            cornerRadius = cr
        )
    }

    // Main puffy body fill with subtle top-left -> bottom-right vertical lighting
    val topLight = if (pressed) {
        Color.Black.copy(alpha = 0.04f)
    } else {
        Color.White.copy(alpha = 0.45f)
    }
    val bottomShade = if (pressed) {
        Color.White.copy(alpha = 0.38f)
    } else {
        ClayShadowDark.copy(alpha = 0.16f)
    }
    drawRoundRect(
        color = baseColor,
        topLeft = Offset.Zero,
        size = size,
        cornerRadius = cr
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(topLight, Color.Transparent, bottomShade),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        ),
        topLeft = Offset.Zero,
        size = size,
        cornerRadius = cr
    )
    // Inner bevel stroke (white specular on raised, muted shade on pressed/sunken)
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = if (pressed) {
                listOf(ClayShadowDark.copy(alpha = 0.55f), Color.White.copy(alpha = 0.85f))
            } else {
                listOf(Color.White.copy(alpha = 0.95f), ClayShadowDark.copy(alpha = 0.28f))
            },
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        ),
        topLeft = Offset(0.8.dp.toPx(), 0.8.dp.toPx()),
        size = Size(size.width - 1.6.dp.toPx(), size.height - 1.6.dp.toPx()),
        cornerRadius = cr,
        style = Stroke(width = 1.6.dp.toPx())
    )
}

/**
 * Tactile circular 3D clay button that sinks smoothly inward on press (Prompt [11]).
 */
@Composable
fun ClayCircleButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp = 58.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    glowColor: Color? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = RootxTheme.extended.isDark
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "clayCircleScale"
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .claySurface(
                baseColor = containerColor,
                cornerRadius = size / 2,
                depth = if (isPressed) 2.dp else 7.dp,
                pressed = isPressed,
                isDark = isDark,
                glowColor = glowColor
            )
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) iconTint else iconTint.copy(alpha = 0.4f),
            modifier = Modifier.size(size * 0.42f)
        )
    }
}

/**
 * Pastel 3D Clay tool execution chip (Prompt [10] & [11]):
 * - Running: warm butter-yellow clay pill with spinner
 * - Success: mint green clay pill with check tick
 * - Failed: rose pink/red clay pill with error icon
 */
@Composable
fun ClayToolChip(
    chip: ToolCallChipData,
    modifier: Modifier = Modifier
) {
    val isDark = RootxTheme.extended.isDark
    val (bg, ink) = when (chip.status) {
        ToolRunStatus.RUNNING -> if (isDark) Color(0xFF362A0D) to Color(0xFFFFD166) else ClayToolYellow to ClayToolYellowInk
        ToolRunStatus.SUCCESS -> if (isDark) Color(0xFF0B3022) to Color(0xFF4CE8A8) else ClayToolGreen to ClayToolGreenInk
        ToolRunStatus.FAILED -> if (isDark) Color(0xFF3B1520) to Color(0xFFFF7A96) else ClayToolRed to ClayToolRedInk
    }

    Row(
        modifier = modifier
            .claySurface(
                baseColor = bg,
                cornerRadius = 999.dp,
                depth = 4.dp,
                isDark = isDark
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        when (chip.status) {
            ToolRunStatus.RUNNING -> CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                color = ink
            )
            ToolRunStatus.SUCCESS -> Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Tool succeeded",
                tint = ink,
                modifier = Modifier.size(15.dp)
            )
            ToolRunStatus.FAILED -> Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = "Tool failed",
                tint = ink,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = "${chip.toolName}: ${chip.summary}",
            style = MaterialTheme.typography.labelSmall,
            color = ink,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
