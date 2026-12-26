package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.ai.CodeFileGenerator
import com.example.ai.FileCategory
import com.example.ai.GeneratedFileItem
import com.example.ai.WebMediaFinder
import com.example.data.WhatsAppType
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.RootxTheme
import kotlinx.coroutines.launch

private enum class VaultFilter(val label: String) {
    ALL("All"),
    IMAGES("Images"),
    PDFS("PDFs"),
    CODE("Code"),
    ZIP("ZIP")
}

/**
 * Pure-white 3D Universal Real File Vault:
 * Lists every real generated/downloaded file (.jpg, .png, .pdf, .py, .html, .css, .java, .js, .zip, etc.)
 * with in-app preview, direct Send to WhatsApp / WA Business, Save to Downloads, Zip & Send All, and Delete.
 */
@Composable
fun FilesVaultDialog(
    files: List<GeneratedFileItem>,
    onRefresh: () -> Unit,
    onDelete: (GeneratedFileItem) -> Unit,
    onOpenCreator: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeFilter by remember { mutableStateOf(VaultFilter.ALL) }
    var previewTarget by remember { mutableStateOf<GeneratedFileItem?>(null) }
    var isZipping by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { onRefresh() }

    val filtered = remember(files, activeFilter) {
        when (activeFilter) {
            VaultFilter.ALL -> files
            VaultFilter.IMAGES -> files.filter { it.category == FileCategory.IMAGE }
            VaultFilter.PDFS -> files.filter { it.category == FileCategory.PDF }
            VaultFilter.CODE -> files.filter { it.category == FileCategory.CODE || it.category == FileCategory.DOC }
            VaultFilter.ZIP -> files.filter { it.category == FileCategory.ZIP }
        }
    }

    previewTarget?.let { item ->
        FilePreviewDialog(
            item = item,
            onDismiss = { previewTarget = null }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 24.dp)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 16.dp,
            border = BorderStroke(1.2.dp, RootxTheme.extended.cardBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(RootxTheme.extended.aiCyanContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Inventory2,
                                contentDescription = null,
                                tint = RootxTheme.extended.aiCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Real Files Vault",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${files.size} real file${if (files.size == 1) "" else "s"} ready · WA / Downloads",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("files_vault_close_button")
                    ) {
                        Icon(imageVector = Icons.Rounded.Close, contentDescription = "Close files vault")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VaultFilter.entries.forEach { f ->
                        val selected = activeFilter == f
                        FilterChip(
                            selected = selected,
                            onClick = { activeFilter = f },
                            label = { Text(f.label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RootxTheme.extended.aiCyanContainer,
                                selectedLabelColor = RootxTheme.extended.aiCyan
                            ),
                            modifier = Modifier.testTag("vault_filter_${f.name.lowercase()}")
                        )
                    }
                }

                if (filtered.size >= 2) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        enabled = !isZipping,
                        onClick = {
                            isZipping = true
                            scope.launch {
                                val zipItem = CodeFileGenerator.createZipBundle(
                                    context = context,
                                    zipTitle = "ROOTX_${activeFilter.label}_Bundle",
                                    files = filtered.take(25).map { it.file }
                                )
                                isZipping = false
                                if (zipItem != null) {
                                    onRefresh()
                                    WebMediaFinder.shareFileWithGrant(
                                        context = context,
                                        file = zipItem.file,
                                        mimeType = zipItem.mimeType,
                                        caption = "${filtered.size} real files bundled by ROOTX WA AI",
                                        subject = zipItem.displayName,
                                        chooserTitle = "Send ZIP Bundle to WhatsApp",
                                        targetPackage = WhatsAppType.WHATSAPP.packageName
                                    )
                                } else {
                                    Toast.makeText(context, "Could not create ZIP bundle", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_zip_all_button")
                    ) {
                        if (isZipping) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Creating ZIP...")
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.FolderZip,
                                contentDescription = null,
                                tint = RootxTheme.extended.businessAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Zip & Send All (${filtered.size.coerceAtMost(25)})")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (filtered.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No files in ${activeFilter.label}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Create real .pdf, .png, .py, .html, .css, .java files or ask Voice AI Lab!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                onDismiss()
                                onOpenCreator()
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RootxTheme.extended.aiCyan)
                        ) {
                            Text("Open File Studio")
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 4.dp)
                    ) {
                        items(filtered, key = { it.file.absolutePath }) { item ->
                            VaultFileCard(
                                item = item,
                                onPreview = { previewTarget = item },
                                onDelete = { onDelete(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultFileCard(
    item: GeneratedFileItem,
    onPreview: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val badgeColor = fileBadgeColor(item.extension)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = RootxTheme.extended.softSurface,
        border = BorderStroke(1.dp, RootxTheme.extended.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPreview() }
    ) {
        Column(modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(badgeColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.extension.uppercase().take(4).ifBlank { "FILE" },
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(CodeFileGenerator.formatSize(item.sizeBytes))
                            if (item.lineCount > 0) append(" · ${item.lineCount} lines")
                            append(" · ")
                            append(formatRelativeTime(item.createdAtMs))
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete file",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniFileActionChip(
                    label = "WA",
                    accent = RootxTheme.extended.whatsappAccent,
                    onClick = {
                        WebMediaFinder.shareFileWithGrant(
                            context = context,
                            file = item.file,
                            mimeType = item.mimeType,
                            caption = item.displayName,
                            subject = item.displayName,
                            chooserTitle = "Send ${item.displayName}",
                            targetPackage = WhatsAppType.WHATSAPP.packageName
                        )
                    }
                )
                MiniFileActionChip(
                    label = "WA Biz",
                    accent = RootxTheme.extended.businessAccent,
                    onClick = {
                        WebMediaFinder.shareFileWithGrant(
                            context = context,
                            file = item.file,
                            mimeType = item.mimeType,
                            caption = item.displayName,
                            subject = item.displayName,
                            chooserTitle = "Send ${item.displayName}",
                            targetPackage = WhatsAppType.WHATSAPP_BUSINESS.packageName
                        )
                    }
                )
                MiniFileActionChip(
                    label = "Save",
                    accent = RootxTheme.extended.aiCyan,
                    onClick = {
                        scope.launch {
                            CodeFileGenerator.saveToDownloads(context, item.file, item.mimeType)
                        }
                    }
                )
                MiniFileActionChip(
                    label = "Preview",
                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = onPreview
                )
            }
        }
    }
}

@Composable
internal fun MiniFileActionChip(
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}

@Composable
fun FilePreviewDialog(
    item: GeneratedFileItem,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var textPreview by remember(item.file.absolutePath) { mutableStateOf<String?>(null) }
    val isCodeOrText = CodeFileGenerator.isTextInspectable(item.extension)
    val isImage = item.category == FileCategory.IMAGE

    LaunchedEffect(item.file.absolutePath) {
        if (isCodeOrText) {
            textPreview = CodeFileGenerator.readTextPreview(item.file)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 28.dp)
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 16.dp,
            border = BorderStroke(1.2.dp, RootxTheme.extended.cardBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.extension.uppercase()} · ${CodeFileGenerator.formatSize(item.sizeBytes)}" +
                                if (item.lineCount > 0) " · ${item.lineCount} lines" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = fileBadgeColor(item.extension)
                        )
                    }
                    if (isCodeOrText && !textPreview.isNullOrBlank()) {
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(textPreview.orEmpty()))
                            Toast.makeText(context, "Code copied", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy file content",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Rounded.Close, contentDescription = "Close preview")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                when {
                    isImage -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 180.dp, max = 380.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(RootxTheme.extended.softSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = item.file,
                                contentDescription = item.displayName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 180.dp, max = 380.dp)
                            )
                        }
                    }
                    isCodeOrText -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = RootxTheme.extended.softSurface,
                            border = BorderStroke(1.dp, RootxTheme.extended.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(min = 140.dp, max = 380.dp)
                        ) {
                            if (textPreview == null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                }
                            } else {
                                Text(
                                    text = textPreview.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .horizontalScroll(rememberScrollState())
                                        .padding(12.dp)
                                )
                            }
                        }
                    }
                    else -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = RootxTheme.extended.softSurface,
                            border = BorderStroke(1.dp, RootxTheme.extended.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = when (item.category) {
                                        FileCategory.PDF -> Icons.Rounded.PictureAsPdf
                                        FileCategory.ZIP -> Icons.Rounded.FolderZip
                                        FileCategory.IMAGE -> Icons.Rounded.Image
                                        else -> Icons.Rounded.Visibility
                                    },
                                    contentDescription = null,
                                    tint = fileBadgeColor(item.extension),
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Ready to send real .${item.extension} file",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tap Send to WA, WA Biz, or Save to Downloads below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            WebMediaFinder.shareFileWithGrant(
                                context = context,
                                file = item.file,
                                mimeType = item.mimeType,
                                caption = item.displayName,
                                subject = item.displayName,
                                chooserTitle = "Send ${item.displayName}",
                                targetPackage = WhatsAppType.WHATSAPP.packageName
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RootxTheme.extended.whatsappAccent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Send WA")
                    }
                    OutlinedButton(
                        onClick = {
                            WebMediaFinder.shareFileWithGrant(
                                context = context,
                                file = item.file,
                                mimeType = item.mimeType,
                                caption = item.displayName,
                                subject = item.displayName,
                                chooserTitle = "Send ${item.displayName}",
                                targetPackage = WhatsAppType.WHATSAPP_BUSINESS.packageName
                            )
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("WA Biz")
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                CodeFileGenerator.saveToDownloads(context, item.file, item.mimeType)
                            }
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Save to Downloads", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun fileBadgeColor(extension: String): Color = when (extension.lowercase()) {
    "py" -> Color(0xFF0284C7)
    "html", "htm" -> Color(0xFFEA580C)
    "css" -> Color(0xFF2563EB)
    "java" -> Color(0xFFB45309)
    "js", "ts" -> Color(0xFFCA8A04)
    "kt" -> Color(0xFF7C3AED)
    "json", "xml" -> Color(0xFF0D9488)
    "sql", "csv" -> Color(0xFF059669)
    "pdf" -> Color(0xFFDC2626)
    "zip" -> Color(0xFF4F46E5)
    "png", "jpg", "jpeg", "webp" -> Color(0xFF0891B2)
    else -> Color(0xFF475569)
}
