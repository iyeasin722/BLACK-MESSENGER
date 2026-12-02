package com.example.ui.diagnostics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.BlackMastheadBar
import com.example.ui.theme.LocalBlackExtendedColors

@Composable
fun ArchitectureScreen(onBack: () -> Unit) {
    val ext = LocalBlackExtendedColors.current
    val sections = listOf(
        "01 // Hybrid Dual-System Architecture" to
            "Telegram Mode (tdlib/) and BLACK Mode (data/black/) run as strictly isolated engines. Telegram uses official TDLib 1.8.70 MTProto (dev.g000sha256:tdl-coroutines + libtdjsonjava.so) + Keystore-encrypted TDLib DB; BLACK uses Node.js + TypeScript REST + WSS + PostgreSQL + JWT.",
        "02 // Stage 4 Real-Time WebRTC Calling (BLACK Mode)" to
            "BLACK Mode uses native Android WebRTC (io.getstream:stream-webrtc-android:1.3.10) with JavaAudioDeviceModule hardware AEC/NS, Camera2Enumerator, WSS call signaling (call.invite, call.accept, call.reject, call.offer, call.answer, call.ice_candidate, call.end, call.busy, call.timeout, call.error), Coturn ephemeral HMAC TURN credentials, and Android 14+ foreground service (microphone|camera). Telegram VoIP remains pending because dev.g000sha256:tdl-coroutines:18.0.0 omits libtgcalls.",
        "03 // Native Android Stack" to
            "Kotlin + Jetpack Compose M3 + Hilt DI + Navigation Compose (@Serializable routes) + Room local database (v2 with call_history) + Android Keystore AES-256-GCM + WorkManager + OkHttp/Retrofit + Moshi.",
        "04 // Resumable Upload & Transfer Engine" to
            "Telegram transfers observe live TDLib UpdateFile byte progress, EMA speed, ETA, preliminaryUploadFile, and cancellation; BLACK Mode runs 512 KB chunked URI streaming via ContentResolver + ConnectivityManager + WorkManager.",
        "05 // BLACK Backend Contract (/backend/black-server)" to
            "POST /api/v1/auth/register, /login, GET /conversations, POST /messages, POST /uploads/init, PATCH /uploads/:id/chunk, POST /uploads/:id/complete, GET /users/search, GET /calls/ice-servers, GET /calls/history, POST /calls/:callId/end, POST /moderation/block & /report, plus WSS /ws.",
        "06 // PostgreSQL Schema (/backend/black-server/sql/schema.sql)" to
            "Tables: users, sessions, conversations, conversation_members, messages, message_receipts, upload_sessions, upload_chunks, user_blocks, abuse_reports, call_sessions.",
        "07 // Security Controls" to
            "HTTPS-only (usesCleartextTraffic=false), Keystore AES-256-GCM encrypted JWTs and TDLib database encryption key, redacted HTTP & TDLib logs (verbosity=1), parameterized SQL on backend, WebRTC DTLS-SRTP media encryption, and zero hardcoded TURN secrets."
    )

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            BlackMastheadBar(
                title = "ARCHITECTURE",
                subtitle = "SYSTEM SCHEMA & SECURITY VAULT",
                showBack = true,
                onBack = onBack,
                backTestTag = "arch_back_btn"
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
                    .widthIn(max = 800.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(sections) { (title, body) ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.cyanAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = body,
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
