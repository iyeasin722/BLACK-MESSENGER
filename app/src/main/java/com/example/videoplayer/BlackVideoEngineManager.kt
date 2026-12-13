@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.example.videoplayer

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.core.data.local.BmVideoDao
import com.example.core.data.local.BmVideoPlaybackEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BlackVideoEngineManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val videoDao: BmVideoDao,
    private val streamBridge: TdLibStreamBridge
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var player: ExoPlayer? = null
    private var openVideoJob: Job? = null
    private var progressTickerJob: Job? = null
    private var externalCues: List<TimedSubtitleCue> = emptyList()
    private var embeddedCueTexts: List<String> = emptyList()

    private val _snapshot = MutableStateFlow(VideoPlaybackSnapshot())
    val snapshot: StateFlow<VideoPlaybackSnapshot> = _snapshot.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncTelemetryFromPlayer()
            if (!isPlaying) {
                persistPlaybackProgressNow()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncTelemetryFromPlayer()
            if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_READY) {
                persistPlaybackProgressNow()
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            refreshTracksAndCodecs(tracks)
        }

        override fun onCues(cueGroup: CueGroup) {
            embeddedCueTexts = cueGroup.cues
                .mapNotNull { it.text?.toString()?.trim() }
                .filter { it.isNotBlank() }
            refreshMergedSubtitles()
        }

        override fun onPlayerError(error: PlaybackException) {
            val friendly = when (error.errorCode) {
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
                    "This video or audio codec is not supported by your Android device hardware/software decoders."
                else -> error.localizedMessage ?: "Playback failed (${error.errorCodeName})."
            }
            _snapshot.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = friendly
                )
            }
        }
    }

    fun getOrCreatePlayer(): ExoPlayer {
        player?.let { return it }
        val upstreamFactory = DefaultDataSource.Factory(context)
        val tdLibFactory = TdLibVideoDataSource.Factory(streamBridge)
        val routingFactory = DataSource.Factory {
            RoutingVideoDataSource(
                tdLibFactory = tdLibFactory,
                defaultFactory = upstreamFactory
            )
        }
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val exo = ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(routingFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
            .apply {
                addListener(playerListener)
            }
        player = exo
        return exo
    }

    fun openVideo(
        item: BlackVideoItem,
        startFromBeginning: Boolean = false
    ) {
        openVideoJob?.cancel()
        _snapshot.value = VideoPlaybackSnapshot(
            activeVideo = item,
            isPlaying = false,
            isBuffering = true,
            positionMs = if (startFromBeginning) 0L else item.lastPositionMs.coerceAtLeast(0L),
            durationMs = item.durationMs,
            playbackSpeed = VideoPlayerMath.clampSpeed(item.playbackSpeed),
            resizeMode = item.resizeMode,
            subtitleOffsetMs = item.subtitleOffsetMs,
            externalSubtitleName = item.externalSubtitleName,
            isBackgroundAudioMode = false
        )
        openVideoJob = scope.launch {
            val saved = withContext(Dispatchers.IO) { videoDao.getPlaybackState(item.videoKey) }
            val resolvedItem = item.copy(
                lastPositionMs = if (startFromBeginning) 0L else (saved?.lastPositionMs ?: item.lastPositionMs),
                playbackSpeed = saved?.playbackSpeed ?: item.playbackSpeed,
                subtitleOffsetMs = saved?.subtitleOffsetMs ?: item.subtitleOffsetMs,
                externalSubtitleUri = saved?.externalSubtitleUri ?: item.externalSubtitleUri,
                externalSubtitleName = saved?.externalSubtitleName ?: item.externalSubtitleName,
                resizeMode = saved?.resizeModeName?.let { name ->
                    runCatching { VideoResizeOption.valueOf(name) }.getOrNull()
                } ?: item.resizeMode,
                isFavorite = saved?.isFavorite ?: item.isFavorite,
                playCount = (saved?.playCount ?: item.playCount) + 1
            )

            externalCues = emptyList()
            embeddedCueTexts = emptyList()
            if (!resolvedItem.externalSubtitleUri.isNullOrBlank()) {
                loadExternalSubtitleInternal(Uri.parse(resolvedItem.externalSubtitleUri), persist = false)
            }

            val mediaUri = resolvePlayableUri(resolvedItem)
            if (mediaUri == null) {
                _snapshot.update {
                    it.copy(
                        activeVideo = resolvedItem,
                        isBuffering = false,
                        errorMessage = "Video source is not ready locally and Telegram streaming is unavailable for this file."
                    )
                }
                return@launch
            }
            val fid = resolvedItem.telegramFileId
            if (fid != null && fid > 0 && !resolvedItem.supportsStreaming &&
                mediaUri.scheme == TdLibVideoDataSource.SCHEME
            ) {
                withContext(Dispatchers.IO) {
                    streamBridge.ensureDownloadAt(fileId = fid, offset = 0L, priority = 32)
                }
            }

            val exo = getOrCreatePlayer()
            val mediaItem = MediaItem.Builder()
                .setMediaId(resolvedItem.videoKey)
                .setUri(mediaUri)
                .setMimeType(resolvedItem.mimeType.takeIf { it.startsWith("video/") })
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(resolvedItem.title)
                        .setArtist(resolvedItem.telegramChannelTitle ?: resolvedItem.folderName)
                        .build()
                )
                .build()

            exo.setMediaItem(mediaItem)
            val clampedSpeed = VideoPlayerMath.clampSpeed(resolvedItem.playbackSpeed)
            exo.playbackParameters = PlaybackParameters(clampedSpeed)
            val seekTarget = if (startFromBeginning) 0L else resolvedItem.lastPositionMs.coerceAtLeast(0L)
            if (seekTarget > 1500L && (resolvedItem.durationMs <= 0L || seekTarget < resolvedItem.durationMs - 2000L)) {
                exo.seekTo(seekTarget)
            }
            exo.prepare()
            exo.playWhenReady = true

            _snapshot.value = VideoPlaybackSnapshot(
                activeVideo = resolvedItem,
                isPlaying = true,
                isBuffering = true,
                positionMs = seekTarget,
                durationMs = resolvedItem.durationMs,
                playbackSpeed = clampedSpeed,
                resizeMode = resolvedItem.resizeMode,
                subtitleOffsetMs = resolvedItem.subtitleOffsetMs,
                externalSubtitleName = resolvedItem.externalSubtitleName,
                externalSubtitleCueCount = externalCues.size,
                isBackgroundAudioMode = false
            )

            upsertPlaybackRecord(resolvedItem, positionMs = seekTarget, incrementPlay = true)
            startProgressTicker()
        }
    }

    fun togglePlayPause() {
        val exo = player ?: return
        if (exo.playbackState == Player.STATE_ENDED) {
            exo.seekTo(0L)
            exo.playWhenReady = true
        } else if (exo.isPlaying) {
            exo.pause()
        } else {
            exo.play()
        }
        syncTelemetryFromPlayer()
    }

    fun seekTo(positionMs: Long) {
        val exo = player ?: return
        val dur = exo.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: _snapshot.value.durationMs
        val clamped = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        exo.seekTo(clamped)
        _snapshot.update { it.copy(positionMs = clamped) }
        refreshMergedSubtitles()
    }

    fun seekBy(deltaMs: Long) {
        val current = player?.currentPosition?.coerceAtLeast(0L) ?: _snapshot.value.positionMs
        val dur = player?.duration?.takeIf { it > 0L && it != C.TIME_UNSET } ?: _snapshot.value.durationMs
        seekTo(VideoPlayerMath.computeSeekTarget(current, deltaMs, dur))
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = VideoPlayerMath.clampSpeed(speed)
        player?.playbackParameters = PlaybackParameters(clamped)
        _snapshot.update { state ->
            state.copy(
                playbackSpeed = clamped,
                activeVideo = state.activeVideo?.copy(playbackSpeed = clamped)
            )
        }
        persistPlaybackProgressNow()
    }

    fun setResizeMode(mode: VideoResizeOption) {
        _snapshot.update { state ->
            state.copy(
                resizeMode = mode,
                activeVideo = state.activeVideo?.copy(resizeMode = mode)
            )
        }
        persistPlaybackProgressNow()
    }

    fun cycleResizeMode(): VideoResizeOption {
        val modes = VideoResizeOption.entries
        val cur = _snapshot.value.resizeMode
        val next = modes[(modes.indexOf(cur) + 1) % modes.size]
        setResizeMode(next)
        return next
    }

    fun selectAudioTrack(track: VideoTrackUi) {
        val exo = player ?: return
        val groups = exo.currentTracks.groups
        if (track.groupIndex !in groups.indices) return
        val mediaGroup = groups[track.groupIndex].mediaTrackGroup
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .setOverrideForType(TrackSelectionOverride(mediaGroup, track.trackIndex))
            .build()
    }

    fun selectEmbeddedSubtitleTrack(track: VideoTrackUi?) {
        val exo = player ?: return
        if (track == null) {
            exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
            embeddedCueTexts = emptyList()
            refreshMergedSubtitles()
            return
        }
        val groups = exo.currentTracks.groups
        if (track.groupIndex !in groups.indices) return
        val mediaGroup = groups[track.groupIndex].mediaTrackGroup
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(mediaGroup, track.trackIndex))
            .build()
    }

    fun attachExternalSubtitle(uri: Uri) {
        scope.launch {
            loadExternalSubtitleInternal(uri, persist = true)
            refreshMergedSubtitles()
        }
    }

    fun clearExternalSubtitle() {
        externalCues = emptyList()
        _snapshot.update { state ->
            state.copy(
                externalSubtitleName = null,
                externalSubtitleCueCount = 0,
                activeVideo = state.activeVideo?.copy(
                    externalSubtitleUri = null,
                    externalSubtitleName = null
                )
            )
        }
        refreshMergedSubtitles()
        persistPlaybackProgressNow()
    }

    fun adjustSubtitleOffset(deltaMs: Long) {
        setSubtitleOffset(_snapshot.value.subtitleOffsetMs + deltaMs)
    }

    fun setSubtitleOffset(offsetMs: Long) {
        val clamped = offsetMs.coerceIn(-15_000L, 15_000L)
        _snapshot.update { state ->
            state.copy(
                subtitleOffsetMs = clamped,
                activeVideo = state.activeVideo?.copy(subtitleOffsetMs = clamped)
            )
        }
        refreshMergedSubtitles()
        persistPlaybackProgressNow()
    }

    fun toggleFavoriteForCurrent(): Boolean {
        val current = _snapshot.value.activeVideo ?: return false
        val nextFav = !current.isFavorite
        val updated = current.copy(isFavorite = nextFav)
        _snapshot.update { it.copy(activeVideo = updated) }
        scope.launch {
            upsertPlaybackRecord(updated, positionMs = _snapshot.value.positionMs, incrementPlay = false)
        }
        return nextFav
    }

    fun toggleFavorite(item: BlackVideoItem) {
        scope.launch {
            val existing = withContext(Dispatchers.IO) { videoDao.getPlaybackState(item.videoKey) }
            val nextFav = !(existing?.isFavorite ?: item.isFavorite)
            val entity = (existing ?: BmVideoPlaybackEntity(
                videoKey = item.videoKey,
                title = item.title,
                uriOrPath = item.uriOrPath
            )).copy(
                title = item.title,
                uriOrPath = item.uriOrPath,
                isFavorite = nextFav
            )
            withContext(Dispatchers.IO) { videoDao.upsertPlaybackState(entity) }
            _snapshot.update { state ->
                if (state.activeVideo?.videoKey == item.videoKey) {
                    state.copy(activeVideo = state.activeVideo.copy(isFavorite = nextFav))
                } else {
                    state
                }
            }
        }
    }

    fun setBackgroundAudioEnabled(enabled: Boolean) {
        _snapshot.update { it.copy(isBackgroundAudioMode = enabled) }
        val intent = Intent(context, BlackVideoPlaybackService::class.java).apply {
            if (enabled) action = BlackVideoPlaybackService.ACTION_START_BACKGROUND_AUDIO
        }
        if (enabled) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        } else {
            runCatching { context.stopService(intent) }
        }
    }

    fun stopPlaybackIfNotBackground() {
        if (_snapshot.value.isBackgroundAudioMode) return
        stopPlaybackCompletely()
    }

    fun stopPlaybackCompletely() {
        persistPlaybackProgressNow()
        progressTickerJob?.cancel()
        progressTickerJob = null
        player?.stop()
        player?.clearMediaItems()
        externalCues = emptyList()
        embeddedCueTexts = emptyList()
        _snapshot.value = VideoPlaybackSnapshot()
        runCatching { context.stopService(Intent(context, BlackVideoPlaybackService::class.java)) }
    }

    private fun resolvePlayableUri(item: BlackVideoItem): Uri? {
        val raw = item.uriOrPath.trim()
        if (raw.startsWith("content://", ignoreCase = true) ||
            raw.startsWith("http://", ignoreCase = true) ||
            raw.startsWith("https://", ignoreCase = true) ||
            raw.startsWith("file://", ignoreCase = true)
        ) {
            return Uri.parse(raw)
        }
        val local = raw.takeIf { it.isNotBlank() }?.let(::File)
        if (local != null && local.exists() && local.length() > 0L) {
            return Uri.fromFile(local)
        }
        val fid = item.telegramFileId
        if (fid != null && fid > 0) {
            return TdLibVideoDataSource.buildUri(
                fileId = fid,
                expectedSizeBytes = item.sizeBytes,
                supportsStreaming = item.supportsStreaming
            )
        }
        return null
    }

    private suspend fun loadExternalSubtitleInternal(uri: Uri, persist: Boolean) {
        val (name, rawText) = withContext(Dispatchers.IO) {
            val resolvedName = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull() ?: uri.lastPathSegment ?: "subtitle.srt"
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull().orEmpty()
            resolvedName to text
        }
        externalCues = SubtitleSyncProcessor.parse(rawText)
        _snapshot.update { state ->
            val updatedItem = state.activeVideo?.copy(
                externalSubtitleUri = uri.toString(),
                externalSubtitleName = name
            )
            state.copy(
                activeVideo = updatedItem,
                externalSubtitleName = name,
                externalSubtitleCueCount = externalCues.size
            )
        }
        if (persist) {
            persistPlaybackProgressNow()
        }
    }

    private fun startProgressTicker() {
        progressTickerJob?.cancel()
        progressTickerJob = scope.launch {
            var tickCount = 0
            while (isActive) {
                syncTelemetryFromPlayer()
                refreshMergedSubtitles()
                if (tickCount % 6 == 0) {
                    persistPlaybackProgressNow()
                }
                tickCount++
                delay(400L)
            }
        }
    }

    private fun syncTelemetryFromPlayer() {
        val exo = player ?: return
        val cur = _snapshot.value
        val active = cur.activeVideo ?: return

        val pos = exo.currentPosition.coerceAtLeast(0L)
        val dur = exo.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: cur.durationMs
        val bufPos = exo.bufferedPosition.coerceAtLeast(0L)
        val bufPct = exo.bufferedPercentage.coerceIn(0, 100)
        val tdStatus = active.telegramFileId?.let { streamBridge.snapshotFileStatus(it) }
        val dlProgress = tdStatus?.let { st ->
            VideoDownloadProgress(
                fileId = st.fileId,
                downloadedBytes = st.downloadedSizeBytes,
                totalBytes = maxOf(st.expectedSizeBytes, active.sizeBytes, 1L),
                isDownloading = st.isDownloadingActive && !st.isDownloadingCompleted,
                isCompleted = st.isDownloadingCompleted,
                localPath = st.localPath,
                supportsStreaming = active.supportsStreaming,
                error = st.errorMessage
            )
        }

        _snapshot.update {
            it.copy(
                isPlaying = exo.isPlaying,
                isBuffering = exo.playbackState == Player.STATE_BUFFERING,
                hasEnded = exo.playbackState == Player.STATE_ENDED,
                positionMs = pos,
                bufferedPositionMs = bufPos,
                bufferedPercentage = bufPct,
                durationMs = dur,
                downloadProgress = dlProgress
            )
        }
    }

    private fun refreshMergedSubtitles() {
        val state = _snapshot.value
        val extTexts = SubtitleSyncProcessor.activeTextsAt(
            cues = externalCues,
            positionMs = state.positionMs,
            offsetMs = state.subtitleOffsetMs
        )
        val merged = if (extTexts.isNotEmpty()) extTexts else embeddedCueTexts
        if (merged != state.activeSubtitleTexts) {
            _snapshot.update { it.copy(activeSubtitleTexts = merged) }
        }
    }

    private fun refreshTracksAndCodecs(tracks: Tracks) {
        val audioList = mutableListOf<VideoTrackUi>()
        val subList = mutableListOf<VideoTrackUi>()
        var vWidth = _snapshot.value.videoWidth
        var vHeight = _snapshot.value.videoHeight
        var vCodec = _snapshot.value.videoCodecLabel
        var aCodec = _snapshot.value.audioCodecLabel
        var vBitrate = _snapshot.value.bitrateBps

        tracks.groups.forEachIndexed { gIdx, group ->
            val mediaGroup = group.mediaTrackGroup
            for (tIdx in 0 until mediaGroup.length) {
                val fmt = mediaGroup.getFormat(tIdx)
                val selected = group.isTrackSelected(tIdx)
                when (group.type) {
                    C.TRACK_TYPE_VIDEO -> {
                        if (selected || vWidth == 0) {
                            if (fmt.width > 0) vWidth = fmt.width
                            if (fmt.height > 0) vHeight = fmt.height
                            vCodec = fmt.codecs ?: fmt.sampleMimeType ?: vCodec
                            if (fmt.bitrate > 0) vBitrate = fmt.bitrate
                        }
                    }
                    C.TRACK_TYPE_AUDIO -> {
                        val lang = fmt.language?.takeIf { it != C.LANGUAGE_UNDETERMINED }
                        val label = buildString {
                            append(fmt.label ?: lang ?: "Track ${audioList.size + 1}")
                            fmt.channelCount.takeIf { it > 0 }?.let { append(" · ${it}ch") }
                        }
                        audioList += VideoTrackUi(
                            id = "a_${gIdx}_$tIdx",
                            groupIndex = gIdx,
                            trackIndex = tIdx,
                            label = label,
                            language = lang,
                            mimeType = fmt.sampleMimeType,
                            isSelected = selected
                        )
                        if (selected || aCodec.isBlank()) {
                            aCodec = fmt.codecs ?: fmt.sampleMimeType ?: aCodec
                        }
                    }
                    C.TRACK_TYPE_TEXT -> {
                        val lang = fmt.language?.takeIf { it != C.LANGUAGE_UNDETERMINED }
                        val label = fmt.label ?: lang ?: "Subtitle ${subList.size + 1}"
                        subList += VideoTrackUi(
                            id = "s_${gIdx}_$tIdx",
                            groupIndex = gIdx,
                            trackIndex = tIdx,
                            label = label,
                            language = lang,
                            mimeType = fmt.sampleMimeType,
                            isSelected = selected
                        )
                    }
                }
            }
        }

        _snapshot.update {
            it.copy(
                audioTracks = audioList,
                subtitleTracks = subList,
                videoWidth = vWidth,
                videoHeight = vHeight,
                videoCodecLabel = vCodec,
                audioCodecLabel = aCodec,
                bitrateBps = vBitrate
            )
        }
    }

    private fun persistPlaybackProgressNow() {
        val state = _snapshot.value
        val active = state.activeVideo ?: return
        val pos = player?.currentPosition?.coerceAtLeast(0L) ?: state.positionMs
        val dur = player?.duration?.takeIf { it > 0L && it != C.TIME_UNSET } ?: state.durationMs
        val effectivePos = if (dur > 0L && pos >= dur - 1500L) 0L else pos
        scope.launch {
            upsertPlaybackRecord(
                item = active.copy(durationMs = dur),
                positionMs = effectivePos,
                incrementPlay = false
            )
        }
    }

    private suspend fun upsertPlaybackRecord(
        item: BlackVideoItem,
        positionMs: Long,
        incrementPlay: Boolean
    ) {
        withContext(Dispatchers.IO) {
            val prev = videoDao.getPlaybackState(item.videoKey)
            val entity = BmVideoPlaybackEntity(
                videoKey = item.videoKey,
                title = item.title,
                uriOrPath = item.uriOrPath,
                lastPositionMs = positionMs.coerceAtLeast(0L),
                durationMs = maxOf(item.durationMs, prev?.durationMs ?: 0L),
                playbackSpeed = item.playbackSpeed,
                subtitleOffsetMs = item.subtitleOffsetMs,
                externalSubtitleUri = item.externalSubtitleUri,
                externalSubtitleName = item.externalSubtitleName,
                resizeModeName = item.resizeMode.name,
                isFavorite = item.isFavorite,
                playCount = if (incrementPlay) (prev?.playCount ?: 0) + 1 else (prev?.playCount ?: item.playCount),
                lastPlayedEpochMs = System.currentTimeMillis()
            )
            videoDao.upsertPlaybackState(entity)
        }
    }
}

@UnstableApi
private class RoutingVideoDataSource(
    private val tdLibFactory: DataSource.Factory,
    private val defaultFactory: DataSource.Factory
) : DataSource {

    private var activeDelegate: DataSource? = null

    override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) {
        // Attached lazily or no-op
    }

    override fun open(dataSpec: androidx.media3.datasource.DataSpec): Long {
        val chosen = if (dataSpec.uri.scheme == TdLibVideoDataSource.SCHEME) {
            tdLibFactory.createDataSource()
        } else {
            defaultFactory.createDataSource()
        }
        activeDelegate = chosen
        return chosen.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        return activeDelegate?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT
    }

    override fun getUri(): Uri? = activeDelegate?.uri

    override fun close() {
        try {
            activeDelegate?.close()
        } finally {
            activeDelegate = null
        }
    }
}
