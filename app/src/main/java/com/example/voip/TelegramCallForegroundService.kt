package com.example.voip

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.tdlib.ActiveCallUi
import com.example.tdlib.TelegramCallPhase
import com.example.tdlib.TelegramRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Android Foreground Service maintaining background execution for eligible active Telegram calls
 * with dynamic microphone/camera foreground service types and CallStyle notifications.
 */
@AndroidEntryPoint
class TelegramCallForegroundService : Service() {

    @Inject
    lateinit var telegramRepository: TelegramRepository

    @Inject
    lateinit var notificationHelper: TelegramCallNotificationHelper

    internal var repositoryOverrideForTest: TelegramRepository? = null

    private val activeRepository: TelegramRepository
        get() = repositoryOverrideForTest ?: telegramRepository

    private val serviceScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate + kotlinx.coroutines.CoroutineExceptionHandler { _, _ -> }
    )
    private var observationJob: Job? = null
    private var lastSyncedSignature: SyncSignature? = null
    private var isPromotedForeground: Boolean = false

    private data class SyncSignature(
        val callId: Int,
        val phase: TelegramCallPhase,
        val isMicMuted: Boolean,
        val isSpeakerOn: Boolean,
        val isCameraEnabled: Boolean,
        val connectedAtEpochMs: Long?,
        val fgsTypes: Int,
        val voiceOnlyFallback: Boolean,
        val statusSubtitle: String,
        val isReconnecting: Boolean,
        val audioRoute: CallAudioOutputRoute
    )

    override fun onCreate() {
        super.onCreate()
        isServiceActive = true
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val repo = activeRepository
        val startedViaForeground = intent?.getBooleanExtra(EXTRA_STARTED_FOREGROUND, true) ?: true
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                if (startedViaForeground) ensureTransientForegroundIfNeeded()
                stopServiceCleanly()
                return START_NOT_STICKY
            }
            TelegramCallNotificationHelper.ACTION_END_CALL,
            TelegramCallNotificationHelper.ACTION_DECLINE_CALL -> {
                if (startedViaForeground) ensureTransientForegroundIfNeeded()
                serviceScope.launch {
                    runCatching { repo.endOrDeclineCall() }
                    stopServiceCleanly()
                }
                return START_NOT_STICKY
            }
            TelegramCallNotificationHelper.ACTION_TOGGLE_MUTE -> {
                runCatching { repo.toggleCallMute() }
            }
            TelegramCallNotificationHelper.ACTION_TOGGLE_SPEAKER -> {
                runCatching { repo.toggleCallSpeaker() }
            }
        }

        val current = repo.activeCall.value
        if (!isEligibleForegroundCall(current)) {
            if (startedViaForeground) ensureTransientForegroundIfNeeded()
            stopServiceCleanly()
            return START_NOT_STICKY
        }

        if (!promoteOrUpdateForeground(current!!, repo)) {
            if (startedViaForeground) ensureTransientForegroundIfNeeded()
            stopServiceCleanly(
                cancelNotification = !CallPermissionsHelper.hasMicrophonePermission(this)
            )
            return START_NOT_STICKY
        }

        ensureActiveCallObserver(repo)
        return START_NOT_STICKY
    }

    private fun ensureActiveCallObserver(repo: TelegramRepository) {
        if (observationJob?.isActive == true) return
        observationJob = serviceScope.launch {
            repo.activeCall.collectLatest { call ->
                if (!isEligibleForegroundCall(call)) {
                    stopServiceCleanly()
                } else {
                    promoteOrUpdateForeground(call!!, repo)
                }
            }
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopServiceCleanly()
    }

    override fun onDestroy() {
        isServiceActive = false
        isPromotedForeground = false
        lastSyncedSignature = null
        observationJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun promoteOrUpdateForeground(call: ActiveCallUi, repo: TelegramRepository): Boolean {
        if (!CallPermissionsHelper.hasMicrophonePermission(this)) {
            notificationHelper.cancelCallNotification()
            return false
        }

        var effectiveCall = call
        val cameraGranted = CallPermissionsHelper.hasCameraPermission(this)
        if (effectiveCall.isCameraEnabled && !cameraGranted) {
            repo.fallbackToVoiceOnlyIfCameraDenied()
            effectiveCall = effectiveCall.copy(isCameraEnabled = false, isVoiceOnlyFallback = true)
        }

        val fgsTypes = CallPermissionsHelper.computeForegroundServiceTypes(
            context = this,
            isCameraEnabled = effectiveCall.isCameraEnabled
        )
        val signature = SyncSignature(
            callId = effectiveCall.callId,
            phase = effectiveCall.phase,
            isMicMuted = effectiveCall.isMicMuted,
            isSpeakerOn = effectiveCall.isSpeakerOn,
            isCameraEnabled = effectiveCall.isCameraEnabled,
            connectedAtEpochMs = effectiveCall.connectedAtEpochMs,
            fgsTypes = fgsTypes,
            voiceOnlyFallback = effectiveCall.isVoiceOnlyFallback,
            statusSubtitle = effectiveCall.statusSubtitle,
            isReconnecting = effectiveCall.isReconnecting,
            audioRoute = effectiveCall.audioRoute
        )
        if (isPromotedForeground && lastSyncedSignature == signature) {
            return true
        }

        val notification = runCatching {
            notificationHelper.buildOngoingCallNotification(effectiveCall)
        }.getOrElse {
            return false
        }

        return try {
            ServiceCompat.startForeground(
                this,
                TelegramCallNotificationHelper.CALL_NOTIFICATION_ID,
                notification,
                fgsTypes
            )
            isPromotedForeground = true
            lastSyncedSignature = signature
            true
        } catch (_: SecurityException) {
            // Android 14+ may deny FOREGROUND_SERVICE_TYPE_CAMERA when promoted from background.
            // Retry with microphone-only FGS and notify the repository of voice-only fallback.
            if ((fgsTypes and ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA) != 0) {
                repo.fallbackToVoiceOnlyIfCameraDenied()
                val voiceOnlyCall = effectiveCall.copy(isCameraEnabled = false, isVoiceOnlyFallback = true)
                val micOnlyTypes = CallPermissionsHelper.computeForegroundServiceTypes(
                    context = this,
                    isCameraEnabled = false
                )
                val voiceOnlyNotification = runCatching {
                    notificationHelper.buildOngoingCallNotification(voiceOnlyCall)
                }.getOrElse {
                    return false
                }
                try {
                    ServiceCompat.startForeground(
                        this,
                        TelegramCallNotificationHelper.CALL_NOTIFICATION_ID,
                        voiceOnlyNotification,
                        micOnlyTypes
                    )
                    isPromotedForeground = true
                    lastSyncedSignature = signature.copy(
                        isCameraEnabled = false,
                        fgsTypes = micOnlyTypes,
                        voiceOnlyFallback = true
                    )
                    return true
                } catch (_: Throwable) {
                    notificationHelper.postNotificationIfPermitted(voiceOnlyNotification)
                    return false
                }
            }
            notificationHelper.postNotificationIfPermitted(notification)
            false
        } catch (e: Throwable) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                e is ForegroundServiceStartNotAllowedException
            ) {
                notificationHelper.postNotificationIfPermitted(notification)
                false
            } else {
                false
            }
        }
    }

    private fun ensureTransientForegroundIfNeeded() {
        if (!isPromotedForeground && CallPermissionsHelper.hasMicrophonePermission(this)) {
            val transientFgsTypes = CallPermissionsHelper.computeForegroundServiceTypes(
                context = this,
                isCameraEnabled = false
            )
            runCatching {
                ServiceCompat.startForeground(
                    this,
                    TelegramCallNotificationHelper.CALL_NOTIFICATION_ID,
                    notificationHelper.buildTransientStoppingNotification(),
                    transientFgsTypes
                )
                isPromotedForeground = true
            }
        }
    }

    private fun stopServiceCleanly(cancelNotification: Boolean = true) {
        isServiceActive = false
        isPromotedForeground = false
        lastSyncedSignature = null
        runCatching {
            val flags = if (cancelNotification) {
                ServiceCompat.STOP_FOREGROUND_REMOVE
            } else {
                ServiceCompat.STOP_FOREGROUND_DETACH
            }
            ServiceCompat.stopForeground(this, flags)
        }
        if (cancelNotification) {
            notificationHelper.cancelCallNotification()
        }
        stopSelf()
    }

    companion object {
        const val ACTION_SYNC_CALL = "com.example.voip.service.ACTION_SYNC_CALL"
        const val ACTION_STOP_SERVICE = "com.example.voip.service.ACTION_STOP_SERVICE"
        const val EXTRA_STARTED_FOREGROUND = "com.example.voip.service.EXTRA_STARTED_FOREGROUND"

        @Volatile
        internal var isServiceActive: Boolean = false

        fun isEligibleForegroundCall(call: ActiveCallUi?): Boolean {
            if (call == null) return false
            return when (call.phase) {
                TelegramCallPhase.DIALING,
                TelegramCallPhase.EXCHANGING_KEYS,
                TelegramCallPhase.CONNECTING,
                TelegramCallPhase.ACTIVE -> true
                TelegramCallPhase.RINGING_INCOMING,
                TelegramCallPhase.ENDED,
                TelegramCallPhase.ERROR -> false
            }
        }

        fun startOrUpdate(context: Context): Result<Unit> {
            val alreadyActive = isServiceActive
            val intent = Intent(context, TelegramCallForegroundService::class.java).apply {
                action = ACTION_SYNC_CALL
                putExtra(EXTRA_STARTED_FOREGROUND, !alreadyActive)
            }
            if (alreadyActive) {
                val updateResult = runCatching {
                    context.startService(intent)
                    Unit
                }
                if (updateResult.isSuccess) return updateResult
                isServiceActive = false
                intent.putExtra(EXTRA_STARTED_FOREGROUND, true)
            }
            return runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, TelegramCallForegroundService::class.java))
            }
        }
    }
}
