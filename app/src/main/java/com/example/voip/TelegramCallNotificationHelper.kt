package com.example.voip

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.scale
import com.example.MainActivity
import com.example.R
import com.example.tdlib.ActiveCallUi
import com.example.tdlib.TelegramCallPhase
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds and manages Telegram CallStyle notifications and incoming/ongoing call channels.
 */
@Singleton
class TelegramCallNotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun ensureCallChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return

        val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val ringAudioAttr = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val incomingChannel = NotificationChannel(
            CALL_INCOMING_CHANNEL_ID,
            context.getString(R.string.call_channel_incoming_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.call_channel_incoming_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            setSound(ringtoneUri, ringAudioAttr)
            setShowBadge(false)
        }

        val ongoingChannel = NotificationChannel(
            CALL_ONGOING_CHANNEL_ID,
            context.getString(R.string.call_channel_ongoing_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.call_channel_ongoing_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(false)
            setSound(null, null)
            setShowBadge(false)
        }

        nm.createNotificationChannel(incomingChannel)
        nm.createNotificationChannel(ongoingChannel)
    }

    fun buildIncomingCallNotification(call: ActiveCallUi): Notification {
        ensureCallChannels()
        val caller = buildCallerPerson(call)
        val openIntent = buildOpenCallActivityPendingIntent(call.callId, call.isVideo)
        val answerIntent = buildAnswerActivityPendingIntent(call.callId, call.isVideo)
        val declineIntent = buildActionBroadcastPendingIntent(
            requestCode = RC_DECLINE,
            action = ACTION_DECLINE_CALL,
            callId = call.callId
        )

        val subtitle = call.statusSubtitle.ifBlank {
            if (call.isVideo) "Incoming Telegram Video Call" else "Incoming Telegram Voice Call"
        }

        val builder = NotificationCompat.Builder(context, CALL_INCOMING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_call_notification)
            .setContentTitle(call.peerName)
            .setContentText(subtitle)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setAutoCancel(false)
            .setColorized(true)
            .setContentIntent(openIntent)
            .addPerson(caller)
            .setStyle(
                NotificationCompat.CallStyle.forIncomingCall(
                    caller,
                    declineIntent,
                    answerIntent
                ).setIsVideo(call.isVideo)
            )

        if (CallPermissionsHelper.canUseFullScreenIntent(context)) {
            builder.setFullScreenIntent(buildFullScreenPendingIntent(call.callId, call.isVideo), true)
        }

        return builder.build()
    }

    fun buildOngoingCallNotification(call: ActiveCallUi): Notification {
        ensureCallChannels()
        val peer = buildCallerPerson(call)
        val openIntent = buildOpenCallActivityPendingIntent(call.callId, call.isVideo)
        val hangupIntent = buildActionBroadcastPendingIntent(
            requestCode = RC_HANGUP,
            action = ACTION_END_CALL,
            callId = call.callId
        )
        val muteIntent = buildActionBroadcastPendingIntent(
            requestCode = RC_MUTE,
            action = ACTION_TOGGLE_MUTE,
            callId = call.callId
        )
        val speakerIntent = buildActionBroadcastPendingIntent(
            requestCode = RC_SPEAKER,
            action = ACTION_TOGGLE_SPEAKER,
            callId = call.callId
        )

        val routeTag = when {
            call.isSpeakerOn || call.audioRoute == CallAudioOutputRoute.SPEAKER -> "Speaker"
            call.audioRoute == CallAudioOutputRoute.BLUETOOTH -> "Bluetooth"
            call.audioRoute == CallAudioOutputRoute.WIRED_HEADSET -> "Headset"
            else -> null
        }
        val baseText = when {
            call.isReconnecting -> "Reconnecting encrypted media..."
            call.isVoiceOnlyFallback -> "Voice-only Telegram call (camera unavailable)"
            call.statusSubtitle.isNotBlank() -> call.statusSubtitle
            call.phase == TelegramCallPhase.DIALING -> "Calling via Telegram..."
            call.phase == TelegramCallPhase.EXCHANGING_KEYS -> "Exchanging encryption keys..."
            call.phase == TelegramCallPhase.CONNECTING -> "Connecting encrypted media..."
            call.isVideo || call.isCameraEnabled -> "Ongoing Telegram Video Call"
            else -> "Ongoing Telegram Voice Call"
        }
        val contentText = if (routeTag != null && call.phase == TelegramCallPhase.ACTIVE && !call.isReconnecting) {
            "$baseText · $routeTag"
        } else {
            baseText
        }

        val muteLabel = context.getString(
            if (call.isMicMuted) R.string.call_action_unmute else R.string.call_action_mute
        )
        val speakerLabel = context.getString(
            if (call.isSpeakerOn) R.string.call_action_earpiece else R.string.call_action_speaker
        )

        val builder = NotificationCompat.Builder(context, CALL_ONGOING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_call_notification)
            .setContentTitle(call.peerName)
            .setContentText(contentText)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setColorized(true)
            .setContentIntent(openIntent)
            .addPerson(peer)
            .setStyle(
                NotificationCompat.CallStyle.forOngoingCall(peer, hangupIntent)
                    .setIsVideo(call.isVideo || call.isCameraEnabled)
            )
            .addAction(
                NotificationCompat.Action.Builder(
                    R.drawable.ic_call_notification,
                    muteLabel,
                    muteIntent
                ).build()
            )
            .addAction(
                NotificationCompat.Action.Builder(
                    R.drawable.ic_call_notification,
                    speakerLabel,
                    speakerIntent
                ).build()
            )

        val startedAt = call.connectedAtEpochMs
        if (startedAt != null && call.phase == TelegramCallPhase.ACTIVE) {
            builder.setUsesChronometer(true).setWhen(startedAt)
        }

        return builder.build()
    }

    fun buildTransientStoppingNotification(): Notification {
        ensureCallChannels()
        return NotificationCompat.Builder(context, CALL_ONGOING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_call_notification)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText("Ending Telegram call...")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .build()
    }

    fun postNotificationIfPermitted(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(CALL_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        } catch (_: Throwable) {
        }
    }

    fun cancelCallNotification() {
        runCatching {
            NotificationManagerCompat.from(context).cancel(CALL_NOTIFICATION_ID)
        }
    }

    private fun buildCallerPerson(call: ActiveCallUi): Person {
        val builder = Person.Builder()
            .setName(call.peerName.ifBlank { "Telegram User" })
            .setKey("tg_user_${call.peerUserId}")
            .setImportant(true)
        val photoFile = call.peerPhotoPath?.let(::File)?.takeIf { it.exists() }
        if (photoFile != null) {
            runCatching {
                decodeScaledNotificationAvatar(photoFile.absolutePath)?.let { bmp ->
                    builder.setIcon(IconCompat.createWithBitmap(bmp))
                }
            }
        }
        return builder.build()
    }

    private fun decodeScaledNotificationAvatar(path: String, maxPx: Int = 128): android.graphics.Bitmap? {
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(path, bounds)
        val srcW = bounds.outWidth
        val srcH = bounds.outHeight
        if (srcW <= 0 || srcH <= 0) return null

        var sample = 1
        while (srcW / (sample * 2) >= maxPx && srcH / (sample * 2) >= maxPx) {
            sample *= 2
        }
        val opts = android.graphics.BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
        }
        val decoded = android.graphics.BitmapFactory.decodeFile(path, opts) ?: return null
        if (decoded.width <= maxPx && decoded.height <= maxPx) {
            return decoded
        }
        val scale = maxPx.toFloat() / maxOf(decoded.width, decoded.height).toFloat()
        val dstW = (decoded.width * scale).toInt().coerceAtLeast(1)
        val dstH = (decoded.height * scale).toInt().coerceAtLeast(1)
        val scaled = decoded.scale(dstW, dstH)
        if (scaled !== decoded) {
            decoded.recycle()
        }
        return scaled
    }

    private fun buildOpenCallActivityPendingIntent(callId: Int, isVideo: Boolean): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CALL_ACTION, ACTION_OPEN_CALL_UI)
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CALL_IS_VIDEO, isVideo)
        }
        return PendingIntent.getActivity(
            context,
            RC_OPEN_CALL,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildFullScreenPendingIntent(callId: Int, isVideo: Boolean): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CALL_ACTION, ACTION_INCOMING_FULL_SCREEN)
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CALL_IS_VIDEO, isVideo)
        }
        return PendingIntent.getActivity(
            context,
            RC_FULL_SCREEN,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildAnswerActivityPendingIntent(callId: Int, isVideo: Boolean): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CALL_ACTION, ACTION_ANSWER_CALL)
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CALL_IS_VIDEO, isVideo)
        }
        return PendingIntent.getActivity(
            context,
            RC_ANSWER,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildActionBroadcastPendingIntent(
        requestCode: Int,
        action: String,
        callId: Int
    ): PendingIntent {
        val intent = Intent(context, TelegramCallActionReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_CALL_ID, callId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CALL_INCOMING_CHANNEL_ID = "black_messenger_calls_incoming"
        const val CALL_ONGOING_CHANNEL_ID = "black_messenger_calls_ongoing"
        const val CALL_NOTIFICATION_ID = 5101

        const val EXTRA_CALL_ACTION = "com.example.voip.extra.CALL_ACTION"
        const val EXTRA_CALL_ID = "com.example.voip.extra.CALL_ID"
        const val EXTRA_CALL_IS_VIDEO = "com.example.voip.extra.CALL_IS_VIDEO"

        const val ACTION_OPEN_CALL_UI = "com.example.voip.action.OPEN_CALL_UI"
        const val ACTION_INCOMING_FULL_SCREEN = "com.example.voip.action.INCOMING_FULL_SCREEN"
        const val ACTION_ANSWER_CALL = "com.example.voip.action.ANSWER_CALL"
        const val ACTION_DECLINE_CALL = "com.example.voip.action.DECLINE_CALL"
        const val ACTION_END_CALL = "com.example.voip.action.END_CALL"
        const val ACTION_TOGGLE_MUTE = "com.example.voip.action.TOGGLE_MUTE"
        const val ACTION_TOGGLE_SPEAKER = "com.example.voip.action.TOGGLE_SPEAKER"

        private const val RC_OPEN_CALL = 5100
        private const val RC_FULL_SCREEN = 5101
        private const val RC_ANSWER = 5102
        private const val RC_DECLINE = 5103
        private const val RC_HANGUP = 5104
        private const val RC_MUTE = 5105
        private const val RC_SPEAKER = 5106
    }
}
