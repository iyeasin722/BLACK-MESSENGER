package com.example.update.worker

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.BlackMessengerApp
import com.example.MainActivity
import com.example.R
import com.example.update.checker.UpdateCacheStore
import com.example.update.checker.VersionChecker
import com.example.update.model.UpdateAvailability
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WorkerEntryPoint {
        fun versionChecker(): VersionChecker
        fun updateCacheStore(): UpdateCacheStore
    }

    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            WorkerEntryPoint::class.java
        )
        val availability = entryPoint.versionChecker().checkForUpdates(forceRefresh = false)
        if (availability is UpdateAvailability.UpdateAvailable && !availability.fromCache) {
            val cache = entryPoint.updateCacheStore().getCacheRecord()
            if (cache.notifiedVersionCode < availability.manifest.versionCode) {
                postUpdateNotification(
                    versionName = availability.manifest.versionName,
                    mandatory = availability.isMandatoryBlocked
                )
                entryPoint.updateCacheStore().setNotifiedVersionCode(availability.manifest.versionCode)
            }
        }
        return Result.success()
    }

    private fun postUpdateNotification(versionName: String, mandatory: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_UPDATES, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            UPDATE_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (mandatory) {
            "Required Update: BLACK MESSENGER v$versionName"
        } else {
            "Update Available: BLACK MESSENGER v$versionName"
        }
        val body = if (mandatory) {
            "This update is required to keep using protected features. Tap to review and download."
        } else {
            "A new GitHub APK release is ready to download and verify."
        }

        val notification = NotificationCompat.Builder(
            applicationContext,
            BlackMessengerApp.UPDATE_CHANNEL_ID
        )
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(UPDATE_NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "black_messenger_periodic_update_check"
        const val EXTRA_OPEN_UPDATES = "extra_open_updates"
        private const val UPDATE_NOTIFICATION_ID = 4208
    }
}
