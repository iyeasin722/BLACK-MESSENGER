package com.example.ui.update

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
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.BlackMonolithMark
import com.example.core.designsystem.HonestStatusChip
import com.example.ui.theme.LocalBlackExtendedColors
import com.example.update.model.ApkDownloadState
import com.example.update.model.ApkInstallState
import com.example.update.model.AppUpdateUiState
import com.example.update.model.RemoteVersionManifest
import com.example.update.model.UpdateAvailability
import com.example.update.model.formatApkFileSize
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun UpdateAvailableDialog(
    state: AppUpdateUiState,
    onUpdateNow: () -> Unit,
    onInstallUpdate: () -> Unit,
    onGrantInstallPermission: () -> Unit,
    onOpenDownloadInBrowser: (() -> Unit)? = null,
    onDismissLater: () -> Unit
) {
    val available = state.availability as? UpdateAvailability.UpdateAvailable ?: return
    val manifest = available.manifest
    val ext = LocalBlackExtendedColors.current

    AlertDialog(
        onDismissRequest = onDismissLater,
        containerColor = ext.elevatedSurface,
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ext.cyanAccent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                BlackMonolithMark(size = 30.dp)
            }
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (available.isMandatoryBlocked) {
                        "REQUIRED SYSTEM UPDATE"
                    } else {
                        "UPDATE AVAILABLE"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HonestStatusChip(
                        label = "v${manifest.versionName}",
                        accentColor = ext.cyanAccent
                    )
                    if (manifest.mandatory) {
                        HonestStatusChip(
                            label = if (available.isMandatoryBlocked) "REQUIRED" else "RECOMMENDED",
                            accentColor = if (available.isMandatoryBlocked) ext.danger else ext.warning
                        )
                    }
                    if (manifest.fileSizeBytes != null && manifest.fileSizeBytes > 0L) {
                        HonestStatusChip(
                            label = formatApkFileSize(manifest.fileSizeBytes),
                            accentColor = ext.subtleText
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.cardSurface,
                    border = BorderStroke(1.dp, ext.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Installed", style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
                            Text(
                                "v${state.installedVersionName} (${state.installedVersionCode})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("GitHub Release", style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
                            Text(
                                "v${manifest.versionName} (${manifest.versionCode})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.cyanAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (manifest.mandatory) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = (if (available.isMandatoryBlocked) ext.danger else ext.warning).copy(alpha = 0.12f),
                        border = BorderStroke(
                            1.dp,
                            (if (available.isMandatoryBlocked) ext.danger else ext.warning).copy(alpha = 0.45f)
                        )
                    ) {
                        Text(
                            text = if (available.isMandatoryBlocked) {
                                "Your build (code ${state.installedVersionCode}) is below the minimum supported version (${manifest.minSupportedVersion}). Live BLACK services are paused until you update."
                            } else {
                                "This release includes critical security and stability fixes."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (manifest.changelog.isNotEmpty()) {
                    Text(
                        text = "Release Notes",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.cyanAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        manifest.changelog.forEach { entry ->
                            Text(
                                text = "• $entry",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                UpdateDownloadAndInstallStatusBlock(
                    downloadState = state.downloadState,
                    installState = state.installState
                )
            }
        },
        confirmButton = {
            UpdatePrimaryActionButton(
                downloadState = state.downloadState,
                installState = state.installState,
                canRequestInstalls = state.canRequestPackageInstalls,
                onUpdateNow = onUpdateNow,
                onInstallUpdate = onInstallUpdate,
                onGrantInstallPermission = onGrantInstallPermission,
                onOpenDownloadInBrowser = onOpenDownloadInBrowser,
                testTag = "dialog_update_primary_btn"
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismissLater,
                modifier = Modifier.testTag("dialog_update_later_btn")
            ) {
                Text(
                    text = "Later",
                    color = ext.subtleText
                )
            }
        }
    )
}

@Composable
fun MandatoryUpdateGuardBanner(
    manifest: RemoteVersionManifest,
    onOpenUpdateSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onOpenUpdateSettings() }
            .testTag("mandatory_update_guard_banner"),
        shape = RoundedCornerShape(14.dp),
        color = ext.danger.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.WarningAmber,
                contentDescription = "Mandatory update required",
                tint = ext.danger,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Update to v${manifest.versionName} Required",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Minimum supported version is ${manifest.minSupportedVersion}. Tap to download and verify the signed APK.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.subtleText
                )
            }
            Text(
                text = "UPDATE",
                style = MaterialTheme.typography.labelLarge,
                color = ext.cyanAccent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun SettingsSoftwareUpdateCard(
    state: AppUpdateUiState,
    onCheckForUpdates: () -> Unit,
    onDownloadOrRetry: () -> Unit,
    onInstallUpdate: () -> Unit,
    onGrantInstallPermission: () -> Unit,
    onOpenGitHubRepo: () -> Unit,
    onUpdateRepoSlug: (String, String) -> Unit,
    onOpenDownloadInBrowser: (() -> Unit)? = null
) {
    val ext = LocalBlackExtendedColors.current
    var showRepoConfigDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Current Version + Package ID chip (stacked cleanly so version text never wraps vertically)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Filled.SystemUpdate,
                        contentDescription = null,
                        tint = ext.cyanAccent
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Current Version",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "v${state.installedVersionName} (code ${state.installedVersionCode})",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.cyanAccent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HonestStatusChip(
                    label = state.applicationId,
                    accentColor = ext.subtleText
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Last Checked",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.subtleText
                    )
                    Text(
                        text = formatLastCheckedTimestamp(state.lastCheckedEpochMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Button(
                    onClick = onCheckForUpdates,
                    enabled = state.availability !is UpdateAvailability.Checking,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.cyanAccent,
                        contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_check_updates_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (state.availability is UpdateAvailability.Checking) {
                            "Checking..."
                        } else {
                            "Check for Updates"
                        }
                    )
                }
            }

            // Availability Status Banner
            when (val avail = state.availability) {
                UpdateAvailability.Idle -> {
                    Text(
                        text = "Checks GitHub Releases over HTTPS with SHA-256 verification.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText
                    )
                }
                UpdateAvailability.Checking -> {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = ext.cyanAccent,
                        trackColor = ext.elevatedSurface
                    )
                }
                is UpdateAvailability.UpToDate -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.success.copy(alpha = 0.11f),
                        border = BorderStroke(1.dp, ext.success.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = ext.success,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "You are using the latest version.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                is UpdateAvailability.Error -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.warning.copy(alpha = 0.11f),
                        border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.38f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = ext.warning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = avail.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                is UpdateAvailability.UpdateAvailable -> {
                    val manifest = avail.manifest
                    HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "New Version Available: v${manifest.versionName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ext.cyanAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Build ${manifest.versionCode} · ${formatApkFileSize(manifest.fileSizeBytes)}" +
                                        if (avail.fromCache) " · Cached" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText
                                )
                            }
                            if (manifest.mandatory) {
                                HonestStatusChip(
                                    label = if (avail.isMandatoryBlocked) "MANDATORY" else "CRITICAL",
                                    accentColor = if (avail.isMandatoryBlocked) ext.danger else ext.warning
                                )
                            }
                        }

                        if (manifest.changelog.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ext.elevatedSurface,
                                border = BorderStroke(1.dp, ext.cardBorder)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Release Notes",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ext.cyanAccent,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    manifest.changelog.forEach { line ->
                                        Text(
                                            text = "• $line",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        UpdateDownloadAndInstallStatusBlock(
                            downloadState = state.downloadState,
                            installState = state.installState
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            UpdatePrimaryActionButton(
                                downloadState = state.downloadState,
                                installState = state.installState,
                                canRequestInstalls = state.canRequestPackageInstalls,
                                onUpdateNow = onDownloadOrRetry,
                                onInstallUpdate = onInstallUpdate,
                                onGrantInstallPermission = onGrantInstallPermission,
                                onOpenDownloadInBrowser = onOpenDownloadInBrowser,
                                testTag = "settings_update_action_btn"
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = ext.divider)

            // GitHub Repository Link + Repo Configuration
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("settings_github_repo_link")
                    .clickable { onOpenGitHubRepo() }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                    contentDescription = "Open GitHub Repository",
                    tint = ext.cyanAccent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "GitHub Releases Repository",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (state.repoConfig.isConfigured) {
                            "${state.repoConfig.repositoryWebUrl} (${state.repoConfig.normalizedBranch})"
                        } else {
                            "Owner not configured (tap pencil to set GitHub owner)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { showRepoConfigDialog = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_edit_github_repo_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Configure GitHub Repository",
                        tint = ext.cyanAccent
                    )
                }
            }
        }
    }

    if (showRepoConfigDialog) {
        var ownerInput by remember(showRepoConfigDialog, state.repoConfig.owner) {
            mutableStateOf(state.repoConfig.owner)
        }
        var repoInput by remember(showRepoConfigDialog, state.repoConfig.repo) {
            mutableStateOf(state.repoConfig.repo)
        }
        AlertDialog(
            onDismissRequest = { showRepoConfigDialog = false },
            containerColor = ext.elevatedSurface,
            title = { Text("GitHub Update Source") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Configure the GitHub repository hosting BLACK-MESSENGER releases and version.json.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText
                    )
                    OutlinedTextField(
                        value = ownerInput,
                        onValueChange = { ownerInput = it },
                        label = { Text("GitHub Owner / Username") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("github_owner_input")
                    )
                    OutlinedTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        label = { Text("Repository Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("github_repo_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateRepoSlug(ownerInput, repoInput)
                        showRepoConfigDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.cyanAccent,
                        contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                    ),
                    modifier = Modifier.testTag("save_github_repo_btn")
                ) {
                    Text("Save & Check")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRepoConfigDialog = false }) {
                    Text("Cancel", color = ext.subtleText)
                }
            }
        )
    }
}

@Composable
private fun UpdateDownloadAndInstallStatusBlock(
    downloadState: ApkDownloadState,
    installState: ApkInstallState
) {
    val ext = LocalBlackExtendedColors.current

    when (downloadState) {
        ApkDownloadState.Idle -> Unit
        is ApkDownloadState.Downloading -> {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Downloading APK...",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.cyanAccent
                    )
                    Text(
                        text = buildString {
                            append("${downloadState.progressPercent}% · ")
                            append(formatApkFileSize(downloadState.downloadedBytes))
                            downloadState.totalBytes?.let {
                                append(" / ")
                                append(formatApkFileSize(it))
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.subtleText
                    )
                }
                LinearProgressIndicator(
                    progress = { (downloadState.progressPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = ext.cyanAccent,
                    trackColor = ext.elevatedSurface
                )
            }
        }
        is ApkDownloadState.VerifyingChecksum -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Security, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(16.dp))
                Text(
                    text = "Verifying SHA-256 signature (${formatApkFileSize(downloadState.totalBytes)})...",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.cyanAccent
                )
            }
        }
        is ApkDownloadState.ReadyToInstall -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ext.success.copy(alpha = 0.11f),
                border = BorderStroke(1.dp, ext.success.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = ext.success, modifier = Modifier.size(18.dp))
                    Text(
                        text = "APK downloaded & SHA-256 verified (${formatApkFileSize(downloadState.fileSizeBytes)}). Ready to install. If Google Play Protect prompts, choose More details -> Install anyway.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        is ApkDownloadState.Failed -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ext.danger.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.4f))
            ) {
                Text(
                    text = downloadState.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }

    when (installState) {
        ApkInstallState.Idle -> Unit
        ApkInstallState.NeedsInstallPermission -> {
            Text(
                text = "Android requires permission to install updates from BLACK MESSENGER (Unknown app sources). Grant permission to continue.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.warning
            )
        }
        ApkInstallState.LaunchingInstaller -> {
            Text(
                text = "Preparing Android package installer session...",
                style = MaterialTheme.typography.bodySmall,
                color = ext.cyanAccent
            )
        }
        is ApkInstallState.AwaitingUserConsent -> {
            Text(
                text = "Waiting for Android system package installer confirmation. If Play Protect asks, tap More details -> Install anyway.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.cyanAccent
            )
        }
        is ApkInstallState.Installed -> {
            Text(
                text = "Update to v${installState.versionName} confirmed by Android.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.success,
                fontWeight = FontWeight.SemiBold
            )
        }
        is ApkInstallState.Cancelled -> {
            Text(
                text = installState.message,
                style = MaterialTheme.typography.bodySmall,
                color = ext.warning
            )
        }
        is ApkInstallState.Failed -> {
            val guidance = if (installState.kind == com.example.update.model.InstallErrorKind.SIGNATURE_MISMATCH) {
                "${installState.reason}\n\nFix: Uninstall any earlier debug/test build with a different signing certificate first, or download the official signed APK in your browser."
            } else {
                installState.reason
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ext.danger.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.4f))
            ) {
                Text(
                    text = guidance,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}

@Composable
private fun UpdatePrimaryActionButton(
    downloadState: ApkDownloadState,
    installState: ApkInstallState,
    canRequestInstalls: Boolean,
    onUpdateNow: () -> Unit,
    onInstallUpdate: () -> Unit,
    onGrantInstallPermission: () -> Unit,
    onOpenDownloadInBrowser: (() -> Unit)? = null,
    testTag: String
) {
    val ext = LocalBlackExtendedColors.current
    val buttonContentColor = if (ext.isDark) Color(0xFF05070A) else Color.White

    when {
        downloadState is ApkDownloadState.Downloading ||
            downloadState is ApkDownloadState.VerifyingChecksum -> {
            OutlinedButton(
                onClick = {},
                enabled = false,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(testTag)
            ) {
                Text("Preparing...")
            }
        }
        downloadState is ApkDownloadState.ReadyToInstall &&
            installState is ApkInstallState.LaunchingInstaller -> {
            OutlinedButton(
                onClick = {},
                enabled = false,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(testTag)
            ) {
                Text("Opening Installer...")
            }
        }
        downloadState is ApkDownloadState.ReadyToInstall &&
            (installState is ApkInstallState.NeedsInstallPermission || !canRequestInstalls) -> {
            Button(
                onClick = onGrantInstallPermission,
                colors = ButtonDefaults.buttonColors(containerColor = ext.warning, contentColor = Color(0xFF05070A)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(testTag)
            ) {
                Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Allow App Installs")
            }
        }
        downloadState is ApkDownloadState.ReadyToInstall &&
            installState is ApkInstallState.Failed -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onOpenDownloadInBrowser != null) {
                    OutlinedButton(
                        onClick = onOpenDownloadInBrowser,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${testTag}_browser")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Browser APK")
                    }
                }
                Button(
                    onClick = onInstallUpdate,
                    colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = buttonContentColor),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(testTag)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retry Install")
                }
            }
        }
        downloadState is ApkDownloadState.ReadyToInstall -> {
            Button(
                onClick = onInstallUpdate,
                colors = ButtonDefaults.buttonColors(containerColor = ext.success, contentColor = Color(0xFF05070A)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(testTag)
            ) {
                Icon(Icons.Filled.InstallMobile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (installState is ApkInstallState.AwaitingUserConsent) {
                        "Open Installer"
                    } else {
                        "Install Update"
                    }
                )
            }
        }
        downloadState is ApkDownloadState.Failed -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onOpenDownloadInBrowser != null) {
                    OutlinedButton(
                        onClick = onOpenDownloadInBrowser,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${testTag}_browser")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Browser APK")
                    }
                }
                Button(
                    onClick = onUpdateNow,
                    colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = buttonContentColor),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(testTag)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retry Download")
                }
            }
        }
        else -> {
            Button(
                onClick = onUpdateNow,
                colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = buttonContentColor),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(testTag)
            ) {
                Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Update Now")
            }
        }
    }
}

private fun formatLastCheckedTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return "Never checked"
    val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    return formatter.format(Date(epochMs))
}
