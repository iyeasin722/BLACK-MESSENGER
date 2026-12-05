package com.example.upload

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.provider.OpenableColumns
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.core.data.local.UploadDao
import com.example.core.data.local.UploadTaskEntity
import com.example.tdlib.TelegramRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToLong

@Singleton
class UploadEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val uploadDao: UploadDao,
    private val workManager: WorkManager,
    private val telegramRepository: TelegramRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = mutableMapOf<String, Job>()

    private val _isNetworkAvailable = MutableStateFlow(checkCurrentConnectivity())
    val isNetworkAvailable: StateFlow<Boolean> = _isNetworkAvailable.asStateFlow()

    val uploadsFlow: Flow<List<UploadTaskUi>> = uploadDao.observeAllUploads().map { rows ->
        rows.map { row ->
            UploadTaskUi(
                id = row.id,
                pipeline = UploadPipeline.TELEGRAM_TDLIB,
                targetChatId = row.targetChatId,
                fileUri = row.fileUri,
                fileName = row.fileName,
                mimeType = row.mimeType,
                totalBytes = row.totalBytes,
                uploadedBytes = row.uploadedBytes,
                speedBytesPerSec = row.speedBytesPerSec,
                etaSeconds = row.etaSeconds,
                state = runCatching { UploadState.valueOf(row.state) }
                    .getOrDefault(UploadState.QUEUED),
                attemptCount = row.attemptCount,
                isDryRun = row.isDryRun,
                errorMessage = row.errorMessage
            )
        }
    }

    init {
        registerNetworkRecoveryCallback()
    }

    fun enqueueUriUpload(
        uri: Uri,
        targetChatId: String,
        isDryRun: Boolean = false
    ) {
        scope.launch {
            if (!isDryRun) {
                val existingActive = uploadDao.getPendingOrRetryableUploads().any {
                    it.fileUri == uri.toString() &&
                        it.targetChatId == targetChatId &&
                        (it.state == UploadState.QUEUED.name || it.state == UploadState.UPLOADING.name)
                }
                if (existingActive) return@launch
            }
            val (name, size) = queryFileMeta(uri)
            val mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val now = System.currentTimeMillis()
            val taskId = UUID.randomUUID().toString()
            val entity = UploadTaskEntity(
                id = taskId,
                pipeline = UploadPipeline.TELEGRAM_TDLIB.name,
                targetChatId = targetChatId,
                fileUri = uri.toString(),
                fileName = name,
                mimeType = mimeType,
                totalBytes = max(size, 1L),
                uploadedBytes = 0L,
                chunkSizeBytes = DEFAULT_CHUNK_BYTES,
                speedBytesPerSec = 0.0,
                etaSeconds = 0L,
                state = UploadState.QUEUED.name,
                attemptCount = 0,
                isDryRun = isDryRun,
                errorMessage = null,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
            uploadDao.upsertUpload(entity)
            scheduleBackgroundWorker()
            startUploadJob(taskId)
        }
    }

    fun enqueueSimulatedDryRun() {
        scope.launch {
            val now = System.currentTimeMillis()
            val taskId = UUID.randomUUID().toString()
            val fakeSize = 18L * 1024L * 1024L
            val entity = UploadTaskEntity(
                id = taskId,
                pipeline = UploadPipeline.TELEGRAM_TDLIB.name,
                targetChatId = "dry_run_queue",
                fileUri = "memory://dry-run/$taskId",
                fileName = "tdlib_dryrun_media_${now % 1000}.mp4",
                mimeType = "application/octet-stream",
                totalBytes = fakeSize,
                uploadedBytes = 0L,
                chunkSizeBytes = DEFAULT_CHUNK_BYTES,
                speedBytesPerSec = 0.0,
                etaSeconds = 0L,
                state = UploadState.QUEUED.name,
                attemptCount = 0,
                isDryRun = true,
                errorMessage = null,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
            uploadDao.upsertUpload(entity)
            startUploadJob(taskId)
        }
    }

    fun pauseUpload(taskId: String) {
        scope.launch {
            activeJobs.remove(taskId)?.cancel()
            val existing = uploadDao.getUploadById(taskId) ?: return@launch
            if (existing.state == UploadState.COMPLETED.name || existing.state == UploadState.CANCELLED.name) return@launch
            uploadDao.upsertUpload(
                existing.copy(
                    state = UploadState.PAUSED.name,
                    speedBytesPerSec = 0.0,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun resumeUpload(taskId: String) {
        scope.launch {
            val existing = uploadDao.getUploadById(taskId) ?: return@launch
            if (existing.state == UploadState.COMPLETED.name || existing.state == UploadState.CANCELLED.name) return@launch
            uploadDao.upsertUpload(
                existing.copy(
                    state = UploadState.QUEUED.name,
                    errorMessage = null,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
            scheduleBackgroundWorker()
            startUploadJob(taskId)
        }
    }

    fun cancelUpload(taskId: String) {
        scope.launch {
            activeJobs.remove(taskId)?.cancel()
            val existing = uploadDao.getUploadById(taskId) ?: return@launch
            uploadDao.upsertUpload(
                existing.copy(
                    state = UploadState.CANCELLED.name,
                    speedBytesPerSec = 0.0,
                    etaSeconds = 0L,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun clearFinished() {
        scope.launch { uploadDao.clearFinishedUploads() }
    }

    suspend fun processPendingQueueFromWorker() {
        val pending = uploadDao.getPendingOrRetryableUploads()
        for (task in pending) {
            if (activeJobs[task.id]?.isActive != true) {
                executeTask(task.id)
            }
        }
    }

    private fun startUploadJob(taskId: String) {
        if (activeJobs[taskId]?.isActive == true) return
        activeJobs[taskId] = scope.launch {
            executeTask(taskId)
            activeJobs.remove(taskId)
        }
    }

    private suspend fun executeTask(taskId: String) {
        val initial = uploadDao.getUploadById(taskId) ?: return
        if (initial.state == UploadState.PAUSED.name || initial.state == UploadState.CANCELLED.name) return

        uploadDao.upsertUpload(
            initial.copy(
                state = UploadState.UPLOADING.name,
                attemptCount = initial.attemptCount + 1,
                errorMessage = null,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )

        if (initial.isDryRun) {
            runSimulatedDryRunLoop(taskId)
            return
        }

        try {
            val uri = Uri.parse(initial.fileUri)
            val chatId = initial.targetChatId.toLongOrNull()
            val result = if (chatId != null) {
                telegramRepository.sendMediaFromUri(chatId, uri)
            } else {
                telegramRepository.preliminaryUploadFromUri(uri)
            }
            result.onSuccess {
                uploadDao.deleteUpload(taskId)
            }.onFailure { err ->
                val current = uploadDao.getUploadById(taskId) ?: return
                uploadDao.upsertUpload(
                    current.copy(
                        state = UploadState.FAILED.name,
                        speedBytesPerSec = 0.0,
                        errorMessage = err.message ?: "Telegram TDLib upload failed.",
                        updatedAtEpochMs = System.currentTimeMillis()
                    )
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val current = uploadDao.getUploadById(taskId) ?: return
            if (current.state != UploadState.PAUSED.name && current.state != UploadState.CANCELLED.name) {
                uploadDao.upsertUpload(
                    current.copy(
                        state = UploadState.FAILED.name,
                        speedBytesPerSec = 0.0,
                        errorMessage = t.message ?: "Network upload failed. Retry when online.",
                        updatedAtEpochMs = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    private suspend fun runSimulatedDryRunLoop(taskId: String) {
        var emaSpeed = 0.0
        while (true) {
            val row = uploadDao.getUploadById(taskId) ?: return
            if (row.state == UploadState.PAUSED.name || row.state == UploadState.CANCELLED.name) return
            if (row.uploadedBytes >= row.totalBytes) {
                uploadDao.upsertUpload(
                    row.copy(
                        uploadedBytes = row.totalBytes,
                        speedBytesPerSec = 0.0,
                        etaSeconds = 0L,
                        state = UploadState.COMPLETED.name,
                        updatedAtEpochMs = System.currentTimeMillis()
                    )
                )
                return
            }

            val stepBytes = minOf(row.chunkSizeBytes.toLong(), row.totalBytes - row.uploadedBytes)
            val t0 = System.nanoTime()
            delay(180L)
            val elapsedSec = max((System.nanoTime() - t0) / 1_000_000_000.0, 0.01)
            val instantSpeed = stepBytes / elapsedSec
            emaSpeed = if (emaSpeed == 0.0) instantSpeed else (0.35 * instantSpeed + 0.65 * emaSpeed)

            val nextUploaded = row.uploadedBytes + stepBytes
            val remaining = max(row.totalBytes - nextUploaded, 0L)
            val eta = if (emaSpeed > 0.0) (remaining / emaSpeed).roundToLong() else 0L

            uploadDao.upsertUpload(
                row.copy(
                    uploadedBytes = nextUploaded,
                    speedBytesPerSec = emaSpeed,
                    etaSeconds = eta,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    private fun scheduleBackgroundWorker() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<UploadWorker>()
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniqueWork(
            "black_messenger_upload_queue",
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    private fun registerNetworkRecoveryCallback() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val req = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            cm.registerNetworkCallback(req, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _isNetworkAvailable.value = true
                    scope.launch {
                        val failed = uploadDao.getPendingOrRetryableUploads()
                            .filter { it.state == UploadState.FAILED.name && !it.isDryRun && it.attemptCount < 3 }
                        failed.forEach { resumeUpload(it.id) }
                    }
                }

                override fun onLost(network: Network) {
                    _isNetworkAvailable.value = checkCurrentConnectivity()
                }
            })
        }
    }

    private fun checkCurrentConnectivity(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun queryFileMeta(uri: Uri): Pair<String, Long> {
        var name = "attachment_${System.currentTimeMillis()}"
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                    if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
                }
            }
        }
        return name to size
    }

    private companion object {
        const val DEFAULT_CHUNK_BYTES = 512 * 1024
    }
}
