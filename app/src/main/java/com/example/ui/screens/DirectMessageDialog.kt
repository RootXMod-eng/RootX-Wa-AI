package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ai.DirectChannel
import com.example.ai.SmartMediaCreator
import com.example.data.ChatThreadEntity
import com.example.service.ServiceRuntimeState
import com.example.ui.theme.RootxTheme

/**
 * Real Direct Message & SMS Composer ("kisi khas ko sms bhejna"):
 * - Pick any known chat contact (with instant LIVE RemoteInput send if session active!)
 * - Or enter any phone number with country code (e.g. 919876543210)
 * - Draft messages automatically with real Gemini AI
 * - Send via WhatsApp, WA Business, or real Carrier SMS (zero dangerous permissions).
 */
@Composable
fun DirectMessageDialog(
    knownThreads: List<ChatThreadEntity>,
    onSendLiveToThread: (contactKey: String, message: String, onDone: (String?) -> Unit) -> Unit,
    onDraftWithAi: (recipientName: String, hint: String, onDone: (String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    initialThread: ChatThreadEntity? = null
) {
    val context = LocalContext.current
    var channel by remember { mutableStateOf(DirectChannel.WHATSAPP) }
    var selectedThread by remember { mutableStateOf(initialThread) }
    var phoneDraft by remember { mutableStateOf("") }
    var messageDraft by remember { mutableStateOf("") }
    var isDraftingAi by remember { mutableStateOf(false) }
    var isSendingLive by remember { mutableStateOf(false) }

    val hasLiveSession = selectedThread?.let {
        ServiceRuntimeState.replyHandles.containsKey(it.contactKey)
    } == true

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 14.dp,
            border = BorderStroke(1.2.dp, RootxTheme.extended.cardBorder)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(RootxTheme.extended.aiCyanContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sms,
                                contentDescription = null,
                                tint = RootxTheme.extended.aiCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Send Direct Message",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Kisi khas ko WhatsApp ya SMS bhejein",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Channel selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DirectChannel.entries.forEach { ch ->
                        FilterChip(
                            selected = channel == ch,
                            onClick = { channel = ch },
                            label = { Text(ch.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = when (ch) {
                                    DirectChannel.WHATSAPP -> RootxTheme.extended.whatsappContainer
                                    DirectChannel.WHATSAPP_BUSINESS -> RootxTheme.extended.businessContainer
                                    DirectChannel.SMS -> RootxTheme.extended.aiCyanContainer
                                },
                                selectedLabelColor = when (ch) {
                                    DirectChannel.WHATSAPP -> RootxTheme.extended.whatsappAccent
                                    DirectChannel.WHATSAPP_BUSINESS -> RootxTheme.extended.businessAccent
                                    DirectChannel.SMS -> RootxTheme.extended.aiCyan
                                }
                            ),
                            modifier = Modifier.testTag("direct_channel_${ch.name.lowercase()}")
                        )
                    }
                }

                if (knownThreads.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Quick pick recent chat",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        knownThreads.take(10).forEach { thread ->
                            val live = ServiceRuntimeState.replyHandles.containsKey(thread.contactKey)
                            val label = (thread.groupTitle ?: thread.senderName).take(16)
                            FilterChip(
                                selected = selectedThread?.contactKey == thread.contactKey,
                                onClick = {
                                    selectedThread = if (selectedThread?.contactKey == thread.contactKey) null else thread
                                },
                                label = {
                                    Text(
                                        text = if (live) "$label · LIVE" else label,
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = phoneDraft,
                    onValueChange = { phoneDraft = it },
                    label = { Text("Phone number (with country code)") },
                    placeholder = { Text("e.g. 919876543210") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("direct_phone_input")
                )

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = messageDraft,
                    onValueChange = { messageDraft = it },
                    label = { Text("Message (or short hint for AI)") },
                    placeholder = { Text("e.g. Kal 11 baje meeting confirm hai bhai") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("direct_message_input")
                )

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        if (isDraftingAi) return@OutlinedButton
                        val hint = messageDraft.trim().ifBlank { "Friendly hello aur haal chaal puchho" }
                        val recipient = selectedThread?.senderName ?: phoneDraft.ifBlank { "Dost" }
                        isDraftingAi = true
                        onDraftWithAi(recipient, hint) { drafted ->
                            isDraftingAi = false
                            if (drafted.isNotBlank()) {
                                messageDraft = drafted
                            }
                        }
                    },
                    enabled = !isDraftingAi,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("direct_ai_draft_button")
                ) {
                    if (isDraftingAi) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("AI drafting message...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = RootxTheme.extended.aiCyan,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Write Smart Message with AI")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                if (hasLiveSession && selectedThread != null) {
                    val active = selectedThread!!
                    Button(
                        onClick = {
                            val text = messageDraft.trim()
                            if (text.isEmpty()) {
                                Toast.makeText(context, "Write a message first.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            isSendingLive = true
                            onSendLiveToThread(active.contactKey, text) { err ->
                                isSendingLive = false
                                if (err == null) {
                                    Toast.makeText(context, "Sent live to ${active.senderName}!", Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                } else {
                                    Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        enabled = !isSendingLive,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RootxTheme.extended.whatsappAccent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("direct_send_live_button")
                    ) {
                        if (isSendingLive) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Send Instantly to ${active.senderName.take(14)}")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Button(
                    onClick = {
                        val msg = messageDraft.trim()
                        if (msg.isEmpty()) {
                            Toast.makeText(context, "Please enter a message.", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val ok = SmartMediaCreator.openDirectComposer(
                            context = context,
                            channel = channel,
                            phoneNumber = phoneDraft,
                            message = msg
                        )
                        if (ok) onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RootxTheme.extended.aiCyan,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("direct_open_channel_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open & Send via ${channel.label}")
                }
            }
        }
    }
}
