package com.example.core.data.local

import com.example.core.model.AttachmentKind
import com.example.core.model.ChatType
import com.example.core.model.MessageReactionUi
import com.example.tdlib.TdLibChat
import com.example.tdlib.TdLibMediaAttachment
import com.example.tdlib.TdLibMessage
import com.example.tdlib.TdLibMessageSendState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Clean abstraction over the Room `tg_*` local cache so TDLib remains the authoritative MTProto
 * source of truth while UI/offline reads stay isolated per Telegram account.
 */
interface TelegramLocalCacheStore {
    fun observeChats(accountId: String): Flow<List<TdLibChat>>
    suspend fun getCachedChats(accountId: String): List<TdLibChat>
    suspend fun getCachedMessages(accountId: String, chatId: Long): List<TdLibMessage>
    suspend fun searchMessages(accountId: String, query: String, limit: Int = 30): List<TdLibMessage> = emptyList()
    suspend fun searchMessagesAdvanced(
        accountId: String,
        query: String,
        chatId: Long? = null,
        minDateSec: Int = 0,
        maxDateSec: Int = 0,
        limit: Int = 50
    ): List<TdLibMessage> = searchMessages(accountId, query, limit)
    suspend fun upsertAccountCache(account: TgAccountCacheEntity)
    suspend fun markActiveAccount(accountId: String)
    suspend fun upsertUsers(users: List<TgUserCacheEntity>)
    suspend fun upsertChats(accountId: String, chats: List<TdLibChat>)
    suspend fun upsertMessages(accountId: String, chatId: Long, messages: List<TdLibMessage>)
    suspend fun deleteMessages(accountId: String, chatId: Long, messageIds: List<Long>)
    suspend fun clearAccountCache(accountId: String)
}

object NoOpTelegramLocalCacheStore : TelegramLocalCacheStore {
    override fun observeChats(accountId: String): Flow<List<TdLibChat>> = emptyFlow()
    override suspend fun getCachedChats(accountId: String): List<TdLibChat> = emptyList()
    override suspend fun getCachedMessages(accountId: String, chatId: Long): List<TdLibMessage> = emptyList()
    override suspend fun upsertAccountCache(account: TgAccountCacheEntity) = Unit
    override suspend fun markActiveAccount(accountId: String) = Unit
    override suspend fun upsertUsers(users: List<TgUserCacheEntity>) = Unit
    override suspend fun upsertChats(accountId: String, chats: List<TdLibChat>) = Unit
    override suspend fun upsertMessages(accountId: String, chatId: Long, messages: List<TdLibMessage>) = Unit
    override suspend fun deleteMessages(accountId: String, chatId: Long, messageIds: List<Long>) = Unit
    override suspend fun clearAccountCache(accountId: String) = Unit
}

@Singleton
class RoomTelegramLocalCacheStore @Inject constructor(
    private val tgCacheDao: TgCacheDao
) : TelegramLocalCacheStore {

    private val json = Json { ignoreUnknownKeys = true }

    override fun observeChats(accountId: String): Flow<List<TdLibChat>> {
        return kotlinx.coroutines.flow.flow {
            tgCacheDao.observeChats(accountId).collect { rows ->
                emit(rows.map { row -> row.toDomainChat() })
            }
        }
    }

    override suspend fun getCachedChats(accountId: String): List<TdLibChat> {
        return tgCacheDao.getChatsSnapshot(accountId).map { it.toDomainChat() }
    }

    override suspend fun getCachedMessages(accountId: String, chatId: Long): List<TdLibMessage> {
        return tgCacheDao.getMessagesSnapshot(accountId, chatId).map { it.toDomainMessage() }
    }

    override suspend fun searchMessages(accountId: String, query: String, limit: Int): List<TdLibMessage> {
        val clean = query.trim()
        if (clean.isEmpty()) return emptyList()
        return tgCacheDao.searchMessagesAcrossChats(accountId, clean, limit).map { it.toDomainMessage() }
    }

    override suspend fun searchMessagesAdvanced(
        accountId: String,
        query: String,
        chatId: Long?,
        minDateSec: Int,
        maxDateSec: Int,
        limit: Int
    ): List<TdLibMessage> {
        return tgCacheDao.searchMessagesAdvanced(
            accountId = accountId,
            query = query.trim(),
            chatId = chatId,
            minDateSec = minDateSec,
            maxDateSec = maxDateSec,
            limit = limit
        ).map { it.toDomainMessage() }
    }

    override suspend fun upsertAccountCache(account: TgAccountCacheEntity) {
        tgCacheDao.upsertAccount(account)
    }

    override suspend fun markActiveAccount(accountId: String) {
        ensureAccountRow(accountId)
        tgCacheDao.markActiveAccount(accountId)
    }

    override suspend fun upsertUsers(users: List<TgUserCacheEntity>) {
        if (users.isEmpty()) return
        users.asSequence().map { it.accountId }.distinct().forEach { ensureAccountRow(it) }
        tgCacheDao.upsertUsers(users)
    }

    override suspend fun upsertChats(accountId: String, chats: List<TdLibChat>) {
        if (chats.isEmpty()) return
        ensureAccountRow(accountId)
        val now = System.currentTimeMillis()
        tgCacheDao.upsertChats(
            chats.map { chat ->
                TgChatCacheEntity(
                    accountId = accountId,
                    chatId = chat.id,
                    chatType = chat.chatType.name,
                    title = chat.title,
                    subtitle = chat.subtitle,
                    lastMessageId = null,
                    lastMessagePreview = chat.lastMessagePreview,
                    lastMessageDateSec = chat.lastMessageDateSec,
                    unreadCount = chat.unreadCount,
                    lastReadInboxMessageId = chat.lastReadInboxMessageId,
                    lastReadOutboxMessageId = chat.lastReadOutboxMessageId,
                    isPinned = chat.isPinned,
                    isArchived = chat.isArchived,
                    isMuted = chat.isMuted,
                    isSecret = chat.isSecret,
                    isBot = chat.isBot,
                    isChannel = chat.isChannel,
                    canPostMessages = chat.canPostMessages,
                    privatePeerUserId = chat.privateUserId,
                    orderRank = chat.order,
                    updatedEpochMs = now
                )
            }
        )
    }

    override suspend fun upsertMessages(accountId: String, chatId: Long, messages: List<TdLibMessage>) {
        if (messages.isEmpty()) return
        ensureAccountRow(accountId)
        ensureChatRow(accountId, chatId)
        tgCacheDao.upsertMessages(
            messages.map { msg ->
                TgMessageCacheEntity(
                    accountId = accountId,
                    chatId = chatId,
                    messageId = msg.id,
                    senderUserId = null,
                    senderName = msg.senderName,
                    isOutgoing = msg.isOutgoing,
                    textBody = msg.text,
                    dateSec = msg.dateSec,
                    editDateSec = msg.editDateSec,
                    isPinned = msg.isPinned,
                    sendState = msg.sendState.name,
                    sendError = msg.sendError,
                    replyToMessageId = msg.replyToMessageId,
                    replyToSender = msg.replyToSender,
                    replyToSnippet = msg.replyToSnippet,
                    forwardFromLabel = msg.forwardFromLabel,
                    mediaKind = msg.media?.kind?.name,
                    tdFileId = msg.media?.fileId,
                    mediaFileName = msg.media?.fileName,
                    mediaMimeType = msg.media?.mimeType,
                    mediaSizeBytes = msg.media?.expectedSizeBytes,
                    localFilePath = msg.media?.localPath,
                    reactionsJson = json.encodeToString(msg.reactions)
                )
            }
        )
    }

    private suspend fun ensureAccountRow(accountId: String) {
        tgCacheDao.insertAccountIfMissing(
            TgAccountCacheEntity(
                accountId = accountId,
                tgUserId = null,
                displayName = "Telegram Account",
                phoneMasked = "",
                username = null,
                profilePhotoPath = null,
                unreadTotal = 0,
                isActive = false
            )
        )
    }

    private suspend fun ensureChatRow(accountId: String, chatId: Long) {
        tgCacheDao.insertChatIfMissing(
            TgChatCacheEntity(
                accountId = accountId,
                chatId = chatId,
                chatType = ChatType.PRIVATE.name,
                title = "Chat #$chatId",
                subtitle = "",
                lastMessageId = null,
                lastMessagePreview = "",
                lastMessageDateSec = 0
            )
        )
    }

    override suspend fun deleteMessages(accountId: String, chatId: Long, messageIds: List<Long>) {
        if (messageIds.isNotEmpty()) {
            tgCacheDao.deleteMessages(accountId, chatId, messageIds)
        }
    }

    override suspend fun clearAccountCache(accountId: String) {
        tgCacheDao.deleteAccountCascade(accountId)
    }

    private fun TgChatCacheEntity.toDomainChat(): TdLibChat = TdLibChat(
        id = chatId,
        title = title,
        chatType = runCatching { ChatType.valueOf(chatType) }.getOrDefault(ChatType.PRIVATE),
        subtitle = subtitle,
        lastMessagePreview = lastMessagePreview,
        lastMessageDateSec = lastMessageDateSec,
        unreadCount = unreadCount,
        lastReadInboxMessageId = lastReadInboxMessageId,
        lastReadOutboxMessageId = lastReadOutboxMessageId,
        isPinned = isPinned,
        isArchived = isArchived,
        isMuted = isMuted,
        isSecret = isSecret,
        isBot = isBot,
        isChannel = isChannel,
        canPostMessages = canPostMessages,
        order = orderRank,
        privateUserId = privatePeerUserId
    )

    private fun TgMessageCacheEntity.toDomainMessage(): TdLibMessage {
        val parsedReactions = runCatching {
            json.decodeFromString<List<MessageReactionUi>>(reactionsJson)
        }.getOrDefault(emptyList())
        val kindName = mediaKind
        val fileId = tdFileId
        val parsedMedia = if (kindName != null && fileId != null) {
            val kind = runCatching { AttachmentKind.valueOf(kindName) }
                .getOrDefault(AttachmentKind.DOCUMENT)
            val size = mediaSizeBytes ?: 0L
            TdLibMediaAttachment(
                fileId = fileId,
                kind = kind,
                fileName = mediaFileName ?: "attachment",
                mimeType = mediaMimeType ?: "application/octet-stream",
                expectedSizeBytes = size,
                downloadedBytes = if (!localFilePath.isNullOrBlank()) size else 0L,
                uploadedBytes = size,
                isDownloadingActive = false,
                isDownloadingCompleted = !localFilePath.isNullOrBlank(),
                isUploadingActive = false,
                isUploadingCompleted = true,
                localPath = localFilePath
            )
        } else {
            null
        }
        return TdLibMessage(
            id = messageId,
            chatId = chatId,
            senderName = senderName,
            isOutgoing = isOutgoing,
            text = textBody,
            dateSec = dateSec,
            editDateSec = editDateSec,
            isPinned = isPinned,
            reactions = parsedReactions,
            sendState = runCatching { TdLibMessageSendState.valueOf(sendState) }
                .getOrDefault(TdLibMessageSendState.SENT),
            sendError = sendError,
            replyToMessageId = replyToMessageId,
            replyToSender = replyToSender,
            replyToSnippet = replyToSnippet,
            forwardFromLabel = forwardFromLabel,
            media = parsedMedia
        )
    }
}
