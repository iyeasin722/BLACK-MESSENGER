package com.example.core.model

import kotlinx.serialization.Serializable

enum class ThemePreference(val label: String) {
    DARK("Obsidian Dark"),
    LIGHT("Clean Light"),
    SYSTEM("System Default")
}

enum class ChatType(val label: String) {
    PRIVATE("Private"),
    GROUP("Group"),
    CHANNEL("Channel"),
    BOT("Bot"),
    SECRET("Secret")
}

enum class AttachmentKind(val label: String) {
    IMAGE("Image"),
    VIDEO("Video"),
    AUDIO("Audio"),
    DOCUMENT("Document"),
    VOICE("Voice Note")
}

enum class MessageDeliveryStatus {
    LOCAL_DRAFT,
    QUEUED,
    SENT,
    DELIVERED,
    READ,
    FAILED
}

@Serializable
data class MessageReactionUi(
    val emoji: String,
    val count: Int,
    val isChosen: Boolean
)

@Serializable
data class ChatSummary(
    val id: String,
    val title: String,
    val handleOrSubtitle: String,
    val chatType: ChatType,
    val lastMessagePreview: String,
    val timestampLabel: String,
    val unreadCount: Int = 0,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isMuted: Boolean = false,
    val isSecret: Boolean = false,
    val isBot: Boolean = false,
    val isPreviewData: Boolean = false,
    val photoPath: String? = null
)

@Serializable
data class ChatMessage(
    val id: String,
    val chatId: String,
    val senderName: String,
    val isOutgoing: Boolean,
    val text: String,
    val attachmentName: String? = null,
    val attachmentSizeBytes: Long? = null,
    val attachmentKind: AttachmentKind? = null,
    val voiceDurationSec: Int? = null,
    val replyToSender: String? = null,
    val replyToSnippet: String? = null,
    val timestampLabel: String,
    val deliveryStatus: MessageDeliveryStatus,
    val isPreviewData: Boolean = false,
    val isEdited: Boolean = false,
    val isPinned: Boolean = false,
    val reactions: List<MessageReactionUi> = emptyList(),
    val numericId: Long? = null,
    val tdFileId: Int? = null,
    val localFilePath: String? = null,
    val transferredBytes: Long? = null,
    val isDownloading: Boolean = false,
    val isUploading: Boolean = false,
    val isDownloaded: Boolean = false,
    val forwardFromLabel: String? = null,
    val replyToMessageId: Long? = null,
    val thumbnailFileId: Int? = null,
    val thumbnailLocalPath: String? = null,
    val attachmentMimeType: String? = null,
    val isSticker: Boolean = false,
    val isAnimation: Boolean = false
)

data class ContactProfile(
    val id: String,
    val displayName: String,
    val usernameOrPhone: String,
    val statusNote: String,
    val isBlocked: Boolean = false,
    val isBot: Boolean = false,
    val isPreviewData: Boolean = false,
    val isDeviceContact: Boolean = false,
    val photoPath: String? = null
)

enum class ConnectionReadiness {
    SCAFFOLD_ONLY,
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

data class SystemHealthSnapshot(
    val protocolLabel: String = "TDLib MTProto",
    val readiness: ConnectionReadiness,
    val summary: String,
    val detail: String
)

data class UserProfilePrefs(
    val displayName: String = "Yeasin Ali",
    val bio: String = "Your App. Telegram's Infrastructure.",
    val messageAlertsEnabled: Boolean = true,
    val uploadNotificationsEnabled: Boolean = true,
    val inAppSoundsEnabled: Boolean = true
)
