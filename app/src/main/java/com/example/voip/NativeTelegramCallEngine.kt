package com.example.voip

import android.content.Context
import android.media.AudioManager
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import org.webrtc.ContextUtils
import org.webrtc.JavaI420Buffer
import org.webrtc.VideoFrame
import org.webrtc.VideoSink
import java.nio.ByteBuffer
import java.util.Locale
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
    val currentAudioRoute: StateFlow<CallAudioOutputRoute>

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
    fun queryCallTransportSummary(callId: Long): String? = null
}

object NoOpTelegramVoipEngine : TelegramVoipEngine {
    private val defaultAudioRoute = MutableStateFlow(CallAudioOutputRoute.EARPIECE)

    override val isEngineAvailable: Boolean = false
    override val engineSummary: String = "No-op VoIP engine (test / host)"
    override val currentAudioRoute: StateFlow<CallAudioOutputRoute> = defaultAudioRoute.asStateFlow()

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
    @ApplicationContext private val context: Context,
    private val callAudioRouter: CallAudioRouter
) : TelegramVoipEngine {

    private val lock = Any()
    private var nativeEngine: NTgCalls? = null
    private var cachedDevices: MediaDevices? = null

    @Volatile
    private var lastEngineLoadError: String? = null

    @Volatile
    private var signalingCallback: ((Long, ByteArray) -> Unit)? = null

    @Volatile
    private var connectionCallback: ((Long, VoipConnectionState) -> Unit)? = null

    @Volatile
    private var localVideoSink: VideoSink? = null

    @Volatile
    private var remoteVideoSink: VideoSink? = null

    @Volatile
    private var activeVoipCallId: Long? = null
    @Volatile
    private var userRequestedMute: Boolean = false
    @Volatile
    private var focusMutedTemporarily: Boolean = false

    override val currentAudioRoute: StateFlow<CallAudioOutputRoute>
        get() = callAudioRouter.currentRoute

    init {
        callAudioRouter.setAudioFocusObserver { focusChange ->
            synchronized(lock) {
                val callId = activeVoipCallId ?: return@synchronized
                val engine = nativeEngine ?: return@synchronized
                when (focusChange) {
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                        if (!userRequestedMute && !focusMutedTemporarily) {
                            focusMutedTemporarily = true
                            runCatching { engine.mute(callId) }
                        }
                    }
                    AudioManager.AUDIOFOCUS_LOSS -> {
                        focusMutedTemporarily = true
                        runCatching { engine.mute(callId) }
                    }
                    AudioManager.AUDIOFOCUS_GAIN -> {
                        if (focusMutedTemporarily && !userRequestedMute) {
                            focusMutedTemporarily = false
                            runCatching { engine.unmute(callId) }
                        }
                    }
                }
            }
        }
    }

    override val isEngineAvailable: Boolean
        get() = ensureEngine() != null

    override val engineSummary: String
        get() {
            val loaded = ensureEngine() != null
            if (!loaded) {
                val detail = lastEngineLoadError?.let { " ($it)" }.orEmpty()
                return "NTgCalls 3.0.5 unavailable$detail"
            }
            return runCatching {
                val pong = NTgCalls.ping()
                "NTgCalls 3.0.5 C++ WebRTC + Oboe ($pong)"
            }.getOrElse {
                "NTgCalls 3.0.5 C++ WebRTC + Oboe"
            }
        }

    private fun ensureEngine(): NTgCalls? = synchronized(lock) {
        nativeEngine?.let { return@synchronized it }
        try {
            ContextUtils.initialize(context.applicationContext)
            val created = NTgCalls().apply {
                onSignalingData { chatId, data ->
                    if (activeVoipCallId == chatId) {
                        runCatching { signalingCallback?.invoke(chatId, data) }
                    }
                }
                onConnectionChange { chatId, info ->
                    if (activeVoipCallId == chatId || info.state == ConnectionState.CLOSED) {
                        val mapped = when (info.state) {
                            ConnectionState.CONNECTING -> VoipConnectionState.CONNECTING
                            ConnectionState.CONNECTED -> VoipConnectionState.CONNECTED
                            ConnectionState.FAILED -> VoipConnectionState.FAILED
                            ConnectionState.TIMEOUT -> VoipConnectionState.TIMEOUT
                            ConnectionState.CLOSED -> VoipConnectionState.CLOSED
                        }
                        runCatching { connectionCallback?.invoke(chatId, mapped) }
                    }
                }
                onFrames { _, mode, device, frames ->
                    if (device != StreamDevice.CAMERA && device != StreamDevice.SCREEN) return@onFrames
                    val sink = when (mode) {
                        StreamMode.CAPTURE -> localVideoSink
                        StreamMode.PLAYBACK -> remoteVideoSink
                    } ?: return@onFrames
                    for (frame in frames) {
                        runCatching { dispatchI420Frame(sink, frame) }
                    }
                }
            }
            lastEngineLoadError = null
            nativeEngine = created
            created
        } catch (t: Throwable) {
            lastEngineLoadError = "${t::class.java.simpleName}: ${t.message ?: "failed to load libntgcalls.so"}"
            null
        }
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
            ?: return Result.failure(
                IllegalStateException(
                    lastEngineLoadError?.let { "Native C++ NTgCalls engine failed to load ($it)." }
                        ?: "Native C++ NTgCalls engine failed to load."
                )
            )
        return synchronized(lock) {
            runCatching {
                activeVoipCallId = callId
                userRequestedMute = false
                focusMutedTemporarily = false
                callAudioRouter.acquireCallAudioSession(speakerOn = isVideo)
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
                releaseAudioRouteLocked()
            }
        }
    }

    override fun sendSignalingData(callId: Long, data: ByteArray) {
        synchronized(lock) {
            if (activeVoipCallId != callId) return
            val engine = nativeEngine ?: return
            runCatching {
                engine.sendSignalingData(callId, data)
            }
        }
    }

    override fun setMicMuted(callId: Long, muted: Boolean) {
        synchronized(lock) {
            userRequestedMute = muted
            if (!muted) focusMutedTemporarily = false
            if (activeVoipCallId != callId) return
            val engine = nativeEngine ?: return
            runCatching {
                if (muted) engine.mute(callId) else engine.unmute(callId)
            }
        }
    }

    override fun setVideoEnabled(callId: Long, enabled: Boolean, useFrontCamera: Boolean) {
        synchronized(lock) {
            if (activeVoipCallId != callId) return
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
    }

    override fun setSpeakerphoneEnabled(enabled: Boolean) {
        callAudioRouter.setSpeakerphoneEnabled(enabled)
    }

    override fun stopCall(callId: Long) {
        synchronized(lock) {
            val engine = nativeEngine
            if (engine != null) {
                runCatching { engine.stop(callId) }
            }
            if (activeVoipCallId == callId || activeVoipCallId == null) {
                releaseAudioRouteLocked()
            }
        }
    }

    override fun queryCallTransportSummary(callId: Long): String? = synchronized(lock) {
        val engine = nativeEngine ?: return@synchronized null
        if (activeVoipCallId != callId) return@synchronized null
        val mode = runCatching { engine.getConnectionMode(callId).name }.getOrNull()
        val callInfo = runCatching { engine.calls()[callId] }.getOrNull()
        val mediaState = runCatching { engine.getState(callId) }.getOrNull()
        val cpu = runCatching { engine.cpuUsage() }.getOrNull()
        val route = callAudioRouter.currentRoute.value
        val hasFocus = callAudioRouter.hasAudioFocus.value

        buildString {
            append("NTgCalls C++")
            if (!mode.isNullOrBlank()) append(" · ").append(mode)
            if (callInfo != null) {
                append(" · TX:${callInfo.capture.name}/RX:${callInfo.playback.name}")
            }
            append(" · ").append(route.name.replace('_', ' '))
            if (!hasFocus) {
                append(" · Focus Paused")
            } else if (mediaState?.muted == true) {
                append(" · Muted")
            }
            if (cpu != null && cpu > 0.0) {
                append(String.format(Locale.US, " · %.0f%% CPU", cpu))
            }
        }
    }

    private fun applyStreamSources(
        engine: NTgCalls,
        callId: Long,
        videoEnabled: Boolean,
        useFrontCamera: Boolean
    ) {
        val devices = runCatching { NTgCalls.getMediaDevices() }.getOrNull()?.also {
            cachedDevices = it
        } ?: cachedDevices
        val micInput = resolveAudioDeviceInput(devices?.microphone?.firstOrNull(), isMicrophone = true)
        val speakerInput = resolveAudioDeviceInput(devices?.speaker?.firstOrNull(), isMicrophone = false)
        val cameraInput = if (videoEnabled) {
            selectCameraMetadata(devices?.camera.orEmpty(), useFrontCamera)
        } else {
            null
        }

        val captureDesc = MediaDescription(
            AudioDescription(MediaSource.DEVICE, 48_000, 1, micInput, true),
            null,
            cameraInput?.let { cam ->
                VideoDescription(MediaSource.DEVICE, 1280, 720, 30, cam, true)
            },
            null
        )
        val playbackDesc = MediaDescription(
            null,
            AudioDescription(MediaSource.DEVICE, 48_000, 1, speakerInput, true),
            null,
            null
        )

        engine.setStreamSources(callId, StreamMode.CAPTURE, captureDesc)
        engine.setStreamSources(callId, StreamMode.PLAYBACK, playbackDesc)
    }

    internal fun resolveAudioDeviceInput(device: DeviceInfo?, isMicrophone: Boolean): String {
        val rawMeta = device?.metadata?.trim().orEmpty()
        if (rawMeta.startsWith("{")) {
            val parsed = runCatching { JSONObject(rawMeta) }.getOrNull()
            if (parsed != null && parsed.has("is_microphone")) {
                return rawMeta
            }
        }
        return JSONObject().put("is_microphone", isMicrophone).toString()
    }

    internal fun selectCameraMetadata(cameras: List<DeviceInfo>, wantFront: Boolean): String? {
        if (cameras.isEmpty()) return null
        val matched = cameras.firstOrNull { info ->
            val metaFront = runCatching {
                JSONObject(info.metadata).optBoolean("is_front", false)
            }.getOrDefault(info.name.contains("front", ignoreCase = true))
            metaFront == wantFront
        } ?: cameras.first()
        val rawMeta = matched.metadata.trim()
        if (rawMeta.startsWith("{")) {
            val parsed = runCatching { JSONObject(rawMeta) }.getOrNull()
            if (parsed != null && parsed.optString("id").isNotBlank()) {
                return rawMeta
            }
        }
        val camId = matched.name.trim().ifBlank { return null }
        return JSONObject()
            .put("id", camId)
            .put("is_front", wantFront)
            .toString()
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

    private fun releaseAudioRouteLocked() {
        activeVoipCallId = null
        userRequestedMute = false
        focusMutedTemporarily = false
        callAudioRouter.releaseCallAudioSession()
    }
}
