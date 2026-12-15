package com.example

import com.example.tdlib.TdLibSessionDriver
import com.example.tdlib.TelegramCallPhase
import com.example.tdlib.TelegramRepository
import com.example.voip.CallAudioOutputRoute
import com.example.voip.TelegramVoipEngine
import com.example.voip.VoipConnectionState
import com.example.voip.VoipProtocolConfig
import com.example.voip.VoipRtcServer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.Call
import dev.g000sha256.tdl.dto.CallDiscardReasonHungUp
import dev.g000sha256.tdl.dto.CallProtocol
import dev.g000sha256.tdl.dto.CallServer
import dev.g000sha256.tdl.dto.CallServerTypeTelegramReflector
import dev.g000sha256.tdl.dto.CallServerTypeWebrtc
import dev.g000sha256.tdl.dto.CallStateDiscarded
import dev.g000sha256.tdl.dto.CallStateExchangingKeys
import dev.g000sha256.tdl.dto.CallStatePending
import dev.g000sha256.tdl.dto.CallStateReady
import dev.g000sha256.tdl.dto.ConnectionStateReady
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.webrtc.VideoSink

private class FakeTelegramVoipEngine : TelegramVoipEngine {
    override val isEngineAvailable: Boolean = true
    override val engineSummary: String = "Fake NTgCalls Test Engine"
    private val _currentAudioRoute = MutableStateFlow(CallAudioOutputRoute.EARPIECE)
    override val currentAudioRoute: StateFlow<CallAudioOutputRoute> = _currentAudioRoute.asStateFlow()
    var transportSummaryOverride: String? = "NTgCalls 3.0.5 · RTC"

    private var onSignaling: ((Long, ByteArray) -> Unit)? = null
    private var onConn: ((Long, VoipConnectionState) -> Unit)? = null

    val startedCalls = mutableListOf<StartedCallArgs>()
    val receivedSignaling = mutableListOf<Pair<Long, ByteArray>>()
    val stoppedCallIds = mutableListOf<Long>()
    val micMutes = mutableListOf<Pair<Long, Boolean>>()
    val speakerChanges = mutableListOf<Boolean>()
    val videoChanges = mutableListOf<Triple<Long, Boolean, Boolean>>()

    data class StartedCallArgs(
        val callId: Long,
        val isOutgoing: Boolean,
        val isVideo: Boolean,
        val encryptionKey: ByteArray,
        val servers: List<VoipRtcServer>,
        val libraryVersions: List<String>,
        val allowP2p: Boolean,
        val customParameters: String,
        val useFrontCamera: Boolean
    )

    override fun getProtocol(): VoipProtocolConfig = VoipProtocolConfig(
        minLayer = 65,
        maxLayer = 92,
        udpP2p = true,
        udpReflector = true,
        libraryVersions = listOf("4.1.2", "5.0.0")
    )

    override fun setListeners(
        onSignalingData: (Long, ByteArray) -> Unit,
        onConnectionChanged: (Long, VoipConnectionState) -> Unit
    ) {
        onSignaling = onSignalingData
        onConn = onConnectionChanged
    }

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
    ): Result<Unit> {
        startedCalls += StartedCallArgs(
            callId,
            isOutgoing,
            isVideo,
            encryptionKey,
            servers,
            libraryVersions,
            allowP2p,
            customParameters,
            useFrontCamera
        )
        return Result.success(Unit)
    }

    override fun sendSignalingData(callId: Long, data: ByteArray) {
        receivedSignaling += callId to data
    }

    override fun setMicMuted(callId: Long, muted: Boolean) {
        micMutes += callId to muted
    }

    override fun setVideoEnabled(callId: Long, enabled: Boolean, useFrontCamera: Boolean) {
        videoChanges += Triple(callId, enabled, useFrontCamera)
    }

    override fun setSpeakerphoneEnabled(enabled: Boolean) {
        speakerChanges += enabled
    }

    override fun stopCall(callId: Long) {
        stoppedCallIds += callId
    }

    override fun queryCallTransportSummary(callId: Long): String? = transportSummaryOverride

    fun emitAudioRoute(route: CallAudioOutputRoute) {
        _currentAudioRoute.value = route
    }

    fun emitSignaling(callId: Long, data: ByteArray) {
        onSignaling?.invoke(callId, data)
    }

    fun emitConnectionState(callId: Long, state: VoipConnectionState) {
        onConn?.invoke(callId, state)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class TelegramCallVoipTest {

    private suspend fun readyRepo(
        driver: FakeTdLibSessionDriver,
        voipEngine: FakeTelegramVoipEngine,
        scope: CoroutineScope
    ): TelegramRepository {
        val peer = TdLibTestFactories.makeUser(id = 404L, firstName = "Amina", lastName = "Rahman", phone = "8801711223344")
        driver.usersById[peer.id] = peer
        driver.nextCreatedCallId = 901

        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = FakeTdLibEncryptionKeyProvider(),
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            voipEngine = voipEngine
        )
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateReady())
        driver.emitConnectionState(ConnectionStateReady())
        return repo
    }

    @Test
    fun `outgoing video call exchanges signaling, starts native NTgCalls on CallStateReady, and submits rating on hangup`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val voip = FakeTelegramVoipEngine()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = readyRepo(driver, voip, scope)

        val startRes = repo.startTelegramCall(userId = 404L, isVideo = true)
        assertTrue(startRes.isSuccess)
        assertEquals(1, driver.createdCalls.size)
        assertEquals(404L, driver.createdCalls.first().first)
        assertTrue(driver.createdCalls.first().third)

        val dialing = repo.activeCall.value
        assertNotNull(dialing)
        assertEquals(901, dialing?.callId)
        assertEquals("Amina Rahman", dialing?.peerName)
        assertEquals(TelegramCallPhase.DIALING, dialing?.phase)
        assertTrue(dialing?.isCameraEnabled == true)

        // Pre-ready signaling packet arrives from TDLib before CallStateReady -> buffered cleanly
        val bufferedPkt = byteArrayOf(0x01, 0x02, 0x03)
        driver.emitCallSignalingData(901, bufferedPkt)
        assertTrue(voip.receivedSignaling.isEmpty())

        driver.emitCall(
            Call(
                id = 901,
                uniqueId = 99001L,
                userId = 404L,
                isOutgoing = true,
                isVideo = true,
                state = CallStateExchangingKeys()
            )
        )
        assertEquals(TelegramCallPhase.EXCHANGING_KEYS, repo.activeCall.value?.phase)

        val key = ByteArray(256) { 0x2A }
        val protocol = CallProtocol(true, true, 65, 92, arrayOf("4.1.2", "5.0.0"))
        val servers = arrayOf(
            CallServer(1L, "149.154.167.50", "", 599, CallServerTypeTelegramReflector(byteArrayOf(7, 8), false)),
            CallServer(2L, "1.2.3.4", "", 3478, CallServerTypeWebrtc("u", "p", true, true))
        )
        driver.emitCall(
            Call(
                id = 901,
                uniqueId = 99001L,
                userId = 404L,
                isOutgoing = true,
                isVideo = true,
                state = CallStateReady(
                    protocol = protocol,
                    servers = servers,
                    config = "{}",
                    encryptionKey = key,
                    emojis = arrayOf("🔥", "🚀", "🎧", "🛡"),
                    allowP2p = true,
                    isGroupCallSupported = false,
                    customParameters = "{\"flag\":true}"
                )
            )
        )

        assertEquals(1, voip.startedCalls.size)
        val started = voip.startedCalls.first()
        assertEquals(901L, started.callId)
        assertTrue(started.isOutgoing)
        assertTrue(started.isVideo)
        assertArrayEquals(key, started.encryptionKey)
        assertEquals(2, started.servers.size)
        assertEquals(listOf("🔥", "🚀", "🎧", "🛡"), repo.activeCall.value?.emojis)

        // Buffered packet flushed into native engine once CallStateReady started NTgCalls
        assertEquals(1, voip.receivedSignaling.size)
        assertArrayEquals(bufferedPkt, voip.receivedSignaling.first().second)

        // Outbound signaling from native engine forwarded to TDLib
        val outboundPkt = byteArrayOf(0x0A, 0x0B)
        voip.emitSignaling(901L, outboundPkt)
        assertEquals(1, driver.sentCallSignalingPackets.size)
        assertEquals(901, driver.sentCallSignalingPackets.first().first)
        assertArrayEquals(outboundPkt, driver.sentCallSignalingPackets.first().second)

        // Native engine connects -> ACTIVE phase with timer
        voip.emitConnectionState(901L, VoipConnectionState.CONNECTED)
        assertEquals(TelegramCallPhase.ACTIVE, repo.activeCall.value?.phase)
        assertNotNull(repo.activeCall.value?.connectedAtEpochMs)

        // Interactive controls
        repo.toggleCallMute()
        assertTrue(repo.activeCall.value?.isMicMuted == true)
        assertEquals(901L to true, voip.micMutes.last())

        repo.toggleCallSpeaker()
        assertFalse(repo.activeCall.value?.isSpeakerOn == true)
        assertEquals(false, voip.speakerChanges.last())

        repo.switchCallCamera()
        assertFalse(repo.activeCall.value?.isUsingFrontCamera == true)
        assertEquals(Triple(901L, true, false), voip.videoChanges.last())

        repo.toggleCallCamera()
        assertFalse(repo.activeCall.value?.isCameraEnabled == true)

        // Hangup -> discardCall & rating dialog
        assertTrue(repo.endOrDeclineCall().isSuccess)
        assertTrue(voip.stoppedCallIds.contains(901L))
        assertEquals(1, driver.discardedCalls.size)

        driver.emitCall(
            Call(
                id = 901,
                uniqueId = 99001L,
                userId = 404L,
                isOutgoing = true,
                isVideo = true,
                state = CallStateDiscarded(CallDiscardReasonHungUp(), needRating = true, needDebugInformation = false, needLog = false)
            )
        )
        assertEquals(TelegramCallPhase.ENDED, repo.activeCall.value?.phase)
        assertTrue(repo.activeCall.value?.discardNeedRating == true)

        assertTrue(repo.submitCallRating(901, 5, "Crystal clear").isSuccess)
        assertEquals(1, driver.sentCallRatings.size)
        assertEquals(5, driver.sentCallRatings.first().second)
        assertEquals("Crystal clear", driver.sentCallRatings.first().third)
        assertNull(repo.activeCall.value)

        scope.cancel()
    }

    @Test
    fun `incoming call transitions from RINGING_INCOMING to EXCHANGING_KEYS on accept`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val voip = FakeTelegramVoipEngine()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = readyRepo(driver, voip, scope)

        driver.emitCall(
            Call(
                id = 777,
                uniqueId = 88777L,
                userId = 404L,
                isOutgoing = false,
                isVideo = false,
                state = CallStatePending(isCreated = true, isReceived = true)
            )
        )

        val ringing = repo.activeCall.value
        assertNotNull(ringing)
        assertEquals(777, ringing?.callId)
        assertEquals(TelegramCallPhase.RINGING_INCOMING, ringing?.phase)
        assertFalse(ringing?.isOutgoing == true)
        assertEquals("Amina Rahman", ringing?.peerName)

        assertTrue(repo.acceptIncomingCall(777).isSuccess)
        assertEquals(1, driver.acceptedCalls.size)
        assertEquals(777, driver.acceptedCalls.first().first)
        assertEquals(TelegramCallPhase.EXCHANGING_KEYS, repo.activeCall.value?.phase)

        scope.cancel()
    }

    @Test
    fun `incoming video call accepted voice-only starts NTgCalls without local video`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val voip = FakeTelegramVoipEngine()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = readyRepo(driver, voip, scope)

        driver.emitCall(
            Call(
                id = 778,
                uniqueId = 88778L,
                userId = 404L,
                isOutgoing = false,
                isVideo = true,
                state = CallStatePending(isCreated = true, isReceived = true)
            )
        )

        assertTrue(repo.acceptIncomingCallVoiceOnly(778).isSuccess)
        val afterAccept = repo.activeCall.value
        assertNotNull(afterAccept)
        assertFalse(afterAccept?.isCameraEnabled == true)
        assertTrue(afterAccept?.isVoiceOnlyFallback == true)

        driver.emitCall(
            Call(
                id = 778,
                uniqueId = 88778L,
                userId = 404L,
                isOutgoing = false,
                isVideo = true,
                state = CallStateReady(
                    protocol = CallProtocol(true, true, 65, 92, arrayOf("4.1.2")),
                    servers = emptyArray(),
                    config = "{}",
                    encryptionKey = ByteArray(256) { 0x11 },
                    emojis = arrayOf("🔥", "🚀", "🎧", "🛡"),
                    allowP2p = true,
                    isGroupCallSupported = false,
                    customParameters = "{}"
                )
            )
        )

        assertEquals(1, voip.startedCalls.size)
        assertFalse(voip.startedCalls.first().isVideo)

        scope.cancel()
    }

    @Test
    fun `microphone permission revocation during active call stops VoIP engine and discards call`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val voip = FakeTelegramVoipEngine()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = readyRepo(driver, voip, scope)

        driver.emitCall(
            Call(
                id = 779,
                uniqueId = 88779L,
                userId = 404L,
                isOutgoing = true,
                isVideo = false,
                state = CallStateReady(
                    protocol = CallProtocol(true, true, 65, 92, arrayOf("4.1.2")),
                    servers = emptyArray(),
                    config = "{}",
                    encryptionKey = ByteArray(256) { 0x11 },
                    emojis = arrayOf("🔥", "🚀", "🎧", "🛡"),
                    allowP2p = true,
                    isGroupCallSupported = false,
                    customParameters = "{}"
                )
            )
        )
        voip.emitConnectionState(779L, VoipConnectionState.CONNECTED)
        assertEquals(TelegramCallPhase.ACTIVE, repo.activeCall.value?.phase)

        repo.handleMicrophonePermissionRevoked()

        assertTrue(voip.stoppedCallIds.contains(779L))
        assertEquals(1, driver.discardedCalls.size)
        assertEquals(TelegramCallPhase.ERROR, repo.activeCall.value?.phase)

        scope.cancel()
    }

    @Test
    fun `atomic VoIP state transitions preserve mute and reflect native audio route changes`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val voip = FakeTelegramVoipEngine()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = readyRepo(driver, voip, scope)

        driver.emitCall(
            Call(
                id = 780,
                uniqueId = 9780L,
                userId = 404L,
                isOutgoing = true,
                isVideo = false,
                state = CallStateReady(
                    protocol = CallProtocol(true, true, 65, 92, arrayOf("4.1.2")),
                    servers = emptyArray(),
                    config = "{}",
                    encryptionKey = ByteArray(256) { 0x33 },
                    emojis = arrayOf("🔥", "🚀", "🎧", "🛡"),
                    allowP2p = true,
                    isGroupCallSupported = false,
                    customParameters = "{}"
                )
            )
        )

        repo.toggleCallMute()
        voip.emitAudioRoute(CallAudioOutputRoute.BLUETOOTH)
        voip.emitConnectionState(780L, VoipConnectionState.CONNECTED)

        val active = repo.activeCall.value
        assertNotNull(active)
        assertEquals(TelegramCallPhase.ACTIVE, active?.phase)
        assertTrue(active?.isMicMuted == true)
        assertEquals(CallAudioOutputRoute.BLUETOOTH, active?.audioRoute)
        assertEquals("NTgCalls 3.0.5 · RTC", active?.nativeTransportInfo)

        scope.cancel()
    }

    @Test
    fun `acceptIncomingCall failure resets error state cleanly instead of hanging in EXCHANGING_KEYS`() = runTest {
        val driver = FakeTdLibSessionDriver().apply {
            acceptCallResult = tdlFailure(400, "CALL_ALREADY_ACCEPTED")
        }
        val voip = FakeTelegramVoipEngine()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = readyRepo(driver, voip, scope)

        driver.emitCall(
            Call(
                id = 781,
                uniqueId = 9781L,
                userId = 404L,
                isOutgoing = false,
                isVideo = false,
                state = CallStatePending(isCreated = true, isReceived = true)
            )
        )

        val res = repo.acceptIncomingCall(781)
        assertTrue(res.isFailure)
        assertEquals(TelegramCallPhase.ERROR, repo.activeCall.value?.phase)
        assertTrue(repo.activeCall.value?.errorMessage?.contains("CALL_ALREADY_ACCEPTED") == true)

        scope.cancel()
    }

    @Test
    fun `acceptIncomingCall catches unexpected driver exceptions without crashing caller`() = runTest {
        val baseDriver = FakeTdLibSessionDriver()
        val throwingDriver = object : TdLibSessionDriver by baseDriver {
            override suspend fun acceptCall(callId: Int, protocol: CallProtocol) =
                throw IllegalStateException("TDLib JNI accept exception")
        }
        val peer = TdLibTestFactories.makeUser(id = 404L, firstName = "Amina", lastName = "Rahman", phone = "8801711223344")
        baseDriver.usersById[peer.id] = peer

        val voip = FakeTelegramVoipEngine()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { throwingDriver },
            encryptionKeyProvider = FakeTdLibEncryptionKeyProvider(),
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            voipEngine = voip
        )
        repo.initializeClient()
        baseDriver.emitAuthState(AuthorizationStateReady())
        baseDriver.emitConnectionState(ConnectionStateReady())

        baseDriver.emitCall(
            Call(
                id = 782,
                uniqueId = 9782L,
                userId = 404L,
                isOutgoing = false,
                isVideo = true,
                state = CallStatePending(isCreated = true, isReceived = true)
            )
        )

        val res = repo.acceptIncomingCall(782)
        assertTrue(res.isFailure)
        assertEquals(TelegramCallPhase.ERROR, repo.activeCall.value?.phase)
        assertEquals("TDLib JNI accept exception", repo.activeCall.value?.errorMessage)

        scope.cancel()
    }
}
