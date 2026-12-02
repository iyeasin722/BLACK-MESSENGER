package com.example

import com.example.call.model.BlackCallHistoryDto
import com.example.call.model.BlackCallSignal
import com.example.call.model.BlackPeerUserDto
import com.example.call.model.CallDirection
import com.example.call.model.CallHistoryItem
import com.example.call.model.CallOutcomeStatus
import com.example.call.model.CallState
import com.example.call.model.CallType
import com.example.call.model.IceServerDto
import com.example.call.model.IceServersResponse
import com.example.call.repository.BlackCallBackendBridge
import com.example.call.repository.BlackCallRepository
import com.example.call.repository.CallHistoryStore
import com.example.call.service.CallAudioGateway
import com.example.call.service.CallServiceController
import com.example.call.signaling.CallSignalingGateway
import com.example.call.webrtc.RtcEngine
import com.example.call.webrtc.RtcEngineEvent
import com.example.data.black.BlackWsEvent
import com.example.tdlib.TelegramRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.webrtc.EglBase
import org.webrtc.VideoTrack

@OptIn(ExperimentalCoroutinesApi::class)
class BlackCallRepositoryTest {

    private class FakeCallSignalingGateway : CallSignalingGateway {
        val signalFlow = MutableSharedFlow<BlackCallSignal>(extraBufferCapacity = 32)
        val socketFlow = MutableSharedFlow<BlackWsEvent>(extraBufferCapacity = 32)
        override val signals: Flow<BlackCallSignal> = signalFlow
        override val socketEvents: Flow<BlackWsEvent> = socketFlow

        var online = true
        val sentFrames = mutableListOf<String>()

        override fun sendInvite(calleeId: String?, calleeUsername: String?, conversationId: String?, callType: CallType): Boolean {
            if (!online) return false
            sentFrames += "invite:${calleeId ?: calleeUsername ?: conversationId}:${callType.wireValue}"
            return true
        }

        override fun sendRinging(callId: String): Boolean = true.also { sentFrames += "ringing:$callId" }
        override fun sendAccept(callId: String): Boolean = true.also { sentFrames += "accept:$callId" }
        override fun sendReject(callId: String, reason: String): Boolean = true.also { sentFrames += "reject:$callId:$reason" }
        override fun sendBusy(callId: String): Boolean = true.also { sentFrames += "busy:$callId" }
        override fun sendOffer(callId: String, sdp: String): Boolean = true.also { sentFrames += "offer:$callId:$sdp" }
        override fun sendAnswer(callId: String, sdp: String): Boolean = true.also { sentFrames += "answer:$callId:$sdp" }
        override fun sendIceCandidate(callId: String, candidate: String, sdpMid: String?, sdpMLineIndex: Int): Boolean =
            online.also { if (it) sentFrames += "ice:$callId" }

        override fun sendEnd(callId: String, reason: String): Boolean {
            if (!online) return false
            sentFrames += "end:$callId:$reason"
            return true
        }
    }

    private class FakeRtcEngine : RtcEngine {
        val eventFlow = MutableSharedFlow<RtcEngineEvent>(extraBufferCapacity = 32)
        override val events: Flow<RtcEngineEvent> = eventFlow
        override val localVideoTrackFlow: StateFlow<VideoTrack?> = MutableStateFlow(null)
        override val remoteVideoTrackFlow: StateFlow<VideoTrack?> = MutableStateFlow(null)
        override val eglContext: EglBase.Context? = null

        var preparedType: CallType? = null
        var offerCount = 0
        var iceRestartCount = 0
        var answerCount = 0
        var mutedState = false
        var cameraState = true
        var isFront = true
        var disposedCount = 0
        val addedCandidates = mutableListOf<String>()

        override fun prepareSession(callType: CallType, iceServers: List<IceServerDto>) {
            preparedType = callType
        }

        override fun createOffer(iceRestart: Boolean, onSuccess: (String) -> Unit, onFailure: (String) -> Unit) {
            offerCount++
            if (iceRestart) iceRestartCount++
            onSuccess("sdp-offer-$offerCount")
        }

        override fun createAnswer(onSuccess: (String) -> Unit, onFailure: (String) -> Unit) {
            answerCount++
            onSuccess("sdp-answer-$answerCount")
        }

        override fun setRemoteOffer(sdp: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
            onSuccess()
        }

        override fun setRemoteAnswer(sdp: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
            onSuccess()
        }

        override fun addRemoteIceCandidate(candidate: String, sdpMid: String?, sdpMLineIndex: Int) {
            addedCandidates += candidate
        }

        override fun setMicMuted(muted: Boolean) {
            mutedState = muted
        }

        override fun setCameraEnabled(enabled: Boolean) {
            cameraState = enabled
        }

        override fun switchCamera(onDone: (Boolean) -> Unit) {
            isFront = !isFront
            onDone(isFront)
        }

        override fun disposeSession() {
            disposedCount++
        }
    }

    private class FakeBackendBridge : BlackCallBackendBridge {
        var authenticated = true
        val restEndedCalls = mutableListOf<Pair<String, String>>()

        override suspend fun isAuthenticated(): Boolean = authenticated
        override suspend fun connectWebSocketIfNeeded() {}
        override suspend fun fetchIceServers(): Result<IceServersResponse> = Result.success(
            IceServersResponse(
                iceServers = listOf(
                    IceServerDto(urls = listOf("stun:stun.l.google.com:19302")),
                    IceServerDto(urls = listOf("turn:turn.example.com:3478"), username = "u", credential = "c")
                ),
                hasTurn = true
            )
        )

        override suspend fun fetchCallHistory(): Result<List<BlackCallHistoryDto>> = Result.success(emptyList())
        override suspend fun searchPeers(query: String): Result<List<BlackPeerUserDto>> = Result.success(emptyList())
        override suspend fun endCallRest(callId: String, reason: String): Result<Unit> {
            restEndedCalls += callId to reason
            return Result.success(Unit)
        }
    }

    private class FakeAudioGateway : CallAudioGateway {
        var speaker = false
        var released = 0
        override fun configureForCall(callType: CallType, initialSpeaker: Boolean) {
            speaker = initialSpeaker
        }

        override fun setSpeakerEnabled(enabled: Boolean) {
            speaker = enabled
        }

        override fun release() {
            released++
        }
    }

    private class FakeServiceController : CallServiceController {
        var startedCount = 0
        var stoppedCount = 0
        override fun startOrUpdateCallService(peerDisplayName: String, callType: CallType, statusText: String) {
            startedCount++
        }

        override fun stopCallService() {
            stoppedCount++
        }
    }

    private class FakeHistoryStore : CallHistoryStore {
        val itemsFlow = MutableStateFlow<List<CallHistoryItem>>(emptyList())
        override fun observeHistory(): Flow<List<CallHistoryItem>> = itemsFlow
        override suspend fun upsert(item: CallHistoryItem) {
            itemsFlow.value = listOf(item) + itemsFlow.value.filterNot { it.callId == item.callId }
        }

        override suspend fun upsertAll(items: List<CallHistoryItem>) {
            itemsFlow.value = items
        }
    }

    @Test
    fun `outgoing video call completes full lifecycle, tracks duration, toggles controls, and records history`() = runTest {
        val scheduler = testScheduler
        val scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(scheduler))
        val signaling = FakeCallSignalingGateway()
        val rtc = FakeRtcEngine()
        val backend = FakeBackendBridge()
        val audio = FakeAudioGateway()
        val service = FakeServiceController()
        val history = FakeHistoryStore()

        val repo = BlackCallRepository.createForTest(
            signaling, rtc, backend, audio, service, history, scope,
            ringTimeoutMs = 45_000L, disconnectGraceMs = 12_000L
        )
        runCurrent()

        val res = repo.startOutgoingCall(null, "bob", "Bob", null, CallType.VIDEO)
        assertTrue(res.isSuccess)
        assertTrue(repo.callState.value is CallState.OutgoingRinging)

        signaling.signalFlow.emit(BlackCallSignal.InviteAck("call-1", "u-bob", "bob", "Bob", CallType.VIDEO))
        runCurrent()
        assertEquals("call-1", (repo.callState.value as CallState.OutgoingRinging).callId)

        signaling.signalFlow.emit(BlackCallSignal.Accept("call-1", "u-bob", "bob", "Bob"))
        runCurrent()
        assertTrue(repo.callState.value is CallState.Connecting)
        assertEquals(CallType.VIDEO, rtc.preparedType)
        assertTrue(repo.controlState.value.hasTurnServer)
        assertTrue(signaling.sentFrames.any { it.startsWith("offer:call-1:") })

        signaling.signalFlow.emit(BlackCallSignal.Answer("call-1", "u-bob", "sdp-answer"))
        runCurrent()
        assertTrue(repo.callState.value is CallState.Active)

        // Duration ticker increments while call is active
        advanceTimeBy(3_100L)
        runCurrent()
        assertEquals(3, (repo.callState.value as CallState.Active).durationSeconds)

        // Mute, speaker, camera, switch camera controls
        repo.toggleMute()
        repo.toggleSpeaker()
        repo.toggleCamera()
        repo.switchCamera()
        assertTrue(repo.controlState.value.isMuted)
        assertFalse(repo.controlState.value.isSpeakerEnabled)
        assertFalse(repo.controlState.value.isCameraEnabled)
        assertFalse(repo.controlState.value.isFrontCamera)

        repo.endCurrentCall("COMPLETED")
        runCurrent()
        val ended = repo.callState.value as CallState.Ended
        assertEquals(CallOutcomeStatus.COMPLETED, ended.outcome)
        assertEquals(3, ended.durationSeconds)
        assertEquals(1, rtc.disposedCount)
        assertEquals(1, service.stoppedCount)
        assertEquals(1, history.itemsFlow.value.size)

        scope.cancel()
    }

    @Test
    fun `incoming call handles permission denial cleanly and rejects second concurrent invite as busy`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        val signaling = FakeCallSignalingGateway()
        val rtc = FakeRtcEngine()
        val history = FakeHistoryStore()
        val repo = BlackCallRepository.createForTest(
            signaling, rtc, FakeBackendBridge(), FakeAudioGateway(), FakeServiceController(), history, scope
        )
        runCurrent()

        signaling.signalFlow.emit(
            BlackCallSignal.Invite("c-in-1", "u-alice", "alice", "Alice", null, CallType.VOICE)
        )
        runCurrent()
        assertTrue(repo.callState.value is CallState.IncomingRinging)
        assertTrue(signaling.sentFrames.contains("ringing:c-in-1"))

        // Second invite while ringing must emit busy without overwriting active incoming call
        signaling.signalFlow.emit(
            BlackCallSignal.Invite("c-in-2", "u-eve", "eve", "Eve", null, CallType.VOICE)
        )
        runCurrent()
        assertTrue(signaling.sentFrames.contains("busy:c-in-2"))
        assertEquals("c-in-1", (repo.callState.value as CallState.IncomingRinging).callId)

        // User denies mic permission -> reject sent with PERMISSION_DENIED
        repo.rejectIncomingCall("PERMISSION_DENIED")
        runCurrent()
        assertTrue(signaling.sentFrames.contains("reject:c-in-1:PERMISSION_DENIED"))
        val ended = repo.callState.value as CallState.Ended
        assertEquals(CallOutcomeStatus.PERMISSION_DENIED, ended.outcome)
        assertEquals(CallDirection.INCOMING, ended.direction)

        scope.cancel()
    }

    @Test
    fun `network drop triggers Reconnecting with ICE restart and REST fallback if grace expires`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        val signaling = FakeCallSignalingGateway()
        val rtc = FakeRtcEngine()
        val backend = FakeBackendBridge()
        val history = FakeHistoryStore()
        val repo = BlackCallRepository.createForTest(
            signaling, rtc, backend, FakeAudioGateway(), FakeServiceController(), history, scope,
            ringTimeoutMs = 45_000L, disconnectGraceMs = 5_000L
        )
        runCurrent()

        repo.startOutgoingCall("u2", "bob", "Bob", null, CallType.VOICE)
        runCurrent()
        signaling.signalFlow.emit(BlackCallSignal.InviteAck("c-net", "u2", "bob", "Bob", CallType.VOICE))
        signaling.signalFlow.emit(BlackCallSignal.Accept("c-net", "u2", "bob", "Bob"))
        signaling.signalFlow.emit(BlackCallSignal.Answer("c-net", "u2", "ans"))
        runCurrent()
        assertTrue(repo.callState.value is CallState.Active)

        // Simulate ICE disconnect -> Reconnecting + ICE restart offer
        rtc.eventFlow.emit(RtcEngineEvent.IceConnectionChanged("Reconnecting media...", isConnected = false, needsRestart = true))
        runCurrent()
        assertTrue(repo.callState.value is CallState.Reconnecting)
        assertEquals(1, rtc.iceRestartCount)

        // Simulate recovery -> Active
        rtc.eventFlow.emit(RtcEngineEvent.IceConnectionChanged("Connected", isConnected = true, needsRestart = false))
        runCurrent()
        assertTrue(repo.callState.value is CallState.Active)

        // Now simulate WS drop exceeding grace period -> REST end fallback
        signaling.online = false
        signaling.socketFlow.emit(BlackWsEvent.Disconnected("Socket closed"))
        runCurrent()
        assertTrue(repo.callState.value is CallState.Reconnecting)

        advanceTimeBy(5_100L)
        runCurrent()
        assertTrue(repo.callState.value is CallState.Ended)
        assertEquals(CallOutcomeStatus.DISCONNECTED, (repo.callState.value as CallState.Ended).outcome)
        assertEquals(listOf("c-net" to "DISCONNECTED"), backend.restEndedCalls)

        scope.cancel()
    }

    @Test
    fun `ring timeout ends unanswered call cleanly and telegram capability honestly reports missing libtgcalls`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        val signaling = FakeCallSignalingGateway()
        val repo = BlackCallRepository.createForTest(
            signaling, FakeRtcEngine(), FakeBackendBridge(), FakeAudioGateway(), FakeServiceController(), FakeHistoryStore(), scope,
            ringTimeoutMs = 2_000L
        )
        runCurrent()

        repo.startOutgoingCall("u2", "bob", "Bob", null, CallType.VOICE)
        runCurrent()
        signaling.signalFlow.emit(BlackCallSignal.InviteAck("c-timeout", "u2", "bob", "Bob", CallType.VOICE))
        runCurrent()

        advanceTimeBy(2_100L)
        runCurrent()
        val ended = repo.callState.value as CallState.Ended
        assertEquals(CallOutcomeStatus.TIMEOUT, ended.outcome)
        assertTrue(signaling.sentFrames.contains("reject:c-timeout:TIMEOUT"))

        // Verify Telegram repository honestly discloses missing libtgcalls
        val tgRepo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { FakeTdLibSessionDriver() },
            encryptionKeyProvider = FakeTdLibEncryptionKeyProvider(),
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope
        )
        val cap = tgRepo.callCapabilityStatus.value
        assertFalse(cap.isSupported)
        assertTrue(cap.hasSignalingDtos)
        assertFalse(cap.hasNativeVoipEngine)
        assertTrue(cap.technicalBlocker.contains("libtgcalls"))

        scope.cancel()
    }
}
