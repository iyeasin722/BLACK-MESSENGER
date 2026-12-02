package com.example.tdlib

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.g000sha256.tdl.TdlClient
import dev.g000sha256.tdl.TdlResult
import dev.g000sha256.tdl.dto.Chat
import dev.g000sha256.tdl.dto.ChatListMain
import dev.g000sha256.tdl.dto.Chats
import dev.g000sha256.tdl.dto.File
import dev.g000sha256.tdl.dto.FileType
import dev.g000sha256.tdl.dto.InputFileLocal
import dev.g000sha256.tdl.dto.InputMessageContent
import dev.g000sha256.tdl.dto.InputMessageReplyToMessage
import dev.g000sha256.tdl.dto.Messages
import dev.g000sha256.tdl.dto.Ok
import dev.g000sha256.tdl.dto.PhoneNumberAuthenticationSettings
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
import dev.g000sha256.tdl.dto.Users
import kotlinx.coroutines.flow.Flow
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import java.io.File as JavaFile

/**
 * Isolated environment specification for TDLib so credentials, native binary checks,
 * and filesystem isolation remain deterministic in both production and JVM tests.
 */
interface TdLibEnvironmentProvider {
    val apiId: Int
    val apiHash: String
    val databaseDir: JavaFile
    val filesDir: JavaFile
    val stagingDir: JavaFile
    val deviceModel: String
    val systemVersion: String
    val applicationVersion: String
    val systemLanguageCode: String

    fun ensureNativeLibraryLoaded(): Boolean
}

@Singleton
class AndroidTdLibEnvironmentProvider @Inject constructor(
    @ApplicationContext private val context: Context
) : TdLibEnvironmentProvider {

    private val rootDir = JavaFile(context.filesDir, "tdlib_isolated")

    override val apiId: Int
        get() = BuildConfig.TELEGRAM_API_ID.toIntOrNull() ?: 0

    override val apiHash: String
        get() = BuildConfig.TELEGRAM_API_HASH.trim()

    override val databaseDir: JavaFile = JavaFile(rootDir, "db")
    override val filesDir: JavaFile = JavaFile(rootDir, "files")
    override val stagingDir: JavaFile = JavaFile(rootDir, "staging")

    override val deviceModel: String
        get() = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android"

    override val systemVersion: String
        get() = "Android ${Build.VERSION.RELEASE ?: "14"}"

    override val applicationVersion: String
        get() = BuildConfig.VERSION_NAME

    override val systemLanguageCode: String
        get() = Locale.getDefault().language.takeIf { it.isNotBlank() } ?: "en"

    override fun ensureNativeLibraryLoaded(): Boolean {
        return runCatching {
            System.loadLibrary("tdjsonjava")
            true
        }.getOrDefault(false)
    }
}

/**
 * Thin driver abstraction over dev.g000sha256.tdl.TdlClient for clean lifecycle
 * management and deterministic JVM unit testing without requiring native .so on host JVMs.
 */
interface TdLibSessionDriver {
    val authorizationStateUpdates: Flow<UpdateAuthorizationState>
    val connectionStateUpdates: Flow<UpdateConnectionState>
    val newChatUpdates: Flow<UpdateNewChat>
    val chatLastMessageUpdates: Flow<UpdateChatLastMessage>
    val chatPositionUpdates: Flow<UpdateChatPosition>
    val chatReadInboxUpdates: Flow<UpdateChatReadInbox>
    val chatReadOutboxUpdates: Flow<UpdateChatReadOutbox>
    val newMessageUpdates: Flow<UpdateNewMessage>
    val messageSendSucceededUpdates: Flow<UpdateMessageSendSucceeded>
    val messageSendFailedUpdates: Flow<UpdateMessageSendFailed>
    val messageContentUpdates: Flow<UpdateMessageContent>
    val userUpdates: Flow<UpdateUser>
    val fileUpdates: Flow<UpdateFile>

    suspend fun setLogVerbosityLevel(level: Int): TdlResult<Ok>
    suspend fun setTdlibParameters(
        databaseDirectory: String,
        filesDirectory: String,
        databaseEncryptionKey: ByteArray,
        apiId: Int,
        apiHash: String,
        systemLanguageCode: String,
        deviceModel: String,
        systemVersion: String,
        applicationVersion: String
    ): TdlResult<Ok>

    suspend fun setAuthenticationPhoneNumber(phoneE164: String): TdlResult<Ok>
    suspend fun checkAuthenticationCode(code: String): TdlResult<Ok>
    suspend fun resendAuthenticationCode(): TdlResult<Ok>
    suspend fun checkAuthenticationPassword(password: String): TdlResult<Ok>
    suspend fun registerUser(firstName: String, lastName: String): TdlResult<Ok>
    suspend fun logOut(): TdlResult<Ok>
    suspend fun close(): TdlResult<Ok>

    suspend fun loadChats(limit: Int): TdlResult<Ok>
    suspend fun getChats(limit: Int): TdlResult<Chats>
    suspend fun getChat(chatId: Long): TdlResult<Chat>
    suspend fun getChatHistory(chatId: Long, fromMessageId: Long, offset: Int, limit: Int): TdlResult<Messages>
    suspend fun sendMessage(
        chatId: Long,
        replyToMessageId: Long?,
        content: InputMessageContent
    ): TdlResult<dev.g000sha256.tdl.dto.Message>

    suspend fun forwardMessages(
        targetChatId: Long,
        fromChatId: Long,
        messageIds: LongArray
    ): TdlResult<Messages>

    suspend fun downloadFile(fileId: Int, priority: Int): TdlResult<File>
    suspend fun cancelDownloadFile(fileId: Int): TdlResult<Ok>
    suspend fun preliminaryUploadFile(localPath: String, fileType: FileType, priority: Int): TdlResult<File>
    suspend fun cancelPreliminaryUploadFile(fileId: Int): TdlResult<Ok>

    suspend fun getMe(): TdlResult<User>
    suspend fun getUser(userId: Long): TdlResult<User>
    suspend fun getContacts(): TdlResult<Users>
    suspend fun searchContacts(query: String, limit: Int): TdlResult<Users>
    suspend fun createPrivateChat(userId: Long): TdlResult<Chat>
    suspend fun openChat(chatId: Long): TdlResult<Ok>
    suspend fun closeChat(chatId: Long): TdlResult<Ok>
    suspend fun viewMessages(chatId: Long, messageIds: LongArray): TdlResult<Ok>
}

interface TdLibSessionDriverFactory {
    fun create(): TdLibSessionDriver
}

@Singleton
class TdlCoroutinesDriverFactory @Inject constructor() : TdLibSessionDriverFactory {
    override fun create(): TdLibSessionDriver = TdlCoroutinesSessionDriver(TdlClient.create())
}

class TdlCoroutinesSessionDriver(
    private val client: TdlClient
) : TdLibSessionDriver {

    override val authorizationStateUpdates: Flow<UpdateAuthorizationState>
        get() = client.authorizationStateUpdates

    override val connectionStateUpdates: Flow<UpdateConnectionState>
        get() = client.connectionStateUpdates

    override val newChatUpdates: Flow<UpdateNewChat>
        get() = client.newChatUpdates

    override val chatLastMessageUpdates: Flow<UpdateChatLastMessage>
        get() = client.chatLastMessageUpdates

    override val chatPositionUpdates: Flow<UpdateChatPosition>
        get() = client.chatPositionUpdates

    override val chatReadInboxUpdates: Flow<UpdateChatReadInbox>
        get() = client.chatReadInboxUpdates

    override val chatReadOutboxUpdates: Flow<UpdateChatReadOutbox>
        get() = client.chatReadOutboxUpdates

    override val newMessageUpdates: Flow<UpdateNewMessage>
        get() = client.newMessageUpdates

    override val messageSendSucceededUpdates: Flow<UpdateMessageSendSucceeded>
        get() = client.messageSendSucceededUpdates

    override val messageSendFailedUpdates: Flow<UpdateMessageSendFailed>
        get() = client.messageSendFailedUpdates

    override val messageContentUpdates: Flow<UpdateMessageContent>
        get() = client.messageContentUpdates

    override val userUpdates: Flow<UpdateUser>
        get() = client.userUpdates

    override val fileUpdates: Flow<UpdateFile>
        get() = client.fileUpdates

    override suspend fun setLogVerbosityLevel(level: Int): TdlResult<Ok> =
        client.setLogVerbosityLevel(newVerbosityLevel = level)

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
    ): TdlResult<Ok> = client.setTdlibParameters(
        useTestDc = false,
        databaseDirectory = databaseDirectory,
        filesDirectory = filesDirectory,
        databaseEncryptionKey = databaseEncryptionKey,
        useFileDatabase = true,
        useChatInfoDatabase = true,
        useMessageDatabase = true,
        useSecretChats = false,
        apiId = apiId,
        apiHash = apiHash,
        systemLanguageCode = systemLanguageCode,
        deviceModel = deviceModel,
        systemVersion = systemVersion,
        applicationVersion = applicationVersion
    )

    override suspend fun setAuthenticationPhoneNumber(phoneE164: String): TdlResult<Ok> =
        client.setAuthenticationPhoneNumber(
            phoneNumber = phoneE164,
            settings = PhoneNumberAuthenticationSettings(
                allowFlashCall = false,
                allowMissedCall = false,
                isCurrentPhoneNumber = false,
                hasUnknownPhoneNumber = false,
                allowSmsRetrieverApi = false,
                firebaseAuthenticationSettings = null,
                authenticationTokens = emptyArray()
            )
        )

    override suspend fun checkAuthenticationCode(code: String): TdlResult<Ok> =
        client.checkAuthenticationCode(code = code)

    override suspend fun resendAuthenticationCode(): TdlResult<Ok> =
        client.resendAuthenticationCode(reason = null)

    override suspend fun checkAuthenticationPassword(password: String): TdlResult<Ok> =
        client.checkAuthenticationPassword(password = password)

    override suspend fun registerUser(firstName: String, lastName: String): TdlResult<Ok> =
        client.registerUser(
            firstName = firstName,
            lastName = lastName,
            disableNotification = false
        )

    override suspend fun logOut(): TdlResult<Ok> = client.logOut()

    override suspend fun close(): TdlResult<Ok> = client.close()

    override suspend fun loadChats(limit: Int): TdlResult<Ok> =
        client.loadChats(chatList = ChatListMain(), limit = limit)

    override suspend fun getChats(limit: Int): TdlResult<Chats> =
        client.getChats(chatList = ChatListMain(), limit = limit)

    override suspend fun getChat(chatId: Long): TdlResult<Chat> =
        client.getChat(chatId = chatId)

    override suspend fun getChatHistory(
        chatId: Long,
        fromMessageId: Long,
        offset: Int,
        limit: Int
    ): TdlResult<Messages> = client.getChatHistory(
        chatId = chatId,
        fromMessageId = fromMessageId,
        offset = offset,
        limit = limit,
        onlyLocal = false
    )

    override suspend fun sendMessage(
        chatId: Long,
        replyToMessageId: Long?,
        content: InputMessageContent
    ): TdlResult<dev.g000sha256.tdl.dto.Message> = client.sendMessage(
        chatId = chatId,
        topicId = null,
        replyTo = replyToMessageId?.let {
            InputMessageReplyToMessage(
                messageId = it,
                quote = null,
                checklistTaskId = 0,
                pollOptionId = ""
            )
        },
        options = null,
        replyMarkup = null,
        inputMessageContent = content
    )

    override suspend fun forwardMessages(
        targetChatId: Long,
        fromChatId: Long,
        messageIds: LongArray
    ): TdlResult<Messages> = client.forwardMessages(
        chatId = targetChatId,
        topicId = null,
        fromChatId = fromChatId,
        messageIds = messageIds,
        options = null,
        sendCopy = false,
        removeCaption = false
    )

    override suspend fun downloadFile(fileId: Int, priority: Int): TdlResult<File> =
        client.downloadFile(
            fileId = fileId,
            priority = priority,
            offset = 0L,
            limit = 0L,
            synchronous = false
        )

    override suspend fun cancelDownloadFile(fileId: Int): TdlResult<Ok> =
        client.cancelDownloadFile(fileId = fileId, onlyIfPending = false)

    override suspend fun preliminaryUploadFile(
        localPath: String,
        fileType: FileType,
        priority: Int
    ): TdlResult<File> = client.preliminaryUploadFile(
        file = InputFileLocal(localPath),
        fileType = fileType,
        priority = priority
    )

    override suspend fun cancelPreliminaryUploadFile(fileId: Int): TdlResult<Ok> =
        client.cancelPreliminaryUploadFile(fileId = fileId)

    override suspend fun getMe(): TdlResult<User> = client.getMe()

    override suspend fun getUser(userId: Long): TdlResult<User> = client.getUser(userId = userId)

    override suspend fun getContacts(): TdlResult<Users> = client.getContacts()

    override suspend fun searchContacts(query: String, limit: Int): TdlResult<Users> =
        client.searchContacts(query = query, limit = limit)

    override suspend fun createPrivateChat(userId: Long): TdlResult<Chat> =
        client.createPrivateChat(userId = userId, force = false)

    override suspend fun openChat(chatId: Long): TdlResult<Ok> = client.openChat(chatId = chatId)

    override suspend fun closeChat(chatId: Long): TdlResult<Ok> = client.closeChat(chatId = chatId)

    override suspend fun viewMessages(chatId: Long, messageIds: LongArray): TdlResult<Ok> =
        client.viewMessages(
            chatId = chatId,
            messageIds = messageIds,
            source = null,
            forceRead = true
        )
}
