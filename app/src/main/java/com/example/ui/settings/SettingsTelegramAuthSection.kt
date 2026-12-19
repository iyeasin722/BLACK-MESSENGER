package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Sms
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.HonestStatusChip
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.OtpCountdownBadge
import com.example.core.designsystem.OtpCountdownResendButton
import com.example.core.designsystem.OtpVerifyPulseButton
import com.example.tdlib.CountryDialEntry
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibDtoMappers
import com.example.ui.auth.CountryPickerBottomSheet
import com.example.ui.theme.LocalBlackExtendedColors

@Composable
internal fun SettingsTelegramAuthSection(
    state: SettingsUiState,
    onSelectCountry: (CountryDialEntry) -> Unit,
    onPhoneChange: (String) -> Unit,
    onSubmitPhone: () -> Unit,
    onOtpChange: (String) -> Unit,
    onSubmitOtp: () -> Unit,
    onResendOtp: () -> Unit,
    onEditPhone: () -> Unit,
    onEmailChange: (String) -> Unit,
    onSubmitEmail: () -> Unit,
    onEmailCodeChange: (String) -> Unit,
    onSubmitEmailCode: () -> Unit,
    onFirstNameChange: (String) -> Unit,
    onLastNameChange: (String) -> Unit,
    onSubmitRegistration: () -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmitPassword: () -> Unit,
    onRestartSession: () -> Unit,
    onCancelAddAccount: () -> Unit,
    onDismissAuthError: () -> Unit,
    onOpenFullAuth: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val accent = ext.cyanAccent
    val onAccent = if (ext.isDark) Color(0xFF05070A) else Color.White
    var showCountryPicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .testTag("settings_tdlib_auth_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Telegram TDLib Sign-In",
                    style = MaterialTheme.typography.titleSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Official MTProto phone & OTP authentication",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.subtleText
                )
            }
            HonestStatusChip(
                label = state.tdConnectionLabel,
                accentColor = accent
            )
        }

        if (state.authErrorMessage != null) {
            IntegrationBanner(
                title = "Telegram Auth Notice",
                body = state.authErrorMessage,
                tone = BannerTone.WARNING,
                onDismiss = onDismissAuthError
            )
        }

        when (val auth = state.tdAuthState) {
            is TdLibAuthState.EnvironmentIncomplete -> {
                IntegrationBanner(
                    title = "Telegram API Credentials Needed",
                    body = auth.detail,
                    tone = BannerTone.WARNING
                )
                OutlinedButton(
                    onClick = onRestartSession,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_auth_retry_btn")
                ) {
                    Text("Re-check TDLib Configuration", color = accent, fontWeight = FontWeight.SemiBold)
                }
            }

            TdLibAuthState.Uninitialized,
            TdLibAuthState.WaitTdlibParameters,
            TdLibAuthState.LoggingOut,
            TdLibAuthState.Closing -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.4.dp, color = accent)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (auth) {
                                TdLibAuthState.LoggingOut -> "Signing out of Telegram..."
                                TdLibAuthState.Closing -> "Closing TDLib database..."
                                else -> "Connecting to Telegram TDLib..."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Initializing Keystore-encrypted MTProto session.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.subtleText
                        )
                    }
                }
            }

            TdLibAuthState.Closed,
            is TdLibAuthState.Error -> {
                val errText = (auth as? TdLibAuthState.Error)?.message
                    ?: "TDLib session is closed. Restart to sign in with your phone number."
                IntegrationBanner(
                    title = "TDLib Session Inactive",
                    body = errText,
                    tone = BannerTone.WARNING
                )
                Button(
                    onClick = onRestartSession,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("settings_auth_retry_btn")
                ) {
                    Text("Restart TDLib Session", fontWeight = FontWeight.Bold)
                }
            }

            TdLibAuthState.WaitPhoneNumber -> {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .minimumInteractiveComponentSize()
                        .clickable { showCountryPicker = true }
                        .testTag("settings_auth_country_selector"),
                    shape = RoundedCornerShape(12.dp),
                    color = ext.elevatedSurface,
                    border = BorderStroke(1.dp, ext.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(state.selectedCountry.flagEmoji, fontSize = 20.sp)
                        Text(
                            text = state.selectedCountry.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = state.selectedCountry.dialCode,
                            style = MaterialTheme.typography.labelLarge,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Choose country code",
                            tint = ext.subtleText
                        )
                    }
                }

                OutlinedTextField(
                    value = state.phoneInput,
                    onValueChange = onPhoneChange,
                    label = { Text("Phone Number (${state.selectedCountry.dialCode})") },
                    placeholder = { Text(state.selectedCountry.exampleHint) },
                    prefix = { Text("${state.selectedCountry.dialCode} ", color = accent, fontWeight = FontWeight.Bold) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (!state.isAuthSubmitting) onSubmitPhone() }
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_auth_phone_input")
                )

                Button(
                    onClick = onSubmitPhone,
                    enabled = !state.isAuthSubmitting,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("settings_auth_submit_phone_btn")
                ) {
                    if (state.isAuthSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = onAccent
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = if (state.isAuthSubmitting) "Sending OTP Code..." else "Continue with Phone",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            is TdLibAuthState.WaitCode -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Sms,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enter Telegram Code",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = auth.deliveryInstruction.ifBlank {
                                "Telegram sent a verification code to ${auth.phoneNumberMasked} via ${auth.deliveryMethod}."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.subtleText
                        )
                    }
                }

                val isVariableCode = auth.isTextCode || auth.codeLength == 0
                val expectedLen = auth.codeLength.takeIf { it in 4..8 } ?: 5
                OutlinedTextField(
                    value = state.otpInput,
                    onValueChange = onOtpChange,
                    label = {
                        Text(if (auth.isTextCode) "Verification Word or Phrase" else "Verification Code")
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (auth.isTextCode) KeyboardType.Text else KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (!state.isAuthSubmitting && state.otpInput.isNotBlank()) onSubmitOtp() }
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_auth_otp_input")
                )

                OtpVerifyPulseButton(
                    text = if (state.isAuthSubmitting) "Verifying..." else "Verify Code",
                    onClick = onSubmitOtp,
                    enabled = !state.isAuthSubmitting && state.otpInput.isNotBlank(),
                    isSubmitting = state.isAuthSubmitting,
                    isCodeReady = if (isVariableCode) {
                        state.otpInput.isNotBlank()
                    } else {
                        state.otpInput.length >= expectedLen
                    },
                    accent = accent,
                    onAccent = onAccent,
                    buttonHeight = 50.dp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.fillMaxWidth(),
                    buttonTestTag = "settings_auth_submit_otp_btn"
                )

                if (!auth.canResend) {
                    Text(
                        text = TdLibDtoMappers.formatNoResendExplanation(auth.deliveryMethod),
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.subtleText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (state.resendCountdownSec > 0) {
                        OtpCountdownBadge(
                            countdownSec = state.resendCountdownSec,
                            accent = accent
                        )
                    }
                } else if (!auth.nextDeliveryMethod.isNullOrBlank()) {
                    Text(
                        text = "Resend option: ${auth.nextDeliveryMethod}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.subtleText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (auth.canResend) {
                        OtpCountdownResendButton(
                            countdownSec = state.resendCountdownSec,
                            isSubmitting = state.isAuthSubmitting,
                            accent = accent,
                            onClick = onResendOtp,
                            modifier = Modifier.weight(1f),
                            buttonTestTag = "settings_auth_resend_otp_btn"
                        )
                    }
                    OutlinedButton(
                        onClick = onEditPhone,
                        enabled = !state.isAuthSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("settings_auth_change_phone_btn")
                    ) {
                        Text("Change Phone")
                    }
                }
            }

            is TdLibAuthState.WaitEmailAddress -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.Email, contentDescription = null, tint = accent)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Add Recovery Email", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Required by Telegram to protect this login.", style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
                    }
                }
                OutlinedTextField(
                    value = state.emailInput,
                    onValueChange = onEmailChange,
                    label = { Text("Email Address") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (!state.isAuthSubmitting) onSubmitEmail() }),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_auth_email_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onEditPhone,
                        enabled = !state.isAuthSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) {
                        Text("Change Phone")
                    }
                    Button(
                        onClick = onSubmitEmail,
                        enabled = !state.isAuthSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("settings_auth_submit_email_btn")
                    ) {
                        Text(if (state.isAuthSubmitting) "Sending..." else "Continue", fontWeight = FontWeight.Bold)
                    }
                }
            }

            is TdLibAuthState.WaitEmailCode -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.MarkEmailRead, contentDescription = null, tint = accent)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Verify Email Code", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Code sent to ${auth.emailPattern}.", style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
                    }
                }
                OutlinedTextField(
                    value = state.emailCodeInput,
                    onValueChange = onEmailCodeChange,
                    label = { Text("Email Verification Code") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (!state.isAuthSubmitting) onSubmitEmailCode() }),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_auth_email_code_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onEditPhone,
                        enabled = !state.isAuthSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) {
                        Text("Change Phone")
                    }
                    Button(
                        onClick = onSubmitEmailCode,
                        enabled = !state.isAuthSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("settings_auth_submit_email_code_btn")
                    ) {
                        Text(if (state.isAuthSubmitting) "Verifying..." else "Verify", fontWeight = FontWeight.Bold)
                    }
                }
            }

            is TdLibAuthState.WaitRegistration -> {
                var showTermsDialog by remember { mutableStateOf(false) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = accent)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Create Telegram Account", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Enter your name to finish Telegram sign-up.", style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
                    }
                }
                OutlinedTextField(
                    value = state.regFirstNameInput,
                    onValueChange = onFirstNameChange,
                    label = { Text("First Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_auth_reg_first_name_input")
                )
                OutlinedTextField(
                    value = state.regLastNameInput,
                    onValueChange = onLastNameChange,
                    label = { Text("Last Name (Optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (auth.minUserAge > 0) {
                    Text(
                        text = "Minimum age requirement: ${auth.minUserAge}+",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.subtleText
                    )
                }
                if (auth.termsOfServiceText.isNotBlank()) {
                    Text(
                        text = auth.termsOfServiceText,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onEditPhone,
                        enabled = !state.isAuthSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) {
                        Text("Change Phone")
                    }
                    Button(
                        onClick = {
                            if (auth.showTermsPopup &&
                                auth.termsOfServiceText.isNotBlank() &&
                                state.regFirstNameInput.trim().isNotEmpty()
                            ) {
                                showTermsDialog = true
                            } else {
                                onSubmitRegistration()
                            }
                        },
                        enabled = !state.isAuthSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("settings_auth_submit_reg_btn")
                    ) {
                        Text(if (state.isAuthSubmitting) "Creating..." else "Complete Sign-Up", fontWeight = FontWeight.Bold)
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
                                    onSubmitRegistration()
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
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

            is TdLibAuthState.WaitPassword -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = accent)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Two-Step Verification", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = auth.hint?.takeIf { it.isNotBlank() }?.let { "Hint: $it" }
                                ?: "Enter your Telegram cloud 2FA password.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.subtleText
                        )
                    }
                }
                OutlinedTextField(
                    value = state.twoFactorPasswordInput,
                    onValueChange = onPasswordChange,
                    label = { Text("Cloud Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (!state.isAuthSubmitting) onSubmitPassword() }),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_auth_password_input")
                )
                Button(
                    onClick = onSubmitPassword,
                    enabled = !state.isAuthSubmitting,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("settings_auth_submit_password_btn")
                ) {
                    Text(if (state.isAuthSubmitting) "Unlocking..." else "Unlock Telegram Account", fontWeight = FontWeight.Bold)
                }
                if (auth.hasRecoveryEmailAddress) {
                    TextButton(
                        onClick = onOpenFullAuth,
                        modifier = Modifier
                            .align(Alignment.End)
                            .minimumInteractiveComponentSize()
                    ) {
                        Text("Recover 2FA password", color = accent)
                    }
                }
            }

            is TdLibAuthState.Ready -> Unit
        }

        if (state.accounts.isNotEmpty() && state.tdAuthState !is TdLibAuthState.Ready) {
            OutlinedButton(
                onClick = onCancelAddAccount,
                enabled = !state.isAuthSubmitting,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("settings_auth_cancel_add_btn")
            ) {
                Text("Cancel & Return to Saved Account", color = ext.subtleText)
            }
        }
    }

    if (showCountryPicker) {
        CountryPickerBottomSheet(
            selectedCountry = state.selectedCountry,
            onSelectCountry = onSelectCountry,
            onDismiss = { showCountryPicker = false }
        )
    }
}
