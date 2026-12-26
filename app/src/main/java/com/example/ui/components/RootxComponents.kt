package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ReplyStatus
import com.example.data.WhatsAppType
import com.example.ui.theme.RootxTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RootxSurfaceCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = RootxTheme.extended.cardBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = RootxTheme.extended.isDark
    androidx.compose.foundation.layout.Column(
        modifier = modifier
            .fillMaxWidth()
            .claySurface(
                baseColor = containerColor,
                cornerRadius = 26.dp,
                depth = 7.dp,
                isDark = isDark,
                glowColor = if (isDark && borderColor != RootxTheme.extended.cardBorder) borderColor else null
            )
            .padding(16.dp),
        content = content
    )
}

@Composable
fun AppTypeBadge(
    appType: WhatsAppType,
    modifier: Modifier = Modifier
) {
    val isBusiness = appType == WhatsAppType.WHATSAPP_BUSINESS
    val accent = if (isBusiness) RootxTheme.extended.businessAccent else RootxTheme.extended.whatsappAccent
    val container = if (isBusiness) RootxTheme.extended.businessContainer else RootxTheme.extended.whatsappContainer

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(container)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = appType.shortLabel.uppercase(Locale.getDefault()),
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun LiveStatusPill(
    label: String,
    color: Color,
    pulsing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val pulseAlpha = if (pulsing) {
        val transition = rememberInfiniteTransition(label = "pulse")
        val value by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dotAlpha"
        )
        value
    } else 1f

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .alpha(pulseAlpha)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}

@Composable
fun ReplyStatusChip(
    status: ReplyStatus,
    modifier: Modifier = Modifier
) {
    val (label, color) = when (status) {
        ReplyStatus.SENT -> "SENT" to RootxTheme.extended.whatsappAccent
        ReplyStatus.THINKING -> "THINKING" to RootxTheme.extended.aiCyan
        ReplyStatus.FAILED -> "FAILED" to MaterialTheme.colorScheme.error
        ReplyStatus.SKIPPED -> "SKIPPED" to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}

@Composable
fun SectionTitle(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.layout.Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

fun formatRelativeTime(timestampMs: Long): String {
    val diff = System.currentTimeMillis() - timestampMs
    return when {
        diff < 60_000L -> "now"
        diff < 3_600_000L -> "${diff / 60_000L}m"
        diff < 86_400_000L -> formatClockTime(timestampMs)
        else -> SimpleDateFormat("dd MMM", Locale.ENGLISH).format(Date(timestampMs))
    }
}

fun formatClockTime(timestampMs: Long): String =
    SimpleDateFormat("h:mm a", Locale.ENGLISH)
        .format(Date(timestampMs))
        .replace('\u202F', ' ')
        .replace('\u00A0', ' ')
        .replace(Regex("\\s+"), " ")
        .lowercase(Locale.ENGLISH)
        .trim()

fun avatarInitials(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(2).uppercase(Locale.getDefault())
        else -> "${words[0].first()}${words[1].first()}".uppercase(Locale.getDefault())
    }
}
