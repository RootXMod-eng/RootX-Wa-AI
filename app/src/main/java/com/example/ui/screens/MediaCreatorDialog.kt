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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.CodeFileGenerator
import com.example.ai.PosterStyle
import com.example.ai.SmartMediaCreator
import com.example.ai.WebMediaFinder
import com.example.data.WhatsAppType
import com.example.ui.theme.RootxTheme
import kotlinx.coroutines.launch

private enum class CreatorKind(val label: String) {
    PDF("Real A4 PDF"),
    POSTER_PNG("Real Image PNG"),
    CODE_FILE("Code / File")
}

private enum class ShareTarget(val label: String, val pkg: String?) {
    WHATSAPP("WhatsApp", WhatsAppType.WHATSAPP.packageName),
    WA_BIZ("WA Business", WhatsAppType.WHATSAPP_BUSINESS.packageName),
    ALL("All Apps", null)
}

/**
 * Universal Real On-Device File Studio:
 * - Tab 1: Real multi-page A4 PDF (StaticLayout for Hindi/Devanagari/Urdu/Emojis)
 * - Tab 2: Real 1080x1350 studio PNG card
 * - Tab 3: Real code/doc files (.py, .html, .css, .java, .js, .ts, .kt, .json, .xml, .sql, .csv, .md, .txt)
 * - AI Auto-Write powered by real Gemini + Save to Downloads + direct send to WA / WA Biz
 */
@Composable
fun MediaCreatorDialog(
    onGenerateWithAi: (topic: String, isPdf: Boolean, onDone: (String) -> Unit) -> Unit,
    onGenerateCodeWithAi: (fileName: String, topic: String, onDone: (String) -> Unit) -> Unit,
    onFileCreated: () -> Unit = {},
    onDismiss: () -> Unit,
    initialTitle: String = "",
    initialBody: String = ""
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var kind by remember { mutableStateOf(CreatorKind.PDF) }
    var shareTarget by remember { mutableStateOf(ShareTarget.WHATSAPP) }
    var posterStyle by remember { mutableStateOf(PosterStyle.PURE_WHITE) }
    var codeExt by remember { mutableStateOf("py") }
    var titleDraft by remember { mutableStateOf(initialTitle) }
    var bodyDraft by remember { mutableStateOf(initialBody) }
    var isAiWriting by remember { mutableStateOf(false) }
    var isBuilding by remember { mutableStateOf(false) }

    val resolvedFileName = remember(titleDraft, codeExt) {
        val rawStem = titleDraft.trim().substringBeforeLast('.').ifBlank { "rootx_script" }
        CodeFileGenerator.sanitizeFileName("$rawStem.$codeExt", "rootx_script.$codeExt")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 14.dp,
            border = BorderStroke(1.2.dp, RootxTheme.extended.cardBorder)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    when (kind) {
                                        CreatorKind.PDF -> RootxTheme.extended.businessContainer
                                        CreatorKind.POSTER_PNG -> RootxTheme.extended.aiCyanContainer
                                        CreatorKind.CODE_FILE -> fileBadgeColor(codeExt).copy(alpha = 0.14f)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when (kind) {
                                    CreatorKind.PDF -> Icons.Rounded.PictureAsPdf
                                    CreatorKind.POSTER_PNG -> Icons.Rounded.Image
                                    CreatorKind.CODE_FILE -> Icons.Rounded.Code
                                },
                                contentDescription = null,
                                tint = when (kind) {
                                    CreatorKind.PDF -> RootxTheme.extended.businessAccent
                                    CreatorKind.POSTER_PNG -> RootxTheme.extended.aiCyan
                                    CreatorKind.CODE_FILE -> fileBadgeColor(codeExt)
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Universal File Studio",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "PDF · PNG · .py · .html · .css · .java & more",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("media_creator_close_button")
                    ) {
                        Icon(imageVector = Icons.Rounded.Close, contentDescription = "Close creator")
                    }
                }

                // Format chips: Real A4 PDF / Real Image PNG / Code & File
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CreatorKind.entries.forEach { option ->
                        val selected = kind == option
                        FilterChip(
                            selected = selected,
                            onClick = { kind = option },
                            leadingIcon = {
                                Icon(
                                    imageVector = when (option) {
                                        CreatorKind.PDF -> Icons.Rounded.PictureAsPdf
                                        CreatorKind.POSTER_PNG -> Icons.Rounded.Image
                                        CreatorKind.CODE_FILE -> Icons.Rounded.Code
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RootxTheme.extended.aiCyanContainer,
                                selectedLabelColor = RootxTheme.extended.aiCyan,
                                selectedLeadingIconColor = RootxTheme.extended.aiCyan
                            ),
                            modifier = Modifier.testTag("creator_kind_${option.name.lowercase()}")
                        )
                    }
                }

                if (kind == CreatorKind.CODE_FILE) {
                    Text(
                        text = "Select File Extension",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CodeFileGenerator.SUPPORTED_CODE_EXTENSIONS.forEach { ext ->
                            val selected = codeExt == ext
                            val badge = fileBadgeColor(ext)
                            FilterChip(
                                selected = selected,
                                onClick = { codeExt = ext },
                                label = { Text(".$ext", fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = badge.copy(alpha = 0.16f),
                                    selectedLabelColor = badge
                                ),
                                modifier = Modifier.testTag("creator_ext_$ext")
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    label = {
                        Text(
                            when (kind) {
                                CreatorKind.PDF -> "PDF Title / Topic"
                                CreatorKind.POSTER_PNG -> "Image Heading / Topic"
                                CreatorKind.CODE_FILE -> "File Name / What to Build ($resolvedFileName)"
                            }
                        )
                    },
                    placeholder = {
                        Text(
                            when (kind) {
                                CreatorKind.CODE_FILE -> "e.g. calculator, login_page, StudentApp..."
                                else -> "e.g. Price List, Study Notes, Birthday Wish..."
                            }
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("creator_title_input")
                )

                OutlinedButton(
                    onClick = {
                        val topic = titleDraft.trim()
                        if (topic.isEmpty()) {
                            Toast.makeText(context, "Pehle upar Topic / Name likhein!", Toast.LENGTH_SHORT).show()
                            return@OutlinedButton
                        }
                        isAiWriting = true
                        if (kind == CreatorKind.CODE_FILE) {
                            onGenerateCodeWithAi(resolvedFileName, topic) { generated ->
                                isAiWriting = false
                                if (generated.isNotBlank()) bodyDraft = generated
                            }
                        } else {
                            onGenerateWithAi(topic, kind == CreatorKind.PDF) { generated ->
                                isAiWriting = false
                                if (generated.isNotBlank()) bodyDraft = generated
                            }
                        }
                    },
                    enabled = !isAiWriting && !isBuilding,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("creator_ai_write_button")
                ) {
                    if (isAiWriting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Writing with Gemini AI...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = RootxTheme.extended.aiCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (kind == CreatorKind.CODE_FILE) "Auto-Write .$codeExt with AI"
                            else "Auto-Write Content with AI"
                        )
                    }
                }

                OutlinedTextField(
                    value = bodyDraft,
                    onValueChange = { bodyDraft = it },
                    label = {
                        Text(
                            if (kind == CreatorKind.CODE_FILE) "Real Source Code / File Content"
                            else "Content (Hindi / Hinglish / English)"
                        )
                    },
                    placeholder = {
                        Text(
                            if (kind == CreatorKind.CODE_FILE) "Paste code or tap Auto-Write above..."
                            else "Write text here or tap Auto-Write above..."
                        )
                    },
                    textStyle = if (kind == CreatorKind.CODE_FILE) {
                        MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    minLines = 5,
                    maxLines = 8,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("creator_body_input")
                )

                if (kind == CreatorKind.POSTER_PNG) {
                    Text("Card Style", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PosterStyle.entries.forEach { style ->
                            val selected = posterStyle == style
                            Surface(
                                onClick = { posterStyle = style },
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Transparent,
                                border = BorderStroke(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) RootxTheme.extended.aiCyan else RootxTheme.extended.cardBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .background(Brush.verticalGradient(listOf(Color(style.bgTop), Color(style.bgBottom))))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(style.accentColor))
                                    )
                                    Text(
                                        text = style.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(style.textColor),
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                Text("Send Directly To", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShareTarget.entries.forEach { t ->
                        FilterChip(
                            selected = shareTarget == t,
                            onClick = { shareTarget = t },
                            label = { Text(t.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                // Action Row: Build & Send + Save to Downloads
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val finalTitle = titleDraft.trim().ifBlank { "ROOTX WA AI Document" }
                            val finalBody = bodyDraft.trim()
                            if (finalBody.isEmpty()) {
                                Toast.makeText(context, "Pehle content likhein ya AI se likhwayein!", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            isBuilding = true
                            scope.launch {
                                val ok = when (kind) {
                                    CreatorKind.PDF -> WebMediaFinder.createAndSharePdf(
                                        context = context,
                                        title = finalTitle,
                                        contentText = finalBody,
                                        targetPackage = shareTarget.pkg
                                    )
                                    CreatorKind.POSTER_PNG -> SmartMediaCreator.createAndSharePosterPng(
                                        context = context,
                                        title = finalTitle,
                                        body = finalBody,
                                        style = posterStyle,
                                        targetPackage = shareTarget.pkg
                                    )
                                    CreatorKind.CODE_FILE -> {
                                        val item = CodeFileGenerator.writeFileToCache(context, resolvedFileName, finalBody)
                                        if (item != null) {
                                            WebMediaFinder.shareFileWithGrant(
                                                context = context,
                                                file = item.file,
                                                mimeType = item.mimeType,
                                                caption = item.displayName,
                                                subject = item.displayName,
                                                chooserTitle = "Send ${item.displayName}",
                                                targetPackage = shareTarget.pkg
                                            )
                                        } else false
                                    }
                                }
                                isBuilding = false
                                onFileCreated()
                                if (ok) onDismiss()
                            }
                        },
                        enabled = !isBuilding && !isAiWriting,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when (kind) {
                                CreatorKind.PDF -> RootxTheme.extended.businessAccent
                                CreatorKind.POSTER_PNG -> RootxTheme.extended.aiCyan
                                CreatorKind.CODE_FILE -> fileBadgeColor(codeExt)
                            },
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("creator_build_and_send_button")
                    ) {
                        if (isBuilding) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Creating...")
                        } else {
                            Icon(imageVector = Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                when (kind) {
                                    CreatorKind.PDF -> "Send Real PDF"
                                    CreatorKind.POSTER_PNG -> "Send Real PNG"
                                    CreatorKind.CODE_FILE -> "Send .$codeExt"
                                }
                            )
                        }
                    }

                    OutlinedButton(
                        enabled = !isBuilding && !isAiWriting,
                        onClick = {
                            val finalTitle = titleDraft.trim().ifBlank { "ROOTX WA AI Document" }
                            val finalBody = bodyDraft.trim()
                            if (finalBody.isEmpty()) {
                                Toast.makeText(context, "Pehle content likhein!", Toast.LENGTH_SHORT).show()
                                return@OutlinedButton
                            }
                            isBuilding = true
                            scope.launch {
                                val file = when (kind) {
                                    CreatorKind.PDF -> WebMediaFinder.generatePdfFile(context, finalTitle, finalBody)
                                    CreatorKind.POSTER_PNG -> SmartMediaCreator.generatePosterFile(context, finalTitle, finalBody, posterStyle)
                                    CreatorKind.CODE_FILE -> CodeFileGenerator.writeFileToCache(context, resolvedFileName, finalBody)?.file
                                }
                                if (file != null) {
                                    CodeFileGenerator.saveToDownloads(context, file, CodeFileGenerator.mimeTypeFor(file.extension))
                                    onFileCreated()
                                } else {
                                    Toast.makeText(context, "Could not create file", Toast.LENGTH_SHORT).show()
                                }
                                isBuilding = false
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("creator_save_downloads_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Save to Downloads",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
