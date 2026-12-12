package com.example.calls

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import com.example.MainActivity
import com.example.R
import com.example.tdlib.ActiveCallUi
import com.example.tdlib.TelegramCallPhase
import com.example.tdlib.TelegramRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

interface TelegramCallServiceController {
    fun start(call: ActiveCallUi)
    fun showIncoming(call: ActiveCallUi)
    fun cancelIncoming(callId: Int)
    fun stop(callId: Int)
}

@Singleton
class AndroidTelegramCallServiceController @Inject constructor(
    @ApplicationContext private val context: Context
) : TelegramCallServiceController {
    override fun start(call: ActiveCallUi) {
        val intent = Intent(context, TelegramCallForegroundService::class.java)
            .setAction(TelegramCallForegroundService.ACTION_START)
            .putExtra(TelegramCallForegroundService.EXTRA_CALL_ID, call.callId)
            .putExtra(TelegramCallForegroundService.EXTRA_PEER_NAME, call.peerName)
            .putExtra(TelegramCallForegroundService.EXTRA_IS_VIDEO, call.isVideo)
        runCatching { ContextCompat.startForegroundService(context, intent) }
    }

    override fun showIncoming(call: ActiveCallUi) {
        TelegramCallNotifications.showIncoming(context, call)
    }

    override fun cancelIncoming(callId: Int) {
        NotificationManagerCompat.from(context).cancel(TelegramCallNotifications.incomingId(callId))
    }

    override fun stop(callId: Int) {
        val intent = Intent(context, TelegramCallForegroundService::class.java)
            .setAction(TelegramCallForegroundService.ACTION_STOP)
            .putExtra(TelegramCallForegroundService.EXTRA_CALL_ID, callId)
        runCatching { context.startService(intent) }
        cancelIncoming(callId)
    }
}

object NoOpTelegramCallServiceController : TelegramCallServiceController {
    override fun start(call: ActiveCallUi) = Unit
    override fun showIncoming(call: ActiveCallUi) = Unit
    override fun cancelIncoming(callId: Int) = Unit
    override fun stop(callId: Int) = Unit
}

internal object TelegramCallNotifications {
    const val INCOMING_CHANNEL_ID = "telegram_incoming_calls"
    const val ONGOING_CHANNEL_ID = "telegram_ongoing_calls"
    private const val INCOMING_BASE_ID = 42000
    const val ONGOING_ID = 42001

    fun incomingId(callId: Int): Int = INCOMING_BASE_ID + (callId and 0x0FFF)

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                INCOMING_CHANNEL_ID,
                "Incoming Telegram calls",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Incoming Telegram voice and video calls"
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                ONGOING_CHANNEL_ID,
                "Ongoing Telegram calls",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Controls for active Telegram calls"
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
    }

    fun showIncoming(context: Context, call: ActiveCallUi) {
        ensureChannels(context)
        val accept = PendingIntent.getActivity(
            context,
            call.callId * 10 + 1,
            Intent(context, MainActivity::class.java)
                .setAction(TelegramCallForegroundService.ACTION_ACCEPT)
                .putExtra(TelegramCallForegroundService.EXTRA_CALL_ID, call.callId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val decline = actionPendingIntent(context, call.callId, TelegramCallForegroundService.ACTION_DECLINE, 2)
        val person = Person.Builder().setName(call.peerName).setImportant(true).build()
        val notification = NotificationCompat.Builder(context, INCOMING_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(if (call.isVideo) "Incoming video call" else "Incoming Telegram call")
            .setContentText(call.peerName)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(accept)
            .setStyle(NotificationCompat.CallStyle.forIncomingCall(person, decline, accept).setIsVideo(call.isVideo))
            .apply {
                if (Build.VERSION.SDK_INT < 34 ||
                    runCatching { context.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() == true }.getOrDefault(false)
                ) setFullScreenIntent(accept, true)
            }
            .build()
        if (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            NotificationManagerCompat.from(context).notify(incomingId(call.callId), notification)
        }
    }

    fun ongoing(context: Context, call: ActiveCallUi): Notification {
        ensureChannels(context)
        val person = Person.Builder().setName(call.peerName).setImportant(true).build()
        val hangUp = actionPendingIntent(context, call.callId, TelegramCallForegroundService.ACTION_END, 3)
        val mute = actionPendingIntent(context, call.callId, TelegramCallForegroundService.ACTION_MUTE, 4)
        val speaker = actionPendingIntent(context, call.callId, TelegramCallForegroundService.ACTION_SPEAKER, 5)
        return NotificationCompat.Builder(context, ONGOING_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(if (call.isVideo) "Telegram video call" else "Telegram voice call")
            .setContentText(call.peerName + " • " + call.statusSubtitle)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    call.callId * 10 + 6,
                    Intent(context, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .addAction(0, if (call.isMicMuted) "Unmute" else "Mute", mute)
            .addAction(0, if (call.isSpeakerOn) "Earpiece" else "Speaker", speaker)
            .setStyle(NotificationCompat.CallStyle.forOngoingCall(person, hangUp).setIsVideo(call.isVideo))
            .build()
    }

    private fun actionPendingIntent(context: Context, callId: Int, action: String, requestOffset: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            callId * 10 + requestOffset,
            Intent(context, TelegramCallNotificationActionReceiver::class.java)
                .setAction(action)
                .putExtra(TelegramCallForegroundService.EXTRA_CALL_ID, callId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}

@AndroidEntryPoint
class TelegramCallForegroundService : Service() {
    @Inject lateinit var telegramRepository: TelegramRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var currentCallId: Int = -1

    override fun onCreate() {
        super.onCreate()
        TelegramCallNotifications.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                currentCallId = intent.getIntExtra(EXTRA_CALL_ID, -1)
                val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (!hasMic) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val snapshot = telegramRepository.activeCall.value
                val fallback = snapshot ?: ActiveCallUi(
                    callId = currentCallId,
                    peerUserId = 0L,
                    peerName = intent.getStringExtra(EXTRA_PEER_NAME).orEmpty().ifBlank { "Telegram call" },
                    isOutgoing = true,
                    isVideo = intent.getBooleanExtra(EXTRA_IS_VIDEO, false),
                    phase = TelegramCallPhase.CONNECTING,
                    statusSubtitle = "Connecting"
                )
                promoteToForeground(fallback)
                observeCall()
            }
        }
        return START_NOT_STICKY
    }

    private fun observeCall() {
        serviceScope.launch {
            telegramRepository.activeCall.collect { call ->
                if (call == null || call.phase == TelegramCallPhase.ENDED || call.phase == TelegramCallPhase.ERROR) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    currentCallId = call.callId
                    promoteToForeground(call)
                }
            }
        }
    }

    private fun promoteToForeground(call: ActiveCallUi) {
        val notification = TelegramCallNotifications.ongoing(this, call)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            val hasCamera = call.isCameraEnabled &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            if (hasCamera && Build.VERSION.SDK_INT >= 30) {
                types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            }
            startForeground(TelegramCallNotifications.ONGOING_ID, notification, types)
        } else {
            startForeground(TelegramCallNotifications.ONGOING_ID, notification)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // A running Telegram call must survive removal of the app task.
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.example.calls.action.START"
        const val ACTION_STOP = "com.example.calls.action.STOP"
        const val ACTION_ACCEPT = "com.example.calls.action.ACCEPT"
        const val ACTION_DECLINE = "com.example.calls.action.DECLINE"
        const val ACTION_END = "com.example.calls.action.END"
        const val ACTION_MUTE = "com.example.calls.action.MUTE"
        const val ACTION_SPEAKER = "com.example.calls.action.SPEAKER"
        const val EXTRA_CALL_ID = "telegram_call_id"
        const val EXTRA_PEER_NAME = "telegram_peer_name"
        const val EXTRA_IS_VIDEO = "telegram_is_video"
    }
}

@AndroidEntryPoint
class TelegramCallNotificationActionReceiver : BroadcastReceiver() {
    @Inject lateinit var telegramRepository: TelegramRepository

    override fun onReceive(context: Context, intent: Intent) {
        val callId = intent.getIntExtra(TelegramCallForegroundService.EXTRA_CALL_ID, -1)
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val call = telegramRepository.activeCall.value
                if (call?.callId != callId) return@launch
                when (intent.action) {
                    TelegramCallForegroundService.ACTION_DECLINE,
                    TelegramCallForegroundService.ACTION_END -> telegramRepository.endOrDeclineCall()
                    TelegramCallForegroundService.ACTION_MUTE -> telegramRepository.toggleCallMute()
                    TelegramCallForegroundService.ACTION_SPEAKER -> telegramRepository.toggleCallSpeaker()
                }
            } finally {
                pending.finish()
            }
        }
    }
}
