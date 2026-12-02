package com.example.update.installer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

class UpdateInstallReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ReceiverEntryPoint {
        fun apkInstaller(): ApkInstaller
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_INSTALL_STATUS) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        val expectedCode = intent.getIntExtra(EXTRA_EXPECTED_VERSION_CODE, 0)
        val expectedName = intent.getStringExtra(EXTRA_EXPECTED_VERSION_NAME) ?: ""

        val confirmIntent: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_INTENT)
        }

        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            ReceiverEntryPoint::class.java
        )
        entryPoint.apkInstaller().handleInstallCallback(
            status = status,
            statusMessage = statusMessage,
            confirmIntent = confirmIntent,
            expectedVersionCode = expectedCode,
            expectedVersionName = expectedName
        )
    }

    companion object {
        const val ACTION_INSTALL_STATUS = "com.example.update.ACTION_INSTALL_STATUS"
        const val EXTRA_EXPECTED_VERSION_CODE = "extra_expected_version_code"
        const val EXTRA_EXPECTED_VERSION_NAME = "extra_expected_version_name"
    }
}
