package com.example.ui.calls

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.HonestStatusChip
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.SignalPulseDot
import com.example.ui.theme.LocalBlackExtendedColors

@Composable
fun CallsScreen(
    onBack: () -> Unit = {},
    onOpenTelegramAuth: () -> Unit = {},
    onOpenArchitecture: () -> Unit = {},
    viewModel: CallsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CallsScreenContent(
        state = state,
        onBack = onBack,
        onOpenTelegramAuth = onOpenTelegramAuth,
        onOpenArchitecture = onOpenArchitecture
    )
}

@Composable
fun CallsScreenContent(
    state: CallsUiState,
    onBack: () -> Unit = {},
    onOpenTelegramAuth: () -> Unit = {},
    onOpenArchitecture: () -> Unit = {}
) {
    val ext = LocalBlackExtendedColors.current

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            BlackMastheadBar(
                title = "TELEGRAM CALLS",
                subtitle = state.accountLabel.uppercase(),
                showBack = true,
                onBack = onBack,
                backTestTag = "calls_back_btn"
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
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    IntegrationBanner(
                        title = "Telegram MTProto VoIP Boundary",
                        body = stringResource(R.string.calls_future_notice),
                        tone = BannerTone.WARNING
                    )
                }

                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("telegram_calls_capability_card"),
                        shape = MaterialTheme.shapes.extraLarge,
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.telegramAccent.copy(alpha = 0.40f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(ext.warning.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Call,
                                            contentDescription = "Telegram Calling Status",
                                            tint = ext.warning
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "Telegram Voice & Video Calling",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "TDLib ${state.telegramCapability.tdlibVersion} · ${state.connectionState.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.cyanAccent
                                        )
                                    }
                                }
                                SignalPulseDot(
                                    color = if (state.isTelegramReady) ext.success else ext.warning,
                                    isActive = state.isTelegramReady
                                )
                            }

                            HonestStatusChip(
                                label = state.telegramCapability.statusLabel.uppercase(),
                                accentColor = ext.warning
                            )

                            Text(
                                text = state.telegramCapability.technicalBlocker,
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.subtleText
                            )

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                color = ext.elevatedSurface,
                                border = BorderStroke(1.dp, ext.cardBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "ARTIFACT CAPABILITY AUDIT",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ext.cyanAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "• Dependency: ${state.telegramCapability.artifactCoordinates}\n" +
                                            "• MTProto Signaling DTOs Present: ${state.telegramCapability.hasSignalingDtos}\n" +
                                            "• Native libtgcalls VoIP Media Engine: ${state.telegramCapability.hasNativeVoipEngine}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (!state.isTelegramReady) {
                                    Button(
                                        onClick = onOpenTelegramAuth,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ext.cyanAccent,
                                            contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Telegram Login")
                                    }
                                }
                                OutlinedButton(
                                    onClick = onOpenArchitecture,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, ext.cyanAccent),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.Architecture, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Architecture", color = ext.cyanAccent)
                                }
                            }
                        }
                    }
                }

                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.success.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ext.success.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Mic, contentDescription = "Voice Notes", tint = ext.success)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Encrypted Voice Notes Live in Chats",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Open any Telegram chat or Secret Chat to record and send real TDLib voice messages.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
