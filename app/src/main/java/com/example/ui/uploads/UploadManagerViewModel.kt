package com.example.ui.uploads

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibChat
import com.example.tdlib.TdLibTransferDirection
import com.example.tdlib.TelegramRepository
import com.example.upload.UploadEngine
import com.example.upload.UploadPipeline
import com.example.upload.UploadState
import com.example.upload.UploadTaskUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class UploadManagerUiState(
    val pipeline: UploadPipeline = UploadPipeline.TELEGRAM_TDLIB,
    val isNetworkOnline: Boolean = true,
    val isTelegramReady: Boolean = false,
    val availableChats: List<TdLibChat> = emptyList(),
    val selectedTargetChatId: Long? = null,
    val tasks: List<UploadTaskUi> = emptyList(),
    val activeCount: Int = 0,
    val queuedCount: Int = 0,
    val completedCount: Int = 0
)

@HiltViewModel
class UploadManagerViewModel @Inject constructor(
    private val uploadEngine: UploadEngine,
    private val telegramRepository: TelegramRepository
) : ViewModel() {

    private val selectedTargetChatId = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<UploadManagerUiState> = combine(
        uploadEngine.isNetworkAvailable,
        uploadEngine.uploadsFlow,
        telegramRepository.fileTransfers,
        telegramRepository.chats,
        telegramRepository.authState,
        selectedTargetChatId
    ) { values ->
        val online = values[0] as Boolean
        @Suppress("UNCHECKED_CAST")
        val roomTasks = values[1] as List<UploadTaskUi>
        @Suppress("UNCHECKED_CAST")
        val tdTransfers = values[2] as List<com.example.tdlib.TdLibFileTransfer>
        @Suppress("UNCHECKED_CAST")
        val chats = values[3] as List<TdLibChat>
        val authState = values[4] as TdLibAuthState
        val targetChatId = values[5] as Long?

        val mappedTdTransfers = tdTransfers.map { it.toUploadTaskUi() }
        val all = mappedTdTransfers + roomTasks.filterNot { it.isDryRun }

        UploadManagerUiState(
            pipeline = UploadPipeline.TELEGRAM_TDLIB,
            isNetworkOnline = online,
            isTelegramReady = authState is TdLibAuthState.Ready,
            availableChats = chats.filterNot { it.isArchived },
            selectedTargetChatId = targetChatId,
            tasks = all,
            activeCount = all.count { it.state == UploadState.UPLOADING },
            queuedCount = all.count { it.state == UploadState.QUEUED || it.state == UploadState.PAUSED },
            completedCount = all.count { it.state == UploadState.COMPLETED }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UploadManagerUiState()
    )

    fun selectTargetChat(chatId: Long?) {
        selectedTargetChatId.value = chatId
    }

    fun enqueueRealFile(uri: Uri) {
        val target = selectedTargetChatId.value?.toString() ?: UploadEngine.TARGET_SAVED_MESSAGES
        uploadEngine.enqueueUriUpload(
            uri = uri,
            targetChatId = target,
            isDryRun = false
        )
    }

    fun pause(id: String) {
        if (!id.startsWith("tdlib_")) {
            uploadEngine.pauseUpload(id)
        }
    }

    fun resume(id: String) {
        if (!id.startsWith("tdlib_")) {
            uploadEngine.resumeUpload(id)
        }
    }

    fun cancel(id: String) {
        if (id.startsWith("tdlib_")) {
            val fileId = id.removePrefix("tdlib_").toIntOrNull() ?: return
            val existing = telegramRepository.fileTransfers.value.firstOrNull { it.fileId == fileId }
            val dir = existing?.direction ?: TdLibTransferDirection.UPLOAD
            viewModelScope.launch {
                telegramRepository.cancelTransfer(fileId, dir)
            }
        } else {
            uploadEngine.cancelUpload(id)
        }
    }

    fun clearFinished() = uploadEngine.clearFinished()
}
