package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ChatThreadEntity
import com.example.data.ReplyStatus
import com.example.data.WhatsAppType
import com.example.service.SystemStatusHelper
import com.example.ui.components.AppTypeBadge
import com.example.ui.components.ReplyStatusChip
import com.example.ui.components.avatarInitials
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.RootxTheme
import com.example.ui.viewmodel.HistoryFilter

@Composable
fun HistoryScreen(
    threads: List<ChatThreadEntity>,
    activeFilter: HistoryFilter,
    searchQuery: String,
    notificationAccessEnabled: Boolean,
    onFilterChange: (HistoryFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onThreadClick: (String) -> Unit,
    onOpenAiLab: () -> Unit,
    onExportAllLogs: () -> Unit,
    onToggleThreadMute: (contactKey: String, currentlyMuted: Boolean) -> Unit,
    onOpenDirectMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Chat History",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Real WhatsApp & WhatsApp Business AI conversations",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onOpenDirectMessage,
                modifier = Modifier.testTag("history_direct_message_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sms,
                    contentDescription = "Send direct SMS or WhatsApp message",
                    tint = RootxTheme.extended.whatsappAccent
                )
            }
            IconButton(
                onClick = onExportAllLogs,
                modifier = Modifier.testTag("history_export_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Export chat history",
                    tint = RootxTheme.extended.aiCyan
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))

        val isDarkHeader = RootxTheme.extended.isDark
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = if (isDarkHeader) 0.dp else 5.dp,
            border = BorderStroke(
                1.dp,
                if (isDarkHeader) {
                    Brush.verticalGradient(listOf(RootxTheme.extended.cardBorder, RootxTheme.extended.cardBorder))
                } else {
                    Brush.verticalGradient(listOf(Color.White, RootxTheme.extended.cardBorder))
                }
            )
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text("Search contact or message...", style = MaterialTheme.typography.bodyMedium)
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = RootxTheme.extended.aiCyan
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_search)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedBorderColor = RootxTheme.extended.aiCyan.copy(alpha = 0.55f),
                    unfocusedBorderColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HistoryFilter.entries.forEach { filter ->
                val selected = filter == activeFilter
                FilterChip(
                    selected = selected,
                    onClick = { onFilterChange(filter) },
                    label = {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = when (filter) {
                            HistoryFilter.WHATSAPP_BUSINESS -> RootxTheme.extended.businessContainer
                            HistoryFilter.FAILED -> MaterialTheme.colorScheme.errorContainer
                            HistoryFilter.MUTED -> RootxTheme.extended.aiCyanContainer
                            else -> RootxTheme.extended.whatsappContainer
                        },
                        selectedLabelColor = when (filter) {
                            HistoryFilter.WHATSAPP_BUSINESS -> RootxTheme.extended.businessAccent
                            HistoryFilter.FAILED -> MaterialTheme.colorScheme.error
                            HistoryFilter.MUTED -> RootxTheme.extended.aiCyan
                            else -> RootxTheme.extended.whatsappAccent
                        }
                    ),
                    modifier = Modifier.testTag("history_filter_${filter.name.lowercase()}")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (threads.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    val isDark = RootxTheme.extended.isDark
                    val emptyArtRes = if (isDark) {
                        R.drawable.img_empty_chats_1798092611411
                    } else {
                        R.drawable.img_empty_chats_white_1798169136239
                    }
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(id = emptyArtRes)
                    } else null

                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = if (isDark) Color(0xFF0E1724) else Color.White,
                        shadowElevation = if (isDark) 0.dp else 6.dp,
                        border = BorderStroke(
                            1.2.dp,
                            if (isDark) {
                                Brush.verticalGradient(
                                    listOf(RootxTheme.extended.cardBorder, RootxTheme.extended.cardBorder.copy(alpha = 0.4f))
                                )
                            } else {
                                Brush.verticalGradient(
                                    listOf(Color.White, RootxTheme.extended.cardBorder)
                                )
                            }
                        )
                    ) {
                        AsyncImage(
                            model = emptyArtRes,
                            contentDescription = stringResource(R.string.cd_empty_chats),
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(236.dp)
                                .height(174.dp)
                                .clip(RoundedCornerShape(28.dp))
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = if (searchQuery.isNotBlank()) "No matching chats" else "No chat history yet",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (searchQuery.isNotBlank()) {
                            "Try a different contact name or keyword."
                        } else if (!notificationAccessEnabled) {
                            "Enable Notification Access so ROOTX WA AI can read and reply to real WhatsApp & WA Business chats."
                        } else {
                            "When someone messages you on WhatsApp or WA Business, every auto-reply thread will be logged right here."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    if (!notificationAccessEnabled && searchQuery.isBlank()) {
                        Button(
                            onClick = { SystemStatusHelper.openNotificationListenerSettings(context) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("empty_enable_access_button")
                        ) {
                            Text("Enable Notification Access")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    OutlinedButton(
                        onClick = onOpenAiLab,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("empty_open_ai_lab_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Science,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Try Gemini in AI Lab")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(threads, key = { it.contactKey }) { thread ->
                    ThreadCard(
                        thread = thread,
                        onClick = { onThreadClick(thread.contactKey) },
                        onToggleMute = { onToggleThreadMute(thread.contactKey, thread.isMuted) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ThreadCard(
    thread: ChatThreadEntity,
    onClick: () -> Unit,
    onToggleMute: () -> Unit
) {
    val appType = WhatsAppType.fromStorage(thread.appType)
    val isBusiness = appType == WhatsAppType.WHATSAPP_BUSINESS
    val accent = if (isBusiness) RootxTheme.extended.businessAccent else RootxTheme.extended.whatsappAccent
    val container = if (isBusiness) RootxTheme.extended.businessContainer else RootxTheme.extended.whatsappContainer
    val title = thread.groupTitle ?: thread.senderName
    val status = ReplyStatus.entries.firstOrNull { it.name == thread.lastStatus } ?: ReplyStatus.SENT

    val isDark = RootxTheme.extended.isDark
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("thread_item_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (isDark) 0.dp else 5.dp,
        border = BorderStroke(
            1.dp,
            if (isDark) {
                Brush.verticalGradient(listOf(RootxTheme.extended.cardBorder, RootxTheme.extended.cardBorder))
            } else {
                Brush.verticalGradient(listOf(Color.White, RootxTheme.extended.cardBorder))
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(50.dp),
                shape = CircleShape,
                color = container,
                border = BorderStroke(2.dp, accent.copy(alpha = 0.25f)),
                shadowElevation = if (isDark) 0.dp else 2.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (thread.isGroup) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        Text(
                            text = avatarInitials(title),
                            style = MaterialTheme.typography.titleMedium,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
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
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (thread.isMuted) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = "Muted",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatRelativeTime(thread.lastTimestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (thread.lastReplyMessage.isNotBlank()) {
                        "AI: ${thread.lastReplyMessage}"
                    } else {
                        thread.lastIncomingMessage
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppTypeBadge(appType = appType)
                    ReplyStatusChip(status = status)
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "${thread.messageCount} msgs",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier.testTag("thread_mute_toggle_${thread.contactKey}")
            ) {
                Icon(
                    imageVector = if (thread.isMuted) Icons.Rounded.NotificationsOff else Icons.Rounded.NotificationsActive,
                    contentDescription = if (thread.isMuted) "Turn auto-reply ON for this chat" else "Turn auto-reply OFF for this chat",
                    tint = if (thread.isMuted) MaterialTheme.colorScheme.error else RootxTheme.extended.whatsappAccent,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}
