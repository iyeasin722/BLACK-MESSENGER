package com.example

import android.Manifest
import android.app.Application
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import com.example.core.model.ThemePreference
import com.example.tdlib.ActiveCallUi
import com.example.tdlib.TelegramCallPhase
import com.example.ui.calls.ActiveCallOverlay
import com.example.ui.calls.incomingRingTiltDeg
import com.example.ui.calls.incomingRingWaveAlpha
import com.example.ui.theme.BlackMessengerTheme
import com.example.voip.CallAudioOutputRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ActiveCallOverlayUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun incomingCallDisplaysAvatarAndSwipeControlsAndHandlesDeclineAndAccept() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)

        var acceptedCallId: Int? = null
        var declinedCount = 0

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                ActiveCallOverlay(
                    call = ActiveCallUi(
                        callId = 512,
                        peerUserId = 9001L,
                        peerName = "Amina Rahman",
                        isOutgoing = false,
                        isVideo = false,
                        phase = TelegramCallPhase.RINGING_INCOMING
                    ),
                    onAccept = { acceptedCallId = it },
                    onEndOrDecline = { declinedCount++ },
                    onToggleMute = {},
                    onToggleSpeaker = {},
                    onToggleCamera = {},
                    onSwitchCamera = {},
                    onAttachVideoSinks = { _, _ -> },
                    onSubmitRating = { _, _, _ -> },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("active_call_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("call_peer_avatar").assertIsDisplayed()
        composeRule.onNodeWithTag("call_peer_name").assertTextContains("Amina Rahman")
        composeRule.onNodeWithTag("call_status_timer").assertTextContains("Incoming Telegram Voice Call")
        composeRule.onNodeWithTag("call_incoming_slider").assertIsDisplayed()

        composeRule.onNodeWithTag("call_accept_btn").performClick()
        assertEquals(512, acceptedCallId)

        composeRule.onNodeWithTag("call_decline_btn").performClick()
        assertEquals(1, declinedCount)
    }

    @Test
    fun ongoingCallDisplaysTimerControlsAndEndCallSliderRespondsToSwipeAndTap() {
        var muteClicks = 0
        var speakerClicks = 0
        var endCalls = 0

        val startedMs = System.currentTimeMillis() - 65_000L

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                ActiveCallOverlay(
                    call = ActiveCallUi(
                        callId = 777,
                        peerUserId = 404L,
                        peerName = "Yeasin Ali",
                        isOutgoing = true,
                        isVideo = false,
                        phase = TelegramCallPhase.ACTIVE,
                        emojis = listOf("🔥", "🚀", "🎧", "🛡"),
                        connectedAtEpochMs = startedMs
                    ),
                    onAccept = {},
                    onEndOrDecline = { endCalls++ },
                    onToggleMute = { muteClicks++ },
                    onToggleSpeaker = { speakerClicks++ },
                    onToggleCamera = {},
                    onSwitchCamera = {},
                    onAttachVideoSinks = { _, _ -> },
                    onSubmitRating = { _, _, _ -> },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("call_peer_avatar").assertIsDisplayed()
        composeRule.onNodeWithTag("call_peer_name").assertTextContains("Yeasin Ali")
        composeRule.onNodeWithTag("call_emoji_verification").assertIsDisplayed()
        composeRule.onNodeWithTag("call_status_timer").assertTextContains("01:0", substring = true)
        composeRule.onNodeWithTag("call_end_slider").assertIsDisplayed()
        composeRule.onNodeWithText("Slide to end call").assertIsDisplayed()

        composeRule.onNodeWithTag("call_mute_btn").performClick()
        composeRule.onNodeWithTag("call_speaker_btn").performClick()
        assertEquals(1, muteClicks)
        assertEquals(1, speakerClicks)

        // Short nudge snaps back without ending the call
        composeRule.onNodeWithTag("call_end_slider_thumb").performTouchInput {
            swipeRight(startX = centerX, endX = centerX + 20f)
        }
        composeRule.waitForIdle()
        assertEquals(0, endCalls)

        // Full drag across >= 70% of the track triggers hangup
        val sliderBounds = composeRule.onNodeWithTag("call_end_slider").fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithTag("call_end_slider_thumb").performTouchInput {
            swipeRight(startX = centerX, endX = centerX + sliderBounds.width)
        }
        composeRule.waitForIdle()
        assertTrue("Expected swipe right on end-call slider to end call", endCalls >= 1)
    }

    @Test
    fun activeCallEndButtonFallbackTriggersHangup() {
        var endCalls = 0

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                ActiveCallOverlay(
                    call = ActiveCallUi(
                        callId = 808,
                        peerUserId = 404L,
                        peerName = "Nadia Islam",
                        isOutgoing = true,
                        isVideo = false,
                        phase = TelegramCallPhase.DIALING,
                        statusSubtitle = "Ringing..."
                    ),
                    onAccept = {},
                    onEndOrDecline = { endCalls++ },
                    onToggleMute = {},
                    onToggleSpeaker = {},
                    onToggleCamera = {},
                    onSwitchCamera = {},
                    onAttachVideoSinks = { _, _ -> },
                    onSubmitRating = { _, _, _ -> },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("call_status_timer").assertTextContains("Ringing...")
        composeRule.onNodeWithTag("call_end_btn").performClick()
        assertEquals(1, endCalls)
    }

    @Test
    fun endedCallDisplaysRatingCardAndSubmitsRating() {
        var submittedRating: Triple<Int, Int, String>? = null

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                ActiveCallOverlay(
                    call = ActiveCallUi(
                        callId = 909,
                        peerUserId = 404L,
                        peerName = "Tariq Hasan",
                        isOutgoing = true,
                        isVideo = false,
                        phase = TelegramCallPhase.ENDED,
                        discardNeedRating = true
                    ),
                    onAccept = {},
                    onEndOrDecline = {},
                    onToggleMute = {},
                    onToggleSpeaker = {},
                    onToggleCamera = {},
                    onSwitchCamera = {},
                    onAttachVideoSinks = { _, _ -> },
                    onSubmitRating = { callId, rating, comment ->
                        submittedRating = Triple(callId, rating, comment)
                    },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithText("Call Ended").assertIsDisplayed()
        composeRule.onNodeWithTag("call_rate_star_4").performClick()
        composeRule.onNodeWithTag("call_rating_submit_btn").performClick()
        assertEquals(Triple(909, 4, ""), submittedRating)
    }

    private fun permissionResultOwner(results: Map<String, Boolean>): ActivityResultRegistryOwner {
        val registry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?
            ) {
                @Suppress("UNCHECKED_CAST")
                dispatchResult(requestCode, results as O)
            }
        }
        return object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = registry
        }
    }

    @Test
    fun incomingVideoCallWithCameraDeniedAndMicGrantedFallsBackToVoiceOnly() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowApp = Shadows.shadowOf(app)
        shadowApp.grantPermissions(Manifest.permission.RECORD_AUDIO)
        shadowApp.denyPermissions(Manifest.permission.CAMERA)

        var fullAcceptCount = 0
        var voiceOnlyAcceptId: Int? = null
        val owner = permissionResultOwner(
            mapOf(
                Manifest.permission.RECORD_AUDIO to true,
                Manifest.permission.CAMERA to false
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                    ActiveCallOverlay(
                        call = ActiveCallUi(
                            callId = 612,
                            peerUserId = 9001L,
                            peerName = "Amina Rahman",
                            isOutgoing = false,
                            isVideo = true,
                            phase = TelegramCallPhase.RINGING_INCOMING
                        ),
                        onAccept = { fullAcceptCount++ },
                        onAcceptVoiceOnly = { voiceOnlyAcceptId = it },
                        onEndOrDecline = {},
                        onToggleMute = {},
                        onToggleSpeaker = {},
                        onToggleCamera = {},
                        onSwitchCamera = {},
                        onAttachVideoSinks = { _, _ -> },
                        onSubmitRating = { _, _, _ -> },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("call_accept_btn").performClick()
        composeRule.waitForIdle()
        assertEquals(0, fullAcceptCount)
        assertEquals(612, voiceOnlyAcceptId)
    }

    @Test
    fun incomingCallWithoutMicrophonePermissionDoesNotAccept() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)

        var acceptCount = 0
        val owner = permissionResultOwner(
            mapOf(
                Manifest.permission.RECORD_AUDIO to false,
                Manifest.permission.CAMERA to false
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                    ActiveCallOverlay(
                        call = ActiveCallUi(
                            callId = 613,
                            peerUserId = 9001L,
                            peerName = "Amina Rahman",
                            isOutgoing = false,
                            isVideo = false,
                            phase = TelegramCallPhase.RINGING_INCOMING
                        ),
                        onAccept = { acceptCount++ },
                        onAcceptVoiceOnly = { acceptCount++ },
                        onEndOrDecline = {},
                        onToggleMute = {},
                        onToggleSpeaker = {},
                        onToggleCamera = {},
                        onSwitchCamera = {},
                        onAttachVideoSinks = { _, _ -> },
                        onSubmitRating = { _, _, _ -> },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("call_accept_btn").performClick()
        composeRule.waitForIdle()
        assertEquals(0, acceptCount)
    }

    @Test
    fun activeCallDisplaysBluetoothAudioRouteLabel() {
        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                ActiveCallOverlay(
                    call = ActiveCallUi(
                        callId = 614,
                        peerUserId = 9001L,
                        peerName = "Amina Rahman",
                        isOutgoing = true,
                        isVideo = false,
                        phase = TelegramCallPhase.ACTIVE,
                        isSpeakerOn = false,
                        audioRoute = CallAudioOutputRoute.BLUETOOTH,
                        connectedAtEpochMs = System.currentTimeMillis() - 5_000L
                    ),
                    onAccept = {},
                    onEndOrDecline = {},
                    onToggleMute = {},
                    onToggleSpeaker = {},
                    onToggleCamera = {},
                    onSwitchCamera = {},
                    onAttachVideoSinks = { _, _ -> },
                    onSubmitRating = { _, _, _ -> },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("call_speaker_btn").assertIsDisplayed()
        composeRule.onNodeWithText("Bluetooth").assertIsDisplayed()
    }

    @Test
    fun incomingRingingDisplaysPulseRingsAndAcceptHaloWithoutKeyExchangeRing() {
        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                ActiveCallOverlay(
                    call = ActiveCallUi(
                        callId = 615,
                        peerUserId = 9002L,
                        peerName = "Farhana Akter",
                        isOutgoing = false,
                        isVideo = false,
                        phase = TelegramCallPhase.RINGING_INCOMING
                    ),
                    onAccept = {},
                    onEndOrDecline = {},
                    onToggleMute = {},
                    onToggleSpeaker = {},
                    onToggleCamera = {},
                    onSwitchCamera = {},
                    onAttachVideoSinks = { _, _ -> },
                    onSubmitRating = { _, _, _ -> },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("call_ringing_pulse_rings").assertIsDisplayed()
        composeRule.onNodeWithTag("call_accept_pulse_halo").assertIsDisplayed()
        composeRule.onNodeWithTag("call_encryption_badge").assertTextContains("TELEGRAM E2E VOIP")
        composeRule.onNodeWithTag("call_key_exchange_ring").assertDoesNotExist()
        composeRule.onNodeWithTag("call_key_exchange_badge").assertDoesNotExist()
    }

    @Test
    fun exchangingKeysDisplaysOrbitalRingBadgeAndStatusWithoutRingingPulse() {
        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                ActiveCallOverlay(
                    call = ActiveCallUi(
                        callId = 616,
                        peerUserId = 9003L,
                        peerName = "Rafiq Ahmed",
                        isOutgoing = false,
                        isVideo = false,
                        phase = TelegramCallPhase.EXCHANGING_KEYS
                    ),
                    onAccept = {},
                    onEndOrDecline = {},
                    onToggleMute = {},
                    onToggleSpeaker = {},
                    onToggleCamera = {},
                    onSwitchCamera = {},
                    onAttachVideoSinks = { _, _ -> },
                    onSubmitRating = { _, _, _ -> },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("call_key_exchange_ring").assertIsDisplayed()
        composeRule.onNodeWithTag("call_key_exchange_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("call_encryption_badge").assertTextContains("EXCHANGING KEYS")
        composeRule.onNodeWithTag("call_status_timer").assertTextContains("Exchanging encryption keys...")
        composeRule.onNodeWithTag("call_ringing_pulse_rings").assertDoesNotExist()
    }

    @Test
    fun callPhaseTransitionFromRingingToKeyExchangeToActiveUpdatesRingsAndRevealsEmojis() {
        var callState by mutableStateOf(
            ActiveCallUi(
                callId = 617,
                peerUserId = 9004L,
                peerName = "Sadia Noor",
                isOutgoing = false,
                isVideo = false,
                phase = TelegramCallPhase.RINGING_INCOMING
            )
        )

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                ActiveCallOverlay(
                    call = callState,
                    onAccept = {},
                    onEndOrDecline = {},
                    onToggleMute = {},
                    onToggleSpeaker = {},
                    onToggleCamera = {},
                    onSwitchCamera = {},
                    onAttachVideoSinks = { _, _ -> },
                    onSubmitRating = { _, _, _ -> },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("call_ringing_pulse_rings").assertIsDisplayed()
        composeRule.onNodeWithTag("call_emoji_verification").assertDoesNotExist()

        // Transition: RINGING_INCOMING -> EXCHANGING_KEYS
        composeRule.runOnIdle {
            callState = callState.copy(phase = TelegramCallPhase.EXCHANGING_KEYS)
        }
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("call_key_exchange_ring").assertIsDisplayed()
        composeRule.onNodeWithTag("call_key_exchange_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("call_ringing_pulse_rings").assertDoesNotExist()
        composeRule.onNodeWithTag("call_end_slider").assertIsDisplayed()

        // Transition: EXCHANGING_KEYS -> ACTIVE with 4 verification emojis
        composeRule.runOnIdle {
            callState = callState.copy(
                phase = TelegramCallPhase.ACTIVE,
                emojis = listOf("🔥", "🚀", "🎧", "🛡"),
                connectedAtEpochMs = System.currentTimeMillis()
            )
        }
        composeRule.mainClock.advanceTimeBy(700L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("call_emoji_verification").assertIsDisplayed()
        composeRule.onNodeWithTag("call_key_exchange_ring").assertDoesNotExist()
        composeRule.onNodeWithTag("call_key_exchange_badge").assertDoesNotExist()
        composeRule.onNodeWithTag("call_encryption_badge").assertTextContains("TELEGRAM E2E VOIP")
    }

    @Test
    fun ringAnimationMathHelpersFadeSmoothlyAndRestBetweenBursts() {
        assertEquals(0f, incomingRingWaveAlpha(0f), 0.0001f)
        assertEquals(0f, incomingRingWaveAlpha(1f), 0.0001f)
        val peak = incomingRingWaveAlpha(0.14f)
        assertTrue("Expected positive peak wave alpha, got $peak", peak > 0.35f)
        assertTrue(
            "Expected wave alpha to decay monotonically after peak",
            incomingRingWaveAlpha(0.35f) > incomingRingWaveAlpha(0.70f)
        )

        val midBurstSamples = listOf(0.08f, 0.16f, 0.24f, 0.32f).map { incomingRingTiltDeg(it) }
        assertTrue(
            "Expected non-zero handset ring tilt during active burst",
            midBurstSamples.any { kotlin.math.abs(it) > 2f }
        )
        assertEquals(0f, incomingRingTiltDeg(0.55f), 0.0001f)
        assertEquals(0f, incomingRingTiltDeg(0.95f), 0.0001f)
    }
}
