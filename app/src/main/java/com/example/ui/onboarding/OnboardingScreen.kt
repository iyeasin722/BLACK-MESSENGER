package com.example.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.core.designsystem.BlackMonolithMark
import com.example.core.designsystem.HonestStatusChip
import com.example.core.model.ThemePreference
import com.example.core.security.SecureTokenStore
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

private data class OnboardingPageData(
    val tag: String,
    val title: String,
    val description: String,
    val footnote: String,
    val icon: ImageVector?,
    val useMonolithMark: Boolean = false,
    val isTelegramAccent: Boolean = false
)

private val ONBOARDING_PAGES = listOf(
    OnboardingPageData(
        tag = "HYBRID CORE 1.0",
        title = "BLACK MESSENGER",
        description = "An original dual-engine messaging cockpit. Run Telegram Mode and BLACK Mode side-by-side with isolated logins, encrypted local databases, and clean unified navigation.",
        footnote = "Powered by Yeasin XYZ · Android Keystore AES-256-GCM",
        icon = null,
        useMonolithMark = true
    ),
    OnboardingPageData(
        tag = "ENGINE 01 · MTPROTO",
        title = "Telegram TDLib Mode",
        description = "Genuine Telegram user-client built on official TDLib MTProto with phone OTP, 2FA verification, private chats, groups, channels, and resumable media sync.",
        footnote = "Requires my.telegram.org api_id & api_hash",
        icon = Icons.AutoMirrored.Filled.Send,
        isTelegramAccent = true
    ),
    OnboardingPageData(
        tag = "ENGINE 02 · INDEPENDENT",
        title = "BLACK Cloud Mode",
        description = "Dedicated messaging infrastructure powered by Node.js, TypeScript, PostgreSQL, and WebSocket with custom @usernames, spaces, chunked transfers, and moderation.",
        footnote = "Zero token sharing with Telegram · Isolated REST + WSS",
        icon = Icons.Filled.Hub
    )
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val tokenStore: SecureTokenStore
) : ViewModel() {

    fun completeOnboarding(onFinished: () -> Unit) {
        viewModelScope.launch {
            tokenStore.setOnboardingCompleted(true)
            onFinished()
        }
    }
}

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    OnboardingContent(
        onComplete = { viewModel.completeOnboarding(onFinished) }
    )
}

@Composable
fun OnboardingContent(
    onComplete: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val pagerState = rememberPagerState(pageCount = { ONBOARDING_PAGES.size })
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.voidBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BlackMonolithMark(size = 26.dp)
                    Text(
                        text = "ORIGINAL 1.0",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.subtleText,
                        letterSpacing = 1.2.sp
                    )
                }
                TextButton(
                    onClick = onComplete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("onboarding_skip_btn")
                ) {
                    Text("Skip", color = ext.cyanAccent)
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                val page = ONBOARDING_PAGES[pageIndex]
                val accent = if (page.isTelegramAccent) ext.telegramAccent else ext.cyanAccent

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        modifier = Modifier.size(120.dp),
                        shape = RoundedCornerShape(30.dp),
                        color = ext.cardSurface,
                        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.45f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (page.useMonolithMark) {
                                BlackMonolithMark(size = 76.dp, accent = accent)
                            } else if (page.icon != null) {
                                Icon(
                                    imageVector = page.icon,
                                    contentDescription = page.title,
                                    tint = accent,
                                    modifier = Modifier.size(48.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    HonestStatusChip(label = page.tag, accentColor = accent)

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = page.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = page.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = ext.subtleText,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.cardBorder)
                    ) {
                        Text(
                            text = page.footnote,
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.onboarding_independence_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.subtleText,
                    textAlign = TextAlign.Center
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(ONBOARDING_PAGES.size) { idx ->
                        val active = pagerState.currentPage == idx
                        Box(
                            modifier = Modifier
                                .width(if (active) 24.dp else 8.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (active) ext.cyanAccent else ext.cardBorder)
                        )
                    }
                }

                val isLast = pagerState.currentPage == ONBOARDING_PAGES.lastIndex
                Button(
                    onClick = {
                        if (isLast) {
                            onComplete()
                        } else {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag(if (isLast) "onboarding_continue_btn" else "onboarding_next_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.cyanAccent,
                        contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                    )
                ) {
                    Text(
                        text = if (isLast) "Enter BLACK MESSENGER" else "Continue",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingDarkPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        OnboardingContent(onComplete = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingLightPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.LIGHT) {
        OnboardingContent(onComplete = {})
    }
}
