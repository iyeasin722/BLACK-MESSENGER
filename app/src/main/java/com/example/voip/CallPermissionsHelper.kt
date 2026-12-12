package com.example.voip

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * Centralizes Android 11-16 runtime permissions, foreground service type calculation,
 * full-screen intent eligibility, and settings deep links for Telegram VoIP calling.
 */
object CallPermissionsHelper {

    fun hasMicrophonePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun hasCameraPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    fun hasNotificationPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun hasBluetoothConnectPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun canUseFullScreenIntent(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        return runCatching { nm.canUseFullScreenIntent() }.getOrDefault(false)
    }

    fun computeForegroundServiceTypes(
        context: Context,
        isCameraEnabled: Boolean
    ): Int = computeForegroundServiceTypes(
        sdkInt = Build.VERSION.SDK_INT,
        micGranted = hasMicrophonePermission(context),
        cameraGranted = hasCameraPermission(context),
        isCameraEnabled = isCameraEnabled
    )

    fun computeForegroundServiceTypes(
        sdkInt: Int,
        micGranted: Boolean,
        cameraGranted: Boolean,
        isCameraEnabled: Boolean
    ): Int {
        if (sdkInt < Build.VERSION_CODES.R) return 0
        var mask = 0
        if (micGranted) {
            mask = mask or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        }
        if (isCameraEnabled && cameraGranted) {
            mask = mask or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        }
        return mask
    }

    fun missingPermissionsForCall(
        context: Context,
        wantVideo: Boolean,
        includeOptionalBluetooth: Boolean = false
    ): List<String> = buildList {
        if (!hasMicrophonePermission(context)) {
            add(Manifest.permission.RECORD_AUDIO)
        }
        if (wantVideo && !hasCameraPermission(context)) {
            add(Manifest.permission.CAMERA)
        }
        if (includeOptionalBluetooth &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !hasBluetoothConnectPermission(context)
        ) {
            add(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }

    fun isPermanentlyDenied(
        activity: Activity,
        permission: String,
        requestedBefore: Boolean
    ): Boolean {
        if (ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED) {
            return false
        }
        return requestedBefore && !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
    }

    fun buildAppSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun buildFullScreenIntentSettingsIntent(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            buildAppSettingsIntent(context)
        }
}
