package com.example.ui.uploads

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.HonestStatusChip
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.SectionHeader
import com.example.core.model.ThemePreference
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors
import com.example.upload.UploadPipeline
import com.example.upload.UploadState
import com.example.upload.UploadTaskUi
import java.util.Locale

@Composable
fun UploadManagerScreen(
    showBackButton: Boolean = true,
    onBack: () -> Unit = {},
    viewModel: UploadManagerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.enqueueRealFile(uri)
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.enqueueRealFile(uri)
    }

    UploadManagerContent(
        state = state,
        showBackButton = showBackButton,
        onBack = onBack,
        onClearFinished = viewModel::clearFinished,
        onSelectTargetChat = viewModel::selectTargetChat,
        onPickMedia = {
            mediaPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
            )
        },
        onPickFile = { filePicker.launch(arrayOf("*/*")) },
        onPause = viewModel::pause,
        onResume = viewModel::resume,
        onCancel = viewModel::cancel
    )
}

@Composable
fun UploadManagerContent(
    state: UploadManagerUiState,
    showBackButton: Boolean = true,
    onBack: () -> Unit = {},
    onClearFinished: () -> Unit,
    onSelectTargetChat: (Long?) -> Unit = {},
    onPickMedia: () -> Unit,
    onPickFile: () -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit
) {
    val ext = LocalBlackExtendedColors.current

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            BlackMastheadBar(
                title = "TRANSFERS",
                subtitle = "${state.activeCount} ACTIVE · ${state.queuedCount} QUEUED · ${state.completedCount} DONE",
                showBack = showBackButton,
                onBack = onBack,
                backTestTag = "upload_back_btn",
                actions = {
                    IconButton(
                        onClick = onClearFinished,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("upload_clear_btn")
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear finished transfers", tint = ext.cyanAccent)
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(ext.voidBackground),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 6.dp,
                    bottom = if (showBackButton) 28.dp else 104.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    IntegrationBanner(
                        title = if (state.isNetworkOnline) "Telegram TDLib Transfer Queue (Online)" else "Offline — WorkManager Recovery Armed",
                        body = "All uploads and downloads run directly over official Telegram TDLib MTProto with real speed and ETA.",
                        tone = if (state.isNetworkOnline) BannerTone.SECURITY else BannerTone.WARNING
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TransferStatCard(
                            label = "ACTIVE",
                            value = state.activeCount.toString(),
                            accent = ext.cyanAccent,
                            modifier = Modifier.weight(1f)
                        )
                        TransferStatCard(
                            label = "QUEUED",
                            value = state.queuedCount.toString(),
                            accent = ext.warning,
                            modifier = Modifier.weight(1f)
                        )
                        TransferStatCard(
                            label = "COMPLETED",
                            value = state.completedCount.toString(),
                            accent = ext.success,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "TELEGRAM TDLIB PIPELINE",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ext.cyanAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                HonestStatusChip(label = "MTPROTO", accentColor = ext.telegramAccent)
                            }

                            if (state.isTelegramReady || state.availableChats.isNotEmpty()) {
                                Text(
                                    text = "Target Telegram Chat",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.subtleText
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = state.selectedTargetChatId == null,
                                        onClick = { onSelectTargetChat(null) },
                                        label = { Text("Saved Messages") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ext.cyanAccent.copy(alpha = 0.2f),
                                            selectedLabelColor = ext.cyanAccent
                                        )
                                    )
                                    state.availableChats.forEach { chat ->
                                        FilterChip(
                                            selected = state.selectedTargetChatId == chat.id,
                                            onClick = { onSelectTargetChat(chat.id) },
                                            label = { Text(chat.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = ext.cyanAccent.copy(alpha = 0.2f),
                                                selectedLabelColor = ext.cyanAccent
                                            )
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onPickMedia,
                                    enabled = state.isTelegramReady,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("upload_pick_media_btn"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ext.cyanAccent,
                                        contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                                    )
                                ) {
                                    Icon(Icons.Filled.Image, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Pick Media", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onPickFile,
                                    enabled = state.isTelegramReady,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, ext.cardBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("upload_pick_doc_btn")
                                ) {
                                    Icon(Icons.Filled.AttachFile, contentDescription = null, tint = ext.cyanAccent)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Pick File", color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                                }
                            }

                            if (!state.isTelegramReady) {
                                Text(
                                    text = "Sign in to Telegram to upload media and documents via MTProto.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.warning
                                )
                            }
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Telegram TDLib Transfers",
                        subtitle = "${state.tasks.size} total"
                    )
                }

                if (state.tasks.isEmpty()) {
                    item {
                        EmptyPipelineCard(
                            text = "No Telegram transfer tasks queued. Send media in a chat or select a file above."
                        )
                    }
                } else {
                    items(state.tasks, key = { it.id }) { task ->
                        UploadTaskCard(
                            task = task,
                            onPause = { onPause(task.id) },
                            onResume = { onResume(task.id) },
                            onCancel = { onCancel(task.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransferStatCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun EmptyPipelineCard(text: String) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = ext.subtleText,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun UploadTaskCard(
    task: UploadTaskUi,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val stateColor = when (task.state) {
        UploadState.COMPLETED -> ext.success
        UploadState.FAILED -> ext.danger
        UploadState.PAUSED -> ext.warning
        else -> ext.cyanAccent
    }

    val speedKb = task.speedBytesPerSec / 1024.0
    val speedMb = speedKb / 1024.0
    val dualSpeedText = String.format(Locale.US, "%.1f KB/s (%.2f MB/s)", speedKb, speedMb)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("upload_task_${task.id}"),
        shape = MaterialTheme.shapes.large,
        color = ext.cardSurface,
        border = BorderStroke(1.dp, stateColor.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${task.pipeline.label} · ${task.formattedBytes()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.cyanAccent
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HonestStatusChip(
                        label = "TDLIB MTPROTO",
                        accentColor = ext.success
                    )
                    HonestStatusChip(label = task.state.label.uppercase(), accentColor = stateColor)
                }
            }

            LinearProgressIndicator(
                progress = { task.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = stateColor,
                trackColor = ext.divider
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${task.progressPercent}% · $dualSpeedText",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.subtleText
                )
                Text(
                    text = "ETA ${task.formattedEta()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = stateColor,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (task.errorMessage != null) {
                Text(
                    text = task.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.danger
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val isLiveTdTransfer = task.id.startsWith("tdlib_")
                if (!isLiveTdTransfer && (task.state == UploadState.UPLOADING || task.state == UploadState.QUEUED)) {
                    OutlinedButton(
                        onClick = onPause,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Pause, contentDescription = "Pause")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pause")
                    }
                }
                if (!isLiveTdTransfer && (task.state == UploadState.PAUSED || task.state == UploadState.FAILED)) {
                    OutlinedButton(
                        onClick = onResume,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (task.state == UploadState.FAILED) Icons.Filled.Refresh else Icons.Filled.PlayArrow,
                            contentDescription = "Resume or Retry"
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (task.state == UploadState.FAILED) "Retry" else "Resume")
                    }
                }
                if (task.state != UploadState.COMPLETED && task.state != UploadState.CANCELLED) {
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Cancel, contentDescription = "Cancel", tint = ext.danger)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cancel", color = ext.danger)
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun UploadDashboardDarkPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        UploadManagerContent(
            state = UploadManagerUiState(
                isNetworkOnline = true,
                isTelegramReady = true,
                activeCount = 1,
                queuedCount = 0,
                completedCount = 0,
                tasks = listOf(
                    UploadTaskUi(
                        id = "tdlib_101",
                        pipeline = UploadPipeline.TELEGRAM_TDLIB,
                        targetChatId = "777000",
                        fileUri = "content://media/external/video/101",
                        fileName = "telegram_release_clip.mp4",
                        mimeType = "video/mp4",
                        totalBytes = 18L * 1024 * 1024,
                        uploadedBytes = 6L * 1024 * 1024,
                        speedBytesPerSec = 1_450_000.0,
                        etaSeconds = 9L,
                        state = UploadState.UPLOADING,
                        attemptCount = 1,
                        isDryRun = false,
                        errorMessage = null
                    )
                )
            ),
            onBack = {},
            onClearFinished = {},
            onPickMedia = {},
            onPickFile = {},
            onPause = {},
            onResume = {},
            onCancel = {}
        )
    }
}
