package com.example.tdlib

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

data class RecordedVoiceClip(
    val filePath: String,
    val durationSec: Int,
    val waveform: ByteArray
)

data class VoicePlaybackState(
    val activePath: String? = null,
    val isPlaying: Boolean = false,
    val positionSec: Int = 0,
    val durationSec: Int = 0
)

@Singleton
class VoiceAudioHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var recorder: MediaRecorder? = null
    private var activeRecordingFile: File? = null
    private var recordingStartedMs: Long = 0L

    private var mediaPlayer: MediaPlayer? = null
    private var playbackTickerJob: Job? = null

    private val _playbackState = MutableStateFlow(VoicePlaybackState())
    val playbackState: StateFlow<VoicePlaybackState> = _playbackState.asStateFlow()

    fun startRecording(): Result<File> {
        stopPlayback()
        cancelRecording()
        return runCatching {
            val dir = File(context.cacheDir, "voice_notes").apply { mkdirs() }
            val outFile = File(dir, "voice_${System.currentTimeMillis()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(48_000)
                setAudioSamplingRate(24_000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = mr
            activeRecordingFile = outFile
            recordingStartedMs = System.currentTimeMillis()
            outFile
        }.onFailure {
            cancelRecording()
        }
    }

    fun stopRecording(): Result<RecordedVoiceClip> {
        val mr = recorder ?: return Result.failure(IllegalStateException("No active voice recording."))
        val file = activeRecordingFile ?: return Result.failure(IllegalStateException("Missing voice recording output file."))
        val durationSec = max(1, ((System.currentTimeMillis() - recordingStartedMs) / 1000L).toInt())
        return runCatching {
            mr.stop()
            mr.reset()
            mr.release()
            recorder = null
            activeRecordingFile = null
            if (!file.exists() || file.length() == 0L) {
                throw IllegalStateException("Voice recording produced an empty audio file.")
            }
            RecordedVoiceClip(
                filePath = file.absolutePath,
                durationSec = durationSec,
                waveform = ByteArray(16) { ((it * 7) % 31).toByte() }
            )
        }.onFailure {
            cancelRecording()
        }
    }

    fun cancelRecording() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
        activeRecordingFile?.delete()
        activeRecordingFile = null
    }

    fun togglePlayPause(localPath: String) {
        val current = _playbackState.value
        val player = mediaPlayer
        if (current.activePath == localPath && player != null) {
            if (player.isPlaying) {
                player.pause()
                playbackTickerJob?.cancel()
                _playbackState.value = current.copy(isPlaying = false)
            } else {
                player.start()
                startPlaybackTicker(player, localPath)
            }
            return
        }

        stopPlayback()
        val file = File(localPath)
        if (!file.exists()) return

        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(localPath)
                prepare()
                setOnCompletionListener {
                    stopPlayback()
                }
                start()
            }
            mediaPlayer = mp
            startPlaybackTicker(mp, localPath)
        }.onFailure {
            stopPlayback()
        }
    }

    fun stopPlayback() {
        playbackTickerJob?.cancel()
        playbackTickerJob = null
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.reset() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        _playbackState.value = VoicePlaybackState()
    }

    fun stopAllForVoipCall() {
        if (recorder != null || activeRecordingFile != null) {
            cancelRecording()
        }
        if (mediaPlayer != null || _playbackState.value.isPlaying) {
            stopPlayback()
        }
    }

    private fun startPlaybackTicker(mp: MediaPlayer, path: String) {
        playbackTickerJob?.cancel()
        playbackTickerJob = scope.launch {
            while (mediaPlayer === mp) {
                val pos = runCatching { mp.currentPosition / 1000 }.getOrDefault(0)
                val dur = runCatching { mp.duration / 1000 }.getOrDefault(0)
                val playing = runCatching { mp.isPlaying }.getOrDefault(false)
                _playbackState.value = VoicePlaybackState(
                    activePath = path,
                    isPlaying = playing,
                    positionSec = pos,
                    durationSec = max(dur, pos)
                )
                if (!playing) break
                delay(250L)
            }
        }
    }
}
