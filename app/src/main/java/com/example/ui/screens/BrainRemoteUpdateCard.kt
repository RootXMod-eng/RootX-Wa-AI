package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.AutoReplySettings
import com.example.data.AutoRuleCodec
import com.example.data.DEFAULT_GITHUB_RAW_MANIFEST_URL
import com.example.data.RemoteUpdateManager
import com.example.data.RemoteUpdateManifest
import com.example.data.RemoteUpdateUiState
import com.example.ui.components.LiveStatusPill
import com.example.ui.components.RootxSurfaceCard
import com.example.ui.components.claySurface
import com.example.ui.theme.RootxTheme

/**
 * Clean consumer-facing Dashboard banner shown when a new app update,
 * live improvement, or announcement is ready.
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
    val announcement = if (settings.remoteConfigVersion > BuildConfig.VERSION_CODE) {
        settings.remoteAnnouncement.trim()
    } else ""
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
                        if (updateState.hasAppReleaseUpdate && m != null) {
                            "Update Available · v${m.latestAppVersionName}"
                        } else {
                            "Live Update Ready · ${m?.configVersionName.orEmpty()}"
                        }
                    } else {
                        "What's New · ROOTX WA AI"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (hasUpdate) {
                        updateState.availableManifest?.changelog?.ifBlank {
                            "Tap to view what's new and update now."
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
 * Clean production-style update modal showing version info, What's New notes,
 * and one-tap Update Now (live apply or official download page).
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
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = RootxTheme.extended.aiCyan
            )
        },
        title = {
            Text(
                text = if (hasAppReleaseUpdate) {
                    "Update Available (v${manifest.latestAppVersionName})"
                } else {
                    "Live Update Ready"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RootxTheme.extended.softSurface,
                    border = BorderStroke(1.dp, RootxTheme.extended.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Installed",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Latest",
                                style = MaterialTheme.typography.labelSmall,
                                color = RootxTheme.extended.aiCyan
                            )
                            Text(
                                text = if (hasAppReleaseUpdate) {
                                    "v${manifest.latestAppVersionName}"
                                } else {
                                    manifest.configVersionName
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RootxTheme.extended.aiCyan
                            )
                            val sizeLabel = RemoteUpdateManager.formatFileSize(manifest.releaseSizeBytes)
                            if (hasAppReleaseUpdate && sizeLabel != null) {
                                Text(
                                    text = sizeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (manifest.changelog.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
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
                            append("Includes:")
                            if (manifest.promptRules.isNotBlank()) append("\n• Smarter AI reply improvements")
                            if (manifest.autoRules.isNotEmpty()) append("\n• ${manifest.autoRules.size} updated smart rule(s)")
                            if (manifest.extraIgnoredKeywords.isNotBlank()) append("\n• Improved message safety filters")
                            if (!manifest.recommendedModel.isNullOrBlank()) append("\n• Updated AI model settings")
                            if (manifest.announcement.isNotBlank()) append("\n• New in-app notice")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Applies instantly inside the app — no reinstall needed.",
                        style = MaterialTheme.typography.labelSmall,
                        color = RootxTheme.extended.whatsappAccent
                    )
                }

                if (hasAppReleaseUpdate && !manifest.appReleaseUrl.isNullOrBlank()) {
                    Text(
                        text = "Opens the direct update download in your browser for Android-verified installation (in-app silent APK installs are restricted by Google Play policy).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (hasOtaUpdate && hasAppReleaseUpdate && !manifest.appReleaseUrl.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { RemoteUpdateManager.openReleasePage(context, manifest.appReleaseUrl) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val sizeSuffix = RemoteUpdateManager.formatFileSize(manifest.releaseSizeBytes)
                            ?.let { " ($it)" }.orEmpty()
                        Text("Download v${manifest.latestAppVersionName}$sizeSuffix")
                    }
                }
            }
        },
        confirmButton = {
            when {
                hasOtaUpdate -> {
                    Button(
                        onClick = {
                            onApplyOta(manifest)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("dialog_apply_ota_button")
                    ) {
                        Text("Update Now")
                    }
                }
                hasAppReleaseUpdate && !manifest.appReleaseUrl.isNullOrBlank() -> {
                    Button(
                        onClick = {
                            RemoteUpdateManager.openReleasePage(context, manifest.appReleaseUrl)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("dialog_download_update_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download Update")
                    }
                }
                else -> {
                    TextButton(onClick = onDismiss) {
                        Text("OK")
                    }
                }
            }
        },
        dismissButton = {
            if (hasOtaUpdate || hasAppReleaseUpdate) {
                TextButton(onClick = onDismiss) {
                    Text("Later")
                }
            }
        }
    )
}

/**
 * Clean, consumer-ready App Updates card inside Settings (no developer URL inputs,
 * raw JSON buttons, or internal repo clutter exposed to end users).
 */
@Composable
fun RemoteUpdateCard(
    settings: AutoReplySettings,
    updateState: RemoteUpdateUiState,
    @Suppress("UNUSED_PARAMETER") onSaveUrl: (String) -> Unit,
    onSetAutoCheck: (Boolean) -> Unit,
    onCheckNow: (String) -> Unit,
    onApplyOta: (RemoteUpdateManifest) -> Unit,
    onClearRemotePatch: () -> Unit,
    onOpenUpdateDialog: () -> Unit
) {
    val context = LocalContext.current
    val isDark = RootxTheme.extended.isDark
    val effectiveUrl = remember(settings.remoteUpdateUrl) {
        settings.remoteUpdateUrl.ifBlank { DEFAULT_GITHUB_RAW_MANIFEST_URL }
    }
    var showResetDialog by remember { mutableStateOf(false) }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Restore default settings?") },
            text = { Text("This will remove applied live update tweaks and switch back to the built-in defaults.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onClearRemotePatch()
                    }
                ) {
                    Text("Restore", color = MaterialTheme.colorScheme.error)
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
    val hasActivePatch = settings.remoteConfigVersion > BuildConfig.VERSION_CODE ||
        settings.remotePromptRules.isNotBlank() ||
        remoteRuleCount > 0
    val hasAnyUpdate = updateState.hasOtaUpdate || updateState.hasAppReleaseUpdate

    RootxSurfaceCard(
        borderColor = when {
            hasAnyUpdate -> RootxTheme.extended.aiCyan.copy(alpha = 0.6f)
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
                            baseColor = if (hasAnyUpdate) {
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
                        imageVector = when {
                            hasAnyUpdate -> Icons.Rounded.SystemUpdate
                            hasActivePatch -> Icons.Rounded.CloudDone
                            else -> Icons.Rounded.CheckCircle
                        },
                        contentDescription = null,
                        tint = if (hasAnyUpdate) {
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
                        text = "App Updates",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (hasAnyUpdate) {
                            "New update ready to install"
                        } else {
                            "Keep ROOTX WA AI up to date"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasAnyUpdate) {
                            RootxTheme.extended.aiCyan
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
            LiveStatusPill(
                label = if (hasAnyUpdate) "UPDATE" else "UP TO DATE",
                color = if (hasAnyUpdate) {
                    RootxTheme.extended.aiCyan
                } else {
                    RootxTheme.extended.whatsappAccent
                },
                pulsing = hasAnyUpdate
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Build ${BuildConfig.VERSION_CODE}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "Last checked: ${RemoteUpdateManager.formatTimestamp(settings.remoteLastCheckedMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (hasActivePatch) {
                    Text(
                        text = "Live patch active · ${settings.remoteConfigVersionName.ifBlank { "v${settings.remoteConfigVersion}" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RootxTheme.extended.whatsappAccent
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Auto-check for updates",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Checks quietly whenever you open the app",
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

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { onCheckNow(effectiveUrl) },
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
                    Text("Check for Updates")
                }
            }

            if (hasAnyUpdate && updateState.availableManifest != null) {
                OutlinedButton(
                    onClick = onOpenUpdateDialog,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("remote_update_view_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDownload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("View")
                }
            }
        }

        val manifest = updateState.availableManifest
        if (hasAnyUpdate && manifest != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    if (updateState.hasOtaUpdate) {
                        onApplyOta(manifest)
                    } else if (!manifest.appReleaseUrl.isNullOrBlank()) {
                        RemoteUpdateManager.openReleasePage(context, manifest.appReleaseUrl)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("remote_update_apply_now_button")
            ) {
                Icon(
                    imageVector = if (updateState.hasOtaUpdate) Icons.Rounded.CloudDownload else Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (updateState.hasOtaUpdate) {
                        "Apply Live Update Now"
                    } else {
                        val sizeSuffix = RemoteUpdateManager.formatFileSize(manifest.releaseSizeBytes)
                            ?.let { " · $it" }.orEmpty()
                        "Download Update v${manifest.latestAppVersionName}$sizeSuffix"
                    }
                )
            }
        }

        if (hasActivePatch) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = { showResetDialog = true },
                    modifier = Modifier.testTag("remote_update_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = "Restore default settings",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Restore Defaults")
                }
            }
        }
    }
}
