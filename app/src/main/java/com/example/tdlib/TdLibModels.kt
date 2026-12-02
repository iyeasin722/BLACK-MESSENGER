package com.example.tdlib

import com.example.core.model.AttachmentKind
import com.example.core.model.ChatMessage
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.ContactProfile
import com.example.core.model.MessageDeliveryStatus
import com.example.core.model.SystemMode
import com.example.upload.UploadPipeline
import com.example.upload.UploadState
import com.example.upload.UploadTaskUi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TdLibConnectionState(val label: String) {
    UNKNOWN("Initializing"),
    WAITING_FOR_NETWORK("Waiting for Network"),
    CONNECTING("Connecting to Telegram"),
    CONNECTING_TO_PROXY("Connecting to Proxy"),
    UPDATING("Syncing MTProto Updates"),
    READY("Connected (MTProto)")
}

sealed interface TdLibAuthState {
    data object Uninitialized : TdLibAuthState

    data class EnvironmentIncomplete(
        val hasApiId: Boolean,
        val hasApiHash: Boolean,
        val hasNativeTdJni: Boolean,
        val detail: String
    ) : TdLibAuthState

    data object WaitTdlibParameters : TdLibAuthState
    data object WaitPhoneNumber : TdLibAuthState

    data class WaitCode(
        val phoneNumberMasked: String,
        val deliveryMethod: String = "Telegram / SMS",
        val timeoutSec: Int = 0
    ) : TdLibAuthState

    data class WaitRegistration(
        val termsOfServiceText: String
    ) : TdLibAuthState

    data class WaitPassword(
        val hint: String?,
        val hasRecoveryEmailAddress: Boolean = false,
        val recoveryEmailPattern: String? = null
    ) : TdLibAuthState

    data class Ready(
        val userDisplayName: String,
        val phoneMasked: String,
        val userId: Long = 0L,
        val username: String? = null
    ) : TdLibAuthState

    data object LoggingOut : TdLibAuthState
    data object Closing : TdLibAuthState
    data object Closed : TdLibAuthState
    data class Error(val message: String) : TdLibAuthState
}

data class TdLibConfig(
    val apiId: Int,
    val apiHashConfigured: Boolean,
    val databaseDirectory: String,
    val filesDirectory: String,
    val useMessageDatabase: Boolean = true,
    val useSecretChats: Boolean = false,
    val systemLanguageCode: String = "en",
    val deviceModel: String = android.os.Build.MODEL ?: "Android",
    val applicationVersion: String = "1.0.0-stage3"
)

data class TdLibEnvironmentReport(
    val apiIdConfigured: Boolean,
    val apiHashConfigured: Boolean,
    val nativeLibraryLoaded: Boolean,
    val databaseEncryptedPath: String,
    val notice: String,
    val tdlibVersion: String = "1.8.70"
)

data class TdLibCallCapabilityStatus(
    val isSupported: Boolean = false,
    val statusLabel: String = "Pending (Blocked by missing libtgcalls)",
    val tdlibVersion: String = "1.8.70",
    val artifactCoordinates: String = "dev.g000sha256:tdl-coroutines:18.0.0",
    val hasSignalingDtos: Boolean = true,
    val hasNativeVoipEngine: Boolean = false,
    val technicalBlocker: String =
        "TDLib 1.8.70 (libtdjsonjava.so) exposes MTProto call signaling DTOs (Call, CallServer, CallState) " +
            "but requires Telegram's C++ tgcalls / libtgvoip media engine to encrypt and transport VoIP audio/video. " +
            "Because dev.g000sha256:tdl-coroutines:18.0.0 bundles only libtdjsonjava.so without libtgcalls, " +
            "Telegram calling remains disabled and is never routed through BLACK Mode."
)

enum class TdLibTransferDirection {
    UPLOAD,
    DOWNLOAD
}

data class TdLibMediaAttachment(
    val fileId: Int,
    val kind: AttachmentKind,
    val fileName: String,
    val mimeType: String,
    val expectedSizeBytes: Long,
    val localPath: String? = null,
    val isDownloadingActive: Boolean = false,
    val isDownloadingCompleted: Boolean = false,
    val downloadedBytes: Long = 0L,
    val isUploadingActive: Boolean = false,
    val isUploadingCompleted: Boolean = false,
    val uploadedBytes: Long = 0L,
    val voiceDurationSec: Int? = null
)

data class TdLibChat(
    val id: Long,
    val title: String,
    val chatType: ChatType,
    val subtitle: String,
    val lastMessagePreview: String,
    val lastMessageDateSec: Int,
    val unreadCount: Int,
    val lastReadInboxMessageId: Long = 0L,
    val lastReadOutboxMessageId: Long = 0L,
    val isPinned: Boolean = false,
    val order: Long = 0L,
    val privateUserId: Long? = null
) {
    fun toChatSummary(): ChatSummary = ChatSummary(
        id = id.toString(),
        mode = SystemMode.TELEGRAM,
        title = title.ifBlank { "Telegram Chat #$id" },
        handleOrSubtitle = subtitle,
        chatType = chatType,
        lastMessagePreview = lastMessagePreview.ifBlank { "No messages yet" },
        timestampLabel = formatUnixTimestamp(lastMessageDateSec),
        unreadCount = unreadCount,
        isPinned = isPinned,
        isPreviewData = false
    )
}

enum class TdLibMessageSendState {
    SENDING,
    SENT,
    FAILED
}

data class TdLibMessage(
    val id: Long,
    val chatId: Long,
    val senderName: String,
    val isOutgoing: Boolean,
    val text: String,
    val dateSec: Int,
    val sendState: TdLibMessageSendState = TdLibMessageSendState.SENT,
    val sendError: String? = null,
    val isReadByPeer: Boolean = false,
    val replyToMessageId: Long? = null,
    val replyToSender: String? = null,
    val replyToSnippet: String? = null,
    val forwardFromLabel: String? = null,
    val media: TdLibMediaAttachment? = null
) {
    fun toChatMessage(): ChatMessage {
        val status = when {
            sendState == TdLibMessageSendState.FAILED -> MessageDeliveryStatus.FAILED
            sendState == TdLibMessageSendState.SENDING -> MessageDeliveryStatus.QUEUED
            isReadByPeer -> MessageDeliveryStatus.READ
            else -> MessageDeliveryStatus.SENT
        }
        val transferred = when {
            media == null -> null
            media.isUploadingActive -> media.uploadedBytes
            media.isDownloadingActive || media.isDownloadingCompleted -> media.downloadedBytes
            else -> null
        }
        return ChatMessage(
            id = id.toString(),
            chatId = chatId.toString(),
            mode = SystemMode.TELEGRAM,
            senderName = senderName,
            isOutgoing = isOutgoing,
            text = if (sendError != null) "$text\n[Send failed: $sendError]" else text,
            attachmentName = media?.fileName,
            attachmentSizeBytes = media?.expectedSizeBytes,
            attachmentKind = media?.kind,
            voiceDurationSec = media?.voiceDurationSec,
            replyToSender = replyToSender,
            replyToSnippet = replyToSnippet,
            timestampLabel = formatUnixTimestamp(dateSec),
            deliveryStatus = status,
            isPreviewData = false,
            numericId = id,
            tdFileId = media?.fileId,
            localFilePath = media?.localPath,
            transferredBytes = transferred,
            isDownloading = media?.isDownloadingActive == true,
            isUploading = media?.isUploadingActive == true,
            isDownloaded = media?.isDownloadingCompleted == true,
            forwardFromLabel = forwardFromLabel
        )
    }
}

data class TdLibContact(
    val userId: Long,
    val displayName: String,
    val username: String?,
    val phoneNumber: String,
    val statusLabel: String
) {
    fun toContactProfile(): ContactProfile = ContactProfile(
        id = userId.toString(),
        mode = SystemMode.TELEGRAM,
        displayName = displayName,
        usernameOrPhone = username?.let { "@$it" }
            ?: phoneNumber.takeIf { it.isNotBlank() }?.let { "+$it" }
            ?: "Telegram User #$userId",
        statusNote = statusLabel,
        isBlocked = false,
        isPreviewData = false,
        isDeviceContact = false
    )
}

data class TdLibFileTransfer(
    val fileId: Int,
    val chatId: Long?,
    val fileName: String,
    val mimeType: String,
    val direction: TdLibTransferDirection,
    val totalBytes: Long,
    val transferredBytes: Long,
    val speedBytesPerSec: Double,
    val etaSeconds: Long,
    val isActive: Boolean,
    val isCompleted: Boolean,
    val isCancelled: Boolean = false,
    val localPath: String? = null,
    val sourceUri: String? = null,
    val errorMessage: String? = null,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    fun toUploadTaskUi(): UploadTaskUi {
        val mappedState = when {
            isCancelled -> UploadState.CANCELLED
            errorMessage != null -> UploadState.FAILED
            isCompleted -> UploadState.COMPLETED
            isActive -> UploadState.UPLOADING
            else -> UploadState.QUEUED
        }
        val directionPrefix = if (direction == TdLibTransferDirection.DOWNLOAD) "[DL] " else ""
        return UploadTaskUi(
            id = "tdlib_$fileId",
            pipeline = UploadPipeline.TELEGRAM_TDLIB,
            targetChatId = chatId?.toString() ?: "tdlib_preliminary",
            fileUri = sourceUri ?: localPath ?: "tdlib://file/$fileId",
            fileName = "$directionPrefix$fileName",
            mimeType = mimeType,
            totalBytes = totalBytes.coerceAtLeast(1L),
            uploadedBytes = transferredBytes.coerceIn(0L, totalBytes.coerceAtLeast(transferredBytes)),
            speedBytesPerSec = speedBytesPerSec,
            etaSeconds = etaSeconds,
            state = mappedState,
            attemptCount = 1,
            isDryRun = false,
            errorMessage = errorMessage
        )
    }
}

fun maskPhoneNumber(rawPhone: String): String {
    val cleaned = rawPhone.trim()
    if (cleaned.length <= 4) return cleaned
    val prefix = cleaned.take(4)
    val suffix = cleaned.takeLast(2)
    return "$prefix••••$suffix"
}

internal fun formatUnixTimestamp(epochSec: Int): String {
    if (epochSec <= 0) return ""
    val millis = epochSec.toLong() * 1000L
    val now = System.currentTimeMillis()
    val diffHours = (now - millis) / (1000L * 60L * 60L)
    val pattern = if (diffHours in 0..20) "HH:mm" else "MMM d"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
}
