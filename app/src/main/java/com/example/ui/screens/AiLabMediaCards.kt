package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import com.example.ai.CodeFileGenerator
import com.example.ai.GeneratedFileItem
import com.example.ai.LiveWebPdf
import com.example.ai.LiveWebPhoto
import com.example.ai.MediaAttachment
import com.example.ai.MediaKind
import com.example.ai.WebMediaFinder
import com.example.data.WhatsAppType
import com.example.ui.theme.RootxTheme
import kotlinx.coroutines.launch

@Composable
fun MultimodalDockRow(
    enabled: Boolean,
    vaultCount: Int,
    onPickPhoto: () -> Unit,
    onPickPdf: () -> Unit,
    onPickAudio: () -> Unit,
    onQuickWebPhotoSearch: () -> Unit,
    onOpenMediaCreator: () -> Unit,
    onOpenFilesVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DockChip(
            label = "Create File",
            icon = Icons.Rounded.Description,
            accent = RootxTheme.extended.businessAccent,
            enabled = enabled,
            onClick = onOpenMediaCreator,
            testTag = "ai_lab_create_media_chip"
        )
        DockChip(
            label = if (vaultCount > 0) "Vault ($vaultCount)" else "Files Vault",
            icon = Icons.Rounded.Inventory2,
            accent = RootxTheme.extended.aiCyan,
            enabled = enabled,
            onClick = onOpenFilesVault,
            testTag = "ai_lab_files_vault_chip"
        )
        DockChip(
            label = "Live Web Photo",
            icon = Icons.Rounded.Language,
            accent = RootxTheme.extended.aiCyan,
            enabled = enabled,
            onClick = onQuickWebPhotoSearch,
            testTag = "ai_lab_web_photo_chip"
        )
        DockChip(
            label = "Photo AI",
            icon = Icons.Rounded.Image,
            accent = RootxTheme.extended.aiCyan,
            enabled = enabled,
            onClick = onPickPhoto,
            testTag = "ai_lab_attach_photo"
        )
        DockChip(
            label = "PDF Reader",
            icon = Icons.Rounded.PictureAsPdf,
            accent = RootxTheme.extended.businessAccent,
            enabled = enabled,
            onClick = onPickPdf,
            testTag = "ai_lab_attach_pdf"
        )
        DockChip(
            label = "Voice/Audio",
            icon = Icons.Rounded.AudioFile,
            accent = RootxTheme.extended.whatsappAccent,
            enabled = enabled,
            onClick = onPickAudio,
            testTag = "ai_lab_attach_audio"
        )
    }
}

@Composable
private fun DockChip(
    label: String,
    icon: ImageVector,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (RootxTheme.extended.isDark) 0.dp else 3.dp,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
fun PendingAttachmentBanner(
    attachment: MediaAttachment,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when (attachment.kind) {
        MediaKind.PHOTO -> RootxTheme.extended.aiCyan
        MediaKind.PDF -> RootxTheme.extended.businessAccent
        MediaKind.AUDIO -> RootxTheme.extended.whatsappAccent
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (RootxTheme.extended.isDark) 0.dp else 3.dp,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (attachment.kind == MediaKind.PHOTO && !attachment.previewUri.isNullOrBlank()) {
                AsyncImage(
                    model = attachment.previewUri,
                    contentDescription = attachment.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (attachment.kind == MediaKind.PDF) Icons.Rounded.PictureAsPdf else Icons.Rounded.AudioFile,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attachment.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${attachment.kind.label} attached · ${attachment.sizeKb} KB · Ready for Gemini",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("remove_pending_attachment_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove attachment",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun LivePhotoGalleryRow(
    photos: List<LiveWebPhoto>,
    onPhotoClick: (LiveWebPhoto) -> Unit,
    onSharePhoto: (LiveWebPhoto) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 6.dp, bottom = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Language,
                contentDescription = null,
                tint = RootxTheme.extended.aiCyan,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "Live Internet Photos (${photos.size})",
                style = MaterialTheme.typography.labelSmall,
                color = RootxTheme.extended.aiCyan,
                fontWeight = FontWeight.Bold
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            photos.forEach { photo ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = if (RootxTheme.extended.isDark) 0.dp else 4.dp,
                    border = BorderStroke(1.dp, RootxTheme.extended.cardBorder),
                    modifier = Modifier
                        .width(176.dp)
                        .clickable { onPhotoClick(photo) }
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(118.dp)
                                .background(RootxTheme.extended.softSurface)
                        ) {
                            SubcomposeAsyncImage(
                                model = photo.thumbnailUrl.ifBlank { photo.fullUrl },
                                contentDescription = photo.title,
                                contentScale = ContentScale.Crop,
                                loading = {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().height(118.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = RootxTheme.extended.aiCyan
                                        )
                                    }
                                },
                                error = {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().height(118.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.BrokenImage,
                                            contentDescription = "Image unavailable",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(118.dp)
                            )
                            IconButton(
                                onClick = { onSharePhoto(photo) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .testTag("live_photo_share_button")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.94f),
                                    shadowElevation = 3.dp,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = "Send live photo to WhatsApp",
                                            tint = RootxTheme.extended.aiCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.52f))
                                        )
                                    )
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = photo.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LivePdfCardsList(
    pdfs: List<LiveWebPdf>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloadingUrl by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        pdfs.forEach { pdf ->
            val isDownloading = downloadingUrl == pdf.pdfUrl
            Surface(
                onClick = { WebMediaFinder.openUrl(context, pdf.pdfUrl) },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (RootxTheme.extended.isDark) 0.dp else 2.dp,
                border = BorderStroke(1.dp, RootxTheme.extended.businessAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(RootxTheme.extended.businessContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            tint = RootxTheme.extended.businessAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pdf.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (pdf.sizeKb > 0) "Real PDF · ${pdf.sizeKb} KB" else "Real PDF · Web",
                            style = MaterialTheme.typography.labelSmall,
                            color = RootxTheme.extended.businessAccent
                        )
                    }
                    IconButton(
                        enabled = !isDownloading,
                        onClick = {
                            downloadingUrl = pdf.pdfUrl
                            scope.launch {
                                WebMediaFinder.downloadAndSharePdf(context, pdf)
                                downloadingUrl = null
                            }
                        },
                        modifier = Modifier.testTag("download_share_live_pdf")
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = RootxTheme.extended.businessAccent
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Download & send real PDF to WhatsApp",
                                tint = RootxTheme.extended.whatsappAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(onClick = { WebMediaFinder.openUrl(context, pdf.pdfUrl) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open PDF",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GeneratedFilesCardList(
    files: List<GeneratedFileItem>,
    onPreviewFile: (GeneratedFileItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isZipping by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (files.size >= 2) {
            Surface(
                onClick = {
                    if (!isZipping) {
                        isZipping = true
                        scope.launch {
                            val zipItem = CodeFileGenerator.createZipBundle(
                                context = context,
                                zipTitle = "ROOTX_${files.size}_Files",
                                files = files.map { it.file }
                            )
                            isZipping = false
                            if (zipItem != null) {
                                WebMediaFinder.shareFileWithGrant(
                                    context = context,
                                    file = zipItem.file,
                                    mimeType = zipItem.mimeType,
                                    caption = files.joinToString(", ") { it.displayName },
                                    subject = zipItem.displayName,
                                    chooserTitle = "Send ZIP Bundle to WhatsApp",
                                    targetPackage = WhatsAppType.WHATSAPP.packageName
                                )
                            } else {
                                Toast.makeText(context, "Could not zip files", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                color = RootxTheme.extended.aiCyanContainer,
                border = BorderStroke(1.dp, RootxTheme.extended.aiCyan.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lab_zip_all_files_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isZipping) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = RootxTheme.extended.aiCyan)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.FolderZip,
                            contentDescription = null,
                            tint = RootxTheme.extended.aiCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "Zip & Send All ${files.size} Real Files (.zip)",
                        style = MaterialTheme.typography.labelLarge,
                        color = RootxTheme.extended.aiCyan,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        files.forEach { item ->
            val badge = fileBadgeColor(item.extension)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (RootxTheme.extended.isDark) 0.dp else 3.dp,
                border = BorderStroke(1.dp, badge.copy(alpha = 0.38f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPreviewFile(item) }
            ) {
                Column(modifier = Modifier.padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(badge.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = item.extension.uppercase().take(4).ifBlank { "FILE" },
                                style = MaterialTheme.typography.labelSmall,
                                color = badge,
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
                                    append("Real File · ")
                                    append(CodeFileGenerator.formatSize(item.sizeBytes))
                                    if (item.lineCount > 0) append(" · ${item.lineCount} lines")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = badge
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MiniFileActionChip(
                            label = "Send WA",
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
                            onClick = { onPreviewFile(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LivePhotoPreviewDialog(
    photo: LiveWebPhoto,
    onDismiss: () -> Unit,
    onShare: (LiveWebPhoto) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 12.dp,
            border = BorderStroke(1.dp, RootxTheme.extended.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 200.dp, max = 360.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(RootxTheme.extended.softSurface)
                ) {
                    AsyncImage(
                        model = photo.thumbnailUrl.ifBlank { photo.fullUrl },
                        contentDescription = photo.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 200.dp, max = 360.dp)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .background(Color.White.copy(alpha = 0.85f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close preview",
                            tint = Color(0xFF0F172A)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = photo.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Live from Internet · ${photo.sourceName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = RootxTheme.extended.aiCyan
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onShare(photo) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RootxTheme.extended.aiCyan),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share to WA")
                    }
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(photo.fullUrl))
                            Toast.makeText(context, "Live photo URL copied", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy URL", modifier = Modifier.size(16.dp))
                    }
                    OutlinedButton(
                        onClick = { WebMediaFinder.openUrl(context, photo.sourcePageUrl) },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open source", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
