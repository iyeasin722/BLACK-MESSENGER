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
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibEnvironmentProvider
import com.example.tdlib.TelegramMediaStaging
import com.example.tdlib.TelegramRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

@Singleton
class UploadEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val uploadDao: UploadDao,
    private val workManager: WorkManager,
    private val telegramRepository: TelegramRepository,
    private val mediaStaging: TelegramMediaStaging,
    private val tdLibEnvironment: TdLibEnvironmentProvider
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val taskMutexes = ConcurrentHashMap<String, Mutex>()

    private val _isNetworkAvailable = MutableStateFlow(checkCurrentConnectivity())
    val isNetworkAvailable: StateFlow<Boolean> = _isNetworkAvailable.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uploadsFlow: Flow<List<UploadTaskUi>> = telegramRepository.activeAccountId
        .flatMapLatest { accountId ->
            uploadDao.observeUploadsForAccount(accountId).map { rows ->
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
            val rawUriString = uri.toString()
            val now = System.currentTimeMillis()
            val taskId = UUID.randomUUID().toString()
            val activeAccountId = telegramRepository.activeAccountId.value
            if (rawUriString.startsWith("memory://")) {
                val (name, size) = queryFileMeta(uri)
                val mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream"
                val existingActive = uploadDao.getPendingOrRetryableUploads().any {
                    it.accountId == activeAccountId &&
                        it.fileUri == rawUriString &&
                        it.targetChatId == targetChatId &&
                        (it.state == UploadState.QUEUED.name || it.state == UploadState.UPLOADING.name)
                }
                if (existingActive) return@launch
                uploadDao.upsertUpload(
                    UploadTaskEntity(
                        id = taskId,
                        accountId = activeAccountId,
                        pipeline = UploadPipeline.TELEGRAM_TDLIB.name,
                        targetChatId = targetChatId,
                        fileUri = rawUriString,
                        fileName = name,
                        mimeType = mimeType,
                        totalBytes = max(size, 1L),
                        uploadedBytes = 0L,
                        chunkSizeBytes = DEFAULT_CHUNK_BYTES,
                        speedBytesPerSec = 0.0,
                        etaSeconds = 0L,
                        state = UploadState.QUEUED.name,
                        attemptCount = 0,
                        isDryRun = false,
                        errorMessage = null,
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now
                    )
                )
                scheduleBackgroundWorker()
                startUploadJob(taskId)
                return@launch
            }

            try {
                // Eagerly copy content:// URIs into staging storage before temporary PhotoPicker/SAF grants expire.
                val staged = mediaStaging.prepareMediaForTdLib(uri, tdLibEnvironment.stagingDir)
                val effectiveUri = Uri.fromFile(File(staged.localPath)).toString()
                val existingActive = uploadDao.getPendingOrRetryableUploads().any {
                    it.accountId == activeAccountId &&
                        (it.fileUri == effectiveUri || (it.fileName == staged.fileName && it.totalBytes == max(staged.sizeBytes, 1L))) &&
                        it.targetChatId == targetChatId &&
                        (it.state == UploadState.QUEUED.name || it.state == UploadState.UPLOADING.name)
                }
                if (existingActive) {
                    if (staged.isTemporaryCopy) {
                        mediaStaging.cleanupStagedFile(staged.localPath, tdLibEnvironment.stagingDir)
                    }
                    return@launch
                }
                val entity = UploadTaskEntity(
                    id = taskId,
                    accountId = activeAccountId,
                    pipeline = UploadPipeline.TELEGRAM_TDLIB.name,
                    targetChatId = targetChatId,
                    fileUri = effectiveUri,
                    fileName = staged.fileName,
                    mimeType = staged.mimeType,
                    totalBytes = max(staged.sizeBytes, 1L),
                    uploadedBytes = 0L,
                    chunkSizeBytes = DEFAULT_CHUNK_BYTES,
                    speedBytesPerSec = 0.0,
                    etaSeconds = 0L,
                    state = UploadState.QUEUED.name,
                    attemptCount = 0,
                    isDryRun = false,
                    errorMessage = null,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
                uploadDao.upsertUpload(entity)
                scheduleBackgroundWorker()
                startUploadJob(taskId)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val (name, size) = queryFileMeta(uri)
                val mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream"
                uploadDao.upsertUpload(
                    UploadTaskEntity(
                        id = taskId,
                        accountId = telegramRepository.activeAccountId.value,
                        pipeline = UploadPipeline.TELEGRAM_TDLIB.name,
                        targetChatId = targetChatId,
                        fileUri = rawUriString,
                        fileName = name,
                        mimeType = mimeType,
                        totalBytes = max(size, 1L),
                        uploadedBytes = 0L,
                        chunkSizeBytes = DEFAULT_CHUNK_BYTES,
                        speedBytesPerSec = 0.0,
                        etaSeconds = 0L,
                        state = UploadState.FAILED.name,
                        attemptCount = 1,
                        isDryRun = false,
                        errorMessage = t.message ?: "Unable to read selected file for upload.",
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now
                    )
                )
            }
        }
    }

    fun pauseUpload(taskId: String) {
        scope.launch {
            val activeAccountId = telegramRepository.activeAccountId.value
            val existing = uploadDao.getUploadById(taskId) ?: return@launch
            if (existing.accountId != activeAccountId) return@launch
            activeJobs.remove(taskId)?.cancel()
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
            val activeAccountId = telegramRepository.activeAccountId.value
            val existing = uploadDao.getUploadById(taskId) ?: return@launch
            if (existing.accountId != activeAccountId) return@launch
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
            val activeAccountId = telegramRepository.activeAccountId.value
            val existing = uploadDao.getUploadById(taskId) ?: return@launch
            if (existing.accountId != activeAccountId) return@launch
            activeJobs.remove(taskId)?.cancel()
            cleanupStagedTaskUri(existing.fileUri)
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
        scope.launch {
            uploadDao.clearFinishedUploadsForAccount(telegramRepository.activeAccountId.value)
        }
    }

    suspend fun processPendingQueueFromWorker() {
        if (telegramRepository.authState.value !is TdLibAuthState.Ready) return
        val activeAccountId = telegramRepository.activeAccountId.value
        val pending = uploadDao.getPendingOrRetryableUploads()
            .filter { it.accountId == activeAccountId }
        for (task in pending) {
            if (activeJobs[task.id]?.isActive != true) {
                executeTask(task.id)
            }
        }
    }

    private fun startUploadJob(taskId: String) {
        if (activeJobs[taskId]?.isActive == true) return
        activeJobs[taskId] = scope.launch {
            try {
                executeTask(taskId)
            } finally {
                activeJobs.remove(taskId)
            }
        }
    }

    private suspend fun executeTask(taskId: String) {
        val mutex = taskMutexes.getOrPut(taskId) { Mutex() }
        mutex.withLock {
            val initial = uploadDao.getUploadById(taskId) ?: return
            if (initial.accountId != telegramRepository.activeAccountId.value) return
            if (initial.state == UploadState.PAUSED.name ||
                initial.state == UploadState.CANCELLED.name ||
                initial.state == UploadState.COMPLETED.name
            ) return

            uploadDao.upsertUpload(
                initial.copy(
                    state = UploadState.UPLOADING.name,
                    attemptCount = initial.attemptCount + 1,
                    errorMessage = null,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )

            if (initial.fileUri.startsWith("memory://")) {
                uploadDao.deleteUpload(taskId)
                return
            }

            try {
                val uri = Uri.parse(initial.fileUri)
                val resolvedChatId = when {
                    initial.targetChatId == TARGET_SAVED_MESSAGES -> {
                        telegramRepository.openSavedMessages().getOrElse { err ->
                            markTaskFailed(taskId, err.message ?: "Sign in to Telegram to upload to Saved Messages.")
                            return
                        }.id
                    }
                    else -> initial.targetChatId.toLongOrNull()
                }
                val result = if (resolvedChatId != null) {
                    telegramRepository.sendMediaFromUri(resolvedChatId, uri)
                } else {
                    telegramRepository.preliminaryUploadFromUri(uri)
                }
                result.onSuccess {
                    uploadDao.deleteUpload(taskId)
                    taskMutexes.remove(taskId)
                }.onFailure { err ->
                    markTaskFailed(taskId, err.message ?: "Telegram TDLib upload failed.")
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val current = uploadDao.getUploadById(taskId) ?: return
                if (current.state != UploadState.PAUSED.name && current.state != UploadState.CANCELLED.name) {
                    markTaskFailed(taskId, t.message ?: "Network upload failed. Retry when online.")
                }
            }
        }
    }

    private suspend fun markTaskFailed(taskId: String, message: String) {
        val current = uploadDao.getUploadById(taskId) ?: return
        uploadDao.upsertUpload(
            current.copy(
                state = UploadState.FAILED.name,
                speedBytesPerSec = 0.0,
                errorMessage = message,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    private fun cleanupStagedTaskUri(fileUri: String) {
        val parsed = runCatching { Uri.parse(fileUri) }.getOrNull() ?: return
        if (parsed.scheme == "file") {
            mediaStaging.cleanupStagedFile(parsed.path, tdLibEnvironment.stagingDir)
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
                        if (telegramRepository.authState.value !is TdLibAuthState.Ready) return@launch
                        val activeAccountId = telegramRepository.activeAccountId.value
                        val failed = uploadDao.getPendingOrRetryableUploads()
                            .filter {
                                it.accountId == activeAccountId &&
                                    it.state == UploadState.FAILED.name &&
                                    !it.isDryRun &&
                                    it.attemptCount < 3
                            }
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

    companion object {
        const val TARGET_SAVED_MESSAGES = "saved_messages"
        private const val DEFAULT_CHUNK_BYTES = 512 * 1024
    }
}
