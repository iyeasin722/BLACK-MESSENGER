package com.example.call.webrtc

import android.content.Context
import com.example.call.model.CallType
import com.example.call.model.IceServerDto
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraEnumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.Collections
import javax.inject.Inject
import javax.inject.Singleton

sealed interface RtcEngineEvent {
    data class LocalIceCandidate(
        val sdpMid: String?,
        val sdpMLineIndex: Int,
        val sdp: String
    ) : RtcEngineEvent

    data class IceConnectionChanged(val stateLabel: String, val isConnected: Boolean, val needsRestart: Boolean) : RtcEngineEvent
    data class Error(val message: String) : RtcEngineEvent
}

interface RtcEngine {
    val events: Flow<RtcEngineEvent>
    val localVideoTrackFlow: StateFlow<VideoTrack?>
    val remoteVideoTrackFlow: StateFlow<VideoTrack?>
    val eglContext: EglBase.Context?

    fun prepareSession(callType: CallType, iceServers: List<IceServerDto>)
    fun createOffer(iceRestart: Boolean = false, onSuccess: (String) -> Unit, onFailure: (String) -> Unit)
    fun createAnswer(onSuccess: (String) -> Unit, onFailure: (String) -> Unit)
    fun setRemoteOffer(sdp: String, onSuccess: () -> Unit, onFailure: (String) -> Unit)
    fun setRemoteAnswer(sdp: String, onSuccess: () -> Unit, onFailure: (String) -> Unit)
    fun addRemoteIceCandidate(candidate: String, sdpMid: String?, sdpMLineIndex: Int)
    fun setMicMuted(muted: Boolean)
    fun setCameraEnabled(enabled: Boolean)
    fun switchCamera(onDone: (Boolean) -> Unit = {})
    fun disposeSession()
}

@Singleton
class AndroidWebRtcPeerManager @Inject constructor(
    @ApplicationContext private val context: Context
) : RtcEngine {

    private val _events = MutableSharedFlow<RtcEngineEvent>(extraBufferCapacity = 64)
    override val events: Flow<RtcEngineEvent> = _events.asSharedFlow()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    override val localVideoTrackFlow: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    override val remoteVideoTrackFlow: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private var eglBase: EglBase? = null
    override val eglContext: EglBase.Context?
        get() = ensureEglBase().eglBaseContext

    private var factoryInitialized = false
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var peerConnection: PeerConnection? = null

    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

    private var isFrontCamera = true
    private var currentCallType = CallType.VOICE

    @Volatile
    private var remoteDescriptionApplied = false
    private val pendingIceCandidates = Collections.synchronizedList(mutableListOf<IceCandidate>())

    @Synchronized
    private fun ensureEglBase(): EglBase {
        return eglBase ?: EglBase.create().also { eglBase = it }
    }

    @Synchronized
    private fun ensureFactory(): PeerConnectionFactory {
        if (!factoryInitialized) {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(context)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
            factoryInitialized = true
        }
        peerConnectionFactory?.let { return it }

        val egl = ensureEglBase()
        val adm = JavaAudioDeviceModule.builder(context)
            .setUseHardwareAcousticEchoCanceler(true)
            .setUseHardwareNoiseSuppressor(true)
            .createAudioDeviceModule()
        audioDeviceModule = adm

        val encoderFactory = DefaultVideoEncoderFactory(egl.eglBaseContext, true, true)
        val decoderFactory = DefaultVideoDecoderFactory(egl.eglBaseContext)

        return PeerConnectionFactory.builder()
            .setAudioDeviceModule(adm)
            .setVideoEncoderFactory(encoderFactory)
            .setVideoDecoderFactory(decoderFactory)
            .createPeerConnectionFactory()
            .also { peerConnectionFactory = it }
    }

    @Synchronized
    override fun prepareSession(callType: CallType, iceServers: List<IceServerDto>) {
        disposeSession()
        currentCallType = callType
        isFrontCamera = true
        remoteDescriptionApplied = false
        pendingIceCandidates.clear()

        val factory = ensureFactory()
        val rtcServers = iceServers.mapNotNull { entry ->
            if (entry.urls.isEmpty()) return@mapNotNull null
            PeerConnection.IceServer.builder(entry.urls).apply {
                if (!entry.username.isNullOrBlank()) setUsername(entry.username)
                if (!entry.credential.isNullOrBlank()) setPassword(entry.credential)
            }.createIceServer()
        }.ifEmpty {
            listOf(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer())
        }

        val rtcConfig = PeerConnection.RTCConfiguration(rtcServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            iceTransportsType = PeerConnection.IceTransportsType.ALL
        }

        val pc = factory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(newState: PeerConnection.SignalingState?) = Unit

            override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                when (newState) {
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> {
                        _events.tryEmit(
                            RtcEngineEvent.IceConnectionChanged(
                                stateLabel = "Encrypted P2P Media Connected",
                                isConnected = true,
                                needsRestart = false
                            )
                        )
                    }
                    PeerConnection.IceConnectionState.DISCONNECTED -> {
                        _events.tryEmit(
                            RtcEngineEvent.IceConnectionChanged(
                                stateLabel = "Network Interrupted · Reconnecting ICE",
                                isConnected = false,
                                needsRestart = true
                            )
                        )
                    }
                    PeerConnection.IceConnectionState.FAILED -> {
                        _events.tryEmit(
                            RtcEngineEvent.IceConnectionChanged(
                                stateLabel = "ICE Failed · Restarting Transport",
                                isConnected = false,
                                needsRestart = true
                            )
                        )
                    }
                    PeerConnection.IceConnectionState.CHECKING -> {
                        _events.tryEmit(
                            RtcEngineEvent.IceConnectionChanged(
                                stateLabel = "Checking ICE Candidates",
                                isConnected = false,
                                needsRestart = false
                            )
                        )
                    }
                    else -> Unit
                }
            }

            override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
            override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) = Unit

            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate != null) {
                    _events.tryEmit(
                        RtcEngineEvent.LocalIceCandidate(
                            sdpMid = candidate.sdpMid,
                            sdpMLineIndex = candidate.sdpMLineIndex,
                            sdp = candidate.sdp
                        )
                    )
                }
            }

            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
            override fun onAddStream(stream: MediaStream?) = Unit
            override fun onRemoveStream(stream: MediaStream?) = Unit
            override fun onDataChannel(dataChannel: DataChannel?) = Unit
            override fun onRenegotiationNeeded() = Unit
            override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) = Unit

            override fun onTrack(transceiver: RtpTransceiver?) {
                val track = transceiver?.receiver?.track()
                if (track is VideoTrack) {
                    track.setEnabled(true)
                    _remoteVideoTrack.value = track
                }
            }
        })

        if (pc == null) {
            _events.tryEmit(RtcEngineEvent.Error("Unable to initialize WebRTC PeerConnection."))
            return
        }
        peerConnection = pc

        val audioConstraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
        }
        val aSource = factory.createAudioSource(audioConstraints)
        audioSource = aSource
        val aTrack = factory.createAudioTrack("BLACK_AUDIO_0", aSource).apply { setEnabled(true) }
        localAudioTrack = aTrack
        pc.addTrack(aTrack, listOf("black_media_stream"))

        if (callType == CallType.VIDEO) {
            startLocalVideoCapture(factory, pc)
        }
    }

    private fun startLocalVideoCapture(factory: PeerConnectionFactory, pc: PeerConnection) {
        val enumerator: CameraEnumerator = if (Camera2Enumerator.isSupported(context)) {
            Camera2Enumerator(context)
        } else {
            Camera1Enumerator(true)
        }
        val capturer = createPreferredCapturer(enumerator, frontFirst = true) ?: run {
            _events.tryEmit(RtcEngineEvent.Error("No camera device available for video capture."))
            return
        }
        videoCapturer = capturer
        val helper = SurfaceTextureHelper.create("BlackRtcCaptureThread", ensureEglBase().eglBaseContext)
        surfaceTextureHelper = helper
        val vSource = factory.createVideoSource(capturer.isScreencast)
        videoSource = vSource
        capturer.initialize(helper, context, vSource.capturerObserver)
        runCatching { capturer.startCapture(720, 1280, 30) }
            .onFailure { _events.tryEmit(RtcEngineEvent.Error("Camera capture failed: ${it.message}")) }

        val vTrack = factory.createVideoTrack("BLACK_VIDEO_0", vSource).apply { setEnabled(true) }
        localVideoTrack = vTrack
        _localVideoTrack.value = vTrack
        pc.addTrack(vTrack, listOf("black_media_stream"))
    }

    private fun createPreferredCapturer(
        enumerator: CameraEnumerator,
        frontFirst: Boolean
    ): CameraVideoCapturer? {
        val names = enumerator.deviceNames
        val preferred = names.firstOrNull { name ->
            if (frontFirst) enumerator.isFrontFacing(name) else enumerator.isBackFacing(name)
        } ?: names.firstOrNull()
        return preferred?.let { enumerator.createCapturer(it, null) }
    }

    override fun createOffer(
        iceRestart: Boolean,
        onSuccess: (String) -> Unit,
        onFailure: (String) -> Unit
    ) {
        val pc = peerConnection ?: run {
            onFailure("PeerConnection not initialized")
            return
        }
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", (currentCallType == CallType.VIDEO).toString()))
            if (iceRestart) {
                mandatory.add(MediaConstraints.KeyValuePair("IceRestart", "true"))
            }
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp == null) {
                    onFailure("Empty SDP offer generated")
                    return
                }
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() = onSuccess(sdp.description)
                    override fun onSetFailure(error: String?) = onFailure(error ?: "Failed setting local SDP offer")
                }, sdp)
            }

            override fun onCreateFailure(error: String?) = onFailure(error ?: "Failed creating SDP offer")
        }, constraints)
    }

    override fun createAnswer(onSuccess: (String) -> Unit, onFailure: (String) -> Unit) {
        val pc = peerConnection ?: run {
            onFailure("PeerConnection not initialized")
            return
        }
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", (currentCallType == CallType.VIDEO).toString()))
        }
        pc.createAnswer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp == null) {
                    onFailure("Empty SDP answer generated")
                    return
                }
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() = onSuccess(sdp.description)
                    override fun onSetFailure(error: String?) = onFailure(error ?: "Failed setting local SDP answer")
                }, sdp)
            }

            override fun onCreateFailure(error: String?) = onFailure(error ?: "Failed creating SDP answer")
        }, constraints)
    }

    override fun setRemoteOffer(sdp: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        setRemoteDescription(SessionDescription(SessionDescription.Type.OFFER, sdp), onSuccess, onFailure)
    }

    override fun setRemoteAnswer(sdp: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        setRemoteDescription(SessionDescription(SessionDescription.Type.ANSWER, sdp), onSuccess, onFailure)
    }

    private fun setRemoteDescription(
        description: SessionDescription,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        val pc = peerConnection ?: run {
            onFailure("PeerConnection not initialized")
            return
        }
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                remoteDescriptionApplied = true
                drainPendingIceCandidates()
                onSuccess()
            }

            override fun onSetFailure(error: String?) {
                onFailure(error ?: "Failed setting remote SDP ${description.type}")
            }
        }, description)
    }

    override fun addRemoteIceCandidate(candidate: String, sdpMid: String?, sdpMLineIndex: Int) {
        val ice = IceCandidate(sdpMid, sdpMLineIndex, candidate)
        val pc = peerConnection
        if (pc != null && remoteDescriptionApplied) {
            pc.addIceCandidate(ice)
        } else {
            pendingIceCandidates.add(ice)
        }
    }

    private fun drainPendingIceCandidates() {
        val pc = peerConnection ?: return
        synchronized(pendingIceCandidates) {
            pendingIceCandidates.forEach { pc.addIceCandidate(it) }
            pendingIceCandidates.clear()
        }
    }

    override fun setMicMuted(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
    }

    override fun setCameraEnabled(enabled: Boolean) {
        val pc = peerConnection ?: return
        val factory = peerConnectionFactory ?: return
        if (enabled && videoCapturer == null) {
            currentCallType = CallType.VIDEO
            startLocalVideoCapture(factory, pc)
        } else {
            localVideoTrack?.setEnabled(enabled)
        }
    }

    override fun switchCamera(onDone: (Boolean) -> Unit) {
        val capturer = videoCapturer ?: run {
            onDone(isFrontCamera)
            return
        }
        capturer.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
            override fun onCameraSwitchDone(isFront: Boolean) {
                isFrontCamera = isFront
                onDone(isFront)
            }

            override fun onCameraSwitchError(errorDescription: String?) {
                _events.tryEmit(RtcEngineEvent.Error(errorDescription ?: "Camera switch failed"))
                onDone(isFrontCamera)
            }
        })
    }

    @Synchronized
    override fun disposeSession() {
        remoteDescriptionApplied = false
        pendingIceCandidates.clear()
        _remoteVideoTrack.value = null
        _localVideoTrack.value = null

        runCatching { videoCapturer?.stopCapture() }
        runCatching { videoCapturer?.dispose() }
        videoCapturer = null

        runCatching { localVideoTrack?.dispose() }
        localVideoTrack = null
        runCatching { videoSource?.dispose() }
        videoSource = null
        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null

        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null
        runCatching { audioSource?.dispose() }
        audioSource = null

        runCatching { peerConnection?.close() }
        runCatching { peerConnection?.dispose() }
        peerConnection = null
    }

    private abstract class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(error: String?) = Unit
        override fun onSetFailure(error: String?) = Unit
    }
}
