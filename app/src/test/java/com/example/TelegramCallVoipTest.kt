package com.example

import com.example.tdlib.TdLibSessionDriver
import com.example.tdlib.TelegramCallPhase
import com.example.tdlib.TelegramRepository
import com.example.voip.CallAudioOutputRoute
import com.example.voip.NtgCallsVoipEngine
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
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
    var onCreateAndConnect: ((Long) -> Unit)? = null
    var onGetProtocol: (() -> Unit)? = null
    var nextCreateAndConnectResult: Result<Unit> = Result.success(Unit)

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

    override fun getProtocol(): VoipProtocolConfig {
        onGetProtocol?.invoke()
        return VoipProtocolConfig(
            minLayer = 65,
            maxLayer = 92,
            udpP2p = true,
            udpReflector = true,
            libraryVersions = listOf("4.1.2", "5.0.0")
        )
    }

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
        onCreateAndConnect?.invoke(callId)
        return nextCreateAndConnectResult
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

    @Test
    fun `default VoipProtocolConfig matches NTgCalls 3_0_5 supported layers and versions`() {
        val defaults = VoipProtocolConfig()
        assertEquals(92, defaults.minLayer)
        assertEquals(92, defaults.maxLayer)
        assertTrue(defaults.udpP2p)
        assertTrue(defaults.udpReflector)
        assertEquals(listOf("8.0.0", "9.0.0", "12.0.0", "13.0.0"), defaults.libraryVersions)
    }

    @Test
    fun `stale CallStatePending and earlier states do not regress accepted or active calls`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val voip = FakeTelegramVoipEngine()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = readyRepo(driver, voip, scope)

        driver.emitCall(
            Call(
                id = 783,
                uniqueId = 9783L,
                userId = 404L,
                isOutgoing = false,
                isVideo = false,
                state = CallStatePending(isCreated = true, isReceived = false)
            )
        )
        assertTrue(repo.acceptIncomingCall(783).isSuccess)
        assertEquals(TelegramCallPhase.EXCHANGING_KEYS, repo.activeCall.value?.phase)

        // Late CallStatePending(isReceived=true) must NOT snap UI back to RINGING_INCOMING
        driver.emitCall(
            Call(
                id = 783,
                uniqueId = 9783L,
                userId = 404L,
                isOutgoing = false,
                isVideo = false,
                state = CallStatePending(isCreated = true, isReceived = true)
            )
        )
        assertEquals(TelegramCallPhase.EXCHANGING_KEYS, repo.activeCall.value?.phase)

        driver.emitCall(
            Call(
                id = 783,
                uniqueId = 9783L,
                userId = 404L,
                isOutgoing = false,
                isVideo = false,
                state = CallStateReady(
                    protocol = CallProtocol(true, true, 92, 92, arrayOf("13.0.0")),
                    servers = emptyArray(),
                    config = "{}",
                    encryptionKey = ByteArray(256) { 0x44 },
                    emojis = arrayOf("🔥", "🚀", "🎧", "🛡"),
                    allowP2p = true,
                    isGroupCallSupported = false,
                    customParameters = ""
                )
            )
        )
        voip.emitConnectionState(783L, VoipConnectionState.CONNECTED)
        assertEquals(TelegramCallPhase.ACTIVE, repo.activeCall.value?.phase)

        // Late ExchangingKeys or duplicate Ready must NOT regress ACTIVE
        driver.emitCall(Call(783, 9783L, 404L, false, false, CallStateExchangingKeys()))
        assertEquals(TelegramCallPhase.ACTIVE, repo.activeCall.value?.phase)
        driver.emitCall(
            Call(
                id = 783,
                uniqueId = 9783L,
                userId = 404L,
                isOutgoing = false,
                isVideo = false,
                state = CallStateReady(
                    protocol = CallProtocol(true, true, 92, 92, arrayOf("13.0.0")),
                    servers = emptyArray(),
                    config = "{}",
                    encryptionKey = ByteArray(256) { 0x44 },
                    emojis = emptyArray(),
                    allowP2p = true,
                    isGroupCallSupported = false,
                    customParameters = ""
                )
            )
        )
        assertEquals(TelegramCallPhase.ACTIVE, repo.activeCall.value?.phase)
        assertEquals(listOf("🔥", "🚀", "🎧", "🛡"), repo.activeCall.value?.emojis)

        scope.cancel()
    }

    @Test
    fun `duplicate acceptIncomingCall invocations only invoke TDLib acceptCall once`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val baseDriver = FakeTdLibSessionDriver()
        val gatedDriver = object : TdLibSessionDriver by baseDriver {
            override suspend fun acceptCall(callId: Int, protocol: CallProtocol) = run {
                gate.await()
                baseDriver.acceptCall(callId, protocol)
            }
        }
        baseDriver.usersById[404L] = TdLibTestFactories.makeUser(404L, "Amina", "Rahman", "8801711223344")
        val voip = FakeTelegramVoipEngine()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { gatedDriver },
            encryptionKeyProvider = FakeTdLibEncryptionKeyProvider(),
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            voipEngine = voip
        )
        repo.initializeClient()
        baseDriver.emitAuthState(AuthorizationStateReady())
        baseDriver.emitConnectionState(ConnectionStateReady())
        baseDriver.emitCall(Call(784, 9784L, 404L, false, false, CallStatePending(true, true)))

        val first = async { repo.acceptIncomingCall(784) }
        val second = async { repo.acceptIncomingCall(784) }
        gate.complete(Unit)
        assertTrue(first.await().isSuccess)
        assertTrue(second.await().isSuccess)
        assertTrue(repo.acceptIncomingCall(784).isSuccess)
        assertEquals(1, baseDriver.acceptedCalls.size)

        scope.cancel()
    }

    @Test
    fun `startTelegramCall does not overwrite already arrived EXCHANGING_KEYS state back to DIALING`() = runTest {
        val baseDriver = FakeTdLibSessionDriver().apply { nextCreatedCallId = 785 }
        baseDriver.usersById[404L] = TdLibTestFactories.makeUser(404L, "Amina", "Rahman", "8801711223344")
        val racingDriver = object : TdLibSessionDriver by baseDriver {
            override suspend fun createCall(userId: Long, protocol: CallProtocol, isVideo: Boolean) = run {
                val res = baseDriver.createCall(userId, protocol, isVideo)
                baseDriver.emitCall(Call(785, 9785L, userId, true, isVideo, CallStateExchangingKeys()))
                res
            }
        }
        val voip = FakeTelegramVoipEngine()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { racingDriver },
            encryptionKeyProvider = FakeTdLibEncryptionKeyProvider(),
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            voipEngine = voip
        )
        repo.initializeClient()
        baseDriver.emitAuthState(AuthorizationStateReady())
        baseDriver.emitConnectionState(ConnectionStateReady())

        assertTrue(repo.startTelegramCall(404L, isVideo = false).isSuccess)
        assertEquals(TelegramCallPhase.EXCHANGING_KEYS, repo.activeCall.value?.phase)

        scope.cancel()
    }

    @Test
    fun `inbound signaling packets arriving before during and after connectP2p flush in FIFO order`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val voip = FakeTelegramVoipEngine()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = readyRepo(driver, voip, scope)

        driver.emitCallSignalingData(786, byteArrayOf(1))
        voip.onCreateAndConnect = {
            driver.emitCallSignalingData(786, byteArrayOf(2))
            // Must remain queued until createAndConnectP2pCall completes
            assertTrue(voip.receivedSignaling.isEmpty())
        }
        driver.emitCall(
            Call(
                id = 786,
                uniqueId = 9786L,
                userId = 404L,
                isOutgoing = true,
                isVideo = false,
                state = CallStateReady(
                    protocol = CallProtocol(true, true, 92, 92, arrayOf("13.0.0")),
                    servers = emptyArray(),
                    config = "{}",
                    encryptionKey = ByteArray(256) { 0x55 },
                    emojis = arrayOf("🔥", "🚀", "🎧", "🛡"),
                    allowP2p = true,
                    isGroupCallSupported = false,
                    customParameters = ""
                )
            )
        )
        driver.emitCallSignalingData(786, byteArrayOf(3))

        assertEquals(listOf(1, 2, 3), voip.receivedSignaling.map { it.second[0].toInt() })

        scope.cancel()
    }

    @Test
    fun `outbound signaling packets are delivered to TDLib strictly in FIFO order`() = runTest {
        val baseDriver = FakeTdLibSessionDriver()
        val orderedDriver = object : TdLibSessionDriver by baseDriver {
            override suspend fun sendCallSignalingData(callId: Int, data: ByteArray) = run {
                // Reverse delay: if sent concurrently without FIFO channel, packet 1 would arrive last.
                delay((4 - data[0].toInt()).coerceAtLeast(1) * 50L)
                baseDriver.sendCallSignalingData(callId, data)
            }
        }
        val voip = FakeTelegramVoipEngine()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { orderedDriver },
            encryptionKeyProvider = FakeTdLibEncryptionKeyProvider(),
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            voipEngine = voip
        )
        repo.initializeClient()
        baseDriver.emitAuthState(AuthorizationStateReady())
        baseDriver.emitConnectionState(ConnectionStateReady())

        voip.emitSignaling(787L, byteArrayOf(1))
        voip.emitSignaling(787L, byteArrayOf(2))
        voip.emitSignaling(787L, byteArrayOf(3))
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(1, 2, 3), baseDriver.sentCallSignalingPackets.map { it.second[0].toInt() })

        scope.cancel()
    }

    @Test
    fun `toNativeRtcServer converts empty optional fields to null so WebRTC servers are not misclassified as reflectors`() {
        val stunOnly = NtgCallsVoipEngine.toNativeRtcServer(
            VoipRtcServer(
                id = 10L,
                ipv4 = "1.2.3.4",
                ipv6 = "",
                port = 3478,
                username = "",
                password = "",
                turn = false,
                stun = true,
                tcp = false,
                peerTag = ByteArray(0)
            )
        )
        assertNull(stunOnly.username)
        assertNull(stunOnly.password)
        assertNull(stunOnly.peer_tag)
        assertTrue(stunOnly.stun)
        assertFalse(stunOnly.turn)

        val turn = NtgCallsVoipEngine.toNativeRtcServer(
            VoipRtcServer(
                id = 11L,
                ipv4 = "5.6.7.8",
                ipv6 = "::1",
                port = 3478,
                username = "turnUser",
                password = "turnPass",
                turn = true,
                stun = true,
                tcp = false,
                peerTag = null
            )
        )
        assertEquals("turnUser", turn.username)
        assertEquals("turnPass", turn.password)
        assertNull(turn.peer_tag)

        val reflector = NtgCallsVoipEngine.toNativeRtcServer(
            VoipRtcServer(
                id = 12L,
                ipv4 = "149.154.167.50",
                ipv6 = "",
                port = 599,
                username = "",
                password = "",
                turn = false,
                stun = false,
                tcp = true,
                peerTag = byteArrayOf(1, 2, 3, 4)
            )
        )
        assertNull(reflector.username)
        assertNull(reflector.password)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), reflector.peer_tag)
        assertTrue(reflector.tcp)

        val emptyReflector = NtgCallsVoipEngine.toNativeRtcServer(
            VoipRtcServer(
                id = 13L,
                ipv4 = "149.154.167.51",
                ipv6 = "",
                port = 599,
                turn = false,
                stun = false,
                tcp = false,
                peerTag = ByteArray(0)
            )
        )
        assertNull(emptyReflector.peer_tag)
    }

    @Test
    fun `incoming call through EXCHANGING_KEYS maps WebRTC peerTag and reflector credentials to null and skips empty queued signaling`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val voip = FakeTelegramVoipEngine()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = readyRepo(driver, voip, scope)

        driver.emitCall(Call(788, 9788L, 404L, false, false, CallStatePending(true, true)))
        assertTrue(repo.acceptIncomingCall(788).isSuccess)
        driver.emitCall(Call(788, 9788L, 404L, false, false, CallStateExchangingKeys()))
        assertEquals(TelegramCallPhase.EXCHANGING_KEYS, repo.activeCall.value?.phase)

        driver.emitCallSignalingData(788, ByteArray(0))
        driver.emitCallSignalingData(788, byteArrayOf(0x42))

        val servers = arrayOf(
            CallServer(1L, "149.154.167.50", "", 599, CallServerTypeTelegramReflector(byteArrayOf(7, 8), true)),
            CallServer(2L, "149.154.167.51", "", 599, CallServerTypeTelegramReflector(ByteArray(0), false)),
            CallServer(3L, "1.2.3.4", "", 3478, CallServerTypeWebrtc("u", "p", true, true)),
            CallServer(4L, "1.2.3.5", "", 3478, CallServerTypeWebrtc("", "", false, true))
        )
        driver.emitCall(
            Call(
                id = 788,
                uniqueId = 9788L,
                userId = 404L,
                isOutgoing = false,
                isVideo = false,
                state = CallStateReady(
                    protocol = CallProtocol(true, true, 92, 92, arrayOf("13.0.0")),
                    servers = servers,
                    config = "{}",
                    encryptionKey = ByteArray(256) { 0x66 },
                    emojis = arrayOf("🔥", "🚀", "🎧", "🛡"),
                    allowP2p = true,
                    isGroupCallSupported = false,
                    customParameters = "{}"
                )
            )
        )

        assertEquals(1, voip.startedCalls.size)
        val mapped = voip.startedCalls.first().servers
        assertEquals(4, mapped.size)

        assertNull(mapped[0].username)
        assertNull(mapped[0].password)
        assertArrayEquals(byteArrayOf(7, 8), mapped[0].peerTag)
        assertTrue(mapped[0].tcp)

        assertNull(mapped[1].username)
        assertNull(mapped[1].password)
        assertNull(mapped[1].peerTag)

        assertEquals("u", mapped[2].username)
        assertEquals("p", mapped[2].password)
        assertNull(mapped[2].peerTag)
        assertTrue(mapped[2].turn)
        assertTrue(mapped[2].stun)

        assertNull(mapped[3].username)
        assertNull(mapped[3].password)
        assertNull(mapped[3].peerTag)
        assertFalse(mapped[3].turn)
        assertTrue(mapped[3].stun)

        // Empty queued packet dropped; only non-empty packet flushed.
        assertEquals(1, voip.receivedSignaling.size)
        assertArrayEquals(byteArrayOf(0x42), voip.receivedSignaling.first().second)

        scope.cancel()
    }

    @Test
    fun `CallStateReady failure from invalid encryption key transitions call to ERROR and discards cleanly`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val voip = FakeTelegramVoipEngine().apply {
            nextCreateAndConnectResult = Result.failure(
                IllegalArgumentException("Invalid Telegram call encryption key length (16); expected 256 bytes.")
            )
        }
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = readyRepo(driver, voip, scope)

        driver.emitCall(Call(789, 9789L, 404L, false, false, CallStatePending(true, true)))
        assertTrue(repo.acceptIncomingCall(789).isSuccess)
        driver.emitCall(
            Call(
                id = 789,
                uniqueId = 9789L,
                userId = 404L,
                isOutgoing = false,
                isVideo = false,
                state = CallStateReady(
                    protocol = CallProtocol(true, true, 92, 92, arrayOf("13.0.0")),
                    servers = emptyArray(),
                    config = "{}",
                    encryptionKey = ByteArray(16) { 0x01 },
                    emojis = arrayOf("🔥", "🚀", "🎧", "🛡"),
                    allowP2p = true,
                    isGroupCallSupported = false,
                    customParameters = "{}"
                )
            )
        )

        assertEquals(TelegramCallPhase.ERROR, repo.activeCall.value?.phase)
        assertTrue(repo.activeCall.value?.errorMessage?.contains("256") == true)
        assertEquals(1, driver.discardedCalls.size)

        scope.cancel()
    }

    @Test
    fun `endOrDeclineCall during EXCHANGING_KEYS blocks late CallStateReady and queued CONNECTED while still honoring CallStateDiscarded`() = runTest {
        val discardGate = CompletableDeferred<Unit>()
        val baseDriver = FakeTdLibSessionDriver()
        baseDriver.usersById[404L] = TdLibTestFactories.makeUser(404L, "Amina", "Rahman", "8801711223344")
        val gatedDriver = object : TdLibSessionDriver by baseDriver {
            override suspend fun discardCall(
                callId: Int,
                isDisconnected: Boolean,
                inviteLink: String,
                duration: Int,
                isVideo: Boolean,
                connectionId: Long
            ) = run {
                discardGate.await()
                baseDriver.discardCall(callId, isDisconnected, inviteLink, duration, isVideo, connectionId)
            }
        }
        val voip = FakeTelegramVoipEngine()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { gatedDriver },
            encryptionKeyProvider = FakeTdLibEncryptionKeyProvider(),
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            voipEngine = voip
        )
        repo.initializeClient()
        baseDriver.emitAuthState(AuthorizationStateReady())
        baseDriver.emitConnectionState(ConnectionStateReady())

        baseDriver.emitCall(Call(790, 9790L, 404L, false, false, CallStatePending(true, true)))
        assertTrue(repo.acceptIncomingCall(790).isSuccess)
        baseDriver.emitCall(Call(790, 9790L, 404L, false, false, CallStateExchangingKeys()))

        val declineJob = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { repo.endOrDeclineCall() }
        assertTrue(voip.stoppedCallIds.contains(790L))
        assertEquals("Ending call...", repo.activeCall.value?.statusSubtitle)

        // Late CallStateReady and queued CONNECTED while discardCall is still in flight must be ignored.
        baseDriver.emitCall(
            Call(
                id = 790,
                uniqueId = 9790L,
                userId = 404L,
                isOutgoing = false,
                isVideo = false,
                state = CallStateReady(
                    protocol = CallProtocol(true, true, 92, 92, arrayOf("13.0.0")),
                    servers = emptyArray(),
                    config = "{}",
                    encryptionKey = ByteArray(256) { 0x77 },
                    emojis = arrayOf("🔥", "🚀", "🎧", "🛡"),
                    allowP2p = true,
                    isGroupCallSupported = false,
                    customParameters = "{}"
                )
            )
        )
        voip.emitConnectionState(790L, VoipConnectionState.CONNECTED)
        assertTrue(voip.startedCalls.isEmpty())
        assertEquals("Ending call...", repo.activeCall.value?.statusSubtitle)

        discardGate.complete(Unit)
        assertTrue(declineJob.await().isSuccess)

        // Subsequent CallStateDiscarded(needRating = true) must still display the rating state.
        baseDriver.emitCall(
            Call(
                id = 790,
                uniqueId = 9790L,
                userId = 404L,
                isOutgoing = false,
                isVideo = false,
                state = CallStateDiscarded(CallDiscardReasonHungUp(), needRating = true, needDebugInformation = false, needLog = false)
            )
        )
        assertEquals(TelegramCallPhase.ENDED, repo.activeCall.value?.phase)
        assertTrue(repo.activeCall.value?.discardNeedRating == true)

        scope.cancel()
    }

    @Test
    fun `rapid Decline while acceptIncomingCall awaits getProtocol cancels accept without calling TDLib acceptCall`() = runTest {
        val enteredProtocol = java.util.concurrent.CountDownLatch(1)
        val releaseProtocol = java.util.concurrent.CountDownLatch(1)
        val driver = FakeTdLibSessionDriver()
        val voip = FakeTelegramVoipEngine().apply {
            onGetProtocol = {
                enteredProtocol.countDown()
                releaseProtocol.await(5, java.util.concurrent.TimeUnit.SECONDS)
            }
        }
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = readyRepo(driver, voip, scope)

        driver.emitCall(Call(791, 9791L, 404L, false, false, CallStatePending(true, true)))
        val acceptJob = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { repo.acceptIncomingCall(791) }
        try {
            assertTrue(enteredProtocol.await(5, java.util.concurrent.TimeUnit.SECONDS))
            assertTrue(repo.endOrDeclineCall().isSuccess)
        } finally {
            releaseProtocol.countDown()
        }

        val acceptResult = acceptJob.await()
        assertTrue(acceptResult.isFailure)
        assertTrue(driver.acceptedCalls.isEmpty())
        assertEquals(1, driver.discardedCalls.size)

        scope.cancel()
    }

    @Test
    fun `late CallStateReady after CallStateDiscarded without rating does not resurrect call or restart VoIP`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val voip = FakeTelegramVoipEngine()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = readyRepo(driver, voip, scope)

        driver.emitCall(Call(792, 9792L, 404L, false, false, CallStatePending(true, true)))
        driver.emitCall(
            Call(
                id = 792,
                uniqueId = 9792L,
                userId = 404L,
                isOutgoing = false,
                isVideo = false,
                state = CallStateDiscarded(CallDiscardReasonHungUp(), needRating = false, needDebugInformation = false, needLog = false)
            )
        )
        assertNull(repo.activeCall.value)

        driver.emitCall(
            Call(
                id = 792,
                uniqueId = 9792L,
                userId = 404L,
                isOutgoing = false,
                isVideo = false,
                state = CallStateReady(
                    protocol = CallProtocol(true, true, 92, 92, arrayOf("13.0.0")),
                    servers = emptyArray(),
                    config = "{}",
                    encryptionKey = ByteArray(256) { 0x12 },
                    emojis = arrayOf("🔥", "🚀", "🎧", "🛡"),
                    allowP2p = true,
                    isGroupCallSupported = false,
                    customParameters = "{}"
                )
            )
        )
        assertNull(repo.activeCall.value)
        assertTrue(voip.startedCalls.isEmpty())

        scope.cancel()
    }

    @Test
    fun `empty and post-termination inbound signaling packets are ignored and never queued or forwarded`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val voip = FakeTelegramVoipEngine()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = readyRepo(driver, voip, scope)

        driver.emitCallSignalingData(793, ByteArray(0))
        driver.emitCall(Call(793, 9793L, 404L, false, false, CallStatePending(true, true)))
        driver.emitCall(
            Call(
                id = 793,
                uniqueId = 9793L,
                userId = 404L,
                isOutgoing = false,
                isVideo = false,
                state = CallStateDiscarded(CallDiscardReasonHungUp(), needRating = false, needDebugInformation = false, needLog = false)
            )
        )
        driver.emitCallSignalingData(793, byteArrayOf(0x5A, 0x5B))
        assertTrue(voip.receivedSignaling.isEmpty())

        val pendingField = TelegramRepository::class.java.getDeclaredField("pendingSignalingByCallId").apply {
            isAccessible = true
        }
        val pendingMap = pendingField.get(repo) as Map<*, *>
        assertFalse(pendingMap.containsKey(793))

        scope.cancel()
    }

    @Test
    fun `repeated sequential incoming calls connect cleanly after prior call ends`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val voip = FakeTelegramVoipEngine()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = readyRepo(driver, voip, scope)

        for (callId in listOf(794, 795)) {
            driver.emitCall(Call(callId, callId.toLong(), 404L, false, false, CallStatePending(true, true)))
            assertTrue(repo.acceptIncomingCall(callId).isSuccess)
            driver.emitCall(
                Call(
                    id = callId,
                    uniqueId = callId.toLong(),
                    userId = 404L,
                    isOutgoing = false,
                    isVideo = false,
                    state = CallStateReady(
                        protocol = CallProtocol(true, true, 92, 92, arrayOf("13.0.0")),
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
            assertTrue(repo.endOrDeclineCall().isSuccess)
            driver.emitCall(
                Call(
                    id = callId,
                    uniqueId = callId.toLong(),
                    userId = 404L,
                    isOutgoing = false,
                    isVideo = false,
                    state = CallStateDiscarded(CallDiscardReasonHungUp(), needRating = false, needDebugInformation = false, needLog = false)
                )
            )
            assertNull(repo.activeCall.value)
        }
        assertEquals(listOf(794L, 795L), voip.startedCalls.map { it.callId })

        scope.cancel()
    }
}
