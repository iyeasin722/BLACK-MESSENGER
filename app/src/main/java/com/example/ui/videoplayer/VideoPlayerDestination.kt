package com.example.ui.videoplayer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun VideoPlayerDestination(
    initialVideoKey: String? = null,
    onBack: () -> Unit,
    viewModel: VideoPlayerViewModel = hiltViewModel()
) {
    val libraryState by viewModel.uiState.collectAsStateWithLifecycle()
    val snapshot by viewModel.playbackSnapshot.collectAsStateWithLifecycle()
    var isPlayerVisible by remember(initialVideoKey) { mutableStateOf(initialVideoKey != null) }

    LaunchedEffect(initialVideoKey, libraryState.displayedVideos) {
        if (!initialVideoKey.isNullOrBlank() && snapshot.activeVideo == null) {
            viewModel.openVideoByKey(initialVideoKey)
        }
    }

    if (isPlayerVisible && snapshot.activeVideo != null) {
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF050505)),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                color = Color(0xFF06B6D4)
            )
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
