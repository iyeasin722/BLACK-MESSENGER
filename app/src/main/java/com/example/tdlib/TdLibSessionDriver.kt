package com.example.tdlib

import android.os.Build
import com.example.BuildConfig
import com.example.core.tdlib.config.TdLibStorageLayout
import com.example.core.tdlib.jni.TdLibNativeBridge
import dev.g000sha256.tdl.TdlClient
import dev.g000sha256.tdl.TdlResult
import dev.g000sha256.tdl.dto.Animations
import dev.g000sha256.tdl.dto.AuthorizationState
import dev.g000sha256.tdl.dto.BasicGroup
import dev.g000sha256.tdl.dto.BasicGroupFullInfo
import dev.g000sha256.tdl.dto.Birthdate
import dev.g000sha256.tdl.dto.BlockListMain
import dev.g000sha256.tdl.dto.CallId
import dev.g000sha256.tdl.dto.CallProblem
import dev.g000sha256.tdl.dto.CallProtocol
import dev.g000sha256.tdl.dto.CallbackQueryAnswer
import dev.g000sha256.tdl.dto.CallbackQueryPayload
import dev.g000sha256.tdl.dto.Chat
import dev.g000sha256.tdl.dto.ChatAction
import dev.g000sha256.tdl.dto.ChatActiveStories
import dev.g000sha256.tdl.dto.ChatAdministratorRights
import dev.g000sha256.tdl.dto.ChatInviteLinkInfo
import dev.g000sha256.tdl.dto.ChatJoinResult
import dev.g000sha256.tdl.dto.ChatList
import dev.g000sha256.tdl.dto.ChatListMain
import dev.g000sha256.tdl.dto.DraftMessage
import dev.g000sha256.tdl.dto.ChatMemberStatus
import dev.g000sha256.tdl.dto.ChatMemberStatusAdministrator
import dev.g000sha256.tdl.dto.ChatMemberStatusBanned
import dev.g000sha256.tdl.dto.ChatMemberStatusMember
import dev.g000sha256.tdl.dto.ChatMemberStatusRestricted
import dev.g000sha256.tdl.dto.ChatNotificationSettings
import dev.g000sha256.tdl.dto.ChatPermissions
import dev.g000sha256.tdl.dto.Chats
import dev.g000sha256.tdl.dto.EmailAddressAuthenticationCode
import dev.g000sha256.tdl.dto.File
import dev.g000sha256.tdl.dto.FileType
import dev.g000sha256.tdl.dto.FormattedText
import dev.g000sha256.tdl.dto.FoundChatMessages
import dev.g000sha256.tdl.dto.FoundMessages
import dev.g000sha256.tdl.dto.ImportedContact
import dev.g000sha256.tdl.dto.ImportedContacts
import dev.g000sha256.tdl.dto.InputCall
import dev.g000sha256.tdl.dto.InputChatPhotoStatic
import dev.g000sha256.tdl.dto.InputFileLocal
import dev.g000sha256.tdl.dto.InputMessageContent
import dev.g000sha256.tdl.dto.InputMessageReplyToMessage
import dev.g000sha256.tdl.dto.InputMessageText
import dev.g000sha256.tdl.dto.InternalLinkType
import dev.g000sha256.tdl.dto.MainWebApp
import dev.g000sha256.tdl.dto.Message
import dev.g000sha256.tdl.dto.MessageSendOptions
import dev.g000sha256.tdl.dto.MessageSender
import dev.g000sha256.tdl.dto.MessageSenders
import dev.g000sha256.tdl.dto.MessageSenderUser
import dev.g000sha256.tdl.dto.Messages
import dev.g000sha256.tdl.dto.NotificationSettingsScope
import dev.g000sha256.tdl.dto.Ok
import dev.g000sha256.tdl.dto.PhoneNumberAuthenticationSettings
import dev.g000sha256.tdl.dto.ReactionTypeEmoji
import dev.g000sha256.tdl.dto.ResendCodeReasonUserRequest
import dev.g000sha256.tdl.dto.ScopeNotificationSettings
import dev.g000sha256.tdl.dto.SearchMessagesChatTypeFilter
import dev.g000sha256.tdl.dto.SearchMessagesFilter
import dev.g000sha256.tdl.dto.SearchMessagesFilterVideo
import dev.g000sha256.tdl.dto.Sessions
import dev.g000sha256.tdl.dto.StickerSet
import dev.g000sha256.tdl.dto.StickerSets
import dev.g000sha256.tdl.dto.StickerTypeRegular
import dev.g000sha256.tdl.dto.StorageStatisticsFast
import dev.g000sha256.tdl.dto.Stories
import dev.g000sha256.tdl.dto.Story
import dev.g000sha256.tdl.dto.StoryList
import dev.g000sha256.tdl.dto.StoryListMain
import dev.g000sha256.tdl.dto.Supergroup
import dev.g000sha256.tdl.dto.SupergroupFullInfo
import dev.g000sha256.tdl.dto.SupergroupMembersFilterRecent
import dev.g000sha256.tdl.dto.ThemeParameters
import dev.g000sha256.tdl.dto.UpdateAuthorizationState
import dev.g000sha256.tdl.dto.UpdateCall
import dev.g000sha256.tdl.dto.UpdateChatAction
import dev.g000sha256.tdl.dto.UpdateChatActiveStories
import dev.g000sha256.tdl.dto.UpdateChatDraftMessage
import dev.g000sha256.tdl.dto.UpdateChatFolders
import dev.g000sha256.tdl.dto.UpdateChatLastMessage
import dev.g000sha256.tdl.dto.UpdateChatMessageAutoDeleteTime
import dev.g000sha256.tdl.dto.UpdateChatNotificationSettings
import dev.g000sha256.tdl.dto.UpdateChatPhoto
import dev.g000sha256.tdl.dto.UpdateChatPosition
import dev.g000sha256.tdl.dto.UpdateChatReadInbox
import dev.g000sha256.tdl.dto.UpdateChatReadOutbox
import dev.g000sha256.tdl.dto.UpdateChatReplyMarkup
import dev.g000sha256.tdl.dto.UpdateChatTitle
import dev.g000sha256.tdl.dto.UpdateConnectionState
import dev.g000sha256.tdl.dto.UpdateDeleteMessages
import dev.g000sha256.tdl.dto.UpdateFile
import dev.g000sha256.tdl.dto.UpdateMessageContent
import dev.g000sha256.tdl.dto.UpdateMessageEdited
import dev.g000sha256.tdl.dto.UpdateMessageInteractionInfo
import dev.g000sha256.tdl.dto.UpdateMessageIsPinned
import dev.g000sha256.tdl.dto.UpdateMessageSendFailed
import dev.g000sha256.tdl.dto.UpdateMessageSendSucceeded
import dev.g000sha256.tdl.dto.UpdateNewCallSignalingData
import dev.g000sha256.tdl.dto.UpdateNewChat
import dev.g000sha256.tdl.dto.UpdateNewMessage
import dev.g000sha256.tdl.dto.UpdatePoll
import dev.g000sha256.tdl.dto.UpdateStory
import dev.g000sha256.tdl.dto.UpdateStoryDeleted
import dev.g000sha256.tdl.dto.UpdateUser
import dev.g000sha256.tdl.dto.User
import dev.g000sha256.tdl.dto.UserFullInfo
import dev.g000sha256.tdl.dto.UserPrivacySetting
import dev.g000sha256.tdl.dto.UserPrivacySettingRules
import dev.g000sha256.tdl.dto.Users
import dev.g000sha256.tdl.dto.WebAppInfo
import dev.g000sha256.tdl.dto.WebAppOpenModeFullSize
import dev.g000sha256.tdl.dto.WebAppOpenParameters
import dev.g000sha256.tdl.dto.WebAppUrl
import kotlinx.coroutines.flow.Flow
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import java.io.File as JavaFile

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

    fun databaseDirFor(accountId: String): JavaFile = databaseDir
    fun filesDirFor(accountId: String): JavaFile = filesDir
    fun deleteAccountDirectories(accountId: String) {}
    fun ensureNativeLibraryLoaded(): Boolean

    companion object {
        const val DEFAULT_ACCOUNT_ID = "default"
    }
}

@Singleton
class AndroidTdLibEnvironmentProvider @Inject constructor(
    private val storageLayout: TdLibStorageLayout,
    private val nativeBridge: TdLibNativeBridge
) : TdLibEnvironmentProvider {

    override val apiId: Int
        get() = BuildConfig.TELEGRAM_API_ID.toIntOrNull() ?: 0

    override val apiHash: String
        get() = BuildConfig.TELEGRAM_API_HASH.trim()

    override val databaseDir: JavaFile
        get() = storageLayout.defaultDatabaseDir

    override val filesDir: JavaFile
        get() = storageLayout.defaultFilesDir

    override val stagingDir: JavaFile
        get() = storageLayout.stagingDir

    override fun databaseDirFor(accountId: String): JavaFile =
        storageLayout.databaseDirFor(accountId)

    override fun filesDirFor(accountId: String): JavaFile =
        storageLayout.filesDirFor(accountId)

    override fun deleteAccountDirectories(accountId: String) {
        storageLayout.deleteAccountDirectories(accountId)
    }

    override val deviceModel: String
        get() = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android"

    override val systemVersion: String
        get() = "Android ${Build.VERSION.RELEASE ?: "14"}"

    override val applicationVersion: String
        get() = BuildConfig.VERSION_NAME

    override val systemLanguageCode: String
        get() = Locale.getDefault().language.takeIf { it.isNotBlank() } ?: "en"

    override fun ensureNativeLibraryLoaded(): Boolean = nativeBridge.ensureLoaded()
}

interface TdLibSessionDriver {
    val authorizationStateUpdates: Flow<UpdateAuthorizationState>
    val connectionStateUpdates: Flow<UpdateConnectionState>
    val newChatUpdates: Flow<UpdateNewChat>
    val chatTitleUpdates: Flow<UpdateChatTitle>
    val chatPhotoUpdates: Flow<UpdateChatPhoto>
    val chatLastMessageUpdates: Flow<UpdateChatLastMessage>
    val chatPositionUpdates: Flow<UpdateChatPosition>
    val chatReadInboxUpdates: Flow<UpdateChatReadInbox>
    val chatReadOutboxUpdates: Flow<UpdateChatReadOutbox>
    val chatNotificationSettingsUpdates: Flow<UpdateChatNotificationSettings>
    val newMessageUpdates: Flow<UpdateNewMessage>
    val messageSendSucceededUpdates: Flow<UpdateMessageSendSucceeded>
    val messageSendFailedUpdates: Flow<UpdateMessageSendFailed>
    val messageContentUpdates: Flow<UpdateMessageContent>
    val messageEditedUpdates: Flow<UpdateMessageEdited>
    val messageIsPinnedUpdates: Flow<UpdateMessageIsPinned>
    val messageInteractionInfoUpdates: Flow<UpdateMessageInteractionInfo>
    val deleteMessagesUpdates: Flow<UpdateDeleteMessages>
    val userUpdates: Flow<UpdateUser>
    val fileUpdates: Flow<UpdateFile>
    val chatReplyMarkupUpdates: Flow<UpdateChatReplyMarkup>
    val pollUpdates: Flow<UpdatePoll>
    val chatActionUpdates: Flow<UpdateChatAction>
    val chatDraftMessageUpdates: Flow<UpdateChatDraftMessage>
    val chatMessageAutoDeleteTimeUpdates: Flow<UpdateChatMessageAutoDeleteTime>
    val chatFoldersUpdates: Flow<UpdateChatFolders>
    val callUpdates: Flow<UpdateCall>
    val newCallSignalingDataUpdates: Flow<UpdateNewCallSignalingData>
    val chatActiveStoriesUpdates: Flow<UpdateChatActiveStories>
        get() = kotlinx.coroutines.flow.emptyFlow()
    val storyUpdates: Flow<UpdateStory>
        get() = kotlinx.coroutines.flow.emptyFlow()
    val storyDeletedUpdates: Flow<UpdateStoryDeleted>
        get() = kotlinx.coroutines.flow.emptyFlow()

    suspend fun getAuthorizationState(): TdlResult<AuthorizationState>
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
    suspend fun setAuthenticationEmailAddress(emailAddress: String): TdlResult<Ok>
    suspend fun checkAuthenticationEmailCode(code: String): TdlResult<Ok>
    suspend fun checkAuthenticationPassword(password: String): TdlResult<Ok>
    suspend fun requestAuthenticationPasswordRecovery(): TdlResult<Ok>
    suspend fun checkAuthenticationPasswordRecoveryCode(recoveryCode: String): TdlResult<Ok>
    suspend fun recoverAuthenticationPassword(
        recoveryCode: String,
        newPassword: String,
        newHint: String
    ): TdlResult<Ok>
    suspend fun registerUser(firstName: String, lastName: String): TdlResult<Ok>
    suspend fun setProfilePhoto(localPath: String, isPublic: Boolean = true): TdlResult<Ok>
    suspend fun setName(firstName: String, lastName: String): TdlResult<Ok>
    suspend fun setBio(bio: String): TdlResult<Ok>
    suspend fun setBirthdate(day: Int, month: Int, year: Int): TdlResult<Ok>
    suspend fun logOut(): TdlResult<Ok>
    suspend fun close(): TdlResult<Ok>

    suspend fun loadChats(chatList: ChatList = ChatListMain(), limit: Int): TdlResult<Ok>
    suspend fun getChats(chatList: ChatList = ChatListMain(), limit: Int): TdlResult<Chats>
    suspend fun getChat(chatId: Long): TdlResult<Chat>
    suspend fun getChatHistory(chatId: Long, fromMessageId: Long, offset: Int, limit: Int): TdlResult<Messages>
    suspend fun searchChatMessages(
        chatId: Long,
        query: String,
        limit: Int = 30,
        fromMessageId: Long = 0L,
        filter: SearchMessagesFilter? = null,
        senderId: MessageSender? = null
    ): TdlResult<FoundChatMessages>
    suspend fun searchMessages(
        query: String,
        limit: Int = 25,
        chatList: ChatList? = null,
        offset: String = "",
        filter: SearchMessagesFilter? = null,
        chatTypeFilter: SearchMessagesChatTypeFilter? = null,
        minDate: Int = 0,
        maxDate: Int = 0
    ): TdlResult<FoundMessages>
    suspend fun searchChatVideos(
        chatId: Long,
        query: String = "",
        fromMessageId: Long = 0L,
        limit: Int = 40
    ): TdlResult<FoundChatMessages> = searchChatMessages(chatId, query, limit)
    suspend fun searchPublicChats(query: String): TdlResult<Chats>
    suspend fun searchPublicChat(username: String): TdlResult<Chat>
    suspend fun checkChatInviteLink(inviteLink: String): TdlResult<ChatInviteLinkInfo>
    suspend fun joinChatByInviteLink(inviteLink: String): TdlResult<ChatJoinResult>
    suspend fun getInternalLinkType(link: String): TdlResult<InternalLinkType>
    suspend fun getChatPostedToChatPageStories(chatId: Long, fromStoryId: Int = 0, limit: Int = 50): TdlResult<Stories>
    suspend fun getChatArchivedStories(chatId: Long, fromStoryId: Int = 0, limit: Int = 50): TdlResult<Stories>
    suspend fun toggleStoryIsPostedToChatPage(storyPosterChatId: Long, storyId: Int, isPostedToChatPage: Boolean): TdlResult<Ok>
    suspend fun loadActiveStories(list: StoryList = StoryListMain()): TdlResult<Ok>
    suspend fun getChatActiveStories(chatId: Long): TdlResult<ChatActiveStories>
    suspend fun getStory(storyPosterChatId: Long, storyId: Int, onlyLocal: Boolean = false): TdlResult<Story>
    suspend fun openStory(storyPosterChatId: Long, storyId: Int): TdlResult<Ok>
    suspend fun closeStory(storyPosterChatId: Long, storyId: Int): TdlResult<Ok>
    suspend fun sendMessage(
        chatId: Long,
        replyToMessageId: Long?,
        content: InputMessageContent
    ): TdlResult<Message>
    suspend fun sendMessageWithOptions(
        chatId: Long,
        replyToMessageId: Long?,
        options: MessageSendOptions?,
        content: InputMessageContent
    ): TdlResult<Message> = sendMessage(chatId, replyToMessageId, content)

    suspend fun sendBotStartMessage(botUserId: Long, chatId: Long, parameter: String): TdlResult<Message>
    suspend fun getCallbackQueryAnswer(
        chatId: Long,
        messageId: Long,
        payload: CallbackQueryPayload
    ): TdlResult<CallbackQueryAnswer>
    suspend fun openWebApp(chatId: Long, botUserId: Long, url: String): TdlResult<WebAppInfo>
    suspend fun getMainWebApp(chatId: Long, botUserId: Long, startParameter: String): TdlResult<MainWebApp>
    suspend fun getWebAppLinkUrl(
        chatId: Long,
        botUserId: Long,
        webAppShortName: String,
        startParameter: String
    ): TdlResult<WebAppUrl>
    suspend fun getWebAppUrl(botUserId: Long, url: String): TdlResult<WebAppUrl>
    suspend fun closeWebApp(webAppLaunchId: Long): TdlResult<Ok>
    suspend fun setPollAnswer(chatId: Long, messageId: Long, optionIds: IntArray): TdlResult<Ok>
    suspend fun translateText(text: FormattedText, toLanguageCode: String): TdlResult<FormattedText>

    suspend fun editMessageText(chatId: Long, messageId: Long, text: String): TdlResult<Message>
    suspend fun deleteMessages(chatId: Long, messageIds: LongArray, revoke: Boolean): TdlResult<Ok>
    suspend fun addMessageReaction(chatId: Long, messageId: Long, emoji: String): TdlResult<Ok>
    suspend fun removeMessageReaction(chatId: Long, messageId: Long, emoji: String): TdlResult<Ok>
    suspend fun pinChatMessage(chatId: Long, messageId: Long): TdlResult<Ok>
    suspend fun unpinChatMessage(chatId: Long, messageId: Long): TdlResult<Ok>
    suspend fun toggleChatIsPinned(chatList: ChatList, chatId: Long, isPinned: Boolean): TdlResult<Ok>
    suspend fun addChatToList(chatId: Long, chatList: ChatList): TdlResult<Ok>
    suspend fun setChatNotificationSettings(chatId: Long, settings: ChatNotificationSettings): TdlResult<Ok>

    suspend fun forwardMessages(
        targetChatId: Long,
        fromChatId: Long,
        messageIds: LongArray
    ): TdlResult<Messages>

    suspend fun downloadFile(fileId: Int, priority: Int): TdlResult<File>
    suspend fun downloadFileWithOffset(
        fileId: Int,
        priority: Int,
        offset: Long,
        limit: Long = 0L,
        synchronous: Boolean = false
    ): TdlResult<File> = downloadFile(fileId, priority)
    suspend fun cancelDownloadFile(fileId: Int): TdlResult<Ok>
    suspend fun preliminaryUploadFile(localPath: String, fileType: FileType, priority: Int): TdlResult<File>
    suspend fun cancelPreliminaryUploadFile(fileId: Int): TdlResult<Ok>

    suspend fun getMe(): TdlResult<User>
    suspend fun getUser(userId: Long): TdlResult<User>
    suspend fun getUserFullInfo(userId: Long): TdlResult<UserFullInfo>
    suspend fun getContacts(): TdlResult<Users>
    suspend fun searchContacts(query: String, limit: Int): TdlResult<Users>
    suspend fun searchUserByPhoneNumber(phoneNumber: String): TdlResult<User>
    suspend fun addContact(
        userId: Long,
        firstName: String,
        lastName: String,
        phoneNumber: String = "",
        sharePhoneNumber: Boolean = false
    ): TdlResult<Ok>
    suspend fun importContact(phoneNumber: String, firstName: String, lastName: String = ""): TdlResult<ImportedContacts>
    suspend fun removeContacts(userIds: LongArray): TdlResult<Ok>
    suspend fun createPrivateChat(userId: Long): TdlResult<Chat>
    suspend fun createNewSecretChat(userId: Long): TdlResult<Chat>
    suspend fun createNewBasicGroupChat(userIds: LongArray, title: String): TdlResult<Chat>
    suspend fun createNewSupergroupChat(title: String, isChannel: Boolean, description: String): TdlResult<Chat>
    suspend fun toggleChatIsMarkedAsUnread(chatId: Long, isMarkedAsUnread: Boolean): TdlResult<Ok>
    suspend fun leaveChat(chatId: Long): TdlResult<Ok>
    suspend fun closeSecretChat(secretChatId: Int): TdlResult<Ok>
    suspend fun openChat(chatId: Long): TdlResult<Ok>
    suspend fun closeChat(chatId: Long): TdlResult<Ok>
    suspend fun viewMessages(chatId: Long, messageIds: LongArray): TdlResult<Ok>

    suspend fun getBasicGroup(basicGroupId: Long): TdlResult<BasicGroup>
    suspend fun getBasicGroupFullInfo(basicGroupId: Long): TdlResult<BasicGroupFullInfo>
    suspend fun getSupergroup(supergroupId: Long): TdlResult<Supergroup>
    suspend fun getSupergroupFullInfo(supergroupId: Long): TdlResult<SupergroupFullInfo>
    suspend fun getSupergroupMembers(supergroupId: Long, offset: Int = 0, limit: Int = 50): TdlResult<dev.g000sha256.tdl.dto.ChatMembers>
    suspend fun setChatTitle(chatId: Long, title: String): TdlResult<Ok>
    suspend fun setChatDescription(chatId: Long, description: String): TdlResult<Ok>
    suspend fun setChatMemberStatus(chatId: Long, userId: Long, status: ChatMemberStatus): TdlResult<Ok>

    suspend fun getBlockedMessageSenders(offset: Int = 0, limit: Int = 50): TdlResult<MessageSenders>
    suspend fun setUserBlocked(userId: Long, blocked: Boolean): TdlResult<Ok>

    suspend fun getActiveSessions(): TdlResult<Sessions>
    suspend fun terminateSession(sessionId: Long): TdlResult<Ok>

    suspend fun getUserPrivacySettingRules(setting: UserPrivacySetting): TdlResult<UserPrivacySettingRules>
    suspend fun setUserPrivacySettingRules(setting: UserPrivacySetting, rules: UserPrivacySettingRules): TdlResult<Ok>

    suspend fun getStorageStatisticsFast(): TdlResult<StorageStatisticsFast>
    suspend fun optimizeStorage(): TdlResult<dev.g000sha256.tdl.dto.StorageStatistics>

    suspend fun getScopeNotificationSettings(scope: NotificationSettingsScope): TdlResult<ScopeNotificationSettings>
    suspend fun setScopeNotificationSettings(scope: NotificationSettingsScope, settings: ScopeNotificationSettings): TdlResult<Ok>

    suspend fun sendChatAction(chatId: Long, action: ChatAction): TdlResult<Ok>
    suspend fun setChatDraftMessage(chatId: Long, draftMessage: DraftMessage?): TdlResult<Ok>
    suspend fun setChatMessageAutoDeleteTime(chatId: Long, messageAutoDeleteTime: Int): TdlResult<Ok>
    suspend fun getInstalledStickerSets(): TdlResult<StickerSets>
    suspend fun getStickerSet(setId: Long): TdlResult<StickerSet>
    suspend fun getSavedAnimations(): TdlResult<Animations>

    suspend fun createCall(userId: Long, protocol: CallProtocol, isVideo: Boolean): TdlResult<CallId>
    suspend fun acceptCall(callId: Int, protocol: CallProtocol): TdlResult<Ok>
    suspend fun discardCall(
        callId: Int,
        isDisconnected: Boolean,
        inviteLink: String = "",
        duration: Int = 0,
        isVideo: Boolean = false,
        connectionId: Long = 0L
    ): TdlResult<Ok>
    suspend fun sendCallSignalingData(callId: Int, data: ByteArray): TdlResult<Ok>
    suspend fun sendCallRating(
        call: InputCall,
        rating: Int,
        comment: String = "",
        problems: Array<CallProblem> = emptyArray()
    ): TdlResult<Ok>
}

interface TdLibSessionDriverFactory {
    fun create(): TdLibSessionDriver
}

@Singleton
class TdlCoroutinesDriverFactory @Inject constructor(
    private val nativeBridge: TdLibNativeBridge
) : TdLibSessionDriverFactory {
    override fun create(): TdLibSessionDriver =
        TdlCoroutinesSessionDriver(nativeBridge.createClient())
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

    override val chatTitleUpdates: Flow<UpdateChatTitle>
        get() = client.chatTitleUpdates

    override val chatPhotoUpdates: Flow<UpdateChatPhoto>
        get() = client.chatPhotoUpdates

    override val chatLastMessageUpdates: Flow<UpdateChatLastMessage>
        get() = client.chatLastMessageUpdates

    override val chatPositionUpdates: Flow<UpdateChatPosition>
        get() = client.chatPositionUpdates

    override val chatReadInboxUpdates: Flow<UpdateChatReadInbox>
        get() = client.chatReadInboxUpdates

    override val chatReadOutboxUpdates: Flow<UpdateChatReadOutbox>
        get() = client.chatReadOutboxUpdates

    override val chatNotificationSettingsUpdates: Flow<UpdateChatNotificationSettings>
        get() = client.chatNotificationSettingsUpdates

    override val newMessageUpdates: Flow<UpdateNewMessage>
        get() = client.newMessageUpdates

    override val messageSendSucceededUpdates: Flow<UpdateMessageSendSucceeded>
        get() = client.messageSendSucceededUpdates

    override val messageSendFailedUpdates: Flow<UpdateMessageSendFailed>
        get() = client.messageSendFailedUpdates

    override val messageContentUpdates: Flow<UpdateMessageContent>
        get() = client.messageContentUpdates

    override val messageEditedUpdates: Flow<UpdateMessageEdited>
        get() = client.messageEditedUpdates

    override val messageIsPinnedUpdates: Flow<UpdateMessageIsPinned>
        get() = client.messageIsPinnedUpdates

    override val messageInteractionInfoUpdates: Flow<UpdateMessageInteractionInfo>
        get() = client.messageInteractionInfoUpdates

    override val deleteMessagesUpdates: Flow<UpdateDeleteMessages>
        get() = client.deleteMessagesUpdates

    override val userUpdates: Flow<UpdateUser>
        get() = client.userUpdates

    override val fileUpdates: Flow<UpdateFile>
        get() = client.fileUpdates

    override val chatReplyMarkupUpdates: Flow<UpdateChatReplyMarkup>
        get() = client.chatReplyMarkupUpdates

    override val pollUpdates: Flow<UpdatePoll>
        get() = client.pollUpdates

    override val chatActionUpdates: Flow<UpdateChatAction>
        get() = client.chatActionUpdates

    override val chatDraftMessageUpdates: Flow<UpdateChatDraftMessage>
        get() = client.chatDraftMessageUpdates

    override val chatMessageAutoDeleteTimeUpdates: Flow<UpdateChatMessageAutoDeleteTime>
        get() = client.chatMessageAutoDeleteTimeUpdates

    override val chatFoldersUpdates: Flow<UpdateChatFolders>
        get() = client.chatFoldersUpdates

    override val callUpdates: Flow<UpdateCall>
        get() = client.callUpdates

    override val newCallSignalingDataUpdates: Flow<UpdateNewCallSignalingData>
        get() = client.newCallSignalingDataUpdates

    override val chatActiveStoriesUpdates: Flow<UpdateChatActiveStories>
        get() = client.chatActiveStoriesUpdates

    override val storyUpdates: Flow<UpdateStory>
        get() = client.storyUpdates

    override val storyDeletedUpdates: Flow<UpdateStoryDeleted>
        get() = client.storyDeletedUpdates

    override suspend fun getAuthorizationState(): TdlResult<AuthorizationState> =
        client.getAuthorizationState()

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
        useSecretChats = true,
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
        client.resendAuthenticationCode(reason = ResendCodeReasonUserRequest())

    override suspend fun setAuthenticationEmailAddress(emailAddress: String): TdlResult<Ok> =
        client.setAuthenticationEmailAddress(emailAddress = emailAddress)

    override suspend fun checkAuthenticationEmailCode(code: String): TdlResult<Ok> =
        client.checkAuthenticationEmailCode(code = EmailAddressAuthenticationCode(code))

    override suspend fun checkAuthenticationPassword(password: String): TdlResult<Ok> =
        client.checkAuthenticationPassword(password = password)

    override suspend fun requestAuthenticationPasswordRecovery(): TdlResult<Ok> =
        client.requestAuthenticationPasswordRecovery()

    override suspend fun checkAuthenticationPasswordRecoveryCode(recoveryCode: String): TdlResult<Ok> =
        client.checkAuthenticationPasswordRecoveryCode(recoveryCode = recoveryCode)

    override suspend fun recoverAuthenticationPassword(
        recoveryCode: String,
        newPassword: String,
        newHint: String
    ): TdlResult<Ok> = client.recoverAuthenticationPassword(
        recoveryCode = recoveryCode,
        newPassword = newPassword,
        newHint = newHint
    )

    override suspend fun registerUser(firstName: String, lastName: String): TdlResult<Ok> =
        client.registerUser(
            firstName = firstName,
            lastName = lastName,
            disableNotification = false
        )

    override suspend fun setProfilePhoto(localPath: String, isPublic: Boolean): TdlResult<Ok> =
        client.setProfilePhoto(
            photo = InputChatPhotoStatic(InputFileLocal(localPath)),
            isPublic = isPublic
        )

    override suspend fun setName(firstName: String, lastName: String): TdlResult<Ok> =
        client.setName(firstName = firstName, lastName = lastName)

    override suspend fun setBio(bio: String): TdlResult<Ok> =
        client.setBio(bio = bio)

    override suspend fun setBirthdate(day: Int, month: Int, year: Int): TdlResult<Ok> {
        val bd = if (day in 1..31 && month in 1..12) {
            Birthdate(day = day, month = month, year = year.coerceAtLeast(0))
        } else {
            null
        }
        return client.setBirthdate(birthdate = bd)
    }

    override suspend fun logOut(): TdlResult<Ok> = client.logOut()

    override suspend fun close(): TdlResult<Ok> = client.close()

    override suspend fun loadChats(chatList: ChatList, limit: Int): TdlResult<Ok> =
        client.loadChats(chatList = chatList, limit = limit)

    override suspend fun getChats(chatList: ChatList, limit: Int): TdlResult<Chats> =
        client.getChats(chatList = chatList, limit = limit)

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

    override suspend fun searchChatMessages(
        chatId: Long,
        query: String,
        limit: Int,
        fromMessageId: Long,
        filter: SearchMessagesFilter?,
        senderId: MessageSender?
    ): TdlResult<FoundChatMessages> =
        client.searchChatMessages(
            chatId = chatId,
            topicId = null,
            query = query,
            senderId = senderId,
            fromMessageId = fromMessageId,
            offset = 0,
            limit = limit,
            filter = filter
        )

    override suspend fun searchMessages(
        query: String,
        limit: Int,
        chatList: ChatList?,
        offset: String,
        filter: SearchMessagesFilter?,
        chatTypeFilter: SearchMessagesChatTypeFilter?,
        minDate: Int,
        maxDate: Int
    ): TdlResult<FoundMessages> = client.searchMessages(
        chatList,
        query,
        offset,
        limit,
        filter,
        chatTypeFilter,
        minDate,
        maxDate
    )

    override suspend fun searchChatVideos(
        chatId: Long,
        query: String,
        fromMessageId: Long,
        limit: Int
    ): TdlResult<FoundChatMessages> = client.searchChatMessages(
        chatId = chatId,
        topicId = null,
        query = query,
        senderId = null,
        fromMessageId = fromMessageId,
        offset = 0,
        limit = limit,
        filter = SearchMessagesFilterVideo()
    )

    override suspend fun searchPublicChats(query: String): TdlResult<Chats> =
        client.searchPublicChats(query = query)

    override suspend fun searchPublicChat(username: String): TdlResult<Chat> =
        client.searchPublicChat(username = username)

    override suspend fun checkChatInviteLink(inviteLink: String): TdlResult<ChatInviteLinkInfo> =
        client.checkChatInviteLink(inviteLink = inviteLink)

    override suspend fun joinChatByInviteLink(inviteLink: String): TdlResult<ChatJoinResult> =
        client.joinChatByInviteLink(inviteLink = inviteLink)

    override suspend fun getInternalLinkType(link: String): TdlResult<InternalLinkType> =
        client.getInternalLinkType(link = link)

    override suspend fun getChatPostedToChatPageStories(chatId: Long, fromStoryId: Int, limit: Int): TdlResult<Stories> =
        client.getChatPostedToChatPageStories(chatId = chatId, fromStoryId = fromStoryId, limit = limit)

    override suspend fun getChatArchivedStories(chatId: Long, fromStoryId: Int, limit: Int): TdlResult<Stories> =
        client.getChatArchivedStories(chatId = chatId, fromStoryId = fromStoryId, limit = limit)

    override suspend fun toggleStoryIsPostedToChatPage(
        storyPosterChatId: Long,
        storyId: Int,
        isPostedToChatPage: Boolean
    ): TdlResult<Ok> = client.toggleStoryIsPostedToChatPage(
        storyPosterChatId = storyPosterChatId,
        storyId = storyId,
        isPostedToChatPage = isPostedToChatPage
    )

    override suspend fun loadActiveStories(list: StoryList): TdlResult<Ok> =
        client.loadActiveStories(storyList = list)

    override suspend fun getChatActiveStories(chatId: Long): TdlResult<ChatActiveStories> =
        client.getChatActiveStories(chatId = chatId)

    override suspend fun getStory(storyPosterChatId: Long, storyId: Int, onlyLocal: Boolean): TdlResult<Story> =
        client.getStory(storyPosterChatId = storyPosterChatId, storyId = storyId, onlyLocal = onlyLocal)

    override suspend fun openStory(storyPosterChatId: Long, storyId: Int): TdlResult<Ok> =
        client.openStory(storyPosterChatId = storyPosterChatId, storyId = storyId)

    override suspend fun closeStory(storyPosterChatId: Long, storyId: Int): TdlResult<Ok> =
        client.closeStory(storyPosterChatId = storyPosterChatId, storyId = storyId)

    override suspend fun sendMessage(
        chatId: Long,
        replyToMessageId: Long?,
        content: InputMessageContent
    ): TdlResult<Message> = sendMessageWithOptions(chatId, replyToMessageId, null, content)

    override suspend fun sendMessageWithOptions(
        chatId: Long,
        replyToMessageId: Long?,
        options: MessageSendOptions?,
        content: InputMessageContent
    ): TdlResult<Message> = client.sendMessage(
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
        options = options,
        replyMarkup = null,
        inputMessageContent = content
    )

    override suspend fun sendBotStartMessage(botUserId: Long, chatId: Long, parameter: String): TdlResult<Message> =
        client.sendBotStartMessage(
            botUserId = botUserId,
            chatId = chatId,
            parameter = parameter
        )

    override suspend fun getCallbackQueryAnswer(
        chatId: Long,
        messageId: Long,
        payload: CallbackQueryPayload
    ): TdlResult<CallbackQueryAnswer> = client.getCallbackQueryAnswer(
        chatId = chatId,
        messageId = messageId,
        payload = payload
    )

    internal fun buildWebAppOpenParameters(): WebAppOpenParameters = WebAppOpenParameters(
        theme = ThemeParameters(
            backgroundColor = 0x0B0F14,
            secondaryBackgroundColor = 0x111722,
            headerBackgroundColor = 0x111722,
            bottomBarBackgroundColor = 0x111722,
            sectionBackgroundColor = 0x141C28,
            sectionSeparatorColor = 0x222D3D,
            textColor = 0xFFFFFF,
            accentTextColor = 0x33D6FF,
            sectionHeaderTextColor = 0x33D6FF,
            subtitleTextColor = 0x8B9BB4,
            destructiveTextColor = 0xFF5252,
            hintColor = 0x6F7F96,
            linkColor = 0x33D6FF,
            buttonColor = 0x33D6FF,
            buttonTextColor = 0x05080D
        ),
        applicationName = TELEGRAM_WEB_APP_PLATFORM,
        mode = WebAppOpenModeFullSize()
    )

    internal companion object {
        const val TELEGRAM_WEB_APP_PLATFORM = "android"
    }

    override suspend fun openWebApp(chatId: Long, botUserId: Long, url: String): TdlResult<WebAppInfo> =
        client.openWebApp(
            chatId = chatId,
            botUserId = botUserId,
            url = url,
            topicId = null,
            replyTo = null,
            parameters = buildWebAppOpenParameters()
        )

    override suspend fun getMainWebApp(chatId: Long, botUserId: Long, startParameter: String): TdlResult<MainWebApp> =
        client.getMainWebApp(
            chatId = chatId,
            botUserId = botUserId,
            startParameter = startParameter,
            parameters = buildWebAppOpenParameters()
        )

    override suspend fun getWebAppLinkUrl(
        chatId: Long,
        botUserId: Long,
        webAppShortName: String,
        startParameter: String
    ): TdlResult<WebAppUrl> = client.getWebAppLinkUrl(
        chatId = chatId,
        botUserId = botUserId,
        webAppShortName = webAppShortName,
        startParameter = startParameter,
        allowWriteAccess = false,
        parameters = buildWebAppOpenParameters()
    )

    override suspend fun getWebAppUrl(botUserId: Long, url: String): TdlResult<WebAppUrl> =
        client.getWebAppUrl(
            botUserId = botUserId,
            url = url,
            parameters = buildWebAppOpenParameters()
        )

    override suspend fun closeWebApp(webAppLaunchId: Long): TdlResult<Ok> =
        client.closeWebApp(webAppLaunchId = webAppLaunchId)

    override suspend fun setPollAnswer(chatId: Long, messageId: Long, optionIds: IntArray): TdlResult<Ok> =
        client.setPollAnswer(
            chatId = chatId,
            messageId = messageId,
            optionIds = optionIds
        )

    override suspend fun translateText(text: FormattedText, toLanguageCode: String): TdlResult<FormattedText> =
        client.translateText(
            text = text,
            toLanguageCode = toLanguageCode,
            tone = ""
        )

    override suspend fun editMessageText(chatId: Long, messageId: Long, text: String): TdlResult<Message> =
        client.editMessageText(
            chatId = chatId,
            messageId = messageId,
            replyMarkup = null,
            inputMessageContent = InputMessageText(
                text = FormattedText(text, emptyArray()),
                linkPreviewOptions = null,
                clearDraft = true
            )
        )

    override suspend fun deleteMessages(chatId: Long, messageIds: LongArray, revoke: Boolean): TdlResult<Ok> =
        client.deleteMessages(chatId = chatId, messageIds = messageIds, revoke = revoke)

    override suspend fun addMessageReaction(chatId: Long, messageId: Long, emoji: String): TdlResult<Ok> =
        client.addMessageReaction(
            chatId = chatId,
            messageId = messageId,
            reactionType = ReactionTypeEmoji(emoji),
            isBig = false,
            updateRecentReactions = true
        )

    override suspend fun removeMessageReaction(chatId: Long, messageId: Long, emoji: String): TdlResult<Ok> =
        client.removeMessageReaction(
            chatId = chatId,
            messageId = messageId,
            reactionType = ReactionTypeEmoji(emoji)
        )

    override suspend fun pinChatMessage(chatId: Long, messageId: Long): TdlResult<Ok> =
        client.pinChatMessage(
            chatId = chatId,
            messageId = messageId,
            disableNotification = false,
            onlyForSelf = false
        )

    override suspend fun unpinChatMessage(chatId: Long, messageId: Long): TdlResult<Ok> =
        client.unpinChatMessage(chatId = chatId, messageId = messageId)

    override suspend fun toggleChatIsPinned(chatList: ChatList, chatId: Long, isPinned: Boolean): TdlResult<Ok> =
        client.toggleChatIsPinned(chatList = chatList, chatId = chatId, isPinned = isPinned)

    override suspend fun addChatToList(chatId: Long, chatList: ChatList): TdlResult<Ok> =
        client.addChatToList(chatId = chatId, chatList = chatList)

    override suspend fun setChatNotificationSettings(chatId: Long, settings: ChatNotificationSettings): TdlResult<Ok> =
        client.setChatNotificationSettings(chatId = chatId, notificationSettings = settings)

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

    override suspend fun downloadFileWithOffset(
        fileId: Int,
        priority: Int,
        offset: Long,
        limit: Long,
        synchronous: Boolean
    ): TdlResult<File> = client.downloadFile(
        fileId = fileId,
        priority = priority,
        offset = offset,
        limit = limit,
        synchronous = synchronous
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

    override suspend fun getUserFullInfo(userId: Long): TdlResult<UserFullInfo> =
        client.getUserFullInfo(userId = userId)

    override suspend fun getContacts(): TdlResult<Users> = client.getContacts()

    override suspend fun searchContacts(query: String, limit: Int): TdlResult<Users> =
        client.searchContacts(query = query, limit = limit)

    override suspend fun searchUserByPhoneNumber(phoneNumber: String): TdlResult<User> =
        client.searchUserByPhoneNumber(phoneNumber = phoneNumber, onlyLocal = false)

    override suspend fun addContact(
        userId: Long,
        firstName: String,
        lastName: String,
        phoneNumber: String,
        sharePhoneNumber: Boolean
    ): TdlResult<Ok> = client.addContact(
        userId = userId,
        contact = ImportedContact(
            phoneNumber = phoneNumber,
            firstName = firstName,
            lastName = lastName,
            note = FormattedText("", emptyArray())
        ),
        sharePhoneNumber = sharePhoneNumber
    )

    override suspend fun importContact(
        phoneNumber: String,
        firstName: String,
        lastName: String
    ): TdlResult<ImportedContacts> = client.importContacts(
        contacts = arrayOf(
            ImportedContact(
                phoneNumber = phoneNumber,
                firstName = firstName,
                lastName = lastName,
                note = FormattedText("", emptyArray())
            )
        )
    )

    override suspend fun removeContacts(userIds: LongArray): TdlResult<Ok> =
        client.removeContacts(userIds = userIds)

    override suspend fun createPrivateChat(userId: Long): TdlResult<Chat> =
        client.createPrivateChat(userId = userId, force = false)

    override suspend fun createNewSecretChat(userId: Long): TdlResult<Chat> =
        client.createNewSecretChat(userId = userId)

    override suspend fun createNewBasicGroupChat(userIds: LongArray, title: String): TdlResult<Chat> {
        return when (
            val created = client.createNewBasicGroupChat(
                userIds = userIds,
                title = title,
                messageAutoDeleteTime = 0
            )
        ) {
            is TdlResult.Success -> client.getChat(chatId = created.result.chatId)
            is TdlResult.Failure -> created
        }
    }

    override suspend fun createNewSupergroupChat(
        title: String,
        isChannel: Boolean,
        description: String
    ): TdlResult<Chat> = client.createNewSupergroupChat(
        title = title,
        isForum = false,
        isChannel = isChannel,
        description = description,
        location = null,
        messageAutoDeleteTime = 0,
        forImport = false
    )

    override suspend fun toggleChatIsMarkedAsUnread(chatId: Long, isMarkedAsUnread: Boolean): TdlResult<Ok> =
        client.toggleChatIsMarkedAsUnread(chatId = chatId, isMarkedAsUnread = isMarkedAsUnread)

    override suspend fun leaveChat(chatId: Long): TdlResult<Ok> =
        client.leaveChat(chatId = chatId)

    override suspend fun closeSecretChat(secretChatId: Int): TdlResult<Ok> =
        client.closeSecretChat(secretChatId = secretChatId)

    override suspend fun openChat(chatId: Long): TdlResult<Ok> = client.openChat(chatId = chatId)

    override suspend fun closeChat(chatId: Long): TdlResult<Ok> = client.closeChat(chatId = chatId)

    override suspend fun viewMessages(chatId: Long, messageIds: LongArray): TdlResult<Ok> =
        client.viewMessages(
            chatId = chatId,
            messageIds = messageIds,
            source = null,
            forceRead = true
        )

    override suspend fun getBasicGroup(basicGroupId: Long): TdlResult<BasicGroup> =
        client.getBasicGroup(basicGroupId = basicGroupId)

    override suspend fun getBasicGroupFullInfo(basicGroupId: Long): TdlResult<BasicGroupFullInfo> =
        client.getBasicGroupFullInfo(basicGroupId = basicGroupId)

    override suspend fun getSupergroup(supergroupId: Long): TdlResult<Supergroup> =
        client.getSupergroup(supergroupId = supergroupId)

    override suspend fun getSupergroupFullInfo(supergroupId: Long): TdlResult<SupergroupFullInfo> =
        client.getSupergroupFullInfo(supergroupId = supergroupId)

    override suspend fun getSupergroupMembers(
        supergroupId: Long,
        offset: Int,
        limit: Int
    ): TdlResult<dev.g000sha256.tdl.dto.ChatMembers> = client.getSupergroupMembers(
        supergroupId = supergroupId,
        filter = SupergroupMembersFilterRecent(),
        offset = offset,
        limit = limit
    )

    override suspend fun setChatTitle(chatId: Long, title: String): TdlResult<Ok> =
        client.setChatTitle(chatId = chatId, title = title)

    override suspend fun setChatDescription(chatId: Long, description: String): TdlResult<Ok> =
        client.setChatDescription(chatId = chatId, description = description)

    override suspend fun setChatMemberStatus(chatId: Long, userId: Long, status: ChatMemberStatus): TdlResult<Ok> =
        client.setChatMemberStatus(chatId = chatId, memberId = MessageSenderUser(userId), status = status)

    override suspend fun getBlockedMessageSenders(offset: Int, limit: Int): TdlResult<MessageSenders> =
        client.getBlockedMessageSenders(blockList = BlockListMain(), offset = offset, limit = limit)

    override suspend fun setUserBlocked(userId: Long, blocked: Boolean): TdlResult<Ok> =
        client.setMessageSenderBlockList(
            senderId = MessageSenderUser(userId),
            blockList = if (blocked) BlockListMain() else null
        )

    override suspend fun getActiveSessions(): TdlResult<Sessions> =
        client.getActiveSessions()

    override suspend fun terminateSession(sessionId: Long): TdlResult<Ok> =
        client.terminateSession(sessionId = sessionId)

    override suspend fun getUserPrivacySettingRules(setting: UserPrivacySetting): TdlResult<UserPrivacySettingRules> =
        client.getUserPrivacySettingRules(setting = setting)

    override suspend fun setUserPrivacySettingRules(
        setting: UserPrivacySetting,
        rules: UserPrivacySettingRules
    ): TdlResult<Ok> = client.setUserPrivacySettingRules(setting = setting, rules = rules)

    override suspend fun getStorageStatisticsFast(): TdlResult<StorageStatisticsFast> =
        client.getStorageStatisticsFast()

    override suspend fun optimizeStorage(): TdlResult<dev.g000sha256.tdl.dto.StorageStatistics> =
        client.optimizeStorage(
            size = 0L,
            ttl = 0,
            count = 0,
            immunityDelay = 0,
            fileTypes = emptyArray(),
            chatIds = longArrayOf(),
            excludeChatIds = longArrayOf(),
            returnDeletedFileStatistics = false,
            chatLimit = 20
        )

    override suspend fun getScopeNotificationSettings(scope: NotificationSettingsScope): TdlResult<ScopeNotificationSettings> =
        client.getScopeNotificationSettings(scope = scope)

    override suspend fun setScopeNotificationSettings(
        scope: NotificationSettingsScope,
        settings: ScopeNotificationSettings
    ): TdlResult<Ok> = client.setScopeNotificationSettings(scope = scope, notificationSettings = settings)

    override suspend fun sendChatAction(chatId: Long, action: ChatAction): TdlResult<Ok> =
        client.sendChatAction(
            chatId = chatId,
            topicId = null,
            businessConnectionId = "",
            action = action
        )

    override suspend fun setChatDraftMessage(chatId: Long, draftMessage: DraftMessage?): TdlResult<Ok> =
        client.setChatDraftMessage(
            chatId = chatId,
            topicId = null,
            draftMessage = draftMessage
        )

    override suspend fun setChatMessageAutoDeleteTime(chatId: Long, messageAutoDeleteTime: Int): TdlResult<Ok> =
        client.setChatMessageAutoDeleteTime(
            chatId = chatId,
            messageAutoDeleteTime = messageAutoDeleteTime
        )

    override suspend fun getInstalledStickerSets(): TdlResult<StickerSets> =
        client.getInstalledStickerSets(stickerType = StickerTypeRegular())

    override suspend fun getStickerSet(setId: Long): TdlResult<StickerSet> =
        client.getStickerSet(setId = setId)

    override suspend fun getSavedAnimations(): TdlResult<Animations> =
        client.getSavedAnimations()

    override suspend fun createCall(userId: Long, protocol: CallProtocol, isVideo: Boolean): TdlResult<CallId> =
        client.createCall(userId = userId, protocol = protocol, isVideo = isVideo)

    override suspend fun acceptCall(callId: Int, protocol: CallProtocol): TdlResult<Ok> =
        client.acceptCall(callId = callId, protocol = protocol)

    override suspend fun discardCall(
        callId: Int,
        isDisconnected: Boolean,
        inviteLink: String,
        duration: Int,
        isVideo: Boolean,
        connectionId: Long
    ): TdlResult<Ok> = client.discardCall(
        callId = callId,
        isDisconnected = isDisconnected,
        inviteLink = inviteLink,
        duration = duration,
        isVideo = isVideo,
        connectionId = connectionId
    )

    override suspend fun sendCallSignalingData(callId: Int, data: ByteArray): TdlResult<Ok> =
        client.sendCallSignalingData(callId = callId, data = data)

    override suspend fun sendCallRating(
        call: InputCall,
        rating: Int,
        comment: String,
        problems: Array<CallProblem>
    ): TdlResult<Ok> = client.sendCallRating(call, rating, comment, problems)
}

internal fun buildChatMemberStatusForAction(action: TdLibAdminAction): ChatMemberStatus = when (action) {
    TdLibAdminAction.PROMOTE_ADMIN -> ChatMemberStatusAdministrator(
        canBeEdited = true,
        rights = ChatAdministratorRights(
            canManageChat = true,
            canChangeInfo = true,
            canPostMessages = true,
            canEditMessages = true,
            canDeleteMessages = true,
            canInviteUsers = true,
            canRestrictMembers = true,
            canPinMessages = true,
            canManageTopics = true,
            canPromoteMembers = false,
            canManageVideoChats = false,
            canPostStories = false,
            canEditStories = false,
            canDeleteStories = false,
            canManageDirectMessages = false,
            canManageTags = false,
            canSendWelcomeMessages = false,
            isAnonymous = false
        )
    )
    TdLibAdminAction.DEMOTE_MEMBER -> ChatMemberStatusMember(memberUntilDate = 0)
    TdLibAdminAction.RESTRICT_MEDIA -> ChatMemberStatusRestricted(
        isMember = true,
        restrictedUntilDate = 0,
        permissions = ChatPermissions(
            canSendBasicMessages = true,
            canSendAudios = false,
            canSendDocuments = false,
            canSendPhotos = false,
            canSendVideos = false,
            canSendVideoNotes = false,
            canSendVoiceNotes = false,
            canSendPolls = false,
            canSendOtherMessages = false,
            canAddLinkPreviews = false,
            canReactToMessages = true,
            canEditTag = false,
            canChangeInfo = false,
            canInviteUsers = false,
            canPinMessages = false,
            canCreateTopics = false
        )
    )
    TdLibAdminAction.BAN_USER -> ChatMemberStatusBanned(bannedUntilDate = 0)
}
