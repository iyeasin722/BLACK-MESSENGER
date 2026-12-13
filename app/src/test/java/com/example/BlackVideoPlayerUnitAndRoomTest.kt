package com.example

import android.app.Application
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.media3.common.C
import androidx.media3.datasource.DataSpec
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.local.BlackMessengerDatabase
import com.example.core.data.local.BmVideoDao
import com.example.core.data.local.BmVideoFolderEntity
import com.example.core.data.local.BmVideoLibraryEntity
import com.example.core.data.local.BmVideoPlaybackEntity
import com.example.core.model.ThemePreference
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.videoplayer.VideoLibraryUiState
import com.example.ui.videoplayer.VideoPlayerLibraryScreen
import com.example.videoplayer.BlackVideoItem
import com.example.videoplayer.SubtitleSyncProcessor
import com.example.videoplayer.TdLibFileStreamStatus
import com.example.videoplayer.TdLibStreamBridge
import com.example.videoplayer.TdLibVideoDataSource
import com.example.videoplayer.VideoDownloadProgress
import com.example.videoplayer.VideoLibraryTab
import com.example.videoplayer.VideoMetadataAndLibraryScanner
import com.example.videoplayer.VideoPlayerMath
import com.example.videoplayer.VideoSortOrder
import com.example.videoplayer.VideoSourceType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BlackVideoPlayerUnitAndRoomTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var db: BlackMessengerDatabase
    private lateinit var dao: BmVideoDao

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(app, BlackMessengerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.bmVideoDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `SubtitleSyncProcessor parses SRT VTT and ASS and applies positive and negative sync offsets`() {
        val srt = """
            1
            00:00:02,000 --> 00:00:05,000
            <i>Hello BLACK</i>
            World

            2
            00:00:06,500 --> 00:00:08,000
            Second cue
        """.trimIndent()
        val srtCues = SubtitleSyncProcessor.parse(srt)
        assertEquals(2, srtCues.size)
        assertEquals(2_000L, srtCues[0].startMs)
        assertEquals(5_000L, srtCues[0].endMs)
        assertEquals("Hello BLACK\nWorld", srtCues[0].text)

        // With 0 offset at 1000ms -> nothing; with +1500ms offset -> 2500ms matches cue 1
        assertTrue(SubtitleSyncProcessor.activeTextsAt(srtCues, 1_000L, 0L).isEmpty())
        assertEquals(
            listOf("Hello BLACK\nWorld"),
            SubtitleSyncProcessor.activeTextsAt(srtCues, 1_000L, +1_500L)
        )
        // With -1500ms delay offset at 3000ms -> 1500ms is before cue 1
        assertTrue(SubtitleSyncProcessor.activeTextsAt(srtCues, 3_000L, -1_500L).isEmpty())

        val vtt = """
            WEBVTT

            NOTE comment block

            00:03.250 --> 00:06.000 align:middle
            <b>Streaming cue</b>
        """.trimIndent()
        val vttCues = SubtitleSyncProcessor.parse(vtt)
        assertEquals(1, vttCues.size)
        assertEquals(3_250L, vttCues[0].startMs)
        assertEquals("Streaming cue", vttCues[0].text)

        val ass = """
            [Script Info]
            Title: Test
            [Events]
            Dialogue: 0,0:00:10.50,0:00:14.25,Default,,0,0,0,,{\pos(320,240)}Line one\NLine two
        """.trimIndent()
        val assCues = SubtitleSyncProcessor.parse(ass)
        assertEquals(1, assCues.size)
        assertEquals(10_500L, assCues[0].startMs)
        assertEquals(14_250L, assCues[0].endMs)
        assertEquals("Line one\nLine two", assCues[0].text)
    }

    @Test
    fun `VideoPlayerMath clamps speeds seek targets brightness volume zoom PiP ratio and formats durations`() {
        assertEquals(0.25f, VideoPlayerMath.clampSpeed(0.05f), 0.001f)
        assertEquals(2.0f, VideoPlayerMath.clampSpeed(4.5f), 0.001f)
        assertEquals(1.5f, VideoPlayerMath.clampSpeed(1.5f), 0.001f)

        assertEquals(0L, VideoPlayerMath.computeSeekTarget(4_000L, -10_000L, 60_000L))
        assertEquals(60_000L, VideoPlayerMath.computeSeekTarget(55_000L, +10_000L, 60_000L))
        assertEquals(35_000L, VideoPlayerMath.computeSeekTarget(25_000L, +10_000L, 60_000L))

        assertEquals(0.05f, VideoPlayerMath.clampBrightness(-0.4f), 0.001f)
        assertEquals(1.0f, VideoPlayerMath.clampBrightness(1.7f), 0.001f)
        assertEquals(0f, VideoPlayerMath.clampVolumeFraction(-0.2f), 0.001f)
        assertEquals(1f, VideoPlayerMath.clampVolumeFraction(1.5f), 0.001f)
        assertEquals(3.0f, VideoPlayerMath.clampZoomScale(5.0f), 0.001f)

        assertEquals(16 to 9, VideoPlayerMath.clampPipAspectRatio(0, 0))
        assertEquals(239 to 100, VideoPlayerMath.clampPipAspectRatio(4000, 1000))
        assertEquals(100 to 239, VideoPlayerMath.clampPipAspectRatio(500, 2000))

        assertEquals("01:05", VideoPlayerMath.formatDuration(65_000L))
        assertEquals("1:01:05", VideoPlayerMath.formatDuration(3_665_000L))
    }

    @Test
    fun `Room v5 BmVideoDao stores library playback resume favorites history and enforces offline non-protected rule`(): Unit = runBlocking {
        dao.upsertLibraryVideos(
            listOf(
                BmVideoLibraryEntity(
                    videoKey = "tg:10:1",
                    sourceType = VideoSourceType.TELEGRAM_CHANNEL.name,
                    title = "Protected Channel Movie.mp4",
                    folderName = "VIP Channel",
                    uriOrPath = "tdlib://file/1",
                    isProtectedContent = true,
                    isOfflineSaved = true, // Even if marked, DAO query blocks protected rows from Offline view
                    modifiedEpochMs = 1_000L
                ),
                BmVideoLibraryEntity(
                    videoKey = "offline:/tmp/movie2.mp4",
                    sourceType = VideoSourceType.APP_OFFLINE.name,
                    title = "Saved Documentary.mp4",
                    folderName = "Offline Videos",
                    uriOrPath = "/tmp/movie2.mp4",
                    isProtectedContent = false,
                    isOfflineSaved = true,
                    modifiedEpochMs = 2_000L
                )
            )
        )

        val offline = dao.observeOfflineVideos().first()
        assertEquals(listOf("Saved Documentary.mp4"), offline.map { it.title })

        dao.upsertPlaybackState(
            BmVideoPlaybackEntity(
                videoKey = "offline:/tmp/movie2.mp4",
                title = "Saved Documentary.mp4",
                uriOrPath = "/tmp/movie2.mp4",
                lastPositionMs = 48_000L,
                durationMs = 120_000L,
                playbackSpeed = 1.5f,
                subtitleOffsetMs = 500L,
                isFavorite = true,
                playCount = 2,
                lastPlayedEpochMs = 9_999L
            )
        )

        val resumeState = dao.getPlaybackState("offline:/tmp/movie2.mp4")
        assertNotNull(resumeState)
        assertEquals(48_000L, resumeState!!.lastPositionMs)
        assertEquals(1.5f, resumeState.playbackSpeed, 0.001f)
        assertEquals(500L, resumeState.subtitleOffsetMs)
        assertEquals(listOf("offline:/tmp/movie2.mp4"), dao.observeFavorites().first().map { it.videoKey })
        assertEquals(listOf("offline:/tmp/movie2.mp4"), dao.observeHistory().first().map { it.videoKey })

        dao.upsertAuthorizedFolder(BmVideoFolderEntity(treeUri = "content://tree/movies", displayName = "Movies"))
        assertEquals(1, dao.getAuthorizedFoldersSnapshot().size)
        dao.deleteAuthorizedFolder("content://tree/movies")
        assertTrue(dao.getAuthorizedFoldersSnapshot().isEmpty())
    }

    @Test
    fun `VideoMetadataAndLibraryScanner blocks protected content offline save and saves and deletes normal files`(): Unit = runBlocking {
        val scanner = VideoMetadataAndLibraryScanner(app, dao)
        val sourceTemp = File(app.cacheDir, "sample_tg_download.mp4").apply {
            writeBytes(ByteArray(2048) { (it % 127).toByte() })
        }

        val blockedResult = scanner.saveCompletedFileForOffline(
            sourceFile = sourceTemp,
            desiredFileName = "secret_channel.mp4",
            mimeType = "video/mp4",
            telegramChatId = -100123L,
            telegramMessageId = 99L,
            telegramFileId = 55,
            channelTitle = "Protected Feed",
            isProtectedContent = true
        )
        assertTrue(blockedResult.isFailure)
        assertTrue(blockedResult.exceptionOrNull() is SecurityException)

        val allowedResult = scanner.saveCompletedFileForOffline(
            sourceFile = sourceTemp,
            desiredFileName = "public_lecture.mp4",
            mimeType = "video/mp4",
            telegramChatId = -100456L,
            telegramMessageId = 100L,
            telegramFileId = 56,
            channelTitle = "Tech Talks",
            isProtectedContent = false
        )
        assertTrue(allowedResult.isSuccess)
        val savedItem = allowedResult.getOrThrow()
        assertTrue(File(savedItem.uriOrPath).exists())
        assertTrue(savedItem.isOfflineSaved)
        assertNotNull(dao.getLibraryVideo(savedItem.videoKey))

        val deleteResult = scanner.deleteOfflineOrLibraryVideo(savedItem)
        assertTrue(deleteResult.isSuccess)
        assertFalse(File(savedItem.uriOrPath).exists())
        assertNull(dao.getLibraryVideo(savedItem.videoKey))

        sourceTemp.delete()
    }

    @Test
    fun `TdLibVideoDataSource reads progressive chunks from local TDLib prefix file`() {
        val tempFile = File(app.cacheDir, "tdlib_stream_chunk.bin").apply {
            writeBytes("BLACK_VIDEO_PLAYER_STREAM_OK".toByteArray())
        }
        val bridge = object : TdLibStreamBridge {
            override suspend fun ensureDownloadAt(fileId: Int, offset: Long, priority: Int): TdLibFileStreamStatus =
                snapshotFileStatus(fileId)

            override fun snapshotFileStatus(fileId: Int): TdLibFileStreamStatus =
                TdLibFileStreamStatus(
                    fileId = fileId,
                    localPath = tempFile.absolutePath,
                    expectedSizeBytes = tempFile.length(),
                    downloadedSizeBytes = tempFile.length(),
                    downloadOffsetBytes = 0L,
                    downloadedPrefixBytes = tempFile.length(),
                    isDownloadingActive = true,
                    isDownloadingCompleted = true
                )
        }

        val dataSource = TdLibVideoDataSource(bridge)
        val uri: Uri = TdLibVideoDataSource.buildUri(fileId = 42, expectedSizeBytes = tempFile.length(), supportsStreaming = true)
        val len = dataSource.open(DataSpec(uri))
        assertEquals(tempFile.length(), len)
        val buf = ByteArray(64)
        val read = dataSource.read(buf, 0, buf.size)
        assertEquals(tempFile.length().toInt(), read)
        assertEquals("BLACK_VIDEO_PLAYER_STREAM_OK", String(buf, 0, read))
        assertEquals(C.RESULT_END_OF_INPUT, dataSource.read(buf, 0, buf.size))
        dataSource.close()
        tempFile.delete()
    }

    @Test
    fun `TdLibVideoDataSource requests sequential offset 0 when supportsStreaming is false`() {
        val tempFile = File(app.cacheDir, "tdlib_nonstream_chunk.bin").apply {
            writeBytes("0123456789ABCDEF_SEQUENTIAL_VIDEO".toByteArray())
        }
        val requestedOffsets = mutableListOf<Long>()
        val bridge = object : TdLibStreamBridge {
            override suspend fun ensureDownloadAt(fileId: Int, offset: Long, priority: Int): TdLibFileStreamStatus {
                requestedOffsets += offset
                return snapshotFileStatus(fileId)
            }

            override fun snapshotFileStatus(fileId: Int): TdLibFileStreamStatus =
                TdLibFileStreamStatus(
                    fileId = fileId,
                    localPath = tempFile.absolutePath,
                    expectedSizeBytes = tempFile.length(),
                    downloadedSizeBytes = tempFile.length(),
                    downloadOffsetBytes = 0L,
                    downloadedPrefixBytes = tempFile.length(),
                    isDownloadingActive = false,
                    isDownloadingCompleted = true
                )
        }

        val dataSource = TdLibVideoDataSource(bridge)
        val uri: Uri = TdLibVideoDataSource.buildUri(
            fileId = 77,
            expectedSizeBytes = tempFile.length(),
            supportsStreaming = false
        )
        val spec = DataSpec.Builder()
            .setUri(uri)
            .setPosition(17L)
            .setLength(16L)
            .build()
        val len = dataSource.open(spec)
        assertEquals(16L, len)
        assertEquals(listOf(0L), requestedOffsets)

        val buf = ByteArray(16)
        val read = dataSource.read(buf, 0, buf.size)
        assertEquals(16, read)
        assertEquals("SEQUENTIAL_VIDEO", String(buf, 0, read))
        dataSource.close()
        tempFile.delete()
    }

    @Test
    fun `VideoPlayerLibraryScreen displays badges download progress tabs and search input`() {
        var lastTabSelected: VideoLibraryTab? = null
        var lastQuery = ""

        val sampleVideos = listOf(
            BlackVideoItem(
                videoKey = "tg:100:55",
                sourceType = VideoSourceType.TELEGRAM_CHANNEL,
                title = "Live Stream Episode.mp4",
                folderName = "Black News Channel",
                uriOrPath = "tdlib://file/808",
                durationMs = 125_000L,
                width = 1920,
                height = 1080,
                sizeBytes = 12_000_000L,
                telegramChatId = 100L,
                telegramMessageId = 55L,
                telegramFileId = 808,
                telegramChannelTitle = "Black News Channel",
                supportsStreaming = true,
                isProtectedContent = true
            ),
            BlackVideoItem(
                videoKey = "offline:/tmp/saved.mp4",
                sourceType = VideoSourceType.APP_OFFLINE,
                title = "Saved Offline Tutorial.mp4",
                folderName = "Offline Videos",
                uriOrPath = "/tmp/saved.mp4",
                durationMs = 60_000L,
                width = 1280,
                height = 720,
                sizeBytes = 4_000_000L,
                isOfflineSaved = true,
                isFavorite = true
            )
        )

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                VideoPlayerLibraryScreen(
                    state = VideoLibraryUiState(
                        displayedVideos = sampleVideos,
                        transferByFileId = mapOf(
                            808 to VideoDownloadProgress(
                                fileId = 808,
                                downloadedBytes = 6_000_000L,
                                totalBytes = 12_000_000L,
                                isDownloading = true,
                                isCompleted = false,
                                localPath = null,
                                supportsStreaming = true
                            )
                        ),
                        isTelegramReady = true
                    ),
                    onBack = {},
                    onSearchQueryChange = { lastQuery = it },
                    onSelectSortOrder = {},
                    onSelectTab = { lastTabSelected = it },
                    onSelectFolderFilter = {},
                    onRefreshLibrary = {},
                    onAuthorizeFolder = {},
                    onRemoveAuthorizedFolder = {},
                    onImportPickedVideos = {},
                    onRefreshChannelVideos = {},
                    onPlayVideo = {},
                    onDownloadTelegramVideo = {},
                    onSaveOffline = {},
                    onDeleteVideo = {},
                    onToggleFavorite = {},
                    onDismissBanner = {}
                )
            }
        }

        composeRule.onNodeWithText("BLACK VIDEO PLAYER").assertIsDisplayed()
        composeRule.onNodeWithText("Live Stream Episode.mp4").assertIsDisplayed()
        composeRule.onNodeWithText("Protected").assertIsDisplayed()
        composeRule.onNodeWithText("Stream").assertIsDisplayed()
        composeRule.onNodeWithTag("video_tab_offline").assertIsDisplayed()

        composeRule.onNodeWithTag("video_tab_offline").performClick()
        assertEquals(VideoLibraryTab.OFFLINE, lastTabSelected)

        composeRule.onNodeWithTag("video_library_search_toggle_btn").performClick()
        composeRule.onNodeWithTag("video_library_search_input").performTextInput("Tutorial")
        assertEquals("Tutorial", lastQuery)
    }
}
