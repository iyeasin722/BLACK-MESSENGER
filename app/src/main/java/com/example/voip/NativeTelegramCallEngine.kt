package com.example.voip

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.pytgcalls.ConnectionState
import io.github.pytgcalls.NTgCalls
import io.github.pytgcalls.VideoRotation
import io.github.pytgcalls.media.AudioDescription
import io.github.pytgcalls.media.DeviceInfo
import io.github.pytgcalls.media.MediaDescription
import io.github.pytgcalls.media.MediaDevices
import io.github.pytgcalls.media.MediaSource
import io.github.pytgcalls.media.StreamDevice
import io.github.pytgcalls.media.StreamMode
import io.github.pytgcalls.media.VideoDescription
import io.github.pytgcalls.models.Frame
import io.github.pytgcalls.p2p.RTCServer
import org.json.JSONObject
import org.webrtc.ContextUtils
import org.webrtc.JavaI420Buffer
import org.webrtc.VideoFrame
import org.webrtc.VideoSink
import java.nio.ByteBuffer
import javax.inject.Inject
import javax.inject.Singleton

data class VoipProtocolConfig(
    val minLayer: Int = 65,
    val maxLayer: Int = 92,
    val udpP2p: Boolean = true,
    val udpReflector: Boolean = true,
    val libraryVersions: List<String> = listOf("4.1.2", "5.0.0")
)

data class VoipRtcServer(
    val id: Long,
    val ipv4: String,
    val ipv6: String,
    val port: Int,
    val username: String,
    val password: String,
    val turn: Boolean,
    val stun: Boolean,
    val tcp: Boolean,
    val peerTag: ByteArray
)

enum class VoipConnectionState {
    CONNECTING,
    CONNECTED,
    FAILED,
    TIMEOUT,
    CLOSED
}

interface TelegramVoipEngine {
    val isEngineAvailable: Boolean
    val engineSummary: String

    fun getProtocol(): VoipProtocolConfig

    fun setListeners(
        onSignalingData: (callId: Long, data: ByteArray) -> Unit,
        onConnectionChanged: (callId: Long, state: VoipConnectionState) -> Unit
    )

    fun attachVideoSinks(
        localSink: VideoSink?,
        remoteSink: VideoSink?
    )

    fun createAndConnectP2pCall(
        callId: Long,
        isOutgoing: Boolean,
        isVideo: Boolean,
        encryptionKey: ByteArray,
        servers: List<VoipRtcServer>,
        libraryVersions: List<String>,
        allowP2p: Boolean,
        customParameters: String,
        useFrontCamera: Boolean
    ): Result<Unit>

    fun sendSignalingData(callId: Long, data: ByteArray)
    fun setMicMuted(callId: Long, muted: Boolean)
    fun setVideoEnabled(callId: Long, enabled: Boolean, useFrontCamera: Boolean)
    fun setSpeakerphoneEnabled(enabled: Boolean)
    fun stopCall(callId: Long)
}

object NoOpTelegramVoipEngine : TelegramVoipEngine {
    override val isEngineAvailable: Boolean = false
    override val engineSummary: String = "No-op VoIP engine (test / host)"

    override fun getProtocol(): VoipProtocolConfig = VoipProtocolConfig()
    override fun setListeners(
        onSignalingData: (Long, ByteArray) -> Unit,
        onConnectionChanged: (Long, VoipConnectionState) -> Unit
    ) = Unit

    override fun attachVideoSinks(localSink: VideoSink?, remoteSink: VideoSink?) = Unit

    override fun createAndConnectP2pCall(
        callId: Long,
        isOutgoing: Boolean,
        isVideo: Boolean,
        encryptionKey: ByteArray,
        servers: List<VoipRtcServer>,
        libraryVersions: List<String>,
        allowP2p: Boolean,
        customParameters: String,
        useFrontCamera: Boolean
    ): Result<Unit> = Result.failure(IllegalStateException("Native NTgCalls engine unavailable in test mode."))

    override fun sendSignalingData(callId: Long, data: ByteArray) = Unit
    override fun setMicMuted(callId: Long, muted: Boolean) = Unit
    override fun setVideoEnabled(callId: Long, enabled: Boolean, useFrontCamera: Boolean) = Unit
    override fun setSpeakerphoneEnabled(enabled: Boolean) = Unit
    override fun stopCall(callId: Long) = Unit
}

@Singleton
class NtgCallsVoipEngine @Inject constructor(
    @ApplicationContext private val context: Context
) : TelegramVoipEngine {

    private val lock = Any()
    private var nativeEngine: NTgCalls? = null
    private var cachedDevices: MediaDevices? = null

    @Volatile
    private var signalingCallback: ((Long, ByteArray) -> Unit)? = null

    @Volatile
    private var connectionCallback: ((Long, VoipConnectionState) -> Unit)? = null

    @Volatile
    private var localVideoSink: VideoSink? = null

    @Volatile
    private var remoteVideoSink: VideoSink? = null

    private var savedAudioMode: Int? = null
    private var savedSpeakerState: Boolean? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    override val isEngineAvailable: Boolean
        get() = ensureEngine() != null

    override val engineSummary: String
        get() = runCatching {
            val pong = NTgCalls.ping()
            "NTgCalls 3.0.5 C++ WebRTC + Oboe ($pong)"
        }.getOrElse {
            "NTgCalls 3.0.5 C++ WebRTC + Oboe"
        }

    private fun ensureEngine(): NTgCalls? = synchronized(lock) {
        nativeEngine?.let { return@synchronized it }
        runCatching {
            ContextUtils.initialize(context.applicationContext)
            NTgCalls().apply {
                onSignalingData { chatId, data ->
                    signalingCallback?.invoke(chatId, data)
                }
                onConnectionChange { chatId, info ->
                    val mapped = when (info.state) {
                        ConnectionState.CONNECTING -> VoipConnectionState.CONNECTING
                        ConnectionState.CONNECTED -> VoipConnectionState.CONNECTED
                        ConnectionState.FAILED -> VoipConnectionState.FAILED
                        ConnectionState.TIMEOUT -> VoipConnectionState.TIMEOUT
                        ConnectionState.CLOSED -> VoipConnectionState.CLOSED
                    }
                    connectionCallback?.invoke(chatId, mapped)
                }
                onFrames { _, mode, device, frames ->
                    if (device != StreamDevice.CAMERA && device != StreamDevice.SCREEN) return@onFrames
                    val sink = when (mode) {
                        StreamMode.CAPTURE -> localVideoSink
                        StreamMode.PLAYBACK -> remoteVideoSink
                    } ?: return@onFrames
                    for (frame in frames) {
                        dispatchI420Frame(sink, frame)
                    }
                }
            }
        }.onSuccess {
            nativeEngine = it
        }.getOrNull()
    }

    override fun getProtocol(): VoipProtocolConfig {
        return runCatching {
            ContextUtils.initialize(context.applicationContext)
            val proto = NTgCalls.getProtocol()
            VoipProtocolConfig(
                minLayer = proto.min_layer,
                maxLayer = proto.max_layer,
                udpP2p = proto.udp_p2p,
                udpReflector = proto.udp_reflector,
                libraryVersions = proto.library_versions
            )
        }.getOrDefault(VoipProtocolConfig())
    }

    override fun setListeners(
        onSignalingData: (Long, ByteArray) -> Unit,
        onConnectionChanged: (Long, VoipConnectionState) -> Unit
    ) {
        signalingCallback = onSignalingData
        connectionCallback = onConnectionChanged
    }

    override fun attachVideoSinks(localSink: VideoSink?, remoteSink: VideoSink?) {
        localVideoSink = localSink
        remoteVideoSink = remoteSink
    }

    override fun createAndConnectP2pCall(
        callId: Long,
        isOutgoing: Boolean,
        isVideo: Boolean,
        encryptionKey: ByteArray,
        servers: List<VoipRtcServer>,
        libraryVersions: List<String>,
        allowP2p: Boolean,
        customParameters: String,
        useFrontCamera: Boolean
    ): Result<Unit> {
        val engine = ensureEngine()
            ?: return Result.failure(IllegalStateException("Native C++ NTgCalls engine failed to load."))
        return runCatching {
            acquireCommunicationAudioRoute(speakerOn = isVideo)
            engine.createP2pCall(callId)
            engine.skipExchange(callId, encryptionKey, isOutgoing)

            val rtcServers = servers.map { s ->
                RTCServer(
                    s.id,
                    s.ipv4,
                    s.ipv6,
                    s.port,
                    s.username,
                    s.password,
                    s.turn,
                    s.stun,
                    s.tcp,
                    s.peerTag
                )
            }
            val versions = libraryVersions.ifEmpty { getProtocol().libraryVersions }
            engine.connectP2p(callId, rtcServers, versions, allowP2p, customParameters)

            applyStreamSources(
                engine = engine,
                callId = callId,
                videoEnabled = isVideo,
                useFrontCamera = useFrontCamera
            )
        }.onFailure {
            runCatching { engine.stop(callId) }
            releaseAudioRoute()
        }
    }

    override fun sendSignalingData(callId: Long, data: ByteArray) {
        val engine = nativeEngine ?: return
        runCatching {
            engine.sendSignalingData(callId, data)
        }
    }

    override fun setMicMuted(callId: Long, muted: Boolean) {
        val engine = nativeEngine ?: return
        runCatching {
            if (muted) engine.mute(callId) else engine.unmute(callId)
        }
    }

    override fun setVideoEnabled(callId: Long, enabled: Boolean, useFrontCamera: Boolean) {
        val engine = nativeEngine ?: return
        runCatching {
            applyStreamSources(
                engine = engine,
                callId = callId,
                videoEnabled = enabled,
                useFrontCamera = useFrontCamera
            )
        }
    }

    override fun setSpeakerphoneEnabled(enabled: Boolean) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            am.isSpeakerphoneOn = enabled
        }
    }

    override fun stopCall(callId: Long) {
        val engine = nativeEngine
        if (engine != null) {
            runCatching { engine.stop(callId) }
        }
        releaseAudioRoute()
    }

    private fun applyStreamSources(
        engine: NTgCalls,
        callId: Long,
        videoEnabled: Boolean,
        useFrontCamera: Boolean
    ) {
        val devices = cachedDevices ?: runCatching { NTgCalls.getMediaDevices() }.getOrNull()?.also {
            cachedDevices = it
        }
        val micName = devices?.microphone?.firstOrNull()?.name ?: ""
        val speakerName = devices?.speaker?.firstOrNull()?.name ?: ""
        val cameraName = if (videoEnabled) selectCameraName(devices?.camera.orEmpty(), useFrontCamera) else null

        val captureDesc = MediaDescription(
            AudioDescription(MediaSource.DEVICE, 48_000, 1, micName, true),
            null,
            cameraName?.let { cam ->
                VideoDescription(MediaSource.DEVICE, 1280, 720, 30, cam, true)
            },
            null
        )
        val playbackDesc = MediaDescription(
            null,
            AudioDescription(MediaSource.DEVICE, 48_000, 1, speakerName, true),
            null,
            null
        )

        engine.setStreamSources(callId, StreamMode.CAPTURE, captureDesc)
        engine.setStreamSources(callId, StreamMode.PLAYBACK, playbackDesc)
    }

    private fun selectCameraName(cameras: List<DeviceInfo>, wantFront: Boolean): String {
        if (cameras.isEmpty()) return ""
        val matched = cameras.firstOrNull { info ->
            val metaFront = runCatching {
                JSONObject(info.metadata).optBoolean("is_front", false)
            }.getOrDefault(info.name.contains("front", ignoreCase = true))
            metaFront == wantFront
        }
        return (matched ?: cameras.first()).name
    }

    private fun dispatchI420Frame(sink: VideoSink, frame: Frame) {
        val fd = frame.frame_data
        val width = fd.width
        val height = fd.height
        if (width <= 0 || height <= 0) return

        val chromaWidth = (width + 1) / 2
        val chromaHeight = (height + 1) / 2
        val ySize = width * height
        val uvSize = chromaWidth * chromaHeight
        if (frame.data.size < ySize + uvSize * 2) return

        val buffer = JavaI420Buffer.allocate(width, height)
        copyPlane(frame.data, 0, width, height, buffer.dataY, buffer.strideY)
        copyPlane(frame.data, ySize, chromaWidth, chromaHeight, buffer.dataU, buffer.strideU)
        copyPlane(frame.data, ySize + uvSize, chromaWidth, chromaHeight, buffer.dataV, buffer.strideV)

        val rotationDeg = when (fd.rotation) {
            VideoRotation.VIDEO_ROTATION_0 -> 0
            VideoRotation.VIDEO_ROTATION_90 -> 90
            VideoRotation.VIDEO_ROTATION_180 -> 180
            VideoRotation.VIDEO_ROTATION_270 -> 270
        }
        val videoFrame = VideoFrame(buffer, rotationDeg, fd.absolute_capture_timestamp_ms * 1_000_000L)
        try {
            sink.onFrame(videoFrame)
        } finally {
            videoFrame.release()
        }
    }

    private fun copyPlane(
        src: ByteArray,
        srcOffset: Int,
        rowBytes: Int,
        rows: Int,
        dst: ByteBuffer,
        dstStride: Int
    ) {
        val dup = dst.duplicate()
        if (dstStride == rowBytes) {
            dup.position(0)
            dup.put(src, srcOffset, rowBytes * rows)
        } else {
            for (r in 0 until rows) {
                dup.position(r * dstStride)
                dup.put(src, srcOffset + r * rowBytes, rowBytes)
            }
        }
    }

    private fun acquireCommunicationAudioRoute(speakerOn: Boolean) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            if (savedAudioMode == null) savedAudioMode = am.mode
            if (savedSpeakerState == null) savedSpeakerState = am.isSpeakerphoneOn
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            am.isSpeakerphoneOn = speakerOn

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest == null) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req)
            }
        }
    }

    private fun releaseAudioRoute() {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            }
            savedSpeakerState?.let { am.isSpeakerphoneOn = it }
            savedAudioMode?.let { am.mode = it }
            savedSpeakerState = null
            savedAudioMode = null
        }
    }
}
