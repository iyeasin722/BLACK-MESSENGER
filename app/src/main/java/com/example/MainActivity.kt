package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val openUpdates = intent?.getBooleanExtra(UpdateCheckWorker.EXTRA_OPEN_UPDATES, false) == true
        setContent {
            val themePreference by tokenStore.themePreferenceFlow
                .collectAsStateWithLifecycle(initialValue = ThemePreference.DARK)

            BlackMessengerTheme(themePreference = themePreference) {
                BlackMessengerNavHost(openUpdatesOnLaunch = openUpdates)
            }
        }
    }
}
