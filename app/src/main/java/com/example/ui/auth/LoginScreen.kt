package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.BlackMonolithMark
import com.example.core.designsystem.HonestStatusChip
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.OtpCountdownBadge
import com.example.core.designsystem.OtpCountdownResendButton
import com.example.core.designsystem.OtpVerifyPulseButton
import com.example.core.model.ThemePreference
import com.example.tdlib.CountryCodeCatalog
import com.example.tdlib.CountryDialEntry
import com.example.tdlib.TdLibAuthErrorKind
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibDtoMappers
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TelegramAccountSummary
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors

/**
 * Dedicated Jetpack Compose LoginScreen implementing the official Telegram TDLib authentication flow:
 * WaitTdlibParameters -> WaitPhoneNumber -> WaitCode -> WaitRegistration / WaitPassword -> Ready.
 */
@Composable
fun LoginScreen(
    canNavigateBack: Boolean = false,
    onBack: () -> Unit = {},
    onLoginSuccess: () -> Unit = {},
    viewModel: LoginViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showCountryPicker by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var sawUnauthenticatedState by remember { mutableStateOf(false) }

    LaunchedEffect(state.authState) {
        if (state.authState !is TdLibAuthState.Ready) {
            sawUnauthenticatedState = true
        } else if (sawUnauthenticatedState) {
            onLoginSuccess()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.uploadRegistrationProfilePhoto(uri)
        }
    }

    val allowBack = canNavigateBack || state.accounts.isNotEmpty() || state.authState is TdLibAuthState.Ready
    val handleBack: () -> Unit = {
        if (allowBack) {
            if (state.authState !is TdLibAuthState.Ready) {
                viewModel.cancelPendingAddAccount()
            }
            onBack()
        }
    }

    BackHandler(enabled = allowBack, onBack = handleBack)

    LoginContent(
        state = state,
        canNavigateBack = allowBack,
        onBack = handleBack,
        onOpenCountryPicker = { showCountryPicker = true },
        onSelectCountry = viewModel::selectCountry,
        onPhoneChange = viewModel::updatePhone,
        onNextClick = viewModel::onNextClicked,
        onOtpChange = viewModel::updateOtp,
        onSubmitOtp = viewModel::submitOtp,
        onResendCode = viewModel::resendCode,
        onEditPhoneNumber = viewModel::editPhoneNumber,
        onEmailChange = viewModel::updateEmail,
        onSubmitEmail = viewModel::submitEmail,
        onEmailCodeChange = viewModel::updateEmailCode,
        onSubmitEmailCode = viewModel::submitEmailCode,
        onFirstNameChange = viewModel::updateFirstName,
        onLastNameChange = viewModel::updateLastName,
        onPickRegistrationPhoto = {
            photoPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        },
        onSubmitRegistration = viewModel::submitRegistration,
        onPasswordChange = viewModel::updatePassword,
        onSubmitPassword = viewModel::submitPassword,
        onStartPasswordRecovery = viewModel::startPasswordRecovery,
        onExitRecoveryMode = viewModel::exitRecoveryMode,
        onRecoveryCodeChange = viewModel::updateRecoveryCode,
        onNewRecoveryPasswordChange = viewModel::updateNewRecoveryPassword,
        onNewRecoveryHintChange = viewModel::updateNewRecoveryHint,
        onSubmitPasswordRecovery = viewModel::submitPasswordRecovery,
        onRetryInitialization = viewModel::recheckEnvironment,
        onContinueToChats = onLoginSuccess,
        onRequestLogout = { showLogoutConfirm = true },
        onAddAccount = viewModel::startAddAccount,
        onSwitchAccount = viewModel::switchAccount,
        onRemoveAccount = viewModel::removeAccount,
        onCancelAddAccount = handleBack
    )

    if (showCountryPicker) {
        CountryPickerBottomSheet(
            selectedCountry = state.selectedCountry,
            onSelectCountry = viewModel::selectCountry,
            onDismiss = { showCountryPicker = false }
        )
    }

    if (showLogoutConfirm) {
        val ext = LocalBlackExtendedColors.current
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            containerColor = ext.elevatedSurface,
            title = { Text("Log Out of Telegram?") },
            text = {
                Text("TDLib will sign out of this MTProto session and return to phone number login.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirm = false
                        viewModel.logout()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.danger,
                        contentColor = Color.White
                    )
                ) {
                    Text("Log Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text("Cancel", color = ext.subtleText)
                }
            }
        )
    }
}

@Composable
fun LoginContent(
    state: TelegramAuthUiState,
    canNavigateBack: Boolean = false,
    onBack: () -> Unit = {},
    onOpenCountryPicker: () -> Unit = {},
    onSelectCountry: (CountryDialEntry) -> Unit = {},
    onPhoneChange: (String) -> Unit = {},
    onNextClick: () -> Unit = {},
    onOtpChange: (String) -> Unit = {},
    onSubmitOtp: () -> Unit = {},
    onResendCode: () -> Unit = {},
    onEditPhoneNumber: () -> Unit = {},
    onEmailChange: (String) -> Unit = {},
    onSubmitEmail: () -> Unit = {},
    onEmailCodeChange: (String) -> Unit = {},
    onSubmitEmailCode: () -> Unit = {},
    onFirstNameChange: (String) -> Unit = {},
    onLastNameChange: (String) -> Unit = {},
    onPickRegistrationPhoto: () -> Unit = {},
    onSubmitRegistration: () -> Unit = {},
    onPasswordChange: (String) -> Unit = {},
    onSubmitPassword: () -> Unit = {},
    onStartPasswordRecovery: () -> Unit = {},
    onExitRecoveryMode: () -> Unit = {},
    onRecoveryCodeChange: (String) -> Unit = {},
    onNewRecoveryPasswordChange: (String) -> Unit = {},
    onNewRecoveryHintChange: (String) -> Unit = {},
    onSubmitPasswordRecovery: () -> Unit = {},
    onRetryInitialization: () -> Unit = {},
    onContinueToChats: () -> Unit = {},
    onRequestLogout: () -> Unit = {},
    onAddAccount: () -> Unit = {},
    onSwitchAccount: (String) -> Unit = {},
    onRemoveAccount: (String) -> Unit = {},
    onCancelAddAccount: () -> Unit = {}
) {
    val ext = LocalBlackExtendedColors.current
    val loginBg = if (ext.isDark) Color(0xFF050505) else ext.voidBackground
    val loginCardSurface = if (ext.isDark) Color(0xFF121212) else ext.cardSurface
    val accent = ext.cyanAccent
    val loginTextColor = if (ext.isDark) Color.White else MaterialTheme.colorScheme.onBackground
    val onAccent = Color.White

    Scaffold(
        containerColor = loginBg,
        contentColor = loginTextColor,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(loginBg)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Minimal Telegram-style top navigation & connection status row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (canNavigateBack) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("login_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = loginTextColor
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("login_brand_emblem"),
                            contentAlignment = Alignment.Center
                        ) {
                            BlackMonolithMark(size = 28.dp, accent = accent)
                        }
                    }

                    HonestStatusChip(
                        label = state.connectionState.label,
                        accentColor = if (state.connectionState == TdLibConnectionState.READY) ext.success else accent
                    )

                    IconButton(
                        onClick = onRetryInitialization,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("login_refresh_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Reconnect TDLib",
                            tint = accent
                        )
                    }
                }

                // BLACK MESSENGER Header Banner
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = loginCardSurface,
                    border = BorderStroke(1.dp, ext.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BlackMonolithMark(size = 30.dp, accent = accent)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.app_name).uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                color = loginTextColor,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            )
                            Text(
                                text = "Official Telegram TDLib Authentication",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                        }
                    }
                }

                if (state.feedbackMessage != null) {
                    val isInfoBanner = state.lastAuthError == null && (
                        state.feedbackMessage.startsWith("Requested", ignoreCase = true) ||
                            state.feedbackMessage.startsWith("Photo selected", ignoreCase = true) ||
                            state.feedbackMessage.startsWith("Recovery code sent", ignoreCase = true)
                        )
                    IntegrationBanner(
                        title = if (isInfoBanner) "Telegram Update" else "Telegram Authentication",
                        body = state.feedbackMessage,
                        tone = if (isInfoBanner) BannerTone.INFO else BannerTone.WARNING
                    )
                }

                if (state.authState !is TdLibAuthState.Ready && state.accounts.isNotEmpty()) {
                    SavedAccountsQuickCard(
                        accounts = state.accounts,
                        activeAccountId = state.activeAccountId,
                        accent = accent,
                        onSwitchAccount = onSwitchAccount,
                        onCancelAddAccount = onCancelAddAccount
                    )
                }

                AnimatedContent(
                    targetState = state.authState,
                    contentKey = { auth ->
                        when (auth) {
                            is TdLibAuthState.EnvironmentIncomplete -> "env"
                            TdLibAuthState.LoggingOut,
                            TdLibAuthState.Closing -> "loading"
                            TdLibAuthState.Uninitialized,
                            TdLibAuthState.WaitTdlibParameters,
                            TdLibAuthState.WaitPhoneNumber -> "phone"
                            is TdLibAuthState.WaitCode -> "code"
                            is TdLibAuthState.WaitEmailAddress -> "email"
                            is TdLibAuthState.WaitEmailCode -> "email_code"
                            is TdLibAuthState.WaitRegistration -> "register"
                            is TdLibAuthState.WaitPassword -> "password"
                            is TdLibAuthState.Ready -> "ready"
                            TdLibAuthState.Closed,
                            is TdLibAuthState.Error -> "error"
                        }
                    },
                    transitionSpec = {
                        fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(180))
                    },
                    label = "tdlib_login_step"
                ) { auth ->
                    when (auth) {
                        is TdLibAuthState.EnvironmentIncomplete -> {
                            EnvironmentMissingStep(
                                detail = auth.detail,
                                accent = accent,
                                onAccent = onAccent,
                                onRetry = onRetryInitialization
                            )
                        }

                        TdLibAuthState.LoggingOut,
                        TdLibAuthState.Closing -> {
                            ConnectingStep(
                                statusLabel = when (auth) {
                                    TdLibAuthState.LoggingOut -> "Signing out of Telegram..."
                                    else -> "Closing local session..."
                                },
                                accent = accent
                            )
                        }

                        TdLibAuthState.Uninitialized,
                        TdLibAuthState.WaitTdlibParameters,
                        TdLibAuthState.WaitPhoneNumber -> {
                            PhoneNumberStep(
                                selectedCountry = state.selectedCountry,
                                phoneInput = state.phoneInput,
                                formattedPreview = state.formattedPreviewE164,
                                isInitializingTdLib = auth !is TdLibAuthState.WaitPhoneNumber,
                                isSubmitting = state.isSubmitting,
                                accent = accent,
                                onAccent = onAccent,
                                onOpenCountryPicker = onOpenCountryPicker,
                                onSelectCountry = onSelectCountry,
                                onPhoneChange = onPhoneChange,
                                onNextClick = onNextClick
                            )
                        }

                        is TdLibAuthState.WaitCode -> {
                            val isOtpError = state.lastAuthError?.kind == TdLibAuthErrorKind.INVALID_CODE ||
                                state.lastAuthError?.kind == TdLibAuthErrorKind.EXPIRED_CODE
                            VerificationCodeStep(
                                phoneMasked = auth.phoneNumberMasked,
                                deliveryMethod = auth.deliveryMethod,
                                deliveryInstruction = auth.deliveryInstruction,
                                nextDeliveryMethod = auth.nextDeliveryMethod,
                                codeLength = auth.codeLength,
                                isTextCode = auth.isTextCode,
                                canResend = auth.canResend,
                                otpInput = state.otpInput,
                                isOtpError = isOtpError,
                                resendCountdownSec = state.resendCountdownSec,
                                isSubmitting = state.isSubmitting,
                                accent = accent,
                                onAccent = onAccent,
                                onOtpChange = onOtpChange,
                                onSubmitOtp = onSubmitOtp,
                                onResendCode = onResendCode,
                                onEditPhone = onEditPhoneNumber
                            )
                        }

                        is TdLibAuthState.WaitEmailAddress -> {
                            EmailAddressStep(
                                emailInput = state.emailInput,
                                isSubmitting = state.isSubmitting,
                                accent = accent,
                                onAccent = onAccent,
                                onEmailChange = onEmailChange,
                                onSubmitEmail = onSubmitEmail,
                                onEditPhone = onEditPhoneNumber
                            )
                        }

                        is TdLibAuthState.WaitEmailCode -> {
                            EmailVerificationCodeStep(
                                emailPattern = auth.emailPattern,
                                codeLength = auth.length,
                                emailCodeInput = state.emailCodeInput,
                                isSubmitting = state.isSubmitting,
                                accent = accent,
                                onAccent = onAccent,
                                onEmailCodeChange = onEmailCodeChange,
                                onSubmitEmailCode = onSubmitEmailCode,
                                onEditPhone = onEditPhoneNumber
                            )
                        }

                        is TdLibAuthState.WaitRegistration -> {
                            RegistrationStep(
                                firstName = state.firstNameInput,
                                lastName = state.lastNameInput,
                                termsOfService = auth.termsOfServiceText,
                                minUserAge = auth.minUserAge,
                                showTermsPopup = auth.showTermsPopup,
                                hasSelectedPhoto = state.pendingRegistrationPhotoUri != null,
                                isSubmitting = state.isSubmitting,
                                accent = accent,
                                onAccent = onAccent,
                                onFirstNameChange = onFirstNameChange,
                                onLastNameChange = onLastNameChange,
                                onPickPhoto = onPickRegistrationPhoto,
                                onSubmitRegistration = onSubmitRegistration,
                                onEditPhone = onEditPhoneNumber
                            )
                        }

                        is TdLibAuthState.WaitPassword -> {
                            TwoStepPasswordStep(
                                hint = auth.hint,
                                hasRecoveryEmail = auth.hasRecoveryEmailAddress,
                                recoveryEmailPattern = state.recoveryEmailPattern ?: auth.recoveryEmailPattern,
                                passwordInput = state.passwordInput,
                                isRecoveryMode = state.isRecoveryMode,
                                recoveryCodeInput = state.recoveryCodeInput,
                                newRecoveryPasswordInput = state.newRecoveryPasswordInput,
                                newRecoveryHintInput = state.newRecoveryHintInput,
                                isSubmitting = state.isSubmitting,
                                accent = accent,
                                onAccent = onAccent,
                                onPasswordChange = onPasswordChange,
                                onSubmitPassword = onSubmitPassword,
                                onStartRecovery = onStartPasswordRecovery,
                                onExitRecovery = onExitRecoveryMode,
                                onRecoveryCodeChange = onRecoveryCodeChange,
                                onNewRecoveryPasswordChange = onNewRecoveryPasswordChange,
                                onNewRecoveryHintChange = onNewRecoveryHintChange,
                                onSubmitRecovery = onSubmitPasswordRecovery
                            )
                        }

                        is TdLibAuthState.Ready -> {
                            AuthenticatedReadyStep(
                                auth = auth,
                                accounts = state.accounts,
                                activeAccountId = state.activeAccountId,
                                accent = accent,
                                onAccent = onAccent,
                                onContinueToChats = onContinueToChats,
                                onAddAccount = onAddAccount,
                                onSwitchAccount = onSwitchAccount,
                                onRemoveAccount = onRemoveAccount,
                                onRequestLogout = onRequestLogout
                            )
                        }

                        TdLibAuthState.Closed,
                        is TdLibAuthState.Error -> {
                            SessionErrorStep(
                                message = (auth as? TdLibAuthState.Error)?.message
                                    ?: "TDLib session closed. Tap below to reconnect.",
                                accent = accent,
                                onAccent = onAccent,
                                onRetry = onRetryInitialization
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginStepEmblem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color
) {
    val ext = LocalBlackExtendedColors.current
    Box(
        modifier = Modifier
            .size(76.dp)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        accent.copy(alpha = 0.22f),
                        ext.telegramAccent.copy(alpha = 0.12f)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(34.dp)
        )
    }
}

@Composable
private fun ConnectingStep(
    statusLabel: String,
    accent: Color
) {
    val ext = LocalBlackExtendedColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(38.dp),
            color = accent,
            strokeWidth = 3.dp
        )
        Text(
            text = statusLabel,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Preparing TDLib MTProto handshake and Keystore-encrypted session storage.",
            style = MaterialTheme.typography.bodySmall,
            color = ext.subtleText,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PhoneNumberStep(
    selectedCountry: CountryDialEntry,
    phoneInput: String,
    formattedPreview: String,
    isInitializingTdLib: Boolean,
    isSubmitting: Boolean,
    accent: Color,
    onAccent: Color,
    onOpenCountryPicker: () -> Unit,
    onSelectCountry: (CountryDialEntry) -> Unit,
    onPhoneChange: (String) -> Unit,
    onNextClick: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    var dialCodeDigits by remember(selectedCountry.dialCode) {
        mutableStateOf(selectedCountry.dialCode.removePrefix("+"))
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        LoginStepEmblem(icon = Icons.AutoMirrored.Filled.Send, accent = accent)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Your phone number",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Please confirm your country code and enter your phone number.",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText,
                textAlign = TextAlign.Center
            )
            if (isInitializingTdLib) {
                Text(
                    text = "Connecting to Telegram TDLib...",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Official Telegram Country Selector Row
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .minimumInteractiveComponentSize()
                .clickable { onOpenCountryPicker() }
                .testTag("login_country_selector"),
            shape = RoundedCornerShape(12.dp),
            color = ext.cardSurface,
            border = BorderStroke(1.dp, ext.cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(text = selectedCountry.flagEmoji, fontSize = 22.sp)
                Text(
                    text = selectedCountry.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = "Choose country",
                    tint = ext.subtleText
                )
            }
        }

        // Official Telegram split Country Code + Phone Number text fields
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            val isUnknownDialCode = dialCodeDigits.isNotEmpty() &&
                CountryCodeCatalog.findByDialCode(dialCodeDigits, selectedCountry) == null
            OutlinedTextField(
                value = dialCodeDigits,
                onValueChange = { raw ->
                    val cleaned = raw.filter { it.isDigit() }.take(4)
                    dialCodeDigits = cleaned
                    val matched = CountryCodeCatalog.findByDialCode(cleaned, selectedCountry)
                    if (matched != null && matched.iso2 != selectedCountry.iso2) {
                        onSelectCountry(matched)
                    }
                },
                label = { Text("Code") },
                prefix = {
                    Text(
                        text = "+",
                        color = if (isUnknownDialCode) ext.danger else accent,
                        fontWeight = FontWeight.Bold
                    )
                },
                isError = isUnknownDialCode,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isUnknownDialCode) ext.danger else accent
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next
                ),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = ext.cardBorder,
                    focusedLabelColor = accent
                ),
                modifier = Modifier
                    .width(104.dp)
                    .testTag("login_country_code_input")
            )

            OutlinedTextField(
                value = phoneInput,
                onValueChange = onPhoneChange,
                label = { Text("Phone number") },
                placeholder = { Text(selectedCountry.exampleHint) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { if (!isSubmitting) onNextClick() }
                ),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = ext.cardBorder,
                    focusedLabelColor = accent
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("login_phone_input")
            )
        }

        if (phoneInput.isNotBlank()) {
            Text(
                text = "Telegram format: $formattedPreview",
                style = MaterialTheme.typography.labelMedium,
                color = ext.subtleText,
                modifier = Modifier.align(Alignment.Start)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Button(
            onClick = onNextClick,
            enabled = !isSubmitting,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .minimumInteractiveComponentSize()
                .testTag("login_next_btn"),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = onAccent
            )
        ) {
            if (isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = onAccent
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Connecting...", fontWeight = FontWeight.Bold)
            } else {
                Text("Next", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Text(
            text = stringResource(R.string.telegram_disclosure_body),
            style = MaterialTheme.typography.labelSmall,
            color = ext.subtleText,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
private fun VerificationCodeStep(
    phoneMasked: String,
    deliveryMethod: String,
    deliveryInstruction: String,
    nextDeliveryMethod: String?,
    codeLength: Int,
    isTextCode: Boolean,
    canResend: Boolean,
    otpInput: String,
    isOtpError: Boolean,
    resendCountdownSec: Int,
    isSubmitting: Boolean,
    accent: Color,
    onAccent: Color,
    onOtpChange: (String) -> Unit,
    onSubmitOtp: () -> Unit,
    onResendCode: () -> Unit,
    onEditPhone: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val focusRequester = remember { FocusRequester() }
    val useDigitBoxes = !isTextCode && codeLength in 4..8
    val digitBoxCount = codeLength.takeIf { it in 4..8 } ?: 5
    val instructionText = deliveryInstruction.ifBlank {
        "Telegram sent a verification code to $phoneMasked via $deliveryMethod."
    }

    LaunchedEffect(useDigitBoxes, digitBoxCount) {
        runCatching { focusRequester.requestFocus() }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        LoginStepEmblem(icon = Icons.Filled.Sms, accent = if (isOtpError) ext.danger else accent)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Enter code",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = instructionText,
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("login_otp_delivery_info")
            )
        }

        if (useDigitBoxes) {
            // Dynamic Telegram OTP digit boxes backed by BasicTextField for IME & testTag input
            BasicTextField(
                value = otpInput,
                onValueChange = { raw -> onOtpChange(raw.filter { it.isDigit() }.take(digitBoxCount)) },
                singleLine = true,
                cursorBrush = SolidColor(Color.Transparent),
                textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { if (!isSubmitting && otpInput.isNotEmpty()) onSubmitOtp() }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .clickable { runCatching { focusRequester.requestFocus() } }
                    .testTag("login_otp_input"),
                decorationBox = { innerTextField ->
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        innerTextField()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 360.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (index in 0 until digitBoxCount) {
                                val charAt = otpInput.getOrNull(index)
                                val isActive = index == otpInput.length.coerceAtMost(digitBoxCount - 1)
                                val borderColor = when {
                                    isOtpError -> ext.danger
                                    isActive || charAt != null -> accent
                                    else -> ext.cardBorder
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .widthIn(max = 56.dp)
                                        .height(58.dp)
                                        .clickable { runCatching { focusRequester.requestFocus() } },
                                    shape = RoundedCornerShape(12.dp),
                                    color = ext.cardSurface,
                                    border = BorderStroke(
                                        width = if (isActive || isOtpError) 2.dp else 1.2.dp,
                                        color = borderColor
                                    )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (charAt != null) {
                                            Text(
                                                text = charAt.toString(),
                                                style = TextStyle(
                                                    fontSize = 22.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            )
                                        } else if (isActive) {
                                            Box(
                                                modifier = Modifier
                                                    .width(2.dp)
                                                    .height(22.dp)
                                                    .background(borderColor, RoundedCornerShape(1.dp))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            )
        } else {
            OutlinedTextField(
                value = otpInput,
                onValueChange = onOtpChange,
                label = {
                    Text(if (isTextCode) "Verification word or phrase" else "Verification code")
                },
                singleLine = true,
                isError = isOtpError,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (isTextCode) KeyboardType.Text else KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { if (!isSubmitting && otpInput.isNotEmpty()) onSubmitOtp() }
                ),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = ext.cardBorder,
                    focusedLabelColor = accent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("login_otp_input")
            )
        }

        if (useDigitBoxes && otpInput.length > digitBoxCount) {
            Text(
                text = "Code entered: $otpInput",
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
        }

        OtpVerifyPulseButton(
            text = if (isSubmitting) "Verifying..." else "Verify Code",
            onClick = onSubmitOtp,
            enabled = !isSubmitting && otpInput.isNotEmpty(),
            isSubmitting = isSubmitting,
            isCodeReady = if (useDigitBoxes) otpInput.length >= digitBoxCount else otpInput.isNotBlank(),
            accent = accent,
            onAccent = onAccent,
            buttonHeight = 52.dp,
            cornerRadius = 14.dp,
            modifier = Modifier.fillMaxWidth(),
            buttonTestTag = "login_submit_otp_btn"
        )

        if (!canResend) {
            Text(
                text = TdLibDtoMappers.formatNoResendExplanation(deliveryMethod),
                style = MaterialTheme.typography.labelMedium,
                color = ext.subtleText,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("login_otp_no_resend_notice")
            )
            if (resendCountdownSec > 0) {
                OtpCountdownBadge(
                    countdownSec = resendCountdownSec,
                    accent = accent
                )
            }
        } else if (!nextDeliveryMethod.isNullOrBlank()) {
            Text(
                text = "Resend option: $nextDeliveryMethod",
                style = MaterialTheme.typography.labelMedium,
                color = ext.subtleText,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("login_otp_next_method")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (canResend) {
                OtpCountdownResendButton(
                    countdownSec = resendCountdownSec,
                    isSubmitting = isSubmitting,
                    accent = accent,
                    onClick = onResendCode,
                    modifier = Modifier.weight(1f),
                    buttonTestTag = "login_resend_code_btn"
                )
            }

            OutlinedButton(
                onClick = onEditPhone,
                enabled = !isSubmitting,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("login_edit_phone_btn")
            ) {
                Text("Wrong Number?", maxLines = 1)
            }
        }
    }
}

@Composable
private fun EmailAddressStep(
    emailInput: String,
    isSubmitting: Boolean,
    accent: Color,
    onAccent: Color,
    onEmailChange: (String) -> Unit,
    onSubmitEmail: () -> Unit,
    onEditPhone: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        LoginStepEmblem(icon = Icons.Filled.Email, accent = accent)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Add Email",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Please enter your valid email address to protect your account.",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText,
                textAlign = TextAlign.Center
            )
        }

        OutlinedTextField(
            value = emailInput,
            onValueChange = onEmailChange,
            label = { Text("Your email") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = { if (!isSubmitting) onSubmitEmail() }
            ),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent,
                unfocusedBorderColor = ext.cardBorder,
                focusedLabelColor = accent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("login_email_input")
        )

        Button(
            onClick = onSubmitEmail,
            enabled = !isSubmitting,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .minimumInteractiveComponentSize()
                .testTag("login_submit_email_btn"),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = onAccent
            )
        ) {
            Text(if (isSubmitting) "Sending..." else "Continue", fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = onEditPhone,
            enabled = !isSubmitting,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
        ) {
            Text("Wrong Number?")
        }
    }
}

@Composable
private fun EmailVerificationCodeStep(
    emailPattern: String,
    codeLength: Int,
    emailCodeInput: String,
    isSubmitting: Boolean,
    accent: Color,
    onAccent: Color,
    onEmailCodeChange: (String) -> Unit,
    onSubmitEmailCode: () -> Unit,
    onEditPhone: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        LoginStepEmblem(icon = Icons.Filled.MarkEmailRead, accent = accent)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Verify Email",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Enter the ${if (codeLength > 0) "$codeLength-digit " else ""}code sent to ${emailPattern.ifBlank { "your email" }}.",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText,
                textAlign = TextAlign.Center
            )
        }

        OutlinedTextField(
            value = emailCodeInput,
            onValueChange = onEmailCodeChange,
            label = { Text("Email verification code") },
            singleLine = true,
            textStyle = TextStyle(
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 6.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = { if (!isSubmitting) onSubmitEmailCode() }
            ),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent,
                unfocusedBorderColor = ext.cardBorder,
                focusedLabelColor = accent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("login_email_code_input")
        )

        Button(
            onClick = onSubmitEmailCode,
            enabled = !isSubmitting,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .minimumInteractiveComponentSize()
                .testTag("login_submit_email_code_btn"),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = onAccent
            )
        ) {
            Text(if (isSubmitting) "Verifying..." else "Verify Email", fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = onEditPhone,
            enabled = !isSubmitting,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
        ) {
            Text("Start Over")
        }
    }
}

@Composable
private fun RegistrationStep(
    firstName: String,
    lastName: String,
    termsOfService: String,
    minUserAge: Int,
    showTermsPopup: Boolean,
    hasSelectedPhoto: Boolean,
    isSubmitting: Boolean,
    accent: Color,
    onAccent: Color,
    onFirstNameChange: (String) -> Unit,
    onLastNameChange: (String) -> Unit,
    onPickPhoto: () -> Unit,
    onSubmitRegistration: () -> Unit,
    onEditPhone: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    var showTermsDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .minimumInteractiveComponentSize()
                .clickable { onPickPhoto() }
                .testTag("login_reg_photo_btn"),
            shape = CircleShape,
            color = if (hasSelectedPhoto) ext.success.copy(alpha = 0.16f) else accent.copy(alpha = 0.14f),
            border = BorderStroke(
                1.5.dp,
                if (hasSelectedPhoto) ext.success.copy(alpha = 0.65f) else accent.copy(alpha = 0.45f)
            )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (hasSelectedPhoto) Icons.Filled.CheckCircle else Icons.Filled.AddAPhoto,
                    contentDescription = if (hasSelectedPhoto) "Change profile photo" else "Add profile photo",
                    tint = if (hasSelectedPhoto) ext.success else accent,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        if (hasSelectedPhoto) {
            Text(
                text = "Photo Selected (Tap to Change)",
                style = MaterialTheme.typography.labelMedium,
                color = ext.success,
                fontWeight = FontWeight.SemiBold
            )
        }

        Text(
            text = "Your Info",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Enter your name and add an optional profile picture.",
            style = MaterialTheme.typography.bodyMedium,
            color = ext.subtleText,
            textAlign = TextAlign.Center
        )

        OutlinedTextField(
            value = firstName,
            onValueChange = onFirstNameChange,
            label = { Text("First name (required)") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("login_reg_first_input")
        )

        OutlinedTextField(
            value = lastName,
            onValueChange = onLastNameChange,
            label = { Text("Last name (optional)") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("login_reg_last_input")
        )

        if (minUserAge > 0) {
            Text(
                text = "Minimum age requirement: $minUserAge+",
                style = MaterialTheme.typography.labelSmall,
                color = ext.subtleText,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("login_reg_min_age")
            )
        }

        if (termsOfService.isNotBlank()) {
            Text(
                text = termsOfService,
                style = MaterialTheme.typography.bodySmall,
                color = ext.subtleText,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("login_reg_terms")
            )
        }

        Button(
            onClick = {
                if (showTermsPopup && termsOfService.isNotBlank() && firstName.trim().isNotEmpty()) {
                    showTermsDialog = true
                } else {
                    onSubmitRegistration()
                }
            },
            enabled = !isSubmitting,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .minimumInteractiveComponentSize()
                .testTag("login_submit_reg_btn"),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = onAccent
            )
        ) {
            Text(if (isSubmitting) "Creating Account..." else "Sign Up", fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = onEditPhone,
            enabled = !isSubmitting,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("login_reg_edit_phone_btn")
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
                    if (minUserAge > 0) {
                        Text(
                            text = "You must be at least $minUserAge years old to register.",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = termsOfService,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showTermsDialog = false
                        onSubmitRegistration()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("login_reg_terms_accept_btn")
                ) {
                    Text("Accept & Sign Up", color = accent, fontWeight = FontWeight.Bold)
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

@Composable
private fun TwoStepPasswordStep(
    hint: String?,
    hasRecoveryEmail: Boolean,
    recoveryEmailPattern: String?,
    passwordInput: String,
    isRecoveryMode: Boolean,
    recoveryCodeInput: String,
    newRecoveryPasswordInput: String,
    newRecoveryHintInput: String,
    isSubmitting: Boolean,
    accent: Color,
    onAccent: Color,
    onPasswordChange: (String) -> Unit,
    onSubmitPassword: () -> Unit,
    onStartRecovery: () -> Unit,
    onExitRecovery: () -> Unit,
    onRecoveryCodeChange: (String) -> Unit,
    onNewRecoveryPasswordChange: (String) -> Unit,
    onNewRecoveryHintChange: (String) -> Unit,
    onSubmitRecovery: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    var passwordVisible by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LoginStepEmblem(icon = Icons.Filled.Lock, accent = accent)

        Text(
            text = if (isRecoveryMode) "Recover Password" else "Your Password",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = if (isRecoveryMode) {
                "Enter the recovery code sent to ${recoveryEmailPattern ?: "your recovery email"}."
            } else {
                "Your account is protected with Telegram two-step verification."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = ext.subtleText,
            textAlign = TextAlign.Center
        )

        if (!isRecoveryMode) {
            if (!hint.isNullOrBlank()) {
                HonestStatusChip(label = "Hint: $hint", accentColor = accent)
            }

            OutlinedTextField(
                value = passwordInput,
                onValueChange = onPasswordChange,
                label = { Text("Cloud password") },
                singleLine = true,
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("login_password_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { if (!isSubmitting) onSubmitPassword() }
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_password_input")
            )

            Button(
                onClick = onSubmitPassword,
                enabled = !isSubmitting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("login_submit_password_btn"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = onAccent
                )
            ) {
                Text(if (isSubmitting) "Checking Password..." else "Unlock", fontWeight = FontWeight.Bold)
            }

            if (hasRecoveryEmail) {
                TextButton(
                    onClick = onStartRecovery,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("login_forgot_password_btn")
                ) {
                    Text(
                        text = "Forgot password? Recover via ${recoveryEmailPattern ?: "email"}",
                        color = accent
                    )
                }
            }
        } else {
            OutlinedTextField(
                value = recoveryCodeInput,
                onValueChange = onRecoveryCodeChange,
                label = { Text("Email recovery code") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = newRecoveryPasswordInput,
                onValueChange = onNewRecoveryPasswordChange,
                label = { Text("New cloud password (or blank to clear)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = newRecoveryHintInput,
                onValueChange = onNewRecoveryHintChange,
                label = { Text("New hint (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onExitRecovery,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Text("Back")
                }
                Button(
                    onClick = onSubmitRecovery,
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = onAccent
                    )
                ) {
                    Text("Reset Password", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SavedAccountsQuickCard(
    accounts: List<TelegramAccountSummary>,
    activeAccountId: String,
    accent: Color,
    onSwitchAccount: (String) -> Unit,
    onCancelAddAccount: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SIGNED-IN ACCOUNTS (${accounts.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onCancelAddAccount) {
                    Text("Return", color = accent)
                }
            }
            accounts.forEach { account ->
                val isCurrent = account.accountId == activeAccountId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .minimumInteractiveComponentSize()
                        .clickable { onSwitchAccount(account.accountId) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BlackMonogramTile(
                        name = account.displayName,
                        sizeDp = 34,
                        photoPath = account.profilePhotoPath
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = account.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val detail = listOfNotNull(
                            account.phoneMasked.takeIf { it.isNotBlank() },
                            account.username?.let { "@$it" }
                        ).joinToString(" · ")
                        if (detail.isNotBlank()) {
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.subtleText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = if (isCurrent) "Adding" else "Switch",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedReadyStep(
    auth: TdLibAuthState.Ready,
    accounts: List<TelegramAccountSummary>,
    activeAccountId: String,
    accent: Color,
    onAccent: Color,
    onContinueToChats: () -> Unit,
    onAddAccount: () -> Unit,
    onSwitchAccount: (String) -> Unit,
    onRemoveAccount: (String) -> Unit,
    onRequestLogout: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        BlackMonogramTile(
            name = auth.userDisplayName,
            sizeDp = 80,
            photoPath = auth.profilePhotoPath
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = auth.userDisplayName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = "Authenticated",
                tint = ext.success,
                modifier = Modifier.size(20.dp)
            )
        }

        Text(
            text = listOfNotNull(
                auth.username?.let { "@$it" },
                auth.phoneMasked.takeIf { it.isNotBlank() }
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = accent
        )

        HonestStatusChip(
            label = "MTPROTO AUTHENTICATED · TDLIB ENCRYPTED DB",
            accentColor = ext.success
        )

        if (accounts.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = ext.cardSurface,
                border = BorderStroke(1.dp, ext.cardBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "ACCOUNTS ON THIS DEVICE (${accounts.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    accounts.forEachIndexed { index, account ->
                        val isActive = account.accountId == activeAccountId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable(enabled = !isActive) { onSwitchAccount(account.accountId) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BlackMonogramTile(
                                name = account.displayName,
                                sizeDp = 38,
                                photoPath = account.profilePhotoPath
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = account.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOfNotNull(
                                        account.phoneMasked.takeIf { it.isNotBlank() },
                                        account.username?.let { "@$it" }
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isActive) accent else ext.subtleText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isActive) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Active account",
                                    tint = ext.success,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                TextButton(onClick = { onSwitchAccount(account.accountId) }) {
                                    Text("Switch", color = accent)
                                }
                                IconButton(
                                    onClick = { onRemoveAccount(account.accountId) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove ${account.displayName}",
                                        tint = ext.subtleText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        if (index < accounts.lastIndex) {
                            HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Button(
            onClick = onContinueToChats,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .minimumInteractiveComponentSize()
                .testTag("login_continue_chats_btn"),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = onAccent
            )
        ) {
            Text("Continue to Chats", fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = onAddAccount,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, accent),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("login_add_account_btn")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Add Another Account", color = accent, fontWeight = FontWeight.SemiBold)
        }

        OutlinedButton(
            onClick = onRequestLogout,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("login_logout_btn")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Logout,
                contentDescription = null,
                tint = ext.danger,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Log Out", color = ext.danger)
        }
    }
}

@Composable
private fun EnvironmentMissingStep(
    detail: String,
    accent: Color,
    onAccent: Color,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LoginStepEmblem(icon = Icons.Filled.ErrorOutline, accent = LocalBlackExtendedColors.current.warning)
        IntegrationBanner(
            title = "Telegram App API Credentials Needed",
            body = detail,
            tone = BannerTone.WARNING
        )
        Button(
            onClick = onRetry,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .minimumInteractiveComponentSize()
                .testTag("login_retry_btn"),
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
        ) {
            Text("Retry Initialization", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SessionErrorStep(
    message: String,
    accent: Color,
    onAccent: Color,
    onRetry: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LoginStepEmblem(icon = Icons.Filled.ErrorOutline, accent = ext.danger)
        IntegrationBanner(
            title = "TDLib Connection Interrupted",
            body = message,
            tone = BannerTone.WARNING
        )
        Button(
            onClick = onRetry,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .minimumInteractiveComponentSize()
                .testTag("login_retry_btn"),
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
        ) {
            Text("Reconnect to Telegram", fontWeight = FontWeight.Bold)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginPhoneStepPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        LoginContent(
            state = TelegramAuthUiState(
                authState = TdLibAuthState.WaitPhoneNumber,
                connectionState = TdLibConnectionState.CONNECTING,
                phoneInput = "1712345678"
            )
        )
    }
}
