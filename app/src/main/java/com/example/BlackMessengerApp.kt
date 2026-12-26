package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.notifications.TelegramMessageNotificationHelper
import com.example.voip.TelegramCallCoordinator
import com.example.voip.TelegramCallNotificationHelper
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class BlackMessengerApp : Application() {

    @Inject
    lateinit var callCoordinator: TelegramCallCoordinator

    @Inject
    lateinit var callNotificationHelper: TelegramCallNotificationHelper

    @Inject
    lateinit var messageNotificationHelper: TelegramMessageNotificationHelper

    override fun onCreate() {
        super.onCreate()
        runCatching {
            org.webrtc.ContextUtils.initialize(applicationContext)
        }
        createNotificationChannels()
        callNotificationHelper.ensureCallChannels()
        callCoordinator.start()
        messageNotificationHelper.start()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val uploadChannel = NotificationChannel(
                UPLOAD_CHANNEL_ID,
                "Media Transfers",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background Telegram TDLib media upload progress"
            }
            val messagesChannel = NotificationChannel(
                MESSAGES_CHANNEL_ID,
                "Messages & Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Telegram private, group, and channel message alerts"
            }
            val updateChannel = NotificationChannel(
                UPDATE_CHANNEL_ID,
                "App Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "GitHub release availability notifications for BLACK MESSENGER APKs"
            }
            manager.createNotificationChannel(uploadChannel)
            manager.createNotificationChannel(messagesChannel)
            manager.createNotificationChannel(updateChannel)
        }
    }

    companion object {
        const val UPLOAD_CHANNEL_ID = "black_messenger_uploads"
        const val MESSAGES_CHANNEL_ID = "black_messenger_messages"
        const val UPDATE_CHANNEL_ID = "black_app_updates"
    }
}
