package com.example.tdlib

import com.example.core.model.AttachmentKind
import com.example.core.model.ChatMessage
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.ContactProfile
import com.example.core.model.MessageDeliveryStatus
import com.example.core.model.MessageInlineButtonUi
import com.example.core.model.MessagePollUi
import com.example.core.model.MessageReactionUi
import com.example.core.model.MessageTextEntityUi
import com.example.upload.UploadPipeline
import com.example.upload.UploadState
import com.example.upload.UploadTaskUi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.serialization.Serializable

@Serializable
data class TelegramAccountSummary(
    val accountId: String,
    val userId: Long = 0L,
    val displayName: String = "Telegram Account",
    val phoneMasked: String = "",
    val username: String? = null,
    val profilePhotoPath: String? = null,
    val unreadCount: Int = 0,
    val isActive: Boolean = false,
    val isPremium: Boolean = false
)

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
        val deliveryMethod: String = "Telegram",
        val timeoutSec: Int = 0,
        val canResend: Boolean = false,
        val codeLength: Int = 5,
        val deliveryInstruction: String = "",
        val nextDeliveryMethod: String? = null,
        val isTextCode: Boolean = false
    ) : TdLibAuthState

    data class WaitEmailAddress(
        val allowAppleId: Boolean = false,
        val allowGoogleId: Boolean = false
    ) : TdLibAuthState

    data class WaitEmailCode(
        val emailPattern: String = "",
        val length: Int = 6,
        val allowAppleId: Boolean = false,
        val allowGoogleId: Boolean = false
    ) : TdLibAuthState

    data class WaitRegistration(
        val termsOfServiceText: String,
        val minUserAge: Int = 0,
        val showTermsPopup: Boolean = false
    ) : TdLibAuthState

    data class WaitPassword(
        val hint: String?,
        val hasRecoveryEmailAddress: Boolean = false,
        val recoveryEmailPattern: String? = null
    ) : TdLibAuthState

    @Serializable
    data class BirthdateValue(
        val day: Int,
        val month: Int,
        val year: Int
    )

    data class Ready(
        val userDisplayName: String,
        val phoneMasked: String,
        val userId: Long = 0L,
        val username: String? = null,
        val profilePhotoPath: String? = null,
        val bio: String = "",
        val birthdate: BirthdateValue? = null,
        val birthdateLabel: String? = null,
        val isPremium: Boolean = false
    ) : TdLibAuthState

    data object LoggingOut : TdLibAuthState
    data object Closing : TdLibAuthState
    data object Closed : TdLibAuthState
    data class Error(val message: String) : TdLibAuthState
}

enum class TdLibAuthErrorKind {
    INVALID_PHONE,
    INVALID_CODE,
    EXPIRED_CODE,
    INVALID_PASSWORD,
    RATE_LIMIT,
    NETWORK,
    CREDENTIALS,
    UNKNOWN
}

data class TdLibAuthError(
    val kind: TdLibAuthErrorKind,
    val userMessage: String,
    val retryAfterSeconds: Int = 0
)

fun parseTdLibAuthError(rawMessage: String?): TdLibAuthError {
    val msg = rawMessage?.trim().orEmpty()
    val upper = msg.uppercase(Locale.US)
    val floodSeconds = Regex("""FLOOD_WAIT_(\d+)""").find(upper)?.groupValues?.getOrNull(1)?.toIntOrNull()
        ?: Regex("""RETRY AFTER (\d+)""").find(upper)?.groupValues?.getOrNull(1)?.toIntOrNull()
        ?: 0

    return when {
        floodSeconds > 0 || upper.contains("FLOOD_WAIT") || upper.contains("TOO MANY REQUESTS") -> {
            val waitText = if (floodSeconds > 0) {
                "Too many Telegram attempts. Please wait ${formatWaitSeconds(floodSeconds)} before trying again."
            } else {
                "Too many Telegram attempts. Please wait a moment before trying again."
            }
            TdLibAuthError(TdLibAuthErrorKind.RATE_LIMIT, waitText, floodSeconds)
        }
        upper.contains("UPDATE_APP_TO_LOGIN") || upper.contains("PHONE_NUMBER_APP_SIGNUP_FORBIDDEN") -> TdLibAuthError(
            TdLibAuthErrorKind.CREDENTIALS,
            "Telegram blocks creating brand-new accounts from third-party TDLib clients. Create your account in the official Telegram app first, then sign in here with your phone number."
        )
        upper.contains("PHONE_NUMBER_UNOCCUPIED") || upper.contains("SIGN_UP_REQUIRED") -> TdLibAuthError(
            TdLibAuthErrorKind.INVALID_PHONE,
            "This phone number does not have a Telegram account yet. Complete sign up if prompted, or register first in the official Telegram app."
        )
        upper.contains("PHONE_NUMBER_FLOOD") -> TdLibAuthError(
            TdLibAuthErrorKind.RATE_LIMIT,
            "Too many attempts with this phone number. Please try again later."
        )
        upper.contains("PHONE_NUMBER_INVALID") -> TdLibAuthError(
            TdLibAuthErrorKind.INVALID_PHONE,
            "Telegram rejected this phone number. Check your country code and subscriber digits."
        )
        upper.contains("PHONE_NUMBER_BANNED") -> TdLibAuthError(
            TdLibAuthErrorKind.INVALID_PHONE,
            "This phone number is restricted by Telegram and cannot be used to sign in."
        )
        upper.contains("FIRSTNAME_INVALID") || upper.contains("LASTNAME_INVALID") -> TdLibAuthError(
            TdLibAuthErrorKind.UNKNOWN,
            "Please enter a valid first and last name for your Telegram profile."
        )
        upper.contains("TERMS_OF_SERVICE_NOT_ACCEPTED") -> TdLibAuthError(
            TdLibAuthErrorKind.UNKNOWN,
            "Telegram Terms of Service must be accepted to complete registration."
        )
        upper.contains("PHONE_CODE_EXPIRED") -> TdLibAuthError(
            TdLibAuthErrorKind.EXPIRED_CODE,
            "That verification code has expired. Tap Resend Code to request a fresh code."
        )
        upper.contains("PHONE_CODE_INVALID") || upper.contains("PHONE_CODE_EMPTY") -> TdLibAuthError(
            TdLibAuthErrorKind.INVALID_CODE,
            "Incorrect Telegram verification code. Check the digits and try again."
        )
        upper.contains("PASSWORD_HASH_INVALID") -> TdLibAuthError(
            TdLibAuthErrorKind.INVALID_PASSWORD,
            "Incorrect two-step verification password. Check your password or hint and try again."
        )
        upper.contains("CAN'T BE RESEND") || upper.contains("CANNOT BE RESEND") || upper.contains("CODE_RESEND") -> TdLibAuthError(
            TdLibAuthErrorKind.RATE_LIMIT,
            "Telegram does not allow resending a code for this login attempt right now. Use the delivery method shown above or wait for the timer to expire."
        )
        upper.contains("EMAIL_INVALID") || upper.contains("EMAIL_NOT_ALLOWED") || upper.contains("EMAIL_ADDRESS_NOT_ALLOWED") || upper.contains("EMAIL_NOT_SETUP") -> TdLibAuthError(
            TdLibAuthErrorKind.INVALID_PHONE,
            "Please enter a valid email address supported by Telegram."
        )
        upper.contains("EMAIL_VERIFY") || upper.contains("EMAIL_CODE") -> TdLibAuthError(
            TdLibAuthErrorKind.INVALID_CODE,
            "Invalid email verification code. Check your inbox and try again."
        )
        upper.contains("RECOVERY_CODE_INVALID") || upper.contains("CODE_INVALID") -> TdLibAuthError(
            TdLibAuthErrorKind.INVALID_CODE,
            "Invalid password recovery code. Check the code sent to your recovery email."
        )
        upper.contains("AUTH_KEY_UNREGISTERED") || upper.contains("SESSION_REVOKED") -> TdLibAuthError(
            TdLibAuthErrorKind.CREDENTIALS,
            "Telegram session expired or was revoked. Tap Wrong Number or Reconnect to sign in again."
        )
        upper.contains("NETWORK") || upper.contains("TIMEOUT") || upper.contains("CONNECT") || upper.contains("UNREACHABLE") -> TdLibAuthError(
            TdLibAuthErrorKind.NETWORK,
            "Unable to reach Telegram servers. Check your internet connection and try again."
        )
        upper.contains("API_ID") || upper.contains("API_HASH") -> TdLibAuthError(
            TdLibAuthErrorKind.CREDENTIALS,
            msg.ifBlank { "Telegram App API credentials are missing or invalid." }
        )
        else -> TdLibAuthError(
            TdLibAuthErrorKind.UNKNOWN,
            msg.ifBlank { "Telegram authentication request failed. Please try again." }
        )
    }
}

private fun formatWaitSeconds(totalSeconds: Int): String {
    if (totalSeconds < 60) return "${totalSeconds}s"
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return if (secs == 0) "${mins}m" else "${mins}m ${secs}s"
}

data class TdLibConfig(
    val apiId: Int,
    val apiHashConfigured: Boolean,
    val databaseDirectory: String,
    val filesDirectory: String,
    val useMessageDatabase: Boolean = true,
    val useSecretChats: Boolean = true,
    val systemLanguageCode: String = "en",
    val deviceModel: String = android.os.Build.MODEL ?: "Android",
    val applicationVersion: String = "1.0.1"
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
    val isSupported: Boolean = true,
    val statusLabel: String = "Active (NTgCalls WebRTC + Oboe)",
    val tdlibVersion: String = "1.8.70",
    val artifactCoordinates: String = "io.github.pytgcalls:ntgcalls:3.0.5 + dev.g000sha256:tdl-coroutines:18.0.0",
    val hasSignalingDtos: Boolean = true,
    val hasNativeVoipEngine: Boolean = true,
    val technicalBlocker: String =
        "Native C++ Telegram VoIP engine (NTgCalls 3.0.5 WebRTC + Oboe + BoringSSL) is integrated alongside " +
            "TDLib 1.8.70 MTProto signaling for end-to-end encrypted P2P voice and video calls inside BLACK MESSENGER."
)

enum class TelegramCallPhase {
    DIALING,
    RINGING_INCOMING,
    EXCHANGING_KEYS,
    CONNECTING,
    ACTIVE,
    ENDED,
    ERROR
}

data class ActiveCallUi(
    val callId: Int,
    val peerUserId: Long,
    val peerName: String,
    val peerPhotoPath: String? = null,
    val isOutgoing: Boolean,
    val isVideo: Boolean,
    val phase: TelegramCallPhase,
    val emojis: List<String> = emptyList(),
    val isMicMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isCameraEnabled: Boolean = false,
    val isUsingFrontCamera: Boolean = true,
    val connectedAtEpochMs: Long? = null,
    val statusSubtitle: String = "",
    val errorMessage: String? = null,
    val discardNeedRating: Boolean = false,
    val isVoiceOnlyFallback: Boolean = false,
    val nativeTransportInfo: String = "NTgCalls 3.0.5 C++ WebRTC + Oboe",
    val isReconnecting: Boolean = false,
    val audioRoute: com.example.voip.CallAudioOutputRoute = com.example.voip.CallAudioOutputRoute.EARPIECE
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
    val voiceDurationSec: Int? = null,
    val thumbnailFileId: Int? = null,
    val thumbnailLocalPath: String? = null,
    val isSticker: Boolean = false,
    val isAnimation: Boolean = false,
    val supportsStreaming: Boolean = false,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0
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
    val isArchived: Boolean = false,
    val isMuted: Boolean = false,
    val isSecret: Boolean = false,
    val isBot: Boolean = false,
    val secretChatId: Int? = null,
    val basicGroupId: Long? = null,
    val supergroupId: Long? = null,
    val isChannel: Boolean = false,
    val canPostMessages: Boolean = true,
    val order: Long = 0L,
    val privateUserId: Long? = null,
    val photoPath: String? = null,
    val typingStatusLabel: String? = null,
    val draftText: String? = null,
    val draftReplyToMessageId: Long? = null,
    val messageAutoDeleteTimeSec: Int = 0,
    val folderIds: Set<Int> = emptySet(),
    val hasProtectedContent: Boolean = false
) {
    fun toChatSummary(): ChatSummary = ChatSummary(
        id = id.toString(),
        title = title.ifBlank { "Telegram Chat #$id" },
        handleOrSubtitle = subtitle,
        chatType = chatType,
        lastMessagePreview = lastMessagePreview.ifBlank { "No messages yet" },
        timestampLabel = formatUnixTimestamp(lastMessageDateSec),
        unreadCount = unreadCount,
        isPinned = isPinned,
        isArchived = isArchived,
        isMuted = isMuted,
        isSecret = isSecret,
        isBot = isBot,
        isPreviewData = false,
        photoPath = photoPath,
        typingStatusLabel = typingStatusLabel,
        draftText = draftText,
        messageAutoDeleteTimeSec = messageAutoDeleteTimeSec,
        folderIds = folderIds
    )
}

data class TdLibStickerItem(
    val fileId: Int,
    val emoji: String,
    val width: Int,
    val height: Int,
    val thumbnailFileId: Int? = null,
    val localPath: String? = null,
    val thumbnailLocalPath: String? = null,
    val isAnimatedTgs: Boolean = false,
    val isVideoWebm: Boolean = false
)

data class TdLibStickerSetUi(
    val id: Long,
    val title: String,
    val name: String,
    val stickers: List<TdLibStickerItem> = emptyList()
)

data class TdLibAnimationUi(
    val fileId: Int,
    val durationSec: Int,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val thumbnailFileId: Int? = null,
    val thumbnailLocalPath: String? = null,
    val localPath: String? = null
)

data class TdLibChatFolderUi(
    val id: Int,
    val title: String
)

fun formatAutoDeleteDuration(seconds: Int): String = when {
    seconds <= 0 -> "Off"
    seconds < 3600 -> "${seconds / 60}m"
    seconds < 86400 -> "${seconds / 3600}h"
    seconds == 86400 -> "24 hours"
    seconds < 604800 -> "${seconds / 86400} days"
    seconds == 604800 -> "7 days"
    seconds < 2_592_000 -> "${seconds / 604800} weeks"
    else -> "1 month"
}

enum class TdLibMessageSendState {
    SENDING,
    SENT,
    FAILED
}

enum class MessageMediaSearchFilter(val label: String) {
    ALL("All"),
    LINKS("Links"),
    DOCUMENTS("Files"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    VOICE("Voice")
}

enum class MessageDateRangeFilter(val label: String) {
    ANY("Any Time"),
    TODAY("Today"),
    LAST_7_DAYS("7 Days"),
    LAST_30_DAYS("30 Days"),
    CUSTOM("Custom")
}

enum class MessageArchiveScope(val label: String) {
    ALL("All Chats"),
    MAIN("Inbox"),
    ARCHIVED("Archived")
}

enum class PublicChatTypeFilter(val label: String) {
    ALL("All"),
    GROUPS("Groups"),
    CHANNELS("Channels")
}

data class MessageSearchRequest(
    val query: String,
    val mediaFilter: MessageMediaSearchFilter = MessageMediaSearchFilter.ALL,
    val dateRange: MessageDateRangeFilter = MessageDateRangeFilter.ANY,
    val minDateSec: Int = 0,
    val maxDateSec: Int = 0,
    val archiveScope: MessageArchiveScope = MessageArchiveScope.ALL,
    val targetChatId: Long? = null,
    val senderFilter: String = "",
    val offset: String = "",
    val fromMessageId: Long = 0L,
    val limit: Int = 25
) {
    fun signatureKey(): String = buildString {
        append(query.trim().lowercase())
        append('|').append(mediaFilter.name)
        append('|').append(dateRange.name)
        append('|').append(minDateSec)
        append('|').append(maxDateSec)
        append('|').append(archiveScope.name)
        append('|').append(targetChatId ?: "any")
        append('|').append(senderFilter.trim().lowercase())
        append('|').append(offset)
        append('|').append(fromMessageId)
        append('|').append(limit)
    }

    fun hasActiveFilters(): Boolean =
        mediaFilter != MessageMediaSearchFilter.ALL ||
            dateRange != MessageDateRangeFilter.ANY ||
            archiveScope != MessageArchiveScope.ALL ||
            targetChatId != null ||
            senderFilter.isNotBlank()
}

data class MessageSearchPageResult(
    val hits: List<ChatMessageSearchHit>,
    val totalCount: Int = hits.size,
    val nextOffset: String = "",
    val nextFromMessageId: Long = 0L,
    val hasMore: Boolean = false,
    val isPartialOfflineFallback: Boolean = false,
    val warningMessage: String? = null
)

data class ChatMessageSearchHit(
    val chatId: Long,
    val chatTitle: String,
    val chatType: ChatType,
    val chatAvatarPath: String? = null,
    val messageId: Long,
    val senderName: String,
    val snippet: String,
    val dateSec: Int,
    val timestampLabel: String,
    val isOutgoing: Boolean = false,
    val mediaKind: com.example.core.model.AttachmentKind? = null,
    val isArchivedChat: Boolean = false,
    val hasLink: Boolean = false
) {
    fun toFallbackChatSummary(): ChatSummary = ChatSummary(
        id = chatId.toString(),
        title = chatTitle.ifBlank { "Telegram Chat #$chatId" },
        handleOrSubtitle = chatType.label,
        chatType = chatType,
        lastMessagePreview = snippet,
        timestampLabel = timestampLabel,
        photoPath = chatAvatarPath,
        isArchived = isArchivedChat
    )
}

data class TdLibMessage(
    val id: Long,
    val chatId: Long,
    val senderName: String,
    val isOutgoing: Boolean,
    val text: String,
    val dateSec: Int,
    val editDateSec: Int = 0,
    val isPinned: Boolean = false,
    val reactions: List<MessageReactionUi> = emptyList(),
    val sendState: TdLibMessageSendState = TdLibMessageSendState.SENT,
    val sendError: String? = null,
    val isReadByPeer: Boolean = false,
    val replyToMessageId: Long? = null,
    val replyToSender: String? = null,
    val replyToSnippet: String? = null,
    val forwardFromLabel: String? = null,
    val media: TdLibMediaAttachment? = null,
    val textEntities: List<MessageTextEntityUi> = emptyList(),
    val inlineKeyboardRows: List<List<MessageInlineButtonUi>> = emptyList(),
    val poll: MessagePollUi? = null,
    val viaBotUserId: Long = 0L,
    val isScheduled: Boolean = false,
    val hasProtectedContent: Boolean = false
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
            isEdited = editDateSec > 0,
            isPinned = isPinned,
            reactions = reactions,
            numericId = id,
            tdFileId = media?.fileId,
            localFilePath = media?.localPath,
            transferredBytes = transferred,
            isDownloading = media?.isDownloadingActive == true,
            isUploading = media?.isUploadingActive == true,
            isDownloaded = media?.isDownloadingCompleted == true,
            forwardFromLabel = forwardFromLabel,
            replyToMessageId = replyToMessageId,
            thumbnailFileId = media?.thumbnailFileId,
            thumbnailLocalPath = media?.thumbnailLocalPath,
            attachmentMimeType = media?.mimeType,
            isSticker = media?.isSticker == true,
            isAnimation = media?.isAnimation == true,
            textEntities = textEntities,
            inlineKeyboardRows = inlineKeyboardRows,
            poll = poll,
            viaBotUserId = viaBotUserId,
            isScheduled = isScheduled,
            hasProtectedContent = hasProtectedContent
        )
    }
}

data class TelegramWebAppLaunch(
    val launchId: Long,
    val url: String,
    val title: String,
    val botUserId: Long = 0L
)

sealed interface TelegramLinkResolution {
    data class OpenChat(
        val chat: ChatSummary,
        val notice: String? = null
    ) : TelegramLinkResolution

    data class OpenWebApp(
        val launch: TelegramWebAppLaunch
    ) : TelegramLinkResolution

    data class OpenExternalUrl(
        val url: String
    ) : TelegramLinkResolution

    data class Notice(
        val message: String
    ) : TelegramLinkResolution
}

data class TdLibContact(
    val userId: Long,
    val displayName: String,
    val username: String?,
    val phoneNumber: String,
    val statusLabel: String,
    val isBot: Boolean = false,
    val isBlocked: Boolean = false,
    val photoPath: String? = null
) {
    fun toContactProfile(): ContactProfile = ContactProfile(
        id = userId.toString(),
        displayName = displayName,
        usernameOrPhone = username?.let { "@$it" }
            ?: phoneNumber.takeIf { it.isNotBlank() }?.let { "+$it" }
            ?: "Telegram User #$userId",
        statusNote = statusLabel,
        isBlocked = isBlocked,
        isBot = isBot,
        isPreviewData = false,
        isDeviceContact = false,
        photoPath = photoPath
    )
}

enum class ProfileStoryMediaKind {
    PHOTO,
    VIDEO,
    UNSUPPORTED
}

data class TdLibProfileStoryUi(
    val storyId: Int,
    val chatId: Long,
    val mediaKind: ProfileStoryMediaKind,
    val previewLocalPath: String?,
    val mediaFileId: Int? = null,
    val videoFileId: Int? = null,
    val videoLocalPath: String? = null,
    val durationSec: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
    val caption: String = "",
    val dateSec: Int = 0,
    val isPostedToProfile: Boolean = true,
    val canTogglePosted: Boolean = true,
    val isUnsupported: Boolean = false,
    val isLive: Boolean = false
)

data class TdLibChatStoryCircleUi(
    val chatId: Long,
    val title: String,
    val avatarPath: String? = null,
    val hasUnread: Boolean = false,
    val isLive: Boolean = false,
    val maxReadStoryId: Int = 0,
    val latestStoryId: Int = 0,
    val latestDateSec: Int = 0,
    val stories: List<TdLibProfileStoryUi> = emptyList()
)

data class TdLibChannelVideoItem(
    val chatId: Long,
    val channelTitle: String,
    val messageId: Long,
    val fileId: Int,
    val fileName: String,
    val mimeType: String,
    val durationSec: Int,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val caption: String,
    val dateSec: Int,
    val supportsStreaming: Boolean,
    val isProtectedContent: Boolean,
    val localPath: String?,
    val thumbnailLocalPath: String?,
    val downloadedBytes: Long,
    val isDownloading: Boolean,
    val isDownloaded: Boolean
)

data class TdLibProfilePostsUi(
    val isLoading: Boolean = false,
    val posted: List<TdLibProfileStoryUi> = emptyList(),
    val archived: List<TdLibProfileStoryUi> = emptyList(),
    val errorMessage: String? = null
)

data class TdLibPeerProfile(
    val userId: Long,
    val firstName: String,
    val lastName: String,
    val displayName: String,
    val username: String?,
    val allUsernames: List<String> = emptyList(),
    val phoneNumber: String,
    val bio: String = "",
    val birthdateLabel: String? = null,
    val statusLabel: String,
    val isOnline: Boolean = false,
    val isBot: Boolean = false,
    val isVerified: Boolean = false,
    val isPremium: Boolean = false,
    val isContact: Boolean = false,
    val isMutualContact: Boolean = false,
    val isBlocked: Boolean = false,
    val canBeCalled: Boolean = false,
    val groupInCommonCount: Int = 0,
    val photoPath: String? = null,
    val botDescription: String? = null,
    val hasMainWebApp: Boolean = false,
    val botActiveUsers: Int = 0,
    val botVerificationLabel: String? = null,
    val affiliateCommissionPermille: Int = 0,
    val botPrivacyPolicyUrl: String? = null,
    val botMenuButtonText: String? = null,
    val botMenuButtonUrl: String? = null,
    val botCanJoinGroups: Boolean = false,
    val botChatId: Long? = null
)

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

enum class TdLibAdminAction {
    PROMOTE_ADMIN,
    DEMOTE_MEMBER,
    RESTRICT_MEDIA,
    BAN_USER
}

data class TdLibChatMemberUi(
    val userId: Long,
    val displayName: String,
    val username: String?,
    val roleLabel: String,
    val isCreator: Boolean = false,
    val isAdmin: Boolean = false,
    val isRestricted: Boolean = false,
    val isBanned: Boolean = false
)

data class TdLibChatGroupInfo(
    val chatId: Long,
    val title: String,
    val description: String,
    val memberCount: Int,
    val isChannel: Boolean,
    val isSupergroup: Boolean,
    val isAdminOrCreator: Boolean,
    val canChangeInfo: Boolean,
    val canDeleteMessages: Boolean,
    val canRestrictMembers: Boolean,
    val canPromoteMembers: Boolean,
    val canPinMessages: Boolean,
    val canPostMessages: Boolean,
    val inviteLink: String?,
    val members: List<TdLibChatMemberUi>
)

data class TdLibActiveSessionUi(
    val id: Long,
    val deviceModel: String,
    val platform: String,
    val systemVersion: String,
    val applicationName: String,
    val applicationVersion: String,
    val ipAddress: String,
    val location: String,
    val isCurrent: Boolean,
    val lastActiveLabel: String
)

enum class TdLibPrivacyKey(val label: String, val description: String) {
    PHONE_NUMBER("Phone Number", "Who can see your Telegram phone number"),
    LAST_SEEN("Last Seen & Online", "Who can see your last seen timestamp"),
    PROFILE_PHOTO("Profile Photos", "Who can view your profile photo"),
    CHAT_INVITES("Groups & Channels", "Who can add you to groups or channels"),
    FORWARD_LINKS("Forwarded Messages", "Who can link your account when forwarding")
}

enum class TdLibPrivacyRuleLevel(val label: String) {
    EVERYBODY("Everybody"),
    MY_CONTACTS("My Contacts"),
    NOBODY("Nobody")
}

data class TdLibStorageStatsUi(
    val filesSizeBytes: Long,
    val fileCount: Int,
    val databaseSizeBytes: Long,
    val logSizeBytes: Long
) {
    val totalBytes: Long
        get() = filesSizeBytes + databaseSizeBytes + logSizeBytes
}

enum class TdLibNotificationScope(val label: String) {
    PRIVATE_CHATS("Private Chats"),
    GROUP_CHATS("Group Chats"),
    CHANNEL_CHATS("Channels")
}

data class TdLibScopeNotificationConfig(
    val scope: TdLibNotificationScope,
    val isMuted: Boolean,
    val showPreview: Boolean,
    val disablePinned: Boolean,
    val disableMentions: Boolean
)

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

fun formatByteSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.2f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
        else -> "$bytes B"
    }
}
