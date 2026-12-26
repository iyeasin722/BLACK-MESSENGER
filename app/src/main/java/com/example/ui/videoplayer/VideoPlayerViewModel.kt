package com.example.ui.videoplayer

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.ExoPlayer
import com.example.core.data.local.BmVideoDao
import com.example.core.data.local.BmVideoFolderEntity
import com.example.core.data.local.BmVideoLibraryEntity
import com.example.core.data.local.BmVideoPlaybackEntity
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibChannelVideoItem
import com.example.tdlib.TdLibFileTransfer
import com.example.tdlib.TelegramRepository
import com.example.videoplayer.BlackVideoEngineManager
import com.example.videoplayer.BlackVideoItem
import com.example.videoplayer.VideoDownloadProgress
import com.example.videoplayer.VideoLibraryTab
import com.example.videoplayer.VideoMetadataAndLibraryScanner
import com.example.videoplayer.VideoPlaybackSnapshot
import com.example.videoplayer.VideoResizeOption
import com.example.videoplayer.VideoSortOrder
import com.example.videoplayer.VideoSourceType
import com.example.videoplayer.VideoTrackUi
import com.example.videoplayer.toDomain
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class VideoFolderSummaryUi(
    val name: String,
    val count: Int,
    val treeUri: String? = null
)

data class VideoLibraryUiState(
    val searchQuery: String = "",
    val sortOrder: VideoSortOrder = VideoSortOrder.NEWEST,
    val selectedTab: VideoLibraryTab = VideoLibraryTab.LIBRARY,
    val selectedFolderFilter: String? = null,
    val displayedVideos: List<BlackVideoItem> = emptyList(),
    val folderSummaries: List<VideoFolderSummaryUi> = emptyList(),
    val authorizedFolders: List<BmVideoFolderEntity> = emptyList(),
    val transferByFileId: Map<Int, VideoDownloadProgress> = emptyMap(),
    val isTelegramReady: Boolean = false,
    val isScanning: Boolean = false,
    val isLoadingChannels: Boolean = false,
    val bannerMessage: String? = null
)

@HiltViewModel
class VideoPlayerViewModel @Inject constructor(
    private val videoDao: BmVideoDao,
    private val scanner: VideoMetadataAndLibraryScanner,
    private val engineManager: BlackVideoEngineManager,
    private val telegramRepository: TelegramRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val sortOrder = MutableStateFlow(VideoSortOrder.NEWEST)
    private val selectedTab = MutableStateFlow(VideoLibraryTab.LIBRARY)
    private val selectedFolderFilter = MutableStateFlow<String?>(null)
    private val isScanning = MutableStateFlow(false)
    private val isLoadingChannels = MutableStateFlow(false)
    private val channelVideos = MutableStateFlow<List<TdLibChannelVideoItem>>(emptyList())
    private val bannerMessage = MutableStateFlow<String?>(null)
    private var allCombinedVideos: List<BlackVideoItem> = emptyList()

    val playbackSnapshot: StateFlow<VideoPlaybackSnapshot> = engineManager.snapshot

    val uiState: StateFlow<VideoLibraryUiState> = combine<Any?, VideoLibraryUiState>(
        videoDao.observeLibraryVideos(),
        videoDao.observeAllPlaybackStates(),
        videoDao.observeAuthorizedFolders(),
        channelVideos,
        telegramRepository.fileTransfers,
        searchQuery,
        sortOrder,
        selectedTab,
        selectedFolderFilter,
        isScanning,
        isLoadingChannels,
        bannerMessage,
        telegramRepository.authState
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val libraryRows = values[0] as List<BmVideoLibraryEntity>
        @Suppress("UNCHECKED_CAST")
        val playbackRows = values[1] as List<BmVideoPlaybackEntity>
        @Suppress("UNCHECKED_CAST")
        val safFolders = values[2] as List<BmVideoFolderEntity>
        @Suppress("UNCHECKED_CAST")
        val tgChannelRows = values[3] as List<TdLibChannelVideoItem>
        @Suppress("UNCHECKED_CAST")
        val transfers = values[4] as List<TdLibFileTransfer>
        val query = values[5] as String
        val sort = values[6] as VideoSortOrder
        val tab = values[7] as VideoLibraryTab
        val folderFilter = values[8] as String?
        val scanning = values[9] as Boolean
        val loadingChannels = values[10] as Boolean
        val banner = values[11] as String?
        val authState = values[12]

        val playbackByKey = playbackRows.associateBy { it.videoKey }
        val transferMap = transfers.associate { tr ->
            tr.fileId to VideoDownloadProgress(
                fileId = tr.fileId,
                downloadedBytes = tr.transferredBytes,
                totalBytes = maxOf(tr.totalBytes, 1L),
                isDownloading = tr.isActive && !tr.isCompleted,
                isCompleted = tr.isCompleted,
                localPath = tr.localPath,
                supportsStreaming = true,
                error = tr.errorMessage
            )
        }

        val mergedLibrary = libraryRows.map { entity ->
            val pb = playbackByKey[entity.videoKey]
            val domain = entity.toDomain()
            if (pb != null) {
                domain.copy(
                    lastPositionMs = pb.lastPositionMs,
                    playbackSpeed = pb.playbackSpeed,
                    subtitleOffsetMs = pb.subtitleOffsetMs,
                    externalSubtitleUri = pb.externalSubtitleUri,
                    externalSubtitleName = pb.externalSubtitleName,
                    resizeMode = runCatching { VideoResizeOption.valueOf(pb.resizeModeName) }.getOrDefault(VideoResizeOption.FIT),
                    isFavorite = pb.isFavorite,
                    playCount = pb.playCount,
                    lastPlayedEpochMs = pb.lastPlayedEpochMs
                )
            } else {
                domain
            }
        }

        val mappedChannels = tgChannelRows.map { ch ->
            val key = "tg_${ch.chatId}_${ch.messageId}_${ch.fileId}"
            val pb = playbackByKey[key]
            val dl = transferMap[ch.fileId]
            val resolvedPath = dl?.localPath?.takeIf { File(it).exists() }
                ?: ch.localPath?.takeIf { File(it).exists() }
                ?: ""
            BlackVideoItem(
                videoKey = key,
                sourceType = VideoSourceType.TELEGRAM_CHANNEL,
                title = ch.fileName,
                folderName = ch.channelTitle,
                uriOrPath = resolvedPath,
                mimeType = ch.mimeType,
                durationMs = ch.durationSec.toLong() * 1000L,
                width = ch.width,
                height = ch.height,
                sizeBytes = ch.sizeBytes,
                thumbnailPath = ch.thumbnailLocalPath,
                telegramChatId = ch.chatId,
                telegramMessageId = ch.messageId,
                telegramFileId = ch.fileId,
                telegramChannelTitle = ch.channelTitle,
                supportsStreaming = ch.supportsStreaming,
                isProtectedContent = ch.isProtectedContent,
                isOfflineSaved = false,
                lastPositionMs = pb?.lastPositionMs ?: 0L,
                playbackSpeed = pb?.playbackSpeed ?: 1.0f,
                subtitleOffsetMs = pb?.subtitleOffsetMs ?: 0L,
                externalSubtitleUri = pb?.externalSubtitleUri,
                externalSubtitleName = pb?.externalSubtitleName,
                resizeMode = pb?.resizeModeName?.let { runCatching { VideoResizeOption.valueOf(it) }.getOrNull() }
                    ?: VideoResizeOption.FIT,
                isFavorite = pb?.isFavorite ?: false,
                playCount = pb?.playCount ?: 0,
                lastPlayedEpochMs = pb?.lastPlayedEpochMs ?: 0L,
                modifiedEpochMs = ch.dateSec.toLong() * 1000L
            )
        }

        val allCombined = (mergedLibrary + mappedChannels).distinctBy { it.videoKey }
        allCombinedVideos = allCombined

        val folderSummaries = allCombined
            .groupBy { it.folderName }
            .map { (name, items) ->
                VideoFolderSummaryUi(
                    name = name,
                    count = items.size,
                    treeUri = safFolders.firstOrNull { it.displayName == name }?.treeUri
                )
            }
            .sortedByDescending { it.count }

        val tabFiltered = when (tab) {
            VideoLibraryTab.LIBRARY -> allCombined
            VideoLibraryTab.FOLDERS -> if (folderFilter.isNullOrBlank()) allCombined else allCombined.filter { it.folderName == folderFilter }
            VideoLibraryTab.RECENT -> allCombined.sortedByDescending { it.modifiedEpochMs }.take(40)
            VideoLibraryTab.FAVORITES -> allCombined.filter { it.isFavorite }
            VideoLibraryTab.HISTORY -> allCombined.filter { it.lastPlayedEpochMs > 0L }
                .sortedByDescending { it.lastPlayedEpochMs }
            VideoLibraryTab.OFFLINE -> mergedLibrary.filter { it.isOfflineSaved && !it.isProtectedContent }
            VideoLibraryTab.CHANNELS -> mappedChannels
        }

        val queryTrim = query.trim()
        val searched = if (queryTrim.isBlank()) {
            tabFiltered
        } else {
            tabFiltered.filter { item ->
                item.title.contains(queryTrim, ignoreCase = true) ||
                    item.folderName.contains(queryTrim, ignoreCase = true) ||
                    (item.telegramChannelTitle?.contains(queryTrim, ignoreCase = true) == true) ||
                    item.formatLabel.contains(queryTrim, ignoreCase = true)
            }
        }

        val sorted = if (tab == VideoLibraryTab.HISTORY) {
            searched
        } else {
            when (sort) {
                VideoSortOrder.NEWEST -> searched.sortedByDescending { it.modifiedEpochMs }
                VideoSortOrder.NAME_ASC -> searched.sortedBy { it.title.lowercase() }
                VideoSortOrder.SIZE_DESC -> searched.sortedByDescending { it.sizeBytes }
                VideoSortOrder.DURATION_DESC -> searched.sortedByDescending { it.durationMs }
            }
        }

        VideoLibraryUiState(
            searchQuery = query,
            sortOrder = sort,
            selectedTab = tab,
            selectedFolderFilter = folderFilter,
            displayedVideos = sorted,
            folderSummaries = folderSummaries,
            authorizedFolders = safFolders,
            transferByFileId = transferMap,
            isTelegramReady = authState is TdLibAuthState.Ready,
            isScanning = scanning,
            isLoadingChannels = loadingChannels,
            bannerMessage = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VideoLibraryUiState()
    )

    init {
        refreshLibrary()
        if (telegramRepository.authState.value is TdLibAuthState.Ready) {
            refreshChannelVideos()
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setSortOrder(order: VideoSortOrder) {
        sortOrder.value = order
    }

    fun selectTab(tab: VideoLibraryTab) {
        selectedTab.value = tab
        if (tab != VideoLibraryTab.FOLDERS) {
            selectedFolderFilter.value = null
        }
        if (tab == VideoLibraryTab.CHANNELS && channelVideos.value.isEmpty() &&
            telegramRepository.authState.value is TdLibAuthState.Ready
        ) {
            refreshChannelVideos()
        }
    }

    fun selectFolderFilter(folderName: String?) {
        selectedFolderFilter.value = folderName
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            isScanning.value = true
            runCatching { scanner.refreshAuthorizedLibrary() }
                .onFailure { err -> bannerMessage.value = err.message ?: "Scan failed." }
            isScanning.value = false
        }
    }

    fun authorizeFolder(treeUri: Uri) {
        viewModelScope.launch {
            isScanning.value = true
            scanner.authorizeAndScanFolder(treeUri)
                .onSuccess { count ->
                    bannerMessage.value = "Authorized folder scanned ($count videos)."
                }
                .onFailure { err ->
                    bannerMessage.value = err.message ?: "Could not access selected folder."
                }
            isScanning.value = false
        }
    }

    fun removeAuthorizedFolder(treeUri: String) {
        viewModelScope.launch {
            scanner.removeAuthorizedFolder(treeUri)
            scanner.refreshAuthorizedLibrary()
        }
    }

    fun importPickedVideos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            isScanning.value = true
            val count = scanner.importPickedMediaUris(uris)
            bannerMessage.value = if (count > 0) {
                "Added $count video${if (count == 1) "" else "s"} to library."
            } else {
                "No playable video metadata found in selection."
            }
            isScanning.value = false
        }
    }

    fun refreshChannelVideos(query: String = "") {
        viewModelScope.launch {
            isLoadingChannels.value = true
            telegramRepository.loadAuthorizedChannelVideos(query = query)
                .onSuccess { items -> channelVideos.value = items }
                .onFailure { err -> bannerMessage.value = err.message ?: "Unable to load Telegram channel videos." }
            isLoadingChannels.value = false
        }
    }

    fun downloadTelegramVideo(item: BlackVideoItem) {
        val fid = item.telegramFileId ?: return
        viewModelScope.launch {
            telegramRepository.downloadMediaFile(
                fileId = fid,
                chatId = item.telegramChatId,
                fileName = item.title,
                mimeType = item.mimeType
            ).onFailure { err ->
                bannerMessage.value = err.message ?: "Unable to start Telegram download."
            }
        }
    }

    fun saveChannelVideoOffline(item: BlackVideoItem) {
        if (item.isProtectedContent) {
            bannerMessage.value = "Offline saving is blocked by Telegram protected content restrictions."
            return
        }
        val fid = item.telegramFileId
        val tdStatus = fid?.let { telegramRepository.snapshotLatestFile(it) }
        val localPath = tdStatus?.localPath?.takeIf { File(it).exists() }
            ?: item.uriOrPath.takeIf { it.isNotBlank() && File(it).exists() }
        val isFileCompleted = if (tdStatus != null) {
            tdStatus.isDownloadingCompleted
        } else {
            item.uriOrPath.isNotBlank() && !item.uriOrPath.startsWith("tdlib://") && File(item.uriOrPath).exists()
        }
        val completed = isFileCompleted && localPath != null
        if (!completed) {
            if (fid != null) {
                downloadTelegramVideo(item)
                bannerMessage.value = "Downloading video from Telegram. Tap Save Offline again once complete."
            } else {
                bannerMessage.value = "Download the video first before saving offline."
            }
            return
        }
        viewModelScope.launch {
            scanner.saveCompletedFileForOffline(
                sourceFile = File(localPath),
                desiredFileName = item.title,
                mimeType = item.mimeType,
                telegramChatId = item.telegramChatId,
                telegramMessageId = item.telegramMessageId,
                telegramFileId = fid,
                channelTitle = item.telegramChannelTitle,
                isProtectedContent = item.isProtectedContent
            ).onSuccess {
                bannerMessage.value = "Saved \"${item.title}\" to Offline Videos."
                scanner.refreshAuthorizedLibrary()
            }.onFailure { err ->
                bannerMessage.value = err.message ?: "Could not save offline copy."
            }
        }
    }

    fun deleteVideo(item: BlackVideoItem) {
        viewModelScope.launch {
            if (playbackSnapshot.value.activeVideo?.videoKey == item.videoKey) {
                engineManager.stopPlaybackCompletely()
            }
            scanner.deleteOfflineOrLibraryVideo(item)
                .onSuccess { bannerMessage.value = "Removed \"${item.title}\" from library." }
                .onFailure { err -> bannerMessage.value = err.message ?: "Could not delete video." }
        }
    }

    fun playVideo(item: BlackVideoItem, startFromBeginning: Boolean = false) {
        engineManager.openVideo(item, startFromBeginning)
    }

    fun openVideoByKey(videoKey: String): Boolean {
        if (playbackSnapshot.value.activeVideo?.videoKey == videoKey) return true
        val match = allCombinedVideos.firstOrNull { it.videoKey == videoKey }
            ?: uiState.value.displayedVideos.firstOrNull { it.videoKey == videoKey }
        if (match != null) {
            playVideo(match)
            return true
        }
        return false
    }

    fun getPlayer(): ExoPlayer = engineManager.getOrCreatePlayer()
    fun togglePlayPause() = engineManager.togglePlayPause()
    fun seekTo(positionMs: Long) = engineManager.seekTo(positionMs)
    fun seekBy(deltaMs: Long) = engineManager.seekBy(deltaMs)
    fun setPlaybackSpeed(speed: Float) = engineManager.setPlaybackSpeed(speed)
    fun setResizeMode(mode: VideoResizeOption) = engineManager.setResizeMode(mode)
    fun cycleResizeMode(): VideoResizeOption = engineManager.cycleResizeMode()
    fun selectAudioTrack(track: VideoTrackUi) = engineManager.selectAudioTrack(track)
    fun selectEmbeddedSubtitleTrack(track: VideoTrackUi?) = engineManager.selectEmbeddedSubtitleTrack(track)
    fun attachExternalSubtitle(uri: Uri) = engineManager.attachExternalSubtitle(uri)
    fun clearExternalSubtitle() = engineManager.clearExternalSubtitle()
    fun adjustSubtitleOffset(deltaMs: Long) = engineManager.adjustSubtitleOffset(deltaMs)
    fun setBackgroundAudioEnabled(enabled: Boolean) = engineManager.setBackgroundAudioEnabled(enabled)
    fun toggleFavoriteForCurrent(): Boolean = engineManager.toggleFavoriteForCurrent()
    fun toggleFavorite(item: BlackVideoItem) = engineManager.toggleFavorite(item)
    fun stopPlaybackIfNotBackground() = engineManager.stopPlaybackIfNotBackground()
    fun stopPlaybackCompletely() = engineManager.stopPlaybackCompletely()

    fun dismissBanner() {
        bannerMessage.value = null
    }
}
