package com.example.call.repository

import com.example.call.model.BlackCallHistoryDto
import com.example.call.model.BlackCallSignal
import com.example.call.model.BlackPeerUserDto
import com.example.call.model.CallControlState
import com.example.call.model.CallDirection
import com.example.call.model.CallHistoryItem
import com.example.call.model.CallOutcomeStatus
import com.example.call.model.CallState
import com.example.call.model.CallType
import com.example.call.model.IceServerDto
import com.example.call.model.IceServersResponse
import com.example.call.service.CallAudioGateway
import com.example.call.service.CallServiceController
import com.example.call.signaling.CallSignalingGateway
import com.example.call.webrtc.RtcEngine
import com.example.call.webrtc.RtcEngineEvent
import com.example.core.data.local.CallHistoryDao
import com.example.core.data.local.CallHistoryEntity
import com.example.data.black.BlackRepository
import com.example.data.black.BlackWsEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.webrtc.EglBase
import org.webrtc.VideoTrack
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

interface BlackCallBackendBridge {
    suspend fun isAuthenticated(): Boolean
    suspend fun connectWebSocketIfNeeded()
    suspend fun fetchIceServers(): Result<IceServersResponse>
    suspend fun fetchCallHistory(): Result<List<BlackCallHistoryDto>>
    suspend fun searchPeers(query: String): Result<List<BlackPeerUserDto>>
    suspend fun endCallRest(callId: String, reason: String): Result<Unit>
}

@Singleton
class DefaultBlackCallBackendBridge @Inject constructor(
    private val blackRepository: BlackRepository
) : BlackCallBackendBridge {
    override suspend fun isAuthenticated(): Boolean = blackRepository.getCurrentSession() != null
    override suspend fun connectWebSocketIfNeeded() = blackRepository.connectWebSocketIfAuthenticated()
    override suspend fun fetchIceServers(): Result<IceServersResponse> = blackRepository.fetchIceServers()
    override suspend fun fetchCallHistory(): Result<List<BlackCallHistoryDto>> = blackRepository.fetchCallHistory()
    override suspend fun searchPeers(query: String): Result<List<BlackPeerUserDto>> = blackRepository.searchPeers(query)
    override suspend fun endCallRest(callId: String, reason: String): Result<Unit> = blackRepository.endCallRest(callId, reason)
}

interface CallHistoryStore {
    fun observeHistory(): Flow<List<CallHistoryItem>>
    suspend fun upsert(item: CallHistoryItem)
    suspend fun upsertAll(items: List<CallHistoryItem>)
}

@Singleton
class RoomCallHistoryStore @Inject constructor(
    private val dao: CallHistoryDao
) : CallHistoryStore {
    override fun observeHistory(): Flow<List<CallHistoryItem>> = dao.observeCallHistory().map { list ->
        list.map { e ->
            CallHistoryItem(
                callId = e.callId,
                peerUserId = e.peerUserId,
                peerUsername = e.peerUsername,
                peerDisplayName = e.peerDisplayName,
                callType = CallType.fromWire(e.callType),
                direction = CallDirection.fromWire(e.direction),
                outcome = runCatching { CallOutcomeStatus.valueOf(e.outcome) }.getOrDefault(CallOutcomeStatus.FAILED),
                durationSeconds = e.durationSeconds,
                startedAtEpochMs = e.startedAtEpochMs
            )
        }
    }

    override suspend fun upsert(item: CallHistoryItem) {
        dao.upsertCall(item.toEntity())
    }

    override suspend fun upsertAll(items: List<CallHistoryItem>) {
        dao.upsertAll(items.map { it.toEntity() })
    }

    private fun CallHistoryItem.toEntity() = CallHistoryEntity(
        callId = callId,
        peerUserId = peerUserId,
        peerUsername = peerUsername,
        peerDisplayName = peerDisplayName,
        callType = callType.wireValue,
        direction = direction.wireValue,
        outcome = outcome.name,
        durationSeconds = durationSeconds,
        startedAtEpochMs = startedAtEpochMs
    )
}

@Singleton
class BlackCallRepository private constructor(
    private val signaling: CallSignalingGateway,
    private val rtcEngine: RtcEngine,
    private val backend: BlackCallBackendBridge,
    private val audioGateway: CallAudioGateway,
    private val serviceController: CallServiceController,
    private val historyStore: CallHistoryStore,
    private val scope: CoroutineScope,
    private val ringTimeoutMs: Long = 46_000L,
    private val disconnectGraceMs: Long = 15_000L
) {
    @Inject
    constructor(
        signaling: CallSignalingGateway,
        rtcEngine: RtcEngine,
        backend: BlackCallBackendBridge,
        audioGateway: CallAudioGateway,
        serviceController: CallServiceController,
        historyStore: CallHistoryStore
    ) : this(
        signaling = signaling,
        rtcEngine = rtcEngine,
        backend = backend,
        audioGateway = audioGateway,
        serviceController = serviceController,
        historyStore = historyStore,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    )

    companion object {
        internal fun createForTest(
            signaling: CallSignalingGateway,
            rtcEngine: RtcEngine,
            backend: BlackCallBackendBridge,
            audioGateway: CallAudioGateway,
            serviceController: CallServiceController,
            historyStore: CallHistoryStore,
            scope: CoroutineScope,
            ringTimeoutMs: Long = 46_000L,
            disconnectGraceMs: Long = 15_000L
        ): BlackCallRepository = BlackCallRepository(
            signaling = signaling,
            rtcEngine = rtcEngine,
            backend = backend,
            audioGateway = audioGateway,
            serviceController = serviceController,
            historyStore = historyStore,
            scope = scope,
            ringTimeoutMs = ringTimeoutMs,
            disconnectGraceMs = disconnectGraceMs
        )

        private val DEFAULT_FALLBACK_ICE = listOf(
            IceServerDto(urls = listOf("stun:stun.l.google.com:19302", "stun:stun1.l.google.com:19302"))
        )
    }

    private val _callState = MutableStateFlow<CallState>(CallState.Idle)
    val callState: StateFlow<CallState> = _callState.asStateFlow()

    private val _controlState = MutableStateFlow(CallControlState())
    val controlState: StateFlow<CallControlState> = _controlState.asStateFlow()

    val callHistory: Flow<List<CallHistoryItem>> = historyStore.observeHistory()
    val localVideoTrack: StateFlow<VideoTrack?> = rtcEngine.localVideoTrackFlow
    val remoteVideoTrack: StateFlow<VideoTrack?> = rtcEngine.remoteVideoTrackFlow
    val eglContext: EglBase.Context? get() = rtcEngine.eglContext

    private var activeCallStartedAtMs: Long = 0L
    private var activeConnectedAtMs: Long = 0L
    private var durationJob: Job? = null
    private var ringWatchdogJob: Job? = null
    private var reconnectGraceJob: Job? = null
    private var pendingInviteMeta: PendingInviteMeta? = null

    private data class PendingInviteMeta(
        val tempId: String,
        val calleeId: String?,
        val calleeUsername: String,
        val peerDisplayName: String,
        val callType: CallType
    )

    init {
        startObservers()
    }

    private fun startObservers() {
        scope.launch {
            signaling.signals.collect { signal ->
                handleIncomingSignal(signal)
            }
        }
        scope.launch {
            signaling.socketEvents.collect { event ->
                handleSocketEvent(event)
            }
        }
        scope.launch {
            rtcEngine.events.collect { event ->
                handleRtcEvent(event)
            }
        }
        scope.launch {
            rtcEngine.remoteVideoTrackFlow.collect { remoteTrack ->
                _controlState.value = _controlState.value.copy(hasRemoteVideo = remoteTrack != null)
            }
        }
        scope.launch {
            rtcEngine.localVideoTrackFlow.collect { localTrack ->
                _controlState.value = _controlState.value.copy(hasLocalVideo = localTrack != null)
            }
        }
    }

    suspend fun startOutgoingCall(
        calleeId: String?,
        calleeUsername: String?,
        peerDisplayName: String,
        conversationId: String?,
        callType: CallType
    ): Result<Unit> {
        val current = _callState.value
        if (current !is CallState.Idle && current !is CallState.Ended) {
            return Result.failure(IllegalStateException("Another call is already active."))
        }
        if (!backend.isAuthenticated()) {
            return Result.failure(IllegalStateException("Sign in to your BLACK Mode account before placing calls."))
        }
        val cleanHandle = calleeUsername?.trim()?.removePrefix("@").orEmpty()
        if (calleeId.isNullOrBlank() && cleanHandle.isBlank() && conversationId.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Enter a BLACK @username or select a peer."))
        }

        backend.connectWebSocketIfNeeded()
        val sent = signaling.sendInvite(
            calleeId = calleeId,
            calleeUsername = cleanHandle.ifBlank { null },
            conversationId = conversationId,
            callType = callType
        )
        if (!sent) {
            return Result.failure(IllegalStateException("BLACK WebSocket signaling is offline. Reconnect on BLACK Settings / Account."))
        }

        val resolvedDisplay = peerDisplayName.ifBlank {
            if (cleanHandle.isNotBlank()) "@$cleanHandle" else "BLACK Peer"
        }
        val tempId = "pending_${UUID.randomUUID()}"
        activeCallStartedAtMs = System.currentTimeMillis()
        pendingInviteMeta = PendingInviteMeta(
            tempId = tempId,
            calleeId = calleeId,
            calleeUsername = cleanHandle,
            peerDisplayName = resolvedDisplay,
            callType = callType
        )
        _controlState.value = CallControlState(
            isMuted = false,
            isSpeakerEnabled = callType == CallType.VIDEO,
            isCameraEnabled = callType == CallType.VIDEO,
            isFrontCamera = true,
            iceStatusLabel = "Inviting peer..."
        )
        _callState.value = CallState.OutgoingRinging(
            callId = tempId,
            peerUserId = calleeId ?: cleanHandle.ifBlank { conversationId.orEmpty() },
            peerUsername = cleanHandle,
            peerDisplayName = resolvedDisplay,
            callType = callType,
            startedAtMs = activeCallStartedAtMs
        )
        startRingWatchdog(tempId)
        return Result.success(Unit)
    }

    suspend fun acceptIncomingCall(): Result<Unit> {
        val incoming = _callState.value as? CallState.IncomingRinging
            ?: return Result.failure(IllegalStateException("No incoming call to accept."))

        ringWatchdogJob?.cancel()
        val iceResult = backend.fetchIceServers().getOrNull()
        val servers = iceResult?.iceServers?.takeIf { it.isNotEmpty() } ?: DEFAULT_FALLBACK_ICE

        _controlState.value = CallControlState(
            isMuted = false,
            isSpeakerEnabled = incoming.callType == CallType.VIDEO,
            isCameraEnabled = incoming.callType == CallType.VIDEO,
            isFrontCamera = true,
            hasTurnServer = iceResult?.hasTurn == true,
            iceStatusLabel = if (iceResult?.hasTurn == true) "Connecting (STUN + TURN)" else "Connecting (STUN)"
        )

        audioGateway.configureForCall(incoming.callType, initialSpeaker = incoming.callType == CallType.VIDEO)
        rtcEngine.prepareSession(incoming.callType, servers)
        serviceController.startOrUpdateCallService(
            peerDisplayName = incoming.peerDisplayName,
            callType = incoming.callType,
            statusText = "Connecting encrypted WebRTC..."
        )

        _callState.value = CallState.Connecting(
            callId = incoming.callId,
            peerUserId = incoming.peerUserId,
            peerUsername = incoming.peerUsername,
            peerDisplayName = incoming.peerDisplayName,
            callType = incoming.callType,
            direction = CallDirection.INCOMING
        )
        signaling.sendAccept(incoming.callId)
        return Result.success(Unit)
    }

    suspend fun rejectIncomingCall(reason: String = "REJECTED") {
        val incoming = _callState.value as? CallState.IncomingRinging ?: return
        ringWatchdogJob?.cancel()
        signaling.sendReject(incoming.callId, reason)
        val outcome = CallOutcomeStatus.fromServerReason(reason, 0)
        finishCallInternal(
            callId = incoming.callId,
            peerUserId = incoming.peerUserId,
            peerUsername = incoming.peerUsername,
            peerDisplayName = incoming.peerDisplayName,
            callType = incoming.callType,
            direction = CallDirection.INCOMING,
            outcome = outcome,
            durationSeconds = 0,
            detailMessage = if (outcome == CallOutcomeStatus.PERMISSION_DENIED) {
                "Call declined: Microphone permission is required."
            } else {
                "Call declined."
            }
        )
    }

    suspend fun endCurrentCall(reason: String = "COMPLETED") {
        val current = _callState.value
        when (current) {
            is CallState.OutgoingRinging -> {
                if (!current.callId.startsWith("pending_")) {
                    signaling.sendReject(current.callId, "CANCELLED")
                }
                finishCallInternal(
                    callId = current.callId,
                    peerUserId = current.peerUserId,
                    peerUsername = current.peerUsername,
                    peerDisplayName = current.peerDisplayName,
                    callType = current.callType,
                    direction = CallDirection.OUTGOING,
                    outcome = CallOutcomeStatus.CANCELLED,
                    durationSeconds = 0,
                    detailMessage = "Call cancelled."
                )
            }
            is CallState.IncomingRinging -> rejectIncomingCall(reason)
            is CallState.Connecting -> {
                val sent = signaling.sendEnd(current.callId, reason)
                if (!sent) backend.endCallRest(current.callId, reason)
                finishCallInternal(
                    callId = current.callId,
                    peerUserId = current.peerUserId,
                    peerUsername = current.peerUsername,
                    peerDisplayName = current.peerDisplayName,
                    callType = current.callType,
                    direction = current.direction,
                    outcome = CallOutcomeStatus.CANCELLED,
                    durationSeconds = 0,
                    detailMessage = "Call ended while connecting."
                )
            }
            is CallState.Active -> {
                val sent = signaling.sendEnd(current.callId, reason)
                if (!sent) backend.endCallRest(current.callId, reason)
                finishCallInternal(
                    callId = current.callId,
                    peerUserId = current.peerUserId,
                    peerUsername = current.peerUsername,
                    peerDisplayName = current.peerDisplayName,
                    callType = current.callType,
                    direction = current.direction,
                    outcome = CallOutcomeStatus.COMPLETED,
                    durationSeconds = current.durationSeconds,
                    detailMessage = "Call ended."
                )
            }
            is CallState.Reconnecting -> {
                val sent = signaling.sendEnd(current.callId, reason)
                if (!sent) backend.endCallRest(current.callId, reason)
                finishCallInternal(
                    callId = current.callId,
                    peerUserId = current.peerUserId,
                    peerUsername = current.peerUsername,
                    peerDisplayName = current.peerDisplayName,
                    callType = current.callType,
                    direction = current.direction,
                    outcome = if (current.durationSeconds > 0) CallOutcomeStatus.COMPLETED else CallOutcomeStatus.DISCONNECTED,
                    durationSeconds = current.durationSeconds,
                    detailMessage = "Call ended."
                )
            }
            CallState.Idle, is CallState.Ended -> Unit
        }
    }

    fun toggleMute() {
        val next = !_controlState.value.isMuted
        rtcEngine.setMicMuted(next)
        _controlState.value = _controlState.value.copy(isMuted = next)
    }

    fun toggleSpeaker() {
        val next = !_controlState.value.isSpeakerEnabled
        audioGateway.setSpeakerEnabled(next)
        _controlState.value = _controlState.value.copy(isSpeakerEnabled = next)
    }

    fun toggleCamera() {
        val next = !_controlState.value.isCameraEnabled
        rtcEngine.setCameraEnabled(next)
        _controlState.value = _controlState.value.copy(isCameraEnabled = next)
    }

    fun switchCamera() {
        rtcEngine.switchCamera { isFront ->
            _controlState.value = _controlState.value.copy(isFrontCamera = isFront)
        }
    }

    fun dismissEndedState() {
        if (_callState.value is CallState.Ended) {
            _callState.value = CallState.Idle
        }
    }

    suspend fun refreshCallHistory(): Result<Unit> = runCatching {
        val remote = backend.fetchCallHistory().getOrThrow()
        val mapped = remote.map { dto ->
            CallHistoryItem(
                callId = dto.callId,
                peerUserId = dto.peerUserId,
                peerUsername = dto.peerUsername,
                peerDisplayName = dto.peerDisplayName,
                callType = CallType.fromWire(dto.callType),
                direction = CallDirection.fromWire(dto.direction),
                outcome = CallOutcomeStatus.fromServerReason(dto.endReason ?: dto.state, dto.durationSeconds),
                durationSeconds = dto.durationSeconds,
                startedAtEpochMs = parseIsoEpoch(dto.startedAtIso)
            )
        }
        historyStore.upsertAll(mapped)
    }

    suspend fun searchCallablePeers(query: String): Result<List<BlackPeerUserDto>> =
        backend.searchPeers(query)

    private suspend fun handleIncomingSignal(signal: BlackCallSignal) {
        when (signal) {
            is BlackCallSignal.Invite -> {
                val cur = _callState.value
                if (cur !is CallState.Idle && cur !is CallState.Ended) {
                    signaling.sendBusy(signal.callId)
                    return
                }
                activeCallStartedAtMs = System.currentTimeMillis()
                signaling.sendRinging(signal.callId)
                _callState.value = CallState.IncomingRinging(
                    callId = signal.callId,
                    peerUserId = signal.callerId,
                    peerUsername = signal.callerUsername,
                    peerDisplayName = signal.callerDisplayName,
                    callType = signal.callType,
                    receivedAtMs = activeCallStartedAtMs
                )
                startRingWatchdog(signal.callId)
            }

            is BlackCallSignal.InviteAck -> {
                val cur = _callState.value
                if (cur is CallState.OutgoingRinging && (cur.callId.startsWith("pending_") || cur.callId == signal.callId)) {
                    pendingInviteMeta = null
                    _callState.value = cur.copy(
                        callId = signal.callId,
                        peerUserId = signal.calleeId,
                        peerUsername = signal.calleeUsername,
                        peerDisplayName = signal.calleeDisplayName,
                        callType = signal.callType
                    )
                    startRingWatchdog(signal.callId)
                }
            }

            is BlackCallSignal.Ringing -> {
                val cur = _callState.value
                if (cur is CallState.OutgoingRinging && cur.callId == signal.callId) {
                    _controlState.value = _controlState.value.copy(iceStatusLabel = "Ringing peer...")
                }
            }

            is BlackCallSignal.Accept -> {
                val cur = _callState.value
                if (cur !is CallState.OutgoingRinging || cur.callId != signal.callId) return
                ringWatchdogJob?.cancel()

                val iceResult = backend.fetchIceServers().getOrNull()
                val servers = iceResult?.iceServers?.takeIf { it.isNotEmpty() } ?: DEFAULT_FALLBACK_ICE
                _controlState.value = _controlState.value.copy(
                    hasTurnServer = iceResult?.hasTurn == true,
                    iceStatusLabel = if (iceResult?.hasTurn == true) "Negotiating (STUN + TURN)" else "Negotiating (STUN)"
                )

                audioGateway.configureForCall(cur.callType, initialSpeaker = cur.callType == CallType.VIDEO)
                rtcEngine.prepareSession(cur.callType, servers)
                serviceController.startOrUpdateCallService(
                    peerDisplayName = cur.peerDisplayName,
                    callType = cur.callType,
                    statusText = "Negotiating WebRTC offer..."
                )

                _callState.value = CallState.Connecting(
                    callId = cur.callId,
                    peerUserId = cur.peerUserId,
                    peerUsername = cur.peerUsername,
                    peerDisplayName = cur.peerDisplayName,
                    callType = cur.callType,
                    direction = CallDirection.OUTGOING
                )

                rtcEngine.createOffer(
                    iceRestart = false,
                    onSuccess = { sdp -> signaling.sendOffer(cur.callId, sdp) },
                    onFailure = { err ->
                        scope.launch {
                            endCurrentCall("SDP_OFFER_FAILED")
                            _callState.value = CallState.Ended(
                                callId = cur.callId,
                                peerDisplayName = cur.peerDisplayName,
                                callType = cur.callType,
                                direction = CallDirection.OUTGOING,
                                outcome = CallOutcomeStatus.FAILED,
                                detailMessage = err
                            )
                        }
                    }
                )
            }

            is BlackCallSignal.Offer -> {
                val cur = _callState.value
                if (cur.activeCallId != signal.callId) return
                if (cur !is CallState.Connecting && cur !is CallState.Active && cur !is CallState.Reconnecting) return

                rtcEngine.setRemoteOffer(
                    sdp = signal.sdp,
                    onSuccess = {
                        rtcEngine.createAnswer(
                            onSuccess = { answerSdp ->
                                signaling.sendAnswer(signal.callId, answerSdp)
                                promoteToActiveIfNeeded(signal.callId)
                            },
                            onFailure = { err ->
                                scope.launch {
                                    endCurrentCall("SDP_ANSWER_FAILED")
                                    _controlState.value = _controlState.value.copy(iceStatusLabel = err)
                                }
                            }
                        )
                    },
                    onFailure = { err ->
                        scope.launch {
                            endCurrentCall("REMOTE_OFFER_FAILED")
                            _controlState.value = _controlState.value.copy(iceStatusLabel = err)
                        }
                    }
                )
            }

            is BlackCallSignal.Answer -> {
                val cur = _callState.value
                if (cur.activeCallId != signal.callId) return
                if (cur !is CallState.Connecting && cur !is CallState.Reconnecting) return

                rtcEngine.setRemoteAnswer(
                    sdp = signal.sdp,
                    onSuccess = { promoteToActiveIfNeeded(signal.callId) },
                    onFailure = { err ->
                        scope.launch {
                            endCurrentCall("REMOTE_ANSWER_FAILED")
                            _controlState.value = _controlState.value.copy(iceStatusLabel = err)
                        }
                    }
                )
            }

            is BlackCallSignal.IceCandidate -> {
                val cur = _callState.value
                if (cur.activeCallId != signal.callId) return
                rtcEngine.addRemoteIceCandidate(signal.candidate, signal.sdpMid, signal.sdpMLineIndex)
            }

            is BlackCallSignal.Reject -> handleRemoteTermination(signal.callId, signal.reason, 0)
            is BlackCallSignal.Busy -> handleRemoteTermination(signal.callId, "BUSY", 0)
            is BlackCallSignal.Timeout -> handleRemoteTermination(signal.callId, "TIMEOUT", 0)
            is BlackCallSignal.End -> handleRemoteTermination(signal.callId, signal.reason, signal.durationSeconds)

            is BlackCallSignal.Error -> {
                val cur = _callState.value
                val matchesActive = signal.callId == null || signal.callId == cur.activeCallId || cur.activeCallId?.startsWith("pending_") == true
                if (matchesActive && cur !is CallState.Idle && cur !is CallState.Ended) {
                    val outcome = if (signal.code == "CALL_BLOCKED") CallOutcomeStatus.REJECTED else CallOutcomeStatus.FAILED
                    terminateFromCurrentState(cur, outcome, signal.message)
                }
            }
        }
    }

    private suspend fun handleRemoteTermination(callId: String, reason: String, serverDurationSec: Int) {
        val cur = _callState.value
        val matched = cur.activeCallId == callId || (cur is CallState.OutgoingRinging && cur.callId.startsWith("pending_"))
        if (!matched) return

        val currentDuration = when (cur) {
            is CallState.Active -> maxOf(cur.durationSeconds, serverDurationSec)
            is CallState.Reconnecting -> maxOf(cur.durationSeconds, serverDurationSec)
            else -> serverDurationSec
        }
        val outcome = CallOutcomeStatus.fromServerReason(reason, currentDuration)
        terminateFromCurrentState(cur, outcome, "Call ${outcome.label.lowercase()}.")
    }

    private suspend fun terminateFromCurrentState(
        cur: CallState,
        outcome: CallOutcomeStatus,
        detail: String
    ) {
        when (cur) {
            is CallState.OutgoingRinging -> finishCallInternal(
                cur.callId, cur.peerUserId, cur.peerUsername, cur.peerDisplayName,
                cur.callType, CallDirection.OUTGOING, outcome, 0, detail
            )
            is CallState.IncomingRinging -> finishCallInternal(
                cur.callId, cur.peerUserId, cur.peerUsername, cur.peerDisplayName,
                cur.callType, CallDirection.INCOMING,
                if (outcome == CallOutcomeStatus.TIMEOUT) CallOutcomeStatus.MISSED else outcome, 0, detail
            )
            is CallState.Connecting -> finishCallInternal(
                cur.callId, cur.peerUserId, cur.peerUsername, cur.peerDisplayName,
                cur.callType, cur.direction, outcome, 0, detail
            )
            is CallState.Active -> finishCallInternal(
                cur.callId, cur.peerUserId, cur.peerUsername, cur.peerDisplayName,
                cur.callType, cur.direction, outcome, cur.durationSeconds, detail
            )
            is CallState.Reconnecting -> finishCallInternal(
                cur.callId, cur.peerUserId, cur.peerUsername, cur.peerDisplayName,
                cur.callType, cur.direction, outcome, cur.durationSeconds, detail
            )
            CallState.Idle, is CallState.Ended -> Unit
        }
    }

    private suspend fun handleSocketEvent(event: BlackWsEvent) {
        val cur = _callState.value
        when (event) {
            is BlackWsEvent.Connected -> {
                reconnectGraceJob?.cancel()
                if (cur is CallState.Reconnecting) {
                    _callState.value = CallState.Active(
                        callId = cur.callId,
                        peerUserId = cur.peerUserId,
                        peerUsername = cur.peerUsername,
                        peerDisplayName = cur.peerDisplayName,
                        callType = cur.callType,
                        direction = cur.direction,
                        connectedAtEpochMs = activeConnectedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
                        durationSeconds = cur.durationSeconds
                    )
                    _controlState.value = _controlState.value.copy(iceStatusLabel = "Signaling Restored")
                    if (cur.direction == CallDirection.OUTGOING) {
                        rtcEngine.createOffer(
                            iceRestart = true,
                            onSuccess = { sdp -> signaling.sendOffer(cur.callId, sdp) },
                            onFailure = {}
                        )
                    }
                }
            }

            is BlackWsEvent.Disconnected, is BlackWsEvent.Error -> {
                val reason = if (event is BlackWsEvent.Disconnected) event.reason else (event as BlackWsEvent.Error).message
                when (cur) {
                    is CallState.OutgoingRinging, is CallState.IncomingRinging -> {
                        terminateFromCurrentState(cur, CallOutcomeStatus.DISCONNECTED, "Signaling disconnected: $reason")
                    }
                    is CallState.Connecting -> {
                        enterReconnecting(
                            callId = cur.callId,
                            peerUserId = cur.peerUserId,
                            peerUsername = cur.peerUsername,
                            peerDisplayName = cur.peerDisplayName,
                            callType = cur.callType,
                            direction = cur.direction,
                            durationSeconds = 0,
                            reason = "Reconnecting signaling..."
                        )
                    }
                    is CallState.Active -> {
                        enterReconnecting(
                            callId = cur.callId,
                            peerUserId = cur.peerUserId,
                            peerUsername = cur.peerUsername,
                            peerDisplayName = cur.peerDisplayName,
                            callType = cur.callType,
                            direction = cur.direction,
                            durationSeconds = cur.durationSeconds,
                            reason = "Network interruption · Reconnecting..."
                        )
                    }
                    else -> Unit
                }
            }

            else -> Unit
        }
    }

    private fun handleRtcEvent(event: RtcEngineEvent) {
        val cur = _callState.value
        val activeCallId = cur.activeCallId ?: return
        when (event) {
            is RtcEngineEvent.LocalIceCandidate -> {
                if (cur is CallState.Connecting || cur is CallState.Active || cur is CallState.Reconnecting) {
                    signaling.sendIceCandidate(activeCallId, event.sdp, event.sdpMid, event.sdpMLineIndex)
                }
            }

            is RtcEngineEvent.IceConnectionChanged -> {
                _controlState.value = _controlState.value.copy(iceStatusLabel = event.stateLabel)
                if (event.isConnected && cur is CallState.Reconnecting) {
                    reconnectGraceJob?.cancel()
                    _callState.value = CallState.Active(
                        callId = cur.callId,
                        peerUserId = cur.peerUserId,
                        peerUsername = cur.peerUsername,
                        peerDisplayName = cur.peerDisplayName,
                        callType = cur.callType,
                        direction = cur.direction,
                        connectedAtEpochMs = activeConnectedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
                        durationSeconds = cur.durationSeconds
                    )
                } else if (event.needsRestart && cur is CallState.Active) {
                    enterReconnecting(
                        callId = cur.callId,
                        peerUserId = cur.peerUserId,
                        peerUsername = cur.peerUsername,
                        peerDisplayName = cur.peerDisplayName,
                        callType = cur.callType,
                        direction = cur.direction,
                        durationSeconds = cur.durationSeconds,
                        reason = event.stateLabel
                    )
                    if (cur.direction == CallDirection.OUTGOING) {
                        rtcEngine.createOffer(
                            iceRestart = true,
                            onSuccess = { sdp -> signaling.sendOffer(cur.callId, sdp) },
                            onFailure = {}
                        )
                    }
                }
            }

            is RtcEngineEvent.Error -> {
                _controlState.value = _controlState.value.copy(iceStatusLabel = event.message)
            }
        }
    }

    private fun promoteToActiveIfNeeded(callId: String) {
        val cur = _callState.value
        val (peerUserId, peerUsername, peerDisplayName, callType, direction, dur) = when (cur) {
            is CallState.Connecting -> Tuple6(cur.peerUserId, cur.peerUsername, cur.peerDisplayName, cur.callType, cur.direction, 0)
            is CallState.Reconnecting -> Tuple6(cur.peerUserId, cur.peerUsername, cur.peerDisplayName, cur.callType, cur.direction, cur.durationSeconds)
            else -> return
        }
        if (cur.activeCallId != callId) return
        if (activeConnectedAtMs == 0L) {
            activeConnectedAtMs = System.currentTimeMillis()
        }
        _callState.value = CallState.Active(
            callId = callId,
            peerUserId = peerUserId,
            peerUsername = peerUsername,
            peerDisplayName = peerDisplayName,
            callType = callType,
            direction = direction,
            connectedAtEpochMs = activeConnectedAtMs,
            durationSeconds = dur
        )
        serviceController.startOrUpdateCallService(peerDisplayName, callType, "Encrypted WebRTC Call Active")
        startDurationTicker(callId)
    }

    private fun enterReconnecting(
        callId: String,
        peerUserId: String,
        peerUsername: String,
        peerDisplayName: String,
        callType: CallType,
        direction: CallDirection,
        durationSeconds: Int,
        reason: String
    ) {
        _callState.value = CallState.Reconnecting(
            callId = callId,
            peerUserId = peerUserId,
            peerUsername = peerUsername,
            peerDisplayName = peerDisplayName,
            callType = callType,
            direction = direction,
            reason = reason,
            durationSeconds = durationSeconds
        )
        _controlState.value = _controlState.value.copy(iceStatusLabel = reason)
        reconnectGraceJob?.cancel()
        reconnectGraceJob = scope.launch {
            delay(disconnectGraceMs)
            val latest = _callState.value
            if (latest is CallState.Reconnecting && latest.callId == callId) {
                backend.endCallRest(callId, "DISCONNECTED")
                terminateFromCurrentState(latest, CallOutcomeStatus.DISCONNECTED, "Connection lost.")
            }
        }
    }

    private fun startDurationTicker(callId: String) {
        durationJob?.cancel()
        durationJob = scope.launch {
            while (isActive) {
                delay(1_000L)
                when (val cur = _callState.value) {
                    is CallState.Active -> if (cur.callId == callId) {
                        _callState.value = cur.copy(durationSeconds = cur.durationSeconds + 1)
                    } else break
                    is CallState.Reconnecting -> if (cur.callId == callId) {
                        _callState.value = cur.copy(durationSeconds = cur.durationSeconds + 1)
                    } else break
                    else -> break
                }
            }
        }
    }

    private fun startRingWatchdog(callId: String) {
        ringWatchdogJob?.cancel()
        ringWatchdogJob = scope.launch {
            delay(ringTimeoutMs)
            val cur = _callState.value
            if ((cur is CallState.OutgoingRinging || cur is CallState.IncomingRinging) && cur.activeCallId == callId) {
                if (cur is CallState.OutgoingRinging && !cur.callId.startsWith("pending_")) {
                    signaling.sendReject(cur.callId, "TIMEOUT")
                }
                terminateFromCurrentState(cur, CallOutcomeStatus.TIMEOUT, "No answer.")
            }
        }
    }

    private suspend fun finishCallInternal(
        callId: String,
        peerUserId: String,
        peerUsername: String,
        peerDisplayName: String,
        callType: CallType,
        direction: CallDirection,
        outcome: CallOutcomeStatus,
        durationSeconds: Int,
        detailMessage: String
    ) {
        ringWatchdogJob?.cancel()
        durationJob?.cancel()
        reconnectGraceJob?.cancel()
        pendingInviteMeta = null

        rtcEngine.disposeSession()
        audioGateway.release()
        serviceController.stopCallService()

        val startedMs = activeCallStartedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
        activeCallStartedAtMs = 0L
        activeConnectedAtMs = 0L

        if (!callId.startsWith("pending_")) {
            historyStore.upsert(
                CallHistoryItem(
                    callId = callId,
                    peerUserId = peerUserId,
                    peerUsername = peerUsername,
                    peerDisplayName = peerDisplayName,
                    callType = callType,
                    direction = direction,
                    outcome = outcome,
                    durationSeconds = durationSeconds,
                    startedAtEpochMs = startedMs
                )
            )
        }

        _controlState.value = CallControlState()
        _callState.value = CallState.Ended(
            callId = callId,
            peerDisplayName = peerDisplayName,
            callType = callType,
            direction = direction,
            outcome = outcome,
            durationSeconds = durationSeconds,
            detailMessage = detailMessage
        )
    }

    private fun parseIsoEpoch(iso: String): Long {
        return runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            fmt.parse(iso.take(19))?.time ?: System.currentTimeMillis()
        }.getOrDefault(System.currentTimeMillis())
    }

    private data class Tuple6<A, B, C, D, E, F>(
        val a: A,
        val b: B,
        val c: C,
        val d: D,
        val e: E,
        val f: F
    )
}
