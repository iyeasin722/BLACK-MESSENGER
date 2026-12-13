package com.example.ui.videoplayer

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.tdlib.formatByteSize
import com.example.videoplayer.BlackVideoItem
import com.example.videoplayer.VideoDownloadProgress
import com.example.videoplayer.VideoLibraryTab
import com.example.videoplayer.VideoPlayerMath
import com.example.videoplayer.VideoSortOrder
import com.example.videoplayer.VideoSourceType
import java.io.File

@Composable
fun VideoPlayerLibraryScreen(
    state: VideoLibraryUiState,
    onBack: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectSortOrder: (VideoSortOrder) -> Unit,
    onSelectTab: (VideoLibraryTab) -> Unit,
    onSelectFolderFilter: (String?) -> Unit,
    onRefreshLibrary: () -> Unit,
    onAuthorizeFolder: (Uri) -> Unit,
    onRemoveAuthorizedFolder: (String) -> Unit,
    onImportPickedVideos: (List<Uri>) -> Unit,
    onRefreshChannelVideos: () -> Unit,
    onPlayVideo: (BlackVideoItem) -> Unit,
    onDownloadTelegramVideo: (BlackVideoItem) -> Unit,
    onSaveOffline: (BlackVideoItem) -> Unit,
    onDeleteVideo: (BlackVideoItem) -> Unit,
    onToggleFavorite: (BlackVideoItem) -> Unit,
    onDismissBanner: () -> Unit
) {
    var sortMenuOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<BlackVideoItem?>(null) }

    val pickVideosLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(25)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportPickedVideos(uris)
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            onAuthorizeFolder(treeUri)
        }
    }

    Scaffold(
        containerColor = PlayerSurfaceBg,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PlayerCardBg)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("video_library_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "BLACK VIDEO PLAYER",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = "BLACK MESSENGER · Media3 ExoPlayer",
                            style = MaterialTheme.typography.labelSmall,
                            color = PlayerCyan,
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = { searchOpen = !searchOpen },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("video_library_search_toggle_btn")
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = "Search videos", tint = Color.White)
                    }
                    Box {
                        IconButton(
                            onClick = { sortMenuOpen = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("video_library_sort_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort videos", tint = Color.White)
                        }
                        DropdownMenu(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false }
                        ) {
                            VideoSortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (state.sortOrder == order) "✓ ${order.label}" else order.label,
                                            fontWeight = if (state.sortOrder == order) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        sortMenuOpen = false
                                        onSelectSortOrder(order)
                                    }
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            if (state.selectedTab == VideoLibraryTab.CHANNELS) {
                                onRefreshChannelVideos()
                            } else {
                                onRefreshLibrary()
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("video_library_scan_btn")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Rescan library", tint = PlayerCyan)
                    }
                }

                if (searchOpen || state.searchQuery.isNotBlank()) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("Search videos, folders, or Telegram channels...", color = PlayerSubtle) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PlayerCyan,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("video_library_search_input")
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VideoLibraryTab.entries.forEach { tab ->
                        val selected = state.selectedTab == tab
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onSelectTab(tab) }
                                .testTag("video_tab_${tab.name.lowercase()}"),
                            shape = RoundedCornerShape(20.dp),
                            color = if (selected) PlayerCyan.copy(alpha = 0.18f) else PlayerSurfaceBg,
                            border = BorderStroke(1.dp, if (selected) PlayerCyan else Color.White.copy(alpha = 0.14f))
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) PlayerCyan else Color.White.copy(alpha = 0.85f),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(PlayerSurfaceBg),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 860.dp)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                pickVideosLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PlayerCyan,
                                contentColor = Color(0xFF050505)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("video_library_pick_videos_btn")
                        ) {
                            Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pick Videos", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { folderPickerLauncher.launch(null) },
                            border = BorderStroke(1.dp, PlayerCyan.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("video_library_authorize_folder_btn")
                        ) {
                            Icon(Icons.Filled.CreateNewFolder, contentDescription = null, tint = PlayerCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Folder", color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                if (state.bannerMessage != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PlayerCardBg,
                            border = BorderStroke(1.dp, PlayerCyan.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = state.bannerMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onDismissBanner) {
                                    Text("Dismiss", color = PlayerCyan)
                                }
                            }
                        }
                    }
                }

                if (state.isScanning || state.isLoadingChannels) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = PlayerCyan, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (state.isLoadingChannels) "Syncing authorized Telegram channel videos..." else "Scanning authorized video media...",
                                style = MaterialTheme.typography.bodySmall,
                                color = PlayerSubtle
                            )
                        }
                    }
                }

                if (state.selectedTab == VideoLibraryTab.FOLDERS) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Video Folders", style = MaterialTheme.typography.titleSmall, color = PlayerCyan, fontWeight = FontWeight.Bold)
                                if (state.selectedFolderFilter != null) {
                                    TextButton(onClick = { onSelectFolderFilter(null) }) {
                                        Text("Show All Folders", color = PlayerCyan)
                                    }
                                }
                            }
                            state.folderSummaries.forEach { folder ->
                                val isSel = state.selectedFolderFilter == folder.name
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSel) PlayerCyan.copy(alpha = 0.14f) else PlayerCardBg,
                                    border = BorderStroke(1.dp, if (isSel) PlayerCyan else Color.White.copy(alpha = 0.1f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectFolderFilter(if (isSel) null else folder.name) }
                                        .testTag("video_folder_card_${folder.name}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(Icons.Filled.Folder, contentDescription = null, tint = PlayerCyan)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(folder.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                            Text("${folder.count} video${if (folder.count == 1) "" else "s"}", style = MaterialTheme.typography.labelSmall, color = PlayerSubtle)
                                        }
                                        if (folder.treeUri != null) {
                                            TextButton(onClick = { onRemoveAuthorizedFolder(folder.treeUri) }) {
                                                Text("Revoke", color = Color(0xFFF87171), style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.selectedTab == VideoLibraryTab.CHANNELS && !state.isTelegramReady) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = PlayerCardBg,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Sign in to Telegram to stream or download authorized channel videos.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PlayerSubtle,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else if (state.displayedVideos.isEmpty() && !state.isScanning && !state.isLoadingChannels) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = PlayerCardBg,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("video_library_empty_state")
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Movie, contentDescription = null, tint = PlayerCyan, modifier = Modifier.size(36.dp))
                                Text(
                                    text = "No videos in ${state.selectedTab.label}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Use Pick Videos or Add Folder above, or browse authorized Telegram channels.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PlayerSubtle
                                )
                            }
                        }
                    }
                } else {
                    items(state.displayedVideos, key = { it.videoKey }) { item ->
                        VideoLibraryCard(
                            item = item,
                            transfer = item.telegramFileId?.let { state.transferByFileId[it] },
                            onPlay = { onPlayVideo(item) },
                            onDownload = { onDownloadTelegramVideo(item) },
                            onSaveOffline = { onSaveOffline(item) },
                            onDelete = { pendingDelete = item },
                            onToggleFavorite = { onToggleFavorite(item) }
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = PlayerCardBg,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Remove Video?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (item.sourceType == VideoSourceType.APP_OFFLINE) {
                        "Delete \"${item.title}\" permanently from Offline Videos?"
                    } else {
                        "Remove \"${item.title}\" from BLACK VIDEO PLAYER library?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDelete = null
                        onDeleteVideo(item)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444), contentColor = Color.White)
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = PlayerSubtle)
                }
            }
        )
    }
}

@Composable
private fun VideoLibraryCard(
    item: BlackVideoItem,
    transfer: VideoDownloadProgress?,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onSaveOffline: () -> Unit,
    onDelete: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = PlayerCardBg,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .testTag("video_item_card_${item.videoKey}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 112.dp, height = 68.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PlayerSurfaceBg),
                    contentAlignment = Alignment.Center
                ) {
                    val thumbFile = item.thumbnailPath?.let(::File)?.takeIf { it.exists() }
                    if (thumbFile != null) {
                        AsyncImage(
                            model = thumbFile,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Filled.Movie, contentDescription = null, tint = PlayerCyan, modifier = Modifier.size(28.dp))
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(4.dp)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    if (item.durationMs > 0L) {
                        Text(
                            text = VideoPlayerMath.formatDuration(item.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.Black.copy(alpha = 0.72f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(
                            item.telegramChannelTitle ?: item.folderName,
                            item.resolutionLabel.takeIf { it != "Unknown" },
                            item.formatLabel,
                            item.sizeBytes.takeIf { it > 0L }?.let(::formatByteSize)
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = PlayerSubtle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (item.isOfflineSaved) {
                            VideoBadgePill("Offline", PlayerCyan)
                        }
                        if (item.supportsStreaming) {
                            VideoBadgePill("Stream", Color(0xFF10B981))
                        }
                        if (item.isProtectedContent) {
                            VideoBadgePill("Protected", Color(0xFFF59E0B))
                        }
                    }
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("video_fav_btn_${item.videoKey}")
                ) {
                    Icon(
                        imageVector = if (item.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (item.isFavorite) "Unfavorite" else "Favorite",
                        tint = if (item.isFavorite) PlayerCyan else PlayerSubtle
                    )
                }
            }

            if (item.lastPositionMs > 1500L && item.durationMs > 0L) {
                val resumeFrac = (item.lastPositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { resumeFrac },
                    color = PlayerCyan,
                    trackColor = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            }

            if (transfer != null && transfer.isDownloading) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Telegram Download", style = MaterialTheme.typography.labelSmall, color = PlayerCyan)
                        Text(
                            "${formatByteSize(transfer.downloadedBytes)} / ${formatByteSize(transfer.totalBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = PlayerSubtle
                        )
                    }
                    LinearProgressIndicator(
                        progress = { transfer.fraction },
                        color = Color(0xFF10B981),
                        trackColor = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }
            }

            if (item.sourceType == VideoSourceType.TELEGRAM_CHANNEL ||
                item.sourceType == VideoSourceType.APP_OFFLINE ||
                item.sourceType == VideoSourceType.LOCAL_PICKED
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (item.sourceType == VideoSourceType.TELEGRAM_CHANNEL) {
                        if (item.isProtectedContent) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.Lock, contentDescription = "Protected content", tint = Color(0xFFF59E0B), modifier = Modifier.size(15.dp))
                                Text("Offline save blocked", style = MaterialTheme.typography.labelSmall, color = Color(0xFFF59E0B))
                            }
                        } else {
                            if (item.uriOrPath.isBlank() && transfer?.isDownloading != true) {
                                TextButton(onClick = onDownload) {
                                    Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = PlayerCyan, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Download", color = PlayerCyan)
                                }
                            }
                            TextButton(
                                onClick = onSaveOffline,
                                modifier = Modifier.testTag("video_save_offline_btn_${item.videoKey}")
                            ) {
                                Icon(Icons.Filled.DownloadDone, contentDescription = null, tint = PlayerCyan, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save Offline", color = PlayerCyan)
                            }
                        }
                    }
                    if (item.sourceType == VideoSourceType.APP_OFFLINE || item.sourceType == VideoSourceType.LOCAL_PICKED) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("video_delete_btn_${item.videoKey}")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete video", tint = Color(0xFFF87171))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoBadgePill(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(0.7.dp, color.copy(alpha = 0.55f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
