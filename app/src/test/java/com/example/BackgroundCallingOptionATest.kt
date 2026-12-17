package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import com.example.tdlib.ActiveCallUi
import com.example.tdlib.TelegramCallPhase
import com.example.tdlib.TelegramRepository
import com.example.tdlib.VoiceAudioHelper
import com.example.voip.CallAudioOutputRoute
import com.example.voip.CallAudioRouter
import com.example.voip.CallPermissionsHelper
import com.example.voip.NoOpTelegramVoipEngine
import com.example.voip.NtgCallsEglGuard
import com.example.voip.NtgCallsVoipEngine
import com.example.voip.TelegramCallActionReceiver
import com.example.voip.TelegramCallCoordinator
import com.example.voip.TelegramCallForegroundService
import com.example.voip.TelegramCallNotificationHelper
import io.github.pytgcalls.ConnectionKind
import io.github.pytgcalls.media.DeviceInfo
import io.github.pytgcalls.media.MediaDevices
import io.github.pytgcalls.media.MediaSource
import io.github.pytgcalls.media.StreamDevice
import io.github.pytgcalls.media.StreamMode
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.Call
import dev.g000sha256.tdl.dto.CallDiscardReasonHungUp
import dev.g000sha256.tdl.dto.CallProtocol
import dev.g000sha256.tdl.dto.CallStateDiscarded
import dev.g000sha256.tdl.dto.CallStatePending
import dev.g000sha256.tdl.dto.CallStateReady
import dev.g000sha256.tdl.dto.ConnectionStateReady
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackgroundCallingOptionATest {

    private suspend fun createReadyRepo(
        driver: FakeTdLibSessionDriver,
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
            voipEngine = NoOpTelegramVoipEngine
        )
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateReady())
        driver.emitConnectionState(ConnectionStateReady())
        return repo
    }

    @Test
    fun foregroundServiceTypeComputationRespectsAndroidPermissionsAndCameraState() {
        assertEquals(
            0,
            CallPermissionsHelper.computeForegroundServiceTypes(
                sdkInt = Build.VERSION_CODES.Q,
                micGranted = true,
                cameraGranted = true,
                isCameraEnabled = true
            )
        )
        assertEquals(
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            CallPermissionsHelper.computeForegroundServiceTypes(
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                micGranted = true,
                cameraGranted = false,
                isCameraEnabled = true
            )
        )
        assertEquals(
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA,
            CallPermissionsHelper.computeForegroundServiceTypes(
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                micGranted = true,
                cameraGranted = true,
                isCameraEnabled = true
            )
        )
    }

    @Test
    fun notificationHelperCreatesIncomingAndOngoingCallStyleNotificationsAndChannels() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val helper = TelegramCallNotificationHelper(app)
        helper.ensureCallChannels()

        val nm = app.getSystemService(NotificationManager::class.java)
        assertNotNull(nm.getNotificationChannel(TelegramCallNotificationHelper.CALL_INCOMING_CHANNEL_ID))
        assertNotNull(nm.getNotificationChannel(TelegramCallNotificationHelper.CALL_ONGOING_CHANNEL_ID))

        val incomingNotif = helper.buildIncomingCallNotification(
            ActiveCallUi(
                callId = 101,
                peerUserId = 404L,
                peerName = "Amina Rahman",
                isOutgoing = false,
                isVideo = true,
                phase = TelegramCallPhase.RINGING_INCOMING
            )
        )
        assertEquals(NotificationCompat.CATEGORY_CALL, incomingNotif.category)
        assertTrue((incomingNotif.flags and Notification.FLAG_ONGOING_EVENT) != 0)
        assertEquals(TelegramCallNotificationHelper.CALL_INCOMING_CHANNEL_ID, incomingNotif.channelId)

        val ongoingNotif = helper.buildOngoingCallNotification(
            ActiveCallUi(
                callId = 101,
                peerUserId = 404L,
                peerName = "Amina Rahman",
                isOutgoing = false,
                isVideo = false,
                phase = TelegramCallPhase.ACTIVE,
                isMicMuted = true,
                isSpeakerOn = true,
                connectedAtEpochMs = System.currentTimeMillis() - 10_000L
            )
        )
        assertEquals(NotificationCompat.CATEGORY_CALL, ongoingNotif.category)
        assertEquals(TelegramCallNotificationHelper.CALL_ONGOING_CHANNEL_ID, ongoingNotif.channelId)
        val actionTitles = ongoingNotif.actions?.mapNotNull { it.title?.toString() }.orEmpty()
        assertTrue(actionTitles.contains("Unmute"))
        assertTrue(actionTitles.contains("Earpiece"))
    }

    @Test
    fun coordinatorPostsIncomingNotificationWithoutFgsThenStartsAndStopsServiceOnTermination() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowApp = Shadows.shadowOf(app)
        shadowApp.grantPermissions(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.POST_NOTIFICATIONS
        )
        val nm = Shadows.shadowOf(app.getSystemService(NotificationManager::class.java))

        val driver = FakeTdLibSessionDriver()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = createReadyRepo(driver, scope)
        val helper = TelegramCallNotificationHelper(app)
        val coordinator = TelegramCallCoordinator(
            context = app,
            telegramRepository = repo,
            notificationHelper = helper,
            voiceAudioHelper = VoiceAudioHelper(app)
        )

        // Incoming ringing: notification posted, mic FGS NOT started prematurely
        coordinator.syncCallState(
            ActiveCallUi(
                callId = 500,
                peerUserId = 404L,
                peerName = "Amina Rahman",
                isOutgoing = false,
                isVideo = false,
                phase = TelegramCallPhase.RINGING_INCOMING
            )
        )
        assertNotNull(nm.getNotification(TelegramCallNotificationHelper.CALL_NOTIFICATION_ID))
        assertNull(shadowApp.nextStartedService)

        // Eligible outgoing/active call: starts FGS once and avoids duplicate starts
        val activeCall = ActiveCallUi(
            callId = 500,
            peerUserId = 404L,
            peerName = "Amina Rahman",
            isOutgoing = true,
            isVideo = false,
            phase = TelegramCallPhase.ACTIVE,
            connectedAtEpochMs = System.currentTimeMillis()
        )
        coordinator.syncCallState(activeCall)
        val firstStart = shadowApp.nextStartedService
        assertNotNull(firstStart)
        assertEquals(TelegramCallForegroundService::class.java.name, firstStart.component?.className)

        coordinator.syncCallState(activeCall)
        assertNull("Duplicate identical state should not re-start FGS", shadowApp.nextStartedService)

        // Ended / null stops service and cancels notification
        coordinator.syncCallState(activeCall.copy(phase = TelegramCallPhase.ENDED))
        val stoppedIntent = shadowApp.nextStoppedService
        assertNotNull(stoppedIntent)
        assertEquals(TelegramCallForegroundService::class.java.name, stoppedIntent.component?.className)
        assertNull(nm.getNotification(TelegramCallNotificationHelper.CALL_NOTIFICATION_ID))

        scope.cancel()
    }

    @Test
    fun coordinatorHandlesMicrophoneRevocationAndCameraVoiceOnlyFallback() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowApp = Shadows.shadowOf(app)
        shadowApp.grantPermissions(Manifest.permission.RECORD_AUDIO)
        shadowApp.denyPermissions(Manifest.permission.CAMERA)

        val driver = FakeTdLibSessionDriver()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = createReadyRepo(driver, scope)
        val helper = TelegramCallNotificationHelper(app)
        val coordinator = TelegramCallCoordinator(
            context = app,
            telegramRepository = repo,
            notificationHelper = helper,
            voiceAudioHelper = VoiceAudioHelper(app)
        )

        driver.emitCall(
            Call(
                id = 601,
                uniqueId = 9601L,
                userId = 404L,
                isOutgoing = true,
                isVideo = true,
                state = CallStatePending(isCreated = true, isReceived = true)
            )
        )
        // Camera permission denied -> voice-only fallback instead of crashing
        coordinator.syncCallState(repo.activeCall.value)
        assertFalse(repo.activeCall.value?.isCameraEnabled == true)
        assertTrue(repo.activeCall.value?.isVoiceOnlyFallback == true)
        assertNotNull(shadowApp.nextStartedService)

        // Revoke microphone permission mid-call -> FGS stopped & call terminated safely
        shadowApp.denyPermissions(Manifest.permission.RECORD_AUDIO)
        coordinator.syncCallState(repo.activeCall.value)
        assertNotNull(shadowApp.nextStoppedService)
        assertEquals(TelegramCallPhase.ERROR, repo.activeCall.value?.phase)

        scope.cancel()
    }

    @Test
    fun foregroundServiceLifecycleStartsWithActiveCallAndStopsOnEndCommand() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowApp = Shadows.shadowOf(app)
        shadowApp.grantPermissions(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.POST_NOTIFICATIONS
        )
        val nm = Shadows.shadowOf(app.getSystemService(NotificationManager::class.java))

        // 1. Without active call -> stops itself cleanly without crashing
        val idleController = Robolectric.buildService(
            TelegramCallForegroundService::class.java,
            Intent(app, TelegramCallForegroundService::class.java).apply {
                action = TelegramCallForegroundService.ACTION_SYNC_CALL
            }
        )
        val idleService = idleController.create().get()
        idleController.startCommand(0, 0)
        assertTrue(Shadows.shadowOf(idleService).isStoppedBySelf)

        // 2. With active call -> promotes foreground notification, then stops on ACTION_STOP_SERVICE
        val driver = FakeTdLibSessionDriver()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = createReadyRepo(driver, scope)
        driver.emitCall(
            Call(
                id = 888,
                uniqueId = 9888L,
                userId = 404L,
                isOutgoing = true,
                isVideo = false,
                state = CallStatePending(isCreated = true, isReceived = true)
            )
        )

        val activeController = Robolectric.buildService(
            TelegramCallForegroundService::class.java,
            Intent(app, TelegramCallForegroundService::class.java).apply {
                action = TelegramCallForegroundService.ACTION_SYNC_CALL
            }
        )
        val activeService = activeController.create().get()
        activeService.repositoryOverrideForTest = repo
        activeController.startCommand(0, 0)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertFalse(Shadows.shadowOf(activeService).isStoppedBySelf)
        assertNotNull(nm.getNotification(TelegramCallNotificationHelper.CALL_NOTIFICATION_ID))

        val stopController = Robolectric.buildService(
            TelegramCallForegroundService::class.java,
            Intent(app, TelegramCallForegroundService::class.java).apply {
                action = TelegramCallForegroundService.ACTION_STOP_SERVICE
            }
        )
        stopController.get().also {
            activeController.startCommand(0, 1)
        }
        activeService.onStartCommand(
            Intent(app, TelegramCallForegroundService::class.java).apply {
                action = TelegramCallForegroundService.ACTION_STOP_SERVICE
            },
            0,
            2
        )
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(Shadows.shadowOf(activeService).isStoppedBySelf)

        scope.cancel()
    }

    @Test
    fun callActionReceiverHandlesDeclineMuteAndSpeakerSafely() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val driver = FakeTdLibSessionDriver()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = createReadyRepo(driver, scope)
        val helper = TelegramCallNotificationHelper(app)
        val coordinator = TelegramCallCoordinator(
            context = app,
            telegramRepository = repo,
            notificationHelper = helper,
            voiceAudioHelper = VoiceAudioHelper(app)
        )

        driver.emitCall(
            Call(
                id = 702,
                uniqueId = 9702L,
                userId = 404L,
                isOutgoing = false,
                isVideo = false,
                state = CallStatePending(isCreated = true, isReceived = true)
            )
        )

        val receiver = TelegramCallActionReceiver()

        receiver.handleActionIntent(
            intent = Intent(TelegramCallNotificationHelper.ACTION_TOGGLE_MUTE).putExtra(
                TelegramCallNotificationHelper.EXTRA_CALL_ID,
                702
            ),
            repo = repo,
            coordinator = coordinator
        )
        assertTrue(repo.activeCall.value?.isMicMuted == true)

        receiver.handleActionIntent(
            intent = Intent(TelegramCallNotificationHelper.ACTION_TOGGLE_SPEAKER).putExtra(
                TelegramCallNotificationHelper.EXTRA_CALL_ID,
                702
            ),
            repo = repo,
            coordinator = coordinator
        )
        assertTrue(repo.activeCall.value?.isSpeakerOn == true)

        // End/Decline via receiver discards call cleanly
        receiver.handleActionIntent(
            intent = Intent(TelegramCallNotificationHelper.ACTION_DECLINE_CALL).putExtra(
                TelegramCallNotificationHelper.EXTRA_CALL_ID,
                702
            ),
            repo = repo,
            coordinator = coordinator
        )
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, driver.discardedCalls.size)
        driver.emitCall(
            Call(
                id = 702,
                uniqueId = 9702L,
                userId = 404L,
                isOutgoing = false,
                isVideo = false,
                state = CallStateDiscarded(CallDiscardReasonHungUp(), needRating = false, needDebugInformation = false, needLog = false)
            )
        )
        assertNull(repo.activeCall.value)

        scope.cancel()
    }

    @Test
    fun callAudioRouterTransitionsToCommunicationModeAndRestoresOnRelease() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val am = app.getSystemService(AudioManager::class.java)
        am.mode = AudioManager.MODE_NORMAL

        val router = CallAudioRouter(app)
        router.acquireCallAudioSession(speakerOn = false)
        assertEquals(AudioManager.MODE_IN_COMMUNICATION, am.mode)

        router.setSpeakerphoneEnabled(true)
        assertEquals(CallAudioOutputRoute.SPEAKER, router.currentRoute.value)

        router.releaseCallAudioSession()
        assertEquals(AudioManager.MODE_NORMAL, am.mode)
        assertEquals(CallAudioOutputRoute.EARPIECE, router.currentRoute.value)
    }

    @Test
    fun notificationAnswerActivityLaunchWithoutMicPermissionDoesNotAutoAcceptCall() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)

        val launchIntent = Intent(app, MainActivity::class.java).apply {
            putExtra(TelegramCallNotificationHelper.EXTRA_CALL_ACTION, TelegramCallNotificationHelper.ACTION_ANSWER_CALL)
            putExtra(TelegramCallNotificationHelper.EXTRA_CALL_ID, 808)
            putExtra(TelegramCallNotificationHelper.EXTRA_CALL_IS_VIDEO, false)
        }
        val activity = Robolectric.buildActivity(MainActivity::class.java, launchIntent).create().get()
        assertNull(activity.telegramRepository.activeCall.value)
    }

    @Test
    fun callAudioRouterExecutesSafelyFromDispatchersIoWithoutLooperException() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val am = app.getSystemService(AudioManager::class.java)
        am.mode = AudioManager.MODE_NORMAL

        val router = CallAudioRouter(app)
        withContext(Dispatchers.IO) {
            router.acquireCallAudioSession(speakerOn = false)
        }
        assertEquals(AudioManager.MODE_IN_COMMUNICATION, am.mode)

        withContext(Dispatchers.IO) {
            router.releaseCallAudioSession()
        }
        assertEquals(AudioManager.MODE_NORMAL, am.mode)
    }

    @Test
    fun notificationHelperAndForegroundServiceReflectAudioRouteReconnectingAndEndCallSafety() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowApp = Shadows.shadowOf(app)
        shadowApp.grantPermissions(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.POST_NOTIFICATIONS
        )
        val helper = TelegramCallNotificationHelper(app)

        val btCall = ActiveCallUi(
            callId = 920,
            peerUserId = 404L,
            peerName = "Amina Rahman",
            isOutgoing = true,
            isVideo = false,
            phase = TelegramCallPhase.ACTIVE,
            isSpeakerOn = false,
            audioRoute = CallAudioOutputRoute.BLUETOOTH,
            statusSubtitle = "End-to-End Encrypted",
            connectedAtEpochMs = System.currentTimeMillis()
        )
        val btNotif = helper.buildOngoingCallNotification(btCall)
        val btText = btNotif.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        assertTrue("Expected Bluetooth route in ongoing notification, got: $btText", btText.contains("Bluetooth"))

        val reconNotif = helper.buildOngoingCallNotification(btCall.copy(isReconnecting = true))
        val reconText = reconNotif.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        assertTrue(reconText.contains("Reconnecting encrypted media..."))

        val driver = FakeTdLibSessionDriver()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = createReadyRepo(driver, scope)
        val controller = Robolectric.buildService(
            TelegramCallForegroundService::class.java,
            Intent(app, TelegramCallForegroundService::class.java).apply {
                action = TelegramCallNotificationHelper.ACTION_END_CALL
            }
        )
        val svc = controller.create().get()
        svc.repositoryOverrideForTest = repo
        controller.startCommand(0, 0)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(Shadows.shadowOf(svc).isStoppedBySelf)

        scope.cancel()
    }

    @Test
    fun ntgCallsDeviceSelectionUsesJsonMetadataWithSafeFallback() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val engine = NtgCallsVoipEngine(app, CallAudioRouter(app))

        val micMeta = """{"is_microphone":true}"""
        val speakerMeta = """{"is_microphone":false}"""
        assertEquals(micMeta, engine.resolveAudioDeviceInput(DeviceInfo("default", micMeta), isMicrophone = true))
        assertEquals(speakerMeta, engine.resolveAudioDeviceInput(DeviceInfo("default", speakerMeta), isMicrophone = false))

        // Invalid or blank metadata falls back to valid JSON instead of raw device name
        val fallbackMic = org.json.JSONObject(engine.resolveAudioDeviceInput(DeviceInfo("default", ""), isMicrophone = true))
        assertTrue(fallbackMic.getBoolean("is_microphone"))
        val fallbackSpeaker = org.json.JSONObject(engine.resolveAudioDeviceInput(null, isMicrophone = false))
        assertFalse(fallbackSpeaker.getBoolean("is_microphone"))

        val cameras = listOf(
            DeviceInfo("0", """{"id":"0","is_front":false}"""),
            DeviceInfo("1", """{"id":"1","is_front":true}""")
        )
        assertEquals("""{"id":"1","is_front":true}""", engine.selectCameraMetadata(cameras, wantFront = true))
        assertEquals("""{"id":"0","is_front":false}""", engine.selectCameraMetadata(cameras, wantFront = false))

        val noMetaCam = listOf(DeviceInfo("2", ""))
        val builtCam = org.json.JSONObject(engine.selectCameraMetadata(noMetaCam, wantFront = true)!!)
        assertEquals("2", builtCam.getString("id"))
        assertTrue(builtCam.getBoolean("is_front"))
    }

    @Test
    fun foregroundServiceStopsCleanlyWhenMicPermissionMissingDuringEligibleCall() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.RECORD_AUDIO)

        val driver = FakeTdLibSessionDriver()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = createReadyRepo(driver, scope)
        driver.emitCall(
            Call(
                id = 925,
                uniqueId = 9925L,
                userId = 404L,
                isOutgoing = false,
                isVideo = false,
                state = CallStatePending(isCreated = true, isReceived = true)
            )
        )
        repo.acceptIncomingCall(925)

        val controller = Robolectric.buildService(
            TelegramCallForegroundService::class.java,
            Intent(app, TelegramCallForegroundService::class.java).apply {
                action = TelegramCallForegroundService.ACTION_SYNC_CALL
            }
        )
        val svc = controller.create().get()
        svc.repositoryOverrideForTest = repo
        controller.startCommand(0, 0)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertTrue(Shadows.shadowOf(svc).isStoppedBySelf)
        scope.cancel()
    }

    @Test
    fun notificationHelperScalesLargePeerAvatarSafely() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val helper = TelegramCallNotificationHelper(app)
        val largeFile = java.io.File(app.cacheDir, "large_peer_avatar_test.png")
        try {
            val bmp = android.graphics.Bitmap.createBitmap(512, 512, android.graphics.Bitmap.Config.ARGB_8888)
            java.io.FileOutputStream(largeFile).use { out ->
                bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
            }
            bmp.recycle()

            val notif = helper.buildOngoingCallNotification(
                ActiveCallUi(
                    callId = 930,
                    peerUserId = 404L,
                    peerName = "Amina Rahman",
                    peerPhotoPath = largeFile.absolutePath,
                    isOutgoing = false,
                    isVideo = true,
                    phase = TelegramCallPhase.EXCHANGING_KEYS
                )
            )
            assertNotNull(notif)
        } finally {
            largeFile.delete()
        }
    }

    @Test
    fun normalizeCustomParametersRejectsBlankAndMalformedJsonWhilePreservingValidJson() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val engine = NtgCallsVoipEngine(app, CallAudioRouter(app))

        assertNull(engine.normalizeCustomParameters(null))
        assertNull(engine.normalizeCustomParameters(""))
        assertNull(engine.normalizeCustomParameters("   \n\t "))
        assertNull(engine.normalizeCustomParameters("not-json"))
        assertNull(engine.normalizeCustomParameters("{invalid"))
        assertNull(engine.normalizeCustomParameters("[1, 2"))

        assertEquals("{}", engine.normalizeCustomParameters(" {} "))
        assertEquals("""{"allow_tcp":true}""", engine.normalizeCustomParameters("""  {"allow_tcp":true}  """))
        assertEquals("[1,2,3]", engine.normalizeCustomParameters("[1,2,3]"))
    }

    @Test
    fun buildStreamDescriptionsRoutesRemoteAudioToMicrophoneSlotAndRemoteVideoToExternal() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val engine = NtgCallsVoipEngine(app, CallAudioRouter(app))
        val devices = MediaDevices(
            listOf(DeviceInfo("mic", """{"is_microphone":true}""")),
            listOf(DeviceInfo("spk", """{"is_microphone":false}""")),
            listOf(DeviceInfo("1", """{"id":"1","is_front":true}""")),
            emptyList()
        )

        // Voice-only call
        val (voiceCap, voicePlay) = engine.buildStreamDescriptions(
            devices = devices,
            videoEnabled = false,
            receiveRemoteVideo = false,
            useFrontCamera = true
        )
        assertNotNull(voiceCap.microphone)
        assertTrue(org.json.JSONObject(voiceCap.microphone.input).getBoolean("is_microphone"))
        assertNull(voiceCap.camera)

        // NTgCalls 3.0.5 P2PCall routes remote peer audio through (PLAYBACK, MICROPHONE), NOT speaker.
        assertNotNull(voicePlay.microphone)
        assertEquals(MediaSource.DEVICE, voicePlay.microphone.media_source)
        assertFalse(org.json.JSONObject(voicePlay.microphone.input).getBoolean("is_microphone"))
        assertNull(voicePlay.speaker)
        assertNull(voicePlay.camera)

        // Video call with local camera muted: still receives remote video via MediaSource.EXTERNAL.
        val (rxOnlyCap, rxOnlyPlay) = engine.buildStreamDescriptions(
            devices = devices,
            videoEnabled = false,
            receiveRemoteVideo = true,
            useFrontCamera = true
        )
        assertNull(rxOnlyCap.camera)
        assertNotNull(rxOnlyPlay.camera)
        assertEquals(MediaSource.EXTERNAL, rxOnlyPlay.camera.media_source)

        // Full two-way video call
        val (vidCap, vidPlay) = engine.buildStreamDescriptions(
            devices = devices,
            videoEnabled = true,
            receiveRemoteVideo = true,
            useFrontCamera = true
        )
        assertNotNull(vidCap.camera)
        assertEquals(MediaSource.DEVICE, vidCap.camera.media_source)
        assertEquals("""{"id":"1","is_front":true}""", vidCap.camera.input)
        assertNotNull(vidPlay.camera)
        assertEquals(MediaSource.EXTERNAL, vidPlay.camera.media_source)
    }

    @Test
    fun shouldForwardConnectionEventFiltersPresentationAndMismatchedCallIds() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val engine = NtgCallsVoipEngine(app, CallAudioRouter(app))

        assertTrue(engine.shouldForwardConnectionEvent(activeCallId = 100L, eventCallId = 100L, kind = ConnectionKind.NORMAL))
        assertFalse(engine.shouldForwardConnectionEvent(activeCallId = 100L, eventCallId = 100L, kind = ConnectionKind.PRESENTATION))
        assertFalse(engine.shouldForwardConnectionEvent(activeCallId = 100L, eventCallId = 99L, kind = ConnectionKind.NORMAL))
        assertFalse(engine.shouldForwardConnectionEvent(activeCallId = null, eventCallId = 100L, kind = ConnectionKind.NORMAL))
    }

    @Test
    fun coordinatorDeduplicatesRapidInFlightForegroundServiceStartsForSameCall() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowApp = Shadows.shadowOf(app)
        shadowApp.grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
        val driver = FakeTdLibSessionDriver()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = createReadyRepo(driver, scope)
        val coordinator = TelegramCallCoordinator(
            context = app,
            telegramRepository = repo,
            notificationHelper = TelegramCallNotificationHelper(app),
            voiceAudioHelper = VoiceAudioHelper(app)
        )

        val base = ActiveCallUi(
            callId = 940,
            peerUserId = 404L,
            peerName = "Amina Rahman",
            isOutgoing = false,
            isVideo = false,
            phase = TelegramCallPhase.EXCHANGING_KEYS,
            statusSubtitle = "Accepting call..."
        )
        TelegramCallForegroundService.isServiceActive = false
        try {
            coordinator.syncCallState(base)
            val first = shadowApp.nextStartedService
            assertNotNull(first)
            assertTrue(first.getBooleanExtra(TelegramCallForegroundService.EXTRA_STARTED_FOREGROUND, false))

            // Rapid transitions while FGS creation is still in flight must NOT stack new FGS starts.
            coordinator.syncCallState(base.copy(phase = TelegramCallPhase.CONNECTING, statusSubtitle = "Connecting..."))
            coordinator.syncCallState(base.copy(phase = TelegramCallPhase.ACTIVE, statusSubtitle = "End-to-End Encrypted"))
            assertNull(shadowApp.nextStartedService)

            // Once the service is active, subsequent updates use regular startService (non-FGS flag).
            TelegramCallForegroundService.isServiceActive = true
            coordinator.syncCallState(base.copy(phase = TelegramCallPhase.ACTIVE, isMicMuted = true, statusSubtitle = "End-to-End Encrypted"))
            val updateIntent = shadowApp.nextStartedService
            assertNotNull(updateIntent)
            assertFalse(updateIntent.getBooleanExtra(TelegramCallForegroundService.EXTRA_STARTED_FOREGROUND, true))
        } finally {
            TelegramCallForegroundService.isServiceActive = false
            scope.cancel()
        }
    }

    @Test
    fun createAndConnectP2pCallRejectsInvalidEncryptionKeyLengthsBeforeNativeInit() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val engine = NtgCallsVoipEngine(app, CallAudioRouter(app))

        for (badLen in listOf(0, 1, 32, 255, 257)) {
            val res = engine.createAndConnectP2pCall(
                callId = 950L + badLen,
                isOutgoing = false,
                isVideo = false,
                encryptionKey = ByteArray(badLen) { 0x07 },
                servers = emptyList(),
                libraryVersions = listOf("13.0.0"),
                allowP2p = true,
                customParameters = "",
                useFrontCamera = true
            )
            assertTrue("Expected failure for key length $badLen", res.isFailure)
            assertTrue(
                "Expected IllegalArgumentException for key length $badLen but got ${res.exceptionOrNull()}",
                res.exceptionOrNull() is IllegalArgumentException
            )
        }

        // Valid 256-byte key passes length validation and proceeds to native engine loading.
        val validRes = engine.createAndConnectP2pCall(
            callId = 999L,
            isOutgoing = false,
            isVideo = false,
            encryptionKey = ByteArray(256) { 0x09 },
            servers = emptyList(),
            libraryVersions = listOf("13.0.0"),
            allowP2p = true,
            customParameters = "",
            useFrontCamera = true
        )
        assertTrue(validRes.isFailure)
        assertFalse(validRes.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun voiceOnlyBuildStreamDescriptionsWithNullDevicesBuildsValidOboeJsonAndNoCamera() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val engine = NtgCallsVoipEngine(app, CallAudioRouter(app))

        val (cap, play) = engine.buildStreamDescriptions(
            devices = null,
            videoEnabled = false,
            receiveRemoteVideo = false,
            useFrontCamera = true
        )
        assertTrue(org.json.JSONObject(cap.microphone.input).getBoolean("is_microphone"))
        assertNull(cap.camera)
        assertFalse(org.json.JSONObject(play.microphone.input).getBoolean("is_microphone"))
        assertNull(play.camera)
    }

    @Test
    fun enumerateCameraDevicesSafelyHandlesNullThrowingAndMissingLensFacing() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val engine = NtgCallsVoipEngine(app, CallAudioRouter(app))

        val nullServiceCtx = object : ContextWrapper(app) {
            override fun getSystemService(name: String): Any? =
                if (name == Context.CAMERA_SERVICE) null else super.getSystemService(name)
        }
        assertTrue(engine.enumerateCameraDevicesSafely(nullServiceCtx).isEmpty())

        val throwingServiceCtx = object : ContextWrapper(app) {
            override fun getSystemService(name: String): Any? =
                if (name == Context.CAMERA_SERVICE) throw SecurityException("denied") else super.getSystemService(name)
        }
        assertTrue(engine.enumerateCameraDevicesSafely(throwingServiceCtx).isEmpty())

        val cm = app.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val shadowCm = Shadows.shadowOf(cm)
        val backNoLens = org.robolectric.shadows.ShadowCameraCharacteristics.newCameraCharacteristics()
        val front = org.robolectric.shadows.ShadowCameraCharacteristics.newCameraCharacteristics()
        Shadows.shadowOf(front).set(CameraCharacteristics.LENS_FACING, CameraCharacteristics.LENS_FACING_FRONT)
        shadowCm.addCamera("cam_back", backNoLens)
        shadowCm.addCamera("cam_front", front)

        val devices = engine.enumerateCameraDevicesSafely(app)
        val byId = devices.associateBy { it.name }
        assertTrue(byId.containsKey("cam_back"))
        assertTrue(byId.containsKey("cam_front"))
        val backJson = org.json.JSONObject(byId.getValue("cam_back").metadata)
        assertEquals("cam_back", backJson.getString("id"))
        assertFalse(backJson.getBoolean("is_front"))
        val frontJson = org.json.JSONObject(byId.getValue("cam_front").metadata)
        assertEquals("cam_front", frontJson.getString("id"))
        assertTrue(frontJson.getBoolean("is_front"))
    }

    @Test
    fun sendSignalingDataIgnoresEmptyPacketAndQueryTransportReturnsNullBeforeConnect() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val engine = NtgCallsVoipEngine(app, CallAudioRouter(app))

        engine.sendSignalingData(960L, ByteArray(0))
        assertNull(engine.queryCallTransportSummary(960L))
        // Shared EGL guard must return a Result cleanly without throwing uncaught exceptions.
        assertNotNull(NtgCallsEglGuard.ensureSharedEglContext(app))
    }

    @Test
    fun isValidI420FrameRejectsOverflowOversizedAndTruncatedDimensions() {
        assertTrue(NtgCallsVoipEngine.isValidI420Frame(1280, 720, 1280 * 720 * 3 / 2))
        // Odd dimensions: 3*3 + 2*(2*2) = 17 bytes
        assertTrue(NtgCallsVoipEngine.isValidI420Frame(3, 3, 17))
        assertFalse(NtgCallsVoipEngine.isValidI420Frame(3, 3, 16))
        assertFalse(NtgCallsVoipEngine.isValidI420Frame(0, 720, 1024))
        assertFalse(NtgCallsVoipEngine.isValidI420Frame(1280, -1, 1024))
        assertFalse(NtgCallsVoipEngine.isValidI420Frame(4, 4, 0))
        // 32-bit Int overflow cases that would otherwise wrap negative and bypass buffer checks
        assertFalse(NtgCallsVoipEngine.isValidI420Frame(50_000, 50_000, 1024))
        assertFalse(NtgCallsVoipEngine.isValidI420Frame(Int.MAX_VALUE, 2, 1024))
        assertFalse(NtgCallsVoipEngine.isValidI420Frame(Int.MAX_VALUE, Int.MAX_VALUE, Int.MAX_VALUE))
        // Exceeds MAX_VIDEO_DIMENSION
        assertFalse(NtgCallsVoipEngine.isValidI420Frame(20_000, 20_000, Int.MAX_VALUE))
    }

    @Test
    fun shouldDispatchFramesFiltersMismatchedCallIdAndNonVideoDevices() {
        assertTrue(NtgCallsVoipEngine.shouldDispatchFrames(100L, 100L, StreamMode.PLAYBACK, StreamDevice.CAMERA))
        assertTrue(NtgCallsVoipEngine.shouldDispatchFrames(100L, 100L, StreamMode.CAPTURE, StreamDevice.SCREEN))
        assertFalse(NtgCallsVoipEngine.shouldDispatchFrames(100L, 99L, StreamMode.PLAYBACK, StreamDevice.CAMERA))
        assertFalse(NtgCallsVoipEngine.shouldDispatchFrames(null, 100L, StreamMode.PLAYBACK, StreamDevice.CAMERA))
        assertFalse(NtgCallsVoipEngine.shouldDispatchFrames(100L, 100L, null, StreamDevice.CAMERA))
        assertFalse(NtgCallsVoipEngine.shouldDispatchFrames(100L, 100L, StreamMode.PLAYBACK, null))
        assertFalse(NtgCallsVoipEngine.shouldDispatchFrames(100L, 100L, StreamMode.PLAYBACK, StreamDevice.MICROPHONE))
        assertFalse(NtgCallsVoipEngine.shouldDispatchFrames(100L, 100L, StreamMode.PLAYBACK, StreamDevice.SPEAKER))
    }

    @Test
    fun ensureSharedEglContextHandlesNullApplicationContextWithoutThrowing() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val wrapperWithNullAppContext = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context? = null
        }
        val result = NtgCallsEglGuard.ensureSharedEglContext(wrapperWithNullAppContext)
        assertNotNull(result)
    }
}
