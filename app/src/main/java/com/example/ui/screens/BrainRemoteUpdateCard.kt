package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.AutoReplySettings
import com.example.data.AutoRuleCodec
import com.example.data.DEFAULT_GITHUB_RAW_MANIFEST_URL
import com.example.data.DEFAULT_GITHUB_REPO_SLUG
import com.example.data.RemoteUpdateManager
import com.example.data.RemoteUpdateManifest
import com.example.data.RemoteUpdateUiState
import com.example.ui.components.LiveStatusPill
import com.example.ui.components.RootxSurfaceCard
import com.example.ui.components.claySurface
import com.example.ui.theme.RootxTheme

/**
 * Compact Dashboard banner shown when a new OTA Brain update, remote announcement,
 * or newer app release is available.
 */
@Composable
fun RemoteUpdateDashboardBanner(
    settings: AutoReplySettings,
    updateState: RemoteUpdateUiState,
    onOpenUpdateDialog: () -> Unit,
    onDismissAnnouncement: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hasUpdate = updateState.hasOtaUpdate || updateState.hasAppReleaseUpdate
    val announcement = settings.remoteAnnouncement.trim()
    if (!hasUpdate && announcement.isEmpty()) return

    val accent = if (hasUpdate) RootxTheme.extended.aiCyan else RootxTheme.extended.whatsappAccent
    val container = if (hasUpdate) {
        RootxTheme.extended.aiCyanContainer.copy(alpha = 0.72f)
    } else {
        RootxTheme.extended.whatsappContainer.copy(alpha = 0.62f)
    }
    val isDark = RootxTheme.extended.isDark

    Box(
        modifier = modifier
            .fillMaxWidth()
            .claySurface(
                baseColor = container,
                cornerRadius = 22.dp,
                depth = 5.dp,
                isDark = isDark
            )
            .clickable(enabled = hasUpdate) { onOpenUpdateDialog() }
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("remote_update_banner")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (hasUpdate) Icons.Rounded.SystemUpdate else Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (hasUpdate) {
                        val m = updateState.availableManifest
                        if (updateState.hasOtaUpdate && m != null) {
                            "Remote Update Ready · ${m.configVersionName}"
                        } else {
                            "New App Release · v${m?.latestAppVersionName.orEmpty()}"
                        }
                    } else {
                        "Live Update · ${settings.remoteConfigVersionName.ifBlank { "OTA" }}"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (hasUpdate) {
                        updateState.availableManifest?.changelog?.ifBlank {
                            "Tap to apply live OTA update without reinstalling APK."
                        }.orEmpty()
                    } else {
                        announcement
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (hasUpdate) {
                LiveStatusPill(label = "UPDATE", color = accent, pulsing = true)
            } else {
                TextButton(
                    onClick = onDismissAnnouncement,
                    modifier = Modifier.testTag("dismiss_remote_announcement")
                ) {
                    Text("Hide")
                }
            }
        }
    }
}

/**
 * Full modal dialog showing exact changelog & one-tap Apply OTA (or Open Release Page).
 */
@Composable
fun RemoteUpdateDialog(
    settings: AutoReplySettings,
    manifest: RemoteUpdateManifest,
    hasOtaUpdate: Boolean,
    hasAppReleaseUpdate: Boolean,
    onApplyOta: (RemoteUpdateManifest) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.CloudDownload,
                contentDescription = null,
                tint = RootxTheme.extended.aiCyan
            )
        },
        title = {
            Text(
                text = if (hasOtaUpdate) {
                    "OTA Update ${manifest.configVersionName}"
                } else {
                    "App v${manifest.latestAppVersionName} Available"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Source: ${manifest.sourceLabel}\nInstalled: App v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · OTA v${settings.remoteConfigVersion}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (manifest.changelog.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "What's New",
                                style = MaterialTheme.typography.labelLarge,
                                color = RootxTheme.extended.aiCyan
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = manifest.changelog,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                if (hasOtaUpdate) {
                    Text(
                        text = buildString {
                            append("Live updates included:")
                            if (manifest.promptRules.isNotBlank()) append("\n• AI Brain rules patch")
                            if (manifest.autoRules.isNotEmpty()) append("\n• ${manifest.autoRules.size} instant auto-rule(s)")
                            if (manifest.extraIgnoredKeywords.isNotBlank()) append("\n• Extra skip keywords")
                            if (!manifest.recommendedModel.isNullOrBlank()) append("\n• Model recommendation: ${manifest.recommendedModel}")
                            if (manifest.announcement.isNotBlank()) append("\n• Live announcement banner")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "No new APK needed — updates apply live inside the app!",
                        style = MaterialTheme.typography.labelSmall,
                        color = RootxTheme.extended.whatsappAccent
                    )
                }
                if (hasAppReleaseUpdate && !manifest.appReleaseUrl.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { RemoteUpdateManager.openReleasePage(context, manifest.appReleaseUrl) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInBrowser,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Release Page (v${manifest.latestAppVersionName})")
                    }
                }
            }
        },
        confirmButton = {
            if (hasOtaUpdate) {
                Button(
                    onClick = {
                        onApplyOta(manifest)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("dialog_apply_ota_button")
                ) {
                    Text("Apply OTA Now")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("OK")
                }
            }
        },
        dismissButton = {
            if (hasOtaUpdate) {
                TextButton(onClick = onDismiss) {
                    Text("Later")
                }
            }
        }
    )
}

/**
 * Full Remote Update (OTA) management card inside AI Brain & Rules.
 */
@Composable
fun RemoteUpdateCard(
    settings: AutoReplySettings,
    updateState: RemoteUpdateUiState,
    onSaveUrl: (String) -> Unit,
    onSetAutoCheck: (Boolean) -> Unit,
    onCheckNow: (String) -> Unit,
    onApplyOta: (RemoteUpdateManifest) -> Unit,
    onClearRemotePatch: () -> Unit,
    onOpenUpdateDialog: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val isDark = RootxTheme.extended.isDark

    var urlDraft by remember(settings.remoteUpdateUrl) {
        mutableStateOf(settings.remoteUpdateUrl.ifBlank { DEFAULT_GITHUB_RAW_MANIFEST_URL })
    }
    var showResetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(settings.remoteUpdateUrl) {
        if (urlDraft.isEmpty()) {
            urlDraft = settings.remoteUpdateUrl.ifBlank { DEFAULT_GITHUB_RAW_MANIFEST_URL }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset remote OTA patch?") },
            text = { Text("Applied remote AI rules, announcement, and remote auto-rules will be cleared back to built-in defaults.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onClearRemotePatch()
                    }
                ) {
                    Text("Reset", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val remoteRuleCount = remember(settings.remoteAutoRulesJson) {
        AutoRuleCodec.decode(settings.remoteAutoRulesJson).size
    }
    val hasActivePatch = settings.remoteConfigVersion > 0 ||
        settings.remotePromptRules.isNotBlank() ||
        remoteRuleCount > 0 ||
        settings.remoteAnnouncement.isNotBlank()

    RootxSurfaceCard(
        borderColor = when {
            updateState.hasOtaUpdate || updateState.hasAppReleaseUpdate ->
                RootxTheme.extended.aiCyan.copy(alpha = 0.6f)
            hasActivePatch -> RootxTheme.extended.whatsappAccent.copy(alpha = 0.45f)
            else -> RootxTheme.extended.cardBorder
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .claySurface(
                            baseColor = if (updateState.hasOtaUpdate) {
                                RootxTheme.extended.aiCyanContainer
                            } else {
                                RootxTheme.extended.whatsappContainer
                            },
                            cornerRadius = 14.dp,
                            depth = 4.dp,
                            isDark = isDark
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (hasActivePatch && !updateState.hasOtaUpdate) {
                            Icons.Rounded.CloudDone
                        } else {
                            Icons.Rounded.CloudDownload
                        },
                        contentDescription = null,
                        tint = if (updateState.hasOtaUpdate) {
                            RootxTheme.extended.aiCyan
                        } else {
                            RootxTheme.extended.whatsappAccent
                        },
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "GitHub Remote Update (OTA)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Pre-saved · ${updateState.repoSlug.ifBlank { DEFAULT_GITHUB_REPO_SLUG }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = RootxTheme.extended.whatsappAccent
                    )
                }
            }
            LiveStatusPill(
                label = when {
                    updateState.hasOtaUpdate || updateState.hasAppReleaseUpdate -> "NEW"
                    hasActivePatch -> "v${settings.remoteConfigVersion}"
                    else -> "GITHUB"
                },
                color = when {
                    updateState.hasOtaUpdate || updateState.hasAppReleaseUpdate -> RootxTheme.extended.aiCyan
                    hasActivePatch -> RootxTheme.extended.whatsappAccent
                    else -> RootxTheme.extended.aiCyan
                },
                pulsing = updateState.hasOtaUpdate || updateState.hasAppReleaseUpdate
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = RootxTheme.extended.softSurface,
            border = BorderStroke(1.dp, RootxTheme.extended.cardBorder)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "Repo: ${updateState.repoSlug.ifBlank { DEFAULT_GITHUB_REPO_SLUG }} (Public)",
                    style = MaterialTheme.typography.labelMedium,
                    color = RootxTheme.extended.aiCyan,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "App v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · OTA ${if (settings.remoteConfigVersion > 0) settings.remoteConfigVersionName.ifBlank { "v${settings.remoteConfigVersion}" } else "Built-in"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Last checked: ${RemoteUpdateManager.formatTimestamp(settings.remoteLastCheckedMs)}" +
                        (updateState.latencyMs?.let { " · ${it}ms" }.orEmpty()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (hasActivePatch) {
                    Text(
                        text = "Active patch: ${if (settings.remotePromptRules.isNotBlank()) "AI Rules" else "—"} · $remoteRuleCount remote rule(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = RootxTheme.extended.whatsappAccent
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = urlDraft,
            onValueChange = { urlDraft = it },
            label = { Text("Remote Manifest HTTPS URL (JSON)") },
            placeholder = { Text("https://raw.githubusercontent.com/.../rootx_update.json") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("remote_update_url_input")
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Auto-Check on App Open",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "App khulte hi background me silent check karega",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = settings.remoteAutoCheck,
                onCheckedChange = onSetAutoCheck,
                modifier = Modifier.testTag("remote_update_autocheck_switch")
            )
        }

        if (!updateState.statusMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = if (updateState.isError) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    RootxTheme.extended.aiCyanContainer.copy(alpha = 0.55f)
                }
            ) {
                Text(
                    text = updateState.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (updateState.isError) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    val trimmed = urlDraft.trim()
                    onSaveUrl(trimmed)
                    onCheckNow(trimmed)
                },
                enabled = !updateState.isChecking,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("remote_update_check_button")
            ) {
                if (updateState.isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Checking...")
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Check & Save")
                }
            }

            if ((updateState.hasOtaUpdate || updateState.hasAppReleaseUpdate) && updateState.availableManifest != null) {
                OutlinedButton(
                    onClick = onOpenUpdateDialog,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("remote_update_view_button")
                ) {
                    Icon(
                        imageVector = if (updateState.hasOtaUpdate) Icons.Rounded.CheckCircle else Icons.Rounded.OpenInBrowser,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (updateState.hasOtaUpdate) "Apply" else "View")
                }
            }
        }

        if (updateState.hasOtaUpdate && updateState.availableManifest != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { onApplyOta(updateState.availableManifest) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("remote_update_apply_now_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudDownload,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Apply OTA ${updateState.availableManifest.configVersionName} Live")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { RemoteUpdateManager.openGitHubRepo(context) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("remote_update_open_github_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.OpenInBrowser,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open GitHub Repo", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = {
                    val sample = RemoteUpdateManager.buildSampleManifestJson(settings.remoteConfigVersion)
                    clipboard.setText(AnnotatedString(sample))
                    Toast.makeText(context, "rootx_update.json copied! Repo RootXMod-eng/RootX-Wa-AI me push karein.", Toast.LENGTH_LONG).show()
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("remote_update_copy_template_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy JSON", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (hasActivePatch || urlDraft.trim() != DEFAULT_GITHUB_RAW_MANIFEST_URL) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (urlDraft.trim() != DEFAULT_GITHUB_RAW_MANIFEST_URL) {
                    TextButton(
                        onClick = {
                            urlDraft = DEFAULT_GITHUB_RAW_MANIFEST_URL
                            onSaveUrl(DEFAULT_GITHUB_RAW_MANIFEST_URL)
                            onCheckNow(DEFAULT_GITHUB_RAW_MANIFEST_URL)
                        },
                        modifier = Modifier.testTag("remote_update_use_default_button")
                    ) {
                        Text("Reset Default GitHub URL")
                    }
                }
                if (hasActivePatch) {
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = { showResetDialog = true },
                        modifier = Modifier.testTag("remote_update_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Restore,
                            contentDescription = "Reset OTA patch",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset OTA")
                    }
                }
            }
        }
    }
}
