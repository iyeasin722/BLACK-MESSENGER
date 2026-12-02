package com.example.data.black

import com.example.call.model.BlackCallSignal
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class BlackRegisterRequest(
    val username: String,
    val email: String,
    val displayName: String,
    val password: String
)

@JsonClass(generateAdapter = true)
data class BlackLoginRequest(
    val identifier: String,
    val password: String
)

@JsonClass(generateAdapter = true)
data class BlackAuthResponse(
    val accessToken: String,
    val refreshToken: String,
    val user: BlackUserDto
)

@JsonClass(generateAdapter = true)
data class BlackUserDto(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class BlackConversationDto(
    val id: String,
    val type: String,
    val title: String,
    val subtitle: String? = null,
    val lastMessagePreview: String? = null,
    val unreadCount: Int = 0,
    val updatedAtIso: String
)

@JsonClass(generateAdapter = true)
data class BlackMessageDto(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val body: String,
    val attachmentId: String? = null,
    val deliveryStatus: String,
    val createdAtIso: String
)

@JsonClass(generateAdapter = true)
data class BlackSendMessageRequest(
    val conversationId: String,
    val body: String,
    val attachmentId: String? = null,
    val clientMessageId: String
)

@JsonClass(generateAdapter = true)
data class UploadInitRequest(
    val fileName: String,
    val mimeType: String,
    val totalBytes: Long,
    val chunkSizeBytes: Int,
    val sha256Checksum: String? = null
)

@JsonClass(generateAdapter = true)
data class UploadInitResponse(
    val uploadId: String,
    val chunkSizeBytes: Int,
    val uploadedChunks: List<Int> = emptyList()
)

@JsonClass(generateAdapter = true)
data class UploadChunkResponse(
    val uploadId: String,
    val chunkIndex: Int,
    val receivedBytes: Long
)

@JsonClass(generateAdapter = true)
data class UploadCompleteResponse(
    val attachmentId: String,
    val url: String,
    val sizeBytes: Long
)

@JsonClass(generateAdapter = true)
data class BlockUserRequest(
    val targetUserId: String,
    val reason: String
)

@JsonClass(generateAdapter = true)
data class ReportAbuseRequest(
    val targetUserId: String?,
    val conversationId: String?,
    val category: String,
    val details: String
)

sealed interface BlackWsEvent {
    data object Connected : BlackWsEvent
    data class Disconnected(val reason: String) : BlackWsEvent
    data class MessageCreated(val conversationId: String, val messageId: String, val senderName: String, val body: String) : BlackWsEvent
    data class ReceiptUpdated(val messageId: String, val status: String) : BlackWsEvent
    data class CallSignal(val signal: BlackCallSignal) : BlackWsEvent
    data class Error(val message: String) : BlackWsEvent
}
