package com.example

import android.net.Uri
import com.example.core.model.AttachmentKind
import com.example.core.security.TdLibEncryptionKeyProvider
import com.example.tdlib.StagedTdLibMedia
import com.example.tdlib.TdLibEnvironmentProvider
import com.example.tdlib.TdLibSessionDriver
import com.example.tdlib.TdLibSessionDriverFactory
import com.example.tdlib.TelegramMediaStaging
import dev.g000sha256.tdl.TdlResult
import dev.g000sha256.tdl.dto.AuthorizationState
import dev.g000sha256.tdl.dto.Chat
import dev.g000sha256.tdl.dto.ChatAvailableReactionsAll
import dev.g000sha256.tdl.dto.ChatListMain
import dev.g000sha256.tdl.dto.ChatNotificationSettings
import dev.g000sha256.tdl.dto.ChatPermissions
import dev.g000sha256.tdl.dto.ChatPosition
import dev.g000sha256.tdl.dto.ChatTypePrivate
import dev.g000sha256.tdl.dto.Chats
import dev.g000sha256.tdl.dto.ConnectionState
import dev.g000sha256.tdl.dto.Document
import dev.g000sha256.tdl.dto.File
import dev.g000sha256.tdl.dto.FileType
import dev.g000sha256.tdl.dto.FileTypeDocument
import dev.g000sha256.tdl.dto.FormattedText
import dev.g000sha256.tdl.dto.InputMessageContent
import dev.g000sha256.tdl.dto.LocalFile
import dev.g000sha256.tdl.dto.Message
import dev.g000sha256.tdl.dto.MessageContent
import dev.g000sha256.tdl.dto.MessageDocument
import dev.g000sha256.tdl.dto.MessageForwardInfo
import dev.g000sha256.tdl.dto.MessageOriginUser
import dev.g000sha256.tdl.dto.MessageSenderUser
import dev.g000sha256.tdl.dto.MessageSendingState
import dev.g000sha256.tdl.dto.MessageText
import dev.g000sha256.tdl.dto.Messages
import dev.g000sha256.tdl.dto.Ok
import dev.g000sha256.tdl.dto.RemoteFile
import dev.g000sha256.tdl.dto.UpdateAuthorizationState
import dev.g000sha256.tdl.dto.UpdateChatLastMessage
import dev.g000sha256.tdl.dto.UpdateChatPosition
import dev.g000sha256.tdl.dto.UpdateChatReadInbox
import dev.g000sha256.tdl.dto.UpdateChatReadOutbox
import dev.g000sha256.tdl.dto.UpdateConnectionState
import dev.g000sha256.tdl.dto.UpdateFile
import dev.g000sha256.tdl.dto.UpdateMessageContent
import dev.g000sha256.tdl.dto.UpdateMessageSendFailed
import dev.g000sha256.tdl.dto.UpdateMessageSendSucceeded
import dev.g000sha256.tdl.dto.UpdateNewChat
import dev.g000sha256.tdl.dto.UpdateNewMessage
import dev.g000sha256.tdl.dto.UpdateUser
import dev.g000sha256.tdl.dto.User
import dev.g000sha256.tdl.dto.UserStatusOnline
import dev.g000sha256.tdl.dto.UserTypeRegular
import dev.g000sha256.tdl.dto.Usernames
import dev.g000sha256.tdl.dto.Users
import dev.g000sha256.tdl.dto.VideoChat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import java.io.File as JavaFile

internal fun <T : Any> tdlSuccess(value: T): TdlResult<T> {
    val ctor = TdlResult.Success::class.java.declaredConstructors.first()
    ctor.isAccessible = true
    @Suppress("UNCHECKED_CAST")
    return ctor.newInstance(value) as TdlResult<T>
}

internal fun tdlFailure(code: Int, message: String): TdlResult<Nothing> {
    val ctor = TdlResult.Failure::class.java.declaredConstructors.first()
    ctor.isAccessible = true
    return ctor.newInstance(code, message) as TdlResult<Nothing>
}

internal class FakeTdLibEnvironmentProvider(
    override var apiId: Int = 123456,
    override var apiHash: String = "0123456789abcdef0123456789abcdef",
    var nativeLoaded: Boolean = true,
    rootDir: JavaFile = JavaFile(System.getProperty("java.io.tmpdir"), "black_messenger_td_test")
) : TdLibEnvironmentProvider {
    override val databaseDir: JavaFile = JavaFile(rootDir, "db")
    override val filesDir: JavaFile = JavaFile(rootDir, "files")
    override val stagingDir: JavaFile = JavaFile(rootDir, "staging")
    override val deviceModel: String = "TestDevice"
    override val systemVersion: String = "Android 15"
    override val applicationVersion: String = "1.0.0-test"
    override val systemLanguageCode: String = "en"

    override fun ensureNativeLibraryLoaded(): Boolean = nativeLoaded
}

internal class FakeTdLibEncryptionKeyProvider(
    val fixedKey: ByteArray = ByteArray(32) { (it + 1).toByte() }
) : TdLibEncryptionKeyProvider {
    var clearedCount = 0
    override suspend fun getOrCreateTdLibDbEncryptionKey(): ByteArray = fixedKey.copyOf()
    override suspend fun clearTdLibEncryptionKey() {
        clearedCount++
    }
}

internal class FakeTelegramMediaStaging : TelegramMediaStaging {
    val cleanedPaths = mutableListOf<String>()
    var nextPrepared: StagedTdLibMedia = StagedTdLibMedia(
        localPath = "/tmp/test_doc.pdf",
        fileName = "test_doc.pdf",
        mimeType = "application/pdf",
        sizeBytes = 1024L,
        kind = AttachmentKind.DOCUMENT,
        tdFileType = FileTypeDocument(),
        isTemporaryCopy = true
    )

    override suspend fun prepareMediaForTdLib(uri: Uri, stagingDir: JavaFile): StagedTdLibMedia = nextPrepared

    override fun cleanupStagedFile(path: String?, stagingDir: JavaFile) {
        if (path != null) cleanedPaths.add(path)
    }
}

internal class FakeTdLibSessionDriverFactory(
    private val driverProvider: () -> FakeTdLibSessionDriver
) : TdLibSessionDriverFactory {
    var createCount = 0
    override fun create(): TdLibSessionDriver {
        createCount++
        return driverProvider()
    }
}

internal class FakeTdLibSessionDriver : TdLibSessionDriver {
    private val _authUpdates = MutableSharedFlow<UpdateAuthorizationState>(extraBufferCapacity = 64)
    private val _connUpdates = MutableSharedFlow<UpdateConnectionState>(extraBufferCapacity = 64)
    private val _newChatUpdates = MutableSharedFlow<UpdateNewChat>(extraBufferCapacity = 64)
    private val _chatLastMsgUpdates = MutableSharedFlow<UpdateChatLastMessage>(extraBufferCapacity = 64)
    private val _chatPositionUpdates = MutableSharedFlow<UpdateChatPosition>(extraBufferCapacity = 64)
    private val _chatReadInboxUpdates = MutableSharedFlow<UpdateChatReadInbox>(extraBufferCapacity = 64)
    private val _chatReadOutboxUpdates = MutableSharedFlow<UpdateChatReadOutbox>(extraBufferCapacity = 64)
    private val _newMessageUpdates = MutableSharedFlow<UpdateNewMessage>(extraBufferCapacity = 64)
    private val _msgSendSucceededUpdates = MutableSharedFlow<UpdateMessageSendSucceeded>(extraBufferCapacity = 64)
    private val _msgSendFailedUpdates = MutableSharedFlow<UpdateMessageSendFailed>(extraBufferCapacity = 64)
    private val _msgContentUpdates = MutableSharedFlow<UpdateMessageContent>(extraBufferCapacity = 64)
    private val _userUpdates = MutableSharedFlow<UpdateUser>(extraBufferCapacity = 64)
    private val _fileUpdates = MutableSharedFlow<UpdateFile>(extraBufferCapacity = 64)

    override val authorizationStateUpdates: Flow<UpdateAuthorizationState> = _authUpdates
    override val connectionStateUpdates: Flow<UpdateConnectionState> = _connUpdates
    override val newChatUpdates: Flow<UpdateNewChat> = _newChatUpdates
    override val chatLastMessageUpdates: Flow<UpdateChatLastMessage> = _chatLastMsgUpdates
    override val chatPositionUpdates: Flow<UpdateChatPosition> = _chatPositionUpdates
    override val chatReadInboxUpdates: Flow<UpdateChatReadInbox> = _chatReadInboxUpdates
    override val chatReadOutboxUpdates: Flow<UpdateChatReadOutbox> = _chatReadOutboxUpdates
    override val newMessageUpdates: Flow<UpdateNewMessage> = _newMessageUpdates
    override val messageSendSucceededUpdates: Flow<UpdateMessageSendSucceeded> = _msgSendSucceededUpdates
    override val messageSendFailedUpdates: Flow<UpdateMessageSendFailed> = _msgSendFailedUpdates
    override val messageContentUpdates: Flow<UpdateMessageContent> = _msgContentUpdates
    override val userUpdates: Flow<UpdateUser> = _userUpdates
    override val fileUpdates: Flow<UpdateFile> = _fileUpdates

    var logVerbosityLevel: Int? = null
    var capturedDbKey: ByteArray? = null
    var capturedApiId: Int? = null
    var capturedApiHash: String? = null
    var submittedPhone: String? = null
    var submittedCode: String? = null
    var resendCodeCount = 0
    var registeredFirstName: String? = null
    var registeredLastName: String? = null
    var submittedPassword: String? = null
    var logOutCount = 0

    var meUser: User = TdLibTestFactories.makeUser(id = 1001L, firstName = "Yeasin", lastName = "Ali", username = "yeasin_tg", phone = "8801700000001")
    val usersById = mutableMapOf<Long, User>()
    val chatsById = mutableMapOf<Long, Chat>()
    val historyByChatAndFromId = mutableMapOf<Pair<Long, Long>, List<Message>>()
    var contactsUserIds: LongArray = longArrayOf()
    val sentPayloads = mutableListOf<Triple<Long, Long?, InputMessageContent>>()
    val forwardedCalls = mutableListOf<Triple<Long, Long, LongArray>>()
    val cancelledUploadIds = mutableListOf<Int>()
    val cancelledDownloadIds = mutableListOf<Int>()
    var nextSentMessageProvider: (Long, Long?, InputMessageContent) -> TdlResult<Message> = { chatId, _, content ->
        tdlSuccess(TdLibTestFactories.makeMessage(id = 9001L, chatId = chatId, senderUserId = meUser.id, isOutgoing = true, content = content.toFallbackMessageContent()))
    }
    var nextPreliminaryFileResult: TdlResult<File> = tdlSuccess(
        TdLibTestFactories.makeFile(id = 77, size = 10_000L, isUploadingActive = true, isUploadingCompleted = false, uploadedSize = 0L)
    )
    var nextDownloadFileResult: TdlResult<File> = tdlSuccess(
        TdLibTestFactories.makeFile(id = 88, size = 5_000L, isDownloadingActive = true, isDownloadingCompleted = false, downloadedSize = 1_000L)
    )

    fun emitAuthState(state: AuthorizationState) {
        _authUpdates.tryEmit(UpdateAuthorizationState(state))
    }

    fun emitConnectionState(state: ConnectionState) {
        _connUpdates.tryEmit(UpdateConnectionState(state))
    }

    fun emitNewChat(chat: Chat) {
        chatsById[chat.id] = chat
        _newChatUpdates.tryEmit(UpdateNewChat(chat))
    }

    fun emitNewMessage(message: Message) {
        _newMessageUpdates.tryEmit(UpdateNewMessage(message))
    }

    fun emitSendSucceeded(oldMessageId: Long, message: Message) {
        _msgSendSucceededUpdates.tryEmit(UpdateMessageSendSucceeded(message, oldMessageId))
    }

    fun emitSendFailed(oldMessageId: Long, message: Message, code: Int, reason: String) {
        _msgSendFailedUpdates.tryEmit(UpdateMessageSendFailed(message, oldMessageId, dev.g000sha256.tdl.dto.Error(code, reason)))
    }

    fun emitReadOutbox(chatId: Long, lastReadOutboxId: Long) {
        _chatReadOutboxUpdates.tryEmit(UpdateChatReadOutbox(chatId, lastReadOutboxId))
    }

    fun emitFile(file: File) {
        _fileUpdates.tryEmit(UpdateFile(file))
    }

    override suspend fun setLogVerbosityLevel(level: Int): TdlResult<Ok> {
        logVerbosityLevel = level
        return tdlSuccess(Ok())
    }

    override suspend fun setTdlibParameters(
        databaseDirectory: String,
        filesDirectory: String,
        databaseEncryptionKey: ByteArray,
        apiId: Int,
        apiHash: String,
        systemLanguageCode: String,
        deviceModel: String,
        systemVersion: String,
        applicationVersion: String
    ): TdlResult<Ok> {
        capturedDbKey = databaseEncryptionKey.copyOf()
        capturedApiId = apiId
        capturedApiHash = apiHash
        return tdlSuccess(Ok())
    }

    override suspend fun setAuthenticationPhoneNumber(phoneE164: String): TdlResult<Ok> {
        submittedPhone = phoneE164
        return tdlSuccess(Ok())
    }

    override suspend fun checkAuthenticationCode(code: String): TdlResult<Ok> {
        submittedCode = code
        return tdlSuccess(Ok())
    }

    override suspend fun resendAuthenticationCode(): TdlResult<Ok> {
        resendCodeCount++
        return tdlSuccess(Ok())
    }

    override suspend fun checkAuthenticationPassword(password: String): TdlResult<Ok> {
        submittedPassword = password
        return tdlSuccess(Ok())
    }

    override suspend fun registerUser(firstName: String, lastName: String): TdlResult<Ok> {
        registeredFirstName = firstName
        registeredLastName = lastName
        return tdlSuccess(Ok())
    }

    override suspend fun logOut(): TdlResult<Ok> {
        logOutCount++
        return tdlSuccess(Ok())
    }

    override suspend fun close(): TdlResult<Ok> = tdlSuccess(Ok())

    override suspend fun loadChats(limit: Int): TdlResult<Ok> = tdlSuccess(Ok())

    override suspend fun getChats(limit: Int): TdlResult<Chats> =
        tdlSuccess(Chats(chatsById.size, chatsById.keys.toLongArray()))

    override suspend fun getChat(chatId: Long): TdlResult<Chat> =
        chatsById[chatId]?.let { tdlSuccess(it) } ?: tdlFailure(404, "Chat not found")

    override suspend fun getChatHistory(chatId: Long, fromMessageId: Long, offset: Int, limit: Int): TdlResult<Messages> {
        val msgs = historyByChatAndFromId[chatId to fromMessageId].orEmpty()
        return tdlSuccess(Messages(msgs.size, msgs.toTypedArray()))
    }

    override suspend fun sendMessage(chatId: Long, replyToMessageId: Long?, content: InputMessageContent): TdlResult<Message> {
        sentPayloads.add(Triple(chatId, replyToMessageId, content))
        return nextSentMessageProvider(chatId, replyToMessageId, content)
    }

    override suspend fun forwardMessages(targetChatId: Long, fromChatId: Long, messageIds: LongArray): TdlResult<Messages> {
        forwardedCalls.add(Triple(targetChatId, fromChatId, messageIds))
        val forwarded = messageIds.map { id ->
            TdLibTestFactories.makeMessage(
                id = id + 5000L,
                chatId = targetChatId,
                senderUserId = meUser.id,
                isOutgoing = true,
                text = "Forwarded msg #$id",
                forwardOriginUserId = meUser.id
            )
        }
        return tdlSuccess(Messages(forwarded.size, forwarded.toTypedArray()))
    }

    override suspend fun downloadFile(fileId: Int, priority: Int): TdlResult<File> = nextDownloadFileResult

    override suspend fun cancelDownloadFile(fileId: Int): TdlResult<Ok> {
        cancelledDownloadIds.add(fileId)
        return tdlSuccess(Ok())
    }

    override suspend fun preliminaryUploadFile(localPath: String, fileType: FileType, priority: Int): TdlResult<File> =
        nextPreliminaryFileResult

    override suspend fun cancelPreliminaryUploadFile(fileId: Int): TdlResult<Ok> {
        cancelledUploadIds.add(fileId)
        return tdlSuccess(Ok())
    }

    override suspend fun getMe(): TdlResult<User> = tdlSuccess(meUser)

    override suspend fun getUser(userId: Long): TdlResult<User> =
        usersById[userId]?.let { tdlSuccess(it) } ?: tdlFailure(404, "User not found")

    override suspend fun getContacts(): TdlResult<Users> =
        tdlSuccess(Users(contactsUserIds.size, contactsUserIds))

    override suspend fun searchContacts(query: String, limit: Int): TdlResult<Users> {
        val matched = contactsUserIds.filter { uid ->
            val u = usersById[uid] ?: return@filter false
            u.firstName.contains(query, ignoreCase = true) || u.phoneNumber.contains(query, ignoreCase = true)
        }.toLongArray()
        return tdlSuccess(Users(matched.size, matched))
    }

    override suspend fun createPrivateChat(userId: Long): TdlResult<Chat> {
        val existing = chatsById.values.firstOrNull { (it.type as? ChatTypePrivate)?.userId == userId }
        if (existing != null) return tdlSuccess(existing)
        val created = TdLibTestFactories.makeChat(id = userId + 100_000L, title = usersById[userId]?.firstName ?: "Private Chat", privateUserId = userId)
        chatsById[created.id] = created
        return tdlSuccess(created)
    }

    override suspend fun openChat(chatId: Long): TdlResult<Ok> = tdlSuccess(Ok())

    override suspend fun closeChat(chatId: Long): TdlResult<Ok> = tdlSuccess(Ok())

    override suspend fun viewMessages(chatId: Long, messageIds: LongArray): TdlResult<Ok> = tdlSuccess(Ok())

    private fun InputMessageContent.toFallbackMessageContent(): MessageContent = when (this) {
        is dev.g000sha256.tdl.dto.InputMessageText -> MessageText(text = this.text, linkPreview = null, linkPreviewOptions = null)
        else -> MessageText(text = FormattedText("Media payload", emptyArray()), linkPreview = null, linkPreviewOptions = null)
    }
}

internal object TdLibTestFactories {
    fun makeUser(
        id: Long,
        firstName: String,
        lastName: String = "",
        username: String? = null,
        phone: String = "8801700000000"
    ): User = User(
        id = id,
        firstName = firstName,
        lastName = lastName,
        usernames = username?.let { Usernames(arrayOf(it), emptyArray(), it, emptyArray(), "") },
        phoneNumber = phone,
        status = UserStatusOnline(expires = Int.MAX_VALUE),
        profilePhoto = null,
        accentColorId = 0,
        backgroundCustomEmojiId = 0L,
        upgradedGiftColors = null,
        profileAccentColorId = 0,
        profileBackgroundCustomEmojiId = 0L,
        emojiStatus = null,
        isContact = true,
        isMutualContact = true,
        isCloseFriend = false,
        verificationStatus = null,
        isPremium = false,
        isSupport = false,
        restrictionInfo = null,
        activeStoryState = null,
        restrictsNewChats = false,
        paidMessageStarCount = 0L,
        haveAccess = true,
        type = UserTypeRegular(),
        languageCode = "en",
        addedToAttachmentMenu = false
    )

    fun makeChat(
        id: Long,
        title: String,
        privateUserId: Long = 200L,
        unreadCount: Int = 0,
        lastReadOutboxId: Long = 0L,
        lastMessage: Message? = null
    ): Chat = Chat(
        id = id,
        type = ChatTypePrivate(privateUserId),
        title = title,
        photo = null,
        accentColorId = 0,
        backgroundCustomEmojiId = 0L,
        upgradedGiftColors = null,
        profileAccentColorId = 0,
        profileBackgroundCustomEmojiId = 0L,
        permissions = ChatPermissions(true, true, true, true, true, true, true, true, true, true, true, true, false, false, false, false),
        lastMessage = lastMessage,
        positions = arrayOf(ChatPosition(ChatListMain(), order = id, isPinned = false, source = null)),
        chatLists = arrayOf(ChatListMain()),
        messageSenderId = null,
        blockList = null,
        hasProtectedContent = false,
        isTranslatable = false,
        isMarkedAsUnread = false,
        viewAsTopics = false,
        hasScheduledMessages = false,
        hasWelcomeMessages = false,
        canBeDeletedOnlyForSelf = true,
        canBeDeletedForAllUsers = false,
        canBeReported = false,
        defaultDisableNotification = false,
        unreadCount = unreadCount,
        lastReadInboxMessageId = 0L,
        lastReadOutboxMessageId = lastReadOutboxId,
        unreadMentionCount = 0,
        unreadReactionCount = 0,
        unreadPollVoteCount = 0,
        notificationSettings = ChatNotificationSettings(true, 0, true, 0L, true, true, true, false, true, 0L, true, true, true, false, true, false),
        availableReactions = ChatAvailableReactionsAll(11),
        messageAutoDeleteTime = 0,
        emojiStatus = null,
        background = null,
        theme = null,
        actionBar = null,
        businessBotManageBar = null,
        videoChat = VideoChat(0, false, null),
        pendingJoinRequests = null,
        replyMarkupMessageId = 0L,
        draftMessage = null,
        clientData = ""
    )

    fun makeFile(
        id: Int,
        size: Long,
        localPath: String = "",
        isDownloadingActive: Boolean = false,
        isDownloadingCompleted: Boolean = false,
        downloadedSize: Long = 0L,
        isUploadingActive: Boolean = false,
        isUploadingCompleted: Boolean = false,
        uploadedSize: Long = 0L
    ): File = File(
        id = id,
        size = size,
        expectedSize = size,
        local = LocalFile(
            path = localPath,
            canBeDownloaded = true,
            canBeDeleted = true,
            isDownloadingActive = isDownloadingActive,
            isDownloadingCompleted = isDownloadingCompleted,
            downloadOffset = 0L,
            downloadedPrefixSize = downloadedSize,
            downloadedSize = downloadedSize
        ),
        remote = RemoteFile(
            id = "remote_$id",
            uniqueId = "unique_$id",
            isUploadingActive = isUploadingActive,
            isUploadingCompleted = isUploadingCompleted,
            uploadedSize = uploadedSize
        )
    )

    fun makeMessage(
        id: Long,
        chatId: Long,
        senderUserId: Long,
        isOutgoing: Boolean,
        text: String = "Hello",
        sendingState: MessageSendingState? = null,
        content: MessageContent = MessageText(FormattedText(text, emptyArray()), null, null),
        forwardOriginUserId: Long? = null
    ): Message = Message(
        id = id,
        senderId = MessageSenderUser(senderUserId),
        receiverId = null,
        chatId = chatId,
        sendingState = sendingState,
        schedulingState = null,
        isOutgoing = isOutgoing,
        isPinned = false,
        isFromOffline = false,
        canBeSaved = true,
        hasTimestampedMedia = false,
        isChannelPost = false,
        isPaidStarSuggestedPost = false,
        isPaidGramSuggestedPost = false,
        containsUnreadMention = false,
        containsUnreadPollVotes = false,
        date = 1_735_000_000,
        editDate = 0,
        forwardInfo = forwardOriginUserId?.let {
            MessageForwardInfo(MessageOriginUser(it), 1_735_000_000, null, "")
        },
        importInfo = null,
        interactionInfo = null,
        unreadReactions = emptyArray(),
        factCheck = null,
        suggestedPostInfo = null,
        replyTo = null,
        topicId = null,
        selfDestructType = null,
        selfDestructIn = 0.0,
        autoDeleteIn = 0.0,
        viaBotUserId = 0L,
        guestBotCallerId = null,
        senderBusinessBotUserId = 0L,
        senderBoostCount = 0,
        senderTag = "",
        paidMessageStarCount = 0L,
        authorSignature = "",
        mediaAlbumId = 0L,
        effectId = 0L,
        restrictionInfo = null,
        summaryLanguageCode = "",
        content = content,
        ephemeralContent = null,
        replyMarkup = null,
        ephemeralMessageId = 0,
        chatInstance = 0L
    )

    fun makeDocumentMessage(
        id: Long,
        chatId: Long,
        senderUserId: Long,
        isOutgoing: Boolean,
        file: File,
        fileName: String,
        sendingState: MessageSendingState? = null
    ): Message = makeMessage(
        id = id,
        chatId = chatId,
        senderUserId = senderUserId,
        isOutgoing = isOutgoing,
        sendingState = sendingState,
        content = MessageDocument(
            document = Document(fileName = fileName, mimeType = "application/pdf", minithumbnail = null, thumbnail = null, document = file),
            caption = FormattedText("Spec attached", emptyArray())
        )
    )
}
