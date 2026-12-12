package com.example.ui.auth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.HonestStatusChip
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.OtpCountdownBadge
import com.example.core.designsystem.OtpCountdownResendButton
import com.example.core.designsystem.OtpVerifyPulseButton
import com.example.core.designsystem.SectionHeader
import com.example.tdlib.TdLibAuthState
import com.example.ui.theme.LocalBlackExtendedColors

@Composable
fun TelegramAuthScreen(
    onBack: () -> Unit,
    viewModel: TelegramAuthViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalBlackExtendedColors.current
    val accent = ext.cyanAccent
    val onAccent = if (ext.isDark) Color(0xFF05070A) else Color.White
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showCountryPicker by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.uploadRegistrationProfilePhoto(uri)
    }

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            BlackMastheadBar(
                title = "Telegram Account",
                subtitle = state.connectionState.label,
                showBack = true,
                onBack = onBack,
                backTestTag = "tg_auth_back_btn",
                actions = {
                    IconButton(
                        onClick = viewModel::recheckEnvironment,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tg_recheck_btn")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Re-check TDLib session", tint = accent)
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(ext.voidBackground),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    IntegrationBanner(
                        title = stringResource(R.string.telegram_disclosure_title),
                        body = stringResource(R.string.telegram_disclosure_body),
                        tone = BannerTone.INFO
                    )
                }

                if (state.feedbackMessage != null) {
                    item {
                        IntegrationBanner(
                            title = "Telegram Status",
                            body = state.feedbackMessage ?: "",
                            tone = BannerTone.WARNING
                        )
                    }
                }

                item {
                    when (val auth = state.authState) {
                        is TdLibAuthState.EnvironmentIncomplete -> {
                            IntegrationBanner(
                                title = "App API Credentials Needed",
                                body = auth.detail,
                                tone = BannerTone.WARNING
                            )
                        }

                        TdLibAuthState.Uninitialized,
                        TdLibAuthState.WaitTdlibParameters,
                        TdLibAuthState.LoggingOut,
                        TdLibAuthState.Closing -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(26.dp), color = accent)
                                Column {
                                    Text(
                                        text = when (auth) {
                                            TdLibAuthState.LoggingOut -> "Signing out of Telegram..."
                                            TdLibAuthState.Closing -> "Closing TDLib database..."
                                            else -> "Connecting to Telegram..."
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Applying Keystore-protected DB encryption key & TDLib parameters.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.subtleText
                                    )
                                }
                            }
                        }

                        TdLibAuthState.Closed -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("TDLib Session Closed", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Tap below to start a fresh Telegram MTProto session.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText
                                )
                                Button(
                                    onClick = viewModel::recheckEnvironment,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .minimumInteractiveComponentSize(),
                                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                                ) {
                                    Text("Restart TDLib Session", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        is TdLibAuthState.Error -> {
                            IntegrationBanner(
                                title = "TDLib Error",
                                body = auth.message,
                                tone = BannerTone.WARNING
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = viewModel::recheckEnvironment,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .minimumInteractiveComponentSize(),
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                            ) {
                                Text("Retry Initialization", fontWeight = FontWeight.Bold)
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
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Text(
                                    text = "Your phone number",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Select your country code and enter your Telegram phone number.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText,
                                    textAlign = TextAlign.Center
                                )
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .minimumInteractiveComponentSize()
                                        .clickable { showCountryPicker = true }
                                        .testTag("tg_country_selector"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = ext.cardSurface,
                                    border = BorderStroke(1.dp, ext.cardBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(state.selectedCountry.flagEmoji, fontSize = 22.sp)
                                        Text(
                                            text = state.selectedCountry.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = state.selectedCountry.dialCode,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = accent,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Choose country", tint = ext.subtleText)
                                    }
                                }

                                OutlinedTextField(
                                    value = state.phoneInput,
                                    onValueChange = viewModel::updatePhone,
                                    label = { Text("Phone Number (${state.selectedCountry.dialCode})") },
                                    placeholder = { Text(state.selectedCountry.exampleHint) },
                                    prefix = { Text("${state.selectedCountry.dialCode} ", color = accent, fontWeight = FontWeight.Bold) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tg_phone_input")
                                )

                                Button(
                                    onClick = viewModel::submitPhone,
                                    enabled = !state.isSubmitting,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("tg_submit_phone_btn"),
                                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                                ) {
                                    Text(if (state.isSubmitting) "Sending Code..." else "Continue", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        is TdLibAuthState.WaitCode -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Sms, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
                                }
                                Text("Enter code", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Code sent to ${auth.phoneNumberMasked} via ${auth.deliveryMethod}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText,
                                    textAlign = TextAlign.Center
                                )
                                OutlinedTextField(
                                    value = state.otpInput,
                                    onValueChange = viewModel::updateOtp,
                                    label = { Text("Telegram Code") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tg_otp_input")
                                )
                                OtpVerifyPulseButton(
                                    text = if (state.isSubmitting) "Verifying..." else "Verify OTP",
                                    onClick = viewModel::submitOtp,
                                    enabled = !state.isSubmitting,
                                    isSubmitting = state.isSubmitting,
                                    isCodeReady = state.otpInput.length >= 5,
                                    accent = accent,
                                    onAccent = onAccent,
                                    buttonHeight = 52.dp,
                                    cornerRadius = 14.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                    buttonTestTag = "tg_submit_otp_btn"
                                )
                                if (!auth.canResend && state.resendCountdownSec > 0) {
                                    OtpCountdownBadge(
                                        countdownSec = state.resendCountdownSec,
                                        accent = accent
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (auth.canResend) {
                                        OtpCountdownResendButton(
                                            countdownSec = state.resendCountdownSec,
                                            isSubmitting = state.isSubmitting,
                                            accent = accent,
                                            onClick = viewModel::resendCode,
                                            modifier = Modifier.weight(1f),
                                            buttonTestTag = "tg_resend_otp_btn"
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = viewModel::recheckEnvironment,
                                        enabled = !state.isSubmitting,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Text("Change Phone")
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
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Email, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
                                }
                                Text("Add Email", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Please enter your valid email address to protect your account.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText,
                                    textAlign = TextAlign.Center
                                )
                                OutlinedTextField(
                                    value = state.emailInput,
                                    onValueChange = viewModel::updateEmail,
                                    label = { Text("Your email") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tg_email_input")
                                )
                                Button(
                                    onClick = viewModel::submitEmail,
                                    enabled = !state.isSubmitting,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("tg_submit_email_btn"),
                                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                                ) {
                                    Text(if (state.isSubmitting) "Sending..." else "Continue", fontWeight = FontWeight.Bold)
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
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.MarkEmailRead, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
                                }
                                Text("Verify Email", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Enter the code sent to ${auth.emailPattern.ifBlank { "your email" }}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText,
                                    textAlign = TextAlign.Center
                                )
                                OutlinedTextField(
                                    value = state.emailCodeInput,
                                    onValueChange = viewModel::updateEmailCode,
                                    label = { Text("Email Verification Code") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tg_email_code_input")
                                )
                                Button(
                                    onClick = viewModel::submitEmailCode,
                                    enabled = !state.isSubmitting,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("tg_submit_email_code_btn"),
                                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                                ) {
                                    Text(if (state.isSubmitting) "Verifying..." else "Verify Email", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        is TdLibAuthState.WaitRegistration -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("Your Info", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                if (auth.termsOfServiceText.isNotBlank()) {
                                    Text(
                                        text = auth.termsOfServiceText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.subtleText,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                OutlinedTextField(
                                    value = state.firstNameInput,
                                    onValueChange = viewModel::updateFirstName,
                                    label = { Text("First Name (Required)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tg_reg_first_input")
                                )
                                OutlinedTextField(
                                    value = state.lastNameInput,
                                    onValueChange = viewModel::updateLastName,
                                    label = { Text("Last Name (Optional)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tg_reg_last_input")
                                )
                                Button(
                                    onClick = viewModel::submitRegistration,
                                    enabled = !state.isSubmitting,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("tg_submit_reg_btn"),
                                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                                ) {
                                    Text(if (state.isSubmitting) "Creating Account..." else "Create Telegram Account", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = viewModel::editPhoneNumber,
                                    enabled = !state.isSubmitting,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                ) {
                                    Text("Wrong Number?")
                                }
                            }
                        }

                        is TdLibAuthState.WaitPassword -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
                                }
                                Text("Your Password", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Your account is protected with a Telegram cloud password.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText,
                                    textAlign = TextAlign.Center
                                )
                                if (!auth.hint.isNullOrBlank()) {
                                    Text(
                                        text = "Password Hint: ${auth.hint}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = accent
                                    )
                                }
                                if (!state.isRecoveryMode) {
                                    OutlinedTextField(
                                        value = state.passwordInput,
                                        onValueChange = viewModel::updatePassword,
                                        label = { Text("Cloud Password") },
                                        singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("tg_2fa_input")
                                    )
                                    Button(
                                        onClick = viewModel::submitPassword,
                                        enabled = !state.isSubmitting,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("tg_submit_2fa_btn"),
                                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                                    ) {
                                        Text(if (state.isSubmitting) "Checking Password..." else "Unlock Account", fontWeight = FontWeight.Bold)
                                    }
                                    if (auth.hasRecoveryEmailAddress) {
                                        TextButton(
                                            onClick = viewModel::startPasswordRecovery,
                                            modifier = Modifier.align(Alignment.End)
                                        ) {
                                            Text(
                                                text = "Forgot password? Recover via ${auth.recoveryEmailPattern ?: "email"}",
                                                color = accent
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Enter the recovery code sent to ${state.recoveryEmailPattern ?: auth.recoveryEmailPattern ?: "your recovery email"}.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = accent
                                    )
                                    OutlinedTextField(
                                        value = state.recoveryCodeInput,
                                        onValueChange = viewModel::updateRecoveryCode,
                                        label = { Text("Email Recovery Code") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = state.newRecoveryPasswordInput,
                                        onValueChange = viewModel::updateNewRecoveryPassword,
                                        label = { Text("New Cloud Password (or blank to clear)") },
                                        singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = state.newRecoveryHintInput,
                                        onValueChange = viewModel::updateNewRecoveryHint,
                                        label = { Text("New Hint (Optional)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = viewModel::exitRecoveryMode,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Back")
                                        }
                                        Button(
                                            onClick = viewModel::submitPasswordRecovery,
                                            enabled = !state.isSubmitting,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                                        ) {
                                            Text("Reset Password")
                                        }
                                    }
                                }
                            }
                        }

                        is TdLibAuthState.Ready -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    BlackMonogramTile(
                                        name = auth.userDisplayName,
                                        sizeDp = 60
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = auth.userDisplayName,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Icon(
                                                imageVector = Icons.Filled.VerifiedUser,
                                                contentDescription = "Authenticated",
                                                tint = ext.success,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Text(
                                            text = listOfNotNull(
                                                auth.username?.let { "@$it" },
                                                auth.phoneMasked.takeIf { it.isNotBlank() }
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = accent
                                        )
                                    }
                                }
                                HonestStatusChip(
                                    label = "MTPROTO AUTHENTICATED · TDLIB ENCRYPTED DB",
                                    accentColor = ext.success
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            photoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Filled.AddAPhoto, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Set Photo")
                                    }
                                    OutlinedButton(
                                        onClick = { showLogoutConfirm = true },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("tg_logout_btn")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = ext.danger)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Log Out", color = ext.danger)
                                    }
                                }
                                Button(
                                    onClick = onBack,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .minimumInteractiveComponentSize(),
                                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                                ) {
                                    Text("Open Chats", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                val env = state.environment
                if (env != null) {
                    item {
                        HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                        Spacer(modifier = Modifier.height(14.dp))
                        SectionHeader(title = "TDLib Runtime & App API Check")
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ChecklistRow("TELEGRAM_API_ID configured (my.telegram.org)", env.apiIdConfigured)
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                                ChecklistRow("TELEGRAM_API_HASH configured (Secrets / .env)", env.apiHashConfigured)
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                                ChecklistRow("Native TDLib (${env.tdlibVersion}) loaded (libtdjsonjava.so)", env.nativeLibraryLoaded)
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                                Text(
                                    text = "Keystore-Encrypted DB Path: ${env.databaseEncryptedPath}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.subtleText
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCountryPicker) {
        CountryPickerBottomSheet(
            selectedCountry = state.selectedCountry,
            onSelectCountry = viewModel::selectCountry,
            onDismiss = { showCountryPicker = false }
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            containerColor = ext.elevatedSurface,
            title = { Text("Log Out of Telegram?") },
            text = {
                Text("TDLib will sign out of this MTProto session and clear local Telegram session data.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirm = false
                        viewModel.logout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger, contentColor = Color.White)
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
private fun ChecklistRow(label: String, passed: Boolean) {
    val ext = LocalBlackExtendedColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (passed) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
            contentDescription = if (passed) "Ready" else "Missing",
            tint = if (passed) ext.success else ext.warning,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
