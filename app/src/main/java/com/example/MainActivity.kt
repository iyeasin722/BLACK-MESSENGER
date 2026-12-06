package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.ThemePreference
import com.example.core.security.SecureTokenStore
import com.example.navigation.BlackMessengerNavHost
import com.example.ui.theme.BlackMessengerTheme
import com.example.update.worker.UpdateCheckWorker
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var tokenStore: SecureTokenStore

    private var openUpdatesSignal by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null &&
            intent?.getBooleanExtra(UpdateCheckWorker.EXTRA_OPEN_UPDATES, false) == true
        ) {
            openUpdatesSignal++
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
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(UpdateCheckWorker.EXTRA_OPEN_UPDATES, false)) {
            openUpdatesSignal++
        }
    }
}
