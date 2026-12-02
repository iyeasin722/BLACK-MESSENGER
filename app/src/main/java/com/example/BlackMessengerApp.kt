package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class BlackMessengerApp : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val uploadChannel = NotificationChannel(
                UPLOAD_CHANNEL_ID,
                "Upload Engine",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background resumable upload progress for Telegram and BLACK pipelines"
            }
            val callChannel = NotificationChannel(
                CALL_CHANNEL_ID,
                "BLACK Voice & Video Calls",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Active and incoming WebRTC voice and video call controls for BLACK Mode"
            }
            val updateChannel = NotificationChannel(
                UPDATE_CHANNEL_ID,
                "App Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "GitHub release availability notifications for BLACK MESSENGER APKs"
            }
            manager.createNotificationChannel(uploadChannel)
            manager.createNotificationChannel(callChannel)
            manager.createNotificationChannel(updateChannel)
        }
    }

    companion object {
        const val UPLOAD_CHANNEL_ID = "black_messenger_uploads"
        const val CALL_CHANNEL_ID = "black_messenger_calls"
        const val UPDATE_CHANNEL_ID = "black_app_updates"
    }
}
