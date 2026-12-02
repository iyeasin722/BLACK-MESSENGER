package com.example.core.model

import kotlinx.serialization.Serializable

enum class SystemMode(val displayName: String, val protocolLabel: String) {
    TELEGRAM("Telegram Mode", "TDLib MTProto"),
    BLACK("BLACK Mode", "REST + WebSocket")
}

enum class ThemePreference(val label: String) {
    DARK("Obsidian Dark"),
    LIGHT("Clean Light"),
    SYSTEM("System Default")
}

enum class ChatType(val label: String) {
    PRIVATE("Private"),
    GROUP("Group"),
    CHANNEL("Channel")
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
data class ChatSummary(
    val id: String,
    val mode: SystemMode,
    val title: String,
    val handleOrSubtitle: String,
    val chatType: ChatType,
    val lastMessagePreview: String,
    val timestampLabel: String,
    val unreadCount: Int = 0,
    val isPinned: Boolean = false,
    val isPreviewData: Boolean = false
)

@Serializable
data class ChatMessage(
    val id: String,
    val chatId: String,
    val mode: SystemMode,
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
    val numericId: Long? = null,
    val tdFileId: Int? = null,
    val localFilePath: String? = null,
    val transferredBytes: Long? = null,
    val isDownloading: Boolean = false,
    val isUploading: Boolean = false,
    val isDownloaded: Boolean = false,
    val forwardFromLabel: String? = null
)

data class ContactProfile(
    val id: String,
    val mode: SystemMode,
    val displayName: String,
    val usernameOrPhone: String,
    val statusNote: String,
    val isBlocked: Boolean = false,
    val isPreviewData: Boolean = false,
    val isDeviceContact: Boolean = false
)

enum class ConnectionReadiness {
    SCAFFOLD_ONLY,
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

data class SystemHealthSnapshot(
    val mode: SystemMode,
    val readiness: ConnectionReadiness,
    val summary: String,
    val detail: String
)

data class UserProfilePrefs(
    val displayName: String = "Yeasin Ali",
    val bio: String = "Building BLACK MESSENGER · Powered by Yeasin XYZ",
    val readReceiptsEnabled: Boolean = true,
    val privacyShieldEnabled: Boolean = true,
    val messageAlertsEnabled: Boolean = true,
    val uploadNotificationsEnabled: Boolean = true,
    val inAppSoundsEnabled: Boolean = true
)
