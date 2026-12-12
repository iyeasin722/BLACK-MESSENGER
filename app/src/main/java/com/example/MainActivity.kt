package com.example

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.core.model.ThemePreference
import com.example.core.security.SecureTokenStore
import com.example.navigation.BlackMessengerNavHost
import com.example.tdlib.ActiveCallUi
import com.example.tdlib.TelegramCallPhase
import com.example.tdlib.TelegramRepository
import com.example.ui.theme.BlackMessengerTheme
import com.example.update.worker.UpdateCheckWorker
import com.example.voip.CallPermissionsHelper
import com.example.voip.TelegramCallNotificationHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var tokenStore: SecureTokenStore

    @Inject
    lateinit var telegramRepository: TelegramRepository

    private var openUpdatesSignal by mutableIntStateOf(0)
    private var pendingNotificationAnswer: Pair<Int, Boolean>? = null

    private val notificationCallPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val pending = pendingNotificationAnswer ?: return@registerForActivityResult
        pendingNotificationAnswer = null
        val (callId, isVideo) = pending
        val active = telegramRepository.activeCall.value
        if (active == null || active.callId != callId || active.phase != TelegramCallPhase.RINGING_INCOMING) {
            return@registerForActivityResult
        }

        if (!CallPermissionsHelper.hasMicrophonePermission(this)) {
            Toast.makeText(
                this,
                "Microphone permission is required to answer Telegram calls.",
                Toast.LENGTH_LONG
            ).show()
            return@registerForActivityResult
        }

        lifecycleScope.launch {
            if (isVideo && !CallPermissionsHelper.hasCameraPermission(this@MainActivity)) {
                Toast.makeText(
                    this@MainActivity,
                    "Camera permission denied — answering as Telegram voice call.",
                    Toast.LENGTH_SHORT
                ).show()
                telegramRepository.acceptIncomingCallVoiceOnly(callId)
            } else {
                telegramRepository.acceptIncomingCall(callId)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null &&
            intent?.getBooleanExtra(UpdateCheckWorker.EXTRA_OPEN_UPDATES, false) == true
        ) {
            openUpdatesSignal++
        }

        updateCallWindowFlags(telegramRepository.activeCall.value)
        lifecycleScope.launch {
            telegramRepository.activeCall.collect { call ->
                updateCallWindowFlags(call)
            }
        }

        setContent {
            val themePreference by tokenStore.themePreferenceFlow
                .collectAsStateWithLifecycle(initialValue = ThemePreference.DARK)

            BlackMessengerTheme(themePreference = themePreference) {
                BlackMessengerNavHost(
                    openUpdatesOnLaunch = openUpdatesSignal > 0,
                    openUpdatesSignal = openUpdatesSignal
                )
            }
        }

        handleCallNotificationIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(UpdateCheckWorker.EXTRA_OPEN_UPDATES, false)) {
            openUpdatesSignal++
        }
        handleCallNotificationIntent(intent)
    }

    private fun handleCallNotificationIntent(intent: Intent?) {
        val action = intent?.getStringExtra(TelegramCallNotificationHelper.EXTRA_CALL_ACTION) ?: return
        val callId = intent.getIntExtra(TelegramCallNotificationHelper.EXTRA_CALL_ID, -1)
        val isVideo = intent.getBooleanExtra(TelegramCallNotificationHelper.EXTRA_CALL_IS_VIDEO, false)
        intent.removeExtra(TelegramCallNotificationHelper.EXTRA_CALL_ACTION)

        if (action != TelegramCallNotificationHelper.ACTION_ANSWER_CALL || callId <= 0) {
            return
        }

        val active = telegramRepository.activeCall.value
        if (active == null || active.callId != callId || active.phase != TelegramCallPhase.RINGING_INCOMING) {
            return
        }

        val missing = CallPermissionsHelper.missingPermissionsForCall(
            context = this,
            wantVideo = isVideo
        )
        if (missing.isEmpty()) {
            lifecycleScope.launch {
                telegramRepository.acceptIncomingCall(callId)
            }
        } else {
            pendingNotificationAnswer = callId to isVideo
            notificationCallPermissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun updateCallWindowFlags(call: ActiveCallUi?) {
        val hasLiveCall = call != null &&
            call.phase != TelegramCallPhase.ENDED &&
            call.phase != TelegramCallPhase.ERROR
        val hasIncomingCall = call?.phase == TelegramCallPhase.RINGING_INCOMING

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(hasLiveCall)
            setTurnScreenOn(hasIncomingCall)
        }
        if (hasLiveCall) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}
