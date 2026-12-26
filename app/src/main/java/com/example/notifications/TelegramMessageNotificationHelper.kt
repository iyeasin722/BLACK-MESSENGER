package com.example.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.BlackMessengerApp
import com.example.MainActivity
import com.example.R
import com.example.tdlib.MessageNotificationClearEvent
import com.example.tdlib.TelegramIncomingMessageAlert
import com.example.tdlib.TelegramRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Posts real, deduplicated Android notifications for incoming TDLib messages while the app
 * process is alive (foreground or background).
 *
 * NOTE: Terminated-process push delivery requires TDLib `registerDevice` with a configured
 * Firebase Cloud Messaging sender and `processPushNotification` inside a `FirebaseMessagingService`.
 */
@Singleton
class TelegramMessageNotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val telegramRepository: TelegramRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()
    private val seenMessageKeys = object : LinkedHashMap<String, Unit>(MAX_DEDUP_KEYS, 0.75f, false) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Unit>?): Boolean =
            size > MAX_DEDUP_KEYS
    }
    private val activeNotificationIds = mutableSetOf<Int>()
    private var collectorJob: Job? = null

    fun start() {
        if (collectorJob?.isActive == true) return
        collectorJob = scope.launch {
            launch {
                telegramRepository.incomingMessageAlerts.collect { alert ->
                    postIncomingMessageNotification(alert)
                }
            }
            launch {
                telegramRepository.messageNotificationClearEvents.collect { event ->
                    when (event) {
                        is MessageNotificationClearEvent.ChatRead -> {
                            clearChatNotification(event.accountId, event.chatId)
                        }
                        MessageNotificationClearEvent.ClearAll -> {
                            clearAllNotifications()
                        }
                    }
                }
            }
        }
    }

    internal fun shouldPostAlert(alert: TelegramIncomingMessageAlert): Boolean {
        if (alert.chatId == 0L || alert.messageId == 0L) return false
        if (alert.isMuted) return false
        val dedupKey = "${alert.accountId}:${alert.chatId}:${alert.messageId}"
        synchronized(lock) {
            if (seenMessageKeys.containsKey(dedupKey)) return false
            seenMessageKeys[dedupKey] = Unit
        }
        return true
    }

    fun postIncomingMessageNotification(alert: TelegramIncomingMessageAlert): Boolean {
        if (!shouldPostAlert(alert)) return false
        if (!hasNotificationPermission()) return false

        val notificationId = notificationIdFor(alert.accountId, alert.chatId)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CHAT_ID, alert.chatId.toString())
            putExtra(EXTRA_OPEN_CHAT_TITLE, alert.chatTitle)
            putExtra(EXTRA_OPEN_CHAT_ACCOUNT_ID, alert.accountId)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = alert.chatTitle.ifBlank { alert.senderName.ifBlank { "Telegram" } }
        val body = if (alert.isGroup && alert.senderName.isNotBlank() && alert.senderName != title) {
            "${alert.senderName}: ${alert.previewText}"
        } else {
            alert.previewText
        }.ifBlank { "New message" }

        val notification = NotificationCompat.Builder(context, BlackMessengerApp.MESSAGES_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setGroup(GROUP_KEY_MESSAGES)
            .setContentIntent(contentIntent)
            .setWhen(alert.dateSec * 1000L)
            .setShowWhen(alert.dateSec > 0L)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            synchronized(lock) {
                activeNotificationIds.add(notificationId)
            }
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun clearChatNotification(accountId: String, chatId: Long) {
        val id = notificationIdFor(accountId, chatId)
        runCatching { NotificationManagerCompat.from(context).cancel(id) }
        synchronized(lock) {
            activeNotificationIds.remove(id)
        }
    }

    fun clearAllNotifications() {
        val ids = synchronized(lock) {
            seenMessageKeys.clear()
            val copy = activeNotificationIds.toList()
            activeNotificationIds.clear()
            copy
        }
        val nm = NotificationManagerCompat.from(context)
        ids.forEach { id -> runCatching { nm.cancel(id) } }
    }

    private fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        const val EXTRA_OPEN_CHAT_ID = "extra_open_chat_id"
        const val EXTRA_OPEN_CHAT_TITLE = "extra_open_chat_title"
        const val EXTRA_OPEN_CHAT_ACCOUNT_ID = "extra_open_chat_account_id"
        private const val GROUP_KEY_MESSAGES = "black_messenger_tdlib_messages"
        private const val NOTIFICATION_ID_OFFSET = 10_000
        private const val MAX_DEDUP_KEYS = 256

        internal fun notificationIdFor(accountId: String, chatId: Long): Int {
            val raw = (accountId.hashCode() * 31) xor chatId.hashCode()
            return NOTIFICATION_ID_OFFSET + (raw and 0x0FFF_FFFF)
        }
    }
}
