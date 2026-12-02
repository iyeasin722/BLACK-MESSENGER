package com.example.ui.auth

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.SectionHeader
import com.example.ui.theme.LocalBlackExtendedColors

@Composable
fun BlackAuthScreen(
    onBack: () -> Unit,
    viewModel: BlackAuthViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalBlackExtendedColors.current
    val onAccent = if (ext.isDark) Color(0xFF05070A) else Color.White

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            BlackMastheadBar(
                title = "BLACK ACCOUNT",
                subtitle = state.signedInUsername?.let { "@$it" } ?: "INDEPENDENT REST + WSS",
                showBack = true,
                onBack = onBack,
                backTestTag = "black_auth_back_btn"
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
                        title = "Independent BLACK Identity",
                        body = "Authenticates against your Node.js + TypeScript + PostgreSQL backend via HTTPS and stores JWTs encrypted with Android Keystore AES-256-GCM.",
                        tone = BannerTone.SECURITY
                    )
                }

                if (state.signedInUsername != null) {
                    item {
                        SectionHeader(title = "Active BLACK Session")
                        Spacer(modifier = Modifier.padding(top = 6.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.success.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Signed in as @${state.signedInUsername}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.success,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "WebSocket status: ${if (state.wsConnected) "Connected" else "Standby"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText
                                )
                                OutlinedButton(
                                    onClick = viewModel::logout,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("black_logout_btn")
                                ) {
                                    Text("Sign Out & Wipe Encrypted Tokens", color = ext.danger)
                                }
                            }
                        }
                    }
                }

                if (state.statusMessage != null) {
                    item {
                        IntegrationBanner(
                            title = if (state.isError) "Authentication Notice" else "Session Update",
                            body = state.statusMessage ?: "",
                            tone = if (state.isError) BannerTone.WARNING else BannerTone.SECURITY
                        )
                    }
                }

                item {
                    SectionHeader(
                        title = if (state.isRegisterMode) "Register BLACK Account" else "Sign In to BLACK"
                    )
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
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(false to "Login", true to "Register").forEach { (isReg, label) ->
                                    val selected = state.isRegisterMode == isReg
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .minimumInteractiveComponentSize()
                                            .clickable { viewModel.setRegisterMode(isReg) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) ext.cyanAccent.copy(alpha = 0.16f) else ext.elevatedSurface,
                                        border = BorderStroke(1.dp, if (selected) ext.cyanAccent else ext.cardBorder)
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) ext.cyanAccent else ext.subtleText,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = state.username,
                                onValueChange = viewModel::updateUsername,
                                label = { Text("Username") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("black_username_input")
                            )

                            if (state.isRegisterMode) {
                                OutlinedTextField(
                                    value = state.email,
                                    onValueChange = viewModel::updateEmail,
                                    label = { Text("Email Address") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("black_email_input")
                                )
                                OutlinedTextField(
                                    value = state.displayName,
                                    onValueChange = viewModel::updateDisplayName,
                                    label = { Text("Display Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            OutlinedTextField(
                                value = state.password,
                                onValueChange = viewModel::updatePassword,
                                label = { Text("Password (min 8 chars)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("black_password_input")
                            )

                            Button(
                                onClick = viewModel::submit,
                                enabled = !state.isSubmitting,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("black_auth_submit_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ext.cyanAccent,
                                    contentColor = onAccent
                                )
                            ) {
                                if (state.isSubmitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = onAccent
                                    )
                                } else {
                                    Text(if (state.isRegisterMode) "Create BLACK Account" else "Sign In to BLACK")
                                }
                            }
                        }
                    }
                }

                item {
                    SectionHeader(title = "BLACK Backend Server (HTTPS)")
                    Spacer(modifier = Modifier.padding(top = 6.dp))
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
                            OutlinedTextField(
                                value = state.baseUrl,
                                onValueChange = viewModel::updateBaseUrl,
                                label = { Text("HTTPS Base URL") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(
                                onClick = viewModel::saveEndpointUrl,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                            ) {
                                Text("Save HTTPS Endpoint", color = ext.cyanAccent)
                            }
                        }
                    }
                }
            }
        }
    }
}
