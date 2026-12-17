package com.example.voip

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.pytgcalls.ConnectionKind
import io.github.pytgcalls.ConnectionState
import io.github.pytgcalls.NTgCalls
import io.github.pytgcalls.VideoRotation
import io.github.pytgcalls.devices.JavaVideoCapturerModule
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
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import org.webrtc.ContextUtils
import org.webrtc.EglBase
import org.webrtc.JavaI420Buffer
import org.webrtc.VideoFrame
import org.webrtc.VideoSink
import java.nio.ByteBuffer
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class VoipProtocolConfig(
    val minLayer: Int = 92,
    val maxLayer: Int = 92,
    val udpP2p: Boolean = true,
    val udpReflector: Boolean = true,
    val libraryVersions: List<String> = listOf("8.0.0", "9.0.0", "12.0.0", "13.0.0")
)

data class VoipRtcServer(
    val id: Long,
    val ipv4: String,
    val ipv6: String,
    val port: Int,
    val username: String? = null,
    val password: String? = null,
    val turn: Boolean,
    val stun: Boolean,
    val tcp: Boolean,
    val peerTag: ByteArray? = null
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

/**
 * Serializes access to NTgCalls' [io.github.pytgcalls.devices.SmartVideoSource] shared [EglBase],
 * whose lazy initialization writes an unsynchronized, non-volatile static field and is also called
 * from native video encoder/decoder factory setup without JNI ExceptionCheck.
 */
object NtgCallsEglGuard {
    private val eglLock = Any()

    fun ensureSharedEglContext(context: Context): Result<EglBase.Context> = synchronized(eglLock) {
        runCatching {
            ContextUtils.initialize(context.applicationContext ?: context)
            JavaVideoCapturerModule.getSharedEGLContext()
                ?: throw IllegalStateException("NTgCalls shared EGL context is null.")
        }
    }
}

@Singleton
class NtgCallsVoipEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val callAudioRouter: CallAudioRouter
) : TelegramVoipEngine {

    private val lock = Any()
    private val sinkLock = Any()
    private var nativeEngine: NTgCalls? = null
    private val startedCallIds = mutableSetOf<Long>()
    private val connectedCallIds = mutableSetOf<Long>()
    private var activeCallReceivesVideo: Boolean = false

    @OptIn(ExperimentalCoroutinesApi::class)
    private val callbackScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO.limitedParallelism(1) + CoroutineExceptionHandler { _, _ -> }
    )
    private val connectionEventChannel = Channel<Pair<Long, VoipConnectionState>>(Channel.UNLIMITED)

    @Volatile
    private var cachedProtocol: VoipProtocolConfig? = null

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
        callbackScope.launch {
            for ((chatId, state) in connectionEventChannel) {
                runCatching { connectionCallback?.invoke(chatId, state) }
            }
        }
        callAudioRouter.setAudioFocusObserver { focusChange ->
            synchronized(lock) {
                val callId = activeVoipCallId ?: return@synchronized
                if (!startedCallIds.contains(callId)) return@synchronized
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
            ContextUtils.initialize(context.applicationContext ?: context)
            val created = NTgCalls().apply {
                // NTgCalls' native CallVoidMethodV helper does not call JNI ExceptionCheck();
                // wrap every callback body in runCatching so no Throwable can escape back into C++.
                onSignalingData { chatId, data ->
                    runCatching {
                        if (activeVoipCallId == chatId && data != null && data.isNotEmpty()) {
                            signalingCallback?.invoke(chatId, data.copyOf())
                        }
                    }
                }
                onConnectionChange { chatId, info ->
                    runCatching {
                        val safeInfo = info ?: return@runCatching
                        val kind = safeInfo.kind ?: return@runCatching
                        val state = safeInfo.state ?: return@runCatching
                        if (!shouldForwardConnectionEvent(activeVoipCallId, chatId, kind)) {
                            return@runCatching
                        }
                        val mapped = when (state) {
                            ConnectionState.CONNECTING -> VoipConnectionState.CONNECTING
                            ConnectionState.CONNECTED -> VoipConnectionState.CONNECTED
                            ConnectionState.FAILED -> VoipConnectionState.FAILED
                            ConnectionState.TIMEOUT -> VoipConnectionState.TIMEOUT
                            ConnectionState.CLOSED -> VoipConnectionState.CLOSED
                        }
                        // Always hop off NTgCalls' native C++ callback thread so downstream stopCall() /
                        // queryCallTransportSummary() never re-enter or join the callback thread itself.
                        connectionEventChannel.trySend(chatId to mapped)
                    }
                }
                onFrames { chatId, mode, device, frames ->
                    runCatching {
                        val safeMode = mode ?: return@runCatching
                        val safeFrames = frames ?: return@runCatching
                        if (!shouldDispatchFrames(activeVoipCallId, chatId, safeMode, device)) {
                            return@runCatching
                        }
                        synchronized(sinkLock) {
                            if (activeVoipCallId != chatId) return@synchronized
                            val sink = when (safeMode) {
                                StreamMode.CAPTURE -> localVideoSink
                                StreamMode.PLAYBACK -> remoteVideoSink
                            } ?: return@synchronized
                            for (frame in safeFrames) {
                                if (frame != null) {
                                    runCatching { dispatchI420Frame(sink, frame) }
                                }
                            }
                        }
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
        cachedProtocol?.let { return it }
        return runCatching {
            ContextUtils.initialize(context.applicationContext ?: context)
            val proto = NTgCalls.getProtocol()
            VoipProtocolConfig(
                minLayer = proto.min_layer,
                maxLayer = proto.max_layer,
                udpP2p = proto.udp_p2p,
                udpReflector = proto.udp_reflector,
                libraryVersions = proto.library_versions
            ).also { cachedProtocol = it }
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
        synchronized(sinkLock) {
            localVideoSink = localSink
            remoteVideoSink = remoteSink
        }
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
        if (encryptionKey.size != EXPECTED_ENCRYPTION_KEY_BYTES) {
            return Result.failure(
                IllegalArgumentException(
                    "Invalid Telegram call encryption key length (${encryptionKey.size}); expected $EXPECTED_ENCRYPTION_KEY_BYTES bytes."
                )
            )
        }
        val engine = ensureEngine()
            ?: return Result.failure(
                IllegalStateException(
                    lastEngineLoadError?.let { "Native C++ NTgCalls engine failed to load ($it)." }
                        ?: "Native C++ NTgCalls engine failed to load."
                )
            )
        // Pre-warm SmartVideoSource's unsynchronized static EglBase on the JVM before entering
        // native connectP2p (where create_video_encoder/decoder_factory call getSharedEGLContext()
        // without JNI ExceptionCheck).
        NtgCallsEglGuard.ensureSharedEglContext(context).onFailure { err ->
            return Result.failure(
                IllegalStateException(
                    "Failed to initialize shared WebRTC EGL context (${err.message ?: err::class.java.simpleName}).",
                    err
                )
            )
        }
        return synchronized(lock) {
            runCatching {
                val previousCallId = activeVoipCallId
                if (previousCallId != null && previousCallId != callId) {
                    connectedCallIds.remove(previousCallId)
                    if (startedCallIds.remove(previousCallId)) {
                        runCatching { engine.stop(previousCallId) }
                    }
                }
                connectedCallIds.remove(callId)
                if (startedCallIds.remove(callId)) {
                    runCatching { engine.stop(callId) }
                }

                activeVoipCallId = callId
                activeCallReceivesVideo = isVideo
                userRequestedMute = false
                focusMutedTemporarily = false
                callAudioRouter.acquireCallAudioSession(speakerOn = isVideo)

                engine.createP2pCall(callId)
                startedCallIds.add(callId)
                engine.skipExchange(callId, encryptionKey, isOutgoing)

                applyStreamSources(
                    engine = engine,
                    callId = callId,
                    videoEnabled = isVideo,
                    receiveRemoteVideo = activeCallReceivesVideo,
                    useFrontCamera = useFrontCamera
                )

                val rtcServers = servers.map(::toNativeRtcServer)
                val versions = libraryVersions.filter { it.isNotBlank() }.ifEmpty { getProtocol().libraryVersions }
                val normalizedCustomParams = normalizeCustomParameters(customParameters)
                engine.connectP2p(callId, rtcServers, versions, allowP2p, normalizedCustomParams)
                connectedCallIds.add(callId)
                Unit
            }.onFailure {
                connectedCallIds.remove(callId)
                if (startedCallIds.remove(callId)) {
                    runCatching { engine.stop(callId) }
                }
                if (activeVoipCallId == callId) {
                    releaseAudioRouteLocked()
                }
            }
        }
    }

    override fun sendSignalingData(callId: Long, data: ByteArray) {
        if (data.isEmpty()) return
        synchronized(lock) {
            if (activeVoipCallId != callId || !startedCallIds.contains(callId)) return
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
            if (activeVoipCallId != callId || !startedCallIds.contains(callId)) return
            val engine = nativeEngine ?: return
            runCatching {
                if (muted) engine.mute(callId) else engine.unmute(callId)
            }
        }
    }

    override fun setVideoEnabled(callId: Long, enabled: Boolean, useFrontCamera: Boolean) {
        synchronized(lock) {
            if (activeVoipCallId != callId || !startedCallIds.contains(callId)) return
            val engine = nativeEngine ?: return
            if (enabled) activeCallReceivesVideo = true
            runCatching {
                applyStreamSources(
                    engine = engine,
                    callId = callId,
                    videoEnabled = enabled,
                    receiveRemoteVideo = activeCallReceivesVideo,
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
            connectedCallIds.remove(callId)
            val engine = nativeEngine
            if (engine != null && startedCallIds.remove(callId)) {
                runCatching { engine.stop(callId) }
            }
            if (activeVoipCallId == callId) {
                releaseAudioRouteLocked()
            }
        }
    }

    override fun queryCallTransportSummary(callId: Long): String? = synchronized(lock) {
        val engine = nativeEngine ?: return@synchronized null
        if (activeVoipCallId != callId || !connectedCallIds.contains(callId)) return@synchronized null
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
        receiveRemoteVideo: Boolean,
        useFrontCamera: Boolean
    ) {
        // Avoid NTgCalls.getMediaDevices(): on Android it unconditionally invokes
        // JavaVideoCapturerModule.getDevices() -> Camera2Enumerator without JNI ExceptionCheck
        // or null checks (even on voice-only calls), while OboeDeviceModule only reads
        // {"is_microphone":true/false}. Enumerate cameras safely in Kotlin only when permitted.
        val canCaptureVideo = videoEnabled && CallPermissionsHelper.hasCameraPermission(context)
        val devices = if (canCaptureVideo) {
            MediaDevices(emptyList(), emptyList(), enumerateCameraDevicesSafely(), emptyList())
        } else {
            null
        }
        val (captureDesc, playbackDesc) = buildStreamDescriptions(
            devices = devices,
            videoEnabled = canCaptureVideo,
            receiveRemoteVideo = receiveRemoteVideo,
            useFrontCamera = useFrontCamera
        )

        if (captureDesc.camera != null) {
            runCatching {
                engine.setStreamSources(callId, StreamMode.CAPTURE, captureDesc)
            }.onFailure {
                // Fall back to audio-only capture if camera opening fails so the call still connects.
                val audioOnlyCapture = MediaDescription(captureDesc.microphone, null, null, null)
                engine.setStreamSources(callId, StreamMode.CAPTURE, audioOnlyCapture)
            }
        } else {
            engine.setStreamSources(callId, StreamMode.CAPTURE, captureDesc)
        }
        engine.setStreamSources(callId, StreamMode.PLAYBACK, playbackDesc)
    }

    internal fun buildStreamDescriptions(
        devices: MediaDevices?,
        videoEnabled: Boolean,
        receiveRemoteVideo: Boolean,
        useFrontCamera: Boolean
    ): Pair<MediaDescription, MediaDescription> {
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
        // NTgCalls 3.0.5 P2PCall wires remote peer audio to (PLAYBACK, MICROPHONE) — NOT SPEAKER
        // (SPEAKER is loopback system audio) — and routes remote video to onFrames only when
        // playback.camera uses MediaSource.EXTERNAL.
        val playbackDesc = MediaDescription(
            AudioDescription(MediaSource.DEVICE, 48_000, 1, speakerInput, true),
            null,
            if (receiveRemoteVideo) {
                VideoDescription(MediaSource.EXTERNAL, 1280, 720, 30, "", true)
            } else {
                null
            },
            null
        )
        return captureDesc to playbackDesc
    }

    internal fun normalizeCustomParameters(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val isValidJson = when {
            trimmed.startsWith("{") -> runCatching { JSONObject(trimmed) }.isSuccess
            trimmed.startsWith("[") -> runCatching { JSONArray(trimmed) }.isSuccess
            else -> false
        }
        return if (isValidJson) trimmed else null
    }

    internal fun shouldForwardConnectionEvent(
        activeCallId: Long?,
        eventCallId: Long,
        kind: ConnectionKind
    ): Boolean = kind == ConnectionKind.NORMAL && activeCallId != null && activeCallId == eventCallId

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

    internal fun enumerateCameraDevicesSafely(appContext: Context = context): List<DeviceInfo> {
        val cameraManager = runCatching {
            appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        }.getOrNull() ?: return emptyList()
        val ids = runCatching { cameraManager.cameraIdList }.getOrNull() ?: return emptyList()
        val result = ArrayList<DeviceInfo>(ids.size)
        for (id in ids) {
            if (id.isNullOrBlank()) continue
            val isFront = runCatching {
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
            }.getOrDefault(false)
            val metadata = JSONObject()
                .put("id", id)
                .put("is_front", isFront)
                .toString()
            result.add(DeviceInfo(id, metadata))
        }
        return result
    }

    private fun dispatchI420Frame(sink: VideoSink, frame: Frame) {
        val fd = frame.frame_data ?: return
        val data = frame.data ?: return
        val width = fd.width
        val height = fd.height
        if (!isValidI420Frame(width, height, data.size)) return

        val chromaWidth = (width + 1) / 2
        val chromaHeight = (height + 1) / 2
        val ySize = width * height
        val uvSize = chromaWidth * chromaHeight

        val buffer = JavaI420Buffer.allocate(width, height) ?: return
        var handedOffToVideoFrame = false
        try {
            copyPlane(data, 0, width, height, buffer.dataY, buffer.strideY)
            copyPlane(data, ySize, chromaWidth, chromaHeight, buffer.dataU, buffer.strideU)
            copyPlane(data, ySize + uvSize, chromaWidth, chromaHeight, buffer.dataV, buffer.strideV)

            val rotationDeg = when (fd.rotation) {
                VideoRotation.VIDEO_ROTATION_0 -> 0
                VideoRotation.VIDEO_ROTATION_90 -> 90
                VideoRotation.VIDEO_ROTATION_180 -> 180
                VideoRotation.VIDEO_ROTATION_270 -> 270
                null -> 0
            }
            val videoFrame = VideoFrame(buffer, rotationDeg, fd.absolute_capture_timestamp_ms * 1_000_000L)
            handedOffToVideoFrame = true
            try {
                sink.onFrame(videoFrame)
            } finally {
                videoFrame.release()
            }
        } finally {
            if (!handedOffToVideoFrame) {
                buffer.release()
            }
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
        require(dstStride >= rowBytes) { "Invalid I420 plane stride ($dstStride < $rowBytes)." }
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
        activeCallReceivesVideo = false
        userRequestedMute = false
        focusMutedTemporarily = false
        callAudioRouter.releaseCallAudioSession()
    }

    companion object {
        internal const val EXPECTED_ENCRYPTION_KEY_BYTES = 256
        internal const val MAX_VIDEO_DIMENSION = 16_384

        internal fun shouldDispatchFrames(
            activeCallId: Long?,
            eventCallId: Long,
            mode: StreamMode?,
            device: StreamDevice?
        ): Boolean = activeCallId != null &&
            activeCallId == eventCallId &&
            (mode == StreamMode.CAPTURE || mode == StreamMode.PLAYBACK) &&
            (device == StreamDevice.CAMERA || device == StreamDevice.SCREEN)

        internal fun isValidI420Frame(width: Int, height: Int, dataLength: Int): Boolean {
            if (width <= 0 || height <= 0 || dataLength <= 0) return false
            if (width > MAX_VIDEO_DIMENSION || height > MAX_VIDEO_DIMENSION) return false
            val w = width.toLong()
            val h = height.toLong()
            val cw = (w + 1L) / 2L
            val ch = (h + 1L) / 2L
            val totalBytes = w * h + 2L * cw * ch
            return totalBytes in 1L..dataLength.toLong()
        }

        /**
         * NTgCalls' JNI parseRTCServer maps non-null Java username/password/peer_tag to populated
         * std::optional values (so an empty ByteArray sets peer_tag.has_value() = true and causes
         * RTCServer::to_rtc_servers to misclassify WebRTC STUN/TURN servers as Telegram reflectors
         * as well as passing a NULL buffer to GetByteArrayRegion).
         */
        internal fun toNativeRtcServer(server: VoipRtcServer): RTCServer = RTCServer(
            server.id,
            server.ipv4,
            server.ipv6,
            server.port,
            server.username?.takeIf { it.isNotEmpty() },
            server.password?.takeIf { it.isNotEmpty() },
            server.turn,
            server.stun,
            server.tcp,
            server.peerTag?.takeIf { it.isNotEmpty() }
        )
    }
}
