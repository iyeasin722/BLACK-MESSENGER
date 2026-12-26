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
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import dev.g000sha256.tdl.dto.BasicGroup
import dev.g000sha256.tdl.dto.BasicGroupFullInfo
import dev.g000sha256.tdl.dto.Birthdate
import dev.g000sha256.tdl.dto.Chat
import dev.g000sha256.tdl.dto.ChatAvailableReactionsAll
import dev.g000sha256.tdl.dto.ChatJoinResult
import dev.g000sha256.tdl.dto.ChatJoinResultSuccess
import dev.g000sha256.tdl.dto.ChatList
import dev.g000sha256.tdl.dto.ChatListArchive
import dev.g000sha256.tdl.dto.ChatListMain
import dev.g000sha256.tdl.dto.ChatMemberStatus
import dev.g000sha256.tdl.dto.ChatMemberStatusMember
import dev.g000sha256.tdl.dto.ChatMembers
import dev.g000sha256.tdl.dto.ChatNotificationSettings
import dev.g000sha256.tdl.dto.ChatPermissions
import dev.g000sha256.tdl.dto.ChatPosition
import dev.g000sha256.tdl.dto.ChatTypeBasicGroup
import dev.g000sha256.tdl.dto.ChatTypePrivate
import dev.g000sha256.tdl.dto.ChatTypeSecret
import dev.g000sha256.tdl.dto.ChatTypeSupergroup
import dev.g000sha256.tdl.dto.Chats
import dev.g000sha256.tdl.dto.ConnectionState
import dev.g000sha256.tdl.dto.Document
import dev.g000sha256.tdl.dto.File
import dev.g000sha256.tdl.dto.FileType
import dev.g000sha256.tdl.dto.FileTypeDocument
import dev.g000sha256.tdl.dto.FormattedText
import dev.g000sha256.tdl.dto.FoundChatMessages
import dev.g000sha256.tdl.dto.FoundMessages
import dev.g000sha256.tdl.dto.HttpUrl
import dev.g000sha256.tdl.dto.InputMessageContent
import dev.g000sha256.tdl.dto.LocalFile
import dev.g000sha256.tdl.dto.Message
import dev.g000sha256.tdl.dto.MessageContent
import dev.g000sha256.tdl.dto.MessageDocument
import dev.g000sha256.tdl.dto.MessageForwardInfo
import dev.g000sha256.tdl.dto.MessageOriginUser
import dev.g000sha256.tdl.dto.MessageSender
import dev.g000sha256.tdl.dto.MessageSenderUser
import dev.g000sha256.tdl.dto.MessageSenders
import dev.g000sha256.tdl.dto.MessageSendingState
import dev.g000sha256.tdl.dto.MessageText
import dev.g000sha256.tdl.dto.Messages
import dev.g000sha256.tdl.dto.NotificationSettingsScope
import dev.g000sha256.tdl.dto.Ok
import dev.g000sha256.tdl.dto.RemoteFile
import dev.g000sha256.tdl.dto.ScopeNotificationSettings
import dev.g000sha256.tdl.dto.Session
import dev.g000sha256.tdl.dto.SessionDeviceTypeAndroid
import dev.g000sha256.tdl.dto.SessionDeviceTypeChrome
import dev.g000sha256.tdl.dto.Sessions
import dev.g000sha256.tdl.dto.StorageStatistics
import dev.g000sha256.tdl.dto.StorageStatisticsFast
import dev.g000sha256.tdl.dto.Stories
import dev.g000sha256.tdl.dto.Story
import dev.g000sha256.tdl.dto.Supergroup
import dev.g000sha256.tdl.dto.SupergroupFullInfo
import dev.g000sha256.tdl.dto.UpdateAuthorizationState
import dev.g000sha256.tdl.dto.UpdateChatLastMessage
import dev.g000sha256.tdl.dto.UpdateChatNotificationSettings
import dev.g000sha256.tdl.dto.UpdateChatPhoto
import dev.g000sha256.tdl.dto.UpdateChatPosition
import dev.g000sha256.tdl.dto.UpdateChatReadInbox
import dev.g000sha256.tdl.dto.UpdateChatReadOutbox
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
import dev.g000sha256.tdl.dto.UpdateNewChat
import dev.g000sha256.tdl.dto.UpdateNewMessage
import dev.g000sha256.tdl.dto.UpdateUser
import dev.g000sha256.tdl.dto.User
import dev.g000sha256.tdl.dto.UserFullInfo
import dev.g000sha256.tdl.dto.UserPrivacySetting
import dev.g000sha256.tdl.dto.UserPrivacySettingRuleAllowContacts
import dev.g000sha256.tdl.dto.UserPrivacySettingRules
import dev.g000sha256.tdl.dto.UserStatus
import dev.g000sha256.tdl.dto.UserStatusOnline
import dev.g000sha256.tdl.dto.UserTypeRegular
import dev.g000sha256.tdl.dto.Usernames
import dev.g000sha256.tdl.dto.Users
import dev.g000sha256.tdl.dto.VideoChat
import dev.g000sha256.tdl.dto.Animations
import dev.g000sha256.tdl.dto.BotCommand
import dev.g000sha256.tdl.dto.BotInfo
import dev.g000sha256.tdl.dto.BotMenuButton
import dev.g000sha256.tdl.dto.Call
import dev.g000sha256.tdl.dto.CallId
import dev.g000sha256.tdl.dto.CallProblem
import dev.g000sha256.tdl.dto.CallProtocol
import dev.g000sha256.tdl.dto.CallbackQueryAnswer
import dev.g000sha256.tdl.dto.CallbackQueryPayload
import dev.g000sha256.tdl.dto.ChatAction
import dev.g000sha256.tdl.dto.ChatFolderInfo
import dev.g000sha256.tdl.dto.ChatInviteLinkInfo
import dev.g000sha256.tdl.dto.ChatListFolder
import dev.g000sha256.tdl.dto.DraftMessage
import dev.g000sha256.tdl.dto.InputCall
import dev.g000sha256.tdl.dto.InputMessageAnimation
import dev.g000sha256.tdl.dto.InputMessageSticker
import dev.g000sha256.tdl.dto.InternalLinkType
import dev.g000sha256.tdl.dto.InternalLinkTypePublicChat
import dev.g000sha256.tdl.dto.InviteLinkChatTypeBasicGroup
import dev.g000sha256.tdl.dto.MainWebApp
import dev.g000sha256.tdl.dto.MessageSendOptions
import dev.g000sha256.tdl.dto.Poll
import dev.g000sha256.tdl.dto.ReplyMarkup
import dev.g000sha256.tdl.dto.StickerSet
import dev.g000sha256.tdl.dto.StickerSetInfo
import dev.g000sha256.tdl.dto.StickerSets
import dev.g000sha256.tdl.dto.ChatActiveStories
import dev.g000sha256.tdl.dto.MessageVideo
import dev.g000sha256.tdl.dto.StoryContent
import dev.g000sha256.tdl.dto.StoryContentPhoto
import dev.g000sha256.tdl.dto.StoryContentUnsupported
import dev.g000sha256.tdl.dto.StoryContentVideo
import dev.g000sha256.tdl.dto.StoryInfo
import dev.g000sha256.tdl.dto.StoryList
import dev.g000sha256.tdl.dto.StoryListArchive
import dev.g000sha256.tdl.dto.StoryListMain
import dev.g000sha256.tdl.dto.StoryPrivacySettingsEveryone
import dev.g000sha256.tdl.dto.StoryVideo
import dev.g000sha256.tdl.dto.UpdateCall
import dev.g000sha256.tdl.dto.UpdateChatAction
import dev.g000sha256.tdl.dto.UpdateChatActiveStories
import dev.g000sha256.tdl.dto.UpdateChatDraftMessage
import dev.g000sha256.tdl.dto.UpdateChatFolders
import dev.g000sha256.tdl.dto.UpdateChatMessageAutoDeleteTime
import dev.g000sha256.tdl.dto.UpdateChatReplyMarkup
import dev.g000sha256.tdl.dto.UpdateNewCallSignalingData
import dev.g000sha256.tdl.dto.UpdatePoll
import dev.g000sha256.tdl.dto.UpdateStory
import dev.g000sha256.tdl.dto.UpdateStoryDeleted
import dev.g000sha256.tdl.dto.UserTypeBot
import dev.g000sha256.tdl.dto.Video
import dev.g000sha256.tdl.dto.WebAppInfo
import dev.g000sha256.tdl.dto.MessageAudio
import dev.g000sha256.tdl.dto.MessagePhoto
import dev.g000sha256.tdl.dto.MessageVoiceNote
import dev.g000sha256.tdl.dto.SearchMessagesChatTypeFilter
import dev.g000sha256.tdl.dto.SearchMessagesFilter
import dev.g000sha256.tdl.dto.SearchMessagesFilterAudio
import dev.g000sha256.tdl.dto.SearchMessagesFilterDocument
import dev.g000sha256.tdl.dto.SearchMessagesFilterPhoto
import dev.g000sha256.tdl.dto.SearchMessagesFilterUrl
import dev.g000sha256.tdl.dto.SearchMessagesFilterVideo
import dev.g000sha256.tdl.dto.SearchMessagesFilterVoiceNote
import dev.g000sha256.tdl.dto.WebAppOpenModeFullSize
import dev.g000sha256.tdl.dto.WebAppUrl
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
    private val rootDir: JavaFile = JavaFile(System.getProperty("java.io.tmpdir"), "black_messenger_td_test")
) : TdLibEnvironmentProvider {
    override val databaseDir: JavaFile = JavaFile(rootDir, "db")
    override val filesDir: JavaFile = JavaFile(rootDir, "files")
    override val stagingDir: JavaFile = JavaFile(rootDir, "staging")
    override val deviceModel: String = "TestDevice"
    override val systemVersion: String = "Android 15"
    override val applicationVersion: String = "1.0.1-test"
    override val systemLanguageCode: String = "en"

    val deletedAccountIds = mutableListOf<String>()
    var onDeleteAccount: ((String) -> Unit)? = null

    override fun databaseDirFor(accountId: String): JavaFile {
        return if (accountId.isBlank() || accountId == TdLibEnvironmentProvider.DEFAULT_ACCOUNT_ID) {
            databaseDir
        } else {
            JavaFile(JavaFile(rootDir, "accounts/$accountId"), "db")
        }
    }

    override fun filesDirFor(accountId: String): JavaFile {
        return if (accountId.isBlank() || accountId == TdLibEnvironmentProvider.DEFAULT_ACCOUNT_ID) {
            filesDir
        } else {
            JavaFile(JavaFile(rootDir, "accounts/$accountId"), "files")
        }
    }

    override fun deleteAccountDirectories(accountId: String) {
        onDeleteAccount?.invoke(accountId)
        deletedAccountIds.add(accountId)
    }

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
    private val driverProvider: () -> TdLibSessionDriver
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
    private val _chatTitleUpdates = MutableSharedFlow<UpdateChatTitle>(extraBufferCapacity = 64)
    private val _chatPhotoUpdates = MutableSharedFlow<UpdateChatPhoto>(extraBufferCapacity = 64)
    private val _chatLastMsgUpdates = MutableSharedFlow<UpdateChatLastMessage>(extraBufferCapacity = 64)
    private val _chatPositionUpdates = MutableSharedFlow<UpdateChatPosition>(extraBufferCapacity = 64)
    private val _chatReadInboxUpdates = MutableSharedFlow<UpdateChatReadInbox>(extraBufferCapacity = 64)
    private val _chatReadOutboxUpdates = MutableSharedFlow<UpdateChatReadOutbox>(extraBufferCapacity = 64)
    private val _chatNotifUpdates = MutableSharedFlow<UpdateChatNotificationSettings>(extraBufferCapacity = 64)
    private val _newMessageUpdates = MutableSharedFlow<UpdateNewMessage>(extraBufferCapacity = 64)
    private val _msgSendSucceededUpdates = MutableSharedFlow<UpdateMessageSendSucceeded>(extraBufferCapacity = 64)
    private val _msgSendFailedUpdates = MutableSharedFlow<UpdateMessageSendFailed>(extraBufferCapacity = 64)
    private val _msgContentUpdates = MutableSharedFlow<UpdateMessageContent>(extraBufferCapacity = 64)
    private val _msgEditedUpdates = MutableSharedFlow<UpdateMessageEdited>(extraBufferCapacity = 64)
    private val _msgIsPinnedUpdates = MutableSharedFlow<UpdateMessageIsPinned>(extraBufferCapacity = 64)
    private val _msgInteractionUpdates = MutableSharedFlow<UpdateMessageInteractionInfo>(extraBufferCapacity = 64)
    private val _deleteMessagesUpdates = MutableSharedFlow<UpdateDeleteMessages>(extraBufferCapacity = 64)
    private val _userUpdates = MutableSharedFlow<UpdateUser>(extraBufferCapacity = 64)
    private val _fileUpdates = MutableSharedFlow<UpdateFile>(extraBufferCapacity = 64)
    private val _chatReplyMarkupUpdates = MutableSharedFlow<UpdateChatReplyMarkup>(extraBufferCapacity = 64)
    private val _pollUpdates = MutableSharedFlow<UpdatePoll>(extraBufferCapacity = 64)
    private val _chatActionUpdates = MutableSharedFlow<UpdateChatAction>(extraBufferCapacity = 64)
    private val _chatDraftMessageUpdates = MutableSharedFlow<UpdateChatDraftMessage>(extraBufferCapacity = 64)
    private val _chatAutoDeleteUpdates = MutableSharedFlow<UpdateChatMessageAutoDeleteTime>(extraBufferCapacity = 64)
    private val _chatFoldersUpdates = MutableSharedFlow<UpdateChatFolders>(extraBufferCapacity = 64)
    private val _callUpdates = MutableSharedFlow<UpdateCall>(extraBufferCapacity = 64)
    private val _newCallSignalingDataUpdates = MutableSharedFlow<UpdateNewCallSignalingData>(extraBufferCapacity = 64)
    private val _chatActiveStoriesUpdates = MutableSharedFlow<UpdateChatActiveStories>(extraBufferCapacity = 64)
    private val _storyUpdates = MutableSharedFlow<UpdateStory>(extraBufferCapacity = 64)
    private val _storyDeletedUpdates = MutableSharedFlow<UpdateStoryDeleted>(extraBufferCapacity = 64)

    override val authorizationStateUpdates: Flow<UpdateAuthorizationState> = _authUpdates
    override val connectionStateUpdates: Flow<UpdateConnectionState> = _connUpdates
    override val newChatUpdates: Flow<UpdateNewChat> = _newChatUpdates
    override val chatTitleUpdates: Flow<UpdateChatTitle> = _chatTitleUpdates
    override val chatPhotoUpdates: Flow<UpdateChatPhoto> = _chatPhotoUpdates
    override val chatLastMessageUpdates: Flow<UpdateChatLastMessage> = _chatLastMsgUpdates
    override val chatPositionUpdates: Flow<UpdateChatPosition> = _chatPositionUpdates
    override val chatReadInboxUpdates: Flow<UpdateChatReadInbox> = _chatReadInboxUpdates
    override val chatReadOutboxUpdates: Flow<UpdateChatReadOutbox> = _chatReadOutboxUpdates
    override val chatNotificationSettingsUpdates: Flow<UpdateChatNotificationSettings> = _chatNotifUpdates
    override val newMessageUpdates: Flow<UpdateNewMessage> = _newMessageUpdates
    override val messageSendSucceededUpdates: Flow<UpdateMessageSendSucceeded> = _msgSendSucceededUpdates
    override val messageSendFailedUpdates: Flow<UpdateMessageSendFailed> = _msgSendFailedUpdates
    override val messageContentUpdates: Flow<UpdateMessageContent> = _msgContentUpdates
    override val messageEditedUpdates: Flow<UpdateMessageEdited> = _msgEditedUpdates
    override val messageIsPinnedUpdates: Flow<UpdateMessageIsPinned> = _msgIsPinnedUpdates
    override val messageInteractionInfoUpdates: Flow<UpdateMessageInteractionInfo> = _msgInteractionUpdates
    override val deleteMessagesUpdates: Flow<UpdateDeleteMessages> = _deleteMessagesUpdates
    override val userUpdates: Flow<UpdateUser> = _userUpdates
    override val fileUpdates: Flow<UpdateFile> = _fileUpdates
    override val chatReplyMarkupUpdates: Flow<UpdateChatReplyMarkup> = _chatReplyMarkupUpdates
    override val pollUpdates: Flow<UpdatePoll> = _pollUpdates
    override val chatActionUpdates: Flow<UpdateChatAction> = _chatActionUpdates
    override val chatDraftMessageUpdates: Flow<UpdateChatDraftMessage> = _chatDraftMessageUpdates
    override val chatMessageAutoDeleteTimeUpdates: Flow<UpdateChatMessageAutoDeleteTime> = _chatAutoDeleteUpdates
    override val chatFoldersUpdates: Flow<UpdateChatFolders> = _chatFoldersUpdates
    override val callUpdates: Flow<UpdateCall> = _callUpdates
    override val newCallSignalingDataUpdates: Flow<UpdateNewCallSignalingData> = _newCallSignalingDataUpdates
    override val chatActiveStoriesUpdates: Flow<UpdateChatActiveStories> = _chatActiveStoriesUpdates
    override val storyUpdates: Flow<UpdateStory> = _storyUpdates
    override val storyDeletedUpdates: Flow<UpdateStoryDeleted> = _storyDeletedUpdates

    var logVerbosityLevel: Int? = null
    var capturedDatabaseDir: String? = null
    var capturedFilesDir: String? = null
    var capturedDbKey: ByteArray? = null
    var capturedApiId: Int? = null
    var capturedApiHash: String? = null
    var submittedPhone: String? = null
    var submittedCode: String? = null
    var submittedEmailAddress: String? = null
    var submittedEmailCode: String? = null
    var resendCodeCount = 0
    var registeredFirstName: String? = null
    var registeredLastName: String? = null
    var submittedPassword: String? = null
    var checkAuthCodeResultProvider: ((String) -> TdlResult<Ok>)? = null
    var resendAuthCodeResultProvider: (() -> TdlResult<Ok>)? = null
    var registerUserResultProvider: ((String, String) -> TdlResult<Ok>)? = null
    var checkPasswordResultProvider: ((String) -> TdlResult<Ok>)? = null
    var logOutResultProvider: (() -> TdlResult<Ok>)? = null
    val uploadedProfilePhotoPaths = mutableListOf<String>()
    val addedContactCalls = mutableListOf<Triple<Long, String, String>>()
    val importedContactCalls = mutableListOf<Triple<String, String, String>>()
    val removedContactIds = mutableListOf<Long>()
    var logOutCount = 0
    var closeCount = 0

    var meUser: User = TdLibTestFactories.makeUser(
        id = 1001L,
        firstName = "Yeasin",
        lastName = "Ali",
        username = "yeasin_tg",
        phone = "8801700000001"
    )
    val usersById = mutableMapOf<Long, User>()
    val chatsById = mutableMapOf<Long, Chat>()
    val archivedChatIds = mutableSetOf<Long>()
    val historyByChatAndFromId = mutableMapOf<Pair<Long, Long>, List<Message>>()
    var contactsUserIds: LongArray = longArrayOf()
    val blockedUserIds = mutableSetOf<Long>()
    val sentPayloads = mutableListOf<Triple<Long, Long?, InputMessageContent>>()
    val forwardedCalls = mutableListOf<Triple<Long, Long, LongArray>>()
    val cancelledUploadIds = mutableListOf<Int>()
    val cancelledDownloadIds = mutableListOf<Int>()
    val downloadedFileIds = mutableListOf<Int>()
    val deletedMessagesCalls = mutableListOf<Pair<Long, List<Long>>>()
    val reactionAdditions = mutableListOf<Triple<Long, Long, String>>()
    val pinnedCalls = mutableListOf<Pair<Long, Long>>()
    val terminatedSessionIds = mutableListOf<Long>()
    val privacyRules = mutableMapOf<String, UserPrivacySettingRules>()
    val viewMessagesCalls = mutableListOf<Pair<Long, List<Long>>>()
    val sendBotStartCalls = mutableListOf<Triple<Long, Long, String>>()
    val callbackQueries = mutableListOf<Triple<Long, Long, CallbackQueryPayload>>()
    val openedWebApps = mutableListOf<Triple<Long, Long, String>>()
    val openedMainWebApps = mutableListOf<Triple<Long, Long, String>>()
    val closedWebAppIds = mutableListOf<Long>()
    val pollVotes = mutableListOf<Triple<Long, Long, List<Int>>>()
    val scheduledPayloads = mutableListOf<Triple<Long, MessageSendOptions?, InputMessageContent>>()
    val publicChatsByUsername = mutableMapOf<String, Chat>()
    val inviteChatsByLink = mutableMapOf<String, Chat>()
    val internalLinksByUrl = mutableMapOf<String, InternalLinkType>()
    val userFullInfoById = mutableMapOf<Long, UserFullInfo>()
    var updatedBirthdate: Birthdate? = null
    val postedStoriesByChat = mutableMapOf<Long, MutableList<Story>>()
    val archivedStoriesByChat = mutableMapOf<Long, MutableList<Story>>()
    val activeStoriesByChat = mutableMapOf<Long, ChatActiveStories>()
    val storiesByKey = mutableMapOf<Pair<Long, Int>, Story>()
    var loadActiveStoriesCalls: Int = 0
    var loadActiveStoriesHandler: ((StoryList) -> TdlResult<Ok>)? = null
    var storyResultProvider: ((Long, Int) -> TdlResult<Story>)? = null
    val openedStories = mutableListOf<Pair<Long, Int>>()
    val closedStories = mutableListOf<Pair<Long, Int>>()
    val toggledStoryPosts = mutableListOf<Triple<Long, Int, Boolean>>()
    val videoMessagesByChat = mutableMapOf<Long, List<Message>>()
    val downloadOffsetsRequested = mutableListOf<Pair<Int, Long>>()
    val downloadPrioritiesRequested = mutableListOf<Pair<Int, Int>>()
    val chatMemberStatusUpdates = mutableListOf<Triple<Long, Long, ChatMemberStatus>>()
    val sentChatActions = mutableListOf<Pair<Long, ChatAction>>()
    val savedDraftsByChat = mutableMapOf<Long, DraftMessage?>()
    val autoDeleteUpdates = mutableListOf<Pair<Long, Int>>()
    var fakeChatFolders: List<ChatFolderInfo> = emptyList()
    val folderChatIds = mutableMapOf<Int, MutableSet<Long>>()
    val fakeStickerSets = mutableMapOf<Long, StickerSet>()
    var fakeSavedAnimations: List<dev.g000sha256.tdl.dto.Animation> = emptyList()
    var nextCallbackAnswer: CallbackQueryAnswer = CallbackQueryAnswer("Bot action confirmed", false, "")
    var nextWebAppInfo: WebAppInfo = WebAppInfo(4242L, WebAppUrl("https://t.me/miniapp", true))
    var nextMainWebApp: MainWebApp = MainWebApp(WebAppUrl("https://miniapp.example.com/main", true), WebAppOpenModeFullSize())
    var nextMainWebAppResult: TdlResult<MainWebApp>? = null
    var nextWebAppLinkUrlResult: TdlResult<WebAppUrl> = tdlSuccess(WebAppUrl("https://miniapp.example.com/named", true))
    var nextWebAppUrlResult: TdlResult<WebAppUrl> = tdlSuccess(WebAppUrl("https://miniapp.example.com/menu", true))
    val requestedWebAppLinks = mutableListOf<Triple<Long, String, String>>()
    val createdCalls = mutableListOf<Triple<Long, CallProtocol, Boolean>>()
    val acceptedCalls = mutableListOf<Pair<Int, CallProtocol>>()
    var acceptCallResult: TdlResult<Ok>? = null
    val discardedCalls = mutableListOf<Triple<Int, Boolean, Int>>()
    val sentCallSignalingPackets = mutableListOf<Pair<Int, ByteArray>>()
    val sentCallRatings = mutableListOf<Triple<InputCall, Int, String>>()
    var nextCreatedCallId: Int = 901
    var translatedPrefix: String = "[Translated]"
    var fakeSessions: List<Session> = listOf(
        Session(
            id = 7001L,
            isCurrent = true,
            isPasswordPending = false,
            isUnconfirmed = false,
            canAcceptSecretChats = true,
            canAcceptCalls = true,
            deviceType = SessionDeviceTypeAndroid(),
            apiId = 123456,
            applicationName = "BLACK MESSENGER",
            applicationVersion = "1.0.1",
            isOfficialApplication = false,
            deviceModel = "Pixel 9",
            platform = "Android",
            systemVersion = "15",
            logInDate = 1_735_000_000,
            lastActiveDate = 1_735_000_100,
            ipAddress = "103.10.20.30",
            location = "Dhaka, Bangladesh"
        ),
        Session(
            id = 7002L,
            isCurrent = false,
            isPasswordPending = false,
            isUnconfirmed = false,
            canAcceptSecretChats = true,
            canAcceptCalls = true,
            deviceType = SessionDeviceTypeChrome(),
            apiId = 123456,
            applicationName = "Telegram Web",
            applicationVersion = "2.1",
            isOfficialApplication = true,
            deviceModel = "Chrome",
            platform = "Linux",
            systemVersion = "6.8",
            logInDate = 1_734_900_000,
            lastActiveDate = 1_734_990_000,
            ipAddress = "103.10.20.31",
            location = "Dhaka, Bangladesh"
        )
    )
    var fakeStorageStats = StorageStatisticsFast(
        filesSize = 4_200_000L,
        fileCount = 12,
        databaseSize = 820_000L,
        languagePackDatabaseSize = 10_000L,
        logSize = 45_000L
    )

    var nextSentMessageProvider: (Long, Long?, InputMessageContent) -> TdlResult<Message> = { chatId, _, content ->
        tdlSuccess(
            TdLibTestFactories.makeMessage(
                id = 9001L,
                chatId = chatId,
                senderUserId = meUser.id,
                isOutgoing = true,
                content = content.toFallbackMessageContent()
            )
        )
    }
    var nextPreliminaryFileResult: TdlResult<File> = tdlSuccess(
        TdLibTestFactories.makeFile(id = 77, size = 10_000L, isUploadingActive = true, isUploadingCompleted = false, uploadedSize = 0L)
    )
    var nextDownloadFileResult: TdlResult<File> = tdlSuccess(
        TdLibTestFactories.makeFile(id = 88, size = 5_000L, isDownloadingActive = true, isDownloadingCompleted = false, downloadedSize = 1_000L)
    )
    var downloadFileProvider: ((Int) -> TdlResult<File>)? = null

    private var currentAuthState: AuthorizationState = AuthorizationStateWaitTdlibParameters()

    fun emitAuthState(state: AuthorizationState) {
        currentAuthState = state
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

    fun emitCall(call: Call) {
        _callUpdates.tryEmit(UpdateCall(call))
    }

    fun emitCallSignalingData(callId: Int, data: ByteArray) {
        _newCallSignalingDataUpdates.tryEmit(UpdateNewCallSignalingData(callId, data))
    }

    fun emitChatActiveStoriesUpdate(active: ChatActiveStories) {
        activeStoriesByChat[active.chatId] = active
        _chatActiveStoriesUpdates.tryEmit(UpdateChatActiveStories(active))
    }

    fun emitStoryUpdate(story: Story) {
        storiesByKey[story.posterChatId to story.id] = story
        _storyUpdates.tryEmit(UpdateStory(story))
    }

    fun emitStoryDeletedUpdate(posterChatId: Long, storyId: Int) {
        storiesByKey.remove(posterChatId to storyId)
        _storyDeletedUpdates.tryEmit(UpdateStoryDeleted(posterChatId, storyId))
    }

    fun emitSendFailed(oldMessageId: Long, message: Message, code: Int, reason: String) {
        _msgSendFailedUpdates.tryEmit(UpdateMessageSendFailed(message, oldMessageId, dev.g000sha256.tdl.dto.Error(code, reason)))
    }

    fun emitMessageContent(chatId: Long, messageId: Long, newContent: MessageContent) {
        _msgContentUpdates.tryEmit(UpdateMessageContent(chatId, messageId, newContent))
    }

    fun emitReadOutbox(chatId: Long, lastReadOutboxId: Long) {
        _chatReadOutboxUpdates.tryEmit(UpdateChatReadOutbox(chatId, lastReadOutboxId))
    }

    fun emitChatTitle(chatId: Long, title: String) {
        _chatTitleUpdates.tryEmit(UpdateChatTitle(chatId, title))
    }

    fun emitChatPhoto(chatId: Long, photo: dev.g000sha256.tdl.dto.ChatPhotoInfo?) {
        _chatPhotoUpdates.tryEmit(UpdateChatPhoto(chatId, photo))
    }

    fun emitUser(user: User) {
        usersById[user.id] = user
        _userUpdates.tryEmit(UpdateUser(user))
    }

    fun emitFile(file: File) {
        _fileUpdates.tryEmit(UpdateFile(file))
    }

    fun emitDeleteMessages(chatId: Long, messageIds: LongArray, fromCache: Boolean = false) {
        _deleteMessagesUpdates.tryEmit(UpdateDeleteMessages(chatId, messageIds, true, fromCache))
    }

    fun emitPoll(poll: Poll) {
        _pollUpdates.tryEmit(UpdatePoll(poll))
    }

    fun emitChatReplyMarkup(chatId: Long, message: Message?) {
        _chatReplyMarkupUpdates.tryEmit(UpdateChatReplyMarkup(chatId, message))
    }

    fun emitChatAction(chatId: Long, senderUserId: Long, action: ChatAction) {
        _chatActionUpdates.tryEmit(UpdateChatAction(chatId, null, MessageSenderUser(senderUserId), action))
    }

    fun emitChatDraftMessage(chatId: Long, draftMessage: DraftMessage?) {
        _chatDraftMessageUpdates.tryEmit(UpdateChatDraftMessage(chatId, draftMessage, emptyArray()))
    }

    fun emitChatAutoDeleteTime(chatId: Long, messageAutoDeleteTime: Int) {
        _chatAutoDeleteUpdates.tryEmit(UpdateChatMessageAutoDeleteTime(chatId, messageAutoDeleteTime))
    }

    fun emitChatFolders(folders: List<ChatFolderInfo>, mainChatListPosition: Int = 0) {
        fakeChatFolders = folders
        _chatFoldersUpdates.tryEmit(UpdateChatFolders(folders.toTypedArray(), mainChatListPosition, false))
    }

    override suspend fun getAuthorizationState(): TdlResult<AuthorizationState> =
        tdlSuccess(currentAuthState)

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
        capturedDatabaseDir = databaseDirectory
        capturedFilesDir = filesDirectory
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
        return checkAuthCodeResultProvider?.invoke(code) ?: tdlSuccess(Ok())
    }

    override suspend fun resendAuthenticationCode(): TdlResult<Ok> {
        resendCodeCount++
        return resendAuthCodeResultProvider?.invoke() ?: tdlSuccess(Ok())
    }

    override suspend fun setAuthenticationEmailAddress(emailAddress: String): TdlResult<Ok> {
        submittedEmailAddress = emailAddress
        return tdlSuccess(Ok())
    }

    override suspend fun checkAuthenticationEmailCode(code: String): TdlResult<Ok> {
        submittedEmailCode = code
        return tdlSuccess(Ok())
    }

    override suspend fun checkAuthenticationPassword(password: String): TdlResult<Ok> {
        submittedPassword = password
        return checkPasswordResultProvider?.invoke(password) ?: tdlSuccess(Ok())
    }

    override suspend fun requestAuthenticationPasswordRecovery(): TdlResult<Ok> =
        tdlSuccess(Ok())

    override suspend fun checkAuthenticationPasswordRecoveryCode(recoveryCode: String): TdlResult<Ok> =
        tdlSuccess(Ok())

    override suspend fun recoverAuthenticationPassword(
        recoveryCode: String,
        newPassword: String,
        newHint: String
    ): TdlResult<Ok> = tdlSuccess(Ok())

    override suspend fun registerUser(firstName: String, lastName: String): TdlResult<Ok> {
        registeredFirstName = firstName
        registeredLastName = lastName
        return registerUserResultProvider?.invoke(firstName, lastName) ?: tdlSuccess(Ok())
    }

    override suspend fun setProfilePhoto(localPath: String, isPublic: Boolean): TdlResult<Ok> {
        uploadedProfilePhotoPaths.add(localPath)
        return tdlSuccess(Ok())
    }

    override suspend fun setName(firstName: String, lastName: String): TdlResult<Ok> =
        tdlSuccess(Ok())

    override suspend fun setBio(bio: String): TdlResult<Ok> = tdlSuccess(Ok())

    override suspend fun setBirthdate(day: Int, month: Int, year: Int): TdlResult<Ok> {
        updatedBirthdate = if (day in 1..31 && month in 1..12) {
            Birthdate(day = day, month = month, year = year.coerceAtLeast(0))
        } else {
            null
        }
        return tdlSuccess(Ok())
    }

    override suspend fun logOut(): TdlResult<Ok> {
        logOutCount++
        return logOutResultProvider?.invoke() ?: tdlSuccess(Ok())
    }

    var onClose: (() -> Unit)? = null

    override suspend fun close(): TdlResult<Ok> {
        closeCount++
        onClose?.invoke()
        return tdlSuccess(Ok())
    }

    override suspend fun loadChats(chatList: ChatList, limit: Int): TdlResult<Ok> = tdlSuccess(Ok())

    override suspend fun getChats(chatList: ChatList, limit: Int): TdlResult<Chats> {
        val ids = when (chatList) {
            is ChatListArchive -> archivedChatIds.toLongArray()
            is ChatListFolder -> folderChatIds[chatList.chatFolderId].orEmpty().toLongArray()
            else -> chatsById.keys.filterNot { archivedChatIds.contains(it) }.toLongArray()
        }
        return tdlSuccess(Chats(ids.size, ids))
    }

    override suspend fun getChat(chatId: Long): TdlResult<Chat> =
        chatsById[chatId]?.let { tdlSuccess(it) } ?: tdlFailure(404, "Chat not found")

    override suspend fun getChatHistory(chatId: Long, fromMessageId: Long, offset: Int, limit: Int): TdlResult<Messages> {
        val msgs = historyByChatAndFromId[chatId to fromMessageId].orEmpty()
        return tdlSuccess(Messages(msgs.size, msgs.toTypedArray()))
    }

    data class RecordedGlobalSearchCall(
        val query: String,
        val limit: Int,
        val chatList: ChatList?,
        val offset: String,
        val filter: SearchMessagesFilter?,
        val chatTypeFilter: SearchMessagesChatTypeFilter?,
        val minDate: Int,
        val maxDate: Int
    )

    data class RecordedChatSearchCall(
        val chatId: Long,
        val query: String,
        val limit: Int,
        val fromMessageId: Long,
        val filter: SearchMessagesFilter?,
        val senderId: MessageSender?
    )

    val recordedSearchMessagesCalls = mutableListOf<RecordedGlobalSearchCall>()
    val recordedSearchChatMessagesCalls = mutableListOf<RecordedChatSearchCall>()
    val recordedSearchPublicChatsCalls = mutableListOf<String>()
    var searchMessagesHandler: (suspend (RecordedGlobalSearchCall) -> TdlResult<FoundMessages>)? = null
    var searchChatMessagesHandler: (suspend (RecordedChatSearchCall) -> TdlResult<FoundChatMessages>)? = null
    var searchPublicChatsHandler: (suspend (String) -> TdlResult<Chats>)? = null

    private fun messageMatchesSearchFilter(msg: Message, filter: SearchMessagesFilter?): Boolean {
        if (filter == null) return true
        val content = msg.content
        return when (filter) {
            is SearchMessagesFilterDocument -> content is MessageDocument
            is SearchMessagesFilterPhoto -> content is MessagePhoto
            is SearchMessagesFilterVideo -> content is MessageVideo
            is SearchMessagesFilterVoiceNote -> content is MessageVoiceNote
            is SearchMessagesFilterAudio -> content is MessageAudio
            is SearchMessagesFilterUrl -> {
                val text = when (content) {
                    is MessageText -> content.text.text
                    is MessageDocument -> content.caption.text
                    is MessagePhoto -> content.caption.text
                    is MessageVideo -> content.caption.text
                    else -> ""
                }
                text.contains("http://", ignoreCase = true) ||
                    text.contains("https://", ignoreCase = true) ||
                    text.contains("t.me/", ignoreCase = true) ||
                    text.contains("www.", ignoreCase = true)
            }
            else -> true
        }
    }

    private fun messageMatchesQuery(msg: Message, query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        val content = msg.content
        val text = when (content) {
            is MessageText -> content.text.text
            is MessageDocument -> "${content.document.fileName} ${content.caption.text}"
            is MessagePhoto -> content.caption.text
            is MessageVideo -> "${content.video.fileName} ${content.caption.text}"
            is MessageVoiceNote -> content.caption.text
            is MessageAudio -> "${content.audio.fileName} ${content.audio.title} ${content.caption.text}"
            else -> ""
        }
        return text.contains(q, ignoreCase = true)
    }

    override suspend fun searchChatMessages(
        chatId: Long,
        query: String,
        limit: Int,
        fromMessageId: Long,
        filter: SearchMessagesFilter?,
        senderId: MessageSender?
    ): TdlResult<FoundChatMessages> {
        val call = RecordedChatSearchCall(chatId, query, limit, fromMessageId, filter, senderId)
        recordedSearchChatMessagesCalls.add(call)
        searchChatMessagesHandler?.let { return it(call) }

        val targetSenderUid = (senderId as? MessageSenderUser)?.userId
        val allMatches = historyByChatAndFromId.entries
            .filter { it.key.first == chatId }
            .flatMap { it.value }
            .distinctBy { it.id }
            .filter { msg ->
                val senderOk = targetSenderUid == null || (msg.senderId as? MessageSenderUser)?.userId == targetSenderUid
                senderOk && messageMatchesSearchFilter(msg, filter) && messageMatchesQuery(msg, query)
            }
            .sortedByDescending { it.id }

        val afterCursor = if (fromMessageId > 0L) allMatches.filter { it.id < fromMessageId } else allMatches
        val page = afterCursor.take(limit)
        val hasMore = afterCursor.size > page.size
        val nextFromId = if (hasMore) page.lastOrNull()?.id ?: 0L else 0L
        return tdlSuccess(FoundChatMessages(allMatches.size, page.toTypedArray(), nextFromId))
    }

    override suspend fun searchMessages(
        query: String,
        limit: Int,
        chatList: ChatList?,
        offset: String,
        filter: SearchMessagesFilter?,
        chatTypeFilter: SearchMessagesChatTypeFilter?,
        minDate: Int,
        maxDate: Int
    ): TdlResult<FoundMessages> {
        val call = RecordedGlobalSearchCall(query, limit, chatList, offset, filter, chatTypeFilter, minDate, maxDate)
        recordedSearchMessagesCalls.add(call)
        searchMessagesHandler?.let { return it(call) }

        val allMatches = historyByChatAndFromId.values
            .flatten()
            .distinctBy { it.chatId to it.id }
            .filter { msg ->
                val chatListOk = when (chatList) {
                    is ChatListArchive -> archivedChatIds.contains(msg.chatId)
                    is ChatListMain -> !archivedChatIds.contains(msg.chatId)
                    else -> true
                }
                val dateOk = (minDate <= 0 || msg.date >= minDate) && (maxDate <= 0 || msg.date <= maxDate)
                chatListOk && dateOk && messageMatchesSearchFilter(msg, filter) && messageMatchesQuery(msg, query)
            }
            .sortedByDescending { it.date }

        val startIndex = offset.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val page = allMatches.drop(startIndex).take(limit)
        val nextIndex = startIndex + page.size
        val nextOffset = if (nextIndex < allMatches.size) nextIndex.toString() else ""
        return tdlSuccess(FoundMessages(allMatches.size, page.toTypedArray(), nextOffset))
    }

    override suspend fun searchChatVideos(
        chatId: Long,
        query: String,
        fromMessageId: Long,
        limit: Int
    ): TdlResult<FoundChatMessages> {
        val explicit = videoMessagesByChat[chatId].orEmpty()
        val fromHistory = historyByChatAndFromId.entries
            .filter { it.key.first == chatId }
            .flatMap { it.value }
            .filter { it.content is MessageVideo }
        val combined = (explicit + fromHistory).distinctBy { it.id }
            .filter { query.isBlank() || ((it.content as? MessageVideo)?.video?.fileName?.contains(query, true) == true) }
            .take(limit)
        return tdlSuccess(FoundChatMessages(combined.size, combined.toTypedArray(), 0L))
    }

    override suspend fun searchPublicChats(query: String): TdlResult<Chats> {
        recordedSearchPublicChatsCalls.add(query)
        searchPublicChatsHandler?.let { return it(query) }
        val matched = chatsById.values.filter { it.title.contains(query, ignoreCase = true) }.map { it.id }.toLongArray()
        return tdlSuccess(Chats(matched.size, matched))
    }

    override suspend fun searchPublicChat(username: String): TdlResult<Chat> {
        val clean = username.trim().removePrefix("@").lowercase()
        val found = publicChatsByUsername[clean]
            ?: publicChatsByUsername.entries.firstOrNull { it.key.equals(clean, ignoreCase = true) }?.value
            ?: chatsById.values.firstOrNull { c ->
                val uid = (c.type as? ChatTypePrivate)?.userId ?: return@firstOrNull false
                usersById[uid]?.usernames?.activeUsernames?.any { it.equals(clean, ignoreCase = true) } == true
            }
        return found?.let { tdlSuccess(it) } ?: tdlFailure(400, "USERNAME_NOT_OCCUPIED")
    }

    override suspend fun checkChatInviteLink(inviteLink: String): TdlResult<ChatInviteLinkInfo> {
        val chat = inviteChatsByLink[inviteLink]
        return if (chat != null) {
            tdlSuccess(
                ChatInviteLinkInfo(
                    chatId = chat.id,
                    accessibleFor = 0,
                    type = InviteLinkChatTypeBasicGroup(),
                    title = chat.title,
                    photo = chat.photo,
                    accentColorId = 0,
                    description = "Invite",
                    memberCount = 10,
                    memberUserIds = longArrayOf(),
                    subscriptionInfo = null,
                    createsJoinRequest = false,
                    isPublic = false,
                    verificationStatus = null
                )
            )
        } else {
            tdlFailure(400, "INVITE_HASH_INVALID")
        }
    }

    override suspend fun joinChatByInviteLink(inviteLink: String): TdlResult<ChatJoinResult> {
        val chat = inviteChatsByLink[inviteLink] ?: return tdlFailure(400, "INVITE_HASH_INVALID")
        chatsById[chat.id] = chat
        return tdlSuccess(ChatJoinResultSuccess(chat.id))
    }

    override suspend fun getInternalLinkType(link: String): TdlResult<InternalLinkType> {
        val custom = internalLinksByUrl[link]
        if (custom != null) return tdlSuccess(custom)
        val clean = link.trim()
        val domainHost = clean.removePrefix("https://").removePrefix("http://")
        val pathUsername = when {
            domainHost.startsWith("t.me/", ignoreCase = true) ->
                domainHost.removePrefix("t.me/").substringBefore("?").substringBefore("/")
            domainHost.startsWith("telegram.me/", ignoreCase = true) ->
                domainHost.removePrefix("telegram.me/").substringBefore("?").substringBefore("/")
            domainHost.startsWith("telegram.dog/", ignoreCase = true) ->
                domainHost.removePrefix("telegram.dog/").substringBefore("?").substringBefore("/")
            else -> ""
        }.removePrefix("@")
        val validPublic = pathUsername.isNotBlank() &&
            !pathUsername.startsWith("+") &&
            !pathUsername.equals("c", ignoreCase = true) &&
            !pathUsername.equals("joinchat", ignoreCase = true)
        return if (validPublic) {
            tdlSuccess(InternalLinkTypePublicChat(pathUsername, "", false, ""))
        } else {
            tdlFailure(400, "Unsupported link")
        }
    }

    override suspend fun getChatPostedToChatPageStories(chatId: Long, fromStoryId: Int, limit: Int): TdlResult<Stories> {
        val list = postedStoriesByChat[chatId].orEmpty()
        return tdlSuccess(Stories(list.size, list.toTypedArray(), intArrayOf()))
    }

    override suspend fun getChatArchivedStories(chatId: Long, fromStoryId: Int, limit: Int): TdlResult<Stories> {
        val list = archivedStoriesByChat[chatId].orEmpty()
        return tdlSuccess(Stories(list.size, list.toTypedArray(), intArrayOf()))
    }

    override suspend fun toggleStoryIsPostedToChatPage(
        storyPosterChatId: Long,
        storyId: Int,
        isPostedToChatPage: Boolean
    ): TdlResult<Ok> {
        toggledStoryPosts.add(Triple(storyPosterChatId, storyId, isPostedToChatPage))
        val posted = postedStoriesByChat.getOrPut(storyPosterChatId) { mutableListOf() }
        val archived = archivedStoriesByChat.getOrPut(storyPosterChatId) { mutableListOf() }
        if (isPostedToChatPage) {
            val idx = archived.indexOfFirst { it.id == storyId }
            if (idx >= 0) {
                val moved = archived.removeAt(idx).copyStoryPosted(true)
                posted.add(0, moved)
            }
        } else {
            val idx = posted.indexOfFirst { it.id == storyId }
            if (idx >= 0) {
                val moved = posted.removeAt(idx).copyStoryPosted(false)
                archived.add(0, moved)
            }
        }
        return tdlSuccess(Ok())
    }

    override suspend fun loadActiveStories(list: StoryList): TdlResult<Ok> {
        loadActiveStoriesCalls++
        loadActiveStoriesHandler?.let { return it(list) }
        activeStoriesByChat.values.forEach { _chatActiveStoriesUpdates.tryEmit(UpdateChatActiveStories(it)) }
        return tdlFailure(404, "No more active stories")
    }

    override suspend fun getChatActiveStories(chatId: Long): TdlResult<ChatActiveStories> =
        activeStoriesByChat[chatId]?.let { tdlSuccess(it) } ?: tdlFailure(404, "No active stories")

    override suspend fun getStory(storyPosterChatId: Long, storyId: Int, onlyLocal: Boolean): TdlResult<Story> =
        storyResultProvider?.invoke(storyPosterChatId, storyId)
            ?: storiesByKey[storyPosterChatId to storyId]?.let { tdlSuccess(it) }
            ?: postedStoriesByChat[storyPosterChatId]?.firstOrNull { it.id == storyId }?.let { tdlSuccess(it) }
            ?: tdlFailure(404, "Story not found")

    override suspend fun openStory(storyPosterChatId: Long, storyId: Int): TdlResult<Ok> {
        openedStories.add(storyPosterChatId to storyId)
        return tdlSuccess(Ok())
    }

    override suspend fun closeStory(storyPosterChatId: Long, storyId: Int): TdlResult<Ok> {
        closedStories.add(storyPosterChatId to storyId)
        return tdlSuccess(Ok())
    }

    override suspend fun sendMessage(chatId: Long, replyToMessageId: Long?, content: InputMessageContent): TdlResult<Message> {
        sentPayloads.add(Triple(chatId, replyToMessageId, content))
        return nextSentMessageProvider(chatId, replyToMessageId, content)
    }

    override suspend fun sendMessageWithOptions(
        chatId: Long,
        replyToMessageId: Long?,
        options: MessageSendOptions?,
        content: InputMessageContent
    ): TdlResult<Message> {
        scheduledPayloads.add(Triple(chatId, options, content))
        return sendMessage(chatId, replyToMessageId, content)
    }

    override suspend fun sendBotStartMessage(botUserId: Long, chatId: Long, parameter: String): TdlResult<Message> {
        sendBotStartCalls.add(Triple(botUserId, chatId, parameter))
        return tdlSuccess(
            TdLibTestFactories.makeMessage(
                id = 9100L + sendBotStartCalls.size,
                chatId = chatId,
                senderUserId = meUser.id,
                isOutgoing = true,
                text = if (parameter.isBlank()) "/start" else "/start $parameter"
            )
        )
    }

    override suspend fun getCallbackQueryAnswer(
        chatId: Long,
        messageId: Long,
        payload: CallbackQueryPayload
    ): TdlResult<CallbackQueryAnswer> {
        callbackQueries.add(Triple(chatId, messageId, payload))
        return tdlSuccess(nextCallbackAnswer)
    }

    override suspend fun openWebApp(chatId: Long, botUserId: Long, url: String): TdlResult<WebAppInfo> {
        openedWebApps.add(Triple(chatId, botUserId, url))
        return tdlSuccess(nextWebAppInfo)
    }

    override suspend fun getMainWebApp(chatId: Long, botUserId: Long, startParameter: String): TdlResult<MainWebApp> {
        openedMainWebApps.add(Triple(chatId, botUserId, startParameter))
        return nextMainWebAppResult ?: tdlSuccess(nextMainWebApp)
    }

    override suspend fun getWebAppLinkUrl(
        chatId: Long,
        botUserId: Long,
        webAppShortName: String,
        startParameter: String
    ): TdlResult<WebAppUrl> {
        requestedWebAppLinks.add(Triple(botUserId, webAppShortName, startParameter))
        return nextWebAppLinkUrlResult
    }

    override suspend fun getWebAppUrl(botUserId: Long, url: String): TdlResult<WebAppUrl> =
        nextWebAppUrlResult

    override suspend fun closeWebApp(webAppLaunchId: Long): TdlResult<Ok> {
        closedWebAppIds.add(webAppLaunchId)
        return tdlSuccess(Ok())
    }

    override suspend fun setPollAnswer(chatId: Long, messageId: Long, optionIds: IntArray): TdlResult<Ok> {
        pollVotes.add(Triple(chatId, messageId, optionIds.toList()))
        return tdlSuccess(Ok())
    }

    override suspend fun translateText(text: FormattedText, toLanguageCode: String): TdlResult<FormattedText> =
        tdlSuccess(FormattedText("$translatedPrefix ($toLanguageCode): ${text.text}", emptyArray()))

    override suspend fun editMessageText(chatId: Long, messageId: Long, text: String): TdlResult<Message> {
        return tdlSuccess(
            TdLibTestFactories.makeMessage(
                id = messageId,
                chatId = chatId,
                senderUserId = meUser.id,
                isOutgoing = true,
                text = text
            )
        )
    }

    override suspend fun deleteMessages(chatId: Long, messageIds: LongArray, revoke: Boolean): TdlResult<Ok> {
        deletedMessagesCalls.add(chatId to messageIds.toList())
        return tdlSuccess(Ok())
    }

    override suspend fun addMessageReaction(chatId: Long, messageId: Long, emoji: String): TdlResult<Ok> {
        reactionAdditions.add(Triple(chatId, messageId, emoji))
        return tdlSuccess(Ok())
    }

    override suspend fun removeMessageReaction(chatId: Long, messageId: Long, emoji: String): TdlResult<Ok> =
        tdlSuccess(Ok())

    override suspend fun pinChatMessage(chatId: Long, messageId: Long): TdlResult<Ok> {
        pinnedCalls.add(chatId to messageId)
        return tdlSuccess(Ok())
    }

    override suspend fun unpinChatMessage(chatId: Long, messageId: Long): TdlResult<Ok> = tdlSuccess(Ok())

    override suspend fun toggleChatIsPinned(chatList: ChatList, chatId: Long, isPinned: Boolean): TdlResult<Ok> {
        val existing = chatsById[chatId]
        if (existing != null) {
            val newPositions = arrayOf(ChatPosition(chatList, order = chatId, isPinned = isPinned, source = null))
            _chatPositionUpdates.tryEmit(UpdateChatPosition(chatId, newPositions.first()))
        }
        return tdlSuccess(Ok())
    }

    override suspend fun addChatToList(chatId: Long, chatList: ChatList): TdlResult<Ok> {
        if (chatList is ChatListArchive) archivedChatIds.add(chatId) else archivedChatIds.remove(chatId)
        return tdlSuccess(Ok())
    }

    override suspend fun setChatNotificationSettings(chatId: Long, settings: ChatNotificationSettings): TdlResult<Ok> {
        _chatNotifUpdates.tryEmit(UpdateChatNotificationSettings(chatId, settings))
        return tdlSuccess(Ok())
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

    override suspend fun downloadFile(fileId: Int, priority: Int): TdlResult<File> {
        downloadedFileIds.add(fileId)
        downloadPrioritiesRequested.add(fileId to priority)
        return downloadFileProvider?.invoke(fileId) ?: nextDownloadFileResult
    }

    override suspend fun downloadFileWithOffset(
        fileId: Int,
        priority: Int,
        offset: Long,
        limit: Long,
        synchronous: Boolean
    ): TdlResult<File> {
        downloadOffsetsRequested.add(fileId to offset)
        return downloadFile(fileId, priority)
    }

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

    override suspend fun getUserFullInfo(userId: Long): TdlResult<UserFullInfo> =
        userFullInfoById[userId]?.let { tdlSuccess(it) } ?: tdlFailure(404, "Not set")

    override suspend fun getContacts(): TdlResult<Users> =
        tdlSuccess(Users(contactsUserIds.size, contactsUserIds))

    override suspend fun searchContacts(query: String, limit: Int): TdlResult<Users> {
        val matched = contactsUserIds.filter { uid ->
            val u = usersById[uid] ?: return@filter false
            u.firstName.contains(query, ignoreCase = true) || u.phoneNumber.contains(query, ignoreCase = true)
        }.toLongArray()
        return tdlSuccess(Users(matched.size, matched))
    }

    override suspend fun searchUserByPhoneNumber(phoneNumber: String): TdlResult<User> {
        val digits = phoneNumber.filter { it.isDigit() }
        val user = usersById.values.firstOrNull {
            digits.isNotEmpty() && it.phoneNumber.filter { c -> c.isDigit() } == digits
        }
        return user?.let { tdlSuccess(it) } ?: tdlFailure(404, "Phone number not found")
    }

    override suspend fun addContact(
        userId: Long,
        firstName: String,
        lastName: String,
        phoneNumber: String,
        sharePhoneNumber: Boolean
    ): TdlResult<Ok> {
        addedContactCalls.add(Triple(userId, firstName, lastName))
        if (!contactsUserIds.contains(userId)) {
            contactsUserIds = contactsUserIds + userId
        }
        usersById[userId]?.let { existing ->
            val updated = TdLibTestFactories.makeUser(
                id = existing.id,
                firstName = firstName.ifBlank { existing.firstName },
                lastName = lastName,
                username = existing.usernames?.activeUsernames?.firstOrNull(),
                phone = phoneNumber.ifBlank { existing.phoneNumber },
                status = existing.status,
                profilePhoto = existing.profilePhoto
            )
            usersById[userId] = updated
            _userUpdates.tryEmit(UpdateUser(updated))
        }
        return tdlSuccess(Ok())
    }

    override suspend fun importContact(
        phoneNumber: String,
        firstName: String,
        lastName: String
    ): TdlResult<dev.g000sha256.tdl.dto.ImportedContacts> {
        importedContactCalls.add(Triple(phoneNumber, firstName, lastName))
        val cleanDigits = phoneNumber.filter { it.isDigit() }
        val existing = usersById.values.firstOrNull {
            cleanDigits.isNotEmpty() && it.phoneNumber.filter { c -> c.isDigit() } == cleanDigits
        }
        val uid = existing?.id ?: (900_000L + usersById.size + 1)
        val user = TdLibTestFactories.makeUser(
            id = uid,
            firstName = firstName.ifBlank { "New Contact" },
            lastName = lastName,
            username = existing?.usernames?.activeUsernames?.firstOrNull(),
            phone = cleanDigits
        )
        usersById[uid] = user
        if (!contactsUserIds.contains(uid)) {
            contactsUserIds = contactsUserIds + uid
        }
        _userUpdates.tryEmit(UpdateUser(user))
        return tdlSuccess(dev.g000sha256.tdl.dto.ImportedContacts(longArrayOf(uid), intArrayOf(1)))
    }

    override suspend fun removeContacts(userIds: LongArray): TdlResult<Ok> {
        val removeSet = userIds.toSet()
        removedContactIds.addAll(removeSet)
        contactsUserIds = contactsUserIds.filterNot { it in removeSet }.toLongArray()
        for (uid in removeSet) {
            usersById[uid]?.let { existing ->
                val nonContact = User(
                    id = existing.id,
                    firstName = existing.firstName,
                    lastName = existing.lastName,
                    usernames = existing.usernames,
                    phoneNumber = existing.phoneNumber,
                    status = existing.status,
                    profilePhoto = existing.profilePhoto,
                    accentColorId = existing.accentColorId,
                    backgroundCustomEmojiId = existing.backgroundCustomEmojiId,
                    upgradedGiftColors = existing.upgradedGiftColors,
                    profileAccentColorId = existing.profileAccentColorId,
                    profileBackgroundCustomEmojiId = existing.profileBackgroundCustomEmojiId,
                    emojiStatus = existing.emojiStatus,
                    isContact = false,
                    isMutualContact = false,
                    isCloseFriend = existing.isCloseFriend,
                    verificationStatus = existing.verificationStatus,
                    isPremium = existing.isPremium,
                    isSupport = existing.isSupport,
                    restrictionInfo = existing.restrictionInfo,
                    activeStoryState = existing.activeStoryState,
                    restrictsNewChats = existing.restrictsNewChats,
                    paidMessageStarCount = existing.paidMessageStarCount,
                    haveAccess = existing.haveAccess,
                    type = existing.type,
                    languageCode = existing.languageCode,
                    addedToAttachmentMenu = existing.addedToAttachmentMenu
                )
                usersById[uid] = nonContact
                _userUpdates.tryEmit(UpdateUser(nonContact))
            }
        }
        return tdlSuccess(Ok())
    }

    override suspend fun createPrivateChat(userId: Long): TdlResult<Chat> {
        val existing = chatsById.values.firstOrNull { (it.type as? ChatTypePrivate)?.userId == userId }
        if (existing != null) return tdlSuccess(existing)
        val created = TdLibTestFactories.makeChat(
            id = userId + 100_000L,
            title = usersById[userId]?.firstName ?: "Private Chat",
            privateUserId = userId
        )
        chatsById[created.id] = created
        return tdlSuccess(created)
    }

    override suspend fun createNewSecretChat(userId: Long): TdlResult<Chat> {
        val chat = TdLibTestFactories.makeChat(
            id = userId + 900_000L,
            title = usersById[userId]?.firstName ?: "Secret Chat",
            privateUserId = userId
        ).copyTypeSecret(secretChatId = 777, userId = userId)
        chatsById[chat.id] = chat
        return tdlSuccess(chat)
    }

    override suspend fun createNewBasicGroupChat(userIds: LongArray, title: String): TdlResult<Chat> {
        val base = TdLibTestFactories.makeChat(
            id = -200_000L - chatsById.size,
            title = title,
            privateUserId = 0L
        )
        val chat = Chat(
            id = base.id,
            type = ChatTypeBasicGroup(100L + chatsById.size),
            title = base.title,
            photo = base.photo,
            accentColorId = base.accentColorId,
            backgroundCustomEmojiId = base.backgroundCustomEmojiId,
            upgradedGiftColors = base.upgradedGiftColors,
            profileAccentColorId = base.profileAccentColorId,
            profileBackgroundCustomEmojiId = base.profileBackgroundCustomEmojiId,
            permissions = base.permissions,
            lastMessage = base.lastMessage,
            positions = base.positions,
            chatLists = base.chatLists,
            messageSenderId = base.messageSenderId,
            blockList = base.blockList,
            hasProtectedContent = base.hasProtectedContent,
            isTranslatable = base.isTranslatable,
            isMarkedAsUnread = base.isMarkedAsUnread,
            viewAsTopics = base.viewAsTopics,
            hasScheduledMessages = base.hasScheduledMessages,
            hasWelcomeMessages = base.hasWelcomeMessages,
            canBeDeletedOnlyForSelf = base.canBeDeletedOnlyForSelf,
            canBeDeletedForAllUsers = base.canBeDeletedForAllUsers,
            canBeReported = base.canBeReported,
            defaultDisableNotification = base.defaultDisableNotification,
            unreadCount = base.unreadCount,
            lastReadInboxMessageId = base.lastReadInboxMessageId,
            lastReadOutboxMessageId = base.lastReadOutboxMessageId,
            unreadMentionCount = base.unreadMentionCount,
            unreadReactionCount = base.unreadReactionCount,
            unreadPollVoteCount = base.unreadPollVoteCount,
            notificationSettings = base.notificationSettings,
            availableReactions = base.availableReactions,
            messageAutoDeleteTime = base.messageAutoDeleteTime,
            emojiStatus = base.emojiStatus,
            background = base.background,
            theme = base.theme,
            actionBar = base.actionBar,
            businessBotManageBar = base.businessBotManageBar,
            videoChat = base.videoChat,
            pendingJoinRequests = base.pendingJoinRequests,
            replyMarkupMessageId = base.replyMarkupMessageId,
            draftMessage = base.draftMessage,
            clientData = base.clientData
        )
        chatsById[chat.id] = chat
        return tdlSuccess(chat)
    }

    override suspend fun createNewSupergroupChat(title: String, isChannel: Boolean, description: String): TdlResult<Chat> {
        val base = TdLibTestFactories.makeChat(
            id = -100_000_000L - chatsById.size,
            title = title,
            privateUserId = 0L
        )
        val chat = Chat(
            id = base.id,
            type = ChatTypeSupergroup(200L + chatsById.size, isChannel),
            title = base.title,
            photo = base.photo,
            accentColorId = base.accentColorId,
            backgroundCustomEmojiId = base.backgroundCustomEmojiId,
            upgradedGiftColors = base.upgradedGiftColors,
            profileAccentColorId = base.profileAccentColorId,
            profileBackgroundCustomEmojiId = base.profileBackgroundCustomEmojiId,
            permissions = base.permissions,
            lastMessage = base.lastMessage,
            positions = base.positions,
            chatLists = base.chatLists,
            messageSenderId = base.messageSenderId,
            blockList = base.blockList,
            hasProtectedContent = base.hasProtectedContent,
            isTranslatable = base.isTranslatable,
            isMarkedAsUnread = base.isMarkedAsUnread,
            viewAsTopics = base.viewAsTopics,
            hasScheduledMessages = base.hasScheduledMessages,
            hasWelcomeMessages = base.hasWelcomeMessages,
            canBeDeletedOnlyForSelf = base.canBeDeletedOnlyForSelf,
            canBeDeletedForAllUsers = base.canBeDeletedForAllUsers,
            canBeReported = base.canBeReported,
            defaultDisableNotification = base.defaultDisableNotification,
            unreadCount = base.unreadCount,
            lastReadInboxMessageId = base.lastReadInboxMessageId,
            lastReadOutboxMessageId = base.lastReadOutboxMessageId,
            unreadMentionCount = base.unreadMentionCount,
            unreadReactionCount = base.unreadReactionCount,
            unreadPollVoteCount = base.unreadPollVoteCount,
            notificationSettings = base.notificationSettings,
            availableReactions = base.availableReactions,
            messageAutoDeleteTime = base.messageAutoDeleteTime,
            emojiStatus = base.emojiStatus,
            background = base.background,
            theme = base.theme,
            actionBar = base.actionBar,
            businessBotManageBar = base.businessBotManageBar,
            videoChat = base.videoChat,
            pendingJoinRequests = base.pendingJoinRequests,
            replyMarkupMessageId = base.replyMarkupMessageId,
            draftMessage = base.draftMessage,
            clientData = base.clientData
        )
        chatsById[chat.id] = chat
        return tdlSuccess(chat)
    }

    override suspend fun toggleChatIsMarkedAsUnread(chatId: Long, isMarkedAsUnread: Boolean): TdlResult<Ok> {
        val existing = chatsById[chatId]
        if (existing != null) {
            chatsById[chatId] = Chat(
                id = existing.id,
                type = existing.type,
                title = existing.title,
                photo = existing.photo,
                accentColorId = existing.accentColorId,
                backgroundCustomEmojiId = existing.backgroundCustomEmojiId,
                upgradedGiftColors = existing.upgradedGiftColors,
                profileAccentColorId = existing.profileAccentColorId,
                profileBackgroundCustomEmojiId = existing.profileBackgroundCustomEmojiId,
                permissions = existing.permissions,
                lastMessage = existing.lastMessage,
                positions = existing.positions,
                chatLists = existing.chatLists,
                messageSenderId = existing.messageSenderId,
                blockList = existing.blockList,
                hasProtectedContent = existing.hasProtectedContent,
                isTranslatable = existing.isTranslatable,
                isMarkedAsUnread = isMarkedAsUnread,
                viewAsTopics = existing.viewAsTopics,
                hasScheduledMessages = existing.hasScheduledMessages,
                hasWelcomeMessages = existing.hasWelcomeMessages,
                canBeDeletedOnlyForSelf = existing.canBeDeletedOnlyForSelf,
                canBeDeletedForAllUsers = existing.canBeDeletedForAllUsers,
                canBeReported = existing.canBeReported,
                defaultDisableNotification = existing.defaultDisableNotification,
                unreadCount = if (isMarkedAsUnread) maxOf(1, existing.unreadCount) else 0,
                lastReadInboxMessageId = existing.lastReadInboxMessageId,
                lastReadOutboxMessageId = existing.lastReadOutboxMessageId,
                unreadMentionCount = existing.unreadMentionCount,
                unreadReactionCount = existing.unreadReactionCount,
                unreadPollVoteCount = existing.unreadPollVoteCount,
                notificationSettings = existing.notificationSettings,
                availableReactions = existing.availableReactions,
                messageAutoDeleteTime = existing.messageAutoDeleteTime,
                emojiStatus = existing.emojiStatus,
                background = existing.background,
                theme = existing.theme,
                actionBar = existing.actionBar,
                businessBotManageBar = existing.businessBotManageBar,
                videoChat = existing.videoChat,
                pendingJoinRequests = existing.pendingJoinRequests,
                replyMarkupMessageId = existing.replyMarkupMessageId,
                draftMessage = existing.draftMessage,
                clientData = existing.clientData
            )
        }
        return tdlSuccess(Ok())
    }

    override suspend fun leaveChat(chatId: Long): TdlResult<Ok> {
        chatsById.remove(chatId)
        return tdlSuccess(Ok())
    }

    override suspend fun closeSecretChat(secretChatId: Int): TdlResult<Ok> = tdlSuccess(Ok())

    override suspend fun openChat(chatId: Long): TdlResult<Ok> = tdlSuccess(Ok())

    override suspend fun closeChat(chatId: Long): TdlResult<Ok> = tdlSuccess(Ok())

    override suspend fun viewMessages(chatId: Long, messageIds: LongArray): TdlResult<Ok> {
        viewMessagesCalls.add(chatId to messageIds.toList())
        return tdlSuccess(Ok())
    }

    override suspend fun getBasicGroup(basicGroupId: Long): TdlResult<BasicGroup> =
        tdlFailure(404, "No basic group")

    override suspend fun getBasicGroupFullInfo(basicGroupId: Long): TdlResult<BasicGroupFullInfo> =
        tdlFailure(404, "No basic group")

    override suspend fun getSupergroup(supergroupId: Long): TdlResult<Supergroup> =
        tdlFailure(404, "No supergroup")

    override suspend fun getSupergroupFullInfo(supergroupId: Long): TdlResult<SupergroupFullInfo> =
        tdlFailure(404, "No supergroup")

    override suspend fun getSupergroupMembers(supergroupId: Long, offset: Int, limit: Int): TdlResult<ChatMembers> =
        tdlSuccess(ChatMembers(0, emptyArray()))

    override suspend fun setChatTitle(chatId: Long, title: String): TdlResult<Ok> = tdlSuccess(Ok())

    override suspend fun setChatDescription(chatId: Long, description: String): TdlResult<Ok> = tdlSuccess(Ok())

    override suspend fun setChatMemberStatus(chatId: Long, userId: Long, status: ChatMemberStatus): TdlResult<Ok> {
        chatMemberStatusUpdates.add(Triple(chatId, userId, status))
        return tdlSuccess(Ok())
    }

    override suspend fun getBlockedMessageSenders(offset: Int, limit: Int): TdlResult<MessageSenders> {
        val senders: Array<MessageSender> = blockedUserIds.map { MessageSenderUser(it) }.toTypedArray()
        return tdlSuccess(MessageSenders(senders.size, senders))
    }

    override suspend fun setUserBlocked(userId: Long, blocked: Boolean): TdlResult<Ok> {
        if (blocked) blockedUserIds.add(userId) else blockedUserIds.remove(userId)
        return tdlSuccess(Ok())
    }

    override suspend fun getActiveSessions(): TdlResult<Sessions> =
        tdlSuccess(Sessions(fakeSessions.toTypedArray(), 7))

    override suspend fun terminateSession(sessionId: Long): TdlResult<Ok> {
        terminatedSessionIds.add(sessionId)
        fakeSessions = fakeSessions.filterNot { it.id == sessionId }
        return tdlSuccess(Ok())
    }

    override suspend fun getUserPrivacySettingRules(setting: UserPrivacySetting): TdlResult<UserPrivacySettingRules> {
        val key = setting::class.simpleName ?: "default"
        val rules = privacyRules[key] ?: UserPrivacySettingRules(arrayOf(UserPrivacySettingRuleAllowContacts()))
        return tdlSuccess(rules)
    }

    override suspend fun setUserPrivacySettingRules(setting: UserPrivacySetting, rules: UserPrivacySettingRules): TdlResult<Ok> {
        val key = setting::class.simpleName ?: "default"
        privacyRules[key] = rules
        return tdlSuccess(Ok())
    }

    override suspend fun getStorageStatisticsFast(): TdlResult<StorageStatisticsFast> =
        tdlSuccess(fakeStorageStats)

    override suspend fun optimizeStorage(): TdlResult<StorageStatistics> {
        fakeStorageStats = StorageStatisticsFast(
            filesSize = 200_000L,
            fileCount = 2,
            databaseSize = 800_000L,
            languagePackDatabaseSize = 10_000L,
            logSize = 0L
        )
        return tdlSuccess(StorageStatistics(200_000L, 2, emptyArray()))
    }

    override suspend fun getScopeNotificationSettings(scope: NotificationSettingsScope): TdlResult<ScopeNotificationSettings> =
        tdlSuccess(ScopeNotificationSettings(0, 0L, true, true, false, 0L, true, false, false))

    override suspend fun setScopeNotificationSettings(scope: NotificationSettingsScope, settings: ScopeNotificationSettings): TdlResult<Ok> =
        tdlSuccess(Ok())

    override suspend fun sendChatAction(chatId: Long, action: ChatAction): TdlResult<Ok> {
        sentChatActions.add(chatId to action)
        return tdlSuccess(Ok())
    }

    override suspend fun setChatDraftMessage(chatId: Long, draftMessage: DraftMessage?): TdlResult<Ok> {
        savedDraftsByChat[chatId] = draftMessage
        emitChatDraftMessage(chatId, draftMessage)
        return tdlSuccess(Ok())
    }

    override suspend fun setChatMessageAutoDeleteTime(chatId: Long, messageAutoDeleteTime: Int): TdlResult<Ok> {
        autoDeleteUpdates.add(chatId to messageAutoDeleteTime)
        emitChatAutoDeleteTime(chatId, messageAutoDeleteTime)
        return tdlSuccess(Ok())
    }

    override suspend fun getInstalledStickerSets(): TdlResult<StickerSets> {
        val infos = fakeStickerSets.values.map { set ->
            StickerSetInfo(
                id = set.id,
                title = set.title,
                name = set.name,
                thumbnail = set.thumbnail,
                thumbnailOutline = set.thumbnailOutline,
                isOwned = set.isOwned,
                isInstalled = set.isInstalled,
                isArchived = set.isArchived,
                isOfficial = set.isOfficial,
                stickerType = set.stickerType,
                needsRepainting = set.needsRepainting,
                isAllowedAsChatEmojiStatus = set.isAllowedAsChatEmojiStatus,
                isViewed = set.isViewed,
                size = set.stickers.size,
                covers = set.stickers.take(4).toTypedArray()
            )
        }.toTypedArray()
        return tdlSuccess(StickerSets(infos.size, infos))
    }

    override suspend fun getStickerSet(setId: Long): TdlResult<StickerSet> =
        fakeStickerSets[setId]?.let { tdlSuccess(it) } ?: tdlFailure(404, "Sticker set not found")

    override suspend fun getSavedAnimations(): TdlResult<Animations> =
        tdlSuccess(Animations(fakeSavedAnimations.toTypedArray()))

    override suspend fun createCall(userId: Long, protocol: CallProtocol, isVideo: Boolean): TdlResult<CallId> {
        createdCalls.add(Triple(userId, protocol, isVideo))
        return tdlSuccess(CallId(nextCreatedCallId++))
    }

    override suspend fun acceptCall(callId: Int, protocol: CallProtocol): TdlResult<Ok> {
        acceptedCalls.add(callId to protocol)
        return acceptCallResult ?: tdlSuccess(Ok())
    }

    override suspend fun discardCall(
        callId: Int,
        isDisconnected: Boolean,
        inviteLink: String,
        duration: Int,
        isVideo: Boolean,
        connectionId: Long
    ): TdlResult<Ok> {
        discardedCalls.add(Triple(callId, isDisconnected, duration))
        return tdlSuccess(Ok())
    }

    override suspend fun sendCallSignalingData(callId: Int, data: ByteArray): TdlResult<Ok> {
        sentCallSignalingPackets.add(callId to data)
        return tdlSuccess(Ok())
    }

    override suspend fun sendCallRating(
        call: InputCall,
        rating: Int,
        comment: String,
        problems: Array<CallProblem>
    ): TdlResult<Ok> {
        sentCallRatings.add(Triple(call, rating, comment))
        return tdlSuccess(Ok())
    }

    private fun InputMessageContent.toFallbackMessageContent(): MessageContent = when (this) {
        is dev.g000sha256.tdl.dto.InputMessageText -> MessageText(text = this.text, linkPreview = null, linkPreviewOptions = null)
        is InputMessageSticker -> MessageText(text = FormattedText("Sticker ${this.emoji}", emptyArray()), linkPreview = null, linkPreviewOptions = null)
        is InputMessageAnimation -> MessageText(text = FormattedText("GIF", emptyArray()), linkPreview = null, linkPreviewOptions = null)
        else -> MessageText(text = FormattedText("Media payload", emptyArray()), linkPreview = null, linkPreviewOptions = null)
    }

    private fun Chat.copyTypeSecret(secretChatId: Int, userId: Long): Chat = Chat(
        id = id,
        type = ChatTypeSecret(secretChatId, userId),
        title = title,
        photo = photo,
        accentColorId = accentColorId,
        backgroundCustomEmojiId = backgroundCustomEmojiId,
        upgradedGiftColors = upgradedGiftColors,
        profileAccentColorId = profileAccentColorId,
        profileBackgroundCustomEmojiId = profileBackgroundCustomEmojiId,
        permissions = permissions,
        lastMessage = lastMessage,
        positions = positions,
        chatLists = chatLists,
        messageSenderId = messageSenderId,
        blockList = blockList,
        hasProtectedContent = hasProtectedContent,
        isTranslatable = isTranslatable,
        isMarkedAsUnread = isMarkedAsUnread,
        viewAsTopics = viewAsTopics,
        hasScheduledMessages = hasScheduledMessages,
        hasWelcomeMessages = hasWelcomeMessages,
        canBeDeletedOnlyForSelf = canBeDeletedOnlyForSelf,
        canBeDeletedForAllUsers = canBeDeletedForAllUsers,
        canBeReported = canBeReported,
        defaultDisableNotification = defaultDisableNotification,
        unreadCount = unreadCount,
        lastReadInboxMessageId = lastReadInboxMessageId,
        lastReadOutboxMessageId = lastReadOutboxMessageId,
        unreadMentionCount = unreadMentionCount,
        unreadReactionCount = unreadReactionCount,
        unreadPollVoteCount = unreadPollVoteCount,
        notificationSettings = notificationSettings,
        availableReactions = availableReactions,
        messageAutoDeleteTime = messageAutoDeleteTime,
        emojiStatus = emojiStatus,
        background = background,
        theme = theme,
        actionBar = actionBar,
        businessBotManageBar = businessBotManageBar,
        videoChat = videoChat,
        pendingJoinRequests = pendingJoinRequests,
        replyMarkupMessageId = replyMarkupMessageId,
        draftMessage = draftMessage,
        clientData = clientData
    )

    private fun Story.copyStoryPosted(posted: Boolean): Story = Story(
        id = id,
        posterChatId = posterChatId,
        posterId = posterId,
        date = date,
        isBeingPosted = isBeingPosted,
        isBeingEdited = isBeingEdited,
        isEdited = isEdited,
        isPostedToChatPage = posted,
        isVisibleOnlyForSelf = isVisibleOnlyForSelf,
        canBeAddedToAlbum = canBeAddedToAlbum,
        canBeDeleted = canBeDeleted,
        canBeEdited = canBeEdited,
        canBeForwarded = canBeForwarded,
        canBeReplied = canBeReplied,
        canSetPrivacySettings = canSetPrivacySettings,
        canToggleIsPostedToChatPage = canToggleIsPostedToChatPage,
        canGetStatistics = canGetStatistics,
        canGetInteractions = canGetInteractions,
        hasExpiredViewers = hasExpiredViewers,
        repostInfo = repostInfo,
        interactionInfo = interactionInfo,
        chosenReactionType = chosenReactionType,
        privacySettings = privacySettings,
        content = content,
        areas = areas,
        caption = caption,
        music = music,
        albumIds = albumIds
    )
}

internal object TdLibTestFactories {
    fun makeUser(
        id: Long,
        firstName: String,
        lastName: String = "",
        username: String? = null,
        phone: String = "8801700000000",
        status: UserStatus = UserStatusOnline(expires = Int.MAX_VALUE),
        profilePhoto: dev.g000sha256.tdl.dto.ProfilePhoto? = null
    ): User = User(
        id = id,
        firstName = firstName,
        lastName = lastName,
        usernames = username?.let { Usernames(arrayOf(it), emptyArray(), it, emptyArray(), "") },
        phoneNumber = phone,
        status = status,
        profilePhoto = profilePhoto,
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

    fun makeProfilePhoto(
        id: Long,
        smallFile: File,
        bigFile: File = smallFile
    ): dev.g000sha256.tdl.dto.ProfilePhoto = dev.g000sha256.tdl.dto.ProfilePhoto(
        id = id,
        small = smallFile,
        big = bigFile,
        minithumbnail = null,
        hasAnimation = false,
        isPersonal = false
    )

    fun makeChatPhoto(
        smallFile: File,
        bigFile: File = smallFile
    ): dev.g000sha256.tdl.dto.ChatPhotoInfo = dev.g000sha256.tdl.dto.ChatPhotoInfo(
        small = smallFile,
        big = bigFile,
        minithumbnail = null,
        hasAnimation = false,
        isPersonal = false
    )

    fun makeChat(
        id: Long,
        title: String,
        privateUserId: Long = 200L,
        unreadCount: Int = 0,
        lastReadOutboxId: Long = 0L,
        lastMessage: Message? = null,
        photo: dev.g000sha256.tdl.dto.ChatPhotoInfo? = null,
        chatType: dev.g000sha256.tdl.dto.ChatType = ChatTypePrivate(privateUserId),
        muteFor: Int = 0
    ): Chat = Chat(
        id = id,
        type = chatType,
        title = title,
        photo = photo,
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
        notificationSettings = ChatNotificationSettings(muteFor == 0, muteFor, true, 0L, true, true, true, false, true, 0L, true, true, true, false, true, false),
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

    fun makeBotUser(
        id: Long,
        firstName: String,
        username: String
    ): User = makeUser(
        id = id,
        firstName = firstName,
        username = username,
        phone = ""
    ).let { u ->
        User(
            id = u.id,
            firstName = u.firstName,
            lastName = u.lastName,
            usernames = u.usernames,
            phoneNumber = u.phoneNumber,
            status = u.status,
            profilePhoto = u.profilePhoto,
            accentColorId = u.accentColorId,
            backgroundCustomEmojiId = u.backgroundCustomEmojiId,
            upgradedGiftColors = u.upgradedGiftColors,
            profileAccentColorId = u.profileAccentColorId,
            profileBackgroundCustomEmojiId = u.profileBackgroundCustomEmojiId,
            emojiStatus = u.emojiStatus,
            isContact = false,
            isMutualContact = false,
            isCloseFriend = false,
            verificationStatus = null,
            isPremium = false,
            isSupport = false,
            restrictionInfo = null,
            activeStoryState = null,
            restrictsNewChats = false,
            paidMessageStarCount = 0L,
            haveAccess = true,
            type = UserTypeBot(
                canBeEdited = false,
                canJoinGroups = true,
                canReadAllGroupMessages = false,
                hasMainWebApp = true,
                hasTopics = false,
                hasTopicSidebar = false,
                allowsUsersToCreateTopics = false,
                canManageBots = false,
                isInline = true,
                inlineQueryPlaceholder = "Search...",
                supportsGuestQueries = false,
                isGuard = false,
                needLocation = false,
                canConnectToBusiness = false,
                canBeAddedToAttachmentMenu = false,
                activeUserCount = 100
            ),
            languageCode = "en",
            addedToAttachmentMenu = false
        )
    }

    fun makeMessage(
        id: Long,
        chatId: Long,
        senderUserId: Long,
        isOutgoing: Boolean,
        text: String = "Hello",
        sendingState: MessageSendingState? = null,
        content: MessageContent = MessageText(FormattedText(text, emptyArray()), null, null),
        forwardOriginUserId: Long? = null,
        replyMarkup: ReplyMarkup? = null,
        date: Int = 1_735_000_000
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
        date = date,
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
        replyMarkup = replyMarkup,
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

    fun makeVideoMessage(
        id: Long,
        chatId: Long,
        senderUserId: Long = 200L,
        file: File,
        fileName: String = "channel_clip.mp4",
        durationSec: Int = 95,
        width: Int = 1920,
        height: Int = 1080,
        supportsStreaming: Boolean = true,
        canBeSaved: Boolean = true,
        caption: String = "Channel clip"
    ): Message = makeMessage(
        id = id,
        chatId = chatId,
        senderUserId = senderUserId,
        isOutgoing = false,
        content = MessageVideo(
            video = Video(
                duration = durationSec,
                width = width,
                height = height,
                fileName = fileName,
                mimeType = "video/mp4",
                hasStickers = false,
                supportsStreaming = supportsStreaming,
                minithumbnail = null,
                thumbnail = null,
                video = file
            ),
            alternativeVideos = emptyArray(),
            storyboards = emptyArray(),
            cover = null,
            startTimestamp = 0,
            caption = FormattedText(caption, emptyArray()),
            showCaptionAboveMedia = false,
            hasSpoiler = false,
            isSecret = false
        )
    ).let { m ->
        Message(
            id = m.id,
            senderId = m.senderId,
            receiverId = m.receiverId,
            chatId = m.chatId,
            sendingState = m.sendingState,
            schedulingState = m.schedulingState,
            isOutgoing = m.isOutgoing,
            isPinned = m.isPinned,
            isFromOffline = m.isFromOffline,
            canBeSaved = canBeSaved,
            hasTimestampedMedia = m.hasTimestampedMedia,
            isChannelPost = true,
            isPaidStarSuggestedPost = m.isPaidStarSuggestedPost,
            isPaidGramSuggestedPost = m.isPaidGramSuggestedPost,
            containsUnreadMention = m.containsUnreadMention,
            containsUnreadPollVotes = m.containsUnreadPollVotes,
            date = m.date,
            editDate = m.editDate,
            forwardInfo = m.forwardInfo,
            importInfo = m.importInfo,
            interactionInfo = m.interactionInfo,
            unreadReactions = m.unreadReactions,
            factCheck = m.factCheck,
            suggestedPostInfo = m.suggestedPostInfo,
            replyTo = m.replyTo,
            topicId = m.topicId,
            selfDestructType = m.selfDestructType,
            selfDestructIn = m.selfDestructIn,
            autoDeleteIn = m.autoDeleteIn,
            viaBotUserId = m.viaBotUserId,
            guestBotCallerId = m.guestBotCallerId,
            senderBusinessBotUserId = m.senderBusinessBotUserId,
            senderBoostCount = m.senderBoostCount,
            senderTag = m.senderTag,
            paidMessageStarCount = m.paidMessageStarCount,
            authorSignature = m.authorSignature,
            mediaAlbumId = m.mediaAlbumId,
            effectId = m.effectId,
            restrictionInfo = m.restrictionInfo,
            summaryLanguageCode = m.summaryLanguageCode,
            content = m.content,
            ephemeralContent = m.ephemeralContent,
            replyMarkup = m.replyMarkup,
            ephemeralMessageId = m.ephemeralMessageId,
            chatInstance = m.chatInstance
        )
    }

    fun makeVideoStory(
        id: Int,
        posterChatId: Long,
        videoFile: File,
        durationSec: Double = 14.0,
        caption: String = "Active video story"
    ): Story = Story(
        id = id,
        posterChatId = posterChatId,
        posterId = MessageSenderUser(posterChatId),
        date = 1_735_000_000,
        isBeingPosted = false,
        isBeingEdited = false,
        isEdited = false,
        isPostedToChatPage = false,
        isVisibleOnlyForSelf = false,
        canBeAddedToAlbum = false,
        canBeDeleted = false,
        canBeEdited = false,
        canBeForwarded = true,
        canBeReplied = true,
        canSetPrivacySettings = false,
        canToggleIsPostedToChatPage = false,
        canGetStatistics = false,
        canGetInteractions = false,
        hasExpiredViewers = false,
        repostInfo = null,
        interactionInfo = null,
        chosenReactionType = null,
        privacySettings = StoryPrivacySettingsEveryone(longArrayOf()),
        content = StoryContentVideo(
            video = StoryVideo(
                duration = durationSec,
                width = 1080,
                height = 1920,
                hasStickers = false,
                isAnimation = false,
                minithumbnail = null,
                thumbnail = null,
                preloadPrefixSize = 1024,
                coverFrameTimestamp = 0.0,
                video = videoFile
            ),
            alternativeVideo = null
        ),
        areas = emptyArray(),
        caption = FormattedText(caption, emptyArray()),
        music = null,
        albumIds = intArrayOf()
    )

    fun makeUnsupportedStory(
        id: Int,
        posterChatId: Long,
        caption: String = "Unsupported story"
    ): Story = Story(
        id = id,
        posterChatId = posterChatId,
        posterId = MessageSenderUser(posterChatId),
        date = 1_735_000_000,
        isBeingPosted = false,
        isBeingEdited = false,
        isEdited = false,
        isPostedToChatPage = false,
        isVisibleOnlyForSelf = false,
        canBeAddedToAlbum = false,
        canBeDeleted = false,
        canBeEdited = false,
        canBeForwarded = false,
        canBeReplied = false,
        canSetPrivacySettings = false,
        canToggleIsPostedToChatPage = false,
        canGetStatistics = false,
        canGetInteractions = false,
        hasExpiredViewers = false,
        repostInfo = null,
        interactionInfo = null,
        chosenReactionType = null,
        privacySettings = StoryPrivacySettingsEveryone(longArrayOf()),
        content = StoryContentUnsupported(),
        areas = emptyArray(),
        caption = FormattedText(caption, emptyArray()),
        music = null,
        albumIds = intArrayOf()
    )

    fun makeChatActiveStories(
        chatId: Long,
        storyIds: List<Int>,
        maxReadStoryId: Int = 0,
        list: StoryList = StoryListMain()
    ): ChatActiveStories = ChatActiveStories(
        chatId = chatId,
        list = list,
        order = chatId,
        canBeArchived = false,
        maxReadStoryId = maxReadStoryId,
        stories = storyIds.mapIndexed { idx, sid ->
            StoryInfo(storyId = sid, date = 1_735_000_000 + idx, isForCloseFriends = false, isLive = false)
        }.toTypedArray()
    )
}
