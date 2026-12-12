package com.example.voip

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.tdlib.TelegramRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Handles background-safe notification actions (Decline, Hang Up, Mute/Unmute, Speaker/Earpiece)
 * directly against TelegramRepository and immediately updates TelegramCallCoordinator.
 */
@AndroidEntryPoint
class TelegramCallActionReceiver : BroadcastReceiver() {

    @Inject
    lateinit var telegramRepository: TelegramRepository

    @Inject
    lateinit var callCoordinator: TelegramCallCoordinator

    override fun onReceive(context: Context, intent: Intent?) {
        handleActionIntent(
            intent = intent,
            repo = telegramRepository,
            coordinator = callCoordinator,
            pendingResult = goAsync()
        )
    }

    internal fun handleActionIntent(
        intent: Intent?,
        repo: TelegramRepository,
        coordinator: TelegramCallCoordinator,
        pendingResult: PendingResult? = null
    ) {
        val action = intent?.action
        if (action == null) {
            pendingResult?.finish()
            return
        }
        val requestedCallId = intent.getIntExtra(TelegramCallNotificationHelper.EXTRA_CALL_ID, -1)
        val activeCall = repo.activeCall.value
        if (requestedCallId != -1 && activeCall != null && activeCall.callId != requestedCallId) {
            pendingResult?.finish()
            return
        }

        when (action) {
            TelegramCallNotificationHelper.ACTION_DECLINE_CALL,
            TelegramCallNotificationHelper.ACTION_END_CALL -> {
                CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
                    try {
                        repo.endOrDeclineCall()
                        coordinator.syncCallState(repo.activeCall.value)
                    } finally {
                        pendingResult?.finish()
                    }
                }
            }

            TelegramCallNotificationHelper.ACTION_TOGGLE_MUTE -> {
                repo.toggleCallMute()
                coordinator.syncCallState(repo.activeCall.value)
                pendingResult?.finish()
            }

            TelegramCallNotificationHelper.ACTION_TOGGLE_SPEAKER -> {
                repo.toggleCallSpeaker()
                coordinator.syncCallState(repo.activeCall.value)
                pendingResult?.finish()
            }

            else -> pendingResult?.finish()
        }
    }
}
