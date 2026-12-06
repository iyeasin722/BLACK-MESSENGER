package com.example.ui.settings

import android.content.Context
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
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.SectionHeader
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibStorageStatsUi
import com.example.tdlib.TelegramRepository
import com.example.tdlib.formatByteSize
import com.example.ui.theme.LocalBlackExtendedColors
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class StorageUiState(
    val isSignedIn: Boolean = false,
    val isBusy: Boolean = false,
    val tdStats: TdLibStorageStatsUi? = null,
    val appTempCacheBytes: Long = 0L,
    val statusBanner: String? = null
)

@HiltViewModel
class StorageViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val telegramRepository: TelegramRepository
) : ViewModel() {

    private val isBusy = MutableStateFlow(false)
    private val tdStats = MutableStateFlow<TdLibStorageStatsUi?>(null)
    private val appTempCacheBytes = MutableStateFlow(0L)
    private val statusBanner = MutableStateFlow<String?>(null)

    val uiState: StateFlow<StorageUiState> = combine(
        telegramRepository.authState,
        isBusy,
        tdStats,
        appTempCacheBytes,
        statusBanner
    ) { auth, busy, stats, tempBytes, banner ->
        StorageUiState(
            isSignedIn = auth is TdLibAuthState.Ready,
            isBusy = busy,
            tdStats = stats,
            appTempCacheBytes = tempBytes,
            statusBanner = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StorageUiState()
    )

    init {
        refreshStats()
        viewModelScope.launch {
            telegramRepository.authState.collect { auth ->
                if (auth is TdLibAuthState.Ready && tdStats.value == null) {
                    refreshStats()
                }
            }
        }
    }

    fun dismissBanner() {
        statusBanner.value = null
    }

    fun refreshStats() {
        viewModelScope.launch {
            isBusy.value = true
            appTempCacheBytes.value = withContext(Dispatchers.IO) { dirSize(context.cacheDir) }
            if (telegramRepository.authState.value is TdLibAuthState.Ready) {
                telegramRepository.loadStorageStats()
                    .onSuccess { tdStats.value = it }
                    .onFailure { err -> statusBanner.value = err.message }
            }
            isBusy.value = false
        }
    }

    fun optimizeTdLibCache() {
        viewModelScope.launch {
            isBusy.value = true
            telegramRepository.optimizeStorageCache()
                .onSuccess { updated ->
                    tdStats.value = updated
                    statusBanner.value = "TDLib cache optimized. Current total: ${formatByteSize(updated.totalBytes)}."
                }
                .onFailure { err ->
                    statusBanner.value = err.message ?: "TDLib cache optimization failed."
                }
            isBusy.value = false
        }
    }

    fun clearAppTempCache() {
        viewModelScope.launch {
            isBusy.value = true
            withContext(Dispatchers.IO) {
                context.cacheDir?.listFiles()?.forEach { it.deleteRecursively() }
            }
            appTempCacheBytes.value = withContext(Dispatchers.IO) { dirSize(context.cacheDir) }
            isBusy.value = false
            statusBanner.value = "Cleared app temporary staging cache."
        }
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }
}

@Composable
fun StorageScreen(
    onBack: () -> Unit,
    onOpenUploadManager: () -> Unit,
    viewModel: StorageViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalBlackExtendedColors.current

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            BlackMastheadBar(
                title = "STORAGE & CACHE",
                subtitle = "TDLIB DISK USAGE & MEDIA CACHE",
                showBack = true,
                onBack = onBack,
                backTestTag = "storage_back_btn",
                actions = {
                    IconButton(
                        onClick = viewModel::refreshStats,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh storage stats", tint = ext.cyanAccent)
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
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.statusBanner != null) {
                    item {
                        IntegrationBanner(
                            title = "Storage Status",
                            body = state.statusBanner!!,
                            tone = BannerTone.INFO,
                            onDismiss = viewModel::dismissBanner
                        )
                    }
                }

                item {
                    SectionHeader(
                        title = "Telegram TDLib Storage",
                        subtitle = if (state.isSignedIn) "Live MTProto local disk telemetry" else "Sign in to inspect TDLib stats",
                        trailing = if (state.isBusy) {
                            { CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp) }
                        } else null
                    )
                }

                item {
                    val stats = state.tdStats
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.extraLarge,
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.cyanAccent.copy(alpha = 0.36f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.Storage, contentDescription = null, tint = ext.cyanAccent)
                                Column {
                                    Text(
                                        text = stats?.let { formatByteSize(it.totalBytes) } ?: "Unavailable",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = stats?.let { "${it.fileCount} cached media files" }
                                            ?: "Sign in to Telegram to measure TDLib disk files",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.subtleText
                                    )
                                }
                            }

                            if (stats != null) {
                                StorageMetricRow("Media & Documents Cache", formatByteSize(stats.filesSizeBytes))
                                StorageMetricRow("Encrypted TDLib Database", formatByteSize(stats.databaseSizeBytes))
                                StorageMetricRow("TDLib Diagnostic Logs", formatByteSize(stats.logSizeBytes))
                            }
                            StorageMetricRow("App Temp Staging Cache", formatByteSize(state.appTempCacheBytes))

                            Button(
                                onClick = viewModel::optimizeTdLibCache,
                                enabled = state.isSignedIn && !state.isBusy,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ext.cyanAccent,
                                    contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("storage_optimize_btn")
                            ) {
                                Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Optimize TDLib Cache")
                            }

                            OutlinedButton(
                                onClick = viewModel::clearAppTempCache,
                                enabled = !state.isBusy,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("storage_clear_temp_btn")
                            ) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Clear App Temp Cache", color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = onOpenUploadManager,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ext.cyanAccent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Transfer Queue", color = ext.cyanAccent)
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageMetricRow(label: String, value: String) {
    val ext = LocalBlackExtendedColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
        Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}
