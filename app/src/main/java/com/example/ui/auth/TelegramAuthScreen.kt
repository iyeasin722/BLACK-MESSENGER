package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.HonestStatusChip
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.SectionHeader
import com.example.tdlib.TdLibAuthState
import com.example.ui.theme.LocalBlackExtendedColors

private val QUICK_COUNTRY_CODES = listOf(
    "+880" to "BD +880",
    "+1" to "US +1",
    "+44" to "UK +44",
    "+91" to "IN +91",
    "+971" to "AE +971"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelegramAuthScreen(
    onBack: () -> Unit,
    viewModel: TelegramAuthViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalBlackExtendedColors.current
    val accent = ext.telegramAccent
    val onAccent = if (ext.isDark) Color(0xFF05070A) else Color.White
    var showLogoutConfirm by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            BlackMastheadBar(
                title = "TELEGRAM TDLIB",
                subtitle = state.connectionState.label.uppercase(),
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
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            title = "TDLib MTProto Response",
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
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                color = ext.cardSurface,
                                border = BorderStroke(1.dp, ext.cardBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = accent)
                                    Column {
                                        Text(
                                            text = when (auth) {
                                                TdLibAuthState.LoggingOut -> "Signing out of Telegram..."
                                                TdLibAuthState.Closing -> "Closing TDLib database..."
                                                else -> "Initializing TDLib MTProto Engine..."
                                            },
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "Applying Keystore-protected DB encryption key & TDLib parameters.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.subtleText
                                        )
                                    }
                                }
                            }
                        }

                        TdLibAuthState.Closed -> {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                color = ext.cardSurface,
                                border = BorderStroke(1.dp, ext.cardBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("TDLib Session Closed", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Tap below to start a fresh Telegram MTProto session.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.subtleText
                                    )
                                    Button(
                                        onClick = viewModel::recheckEnvironment,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize(),
                                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                                    ) {
                                        Text("Restart TDLib Session")
                                    }
                                }
                            }
                        }

                        is TdLibAuthState.Error -> {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                color = ext.cardSurface,
                                border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.45f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("TDLib Error", style = MaterialTheme.typography.titleMedium, color = ext.danger)
                                    Text(auth.message, style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
                                    Button(
                                        onClick = viewModel::recheckEnvironment,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize(),
                                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                                    ) {
                                        Text("Retry Initialization")
                                    }
                                }
                            }
                        }

                        TdLibAuthState.WaitPhoneNumber -> {
                            SectionHeader(title = "Phone Number Authentication")
                            Spacer(modifier = Modifier.padding(top = 6.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                color = ext.cardSurface,
                                border = BorderStroke(1.dp, ext.cardBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Confirm your country code and enter your Telegram phone number.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.subtleText
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        QUICK_COUNTRY_CODES.forEach { (code, label) ->
                                            val selected = state.countryCodeInput == code
                                            Surface(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .minimumInteractiveComponentSize()
                                                    .clickable { viewModel.updateCountryCode(code) },
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (selected) accent.copy(alpha = 0.16f) else ext.elevatedSurface,
                                                border = BorderStroke(1.dp, if (selected) accent else ext.cardBorder)
                                            ) {
                                                Box(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (selected) accent else ext.subtleText
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = state.countryCodeInput,
                                            onValueChange = viewModel::updateCountryCode,
                                            label = { Text("Code") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            modifier = Modifier
                                                .width(104.dp)
                                                .testTag("tg_country_code_input")
                                        )
                                        OutlinedTextField(
                                            value = state.phoneInput,
                                            onValueChange = viewModel::updatePhone,
                                            label = { Text("Phone Number") },
                                            placeholder = { Text("1XXXXXXXXX") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("tg_phone_input")
                                        )
                                    }
                                    Button(
                                        onClick = viewModel::submitPhone,
                                        enabled = !state.isSubmitting,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("tg_submit_phone_btn"),
                                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                                    ) {
                                        Text(if (state.isSubmitting) "Sending Code..." else "Send Verification Code")
                                    }
                                }
                            }
                        }

                        is TdLibAuthState.WaitCode -> {
                            SectionHeader(title = "OTP Verification")
                            Spacer(modifier = Modifier.padding(top = 6.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                color = ext.cardSurface,
                                border = BorderStroke(1.dp, ext.cardBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Code sent to ${auth.phoneNumberMasked} via ${auth.deliveryMethod}" +
                                            if (auth.timeoutSec > 0) " (${auth.timeoutSec}s timeout)" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.subtleText
                                    )
                                    OutlinedTextField(
                                        value = state.otpInput,
                                        onValueChange = viewModel::updateOtp,
                                        label = { Text("Telegram Code") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("tg_otp_input")
                                    )
                                    Button(
                                        onClick = viewModel::submitOtp,
                                        enabled = !state.isSubmitting,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("tg_submit_otp_btn"),
                                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                                    ) {
                                        Text(if (state.isSubmitting) "Verifying..." else "Verify OTP")
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = viewModel::resendCode,
                                            enabled = !state.isSubmitting,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                        ) {
                                            Text("Resend Code")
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
                        }

                        is TdLibAuthState.WaitRegistration -> {
                            SectionHeader(title = "Complete Telegram Registration")
                            Spacer(modifier = Modifier.padding(top = 6.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                color = ext.cardSurface,
                                border = BorderStroke(1.dp, ext.cardBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (auth.termsOfServiceText.isNotBlank()) {
                                        Text(
                                            text = auth.termsOfServiceText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.subtleText
                                        )
                                    }
                                    OutlinedTextField(
                                        value = state.firstNameInput,
                                        onValueChange = viewModel::updateFirstName,
                                        label = { Text("First Name (Required)") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("tg_reg_first_input")
                                    )
                                    OutlinedTextField(
                                        value = state.lastNameInput,
                                        onValueChange = viewModel::updateLastName,
                                        label = { Text("Last Name (Optional)") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("tg_reg_last_input")
                                    )
                                    Button(
                                        onClick = viewModel::submitRegistration,
                                        enabled = !state.isSubmitting,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize(),
                                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                                    ) {
                                        Text("Create Telegram Account")
                                    }
                                }
                            }
                        }

                        is TdLibAuthState.WaitPassword -> {
                            SectionHeader(title = "Two-Step Verification")
                            Spacer(modifier = Modifier.padding(top = 6.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                color = ext.cardSurface,
                                border = BorderStroke(1.dp, ext.cardBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.Lock, contentDescription = null, tint = accent)
                                        Text(
                                            text = "Your account is protected with a Telegram cloud password.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.subtleText
                                        )
                                    }
                                    if (!auth.hint.isNullOrBlank()) {
                                        Text(
                                            text = "Password Hint: ${auth.hint}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = accent
                                        )
                                    }
                                    if (auth.hasRecoveryEmailAddress && !auth.recoveryEmailPattern.isNullOrBlank()) {
                                        Text(
                                            text = "Recovery Email: ${auth.recoveryEmailPattern}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.subtleText
                                        )
                                    }
                                    OutlinedTextField(
                                        value = state.passwordInput,
                                        onValueChange = viewModel::updatePassword,
                                        label = { Text("Cloud Password") },
                                        singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("tg_2fa_input")
                                    )
                                    Button(
                                        onClick = viewModel::submitPassword,
                                        enabled = !state.isSubmitting,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("tg_submit_2fa_btn"),
                                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                                    ) {
                                        Text(if (state.isSubmitting) "Checking Password..." else "Unlock Account")
                                    }
                                }
                            }
                        }

                        is TdLibAuthState.Ready -> {
                            SectionHeader(title = "Active Telegram Session")
                            Spacer(modifier = Modifier.padding(top = 6.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                color = ext.cardSurface,
                                border = BorderStroke(1.dp, ext.success.copy(alpha = 0.45f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.VerifiedUser,
                                            contentDescription = "Authenticated",
                                            tint = ext.success,
                                            modifier = Modifier.size(32.dp)
                                        )
                                        Column {
                                            Text(
                                                text = auth.userDisplayName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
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
                                        label = "MTPROTO AUTHENTICATED · ISOLATED TDLIB DB",
                                        accentColor = ext.success
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = onBack,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize(),
                                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                                        ) {
                                            Text("Open Chats")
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
                                }
                            }
                        }
                    }
                }

                val env = state.environment
                if (env != null) {
                    item {
                        SectionHeader(title = "TDLib Runtime & App API Check")
                        Spacer(modifier = Modifier.padding(top = 6.dp))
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

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            containerColor = ext.elevatedSurface,
            title = { Text("Log Out of Telegram Mode?") },
            text = {
                Text("TDLib will sign out of this MTProto session and clear local Telegram session data without affecting BLACK Mode.")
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
