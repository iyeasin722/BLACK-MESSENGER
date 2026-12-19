package com.example.ui.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMonolithMark
import com.example.core.designsystem.HonestStatusChip
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.OtpCountdownBadge
import com.example.core.designsystem.OtpCountdownResendButton
import com.example.core.designsystem.OtpVerifyPulseButton
import com.example.core.security.SecureTokenStore
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibDtoMappers
import com.example.ui.auth.CountryPickerBottomSheet
import com.example.ui.auth.LoginViewModel
import com.example.ui.auth.TelegramAuthUiState
import com.example.ui.theme.LocalBlackExtendedColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

private enum class OnboardingStep {
    WELCOME,
    TELEGRAM_AUTH,
    PERMISSIONS
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val tokenStore: SecureTokenStore
) : ViewModel() {

    fun completeOnboarding(permissionsGrantedStep: Boolean, onFinished: () -> Unit) {
        viewModelScope.launch {
            tokenStore.setOnboardingCompleted(true)
            if (permissionsGrantedStep) {
                tokenStore.setPermissionsCompleted(true)
            }
            onFinished()
        }
    }
}

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    onStartMessaging: (() -> Unit)? = null,
    viewModel: OnboardingViewModel = hiltViewModel(),
    authViewModel: LoginViewModel = hiltViewModel()
) {
    val ext = LocalBlackExtendedColors.current
    val onAccent = if (ext.isDark) Color(0xFF05070A) else Color.White
    val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()

    var currentStep by rememberSaveable { mutableStateOf(OnboardingStep.WELCOME) }
    var showLegalDialogTitle by remember { mutableStateOf<String?>(null) }
    var showCountryPicker by remember { mutableStateOf(false) }

    LaunchedEffect(authUiState.authState, currentStep) {
        val isReady = authUiState.authState is TdLibAuthState.Ready
        if (isReady && currentStep == OnboardingStep.TELEGRAM_AUTH) {
            currentStep = OnboardingStep.PERMISSIONS
        } else if (!isReady && currentStep == OnboardingStep.PERMISSIONS) {
            currentStep = OnboardingStep.TELEGRAM_AUTH
        }
    }

    BackHandler(enabled = currentStep != OnboardingStep.WELCOME) {
        currentStep = when (currentStep) {
            OnboardingStep.WELCOME -> OnboardingStep.WELCOME
            OnboardingStep.TELEGRAM_AUTH -> OnboardingStep.WELCOME
            OnboardingStep.PERMISSIONS -> if (authUiState.authState is TdLibAuthState.Ready) {
                OnboardingStep.WELCOME
            } else {
                OnboardingStep.TELEGRAM_AUTH
            }
        }
    }

    val onboardingBg = if (ext.isDark) Color(0xFF050505) else ext.voidBackground
    val onboardingSurface = if (ext.isDark) Color(0xFF121212) else ext.cardSurface
    val onboardingAccent = if (ext.isDark) Color(0xFF06B6D4) else ext.cyanAccent
    val onboardingText = if (ext.isDark) Color.White else MaterialTheme.colorScheme.onBackground

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = onboardingBg,
        contentColor = onboardingText
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp)
            ) {
                when (currentStep) {
                    OnboardingStep.WELCOME -> {
                        WelcomeStepContent(
                            cardColor = onboardingSurface,
                            accentColor = onboardingAccent,
                            onStartMessaging = {
                                if (onStartMessaging != null) {
                                    onStartMessaging()
                                } else {
                                    currentStep = OnboardingStep.TELEGRAM_AUTH
                                }
                            },
                            onOpenTos = { showLegalDialogTitle = "Terms of Service" },
                            onOpenPrivacy = { showLegalDialogTitle = "Privacy Policy" }
                        )
                    }

                    OnboardingStep.TELEGRAM_AUTH -> {
                        TelegramOnboardingAuthStep(
                            authUiState = authUiState,
                            authViewModel = authViewModel,
                            onBack = { currentStep = OnboardingStep.WELCOME },
                            onOpenCountryPicker = { showCountryPicker = true },
                            onAuthenticatedContinue = {
                                if (authUiState.authState is TdLibAuthState.Ready) {
                                    currentStep = OnboardingStep.PERMISSIONS
                                }
                            }
                        )
                    }

                    OnboardingStep.PERMISSIONS -> {
                        PermissionsStepContent(
                            onBack = { currentStep = OnboardingStep.WELCOME },
                            onFinish = {
                                if (authUiState.authState is TdLibAuthState.Ready) {
                                    viewModel.completeOnboarding(permissionsGrantedStep = true, onFinished = onFinished)
                                } else if (onStartMessaging != null) {
                                    onStartMessaging()
                                } else {
                                    currentStep = OnboardingStep.TELEGRAM_AUTH
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showCountryPicker) {
        CountryPickerBottomSheet(
            selectedCountry = authUiState.selectedCountry,
            onSelectCountry = authViewModel::selectCountry,
            onDismiss = { showCountryPicker = false }
        )
    }

    if (showLegalDialogTitle != null) {
        val title = showLegalDialogTitle ?: "Legal"
        val body = if (title == "Terms of Service") {
            "BLACK MESSENGER is an independent third-party Telegram Android client built by Yeasin Ali (Powered by Yeasin XYZ). " +
                "All messaging transport, user accounts, cloud chats, groups, channels, and media delivery run over Telegram's official MTProto servers via TDLib. " +
                "By signing in, you agree to comply with Telegram's Terms of Service alongside responsible usage of BLACK MESSENGER."
        } else {
            "BLACK MESSENGER stores your TDLib session database encrypted with an Android Keystore AES-256-GCM key exclusively on your device. " +
                "We operate zero third-party analytics or independent messaging servers. Your phone number, contacts, and messages stay between your device and Telegram's MTProto infrastructure."
        }
        AlertDialog(
            onDismissRequest = { showLegalDialogTitle = null },
            containerColor = ext.elevatedSurface,
            title = { Text(title, fontWeight = FontWeight.Bold) },
            text = { Text(body, style = MaterialTheme.typography.bodySmall, color = ext.subtleText) },
            confirmButton = {
                Button(
                    onClick = { showLegalDialogTitle = null },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = onAccent)
                ) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun WelcomeStepContent(
    cardColor: Color,
    accentColor: Color,
    onStartMessaging: () -> Unit,
    onOpenTos: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val onAccent = if (ext.isDark) Color(0xFF050505) else Color.White

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            HonestStatusChip(label = "TDLIB MTPROTO 1.8.70", accentColor = accentColor)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(vertical = 24.dp)
        ) {
            // Iconic Telegram-style circular glowing emblem
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                accentColor.copy(alpha = 0.22f),
                                ext.telegramAccent.copy(alpha = 0.12f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.size(96.dp),
                    shape = CircleShape,
                    color = cardColor,
                    border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.65f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        BlackMonolithMark(size = 58.dp, accent = accentColor)
                    }
                }
            }

            Text(
                text = "BLACK MESSENGER",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Text(
                text = stringResource(R.string.brand_tagline),
                style = MaterialTheme.typography.labelLarge,
                color = accentColor,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Fast, encrypted messaging powered by Telegram's official MTProto infrastructure. Sign in with your Telegram phone number to continue.",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText,
                textAlign = TextAlign.Center
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = onStartMessaging,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("onboarding_start_messaging_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccent)
            ) {
                Text(
                    text = "Sign In with Telegram",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onOpenTos) {
                    Text("Terms of Service", style = MaterialTheme.typography.labelMedium, color = accentColor)
                }
                Text("·", color = ext.subtleText)
                TextButton(onClick = onOpenPrivacy) {
                    Text("Privacy Policy", style = MaterialTheme.typography.labelMedium, color = accentColor)
                }
            }

            Text(
                text = "Powered by Yeasin XYZ",
                style = MaterialTheme.typography.labelSmall,
                color = ext.subtleText
            )
        }
    }
}

@Composable
private fun TelegramOnboardingAuthStep(
    authUiState: TelegramAuthUiState,
    authViewModel: LoginViewModel,
    onBack: () -> Unit,
    onOpenCountryPicker: () -> Unit,
    onAuthenticatedContinue: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val onAccent = if (ext.isDark) Color(0xFF05070A) else Color.White

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) authViewModel.uploadRegistrationProfilePhoto(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                text = authUiState.connectionState.label,
                style = MaterialTheme.typography.labelMedium,
                color = ext.cyanAccent
            )
            Spacer(modifier = Modifier.width(48.dp))
        }

        if (authUiState.feedbackMessage != null) {
            IntegrationBanner(
                title = "Telegram Verification",
                body = authUiState.feedbackMessage,
                tone = BannerTone.WARNING
            )
        }

        when (val auth = authUiState.authState) {
            is TdLibAuthState.EnvironmentIncomplete -> {
                IntegrationBanner(
                    title = "Telegram App API Keys Missing",
                    body = auth.detail,
                    tone = BannerTone.WARNING
                )
                Button(
                    onClick = authViewModel::recheckEnvironment,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = onAccent)
                ) {
                    Text("Retry TDLib Initialization", fontWeight = FontWeight.Bold)
                }
            }

            TdLibAuthState.Uninitialized,
            TdLibAuthState.WaitTdlibParameters,
            TdLibAuthState.LoggingOut,
            TdLibAuthState.Closing -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(36.dp), color = ext.cyanAccent)
                    Text(
                        text = "Connecting to Telegram...",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Preparing Keystore-encrypted TDLib storage and MTProto handshake.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText,
                        textAlign = TextAlign.Center
                    )
                    TextButton(onClick = authViewModel::recheckEnvironment) {
                        Text("Retry Connection", color = ext.cyanAccent)
                    }
                }
            }

            TdLibAuthState.WaitPhoneNumber -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(ext.cyanAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = ext.cyanAccent,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = "Your phone number",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Please confirm your country code and enter your Telegram phone number.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText,
                        textAlign = TextAlign.Center
                    )

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .minimumInteractiveComponentSize()
                            .clickable { onOpenCountryPicker() }
                            .testTag("onboarding_country_selector"),
                        shape = RoundedCornerShape(12.dp),
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(authUiState.selectedCountry.flagEmoji, fontSize = 22.sp)
                            Text(
                                text = authUiState.selectedCountry.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = authUiState.selectedCountry.dialCode,
                                style = MaterialTheme.typography.labelLarge,
                                color = ext.cyanAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Select country", tint = ext.subtleText)
                        }
                    }

                    OutlinedTextField(
                        value = authUiState.phoneInput,
                        onValueChange = authViewModel::updatePhone,
                        label = { Text("Phone Number") },
                        placeholder = { Text(authUiState.selectedCountry.exampleHint) },
                        prefix = {
                            Text(
                                "${authUiState.selectedCountry.dialCode} ",
                                color = ext.cyanAccent,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_phone_input")
                    )

                    Button(
                        onClick = authViewModel::submitPhone,
                        enabled = !authUiState.isSubmitting,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("onboarding_phone_continue_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = onAccent)
                    ) {
                        Text(if (authUiState.isSubmitting) "Connecting..." else "Continue", fontWeight = FontWeight.Bold)
                    }
                }
            }

            is TdLibAuthState.WaitCode -> {
                val isVariableCode = auth.isTextCode || auth.codeLength == 0
                val expectedLen = auth.codeLength.takeIf { it in 4..8 } ?: 5
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(ext.cyanAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Sms, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(30.dp))
                    }
                    Text("Enter code", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = auth.deliveryInstruction.ifBlank {
                            "Telegram sent a verification code to ${auth.phoneNumberMasked} via ${auth.deliveryMethod}."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText,
                        textAlign = TextAlign.Center
                    )
                    OutlinedTextField(
                        value = authUiState.otpInput,
                        onValueChange = authViewModel::updateOtp,
                        label = {
                            Text(if (auth.isTextCode) "Verification Word or Phrase" else "Verification Code")
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (auth.isTextCode) KeyboardType.Text else KeyboardType.Number
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_otp_input")
                    )
                    OtpVerifyPulseButton(
                        text = if (authUiState.isSubmitting) "Verifying..." else "Verify Code",
                        onClick = authViewModel::submitOtp,
                        enabled = !authUiState.isSubmitting && authUiState.otpInput.isNotBlank(),
                        isSubmitting = authUiState.isSubmitting,
                        isCodeReady = if (isVariableCode) {
                            authUiState.otpInput.isNotBlank()
                        } else {
                            authUiState.otpInput.length >= expectedLen
                        },
                        accent = ext.cyanAccent,
                        onAccent = onAccent,
                        buttonHeight = 52.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier.fillMaxWidth(),
                        buttonTestTag = "onboarding_submit_otp_btn"
                    )
                    if (!auth.canResend) {
                        Text(
                            text = TdLibDtoMappers.formatNoResendExplanation(auth.deliveryMethod),
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.subtleText,
                            textAlign = TextAlign.Center
                        )
                        if (authUiState.resendCountdownSec > 0) {
                            OtpCountdownBadge(
                                countdownSec = authUiState.resendCountdownSec,
                                accent = ext.cyanAccent
                            )
                        }
                    } else if (!auth.nextDeliveryMethod.isNullOrBlank()) {
                        Text(
                            text = "Resend option: ${auth.nextDeliveryMethod}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.subtleText,
                            textAlign = TextAlign.Center
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (auth.canResend) {
                            OtpCountdownResendButton(
                                countdownSec = authUiState.resendCountdownSec,
                                isSubmitting = authUiState.isSubmitting,
                                accent = ext.cyanAccent,
                                onClick = authViewModel::resendCode,
                                modifier = Modifier.weight(1f),
                                buttonTestTag = "onboarding_resend_otp_btn"
                            )
                        }
                        OutlinedButton(
                            onClick = authViewModel::editPhoneNumber,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                        ) {
                            Text("Change Number")
                        }
                    }
                }
            }

            is TdLibAuthState.WaitEmailAddress -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(ext.cyanAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Email, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(30.dp))
                    }
                    Text("Add Email", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Please enter your valid email address to protect your account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText,
                        textAlign = TextAlign.Center
                    )
                    OutlinedTextField(
                        value = authUiState.emailInput,
                        onValueChange = authViewModel::updateEmail,
                        label = { Text("Your email") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = authViewModel::submitEmail,
                        enabled = !authUiState.isSubmitting,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = onAccent)
                    ) {
                        Text(if (authUiState.isSubmitting) "Sending..." else "Continue", fontWeight = FontWeight.Bold)
                    }
                }
            }

            is TdLibAuthState.WaitEmailCode -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(ext.cyanAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.MarkEmailRead, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(30.dp))
                    }
                    Text("Verify Email", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Enter the code sent to ${auth.emailPattern.ifBlank { "your email" }}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText,
                        textAlign = TextAlign.Center
                    )
                    OutlinedTextField(
                        value = authUiState.emailCodeInput,
                        onValueChange = authViewModel::updateEmailCode,
                        label = { Text("Email Verification Code") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = authViewModel::submitEmailCode,
                        enabled = !authUiState.isSubmitting,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = onAccent)
                    ) {
                        Text(if (authUiState.isSubmitting) "Verifying..." else "Verify Email", fontWeight = FontWeight.Bold)
                    }
                }
            }

            is TdLibAuthState.WaitPassword -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(ext.cyanAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(30.dp))
                    }
                    Text("Your Password", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    if (!auth.hint.isNullOrBlank()) {
                        Text("Hint: ${auth.hint}", style = MaterialTheme.typography.bodySmall, color = ext.cyanAccent)
                    }
                    if (!authUiState.isRecoveryMode) {
                        OutlinedTextField(
                            value = authUiState.passwordInput,
                            onValueChange = authViewModel::updatePassword,
                            label = { Text("Cloud Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = authViewModel::submitPassword,
                            enabled = !authUiState.isSubmitting,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = onAccent)
                        ) {
                            Text("Unlock Telegram", fontWeight = FontWeight.Bold)
                        }
                        if (auth.hasRecoveryEmailAddress) {
                            TextButton(onClick = authViewModel::startPasswordRecovery) {
                                Text("Recover via ${auth.recoveryEmailPattern ?: "email"}", color = ext.cyanAccent)
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = authUiState.recoveryCodeInput,
                            onValueChange = authViewModel::updateRecoveryCode,
                            label = { Text("Email Recovery Code") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = authUiState.newRecoveryPasswordInput,
                            onValueChange = authViewModel::updateNewRecoveryPassword,
                            label = { Text("New Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = authViewModel::submitPasswordRecovery,
                            enabled = !authUiState.isSubmitting,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = onAccent)
                        ) {
                            Text("Reset Password", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            is TdLibAuthState.WaitRegistration -> {
                var showTermsDialog by remember { mutableStateOf(false) }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Your Info", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Enter your name and add a profile picture.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText
                    )
                    OutlinedTextField(
                        value = authUiState.firstNameInput,
                        onValueChange = authViewModel::updateFirstName,
                        label = { Text("First Name (Required)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = authUiState.lastNameInput,
                        onValueChange = authViewModel::updateLastName,
                        label = { Text("Last Name (Optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.AddAPhoto, contentDescription = null, tint = ext.cyanAccent)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (authUiState.pendingRegistrationPhotoUri != null) {
                                "Photo Selected (Change)"
                            } else {
                                "Add Profile Photo (Optional)"
                            }
                        )
                    }
                    if (auth.minUserAge > 0) {
                        Text(
                            text = "Minimum age requirement: ${auth.minUserAge}+",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.subtleText,
                            textAlign = TextAlign.Center
                        )
                    }
                    if (auth.termsOfServiceText.isNotBlank()) {
                        Text(
                            text = auth.termsOfServiceText,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.subtleText,
                            textAlign = TextAlign.Center
                        )
                    }
                    Button(
                        onClick = {
                            if (auth.showTermsPopup &&
                                auth.termsOfServiceText.isNotBlank() &&
                                authUiState.firstNameInput.trim().isNotEmpty()
                            ) {
                                showTermsDialog = true
                            } else {
                                authViewModel.submitRegistration()
                            }
                        },
                        enabled = !authUiState.isSubmitting,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = onAccent)
                    ) {
                        Text(if (authUiState.isSubmitting) "Creating Profile..." else "Create Profile", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = authViewModel::editPhoneNumber,
                        enabled = !authUiState.isSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Wrong Number?")
                    }
                }
                if (showTermsDialog) {
                    AlertDialog(
                        onDismissRequest = { showTermsDialog = false },
                        title = { Text("Terms of Service") },
                        text = {
                            Column(
                                modifier = Modifier.verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (auth.minUserAge > 0) {
                                    Text(
                                        text = "You must be at least ${auth.minUserAge} years old to register.",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(text = auth.termsOfServiceText, style = MaterialTheme.typography.bodySmall)
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    showTermsDialog = false
                                    authViewModel.submitRegistration()
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Accept & Create", color = ext.cyanAccent, fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = { showTermsDialog = false },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Cancel")
                            }
                        }
                    )
                }
            }

            is TdLibAuthState.Ready -> {
                IntegrationBanner(
                    title = "Signed in as ${auth.userDisplayName}",
                    body = "Telegram MTProto session active.",
                    tone = BannerTone.SECURITY
                )
                Button(
                    onClick = onAuthenticatedContinue,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = onAccent)
                ) {
                    Text("Continue to Permissions", fontWeight = FontWeight.Bold)
                }
            }

            is TdLibAuthState.Closed,
            is TdLibAuthState.Error -> {
                IntegrationBanner(
                    title = "TDLib Session Needs Restart",
                    body = (auth as? TdLibAuthState.Error)?.message ?: "Session closed.",
                    tone = BannerTone.WARNING
                )
                Button(
                    onClick = authViewModel::recheckEnvironment,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = onAccent)
                ) {
                    Text("Restart Session", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PermissionsStepContent(
    onBack: () -> Unit,
    onFinish: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val context = LocalContext.current
    val onAccent = if (ext.isDark) Color(0xFF05070A) else Color.White

    var tick by remember { mutableStateOf(0) }

    fun hasPerm(perm: String): Boolean =
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED

    val singlePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        tick++
    }

    val notifGranted = remember(tick) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || hasPerm(Manifest.permission.POST_NOTIFICATIONS)
    }
    val contactsGranted = remember(tick) { hasPerm(Manifest.permission.READ_CONTACTS) }
    val micGranted = remember(tick) { hasPerm(Manifest.permission.RECORD_AUDIO) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface)
                }
                Column {
                    Text("Optional Permissions", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Grant only what you want to use", style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                PermissionRowItem(
                    icon = Icons.Filled.Notifications,
                    title = "Notifications",
                    description = "Show incoming Telegram message and APK update alerts.",
                    granted = notifGranted,
                    onAllow = { singlePermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                )
            }
            PermissionRowItem(
                icon = Icons.Filled.Contacts,
                title = "Contacts",
                description = "Match device contacts locally. Nothing is uploaded automatically.",
                granted = contactsGranted,
                onAllow = { singlePermLauncher.launch(Manifest.permission.READ_CONTACTS) }
            )
            PermissionRowItem(
                icon = Icons.Filled.Mic,
                title = "Microphone",
                description = "Record encrypted voice notes directly inside chats.",
                granted = micGranted,
                showDivider = false,
                onAllow = { singlePermLauncher.launch(Manifest.permission.RECORD_AUDIO) }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onFinish,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("onboarding_continue_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = onAccent)
            ) {
                Text("Enter BLACK MESSENGER", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PermissionRowItem(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    showDivider: Boolean = true,
    onAllow: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background((if (granted) ext.success else ext.cyanAccent).copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = if (granted) ext.success else ext.cyanAccent)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(description, style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
            }
            if (granted) {
                Icon(Icons.Filled.CheckCircle, contentDescription = "Granted", tint = ext.success)
            } else {
                OutlinedButton(
                    onClick = onAllow,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Allow")
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 54.dp),
                thickness = 0.6.dp,
                color = ext.divider
            )
        }
    }
}
