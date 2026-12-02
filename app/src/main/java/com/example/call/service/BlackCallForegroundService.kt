package com.example.call.service

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.BlackMessengerApp
import com.example.MainActivity
import com.example.R
import com.example.call.model.CallType
import com.example.call.repository.BlackCallRepository
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

interface CallServiceController {
    fun startOrUpdateCallService(peerDisplayName: String, callType: CallType, statusText: String)
    fun stopCallService()
}

@Singleton
class AndroidCallServiceController @Inject constructor(
    @ApplicationContext private val context: Context
) : CallServiceController {

    override fun startOrUpdateCallService(peerDisplayName: String, callType: CallType, statusText: String) {
        val intent = Intent(context, BlackCallForegroundService::class.java).apply {
            action = BlackCallForegroundService.ACTION_START_OR_UPDATE
            putExtra(BlackCallForegroundService.EXTRA_PEER_NAME, peerDisplayName)
            putExtra(BlackCallForegroundService.EXTRA_CALL_TYPE, callType.wireValue)
            putExtra(BlackCallForegroundService.EXTRA_STATUS_TEXT, statusText)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    override fun stopCallService() {
        val intent = Intent(context, BlackCallForegroundService::class.java).apply {
            action = BlackCallForegroundService.ACTION_STOP
        }
        runCatching { context.stopService(intent) }
    }
}

@AndroidEntryPoint
class BlackCallForegroundService : Service() {

    @Inject
    lateinit var callRepository: BlackCallRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_HANGUP -> {
                serviceScope.launch {
                    callRepository.endCurrentCall("ENDED_FROM_NOTIFICATION")
                }
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val peerName = intent?.getStringExtra(EXTRA_PEER_NAME) ?: "BLACK Peer"
                val callType = CallType.fromWire(intent?.getStringExtra(EXTRA_CALL_TYPE))
                val statusText = intent?.getStringExtra(EXTRA_STATUS_TEXT) ?: "Encrypted WebRTC Call"
                promoteForeground(peerName, callType, statusText)
            }
        }
        return START_NOT_STICKY
    }

    private fun promoteForeground(peerName: String, callType: CallType, statusText: String) {
        val openAppIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                this.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val hangupIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, BlackCallForegroundService::class.java).apply {
                action = ACTION_HANGUP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "${callType.label} · $peerName"
        val notification = NotificationCompat.Builder(this, BlackMessengerApp.CALL_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(statusText)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "End Call", hangupIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val fgsType = if (callType == CallType.VIDEO) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            startForeground(NOTIFICATION_ID, notification, fgsType)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    companion object {
        const val ACTION_START_OR_UPDATE = "com.example.call.ACTION_START_OR_UPDATE"
        const val ACTION_HANGUP = "com.example.call.ACTION_HANGUP"
        const val ACTION_STOP = "com.example.call.ACTION_STOP"
        const val EXTRA_PEER_NAME = "extra_peer_name"
        const val EXTRA_CALL_TYPE = "extra_call_type"
        const val EXTRA_STATUS_TEXT = "extra_status_text"
        private const val NOTIFICATION_ID = 4401
    }
}
