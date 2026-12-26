package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.GeminiReplyEngine
import com.example.data.ChatThreadEntity
import com.example.data.MessageLogEntity
import com.example.data.ReplyStatus
import com.example.data.WhatsAppType
import com.example.ui.components.AppTypeBadge
import com.example.ui.components.ReplyStatusChip
import com.example.ui.components.avatarInitials
import com.example.ui.components.formatClockTime
import com.example.ui.theme.RootxTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadDetailScreen(
    thread: ChatThreadEntity,
    messages: List<MessageLogEntity>,
    retryingMessageId: Long?,
    contactNote: String,
    onSaveContactNote: (String) -> Unit,
    onExportThread: () -> Unit,
    onBack: () -> Unit,
    onToggleMute: () -> Unit,
    onDeleteThread: () -> Unit,
    onRetryMessage: (MessageLogEntity) -> Unit,
    onOpenDirectMessage: () -> Unit
) {
    BackHandler { onBack() }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var noteDraft by remember(contactNote) { mutableStateOf(contactNote) }
    val appType = WhatsAppType.fromStorage(thread.appType)
    val title = thread.groupTitle ?: thread.senderName
    val accent = if (appType == WhatsAppType.WHATSAPP_BUSINESS) {
        RootxTheme.extended.businessAccent
    } else {
        RootxTheme.extended.whatsappAccent
    }
    val container = if (appType == WhatsAppType.WHATSAPP_BUSINESS) {
        RootxTheme.extended.businessContainer
    } else {
        RootxTheme.extended.whatsappContainer
    }

    if (showNoteDialog) {
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("AI Brain Note for $title") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Is contact/group ke liye custom instruction likhein (jaise: 'Sirf formal English mein reply karein', 'Ye mera boss hai', 'Price 499 batana').",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it },
                        placeholder = { Text("Custom instruction for this chat...") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contact_note_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveContactNote(noteDraft)
                        showNoteDialog = false
                    },
                    modifier = Modifier.testTag("save_contact_note_button")
                ) {
                    Text("Save Note")
                }
            },
            dismissButton = {
                Row {
                    if (contactNote.isNotBlank()) {
                        TextButton(
                            onClick = {
                                noteDraft = ""
                                onSaveContactNote("")
                                showNoteDialog = false
                            }
                        ) {
                            Text("Clear", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { showNoteDialog = false }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete chat history?") },
            text = { Text("All saved messages and AI replies for $title will be removed from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteThread()
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val isDark = RootxTheme.extended.isDark
    val auroraBg = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF0B1626), Color(0xFF070C14)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFF0F6FF), Color(0xFFFFFFFF), Color(0xFFF7FAFF)))
    }

    Scaffold(
        containerColor = Color.Transparent,
        modifier = Modifier
            .fillMaxSize()
            .background(auroraBg),
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (isDark) 0.dp else 4.dp
            ) {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("thread_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_back)
                                )
                            }
                        },
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(container),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = avatarInitials(title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(1.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        AppTypeBadge(appType = appType)
                                        if (thread.isMuted) {
                                            Text(
                                                text = "MUTED",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                        if (contactNote.isNotBlank()) {
                                            Text(
                                                text = "RULE ON",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = RootxTheme.extended.aiCyan
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = onToggleMute,
                                modifier = Modifier.testTag("thread_mute_button")
                            ) {
                                Icon(
                                    imageVector = if (thread.isMuted) Icons.Rounded.NotificationsOff else Icons.Rounded.NotificationsActive,
                                    contentDescription = stringResource(R.string.cd_mute_contact),
                                    tint = if (thread.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { showOverflowMenu = true },
                                    modifier = Modifier.testTag("thread_more_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = "More chat options",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (contactNote.isNotBlank()) "Edit AI Brain Note" else "Add AI Brain Note"
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.EditNote,
                                                contentDescription = null,
                                                tint = RootxTheme.extended.aiCyan
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            noteDraft = contactNote
                                            showNoteDialog = true
                                        },
                                        modifier = Modifier.testTag("thread_note_button")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Send Direct WA / SMS") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Sms,
                                                contentDescription = null,
                                                tint = RootxTheme.extended.whatsappAccent
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            onOpenDirectMessage()
                                        },
                                        modifier = Modifier.testTag("thread_direct_message_button")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Export Chat") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            onExportThread()
                                        },
                                        modifier = Modifier.testTag("thread_export_button")
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "Delete Thread",
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            showDeleteConfirm = true
                                        },
                                        modifier = Modifier.testTag("thread_delete_button")
                                    )
                                }
                            }
                        }
                    )
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = RootxTheme.extended.cardBorder.copy(alpha = if (isDark) 0.5f else 0.7f)
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (thread.isMuted) {
                item(key = "thread_muted_banner") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("thread_muted_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Auto-Reply is OFF for this chat",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onToggleMute,
                                modifier = Modifier.testTag("thread_unmute_banner_button")
                            ) {
                                Text(
                                    text = "Turn ON",
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            if (contactNote.isNotBlank()) {
                item(key = "contact_note_banner") {
                    Surface(
                        onClick = {
                            noteDraft = contactNote
                            showNoteDialog = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = RootxTheme.extended.aiCyanContainer,
                        border = BorderStroke(1.dp, RootxTheme.extended.aiCyan.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = null,
                                tint = RootxTheme.extended.aiCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Custom AI Rule: $contactNote",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            items(messages, key = { it.id }) { log ->
                ConversationExchange(
                    log = log,
                    showSenderLabel = thread.isGroup,
                    isRetrying = retryingMessageId == log.id,
                    onRetry = { onRetryMessage(log) }
                )
            }
        }
    }
}

@Composable
private fun ConversationExchange(
    log: MessageLogEntity,
    showSenderLabel: Boolean,
    isRetrying: Boolean,
    onRetry: () -> Unit
) {
    val status = ReplyStatus.entries.firstOrNull { it.name == log.status } ?: ReplyStatus.THINKING
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Incoming Message Bubble (Left)
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 4.dp,
                    topEnd = 18.dp,
                    bottomEnd = 18.dp,
                    bottomStart = 18.dp
                ),
                color = RootxTheme.extended.incomingBubble,
                shadowElevation = if (RootxTheme.extended.isDark) 0.dp else 3.dp,
                border = BorderStroke(1.dp, RootxTheme.extended.cardBorder),
                modifier = Modifier.widthIn(max = 300.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    if (showSenderLabel) {
                        Text(
                            text = log.senderName,
                            style = MaterialTheme.typography.labelSmall,
                            color = RootxTheme.extended.aiCyan
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                    Text(
                        text = log.incomingText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatClockTime(log.timestamp),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // AI Reply Bubble (Right)
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 4.dp,
                    bottomEnd = 18.dp,
                    bottomStart = 18.dp
                ),
                color = when (status) {
                    ReplyStatus.FAILED -> MaterialTheme.colorScheme.errorContainer
                    ReplyStatus.SKIPPED -> MaterialTheme.colorScheme.surfaceVariant
                    else -> RootxTheme.extended.outgoingBubble
                },
                shadowElevation = if (RootxTheme.extended.isDark) 0.dp else 3.dp,
                border = BorderStroke(
                    1.dp,
                    when (status) {
                        ReplyStatus.FAILED -> MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                        ReplyStatus.SKIPPED -> RootxTheme.extended.cardBorder
                        else -> RootxTheme.extended.whatsappAccent.copy(alpha = 0.35f)
                    }
                ),
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    val displayReply = remember(log.replyText) {
                        GeminiReplyEngine.dedupeTrailingSignatures(log.replyText)
                    }
                    if (displayReply.isNotBlank()) {
                        Text(
                            text = displayReply,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else if (status == ReplyStatus.THINKING) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = RootxTheme.extended.aiCyan
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Generating reply with Gemini...",
                                style = MaterialTheme.typography.bodySmall,
                                color = RootxTheme.extended.aiCyan
                            )
                        }
                    }

                    if (!log.errorMessage.isNullOrBlank()) {
                        if (displayReply.isNotBlank()) Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = log.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (status == ReplyStatus.FAILED) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReplyStatusChip(status = status)
                            log.latencyMs?.let {
                                Text(
                                    text = "${it}ms",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (displayReply.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(displayReply))
                                    Toast.makeText(context, "Reply copied", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.testTag("copy_thread_reply_${log.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy reply",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    log.modelUsed?.takeIf { it.isNotBlank() }?.let { model ->
                        Text(
                            text = model,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 1.dp)
                        )
                    }

                    if (status == ReplyStatus.FAILED || status == ReplyStatus.SKIPPED) {
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(
                            onClick = onRetry,
                            enabled = !isRetrying,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("retry_ai_reply_button")
                        ) {
                            if (isRetrying) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sending...")
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (status == ReplyStatus.SKIPPED) "Send AI Reply Now" else "Retry with Gemini"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
