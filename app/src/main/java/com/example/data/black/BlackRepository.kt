package com.example.data.black

import com.example.core.data.local.BlockedUserEntity
import com.example.core.data.local.ChatDao
import com.example.core.data.local.ChatEntity
import com.example.core.data.local.MessageEntity
import com.example.core.data.local.ModerationDao
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.SystemMode
import com.example.core.security.BlackSessionTokens
import com.example.core.security.SecureTokenStore
import com.squareup.moshi.Moshi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BlackRepository @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val moshi: Moshi,
    private val tokenStore: SecureTokenStore,
    private val chatDao: ChatDao,
    private val moderationDao: ModerationDao,
    private val webSocketClient: BlackWebSocketClient
) {
    val activeUsernameFlow: Flow<String?> = tokenStore.blackUsernameFlow
    val baseUrlFlow: Flow<String> = tokenStore.blackBaseUrlFlow
    val wsConnectedFlow = webSocketClient.isConnected

    val cachedChatsFlow: Flow<List<ChatSummary>> =
        chatDao.observeChatsByMode(SystemMode.BLACK.name).map { entities ->
            entities.map { e ->
                ChatSummary(
                    id = e.chatId,
                    mode = SystemMode.BLACK,
                    title = e.title,
                    handleOrSubtitle = e.handleOrSubtitle,
                    chatType = runCatching { ChatType.valueOf(e.chatType) }.getOrDefault(ChatType.PRIVATE),
                    lastMessagePreview = e.lastMessagePreview,
                    timestampLabel = e.timestampLabel,
                    unreadCount = e.unreadCount,
                    isPinned = e.isPinned,
                    isPreviewData = false
                )
            }
        }

    private suspend fun buildApi(): BlackApiService {
        val baseUrl = tokenStore.blackBaseUrlFlow.first()
        return Retrofit.Builder()
            .baseUrl("$baseUrl/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(BlackApiService::class.java)
    }

    suspend fun register(
        username: String,
        email: String,
        displayName: String,
        password: String
    ): Result<BlackUserDto> = runCatching {
        val response = buildApi().register(
            BlackRegisterRequest(
                username = username.trim(),
                email = email.trim(),
                displayName = displayName.trim(),
                password = password
            )
        )
        tokenStore.saveBlackSession(
            BlackSessionTokens(
                accessToken = response.accessToken,
                refreshToken = response.refreshToken,
                username = response.user.username,
                userId = response.user.id
            )
        )
        connectWebSocketIfAuthenticated()
        response.user
    }

    suspend fun login(identifier: String, password: String): Result<BlackUserDto> = runCatching {
        val response = buildApi().login(
            BlackLoginRequest(identifier = identifier.trim(), password = password)
        )
        tokenStore.saveBlackSession(
            BlackSessionTokens(
                accessToken = response.accessToken,
                refreshToken = response.refreshToken,
                username = response.user.username,
                userId = response.user.id
            )
        )
        connectWebSocketIfAuthenticated()
        response.user
    }

    suspend fun logout() {
        webSocketClient.disconnect()
        tokenStore.clearBlackSession()
    }

    suspend fun refreshConversations(): Result<Unit> = runCatching {
        val session = tokenStore.getBlackSession()
            ?: error("Sign in to your BLACK Mode account first.")
        val dtos = buildApi().getConversations("Bearer ${session.accessToken}")
        val now = System.currentTimeMillis()
        val entities = dtos.map { dto ->
            ChatEntity(
                compositeId = "${SystemMode.BLACK.name}:${dto.id}",
                chatId = dto.id,
                mode = SystemMode.BLACK.name,
                title = dto.title,
                handleOrSubtitle = dto.subtitle ?: dto.type,
                chatType = runCatching { ChatType.valueOf(dto.type.uppercase()) }.getOrDefault(ChatType.PRIVATE).name,
                lastMessagePreview = dto.lastMessagePreview ?: "",
                timestampLabel = dto.updatedAtIso.take(16).replace('T', ' '),
                unreadCount = dto.unreadCount,
                isPinned = false,
                updatedAtEpochMs = now
            )
        }
        chatDao.upsertChats(entities)
    }

    suspend fun sendMessage(conversationId: String, text: String): Result<Unit> = runCatching {
        val session = tokenStore.getBlackSession()
            ?: error("Sign in to your BLACK Mode account first.")
        val dto = buildApi().sendMessage(
            bearerToken = "Bearer ${session.accessToken}",
            request = BlackSendMessageRequest(
                conversationId = conversationId,
                body = text.trim(),
                clientMessageId = UUID.randomUUID().toString()
            )
        )
        chatDao.upsertMessage(
            MessageEntity(
                id = dto.id,
                chatCompositeId = "${SystemMode.BLACK.name}:$conversationId",
                chatId = conversationId,
                mode = SystemMode.BLACK.name,
                senderName = dto.senderName,
                isOutgoing = true,
                text = dto.body,
                attachmentName = null,
                attachmentSizeBytes = null,
                deliveryStatus = dto.deliveryStatus,
                createdAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun blockAndReportUser(
        targetUserId: String,
        displayName: String,
        reason: String
    ): Result<Unit> = runCatching {
        moderationDao.blockUser(
            BlockedUserEntity(
                compositeUserId = "${SystemMode.BLACK.name}:$targetUserId",
                mode = SystemMode.BLACK.name,
                userId = targetUserId,
                displayName = displayName,
                reason = reason,
                blockedAtEpochMs = System.currentTimeMillis()
            )
        )
        val session = tokenStore.getBlackSession()
        if (session != null) {
            val api = buildApi()
            api.blockUser("Bearer ${session.accessToken}", BlockUserRequest(targetUserId, reason))
            api.reportAbuse(
                "Bearer ${session.accessToken}",
                ReportAbuseRequest(targetUserId, null, "USER_REPORT", reason)
            )
        }
    }

    suspend fun searchPeers(query: String = ""): Result<List<com.example.call.model.BlackPeerUserDto>> = runCatching {
        val session = tokenStore.getBlackSession()
            ?: error("Sign in to your BLACK Mode account first.")
        buildApi().searchUsers("Bearer ${session.accessToken}", query.trim())
    }

    suspend fun fetchIceServers(): Result<com.example.call.model.IceServersResponse> = runCatching {
        val session = tokenStore.getBlackSession()
            ?: error("Sign in to your BLACK Mode account first.")
        buildApi().getIceServers("Bearer ${session.accessToken}")
    }

    suspend fun fetchCallHistory(): Result<List<com.example.call.model.BlackCallHistoryDto>> = runCatching {
        val session = tokenStore.getBlackSession()
            ?: error("Sign in to your BLACK Mode account first.")
        buildApi().getCallHistory("Bearer ${session.accessToken}")
    }

    suspend fun endCallRest(callId: String, reason: String = "COMPLETED"): Result<Unit> = runCatching {
        val session = tokenStore.getBlackSession()
            ?: error("Sign in to your BLACK Mode account first.")
        buildApi().endCallRest(
            bearerToken = "Bearer ${session.accessToken}",
            callId = callId,
            request = com.example.call.model.EndCallRestRequest(reason)
        )
    }

    suspend fun getCurrentSession(): BlackSessionTokens? = tokenStore.getBlackSession()

    suspend fun connectWebSocketIfAuthenticated() {
        val session = tokenStore.getBlackSession() ?: return
        val baseUrl = tokenStore.blackBaseUrlFlow.first()
        val wssUrl = baseUrl.replaceFirst("https://", "wss://") + "/ws"
        webSocketClient.connect(wssUrl, session.accessToken)
    }
}
