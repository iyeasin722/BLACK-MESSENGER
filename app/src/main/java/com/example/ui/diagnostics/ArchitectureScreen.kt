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
        "01 // Telegram-Only MTProto Client Architecture" to
            "BLACK MESSENGER runs exclusively on Telegram's official MTProto infrastructure via TDLib 1.8.70 (dev.g000sha256:tdl-coroutines:18.0.0 + libtdjsonjava.so). All user accounts, authentication, chats, groups, supergroups, channels, bots, Secret Chats, cloud history, media, and contacts live on Telegram servers.",
        "02 // End-to-End & Local Encryption Vault" to
            "TDLib's local database is encrypted with a 32-byte key wrapped by Android Keystore AES-256-GCM (KeystoreCryptoManager + SecureTokenStore). Secret Chats use Telegram's device-to-device MTProto E2E encryption.",
        "03 // Native Android Stack" to
            "Kotlin + Jetpack Compose Material 3 + Hilt DI + Navigation Compose (@Serializable type-safe routes) + DataStore Preferences + Room v3 (persistent WorkManager UploadTaskEntity retry queue) + Coil 3 + Android Photo Picker.",
        "04 // Media Transfers & Voice Notes" to
            "Uploads and downloads stream through TDLib UpdateFile telemetry (real byte progress, EMA speed, ETA, cancellation) paired with WorkManager background retries. Voice notes capture M4A/AAC audio via MediaRecorder (RECORD_AUDIO) and play back via MediaPlayer.",
        "05 // GitHub Releases APK Auto-Updater" to
            "Checks iyeasin722/BLACK-MESSENGER GitHub Releases for version updates (tag v1.0.1, BLACK-MESSENGER-v1.0.1.apk), verifies HTTPS downloads, and launches Android PackageInstaller via FileProvider.",
        "06 // Honest VoIP Boundary (libtgcalls)" to
            "TDLib 1.8.70 exposes MTProto call signaling DTOs, while encrypted real-time voice/video transport requires Telegram's native C++ libtgcalls engine. Because tdl-coroutines:18.0.0 ships libtdjsonjava.so without libtgcalls, real-time calling stays honestly disabled instead of mocked."
    )

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            BlackMastheadBar(
                title = "ARCHITECTURE",
                subtitle = "TELEGRAM TDLIB & SECURITY VAULT",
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
