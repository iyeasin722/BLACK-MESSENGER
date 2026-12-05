package com.example.ui.onboarding

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.core.designsystem.BlackMonolithMark
import com.example.core.model.ThemePreference
import com.example.core.security.SecureTokenStore
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TelegramRepository
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SplashDestination {
    data object Pending : SplashDestination
    data object Onboarding : SplashDestination
    data object Home : SplashDestination
}

@HiltViewModel
class SplashViewModel @Inject constructor(
    tokenStore: SecureTokenStore,
    telegramRepository: TelegramRepository
) : ViewModel() {

    init {
        viewModelScope.launch {
            telegramRepository.initializeClient()
        }
    }

    val destination: StateFlow<SplashDestination> = combine(
        tokenStore.onboardingCompletedFlow,
        telegramRepository.authState
    ) { completed, authState ->
        when {
            completed || authState is TdLibAuthState.Ready -> SplashDestination.Home
            else -> SplashDestination.Onboarding
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SplashDestination.Pending
    )
}

@Composable
fun SplashScreen(
    onNavigateToOnboarding: () -> Unit,
    onNavigateToHome: () -> Unit,
    viewModel: SplashViewModel = hiltViewModel()
) {
    val dest by viewModel.destination.collectAsStateWithLifecycle()
    var targetProgress by remember { mutableStateOf(0.22f) }
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "splash_progress"
    )

    LaunchedEffect(dest) {
        if (dest == SplashDestination.Pending) return@LaunchedEffect
        targetProgress = 1f
        delay(650L)
        when (dest) {
            SplashDestination.Home -> onNavigateToHome()
            SplashDestination.Onboarding -> onNavigateToOnboarding()
            SplashDestination.Pending -> Unit
        }
    }

    SplashContent(progress = animatedProgress)
}

@Composable
fun SplashContent(progress: Float) {
    val ext = LocalBlackExtendedColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.voidBackground)
            .padding(24.dp)
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(260.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            ext.cyanAccent.copy(alpha = 0.16f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            BlackMonolithMark(size = 88.dp, accent = ext.cyanAccent)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.app_name).uppercase(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.4.sp
                )
                Text(
                    text = stringResource(R.string.brand_tagline),
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.cyanAccent,
                    letterSpacing = 0.8.sp
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .width(196.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .testTag("splash_loading_indicator"),
                color = ext.cyanAccent,
                trackColor = ext.cardBorder
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SplashScreenDarkPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        SplashContent(progress = 0.72f)
    }
}
