package com.example.voip

import android.content.Context
import android.os.SystemClock
import com.example.tdlib.ActiveCallUi
import com.example.tdlib.TelegramCallPhase
import com.example.tdlib.TelegramRepository
import com.example.tdlib.VoiceAudioHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Observes TelegramRepository.activeCall at the application scope and coordinates:
 * - Voice-note pause/cancel safety when calls start
 * - Incoming CallStyle notifications (never starting mic FGS before acceptance/permissions)
 * - Eligible ongoing call foreground service start/update/stop deduplication
 * - Safe handling of microphone/camera permission revocation and background-start restrictions
 */
@Singleton
class TelegramCallCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val telegramRepository: TelegramRepository,
    private val notificationHelper: TelegramCallNotificationHelper,
    private val voiceAudioHelper: VoiceAudioHelper
) {
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate + kotlinx.coroutines.CoroutineExceptionHandler { _, _ -> }
    )
    private var collectorJob: Job? = null

    private var serviceStartedForCallId: Int? = null
    private var lastServiceStartRequestMs: Long = 0L
    private var lastNotificationState: CoordinatorKey? = null

    private data class CoordinatorKey(
        val callId: Int,
        val phase: TelegramCallPhase,
        val isMicMuted: Boolean,
        val isSpeakerOn: Boolean,
        val isCameraEnabled: Boolean,
        val connectedAtEpochMs: Long?,
        val isVoiceOnlyFallback: Boolean,
        val statusSubtitle: String,
        val isReconnecting: Boolean,
        val audioRoute: CallAudioOutputRoute
    )

    fun start() {
        if (collectorJob?.isActive == true) return
        runCatching { notificationHelper.ensureCallChannels() }
        collectorJob = scope.launch {
            telegramRepository.activeCall.collectLatest { call ->
                runCatching { syncCallState(call) }
            }
        }
    }

    fun syncCallState(call: ActiveCallUi?) {
        if (call == null ||
            call.phase == TelegramCallPhase.ENDED ||
            call.phase == TelegramCallPhase.ERROR
        ) {
            if (serviceStartedForCallId != null || TelegramCallForegroundService.isServiceActive) {
                TelegramCallForegroundService.stop(context)
                serviceStartedForCallId = null
                lastServiceStartRequestMs = 0L
            }
            if (lastNotificationState != null) {
                notificationHelper.cancelCallNotification()
                lastNotificationState = null
            }
            return
        }

        // Keep voice-note recording/playback from colliding with Telegram VoIP mic/audio focus.
        runCatching { voiceAudioHelper.stopAllForVoipCall() }

        if (call.phase == TelegramCallPhase.RINGING_INCOMING) {
            if (serviceStartedForCallId != null) {
                TelegramCallForegroundService.stop(context)
                serviceStartedForCallId = null
            }
            val key = keyFor(call)
            if (lastNotificationState != key) {
                runCatching {
                    val incomingNotification = notificationHelper.buildIncomingCallNotification(call)
                    notificationHelper.postNotificationIfPermitted(incomingNotification)
                }
                lastNotificationState = key
            }
            return
        }

        // Eligible outgoing / connecting / active call
        if (!CallPermissionsHelper.hasMicrophonePermission(context)) {
            if (serviceStartedForCallId != null) {
                TelegramCallForegroundService.stop(context)
                serviceStartedForCallId = null
            }
            notificationHelper.cancelCallNotification()
            lastNotificationState = null
            scope.launch {
                runCatching { telegramRepository.handleMicrophonePermissionRevoked() }
            }
            return
        }

        var effectiveCall = call
        if (effectiveCall.isCameraEnabled && !CallPermissionsHelper.hasCameraPermission(context)) {
            runCatching { telegramRepository.fallbackToVoiceOnlyIfCameraDenied() }
            effectiveCall = effectiveCall.copy(isCameraEnabled = false, isVoiceOnlyFallback = true)
        }

        val key = keyFor(effectiveCall)
        if (serviceStartedForCallId == effectiveCall.callId) {
            if (lastNotificationState == key) {
                return
            }
            if (!TelegramCallForegroundService.isServiceActive &&
                (SystemClock.elapsedRealtime() - lastServiceStartRequestMs) < IN_FLIGHT_START_WINDOW_MS
            ) {
                // Service start is already queued; it will read the latest activeCall state and
                // observe subsequent updates once created without stacking another FGS timer.
                lastNotificationState = key
                return
            }
        }

        val startResult = TelegramCallForegroundService.startOrUpdate(context)
        if (startResult.isSuccess) {
            serviceStartedForCallId = effectiveCall.callId
            lastServiceStartRequestMs = SystemClock.elapsedRealtime()
            lastNotificationState = key
        } else {
            // Android 12+ Background FGS restriction fallback: keep CallStyle notification visible cleanly.
            runCatching {
                val fallbackNotif = notificationHelper.buildOngoingCallNotification(effectiveCall)
                notificationHelper.postNotificationIfPermitted(fallbackNotif)
            }
            lastNotificationState = key
        }
    }

    private fun keyFor(call: ActiveCallUi) = CoordinatorKey(
        callId = call.callId,
        phase = call.phase,
        isMicMuted = call.isMicMuted,
        isSpeakerOn = call.isSpeakerOn,
        isCameraEnabled = call.isCameraEnabled,
        connectedAtEpochMs = call.connectedAtEpochMs,
        isVoiceOnlyFallback = call.isVoiceOnlyFallback,
        statusSubtitle = call.statusSubtitle,
        isReconnecting = call.isReconnecting,
        audioRoute = call.audioRoute
    )

    companion object {
        private const val IN_FLIGHT_START_WINDOW_MS = 3_000L
    }
}
