package com.example.ui.videoplayer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay

@Composable
fun VideoPlayerDestination(
    initialVideoKey: String? = null,
    onBack: () -> Unit,
    viewModel: VideoPlayerViewModel = hiltViewModel()
) {
    val libraryState by viewModel.uiState.collectAsStateWithLifecycle()
    val snapshot by viewModel.playbackSnapshot.collectAsStateWithLifecycle()
    var isPlayerVisible by remember(initialVideoKey) { mutableStateOf(initialVideoKey != null) }
    var missingVideoTimedOut by remember(initialVideoKey) { mutableStateOf(false) }

    LaunchedEffect(initialVideoKey, libraryState.displayedVideos, snapshot.activeVideo?.videoKey) {
        if (!initialVideoKey.isNullOrBlank() && snapshot.activeVideo?.videoKey != initialVideoKey) {
            val found = viewModel.openVideoByKey(initialVideoKey)
            if (!found) {
                delay(2_000L)
                if (snapshot.activeVideo?.videoKey != initialVideoKey) {
                    missingVideoTimedOut = true
                }
            } else {
                missingVideoTimedOut = false
            }
        }
    }

    if (isPlayerVisible && snapshot.activeVideo != null &&
        (initialVideoKey.isNullOrBlank() || snapshot.activeVideo?.videoKey == initialVideoKey)
    ) {
        BlackVideoPlayerScreen(
            player = viewModel.getPlayer(),
            snapshot = snapshot,
            onBack = {
                if (initialVideoKey != null) {
                    onBack()
                } else {
                    isPlayerVisible = false
                }
            },
            onTogglePlayPause = viewModel::togglePlayPause,
            onSeekTo = viewModel::seekTo,
            onSeekBy = viewModel::seekBy,
            onSelectSpeed = viewModel::setPlaybackSpeed,
            onCycleResizeMode = viewModel::cycleResizeMode,
            onSelectAudioTrack = viewModel::selectAudioTrack,
            onSelectEmbeddedSub = viewModel::selectEmbeddedSubtitleTrack,
            onAttachExternalSubtitle = viewModel::attachExternalSubtitle,
            onClearExternalSubtitle = viewModel::clearExternalSubtitle,
            onAdjustSubtitleOffset = viewModel::adjustSubtitleOffset,
            onToggleBackgroundAudio = viewModel::setBackgroundAudioEnabled,
            onToggleFavorite = { viewModel.toggleFavoriteForCurrent() },
            onStopIfNotBackground = viewModel::stopPlaybackIfNotBackground
        )
    } else if (isPlayerVisible) {
        BackHandler { onBack() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF050505))
                .statusBarsPadding()
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("player_loading_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            if (missingVideoTimedOut) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Unable to locate that video in the library.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    TextButton(
                        onClick = { isPlayerVisible = false },
                        modifier = Modifier.testTag("player_open_library_fallback_btn")
                    ) {
                        Text("Open Video Library", color = Color(0xFF06B6D4))
                    }
                }
            } else {
                CircularProgressIndicator(
                    color = Color(0xFF06B6D4),
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    } else {
        VideoPlayerLibraryScreen(
            state = libraryState,
            onBack = onBack,
            onSearchQueryChange = viewModel::updateSearchQuery,
            onSelectSortOrder = viewModel::setSortOrder,
            onSelectTab = viewModel::selectTab,
            onSelectFolderFilter = viewModel::selectFolderFilter,
            onRefreshLibrary = viewModel::refreshLibrary,
            onAuthorizeFolder = viewModel::authorizeFolder,
            onRemoveAuthorizedFolder = viewModel::removeAuthorizedFolder,
            onImportPickedVideos = viewModel::importPickedVideos,
            onRefreshChannelVideos = { viewModel.refreshChannelVideos(libraryState.searchQuery) },
            onPlayVideo = { item ->
                viewModel.playVideo(item)
                isPlayerVisible = true
            },
            onDownloadTelegramVideo = viewModel::downloadTelegramVideo,
            onSaveOffline = viewModel::saveChannelVideoOffline,
            onDeleteVideo = viewModel::deleteVideo,
            onToggleFavorite = viewModel::toggleFavorite,
            onDismissBanner = viewModel::dismissBanner
        )
    }
}
