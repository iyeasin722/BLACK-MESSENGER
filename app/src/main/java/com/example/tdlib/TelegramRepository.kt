package com.example.tdlib

import android.net.Uri
import com.example.core.data.local.NoOpTelegramLocalCacheStore
import com.example.core.data.local.TelegramLocalCacheStore
import com.example.core.data.local.TgAccountCacheEntity
import com.example.core.data.local.TgUserCacheEntity
import com.example.core.security.InMemoryMultiAccountStore
import com.example.core.security.MultiAccountStore
import com.example.core.security.TdLibEncryptionKeyProvider
import com.example.core.model.AttachmentKind
import com.example.core.model.BotChatInfoUi
import com.example.core.model.BotReplyKeyboardUi
import com.example.core.model.ChatSummary
import com.example.core.model.GhostCapturedEvent
import com.example.core.model.GhostEventKind
import com.example.core.model.InlineButtonKind
import com.example.core.model.MessageInlineButtonUi
import com.example.videoplayer.TdLibFileStreamStatus
import com.example.voip.CallAudioOutputRoute
import com.example.voip.NoOpTelegramVoipEngine
import com.example.voip.TelegramVoipEngine
import com.example.voip.VoipConnectionState
import com.example.voip.VoipProtocolConfig
import com.example.voip.VoipRtcServer
import dev.g000sha256.tdl.TdlResult
import dev.g000sha256.tdl.dto.Animation
import dev.g000sha256.tdl.dto.AuthorizationState
import dev.g000sha256.tdl.dto.AuthorizationStateClosed
import dev.g000sha256.tdl.dto.AuthorizationStateClosing
import dev.g000sha256.tdl.dto.AuthorizationStateLoggingOut
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitCode
import dev.g000sha256.tdl.dto.AuthorizationStateWaitEmailAddress
import dev.g000sha256.tdl.dto.AuthorizationStateWaitEmailCode
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPassword
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPhoneNumber
import dev.g000sha256.tdl.dto.AuthorizationStateWaitRegistration
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import dev.g000sha256.tdl.dto.Call
import dev.g000sha256.tdl.dto.CallProtocol
import dev.g000sha256.tdl.dto.CallServerTypeTelegramReflector
import dev.g000sha256.tdl.dto.CallServerTypeWebrtc
import dev.g000sha256.tdl.dto.CallStateDiscarded
import dev.g000sha256.tdl.dto.CallStateError
import dev.g000sha256.tdl.dto.CallStateExchangingKeys
import dev.g000sha256.tdl.dto.CallStateHangingUp
import dev.g000sha256.tdl.dto.CallStatePending
import dev.g000sha256.tdl.dto.CallStateReady
import dev.g000sha256.tdl.dto.CallbackQueryPayloadData
import dev.g000sha256.tdl.dto.Chat
import dev.g000sha256.tdl.dto.ChatActionCancel
import dev.g000sha256.tdl.dto.ChatActionRecordingVoiceNote
import dev.g000sha256.tdl.dto.ChatActionTyping
import dev.g000sha256.tdl.dto.ChatJoinResultRequestSent
import dev.g000sha256.tdl.dto.ChatJoinResultSuccess
import dev.g000sha256.tdl.dto.ChatListArchive
import dev.g000sha256.tdl.dto.ChatListFolder
import dev.g000sha256.tdl.dto.ChatListMain
import dev.g000sha256.tdl.dto.ChatMemberStatusAdministrator
import dev.g000sha256.tdl.dto.ChatMemberStatusCreator
import dev.g000sha256.tdl.dto.ChatMemberStatusMember
import dev.g000sha256.tdl.dto.ChatNotificationSettings
import dev.g000sha256.tdl.dto.ChatPhotoInfo
import dev.g000sha256.tdl.dto.ChatTypeBasicGroup
import dev.g000sha256.tdl.dto.ChatTypePrivate
import dev.g000sha256.tdl.dto.ChatTypeSecret
import dev.g000sha256.tdl.dto.ChatTypeSupergroup
import dev.g000sha256.tdl.dto.DraftMessage
import dev.g000sha256.tdl.dto.DraftMessageContentText
import dev.g000sha256.tdl.dto.File
import dev.g000sha256.tdl.dto.FormattedText
import dev.g000sha256.tdl.dto.InputAnimation
import dev.g000sha256.tdl.dto.InputCallDiscarded
import dev.g000sha256.tdl.dto.InputFileId
import dev.g000sha256.tdl.dto.InputFileLocal
import dev.g000sha256.tdl.dto.InputMessageAnimation
import dev.g000sha256.tdl.dto.InputMessagePoll
import dev.g000sha256.tdl.dto.InputMessageReplyToMessage
import dev.g000sha256.tdl.dto.InputMessageSticker
import dev.g000sha256.tdl.dto.InputMessageText
import dev.g000sha256.tdl.dto.InputMessageVoiceNote
import dev.g000sha256.tdl.dto.InputPollOption
import dev.g000sha256.tdl.dto.InputPollTypeRegular
import dev.g000sha256.tdl.dto.InputSticker
import dev.g000sha256.tdl.dto.InputVoiceNote
import dev.g000sha256.tdl.dto.InternalLinkTypeAttachmentMenuBot
import dev.g000sha256.tdl.dto.InternalLinkTypeBotStart
import dev.g000sha256.tdl.dto.InternalLinkTypeBotStartInGroup
import dev.g000sha256.tdl.dto.InternalLinkTypeChatInvite
import dev.g000sha256.tdl.dto.InternalLinkTypeMainWebApp
import dev.g000sha256.tdl.dto.InternalLinkTypeMessage
import dev.g000sha256.tdl.dto.InternalLinkTypePublicChat
import dev.g000sha256.tdl.dto.InternalLinkTypeUserPhoneNumber
import dev.g000sha256.tdl.dto.InternalLinkTypeWebApp
import dev.g000sha256.tdl.dto.Message
import dev.g000sha256.tdl.dto.MessageInteractionInfo
import dev.g000sha256.tdl.dto.MessagePoll
import dev.g000sha256.tdl.dto.MessageSchedulingStateSendAtDate
import dev.g000sha256.tdl.dto.MessageSendOptions
import dev.g000sha256.tdl.dto.MessageSenderChat
import dev.g000sha256.tdl.dto.MessageSenderUser
import dev.g000sha256.tdl.dto.NotificationSettingsScope
import dev.g000sha256.tdl.dto.NotificationSettingsScopeChannelChats
import dev.g000sha256.tdl.dto.NotificationSettingsScopeGroupChats
import dev.g000sha256.tdl.dto.NotificationSettingsScopePrivateChats
import dev.g000sha256.tdl.dto.ReplyMarkupRemoveKeyboard
import dev.g000sha256.tdl.dto.ReplyMarkupShowKeyboard
import dev.g000sha256.tdl.dto.ChatActiveStories
import dev.g000sha256.tdl.dto.MessageVideo
import dev.g000sha256.tdl.dto.ScopeNotificationSettings
import dev.g000sha256.tdl.dto.SearchMessagesFilter
import dev.g000sha256.tdl.dto.SearchMessagesFilterDocument
import dev.g000sha256.tdl.dto.SearchMessagesFilterPhoto
import dev.g000sha256.tdl.dto.SearchMessagesFilterUrl
import dev.g000sha256.tdl.dto.SearchMessagesFilterVideo
import dev.g000sha256.tdl.dto.SearchMessagesFilterVoiceNote
import dev.g000sha256.tdl.dto.StickerSet
import dev.g000sha256.tdl.dto.Story
import dev.g000sha256.tdl.dto.StoryListMain
import dev.g000sha256.tdl.dto.User
import dev.g000sha256.tdl.dto.UserPrivacySetting
import dev.g000sha256.tdl.dto.UserPrivacySettingAllowChatInvites
import dev.g000sha256.tdl.dto.UserPrivacySettingRuleAllowAll
import dev.g000sha256.tdl.dto.UserPrivacySettingRuleAllowContacts
import dev.g000sha256.tdl.dto.UserPrivacySettingRuleRestrictAll
import dev.g000sha256.tdl.dto.UserPrivacySettingRules
import dev.g000sha256.tdl.dto.UserPrivacySettingShowLinkInForwardedMessages
import dev.g000sha256.tdl.dto.UserPrivacySettingShowPhoneNumber
import dev.g000sha256.tdl.dto.UserPrivacySettingShowProfilePhoto
import dev.g000sha256.tdl.dto.UserPrivacySettingShowStatus
import dev.g000sha256.tdl.dto.UserTypeBot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File as JavaFile
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToLong

sealed interface InlineButtonOutcome {
    data class Banner(val message: String, val isAlert: Boolean = false) : InlineButtonOutcome
    data class OpenUrl(val url: String) : InlineButtonOutcome
    data class OpenWebApp(val launch: TelegramWebAppLaunch) : InlineButtonOutcome
    data class InsertText(val text: String) : InlineButtonOutcome
    data class OpenChat(val chat: ChatSummary) : InlineButtonOutcome
    data class Copied(val text: String) : InlineButtonOutcome
}

data class TelegramIncomingMessageAlert(
    val accountId: String,
    val chatId: Long,
    val messageId: Long,
    val chatTitle: String,
    val senderName: String,
    val previewText: String,
    val isGroup: Boolean,
    val isMuted: Boolean,
    val dateSec: Long
)

sealed interface MessageNotificationClearEvent {
    data class ChatRead(val accountId: String, val chatId: Long) : MessageNotificationClearEvent
    data object ClearAll : MessageNotificationClearEvent
}

@Singleton
class TelegramRepository private constructor(
    private val environment: TdLibEnvironmentProvider,
    private val driverFactory: TdLibSessionDriverFactory,
    private val encryptionKeyProvider: TdLibEncryptionKeyProvider,
    private val accountStore: MultiAccountStore,
    private val mediaStaging: TelegramMediaStaging,
    private val localCacheStore: TelegramLocalCacheStore,
    private val voipEngine: TelegramVoipEngine,
    private val scope: CoroutineScope
) {
    @Inject
    constructor(
        environment: TdLibEnvironmentProvider,
        driverFactory: TdLibSessionDriverFactory,
        encryptionKeyProvider: TdLibEncryptionKeyProvider,
        accountStore: MultiAccountStore,
        mediaStaging: TelegramMediaStaging,
        localCacheStore: TelegramLocalCacheStore,
        voipEngine: TelegramVoipEngine
    ) : this(
        environment = environment,
        driverFactory = driverFactory,
        encryptionKeyProvider = encryptionKeyProvider,
        accountStore = accountStore,
        mediaStaging = mediaStaging,
        localCacheStore = localCacheStore,
        voipEngine = voipEngine,
        scope = CoroutineScope(
            SupervisorJob() + Dispatchers.IO + kotlinx.coroutines.CoroutineExceptionHandler { _, _ -> }
        )
    )

    companion object {
        internal fun createForTest(
            environment: TdLibEnvironmentProvider,
            driverFactory: TdLibSessionDriverFactory,
            encryptionKeyProvider: TdLibEncryptionKeyProvider,
            mediaStaging: TelegramMediaStaging,
            scope: CoroutineScope,
            accountStore: MultiAccountStore = InMemoryMultiAccountStore(encryptionKeyProvider),
            localCacheStore: TelegramLocalCacheStore = NoOpTelegramLocalCacheStore,
            voipEngine: TelegramVoipEngine = NoOpTelegramVoipEngine
        ): TelegramRepository = TelegramRepository(
            environment = environment,
            driverFactory = driverFactory,
            encryptionKeyProvider = encryptionKeyProvider,
            accountStore = accountStore,
            mediaStaging = mediaStaging,
            localCacheStore = localCacheStore,
            voipEngine = voipEngine,
            scope = scope
        )
    }

    private val initMutex = Mutex()
    private val authMutex = Mutex()
    private val transferLock = Any()

    private var activeDriver: TdLibSessionDriver? = null
    private var activeDriverParametersSent: Boolean = false
    private var collectorJobs: List<Job> = emptyList()
    private var restartAfterClose = false
    private var lastSubmittedPhone: String = ""
    private var currentSessionAccountId: String = TdLibEnvironmentProvider.DEFAULT_ACCOUNT_ID
    private var previousAccountBeforePendingAdd: String? = null
    private var pendingRemoveAccountId: String? = null
    @Volatile
    private var meUserId: Long = 0L
    @Volatile
    private var activeOpenChatId: Long? = null
    @Volatile
    private var sessionReadyEpochSec: Long = 0L

    private val rawChats = ConcurrentHashMap<Long, Chat>()
    private val archivedChatIds = ConcurrentHashMap.newKeySet<Long>()
    private val channelCanPostMap = ConcurrentHashMap<Long, Boolean>()
    private val rawUsers = ConcurrentHashMap<Long, User>()
    private val rawMessages = ConcurrentHashMap<Long, ConcurrentHashMap<Long, Message>>()
    private val blockedUserIds = ConcurrentHashMap.newKeySet<Long>()
    private val transferSpeeds = ConcurrentHashMap<Int, SpeedSample>()
    private val stagedPathsByFileId = ConcurrentHashMap<Int, String>()
    private val activeUploadUriKeys = ConcurrentHashMap.newKeySet<String>()
    private val activeDownloadFileIds = ConcurrentHashMap.newKeySet<Int>()
    private val autoDownloadAttemptedIds = ConcurrentHashMap.newKeySet<Int>()
    private val downloadedAvatarPathsByFileId = ConcurrentHashMap<Int, String>()
    private val avatarFileIds = ConcurrentHashMap.newKeySet<Int>()
    private val meAvatarFileIds = ConcurrentHashMap.newKeySet<Int>()
    private val messageIdToTransferFileId = ConcurrentHashMap<Pair<Long, Long>, Int>()
    private val fileIdToMessageKey = ConcurrentHashMap<Int, Pair<Long, Long>>()
    private val typingStatusByChat = ConcurrentHashMap<Long, String>()
    private val typingClearJobs = ConcurrentHashMap<Long, Job>()
    private val cachedRawStickerSets = ConcurrentHashMap<Long, StickerSet>()
    private val cachedRawAnimations = java.util.Collections.synchronizedList(mutableListOf<Animation>())
    private val inboundSignalingLock = Any()
    private val startingOutgoingCall = AtomicBoolean(false)
    private val acceptingCallIds = ConcurrentHashMap.newKeySet<Int>()
    private val startedNativeCallIds = ConcurrentHashMap.newKeySet<Int>()
    private val readyNativeCallIds = mutableSetOf<Int>()
    private val pendingSignalingByCallId = mutableMapOf<Int, MutableList<ByteArray>>()
    private val endedCallIds = LinkedHashSet<Int>()
    private val outboundSignalingChannel = Channel<Pair<Int, ByteArray>>(Channel.UNLIMITED)
    private val callWasVideoMap = ConcurrentHashMap<Int, Boolean>()
    private val voiceOnlyCallIds = ConcurrentHashMap.newKeySet<Int>()
    private val chatActiveStoriesByChatId = ConcurrentHashMap<Long, ChatActiveStories>()
    private val storiesByKey = ConcurrentHashMap<Pair<Long, Int>, Story>()
    private val unavailableStoryKeys = ConcurrentHashMap.newKeySet<Pair<Long, Int>>()
    private val storyDownloadPriorityByFileId = ConcurrentHashMap<Int, Int>()
    private val latestFilesById = ConcurrentHashMap<Int, File>()
    private val callReconnectGraceJobs = ConcurrentHashMap<Int, Job>()
    private val callDiagnosticsJob = java.util.concurrent.atomic.AtomicReference<Job?>(null)

    private val _activeAccountId = MutableStateFlow(TdLibEnvironmentProvider.DEFAULT_ACCOUNT_ID)
    val activeAccountId: StateFlow<String> = _activeAccountId.asStateFlow()

    private val _authState = MutableStateFlow<TdLibAuthState>(TdLibAuthState.Uninitialized)
    val authState: StateFlow<TdLibAuthState> = _authState.asStateFlow()

    private val _connectionState = MutableStateFlow(TdLibConnectionState.UNKNOWN)
    val connectionState: StateFlow<TdLibConnectionState> = _connectionState.asStateFlow()

    private val _environmentReport = MutableStateFlow(buildEnvironmentReport(nativeLoaded = false))
    val environmentReport: StateFlow<TdLibEnvironmentReport> = _environmentReport.asStateFlow()

    private val _callCapabilityStatus = MutableStateFlow(TdLibCallCapabilityStatus())
    val callCapabilityStatus: StateFlow<TdLibCallCapabilityStatus> = _callCapabilityStatus.asStateFlow()

    private val _activeCall = MutableStateFlow<ActiveCallUi?>(null)
    val activeCall: StateFlow<ActiveCallUi?> = _activeCall.asStateFlow()

    private val _chats = MutableStateFlow<List<TdLibChat>>(emptyList())
    val chats: StateFlow<List<TdLibChat>> = _chats.asStateFlow()

    private val _messagesByChat = MutableStateFlow<Map<Long, List<TdLibMessage>>>(emptyMap())
    val messagesByChat: StateFlow<Map<Long, List<TdLibMessage>>> = _messagesByChat.asStateFlow()

    private val _deletedMessageEvents = MutableSharedFlow<Pair<Long, Set<Long>>>(extraBufferCapacity = 32)
    val deletedMessageEvents: SharedFlow<Pair<Long, Set<Long>>> = _deletedMessageEvents.asSharedFlow()

    private val _incomingMessageAlerts = MutableSharedFlow<TelegramIncomingMessageAlert>(extraBufferCapacity = 64)
    val incomingMessageAlerts: SharedFlow<TelegramIncomingMessageAlert> = _incomingMessageAlerts.asSharedFlow()

    private val _messageNotificationClearEvents = MutableSharedFlow<MessageNotificationClearEvent>(extraBufferCapacity = 16)
    val messageNotificationClearEvents: SharedFlow<MessageNotificationClearEvent> = _messageNotificationClearEvents.asSharedFlow()

    private val _contacts = MutableStateFlow<List<TdLibContact>>(emptyList())
    val contacts: StateFlow<List<TdLibContact>> = _contacts.asStateFlow()

    private val _blockedContacts = MutableStateFlow<List<TdLibContact>>(emptyList())
    val blockedContacts: StateFlow<List<TdLibContact>> = _blockedContacts.asStateFlow()

    private val _contactUserIds = MutableStateFlow<Set<Long>>(emptySet())
    val contactUserIds: StateFlow<Set<Long>> = _contactUserIds.asStateFlow()

    private val _blockedUserIdsFlow = MutableStateFlow<Set<Long>>(emptySet())
    val blockedUserIdsFlow: StateFlow<Set<Long>> = _blockedUserIdsFlow.asStateFlow()

    private val _fileTransfers = MutableStateFlow<List<TdLibFileTransfer>>(emptyList())
    val fileTransfers: StateFlow<List<TdLibFileTransfer>> = _fileTransfers.asStateFlow()

    private val _botInfoByChat = MutableStateFlow<Map<Long, BotChatInfoUi>>(emptyMap())
    val botInfoByChat: StateFlow<Map<Long, BotChatInfoUi>> = _botInfoByChat.asStateFlow()

    private val _replyKeyboardByChat = MutableStateFlow<Map<Long, BotReplyKeyboardUi?>>(emptyMap())
    val replyKeyboardByChat: StateFlow<Map<Long, BotReplyKeyboardUi?>> = _replyKeyboardByChat.asStateFlow()

    private val _ghostReadEnabled = MutableStateFlow(false)
    val ghostReadEnabled: StateFlow<Boolean> = _ghostReadEnabled.asStateFlow()

    private val _ghostEventsByChat = MutableStateFlow<Map<Long, List<GhostCapturedEvent>>>(emptyMap())
    val ghostEventsByChat: StateFlow<Map<Long, List<GhostCapturedEvent>>> = _ghostEventsByChat.asStateFlow()

    private val _ownProfilePosts = MutableStateFlow(TdLibProfilePostsUi())
    val ownProfilePosts: StateFlow<TdLibProfilePostsUi> = _ownProfilePosts.asStateFlow()

    private val _peerPostsByUserId = MutableStateFlow<Map<Long, TdLibProfilePostsUi>>(emptyMap())
    val peerPostsByUserId: StateFlow<Map<Long, TdLibProfilePostsUi>> = _peerPostsByUserId.asStateFlow()

    private val _chatFolders = MutableStateFlow<List<TdLibChatFolderUi>>(emptyList())
    val chatFolders: StateFlow<List<TdLibChatFolderUi>> = _chatFolders.asStateFlow()

    private val _folderChatIds = MutableStateFlow<Map<Int, Set<Long>>>(emptyMap())
    val folderChatIds: StateFlow<Map<Int, Set<Long>>> = _folderChatIds.asStateFlow()

    private val _installedStickerSets = MutableStateFlow<List<TdLibStickerSetUi>>(emptyList())
    val installedStickerSets: StateFlow<List<TdLibStickerSetUi>> = _installedStickerSets.asStateFlow()

    private val _savedAnimations = MutableStateFlow<List<TdLibAnimationUi>>(emptyList())
    val savedAnimations: StateFlow<List<TdLibAnimationUi>> = _savedAnimations.asStateFlow()

    private val _activeStoryCircles = MutableStateFlow<List<TdLibChatStoryCircleUi>>(emptyList())
    val activeStoryCircles: StateFlow<List<TdLibChatStoryCircleUi>> = _activeStoryCircles.asStateFlow()

    init {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            for ((callId, data) in outboundSignalingChannel) {
                runCatching {
                    activeDriver?.sendCallSignalingData(callId, data)
                }
            }
        }
        voipEngine.setListeners(
            onSignalingData = { callIdLong, data ->
                outboundSignalingChannel.trySend(callIdLong.toInt() to data)
            },
            onConnectionChanged = { callIdLong, state ->
                runCatching {
                    handleVoipEngineConnectionChanged(callIdLong.toInt(), state)
                }
            }
        )
        scope.launch {
            voipEngine.currentAudioRoute.collect { route ->
                val snapshot = _activeCall.value
                val updatedInfo = if (snapshot != null &&
                    snapshot.phase != TelegramCallPhase.ENDED &&
                    snapshot.phase != TelegramCallPhase.ERROR
                ) {
                    voipEngine.queryCallTransportSummary(snapshot.callId.toLong())
                } else {
                    null
                }
                _activeCall.update { cur ->
                    if (cur == null || cur.phase == TelegramCallPhase.ENDED || cur.phase == TelegramCallPhase.ERROR) {
                        cur
                    } else {
                        cur.copy(
                            audioRoute = route,
                            isSpeakerOn = route == CallAudioOutputRoute.SPEAKER ||
                                (route == CallAudioOutputRoute.EARPIECE && cur.isSpeakerOn && cur.phase == TelegramCallPhase.DIALING),
                            nativeTransportInfo = updatedInfo?.takeIf { snapshot?.callId == cur.callId }
                                ?: cur.nativeTransportInfo
                        )
                    }
                }
            }
        }
    }

    val accounts: StateFlow<List<TelegramAccountSummary>> = combine(
        accountStore.accountsFlow,
        _activeAccountId,
        _authState,
        _chats
    ) { savedAccounts, activeId, auth, liveChats ->
        val liveUnread = liveChats.sumOf { it.unreadCount }
        val ready = auth as? TdLibAuthState.Ready
        val updated = savedAccounts.map { acct ->
            val isCurrent = acct.accountId == activeId
            if (isCurrent && ready != null) {
                acct.copy(
                    userId = if (ready.userId != 0L) ready.userId else acct.userId,
                    displayName = ready.userDisplayName.ifBlank { acct.displayName },
                    phoneMasked = ready.phoneMasked.ifBlank { acct.phoneMasked },
                    username = ready.username ?: acct.username,
                    profilePhotoPath = ready.profilePhotoPath ?: acct.profilePhotoPath,
                    unreadCount = liveUnread,
                    isActive = true,
                    isPremium = ready.isPremium
                )
            } else {
                acct.copy(isActive = isCurrent)
            }
        }
        if (ready != null && ready.userId != 0L && updated.none { it.accountId == activeId || it.userId == ready.userId }) {
            updated + TelegramAccountSummary(
                accountId = activeId,
                userId = ready.userId,
                displayName = ready.userDisplayName,
                phoneMasked = ready.phoneMasked,
                username = ready.username,
                profilePhotoPath = ready.profilePhotoPath,
                unreadCount = liveUnread,
                isActive = true,
                isPremium = ready.isPremium
            )
        } else {
            updated
        }
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    private data class SpeedSample(
        val lastBytes: Long,
        val lastTimeNs: Long,
        val emaSpeed: Double
    )

    fun messagesForChat(chatId: Long): Flow<List<TdLibMessage>> =
        _messagesByChat.map { it[chatId].orEmpty() }

    suspend fun initializeClient(forceRestart: Boolean = false) {
        initMutex.withLock {
            initializeClientLocked(forceRestart = forceRestart)
        }
    }

    private suspend fun initializeClientLocked(forceRestart: Boolean = false) {
        val currentAuth = _authState.value
        if (!forceRestart && activeDriver != null &&
            currentAuth !is TdLibAuthState.Closed &&
            currentAuth !is TdLibAuthState.Error
        ) {
            if (currentAuth is TdLibAuthState.Uninitialized) {
                val synced = runCatching { activeDriver?.getAuthorizationState() }.getOrNull()
                if (synced is TdlResult.Success) {
                    activeDriver?.let { handleAuthorizationState(it, synced.result) }
                }
            }
            return
        }

        val accountId = accountStore.getActiveAccountId()
            .ifBlank { TdLibEnvironmentProvider.DEFAULT_ACCOUNT_ID }
        _activeAccountId.value = accountId
        currentSessionAccountId = accountId
        runCatching { localCacheStore.markActiveAccount(accountId) }
        if (rawChats.isEmpty()) {
            val cachedChats = runCatching { localCacheStore.getCachedChats(accountId) }.getOrDefault(emptyList())
            if (cachedChats.isNotEmpty() && rawChats.isEmpty() && currentSessionAccountId == accountId) {
                _chats.value = cachedChats
            }
        }

        environment.databaseDirFor(accountId).mkdirs()
        environment.filesDirFor(accountId).mkdirs()
        environment.stagingDir.mkdirs()

        val nativeLoaded = environment.ensureNativeLibraryLoaded()
        val report = buildEnvironmentReport(nativeLoaded, accountId)
        _environmentReport.value = report
        _callCapabilityStatus.value = TdLibCallCapabilityStatus(
            tdlibVersion = report.tdlibVersion
        )

        if (!report.apiIdConfigured || !report.apiHashConfigured || !report.nativeLibraryLoaded) {
            _authState.value = TdLibAuthState.EnvironmentIncomplete(
                hasApiId = report.apiIdConfigured,
                hasApiHash = report.apiHashConfigured,
                hasNativeTdJni = report.nativeLibraryLoaded,
                detail = buildMissingRequirementsMessage(report)
            )
            return
        }

        closeActiveDriverLocked()
        _authState.value = TdLibAuthState.Uninitialized
        _connectionState.value = TdLibConnectionState.UNKNOWN

        val driver = try {
            driverFactory.create()
        } catch (t: Throwable) {
            _authState.value = TdLibAuthState.Error(
                t.message ?: "Failed to initialize TDLib native client."
            )
            return
        }

        activeDriver = driver
        activeDriverParametersSent = false
        // Subscribe collectors BEFORE triggering TDLib requests so no initial AuthorizationState update is missed.
        startCollectors(driver)
        runCatching { driver.setLogVerbosityLevel(if (com.example.BuildConfig.DEBUG) 1 else 0) }

        if (_authState.value is TdLibAuthState.Uninitialized) {
            val initialStateRes = runCatching { driver.getAuthorizationState() }.getOrNull()
            if (initialStateRes is TdlResult.Success && _authState.value is TdLibAuthState.Uninitialized) {
                handleAuthorizationState(driver, initialStateRes.result)
            }
        }
    }

    private suspend fun closeActiveDriverLocked() {
        val previousDriver = activeDriver
        activeDriver = null
        activeDriverParametersSent = false
        tearDownCollectorsLocked()
        if (previousDriver != null) {
            withTimeoutOrNull(3_000L) {
                runCatching { previousDriver.close() }
            }
        }
    }

    suspend fun submitPhoneNumber(phoneE164: String): Result<Unit> {
        val cleaned = phoneE164.trim()
        if (!cleaned.startsWith("+") || cleaned.length < 8) {
            return Result.failure(
                IllegalArgumentException("Enter a valid international E.164 phone number starting with + (e.g. +8801XXXXXXXXX).")
            )
        }
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib client is not initialized."))
        lastSubmittedPhone = cleaned
        return driver.setAuthenticationPhoneNumber(cleaned).toUnitResult()
    }

    suspend fun submitAuthenticationCode(otpCode: String): Result<Unit> {
        val cleaned = otpCode.trim()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter the verification code sent by Telegram."))
        }
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib client is not initialized."))
        return driver.checkAuthenticationCode(cleaned).toUnitResult()
    }

    suspend fun resendAuthenticationCode(): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib client is not initialized."))
        return driver.resendAuthenticationCode().toUnitResult()
    }

    suspend fun submitAuthEmailAddress(email: String): Result<Unit> {
        val cleaned = email.trim()
        if (!cleaned.contains("@") || !cleaned.contains(".")) {
            return Result.failure(IllegalArgumentException("Enter a valid email address."))
        }
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib client is not initialized."))
        return driver.setAuthenticationEmailAddress(cleaned).toUnitResult()
    }

    suspend fun submitAuthEmailCode(code: String): Result<Unit> {
        val cleaned = code.trim()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter the verification code sent to your email."))
        }
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib client is not initialized."))
        return driver.checkAuthenticationEmailCode(cleaned).toUnitResult()
    }

    suspend fun registerUser(firstName: String, lastName: String): Result<Unit> {
        val first = firstName.trim()
        if (first.isEmpty()) {
            return Result.failure(IllegalArgumentException("First name is required to register a Telegram account."))
        }
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib client is not initialized."))
        return driver.registerUser(first, lastName.trim()).toUnitResult()
    }

    suspend fun submitTwoFactorPassword(password: String): Result<Unit> {
        if (password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter your Telegram two-step verification password."))
        }
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib client is not initialized."))
        return driver.checkAuthenticationPassword(password).toUnitResult()
    }

    suspend fun requestPasswordRecovery(): Result<String> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib client is not initialized."))
        val pattern = (_authState.value as? TdLibAuthState.WaitPassword)?.recoveryEmailPattern.orEmpty()
        return when (val res = driver.requestAuthenticationPasswordRecovery()) {
            is TdlResult.Success -> Result.success(pattern)
            is TdlResult.Failure -> Result.failure(IllegalStateException("Telegram TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun checkPasswordRecoveryCode(code: String): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib client is not initialized."))
        return driver.checkAuthenticationPasswordRecoveryCode(code.trim()).toUnitResult()
    }

    suspend fun recoverPassword(code: String, newPassword: String, newHint: String): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib client is not initialized."))
        return driver.recoverAuthenticationPassword(code.trim(), newPassword, newHint.trim()).toUnitResult()
    }

    suspend fun uploadProfilePhotoFromUri(uri: Uri): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib client is not initialized."))
        return try {
            val staged = mediaStaging.prepareMediaForTdLib(uri, environment.stagingDir)
            val res = driver.setProfilePhoto(staged.localPath, isPublic = true).toUnitResult()
            if (staged.isTemporaryCopy) {
                mediaStaging.cleanupStagedFile(staged.localPath, environment.stagingDir)
            }
            if (res.isSuccess) {
                refreshMeProfile()
            }
            res
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun uploadProfilePhotoFromPath(localPath: String): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib client is not initialized."))
        val res = driver.setProfilePhoto(localPath, isPublic = true).toUnitResult()
        if (res.isSuccess) refreshMeProfile()
        return res
    }

    suspend fun updateProfileNameAndBio(firstName: String, lastName: String, bio: String): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib client is not initialized."))
        val nameRes = driver.setName(firstName.trim(), lastName.trim())
        if (nameRes is TdlResult.Failure) return nameRes.toUnitResult()
        val bioRes = driver.setBio(bio.trim())
        if (bioRes is TdlResult.Failure) return bioRes.toUnitResult()
        refreshMeProfile()
        return Result.success(Unit)
    }

    suspend fun updateBirthdate(day: Int, month: Int, year: Int): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib client is not initialized."))
        val res = driver.setBirthdate(day, month, year)
        if (res is TdlResult.Failure) return res.toUnitResult()
        val updatedBirthdate = if (day in 1..31 && month in 1..12) {
            TdLibAuthState.BirthdateValue(day, month, year.coerceAtLeast(0))
        } else {
            null
        }
        val dtoBirthdate = updatedBirthdate?.let { dev.g000sha256.tdl.dto.Birthdate(it.day, it.month, it.year) }
        val ready = _authState.value as? TdLibAuthState.Ready
        if (ready != null) {
            _authState.value = ready.copy(
                birthdate = updatedBirthdate,
                birthdateLabel = TdLibDtoMappers.formatBirthdateWithAge(dtoBirthdate)
            )
        }
        return Result.success(Unit)
    }

    suspend fun refreshMeProfile() {
        val driver = activeDriver ?: return
        refreshMeProfileInternal(driver, currentSessionAccountId)
    }

    private suspend fun refreshMeProfileInternal(
        driver: TdLibSessionDriver,
        sessionAccountId: String
    ) {
        if (driver !== activeDriver || sessionAccountId != currentSessionAccountId) return
        val meRes = driver.getMe()
        if (meRes is TdlResult.Failure) {
            val msg = meRes.message.uppercase(java.util.Locale.US)
            if (msg.contains("AUTH_KEY_UNREGISTERED") || msg.contains("SESSION_REVOKED") || meRes.code == 401) {
                val authRes = runCatching { driver.getAuthorizationState() }.getOrNull()
                if (authRes is TdlResult.Success && authRes.result !is AuthorizationStateReady) {
                    handleAuthorizationState(driver, authRes.result)
                }
            }
            return
        }
        val me = (meRes as? TdlResult.Success)?.result ?: return
        if (driver !== activeDriver || sessionAccountId != currentSessionAccountId) return
        meUserId = me.id
        rawUsers[me.id] = me
        val full = (driver.getUserFullInfo(me.id) as? TdlResult.Success)?.result
        if (driver !== activeDriver || sessionAccountId != currentSessionAccountId) return
        val bioText = full?.bio?.text.orEmpty()

        val smallPhoto = me.profilePhoto?.small
        val bigPhoto = me.profilePhoto?.big
        smallPhoto?.id?.let {
            avatarFileIds.add(it)
            meAvatarFileIds.add(it)
        }
        bigPhoto?.id?.let {
            avatarFileIds.add(it)
            meAvatarFileIds.add(it)
        }

        var photoPath: String? = TdLibDtoMappers.completedFilePath(smallPhoto)
            ?: TdLibDtoMappers.completedFilePath(bigPhoto)
            ?: smallPhoto?.id?.let { downloadedAvatarPathsByFileId[it] }
            ?: bigPhoto?.id?.let { downloadedAvatarPathsByFileId[it] }

        if (photoPath != null && smallPhoto != null) {
            downloadedAvatarPathsByFileId[smallPhoto.id] = photoPath
        } else if (photoPath == null && smallPhoto != null && smallPhoto.local.canBeDownloaded &&
            autoDownloadAttemptedIds.add(smallPhoto.id)
        ) {
            val dl = runCatching { driver.downloadFile(smallPhoto.id, priority = 16) }.getOrNull()
            if (dl is TdlResult.Success) {
                val dlFile = dl.result
                avatarFileIds.add(dlFile.id)
                meAvatarFileIds.add(dlFile.id)
                val completed = TdLibDtoMappers.completedFilePath(dlFile)
                if (completed != null) {
                    downloadedAvatarPathsByFileId[dlFile.id] = completed
                    photoPath = completed
                }
            } else {
                autoDownloadAttemptedIds.remove(smallPhoto.id)
            }
        }

        if (driver !== activeDriver || sessionAccountId != currentSessionAccountId) return

        val displayName = TdLibDtoMappers.resolveUserName(me) ?: "Telegram User"
        val phone = me.phoneNumber.takeIf { it.isNotBlank() }
            ?.let { maskPhoneNumber("+$it") }
            ?: maskPhoneNumber(lastSubmittedPhone)
        val username = me.usernames?.activeUsernames?.firstOrNull()
        val fullBirthdate = full?.birthdate
        val birthdateValue = fullBirthdate?.let {
            TdLibAuthState.BirthdateValue(it.day, it.month, it.year)
        }
        val birthdateLabel = TdLibDtoMappers.formatBirthdateWithAge(fullBirthdate)
        val readyState = TdLibAuthState.Ready(
            userDisplayName = displayName,
            phoneMasked = phone,
            userId = me.id,
            username = username,
            profilePhotoPath = photoPath,
            bio = bioText,
            birthdate = birthdateValue,
            birthdateLabel = birthdateLabel,
            isPremium = me.isPremium
        )
        _authState.value = readyState
        persistActiveAccountSummary(
            accountId = sessionAccountId,
            userId = me.id,
            displayName = displayName,
            phoneMasked = phone,
            username = username,
            profilePhotoPath = photoPath,
            isPremium = me.isPremium
        )
    }

    suspend fun switchAccount(accountId: String): Result<Unit> {
        val targetId = accountId.trim()
        if (targetId.isEmpty()) {
            return Result.failure(IllegalArgumentException("Invalid Telegram account identifier."))
        }
        return initMutex.withLock {
            val saved = accountStore.accountsFlow.first()
            if (saved.none { it.accountId == targetId }) {
                return@withLock Result.failure(IllegalArgumentException("Saved Telegram account not found."))
            }
            if (targetId == currentSessionAccountId && activeDriver != null && _authState.value is TdLibAuthState.Ready) {
                return@withLock Result.success(Unit)
            }
            val currentId = currentSessionAccountId
            if (currentId != targetId && _authState.value !is TdLibAuthState.Ready && saved.none { it.accountId == currentId }) {
                closeActiveDriverLocked()
                accountStore.clearDbKeyForAccount(currentId)
                environment.deleteAccountDirectories(currentId)
                runCatching { localCacheStore.clearAccountCache(currentId) }
            }
            previousAccountBeforePendingAdd = null
            pendingRemoveAccountId = null
            restartAfterClose = false
            lastSubmittedPhone = ""
            accountStore.setActiveAccountId(targetId)
            _activeAccountId.value = targetId
            clearInMemoryCaches()
            initializeClientLocked(forceRestart = true)
            Result.success(Unit)
        }
    }

    suspend fun startAddAccount(): Result<Unit> {
        return initMutex.withLock {
            val currentId = currentSessionAccountId
            val saved = accountStore.accountsFlow.first()
            if (_authState.value is TdLibAuthState.Ready || saved.any { it.accountId == currentId }) {
                previousAccountBeforePendingAdd = currentId
            } else if (saved.none { it.accountId == currentId }) {
                closeActiveDriverLocked()
                accountStore.clearDbKeyForAccount(currentId)
                environment.deleteAccountDirectories(currentId)
                runCatching { localCacheStore.clearAccountCache(currentId) }
            }
            val newAccountId = "acct_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
            pendingRemoveAccountId = null
            restartAfterClose = false
            lastSubmittedPhone = ""
            accountStore.setActiveAccountId(newAccountId)
            _activeAccountId.value = newAccountId
            _authState.value = TdLibAuthState.Uninitialized
            clearInMemoryCaches()
            initializeClientLocked(forceRestart = true)
            Result.success(Unit)
        }
    }

    suspend fun cancelPendingAddAccount() {
        initMutex.withLock {
            val auth = _authState.value
            if (auth is TdLibAuthState.Ready) {
                previousAccountBeforePendingAdd = null
                return@withLock
            }
            val pendingId = currentSessionAccountId
            val saved = accountStore.accountsFlow.first()
            val fallbackId = previousAccountBeforePendingAdd
                ?.takeIf { it != pendingId && saved.any { acct -> acct.accountId == it } }
                ?: saved.firstOrNull { it.accountId != pendingId }?.accountId
                ?: return@withLock

            previousAccountBeforePendingAdd = null
            if (saved.none { it.accountId == pendingId }) {
                closeActiveDriverLocked()
                accountStore.clearDbKeyForAccount(pendingId)
                environment.deleteAccountDirectories(pendingId)
                runCatching { localCacheStore.clearAccountCache(pendingId) }
            }
            accountStore.setActiveAccountId(fallbackId)
            _activeAccountId.value = fallbackId
            clearInMemoryCaches()
            initializeClientLocked(forceRestart = true)
        }
    }

    suspend fun restartPendingPhoneLogin(): Result<Unit> {
        return initMutex.withLock {
            val acctId = currentSessionAccountId
            val isReady = _authState.value is TdLibAuthState.Ready
            if (isReady) {
                return@withLock Result.success(Unit)
            }
            closeActiveDriverLocked()
            val saved = accountStore.accountsFlow.first()
            if (saved.none { it.accountId == acctId }) {
                accountStore.clearDbKeyForAccount(acctId)
                environment.deleteAccountDirectories(acctId)
                runCatching { localCacheStore.clearAccountCache(acctId) }
            }
            lastSubmittedPhone = ""
            clearInMemoryCaches()
            initializeClientLocked(forceRestart = true)
            Result.success(Unit)
        }
    }

    suspend fun removeAccount(accountId: String): Result<Unit> {
        val targetId = accountId.trim()
        if (targetId.isEmpty()) {
            return Result.failure(IllegalArgumentException("Invalid Telegram account identifier."))
        }
        val shouldLogoutActive = initMutex.withLock {
            if (targetId == currentSessionAccountId) {
                pendingRemoveAccountId = targetId
                true
            } else {
                accountStore.removeAccount(targetId)
                accountStore.clearDbKeyForAccount(targetId)
                environment.deleteAccountDirectories(targetId)
                localCacheStore.clearAccountCache(targetId)
                false
            }
        }
        return if (shouldLogoutActive) logOut() else Result.success(Unit)
    }

    suspend fun logOut(): Result<Unit> {
        val targetId = currentSessionAccountId
        pendingRemoveAccountId = targetId
        val driver = activeDriver ?: run {
            pendingRemoveAccountId = null
            clearInMemoryCaches()
            finalizeRemovedAccount(targetId)
            return Result.success(Unit)
        }
        restartAfterClose = true
        val res = driver.logOut().toUnitResult()
        if (res.isFailure) {
            val msg = res.exceptionOrNull()?.message.orEmpty().uppercase(java.util.Locale.US)
            val alreadyInvalid = msg.contains("AUTH_KEY_UNREGISTERED") ||
                msg.contains("SESSION_REVOKED") ||
                msg.contains("401") ||
                msg.contains("CLOSED") ||
                msg.contains("NOT AUTHORIZED")
            if (alreadyInvalid) {
                initMutex.withLock {
                    restartAfterClose = false
                    pendingRemoveAccountId = null
                    activeDriver = null
                    activeDriverParametersSent = false
                    tearDownCollectorsLocked()
                    runCatching { withTimeoutOrNull(2_000L) { driver.close() } }
                    clearInMemoryCaches()
                    finalizeRemovedAccount(targetId)
                    initializeClientLocked(forceRestart = true)
                }
                return Result.success(Unit)
            } else {
                pendingRemoveAccountId = null
                restartAfterClose = false
            }
        }
        return res
    }

    suspend fun resetSession() {
        logOut()
    }

    suspend fun refreshChats(limit: Int = 50): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (_authState.value !is TdLibAuthState.Ready) {
            return Result.failure(IllegalStateException("Sign in to Telegram first."))
        }
        driver.loadChats(ChatListMain(), limit)
        driver.loadChats(ChatListArchive(), 25)

        val archRes = driver.getChats(ChatListArchive(), 25)
        if (archRes is TdlResult.Success) {
            archivedChatIds.clear()
            for (id in archRes.result.chatIds) {
                archivedChatIds.add(id)
                val chat = rawChats[id]
                    ?: (driver.getChat(id) as? TdlResult.Success)?.result?.also { rawChats[it.id] = it }
                if (chat != null) {
                    hydrateChatPeerMetadata(driver, chat)
                }
            }
        }

        return when (val chatsRes = driver.getChats(ChatListMain(), limit)) {
            is TdlResult.Success -> {
                for (id in chatsRes.result.chatIds) {
                    val chat = rawChats[id]
                        ?: (driver.getChat(id) as? TdlResult.Success)?.result?.also { rawChats[it.id] = it }
                    if (chat != null) {
                        hydrateChatPeerMetadata(driver, chat)
                    }
                }
                publishSortedChats()
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${chatsRes.code}): ${chatsRes.message}"))
        }
    }

    private suspend fun hydrateChatPeerMetadata(driver: TdLibSessionDriver, chat: Chat) {
        scheduleAvatarDownloadIfNeeded(driver, chat.photo?.small ?: chat.photo?.big)
        when (val t = chat.type) {
            is ChatTypePrivate -> {
                val user = rawUsers[t.userId]
                    ?: (driver.getUser(t.userId) as? TdlResult.Success)?.result?.also { rawUsers[t.userId] = it }
                scheduleAvatarDownloadIfNeeded(
                    driver,
                    user?.profilePhoto?.small ?: user?.profilePhoto?.big,
                    isMeAvatar = (user?.id == meUserId && meUserId != 0L)
                )
                if (user?.type is UserTypeBot && _botInfoByChat.value[chat.id] == null) {
                    loadBotInfoForChatIfNeeded(driver, chat.id, user.id)
                }
            }
            is ChatTypeSecret -> {
                val user = rawUsers[t.userId]
                    ?: (driver.getUser(t.userId) as? TdlResult.Success)?.result?.also { rawUsers[t.userId] = it }
                scheduleAvatarDownloadIfNeeded(
                    driver,
                    user?.profilePhoto?.small ?: user?.profilePhoto?.big,
                    isMeAvatar = (user?.id == meUserId && meUserId != 0L)
                )
            }
            is ChatTypeSupergroup -> {
                if (t.isChannel) {
                    val sg = (driver.getSupergroup(t.supergroupId) as? TdlResult.Success)?.result
                    if (sg != null) {
                        val canPost = when (val st = sg.status) {
                            is ChatMemberStatusCreator -> true
                            is ChatMemberStatusAdministrator -> st.rights.canPostMessages
                            else -> false
                        }
                        channelCanPostMap[chat.id] = canPost
                    }
                }
            }
            else -> Unit
        }
    }

    private suspend fun loadBotInfoForChatIfNeeded(
        driver: TdLibSessionDriver,
        chatId: Long,
        botUserId: Long
    ) {
        val full = (driver.getUserFullInfo(botUserId) as? TdlResult.Success)?.result ?: return
        val user = rawUsers[botUserId]
            ?: (driver.getUser(botUserId) as? TdlResult.Success)?.result?.also { rawUsers[botUserId] = it }
        val hasMain = (user?.type as? UserTypeBot)?.hasMainWebApp == true
        val mapped = TdLibDtoMappers.mapBotInfo(botUserId, full, hasMain) ?: return
        _botInfoByChat.value = _botInfoByChat.value + (chatId to mapped)
    }

    suspend fun searchPublicChats(query: String): Result<List<TdLibChat>> {
        val clean = query.trim().removePrefix("@")
        if (clean.length < 3) return Result.success(emptyList())
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val orderedIds = LinkedHashSet<Long>()
        if (!clean.contains(' ')) {
            val exactRes = runCatching { driver.searchPublicChat(clean) }.getOrNull()
            if (exactRes is TdlResult.Success) {
                val exactChat = exactRes.result
                rawChats[exactChat.id] = exactChat
                hydrateChatPeerMetadata(driver, exactChat)
                orderedIds.add(exactChat.id)
            }
        }
        val listRes = driver.searchPublicChats(clean)
        if (listRes is TdlResult.Success) {
            listRes.result.chatIds.forEach { orderedIds.add(it) }
        } else if (listRes is TdlResult.Failure && orderedIds.isEmpty()) {
            return Result.failure(IllegalStateException("TDLib (${listRes.code}): ${listRes.message}"))
        }
        val results = buildList {
            for (id in orderedIds) {
                val chat = rawChats[id] ?: (driver.getChat(id) as? TdlResult.Success)?.result?.also {
                    rawChats[it.id] = it
                    hydrateChatPeerMetadata(driver, it)
                }
                if (chat != null) {
                    add(mapChatWithAvatars(chat))
                }
            }
        }
        return Result.success(results)
    }

    suspend fun searchPublicChatsFiltered(
        query: String,
        typeFilter: PublicChatTypeFilter = PublicChatTypeFilter.ALL
    ): Result<List<TdLibChat>> {
        val raw = searchPublicChats(query)
        return raw.map { list ->
            when (typeFilter) {
                PublicChatTypeFilter.ALL -> list
                PublicChatTypeFilter.GROUPS -> list.filter { it.chatType == com.example.core.model.ChatType.GROUP }
                PublicChatTypeFilter.CHANNELS -> list.filter { it.isChannel || it.chatType == com.example.core.model.ChatType.CHANNEL }
            }
        }
    }

    suspend fun hydrateCachedMessages(chatId: Long) {
        val accountId = currentSessionAccountId
        if (!rawMessages[chatId].isNullOrEmpty()) return
        val cachedMsgs = runCatching { localCacheStore.getCachedMessages(accountId, chatId) }.getOrDefault(emptyList())
        if (cachedMsgs.isNotEmpty() && rawMessages[chatId].isNullOrEmpty() && currentSessionAccountId == accountId) {
            _messagesByChat.value = _messagesByChat.value + (chatId to cachedMsgs)
        }
    }

    suspend fun openChat(chatId: Long): Result<Unit> {
        activeOpenChatId = chatId
        _messageNotificationClearEvents.tryEmit(
            MessageNotificationClearEvent.ChatRead(currentSessionAccountId, chatId)
        )
        hydrateCachedMessages(chatId)
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        driver.openChat(chatId)
        val chatRes = driver.getChat(chatId)
        if (chatRes is TdlResult.Success) {
            rawChats[chatId] = chatRes.result
            hydrateChatPeerMetadata(driver, chatRes.result)
            val botUid = (chatRes.result.type as? ChatTypePrivate)?.userId
            if (botUid != null && rawUsers[botUid]?.type is UserTypeBot) {
                loadBotInfoForChatIfNeeded(driver, chatId, botUid)
            }
            publishSortedChats()
        }
        return loadChatHistory(chatId = chatId, fromMessageId = 0L, limit = 30)
    }

    suspend fun closeChat(chatId: Long) {
        if (activeOpenChatId == chatId) {
            activeOpenChatId = null
        }
        activeDriver?.closeChat(chatId)
    }

    suspend fun loadChatHistory(chatId: Long, fromMessageId: Long = 0L, limit: Int = 30): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        return when (val res = driver.getChatHistory(chatId, fromMessageId, 0, limit)) {
            is TdlResult.Success -> {
                val map = rawMessages.getOrPut(chatId) { ConcurrentHashMap() }
                for (msg in res.result.messages) {
                    if (msg != null) {
                        map[msg.id] = msg
                        ensureSenderLoaded(msg)
                        scheduleMessageMediaAutoDownloadIfNeeded(driver, msg)
                    }
                }
                syncReplyKeyboardFromMessages(chatId)
                publishChatMessages(chatId)
                if (!_ghostReadEnabled.value) {
                    val readIds = res.result.messages.mapNotNull { it?.id }.toLongArray()
                    if (readIds.isNotEmpty()) {
                        driver.viewMessages(chatId, readIds)
                    }
                }
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    private fun syncReplyKeyboardFromMessages(chatId: Long) {
        val chatMsgs = rawMessages[chatId]?.values?.sortedByDescending { it.id }.orEmpty()
        val replyMarkupMsgId = rawChats[chatId]?.replyMarkupMessageId ?: 0L
        val targetMsg = replyMarkupMsgId.takeIf { it > 0L }?.let { rawMessages[chatId]?.get(it) }
            ?: chatMsgs.firstOrNull { it.replyMarkup is ReplyMarkupShowKeyboard || it.replyMarkup is ReplyMarkupRemoveKeyboard }
        when (val rm = targetMsg?.replyMarkup) {
            is ReplyMarkupShowKeyboard -> {
                _replyKeyboardByChat.value = _replyKeyboardByChat.value + (chatId to TdLibDtoMappers.mapReplyKeyboard(rm))
            }
            is ReplyMarkupRemoveKeyboard -> {
                _replyKeyboardByChat.value = _replyKeyboardByChat.value + (chatId to null)
            }
            else -> Unit
        }
    }

    fun setGhostReadEnabled(enabled: Boolean) {
        _ghostReadEnabled.value = enabled
    }

    suspend fun markChatReadNow(chatId: Long): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val ids = rawMessages[chatId]?.keys?.toLongArray() ?: longArrayOf()
        if (ids.isEmpty()) return Result.success(Unit)
        return driver.viewMessages(chatId, ids).toUnitResult()
    }

    fun clearGhostEvents(chatId: Long) {
        _ghostEventsByChat.value = _ghostEventsByChat.value - chatId
    }

    suspend fun searchChatMessages(chatId: Long, query: String): Result<List<TdLibMessage>> {
        val q = query.trim()
        if (q.isEmpty()) return Result.success(emptyList())
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        return when (val res = driver.searchChatMessages(chatId, q, limit = 30)) {
            is TdlResult.Success -> {
                val lastOutbox = rawChats[chatId]?.lastReadOutboxMessageId ?: 0L
                val mapped = res.result.messages.filterNotNull().map {
                    ensureSenderLoaded(it)
                    TdLibDtoMappers.mapMessage(it, rawUsers, rawChats, lastOutbox)
                }
                Result.success(mapped)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun searchCachedMessages(query: String, limit: Int = 25): List<ChatMessageSearchHit> =
        searchCachedMessages(MessageSearchRequest(query = query, limit = limit))

    suspend fun searchCachedMessages(request: MessageSearchRequest): List<ChatMessageSearchHit> {
        val q = request.query.trim()
        val senderQ = request.senderFilter.trim().removePrefix("@")
        if (q.isEmpty() && senderQ.isEmpty() && !request.hasActiveFilters()) return emptyList()

        val (minDate, maxDate) = resolveDateBounds(request.dateRange, request.minDateSec, request.maxDateSec)
        val accountId = currentSessionAccountId
        val chatsById = _chats.value.associateBy { it.id }
        val byKey = LinkedHashMap<Pair<Long, Long>, ChatMessageSearchHit>()

        fun matchesLocalFilters(
            chatId: Long,
            msg: TdLibMessage,
            isArchived: Boolean
        ): Boolean {
            if (request.targetChatId != null && chatId != request.targetChatId) return false
            when (request.archiveScope) {
                MessageArchiveScope.ALL -> Unit
                MessageArchiveScope.MAIN -> if (isArchived) return false
                MessageArchiveScope.ARCHIVED -> if (!isArchived) return false
            }
            if (minDate > 0 && msg.dateSec < minDate) return false
            if (maxDate > 0 && msg.dateSec > maxDate) return false

            val hasUrl = containsLink(msg.text)
            val matchesMedia = when (request.mediaFilter) {
                MessageMediaSearchFilter.ALL -> true
                MessageMediaSearchFilter.LINKS -> hasUrl
                MessageMediaSearchFilter.DOCUMENTS -> msg.media?.kind == AttachmentKind.DOCUMENT
                MessageMediaSearchFilter.PHOTOS -> msg.media?.kind == AttachmentKind.IMAGE
                MessageMediaSearchFilter.VIDEOS -> msg.media?.kind == AttachmentKind.VIDEO
                MessageMediaSearchFilter.VOICE -> msg.media?.kind == AttachmentKind.VOICE
            }
            if (!matchesMedia) return false

            if (senderQ.isNotEmpty() && !msg.senderName.contains(senderQ, ignoreCase = true)) {
                return false
            }

            if (q.isNotEmpty()) {
                val matchesText = msg.text.contains(q, ignoreCase = true)
                val matchesSender = msg.senderName.contains(q, ignoreCase = true)
                val matchesFileName = msg.media?.fileName?.contains(q, ignoreCase = true) == true
                if (!matchesText && !matchesSender && !matchesFileName) return false
            }
            return true
        }

        fun toHit(chatId: Long, msg: TdLibMessage): ChatMessageSearchHit? {
            val snippetText = msg.text.ifBlank { msg.media?.fileName.orEmpty() }
                .replace('\n', ' ')
                .trim()
            if (snippetText.isEmpty()) return null
            val chat = chatsById[chatId]
            val rawChat = rawChats[chatId]?.let { mapChatWithAvatars(it) }
            return ChatMessageSearchHit(
                chatId = chatId,
                chatTitle = chat?.title ?: rawChat?.title ?: "Telegram Chat #$chatId",
                chatType = chat?.chatType ?: rawChat?.chatType ?: com.example.core.model.ChatType.PRIVATE,
                chatAvatarPath = chat?.photoPath ?: rawChat?.photoPath,
                messageId = msg.id,
                senderName = msg.senderName,
                snippet = snippetText,
                dateSec = msg.dateSec,
                timestampLabel = formatUnixTimestamp(msg.dateSec),
                isOutgoing = msg.isOutgoing,
                mediaKind = msg.media?.kind,
                isArchivedChat = chat?.isArchived ?: rawChat?.isArchived ?: archivedChatIds.contains(chatId),
                hasLink = containsLink(msg.text)
            )
        }

        _messagesByChat.value.forEach { (chatId, messages) ->
            if (request.targetChatId != null && chatId != request.targetChatId) return@forEach
            val isArchived = chatsById[chatId]?.isArchived ?: archivedChatIds.contains(chatId)
            messages.forEach { msg ->
                if (matchesLocalFilters(chatId, msg, isArchived)) {
                    toHit(chatId, msg)?.let { byKey[chatId to msg.id] = it }
                }
            }
        }

        val cachedMsgs = runCatching {
            localCacheStore.searchMessagesAdvanced(
                accountId = accountId,
                query = q,
                chatId = request.targetChatId,
                minDateSec = minDate,
                maxDateSec = maxDate,
                limit = request.limit * 2
            )
        }.getOrDefault(emptyList())

        cachedMsgs.forEach { msg ->
            val key = msg.chatId to msg.id
            if (key !in byKey) {
                val isArchived = chatsById[msg.chatId]?.isArchived ?: archivedChatIds.contains(msg.chatId)
                if (matchesLocalFilters(msg.chatId, msg, isArchived)) {
                    toHit(msg.chatId, msg)?.let { byKey[key] = it }
                }
            }
        }

        return byKey.values
            .sortedByDescending { it.dateSec }
            .take(request.limit)
    }

    suspend fun searchMessagesAcrossChats(query: String, limit: Int = 25): Result<List<ChatMessageSearchHit>> =
        searchMessagesAdvanced(MessageSearchRequest(query = query, limit = limit)).map { it.hits }

    suspend fun searchMessagesAdvanced(request: MessageSearchRequest): Result<MessageSearchPageResult> {
        val q = request.query.trim()
        val senderQ = request.senderFilter.trim().removePrefix("@")
        val isFirstPage = request.offset.isEmpty() && request.fromMessageId == 0L
        if (q.isEmpty() && senderQ.isEmpty() && !request.hasActiveFilters()) {
            return Result.success(MessageSearchPageResult(hits = emptyList()))
        }

        val (minDate, maxDate) = resolveDateBounds(request.dateRange, request.minDateSec, request.maxDateSec)
        val cachedHits = if (isFirstPage) searchCachedMessages(request) else emptyList()
        val driver = activeDriver ?: return Result.success(
            MessageSearchPageResult(
                hits = cachedHits,
                totalCount = cachedHits.size,
                hasMore = false,
                isPartialOfflineFallback = true,
                warningMessage = if (cachedHits.isNotEmpty()) "Showing offline cached messages." else null
            )
        )
        if (_authState.value !is TdLibAuthState.Ready) {
            return Result.success(
                MessageSearchPageResult(
                    hits = cachedHits,
                    totalCount = cachedHits.size,
                    hasMore = false,
                    isPartialOfflineFallback = true,
                    warningMessage = if (cachedHits.isNotEmpty()) "Sign in to search all Telegram messages." else null
                )
            )
        }

        val tdFilter = toTdLibSearchFilter(request.mediaFilter)
        val chatsById = _chats.value.associateBy { it.id }

        val targetChatId = request.targetChatId
        if (targetChatId != null) {
            val matchedSenderUser = if (senderQ.isNotEmpty()) {
                resolveUniqueSenderUserId(senderQ)
            } else {
                null
            }
            val tdResult = driver.searchChatMessages(
                chatId = targetChatId,
                query = q,
                limit = request.limit,
                fromMessageId = request.fromMessageId,
                filter = tdFilter,
                senderId = matchedSenderUser?.let { MessageSenderUser(it) }
            )
            if (tdResult is TdlResult.Failure) {
                val friendlyErr = formatSearchFailureMessage(tdResult.code, tdResult.message)
                return if (isFirstPage && cachedHits.isNotEmpty()) {
                    Result.success(
                        MessageSearchPageResult(
                            hits = cachedHits,
                            totalCount = cachedHits.size,
                            hasMore = false,
                            isPartialOfflineFallback = true,
                            warningMessage = friendlyErr
                        )
                    )
                } else {
                    Result.failure(IllegalStateException(friendlyErr))
                }
            }
            val found = (tdResult as TdlResult.Success).result
            val liveHits = mapRawMessagesToSearchHits(
                driver = driver,
                rawList = found.messages.filterNotNull(),
                chatsById = chatsById,
                senderQ = senderQ,
                minDate = minDate,
                maxDate = maxDate
            )
            val merged = mergeSearchHits(liveHits, cachedHits, if (isFirstPage) request.limit else Int.MAX_VALUE)
            val nextFromId = found.nextFromMessageId
            val hasMore = nextFromId != 0L && found.messages.isNotEmpty()
            return Result.success(
                MessageSearchPageResult(
                    hits = merged,
                    totalCount = maxOf(found.totalCount, merged.size),
                    nextOffset = "",
                    nextFromMessageId = nextFromId,
                    hasMore = hasMore
                )
            )
        } else {
            val chatList = when (request.archiveScope) {
                MessageArchiveScope.ALL -> null
                MessageArchiveScope.MAIN -> ChatListMain()
                MessageArchiveScope.ARCHIVED -> ChatListArchive()
            }
            val tdResult = driver.searchMessages(
                query = q,
                limit = request.limit,
                chatList = chatList,
                offset = request.offset,
                filter = tdFilter,
                chatTypeFilter = null,
                minDate = minDate,
                maxDate = maxDate
            )
            if (tdResult is TdlResult.Failure) {
                val friendlyErr = formatSearchFailureMessage(tdResult.code, tdResult.message)
                return if (isFirstPage && cachedHits.isNotEmpty()) {
                    Result.success(
                        MessageSearchPageResult(
                            hits = cachedHits,
                            totalCount = cachedHits.size,
                            hasMore = false,
                            isPartialOfflineFallback = true,
                            warningMessage = friendlyErr
                        )
                    )
                } else {
                    Result.failure(IllegalStateException(friendlyErr))
                }
            }
            val found = (tdResult as TdlResult.Success).result
            val liveHits = mapRawMessagesToSearchHits(
                driver = driver,
                rawList = found.messages.filterNotNull(),
                chatsById = chatsById,
                senderQ = senderQ,
                minDate = minDate,
                maxDate = maxDate
            )
            val merged = mergeSearchHits(liveHits, cachedHits, if (isFirstPage) request.limit else Int.MAX_VALUE)
            val nextOffset = found.nextOffset
            val hasMore = nextOffset.isNotEmpty() && found.messages.isNotEmpty()
            return Result.success(
                MessageSearchPageResult(
                    hits = merged,
                    totalCount = maxOf(found.totalCount, merged.size),
                    nextOffset = nextOffset,
                    nextFromMessageId = 0L,
                    hasMore = hasMore
                )
            )
        }
    }

    private suspend fun mapRawMessagesToSearchHits(
        driver: TdLibSessionDriver,
        rawList: List<Message>,
        chatsById: Map<Long, TdLibChat>,
        senderQ: String,
        minDate: Int,
        maxDate: Int
    ): List<ChatMessageSearchHit> {
        val result = ArrayList<ChatMessageSearchHit>(rawList.size)
        for (msg in rawList) {
            if (minDate > 0 && msg.date < minDate) continue
            if (maxDate > 0 && msg.date > maxDate) continue
            val chat = rawChats[msg.chatId] ?: runCatching {
                (driver.getChat(msg.chatId) as? TdlResult.Success)?.result?.also {
                    rawChats[it.id] = it
                    hydrateChatPeerMetadata(driver, it)
                }
            }.getOrNull()
            ensureSenderLoaded(msg)
            val lastOutbox = chat?.lastReadOutboxMessageId ?: 0L
            val mappedMsg = TdLibDtoMappers.mapMessage(msg, rawUsers, rawChats, lastOutbox)
            if (senderQ.isNotEmpty() && !mappedMsg.senderName.contains(senderQ, ignoreCase = true)) {
                continue
            }
            val snippetText = mappedMsg.text.ifBlank { mappedMsg.media?.fileName.orEmpty() }
                .replace('\n', ' ')
                .trim()
            if (snippetText.isEmpty()) continue
            val mappedChat = chat?.let { mapChatWithAvatars(it) }
            val cachedChat = chatsById[msg.chatId]
            result.add(
                ChatMessageSearchHit(
                    chatId = msg.chatId,
                    chatTitle = mappedChat?.title ?: cachedChat?.title ?: "Telegram Chat #${msg.chatId}",
                    chatType = mappedChat?.chatType ?: cachedChat?.chatType ?: com.example.core.model.ChatType.PRIVATE,
                    chatAvatarPath = mappedChat?.photoPath ?: cachedChat?.photoPath,
                    messageId = msg.id,
                    senderName = mappedMsg.senderName,
                    snippet = snippetText,
                    dateSec = mappedMsg.dateSec,
                    timestampLabel = formatUnixTimestamp(mappedMsg.dateSec),
                    isOutgoing = mappedMsg.isOutgoing,
                    mediaKind = mappedMsg.media?.kind,
                    isArchivedChat = mappedChat?.isArchived ?: cachedChat?.isArchived ?: archivedChatIds.contains(msg.chatId),
                    hasLink = containsLink(mappedMsg.text)
                )
            )
        }
        return result
    }

    private fun mergeSearchHits(
        liveHits: List<ChatMessageSearchHit>,
        cachedHits: List<ChatMessageSearchHit>,
        maxCount: Int
    ): List<ChatMessageSearchHit> {
        val merged = LinkedHashMap<Pair<Long, Long>, ChatMessageSearchHit>()
        liveHits.forEach { merged[it.chatId to it.messageId] = it }
        cachedHits.forEach { merged.putIfAbsent(it.chatId to it.messageId, it) }
        return merged.values
            .sortedByDescending { it.dateSec }
            .take(maxCount)
    }

    private fun resolveUniqueSenderUserId(senderQuery: String): Long? {
        val q = senderQuery.trim().removePrefix("@").lowercase()
        if (q.isEmpty()) return null
        val matches = rawUsers.values.filter { user ->
            val fullName = listOf(user.firstName, user.lastName).filter { it.isNotBlank() }.joinToString(" ").lowercase()
            val username = user.usernames?.activeUsernames?.firstOrNull()?.lowercase().orEmpty()
            fullName == q || username == q || fullName.contains(q) || username.contains(q)
        }
        return matches.singleOrNull()?.id
    }

    private fun toTdLibSearchFilter(filter: MessageMediaSearchFilter): SearchMessagesFilter? = when (filter) {
        MessageMediaSearchFilter.ALL -> null
        MessageMediaSearchFilter.LINKS -> SearchMessagesFilterUrl()
        MessageMediaSearchFilter.DOCUMENTS -> SearchMessagesFilterDocument()
        MessageMediaSearchFilter.PHOTOS -> SearchMessagesFilterPhoto()
        MessageMediaSearchFilter.VIDEOS -> SearchMessagesFilterVideo()
        MessageMediaSearchFilter.VOICE -> SearchMessagesFilterVoiceNote()
    }

    private fun resolveDateBounds(
        range: MessageDateRangeFilter,
        customMinSec: Int,
        customMaxSec: Int
    ): Pair<Int, Int> {
        val nowSec = (System.currentTimeMillis() / 1000L).toInt()
        return when (range) {
            MessageDateRangeFilter.ANY -> 0 to 0
            MessageDateRangeFilter.TODAY -> {
                val cal = java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                }
                (cal.timeInMillis / 1000L).toInt() to 0
            }
            MessageDateRangeFilter.LAST_7_DAYS -> (nowSec - 7 * 86_400).coerceAtLeast(0) to 0
            MessageDateRangeFilter.LAST_30_DAYS -> (nowSec - 30 * 86_400).coerceAtLeast(0) to 0
            MessageDateRangeFilter.CUSTOM -> customMinSec.coerceAtLeast(0) to customMaxSec.coerceAtLeast(0)
        }
    }

    private fun containsLink(text: String): Boolean =
        text.contains("http://", ignoreCase = true) ||
            text.contains("https://", ignoreCase = true) ||
            text.contains("t.me/", ignoreCase = true) ||
            text.contains("www.", ignoreCase = true)

    private fun formatSearchFailureMessage(code: Int, rawMessage: String): String {
        val clean = rawMessage.trim()
        return when {
            code == 429 || clean.contains("FLOOD_WAIT", ignoreCase = true) ->
                "Telegram rate limit reached. Please wait a moment and retry."
            code == 403 || clean.contains("CHAT_ADMIN_REQUIRED", ignoreCase = true) ||
                clean.contains("CHANNEL_PRIVATE", ignoreCase = true) ->
                "You do not have permission to search this chat."
            clean.contains("network", ignoreCase = true) || clean.contains("offline", ignoreCase = true) ->
                "You appear to be offline. Showing cached results if available."
            else -> "Search unavailable ($code): $clean"
        }
    }

    suspend fun sendTextMessage(
        chatId: Long,
        text: String,
        replyToMessageId: Long? = null
    ): Result<Unit> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (_authState.value !is TdLibAuthState.Ready) {
            return Result.failure(IllegalStateException("Complete Telegram login before sending messages."))
        }

        val content = InputMessageText(
            text = FormattedText(trimmed, emptyArray()),
            linkPreviewOptions = null,
            clearDraft = true
        )
        return when (val res = driver.sendMessage(chatId, replyToMessageId, content)) {
            is TdlResult.Success -> {
                val msg = res.result
                rawMessages.getOrPut(chatId) { ConcurrentHashMap() }[msg.id] = msg
                publishChatMessages(chatId)
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun sendScheduledTextMessage(
        chatId: Long,
        text: String,
        sendAtEpochSec: Int,
        replyToMessageId: Long? = null
    ): Result<Unit> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (_authState.value !is TdLibAuthState.Ready) {
            return Result.failure(IllegalStateException("Complete Telegram login before scheduling messages."))
        }
        val options = MessageSendOptions(
            suggestedPostInfo = null,
            disableNotification = false,
            fromBackground = false,
            protectContent = false,
            allowPaidBroadcast = false,
            paidMessageStarCount = 0L,
            updateOrderOfInstalledStickerSets = false,
            schedulingState = MessageSchedulingStateSendAtDate(sendAtEpochSec, 0),
            effectId = 0L,
            sendingId = 0,
            onlyPreview = false
        )
        val content = InputMessageText(
            text = FormattedText(trimmed, emptyArray()),
            linkPreviewOptions = null,
            clearDraft = true
        )
        return when (val res = driver.sendMessageWithOptions(chatId, replyToMessageId, options, content)) {
            is TdlResult.Success -> {
                val msg = res.result
                rawMessages.getOrPut(chatId) { ConcurrentHashMap() }[msg.id] = msg
                publishChatMessages(chatId)
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun sendSilentTextMessage(
        chatId: Long,
        text: String,
        replyToMessageId: Long? = null
    ): Result<Unit> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (_authState.value !is TdLibAuthState.Ready) {
            return Result.failure(IllegalStateException("Complete Telegram login before sending messages."))
        }
        val options = MessageSendOptions(
            suggestedPostInfo = null,
            disableNotification = true,
            fromBackground = false,
            protectContent = false,
            allowPaidBroadcast = false,
            paidMessageStarCount = 0L,
            updateOrderOfInstalledStickerSets = false,
            schedulingState = null,
            effectId = 0L,
            sendingId = 0,
            onlyPreview = false
        )
        val content = InputMessageText(
            text = FormattedText(trimmed, emptyArray()),
            linkPreviewOptions = null,
            clearDraft = true
        )
        return when (val res = driver.sendMessageWithOptions(chatId, replyToMessageId, options, content)) {
            is TdlResult.Success -> {
                val msg = res.result
                rawMessages.getOrPut(chatId) { ConcurrentHashMap() }[msg.id] = msg
                publishChatMessages(chatId)
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun sendTypingAction(chatId: Long) {
        val driver = activeDriver ?: return
        if (_authState.value !is TdLibAuthState.Ready) return
        runCatching { driver.sendChatAction(chatId, ChatActionTyping()) }
    }

    suspend fun sendRecordingVoiceAction(chatId: Long) {
        val driver = activeDriver ?: return
        if (_authState.value !is TdLibAuthState.Ready) return
        runCatching { driver.sendChatAction(chatId, ChatActionRecordingVoiceNote()) }
    }

    suspend fun cancelChatAction(chatId: Long) {
        val driver = activeDriver ?: return
        if (_authState.value !is TdLibAuthState.Ready) return
        runCatching { driver.sendChatAction(chatId, ChatActionCancel()) }
    }

    suspend fun saveChatDraft(
        chatId: Long,
        text: String,
        replyToMessageId: Long? = null
    ): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (_authState.value !is TdLibAuthState.Ready) return Result.success(Unit)
        val draft = if (text.isBlank()) {
            null
        } else {
            DraftMessage(
                replyTo = replyToMessageId?.takeIf { it > 0L }?.let {
                    InputMessageReplyToMessage(
                        messageId = it,
                        quote = null,
                        checklistTaskId = 0,
                        pollOptionId = ""
                    )
                },
                date = (System.currentTimeMillis() / 1000L).toInt(),
                content = DraftMessageContentText(
                    text = FormattedText(text, emptyArray()),
                    linkPreviewOptions = null
                ),
                effectId = 0L,
                suggestedPostInfo = null
            )
        }
        return when (val res = driver.setChatDraftMessage(chatId, draft)) {
            is TdlResult.Success -> {
                rawChats[chatId]?.let { existing ->
                    rawChats[chatId] = copyChatWithUpdates(
                        chat = existing,
                        draftMessage = draft,
                        clearDraft = (draft == null)
                    )
                    publishSortedChats()
                }
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun setChatAutoDeleteTime(chatId: Long, ttlSec: Int): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (_authState.value !is TdLibAuthState.Ready) {
            return Result.failure(IllegalStateException("Sign in to Telegram first."))
        }
        return when (val res = driver.setChatMessageAutoDeleteTime(chatId, ttlSec.coerceAtLeast(0))) {
            is TdlResult.Success -> {
                rawChats[chatId]?.let { existing ->
                    rawChats[chatId] = copyChatWithUpdates(
                        chat = existing,
                        messageAutoDeleteTime = ttlSec.coerceAtLeast(0)
                    )
                    publishSortedChats()
                }
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun loadStickersAndSavedAnimations(): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (_authState.value !is TdLibAuthState.Ready) {
            return Result.failure(IllegalStateException("Sign in to Telegram first."))
        }
        val setsRes = driver.getInstalledStickerSets()
        if (setsRes is TdlResult.Success) {
            val loadedSets = mutableListOf<StickerSet>()
            for (info in setsRes.result.sets.take(8)) {
                val fullSet = (driver.getStickerSet(info.id) as? TdlResult.Success)?.result
                if (fullSet != null) {
                    cachedRawStickerSets[fullSet.id] = fullSet
                    loadedSets.add(fullSet)
                    fullSet.stickers.take(24).forEach { st ->
                        val previewFile = st.thumbnail?.file ?: st.sticker
                        scheduleSmallMediaDownloadIfNeeded(driver, previewFile)
                    }
                }
            }
            _installedStickerSets.value = loadedSets.map {
                TdLibDtoMappers.mapStickerSet(it, downloadedAvatarPathsByFileId)
            }
        }
        val animRes = driver.getSavedAnimations()
        if (animRes is TdlResult.Success) {
            val anims = animRes.result.animations.toList()
            synchronized(cachedRawAnimations) {
                cachedRawAnimations.clear()
                cachedRawAnimations.addAll(anims)
            }
            anims.take(30).forEach { anim ->
                val previewFile = anim.thumbnail?.file ?: anim.animation
                scheduleSmallMediaDownloadIfNeeded(driver, previewFile)
            }
            _savedAnimations.value = anims.map {
                TdLibDtoMappers.mapAnimation(it, downloadedAvatarPathsByFileId)
            }
        }
        return Result.success(Unit)
    }

    suspend fun sendSticker(
        chatId: Long,
        sticker: TdLibStickerItem,
        replyToMessageId: Long? = null
    ): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (_authState.value !is TdLibAuthState.Ready) {
            return Result.failure(IllegalStateException("Complete Telegram login before sending stickers."))
        }
        val content = InputMessageSticker(
            sticker = InputSticker(
                sticker = InputFileId(sticker.fileId),
                thumbnail = null,
                width = sticker.width.coerceAtLeast(1),
                height = sticker.height.coerceAtLeast(1)
            ),
            emoji = sticker.emoji
        )
        return when (val res = driver.sendMessage(chatId, replyToMessageId, content)) {
            is TdlResult.Success -> {
                val msg = res.result
                rawMessages.getOrPut(chatId) { ConcurrentHashMap() }[msg.id] = msg
                scheduleMessageMediaAutoDownloadIfNeeded(driver, msg)
                publishChatMessages(chatId)
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun sendSavedAnimation(
        chatId: Long,
        animation: TdLibAnimationUi,
        replyToMessageId: Long? = null
    ): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (_authState.value !is TdLibAuthState.Ready) {
            return Result.failure(IllegalStateException("Complete Telegram login before sending GIFs."))
        }
        val content = InputMessageAnimation(
            animation = InputAnimation(
                animation = InputFileId(animation.fileId),
                thumbnail = null,
                addedStickerFileIds = intArrayOf(),
                duration = animation.durationSec,
                width = animation.width.coerceAtLeast(1),
                height = animation.height.coerceAtLeast(1)
            ),
            caption = FormattedText("", emptyArray()),
            showCaptionAboveMedia = false,
            hasSpoiler = false
        )
        return when (val res = driver.sendMessage(chatId, replyToMessageId, content)) {
            is TdlResult.Success -> {
                val msg = res.result
                rawMessages.getOrPut(chatId) { ConcurrentHashMap() }[msg.id] = msg
                scheduleMessageMediaAutoDownloadIfNeeded(driver, msg)
                publishChatMessages(chatId)
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun loadFolderChats(folderId: Int): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (_authState.value !is TdLibAuthState.Ready) return Result.success(Unit)
        val folderList = ChatListFolder(folderId)
        driver.loadChats(folderList, 50)
        return when (val res = driver.getChats(folderList, 50)) {
            is TdlResult.Success -> {
                val ids = res.result.chatIds.toSet()
                _folderChatIds.value = _folderChatIds.value + (folderId to ids)
                for (id in ids) {
                    val chat = rawChats[id]
                        ?: (driver.getChat(id) as? TdlResult.Success)?.result?.also { rawChats[it.id] = it }
                    if (chat != null) {
                        hydrateChatPeerMetadata(driver, chat)
                    }
                }
                publishSortedChats()
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    private fun scheduleSmallMediaDownloadIfNeeded(driver: TdLibSessionDriver, file: File?) {
        if (file == null) return
        val completed = TdLibDtoMappers.completedFilePath(file)
        if (completed != null) {
            downloadedAvatarPathsByFileId[file.id] = completed
            return
        }
        if (downloadedAvatarPathsByFileId.containsKey(file.id)) return
        if (file.local.canBeDownloaded && !file.local.isDownloadingCompleted && autoDownloadAttemptedIds.add(file.id)) {
            scope.launch {
                if (driver !== activeDriver) return@launch
                val dl = runCatching { driver.downloadFile(file.id, priority = 8) }.getOrNull()
                if (dl is TdlResult.Success && driver === activeDriver) {
                    handleFileUpdate(dl.result)
                } else {
                    autoDownloadAttemptedIds.remove(file.id)
                }
            }
        }
    }

    suspend fun createPoll(
        chatId: Long,
        question: String,
        options: List<String>,
        allowsMultipleAnswers: Boolean = false,
        isAnonymous: Boolean = true
    ): Result<Unit> {
        val cleanQuestion = question.trim()
        val cleanOptions = options.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanQuestion.isEmpty() || cleanOptions.size < 2) {
            return Result.failure(IllegalArgumentException("Enter a question and at least 2 poll options."))
        }
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val content = InputMessagePoll(
            question = FormattedText(cleanQuestion, emptyArray()),
            options = cleanOptions.map { InputPollOption(FormattedText(it, emptyArray()), null) }.toTypedArray(),
            description = FormattedText("", emptyArray()),
            media = null,
            isAnonymous = isAnonymous,
            allowsMultipleAnswers = allowsMultipleAnswers,
            allowsRevoting = true,
            membersOnly = false,
            countryCodes = emptyArray(),
            shuffleOptions = false,
            hideResultsUntilCloses = false,
            type = InputPollTypeRegular(false),
            openPeriod = 0,
            closeDate = 0,
            isClosed = false
        )
        return when (val res = driver.sendMessage(chatId, null, content)) {
            is TdlResult.Success -> {
                val msg = res.result
                rawMessages.getOrPut(chatId) { ConcurrentHashMap() }[msg.id] = msg
                publishChatMessages(chatId)
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun startBot(
        chatId: Long,
        botUserId: Long,
        parameter: String = ""
    ): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        return when (val res = driver.sendBotStartMessage(botUserId, chatId, parameter)) {
            is TdlResult.Success -> {
                val msg = res.result
                rawMessages.getOrPut(chatId) { ConcurrentHashMap() }[msg.id] = msg
                publishChatMessages(chatId)
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun pressInlineButton(
        chatId: Long,
        messageId: Long,
        button: MessageInlineButtonUi
    ): Result<InlineButtonOutcome> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        return when (button.kind) {
            InlineButtonKind.CALLBACK -> {
                val bytes = TdBase64.decode(button.callbackDataBase64.orEmpty())
                when (val res = driver.getCallbackQueryAnswer(chatId, messageId, CallbackQueryPayloadData(bytes))) {
                    is TdlResult.Success -> {
                        val ans = res.result
                        if (ans.url.isNotBlank()) {
                            Result.success(InlineButtonOutcome.OpenUrl(ans.url))
                        } else {
                            Result.success(
                                InlineButtonOutcome.Banner(
                                    message = ans.text.ifBlank { "Action processed by bot" },
                                    isAlert = ans.showAlert
                                )
                            )
                        }
                    }
                    is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
                }
            }
            InlineButtonKind.WEB_APP -> {
                val msg = rawMessages[chatId]?.get(messageId)
                val botUid = msg?.viaBotUserId?.takeIf { it > 0L }
                    ?: (rawChats[chatId]?.type as? ChatTypePrivate)?.userId
                    ?: 0L
                openBotWebApp(chatId, botUid, button.url.orEmpty(), button.text).map {
                    InlineButtonOutcome.OpenWebApp(it)
                }
            }
            InlineButtonKind.URL, InlineButtonKind.LOGIN_URL -> {
                val url = button.url.orEmpty()
                if (url.isBlank()) Result.failure(IllegalArgumentException("Button has no URL."))
                else Result.success(InlineButtonOutcome.OpenUrl(url))
            }
            InlineButtonKind.SWITCH_INLINE -> {
                val msg = rawMessages[chatId]?.get(messageId)
                val botUid = msg?.viaBotUserId?.takeIf { it > 0L }
                    ?: (rawChats[chatId]?.type as? ChatTypePrivate)?.userId
                val username = botUid?.let { rawUsers[it]?.usernames?.activeUsernames?.firstOrNull() }
                val prefix = if (!username.isNullOrBlank()) "@$username " else ""
                val q = button.switchInlineQuery.orEmpty()
                Result.success(InlineButtonOutcome.InsertText("$prefix$q".trim() + " "))
            }
            InlineButtonKind.COPY_TEXT -> {
                Result.success(InlineButtonOutcome.Copied(button.copyText ?: button.text))
            }
            InlineButtonKind.USER -> {
                val uid = button.userId ?: return Result.failure(IllegalArgumentException("Missing user ID."))
                openOrCreatePrivateChat(uid).map { InlineButtonOutcome.OpenChat(it.toChatSummary()) }
            }
            InlineButtonKind.UNSUPPORTED -> {
                Result.success(InlineButtonOutcome.Banner("This bot button type is handled inside official Telegram."))
            }
        }
    }

    suspend fun openBotWebApp(
        chatId: Long,
        botUserId: Long,
        url: String,
        title: String = "Telegram Mini App"
    ): Result<TelegramWebAppLaunch> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (botUserId == 0L && url.startsWith("https://", ignoreCase = true)) {
            return Result.success(TelegramWebAppLaunch(launchId = 0L, url = url, title = title, botUserId = 0L))
        }
        return when (val res = driver.openWebApp(chatId, botUserId, url)) {
            is TdlResult.Success -> {
                val info = res.result
                val launchUrl = info.url.url.ifBlank { url }
                Result.success(
                    TelegramWebAppLaunch(
                        launchId = info.launchId,
                        url = launchUrl,
                        title = title,
                        botUserId = botUserId
                    )
                )
            }
            is TdlResult.Failure -> {
                if (url.startsWith("https://", ignoreCase = true)) {
                    Result.success(TelegramWebAppLaunch(launchId = 0L, url = url, title = title, botUserId = botUserId))
                } else {
                    Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
                }
            }
        }
    }

    suspend fun closeBotWebApp(launchId: Long) {
        if (launchId > 0L) {
            runCatching { activeDriver?.closeWebApp(launchId) }
        }
    }

    suspend fun openMainMiniApp(
        botUserId: Long,
        chatId: Long = 0L,
        startParam: String = "",
        title: String = "Mini App"
    ): Result<TelegramWebAppLaunch> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val resolvedChatId = when {
            chatId != 0L -> chatId
            botUserId > 0L -> rawChats.values.firstOrNull { (it.type as? ChatTypePrivate)?.userId == botUserId }?.id
                ?: (driver.createPrivateChat(botUserId) as? TdlResult.Success)?.result?.also { rawChats[it.id] = it }?.id
                ?: 0L
            else -> 0L
        }
        if (resolvedChatId == 0L || botUserId <= 0L) {
            return Result.failure(IllegalArgumentException("Bot chat not available to launch Mini App."))
        }
        val mainRes = driver.getMainWebApp(resolvedChatId, botUserId, startParam)
        if (mainRes is TdlResult.Success) {
            val url = mainRes.result.url.url
            if (url.isNotBlank() && !isTelegramHostUrl(url) && !url.startsWith("tg://", ignoreCase = true)) {
                return Result.success(
                    TelegramWebAppLaunch(
                        launchId = 0L,
                        url = url,
                        title = title,
                        botUserId = botUserId
                    )
                )
            }
        }
        val fullInfo = (driver.getUserFullInfo(botUserId) as? TdlResult.Success)?.result
        val menuUrl = fullInfo?.botInfo?.menuButton?.url?.takeIf {
            it.isNotBlank() && !isTelegramHostUrl(it) && !it.startsWith("tg://", ignoreCase = true)
        }
        if (menuUrl != null) {
            return openBotWebApp(resolvedChatId, botUserId, menuUrl, title)
        }
        val err = mainRes as? TdlResult.Failure
        return Result.failure(
            IllegalStateException(
                err?.let { "Mini App unavailable (${it.code}): ${it.message}" }
                    ?: "This bot does not have an interactive Mini App configured."
            )
        )
    }

    suspend fun addBotToChat(botUserId: Long, targetChatId: Long): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (botUserId <= 0L || targetChatId == 0L) {
            return Result.failure(IllegalArgumentException("Select a valid group or channel."))
        }
        return driver.setChatMemberStatus(targetChatId, botUserId, ChatMemberStatusMember(0)).toUnitResult()
    }

    suspend fun votePoll(chatId: Long, messageId: Long, optionIndex: Int): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val poll = (rawMessages[chatId]?.get(messageId)?.content as? MessagePoll)?.poll
        val nextIds = if (poll != null && poll.allowsMultipleAnswers) {
            val current = poll.options.mapIndexedNotNull { idx, opt -> if (opt.isChosen) idx else null }.toMutableSet()
            if (!current.add(optionIndex)) current.remove(optionIndex)
            current.sorted().toIntArray()
        } else {
            val alreadyChosen = poll?.options?.getOrNull(optionIndex)?.isChosen == true
            if (poll != null && alreadyChosen && poll.allowsRevoting) intArrayOf() else intArrayOf(optionIndex)
        }
        return driver.setPollAnswer(chatId, messageId, nextIds).toUnitResult()
    }

    suspend fun translateMessageText(text: String, targetLanguageCode: String): Result<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Nothing to translate."))
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        return when (val res = driver.translateText(FormattedText(clean, emptyArray()), targetLanguageCode)) {
            is TdlResult.Success -> Result.success(res.result.text)
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun resolveAndOpenTelegramLink(rawInput: String): Result<TelegramLinkResolution> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Empty link or username."))
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))

        // Direct @username handle
        if (trimmed.startsWith("@") && !trimmed.contains(' ')) {
            val username = trimmed.removePrefix("@").substringBefore("?").substringBefore("/")
            return openPublicUsernameChat(driver, username, startParam = null)
        }

        val normalizedUrl = normalizeTelegramOrWebUrl(trimmed)
        val isTelegramScheme = normalizedUrl.startsWith("tg://", ignoreCase = true)
        val isTelegramWeb = isTelegramHostUrl(normalizedUrl)

        if (!isTelegramScheme && !isTelegramWeb) {
            return Result.success(TelegramLinkResolution.OpenExternalUrl(normalizedUrl))
        }

        // Direct tg://user?id=123456 resolution inside app
        if (normalizedUrl.startsWith("tg://user", ignoreCase = true)) {
            val uid = extractQueryParam(normalizedUrl, "id")?.toLongOrNull()
            if (uid != null && uid > 0L) {
                return openOrCreatePrivateChat(uid).map { TelegramLinkResolution.OpenChat(it.toChatSummary()) }
            }
        }

        // First ask TDLib's canonical getInternalLinkType
        val internalRes = runCatching { driver.getInternalLinkType(normalizedUrl) }.getOrNull()
        if (internalRes is TdlResult.Success) {
            when (val linkType = internalRes.result) {
                is InternalLinkTypeBotStart -> {
                    return openPublicUsernameChat(
                        driver = driver,
                        username = linkType.botUsername,
                        startParam = linkType.startParameter.takeIf { it.isNotBlank() },
                        forceStartBot = linkType.autostart || linkType.startParameter.isNotBlank()
                    )
                }
                is InternalLinkTypeBotStartInGroup -> {
                    return openPublicUsernameChat(
                        driver = driver,
                        username = linkType.botUsername,
                        startParam = linkType.startParameter.takeIf { it.isNotBlank() },
                        forceStartBot = false
                    )
                }
                is InternalLinkTypePublicChat -> {
                    val startAppParam = extractQueryParam(normalizedUrl, "startapp")
                    if (startAppParam != null) {
                        return launchPublicBotMiniAppOrChat(
                            driver = driver,
                            username = linkType.chatUsername,
                            shortAppName = extractShortAppNameFromTelegramUrl(normalizedUrl),
                            startAppParam = startAppParam
                        )
                    }
                    val shortApp = extractShortAppNameFromTelegramUrl(normalizedUrl)
                    if (!shortApp.isNullOrBlank()) {
                        return launchPublicBotMiniAppOrChat(
                            driver = driver,
                            username = linkType.chatUsername,
                            shortAppName = shortApp,
                            startAppParam = ""
                        )
                    }
                    val startFromQuery = extractQueryParam(normalizedUrl, "start")
                    return openPublicUsernameChat(
                        driver = driver,
                        username = linkType.chatUsername,
                        startParam = startFromQuery
                    )
                }
                is InternalLinkTypeUserPhoneNumber -> {
                    val phone = linkType.phoneNumber.trim()
                    if (phone.isNotEmpty()) {
                        val userRes = driver.searchUserByPhoneNumber(phone)
                        if (userRes is TdlResult.Success) {
                            rawUsers[userRes.result.id] = userRes.result
                            return openOrCreatePrivateChat(userRes.result.id).map {
                                TelegramLinkResolution.OpenChat(it.toChatSummary())
                            }
                        }
                    }
                    return Result.success(TelegramLinkResolution.Notice("No Telegram account found for $phone."))
                }
                is InternalLinkTypeChatInvite -> {
                    return joinInviteLinkChat(driver, linkType.inviteLink.ifBlank { normalizedUrl })
                }
                is InternalLinkTypeWebApp -> {
                    return launchPublicBotMiniAppOrChat(
                        driver = driver,
                        username = linkType.botUsername,
                        shortAppName = linkType.webAppShortName,
                        startAppParam = linkType.startParameter
                    )
                }
                is InternalLinkTypeMainWebApp -> {
                    return launchPublicBotMiniAppOrChat(
                        driver = driver,
                        username = linkType.botUsername,
                        shortAppName = null,
                        startAppParam = linkType.startParameter
                    )
                }
                is InternalLinkTypeAttachmentMenuBot -> {
                    val chatRes = openPublicUsernameChat(driver, linkType.botUsername, startParam = null)
                    val openChat = chatRes.getOrNull() as? TelegramLinkResolution.OpenChat
                    val chatId = openChat?.chat?.id?.toLongOrNull()
                    val botUid = chatId?.let { (rawChats[it]?.type as? ChatTypePrivate)?.userId } ?: 0L
                    if (chatId != null && botUid > 0L) {
                        val url = linkType.url.takeIf { it.startsWith("https://", ignoreCase = true) }
                        if (url != null) {
                            val webRes = openBotWebApp(chatId, botUid, url, openChat.chat.title)
                            if (webRes.isSuccess) {
                                return Result.success(TelegramLinkResolution.OpenWebApp(webRes.getOrThrow()))
                            }
                        } else {
                            val webRes = openMainMiniApp(botUid, chatId, "", openChat.chat.title)
                            if (webRes.isSuccess) {
                                return Result.success(TelegramLinkResolution.OpenWebApp(webRes.getOrThrow()))
                            }
                        }
                    }
                    return chatRes
                }
                is InternalLinkTypeMessage -> {
                    val fallbackUser = extractUsernameFromTelegramUrl(linkType.url.ifBlank { normalizedUrl })
                    if (!fallbackUser.isNullOrBlank()) {
                        return openPublicUsernameChat(driver, fallbackUser, startParam = null)
                    }
                    val targetUrl = linkType.url.ifBlank { normalizedUrl }
                    return if (isTelegramHostUrl(targetUrl) || targetUrl.startsWith("tg://", ignoreCase = true)) {
                        Result.success(TelegramLinkResolution.Notice("Opened private Telegram link reference: $targetUrl"))
                    } else {
                        Result.success(TelegramLinkResolution.OpenExternalUrl(targetUrl))
                    }
                }
                else -> Unit
            }
        }

        // Pure-Kotlin URL fallback for invite links, tg://resolve, t.me/bot?start=..., t.me/bot?startapp=..., t.me/bot/app...
        if (normalizedUrl.contains("joinchat/", ignoreCase = true) ||
            normalizedUrl.contains("t.me/+", ignoreCase = true) ||
            normalizedUrl.startsWith("tg://join", ignoreCase = true)
        ) {
            return joinInviteLinkChat(driver, normalizedUrl)
        }

        if (normalizedUrl.startsWith("tg://resolve", ignoreCase = true)) {
            val phone = extractQueryParam(normalizedUrl, "phone")?.trim()
            if (!phone.isNullOrBlank()) {
                val userRes = driver.searchUserByPhoneNumber(phone)
                if (userRes is TdlResult.Success) {
                    rawUsers[userRes.result.id] = userRes.result
                    return openOrCreatePrivateChat(userRes.result.id).map {
                        TelegramLinkResolution.OpenChat(it.toChatSummary())
                    }
                }
            }
        }

        val parsedUsername = extractUsernameFromTelegramUrl(normalizedUrl)
        if (!parsedUsername.isNullOrBlank()) {
            val startAppParam = extractQueryParam(normalizedUrl, "startapp")
            val shortAppName = extractShortAppNameFromTelegramUrl(normalizedUrl)
            if (startAppParam != null || !shortAppName.isNullOrBlank()) {
                return launchPublicBotMiniAppOrChat(
                    driver = driver,
                    username = parsedUsername,
                    shortAppName = shortAppName,
                    startAppParam = startAppParam.orEmpty()
                )
            }
            val startParam = extractQueryParam(normalizedUrl, "start")
            return openPublicUsernameChat(driver, parsedUsername, startParam = startParam)
        }

        // Never bounce Telegram URLs (t.me / telegram.me / tg://) out to the external Telegram app
        return Result.success(TelegramLinkResolution.Notice("Could not resolve Telegram link in-app: $trimmed"))
    }

    private suspend fun launchPublicBotMiniAppOrChat(
        driver: TdLibSessionDriver,
        username: String,
        shortAppName: String?,
        startAppParam: String
    ): Result<TelegramLinkResolution> {
        val chatRes = openPublicUsernameChat(driver, username, startParam = null)
        val openChat = chatRes.getOrNull() as? TelegramLinkResolution.OpenChat ?: return chatRes
        val chatId = openChat.chat.id.toLongOrNull() ?: return chatRes
        val botUid = (rawChats[chatId]?.type as? ChatTypePrivate)?.userId ?: 0L
        if (botUid <= 0L) return chatRes

        if (!shortAppName.isNullOrBlank()) {
            val linkUrlRes = driver.getWebAppLinkUrl(chatId, botUid, shortAppName, startAppParam)
            if (linkUrlRes is TdlResult.Success) {
                val launchUrl = linkUrlRes.result.url
                if (launchUrl.isNotBlank() && !isTelegramHostUrl(launchUrl) && !launchUrl.startsWith("tg://", ignoreCase = true)) {
                    return Result.success(
                        TelegramLinkResolution.OpenWebApp(
                            TelegramWebAppLaunch(
                                launchId = 0L,
                                url = launchUrl,
                                title = openChat.chat.title.ifBlank { shortAppName },
                                botUserId = botUid
                            )
                        )
                    )
                }
            }
        }

        val mainWebRes = openMainMiniApp(
            botUserId = botUid,
            chatId = chatId,
            startParam = startAppParam,
            title = openChat.chat.title.ifBlank { username }
        )
        if (mainWebRes.isSuccess) {
            return Result.success(TelegramLinkResolution.OpenWebApp(mainWebRes.getOrThrow()))
        }

        val fallbackNotice = mainWebRes.exceptionOrNull()?.message
            ?: "Opened @$username in chat."
        return Result.success(
            TelegramLinkResolution.OpenChat(
                chat = openChat.chat,
                notice = fallbackNotice
            )
        )
    }

    private suspend fun openPublicUsernameChat(
        driver: TdLibSessionDriver,
        username: String,
        startParam: String?,
        forceStartBot: Boolean = false
    ): Result<TelegramLinkResolution> {
        val clean = username.trim().removePrefix("@")
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Invalid Telegram username."))
        return when (val res = driver.searchPublicChat(clean)) {
            is TdlResult.Success -> {
                val chat = res.result
                rawChats[chat.id] = chat
                hydrateChatPeerMetadata(driver, chat)
                val botUid = (chat.type as? ChatTypePrivate)?.userId
                    ?.takeIf { rawUsers[it]?.type is UserTypeBot }
                if (botUid != null && (forceStartBot || !startParam.isNullOrBlank())) {
                    startBot(chat.id, botUid, startParam.orEmpty())
                }
                publishSortedChats()
                val notice = if (botUid != null && !startParam.isNullOrBlank()) {
                    "Opened @$clean and ran /start $startParam"
                } else null
                Result.success(TelegramLinkResolution.OpenChat(mapChatWithAvatars(chat).toChatSummary(), notice))
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("Could not open @$clean: ${res.message}"))
        }
    }

    private suspend fun joinInviteLinkChat(
        driver: TdLibSessionDriver,
        inviteLink: String
    ): Result<TelegramLinkResolution> {
        return when (val res = driver.joinChatByInviteLink(inviteLink)) {
            is TdlResult.Success -> {
                when (val joinResult = res.result) {
                    is ChatJoinResultSuccess -> {
                        val chat = (driver.getChat(joinResult.chatId) as? TdlResult.Success)?.result
                            ?: rawChats[joinResult.chatId]
                        if (chat != null) {
                            rawChats[chat.id] = chat
                            hydrateChatPeerMetadata(driver, chat)
                            publishSortedChats()
                            Result.success(
                                TelegramLinkResolution.OpenChat(
                                    chat = mapChatWithAvatars(chat).toChatSummary(),
                                    notice = "Joined ${chat.title}"
                                )
                            )
                        } else {
                            Result.success(TelegramLinkResolution.Notice("Joined chat successfully."))
                        }
                    }
                    is ChatJoinResultRequestSent ->
                        Result.success(TelegramLinkResolution.Notice("Join request sent for admin approval."))
                    else ->
                        Result.success(TelegramLinkResolution.Notice("Unable to join via this invite link."))
                }
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("Invite link error (${res.code}): ${res.message}"))
        }
    }

    private fun normalizeTelegramOrWebUrl(raw: String): String {
        val clean = raw.trim()
        return when {
            clean.startsWith("tg://", ignoreCase = true) ||
                clean.startsWith("https://", ignoreCase = true) ||
                clean.startsWith("http://", ignoreCase = true) -> clean
            clean.startsWith("t.me/", ignoreCase = true) ||
                clean.startsWith("telegram.me/", ignoreCase = true) ||
                clean.startsWith("telegram.dog/", ignoreCase = true) -> "https://$clean"
            else -> "https://$clean"
        }
    }

    private fun isTelegramHostUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.startsWith("https://t.me/") ||
            lower.startsWith("http://t.me/") ||
            lower.startsWith("https://telegram.me/") ||
            lower.startsWith("http://telegram.me/") ||
            lower.startsWith("https://telegram.dog/") ||
            lower.startsWith("http://telegram.dog/")
    }

    private fun extractUsernameFromTelegramUrl(url: String): String? {
        if (url.startsWith("tg://resolve", ignoreCase = true)) {
            return extractQueryParam(url, "domain")?.removePrefix("@")?.takeIf { it.isNotBlank() }
        }
        val withoutScheme = url.substringAfter("://", url)
        val path = withoutScheme.substringAfter('/', "").substringBefore('?')
        val segments = path.split('/').filter { it.isNotBlank() }
        val firstSegment = segments.firstOrNull().orEmpty()
        if (firstSegment.isBlank() ||
            firstSegment.startsWith("+") ||
            firstSegment.equals("joinchat", ignoreCase = true) ||
            firstSegment.equals("c", ignoreCase = true) ||
            firstSegment.equals("addstickers", ignoreCase = true) ||
            firstSegment.equals("addemoji", ignoreCase = true) ||
            firstSegment.equals("addlist", ignoreCase = true) ||
            firstSegment.equals("proxy", ignoreCase = true) ||
            firstSegment.equals("socks", ignoreCase = true)
        ) {
            return null
        }
        if (firstSegment.equals("s", ignoreCase = true)) {
            return segments.getOrNull(1)?.removePrefix("@")?.takeIf { it.isNotBlank() }
        }
        return firstSegment.removePrefix("@")
    }

    private fun extractShortAppNameFromTelegramUrl(url: String): String? {
        if (url.startsWith("tg://resolve", ignoreCase = true)) {
            return extractQueryParam(url, "appname")?.takeIf { it.isNotBlank() }
        }
        val withoutScheme = url.substringAfter("://", url)
        val path = withoutScheme.substringAfter('/', "").substringBefore('?')
        val segments = path.split('/').filter { it.isNotBlank() }
        if (segments.size < 2) return null
        val first = segments[0]
        val second = segments[1]
        if (first.equals("s", ignoreCase = true) ||
            first.equals("c", ignoreCase = true) ||
            first.equals("joinchat", ignoreCase = true) ||
            first.startsWith("+") ||
            second.toLongOrNull() != null
        ) {
            return null
        }
        return second
    }

    private fun extractQueryParam(url: String, key: String): String? {
        val query = url.substringAfter('?', "")
        if (query.isBlank()) return null
        return query.split('&')
            .firstNotNullOfOrNull { pair ->
                val k = pair.substringBefore('=')
                if (k.equals(key, ignoreCase = true)) {
                    val rawVal = pair.substringAfter('=', "")
                    runCatching {
                        java.net.URLDecoder.decode(rawVal, Charsets.UTF_8.name())
                    }.getOrDefault(rawVal)
                } else null
            }
    }

    suspend fun editMessageText(chatId: Long, messageId: Long, newText: String): Result<Unit> {
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Edited text cannot be empty."))
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        return when (val res = driver.editMessageText(chatId, messageId, trimmed)) {
            is TdlResult.Success -> {
                rawMessages.getOrPut(chatId) { ConcurrentHashMap() }[res.result.id] = res.result
                publishChatMessages(chatId)
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun deleteMessages(chatId: Long, messageIds: LongArray, revokeForAll: Boolean = true): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        return when (val res = driver.deleteMessages(chatId, messageIds, revokeForAll)) {
            is TdlResult.Success -> {
                val map = rawMessages[chatId]
                if (map != null) {
                    messageIds.forEach { map.remove(it) }
                    publishChatMessages(chatId)
                }
                val accountId = currentSessionAccountId
                val removedIds = messageIds.toList()
                scope.launch {
                    runCatching { localCacheStore.deleteMessages(accountId, chatId, removedIds) }
                }
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun toggleReaction(chatId: Long, messageId: Long, emoji: String, alreadyChosen: Boolean): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val res = if (alreadyChosen) {
            driver.removeMessageReaction(chatId, messageId, emoji)
        } else {
            driver.addMessageReaction(chatId, messageId, emoji)
        }
        return res.toUnitResult()
    }

    suspend fun pinMessage(chatId: Long, messageId: Long): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        return driver.pinChatMessage(chatId, messageId).toUnitResult()
    }

    suspend fun unpinMessage(chatId: Long, messageId: Long): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        return driver.unpinChatMessage(chatId, messageId).toUnitResult()
    }

    suspend fun toggleChatPinned(chatId: Long, currentlyPinned: Boolean): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val list = if (archivedChatIds.contains(chatId)) ChatListArchive() else ChatListMain()
        return driver.toggleChatIsPinned(list, chatId, !currentlyPinned).toUnitResult()
    }

    suspend fun setChatArchived(chatId: Long, archived: Boolean): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val targetList = if (archived) ChatListArchive() else ChatListMain()
        val res = driver.addChatToList(chatId, targetList)
        if (res is TdlResult.Success) {
            if (archived) archivedChatIds.add(chatId) else archivedChatIds.remove(chatId)
            publishSortedChats()
        }
        return res.toUnitResult()
    }

    suspend fun setChatMuted(chatId: Long, muted: Boolean): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val existing = rawChats[chatId]?.notificationSettings
        val settings = ChatNotificationSettings(
            useDefaultMuteFor = false,
            muteFor = if (muted) Int.MAX_VALUE else 0,
            useDefaultSound = existing?.useDefaultSound ?: true,
            soundId = existing?.soundId ?: 0L,
            useDefaultShowPreview = existing?.useDefaultShowPreview ?: true,
            showPreview = existing?.showPreview ?: true,
            useDefaultMuteStories = existing?.useDefaultMuteStories ?: true,
            muteStories = existing?.muteStories ?: false,
            useDefaultStorySound = existing?.useDefaultStorySound ?: true,
            storySoundId = existing?.storySoundId ?: 0L,
            useDefaultShowStoryPoster = existing?.useDefaultShowStoryPoster ?: true,
            showStoryPoster = existing?.showStoryPoster ?: true,
            useDefaultDisablePinnedMessageNotifications = existing?.useDefaultDisablePinnedMessageNotifications ?: true,
            disablePinnedMessageNotifications = existing?.disablePinnedMessageNotifications ?: false,
            useDefaultDisableMentionNotifications = existing?.useDefaultDisableMentionNotifications ?: true,
            disableMentionNotifications = existing?.disableMentionNotifications ?: false
        )
        return driver.setChatNotificationSettings(chatId, settings).toUnitResult()
    }

    suspend fun forwardMessages(
        targetChatId: Long,
        fromChatId: Long,
        messageIds: LongArray
    ): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (messageIds.isEmpty()) return Result.failure(IllegalArgumentException("No messages selected to forward."))
        return when (val res = driver.forwardMessages(targetChatId, fromChatId, messageIds)) {
            is TdlResult.Success -> {
                val map = rawMessages.getOrPut(targetChatId) { ConcurrentHashMap() }
                res.result.messages.filterNotNull().forEach { map[it.id] = it }
                publishChatMessages(targetChatId)
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun sendVoiceNote(
        chatId: Long,
        clip: RecordedVoiceClip,
        replyToMessageId: Long? = null
    ): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (_authState.value !is TdLibAuthState.Ready) {
            return Result.failure(IllegalStateException("Complete Telegram login before sending voice notes."))
        }
        val content = InputMessageVoiceNote(
            voiceNote = InputVoiceNote(
                voiceNote = InputFileLocal(clip.filePath),
                duration = clip.durationSec.coerceAtLeast(1),
                waveform = clip.waveform
            ),
            caption = null,
            selfDestructType = null
        )
        return when (val res = driver.sendMessage(chatId, replyToMessageId, content)) {
            is TdlResult.Success -> {
                val msg = res.result
                rawMessages.getOrPut(chatId) { ConcurrentHashMap() }[msg.id] = msg
                publishChatMessages(chatId)
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun sendMediaFromUri(
        chatId: Long,
        uri: Uri,
        caption: String = ""
    ): Result<TdLibFileTransfer> {
        val sourceKey = uri.toString()
        val dedupeKey = "$chatId:$sourceKey"
        if (hasActiveTransferForSource(sourceKey, chatId) || !activeUploadUriKeys.add(dedupeKey)) {
            return Result.failure(IllegalStateException("This file is already uploading to the selected Telegram chat."))
        }
        return try {
            val staged = mediaStaging.prepareMediaForTdLib(uri, environment.stagingDir)
            sendPreparedMediaLocked(chatId, sourceKey, staged, caption)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            activeUploadUriKeys.remove(dedupeKey)
        }
    }

    internal suspend fun sendPreparedMedia(
        chatId: Long,
        sourceKey: String,
        staged: StagedTdLibMedia,
        caption: String = ""
    ): Result<TdLibFileTransfer> {
        val dedupeKey = "$chatId:$sourceKey"
        if (hasActiveTransferForSource(sourceKey, chatId) || !activeUploadUriKeys.add(dedupeKey)) {
            return Result.failure(IllegalStateException("This file is already uploading to the selected Telegram chat."))
        }
        return try {
            sendPreparedMediaLocked(chatId, sourceKey, staged, caption)
        } finally {
            activeUploadUriKeys.remove(dedupeKey)
        }
    }

    private suspend fun sendPreparedMediaLocked(
        chatId: Long,
        sourceKey: String,
        staged: StagedTdLibMedia,
        caption: String
    ): Result<TdLibFileTransfer> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (_authState.value !is TdLibAuthState.Ready) {
            return Result.failure(IllegalStateException("Complete Telegram login before uploading media."))
        }
        val content = staged.toInputMessageContent(caption)
        return when (val res = driver.sendMessage(chatId, null, content)) {
            is TdlResult.Success -> {
                val msg = res.result
                rawMessages.getOrPut(chatId) { ConcurrentHashMap() }[msg.id] = msg
                publishChatMessages(chatId)

                val mapped = TdLibDtoMappers.mapMessage(msg, rawUsers, rawChats, rawChats[chatId]?.lastReadOutboxMessageId ?: 0L)
                val fileId = mapped.media?.fileId ?: msg.id.toInt()
                val completedImmediately = mapped.media?.isUploadingCompleted == true
                if (completedImmediately) {
                    if (staged.isTemporaryCopy) {
                        mediaStaging.cleanupStagedFile(staged.localPath, environment.stagingDir)
                    }
                } else {
                    val msgKey = chatId to msg.id
                    messageIdToTransferFileId[msgKey] = fileId
                    fileIdToMessageKey[fileId] = msgKey
                    if (staged.isTemporaryCopy) {
                        stagedPathsByFileId[fileId] = staged.localPath
                    }
                }
                val transfer = TdLibFileTransfer(
                    fileId = fileId,
                    chatId = chatId,
                    fileName = staged.fileName,
                    mimeType = staged.mimeType,
                    direction = TdLibTransferDirection.UPLOAD,
                    totalBytes = max(staged.sizeBytes, 1L),
                    transferredBytes = mapped.media?.uploadedBytes ?: if (completedImmediately) staged.sizeBytes else 0L,
                    speedBytesPerSec = 0.0,
                    etaSeconds = 0L,
                    isActive = !completedImmediately,
                    isCompleted = completedImmediately,
                    localPath = staged.localPath,
                    sourceUri = sourceKey
                )
                upsertTransfer(transfer)
                Result.success(transfer)
            }
            is TdlResult.Failure -> {
                if (staged.isTemporaryCopy && !sourceKey.startsWith("file://")) {
                    mediaStaging.cleanupStagedFile(staged.localPath, environment.stagingDir)
                }
                Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
            }
        }
    }

    suspend fun preliminaryUploadFromUri(uri: Uri): Result<TdLibFileTransfer> {
        val sourceKey = uri.toString()
        val dedupeKey = "preliminary:$sourceKey"
        if (hasActiveTransferForSource(sourceKey, null) || !activeUploadUriKeys.add(dedupeKey)) {
            return Result.failure(IllegalStateException("This file is already queued for TDLib upload."))
        }
        return try {
            val staged = mediaStaging.prepareMediaForTdLib(uri, environment.stagingDir)
            preliminaryUploadPreparedMediaLocked(sourceKey, staged)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            activeUploadUriKeys.remove(dedupeKey)
        }
    }

    internal suspend fun preliminaryUploadPreparedMedia(
        sourceKey: String,
        staged: StagedTdLibMedia
    ): Result<TdLibFileTransfer> {
        val dedupeKey = "preliminary:$sourceKey"
        if (hasActiveTransferForSource(sourceKey, null) || !activeUploadUriKeys.add(dedupeKey)) {
            return Result.failure(IllegalStateException("This file is already queued for TDLib upload."))
        }
        return try {
            preliminaryUploadPreparedMediaLocked(sourceKey, staged)
        } finally {
            activeUploadUriKeys.remove(dedupeKey)
        }
    }

    private suspend fun preliminaryUploadPreparedMediaLocked(
        sourceKey: String,
        staged: StagedTdLibMedia
    ): Result<TdLibFileTransfer> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (_authState.value !is TdLibAuthState.Ready) {
            return Result.failure(IllegalStateException("Sign in to Telegram before starting a TDLib upload."))
        }
        return when (val res = driver.preliminaryUploadFile(staged.localPath, staged.tdFileType, priority = 16)) {
            is TdlResult.Success -> {
                val file = res.result
                if (staged.isTemporaryCopy) {
                    stagedPathsByFileId[file.id] = staged.localPath
                }
                val transfer = TdLibFileTransfer(
                    fileId = file.id,
                    chatId = null,
                    fileName = staged.fileName,
                    mimeType = staged.mimeType,
                    direction = TdLibTransferDirection.UPLOAD,
                    totalBytes = maxOf(file.expectedSize, file.size, staged.sizeBytes, 1L),
                    transferredBytes = file.remote.uploadedSize,
                    speedBytesPerSec = 0.0,
                    etaSeconds = 0L,
                    isActive = file.remote.isUploadingActive || !file.remote.isUploadingCompleted,
                    isCompleted = file.remote.isUploadingCompleted,
                    localPath = staged.localPath,
                    sourceUri = sourceKey
                )
                upsertTransfer(transfer)
                Result.success(transfer)
            }
            is TdlResult.Failure -> {
                if (staged.isTemporaryCopy && !sourceKey.startsWith("file://")) {
                    mediaStaging.cleanupStagedFile(staged.localPath, environment.stagingDir)
                }
                Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
            }
        }
    }

    private fun hasActiveTransferForSource(sourceKey: String, chatId: Long?): Boolean {
        return _fileTransfers.value.any {
            it.isActive && !it.isCompleted && !it.isCancelled &&
                it.direction == TdLibTransferDirection.UPLOAD &&
                it.sourceUri == sourceKey &&
                it.chatId == chatId
        }
    }

    suspend fun cancelTransfer(fileId: Int, direction: TdLibTransferDirection): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val res = when (direction) {
            TdLibTransferDirection.UPLOAD -> {
                val msgKey = fileIdToMessageKey.remove(fileId)
                if (msgKey != null) {
                    messageIdToTransferFileId.remove(msgKey)
                    driver.deleteMessages(msgKey.first, longArrayOf(msgKey.second), revoke = true)
                } else {
                    driver.cancelPreliminaryUploadFile(fileId)
                }
            }
            TdLibTransferDirection.DOWNLOAD -> driver.cancelDownloadFile(fileId)
        }
        val current = _fileTransfers.value.firstOrNull { it.fileId == fileId }
        if (current != null) {
            upsertTransfer(
                current.copy(
                    isActive = false,
                    isCancelled = true,
                    speedBytesPerSec = 0.0,
                    etaSeconds = 0L,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
        activeDownloadFileIds.remove(fileId)
        transferSpeeds.remove(fileId)
        stagedPathsByFileId.remove(fileId)?.let { mediaStaging.cleanupStagedFile(it, environment.stagingDir) }
        return res.toUnitResult()
    }

    suspend fun downloadMediaFile(
        fileId: Int,
        chatId: Long?,
        fileName: String,
        mimeType: String
    ): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (!activeDownloadFileIds.add(fileId)) {
            return Result.success(Unit)
        }
        return when (val res = driver.downloadFile(fileId, priority = 16)) {
            is TdlResult.Success -> {
                val file = res.result
                val transfer = TdLibFileTransfer(
                    fileId = file.id,
                    chatId = chatId,
                    fileName = fileName,
                    mimeType = mimeType,
                    direction = TdLibTransferDirection.DOWNLOAD,
                    totalBytes = maxOf(file.expectedSize, file.size, 1L),
                    transferredBytes = file.local.downloadedSize,
                    speedBytesPerSec = 0.0,
                    etaSeconds = 0L,
                    isActive = file.local.isDownloadingActive,
                    isCompleted = file.local.isDownloadingCompleted,
                    localPath = TdLibDtoMappers.completedFilePath(file)
                )
                upsertTransfer(transfer)
                handleFileUpdate(file)
                Result.success(Unit)
            }
            is TdlResult.Failure -> {
                activeDownloadFileIds.remove(fileId)
                Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
            }
        }
    }

    suspend fun loadContacts(): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        loadBlockedUsers()
        return when (val res = driver.getContacts()) {
            is TdlResult.Success -> {
                val mapped = buildList {
                    for (uid in res.result.userIds) {
                        val cached = rawUsers[uid]
                        val user = cached ?: (driver.getUser(uid) as? TdlResult.Success)?.result?.also { rawUsers[uid] = it }
                        if (user != null) {
                            scheduleAvatarDownloadIfNeeded(driver, user.profilePhoto?.small ?: user.profilePhoto?.big)
                            add(mapUserToContact(user))
                        }
                    }
                }
                _contacts.value = mapped
                _contactUserIds.value = mapped.map { it.userId }.toSet()
                val accountId = currentSessionAccountId
                val cachedUsers = mapped.mapNotNull { contact ->
                    rawUsers[contact.userId]?.toCacheEntity(accountId, isBlocked = contact.isBlocked)
                }
                if (cachedUsers.isNotEmpty()) {
                    scope.launch {
                        runCatching { localCacheStore.upsertUsers(cachedUsers) }
                    }
                }
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun searchContacts(query: String): List<TdLibContact> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return _contacts.value
        val driver = activeDriver ?: return emptyList()
        val res = driver.searchContacts(trimmed, limit = 30)
        if (res is TdlResult.Success) {
            return buildList {
                for (uid in res.result.userIds) {
                    val user = rawUsers[uid] ?: (driver.getUser(uid) as? TdlResult.Success)?.result?.also { rawUsers[uid] = it }
                    if (user != null) {
                        scheduleAvatarDownloadIfNeeded(driver, user.profilePhoto?.small ?: user.profilePhoto?.big)
                        add(mapUserToContact(user))
                    }
                }
            }
        }
        return _contacts.value.filter {
            it.displayName.contains(trimmed, ignoreCase = true) ||
                (it.username?.contains(trimmed, ignoreCase = true) == true) ||
                it.phoneNumber.contains(trimmed, ignoreCase = true)
        }
    }

    suspend fun loadPeerProfile(userId: Long): Result<TdLibPeerProfile> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val freshUserRes = driver.getUser(userId)
        val user = (freshUserRes as? TdlResult.Success)?.result?.also { rawUsers[userId] = it }
            ?: rawUsers[userId]
            ?: return Result.failure(
                IllegalStateException(
                    (freshUserRes as? TdlResult.Failure)?.let { "TDLib (${it.code}): ${it.message}" }
                        ?: "User profile not found."
                )
            )
        val fullInfo = (driver.getUserFullInfo(userId) as? TdlResult.Success)?.result
        val photoFile = fullInfo?.photo?.sizes?.lastOrNull()?.photo
            ?: user.profilePhoto?.big
            ?: user.profilePhoto?.small
        val resolvedPhoto = scheduleAvatarDownloadIfNeeded(driver, photoFile, isMeAvatar = (user.id == meUserId && meUserId != 0L))
            ?: downloadedAvatarPathsByFileId[user.profilePhoto?.big?.id ?: -1]
            ?: downloadedAvatarPathsByFileId[user.profilePhoto?.small?.id ?: -1]
        val inContacts = user.isContact || _contactUserIds.value.contains(userId)
        val isBlocked = blockedUserIds.contains(userId) || (fullInfo?.blockList != null)
        val existingChatId = rawChats.values.firstOrNull { (it.type as? ChatTypePrivate)?.userId == userId }?.id
        return Result.success(
            TdLibDtoMappers.mapPeerProfile(
                user = user,
                fullInfo = fullInfo,
                isContact = inContacts,
                isBlocked = isBlocked,
                photoPath = resolvedPhoto
            ).copy(botChatId = existingChatId)
        )
    }

    suspend fun loadOwnProfilePosts(): Result<TdLibProfilePostsUi> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val meId = meUserId.takeIf { it != 0L }
            ?: (driver.getMe() as? TdlResult.Success)?.result?.id?.also { meUserId = it }
            ?: return Result.failure(IllegalStateException("Sign in to Telegram to view profile posts."))
        _ownProfilePosts.value = _ownProfilePosts.value.copy(isLoading = true, errorMessage = null)
        val chatId = rawChats.values.firstOrNull { (it.type as? ChatTypePrivate)?.userId == meId }?.id
            ?: (driver.createPrivateChat(meId) as? TdlResult.Success)?.result?.also { rawChats[it.id] = it }?.id
            ?: return Result.failure(IllegalStateException("Unable to open Saved profile chat."))
        val result = fetchChatStories(driver, chatId, includeArchived = true)
        _ownProfilePosts.value = result
        return Result.success(result)
    }

    suspend fun loadPeerProfilePosts(userId: Long): Result<TdLibProfilePostsUi> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (userId <= 0L) return Result.success(TdLibProfilePostsUi())
        val currentMap = _peerPostsByUserId.value
        _peerPostsByUserId.value = currentMap + (userId to (currentMap[userId] ?: TdLibProfilePostsUi()).copy(isLoading = true, errorMessage = null))
        val chatId = rawChats.values.firstOrNull { (it.type as? ChatTypePrivate)?.userId == userId }?.id
            ?: (driver.createPrivateChat(userId) as? TdlResult.Success)?.result?.also { rawChats[it.id] = it }?.id
        if (chatId == null) {
            val empty = TdLibProfilePostsUi(isLoading = false)
            _peerPostsByUserId.value = _peerPostsByUserId.value + (userId to empty)
            return Result.success(empty)
        }
        val includeArchived = (userId == meUserId && meUserId != 0L)
        val result = fetchChatStories(driver, chatId, includeArchived = includeArchived)
        _peerPostsByUserId.value = _peerPostsByUserId.value + (userId to result)
        return Result.success(result)
    }

    suspend fun toggleStoryArchived(
        chatId: Long,
        storyId: Int,
        currentlyPosted: Boolean
    ): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val nextPosted = !currentlyPosted
        val res = driver.toggleStoryIsPostedToChatPage(
            storyPosterChatId = chatId,
            storyId = storyId,
            isPostedToChatPage = nextPosted
        )
        if (res is TdlResult.Failure) return res.toUnitResult()

        // Update local own posts & any cached peer entry immediately, then refresh from driver
        fun moveInUi(ui: TdLibProfilePostsUi): TdLibProfilePostsUi {
            return if (nextPosted) {
                val target = ui.archived.firstOrNull { it.storyId == storyId } ?: return ui
                ui.copy(
                    posted = listOf(target.copy(isPostedToProfile = true)) + ui.posted.filterNot { it.storyId == storyId },
                    archived = ui.archived.filterNot { it.storyId == storyId }
                )
            } else {
                val target = ui.posted.firstOrNull { it.storyId == storyId } ?: return ui
                ui.copy(
                    posted = ui.posted.filterNot { it.storyId == storyId },
                    archived = listOf(target.copy(isPostedToProfile = false)) + ui.archived.filterNot { it.storyId == storyId }
                )
            }
        }
        _ownProfilePosts.value = moveInUi(_ownProfilePosts.value)
        _peerPostsByUserId.value = _peerPostsByUserId.value.mapValues { (_, v) -> moveInUi(v) }
        return Result.success(Unit)
    }

    private suspend fun fetchChatStories(
        driver: TdLibSessionDriver,
        chatId: Long,
        includeArchived: Boolean
    ): TdLibProfilePostsUi {
        val postedRes = driver.getChatPostedToChatPageStories(chatId, fromStoryId = 0, limit = 50)
        val archivedRes = if (includeArchived) {
            driver.getChatArchivedStories(chatId, fromStoryId = 0, limit = 50)
        } else null

        val postedStories = (postedRes as? TdlResult.Success)?.result?.stories?.toList().orEmpty()
        val archivedStories = (archivedRes as? TdlResult.Success)?.result?.stories?.toList().orEmpty()

        val mappedPosted = postedStories.map { story ->
            storiesByKey[story.posterChatId to story.id] = story
            unavailableStoryKeys.remove(story.posterChatId to story.id)
            scheduleStoryMediaDownloads(driver, story)
            TdLibDtoMappers.mapStory(story, downloadedAvatarPathsByFileId, latestFilesById)
        }
        val mappedArchived = archivedStories.map { story ->
            storiesByKey[story.posterChatId to story.id] = story
            unavailableStoryKeys.remove(story.posterChatId to story.id)
            scheduleStoryMediaDownloads(driver, story)
            TdLibDtoMappers.mapStory(story, downloadedAvatarPathsByFileId, latestFilesById)
        }
        val errMsg = (postedRes as? TdlResult.Failure)?.let { "Stories: ${it.message}" }
        return TdLibProfilePostsUi(
            isLoading = false,
            posted = mappedPosted,
            archived = mappedArchived,
            errorMessage = errMsg
        )
    }

    suspend fun refreshActiveStories(): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (_authState.value !is TdLibAuthState.Ready) {
            return Result.success(Unit)
        }
        var paginationResult: Result<Unit> = Result.success(Unit)
        for (page in 0 until 6) {
            if (driver !== activeDriver) break
            val res = runCatching { driver.loadActiveStories(StoryListMain()) }
                .getOrElse { err ->
                    if (page == 0) {
                        paginationResult = Result.failure(err)
                    }
                    break
                }
            if (res is TdlResult.Success) {
                paginationResult = Result.success(Unit)
            } else if (res is TdlResult.Failure) {
                val isEndOfStories = res.code == 404 ||
                    res.message.contains("not found", ignoreCase = true)
                if (isEndOfStories) {
                    if (page == 0) {
                        paginationResult = Result.success(Unit)
                    }
                    break
                }
                if (page == 0) {
                    paginationResult = Result.failure(IllegalStateException("Stories (${res.code}): ${res.message}"))
                }
                break
            }
        }
        if (chatActiveStoriesByChatId.isNotEmpty()) {
            val chatIds = chatActiveStoriesByChatId.keys.toList()
            for (cid in chatIds) {
                if (driver !== activeDriver) break
                val fresh = (driver.getChatActiveStories(cid) as? TdlResult.Success)?.result
                if (fresh != null) {
                    handleChatActiveStoriesUpdate(driver, fresh)
                }
            }
        }
        republishActiveStories()
        return paginationResult
    }

    suspend fun openStoryViewer(chatId: Long, storyId: Int) {
        val driver = activeDriver ?: return
        unavailableStoryKeys.remove(chatId to storyId)
        runCatching { driver.openStory(chatId, storyId) }
        if (!chatActiveStoriesByChatId.containsKey(chatId)) {
            (driver.getChatActiveStories(chatId) as? TdlResult.Success)?.result?.let {
                handleChatActiveStoriesUpdate(driver, it)
            }
        }
        val existing = storiesByKey[chatId to storyId]
        val fetched = (driver.getStory(chatId, storyId, onlyLocal = false) as? TdlResult.Success)?.result
        val target = fetched ?: existing
        if (target != null) {
            storiesByKey[chatId to storyId] = target
            scheduleStoryMediaDownloads(driver, target, priority = 30, forceBumpPriority = true)
            republishActiveStories()
        } else if (existing == null) {
            unavailableStoryKeys.add(chatId to storyId)
            republishActiveStories()
        }
    }

    suspend fun closeStoryViewer(chatId: Long, storyId: Int) {
        val driver = activeDriver ?: return
        runCatching { driver.closeStory(chatId, storyId) }
    }

    private suspend fun handleChatActiveStoriesUpdate(driver: TdLibSessionDriver, active: ChatActiveStories) {
        if (active.list !is StoryListMain || active.stories.isEmpty()) {
            chatActiveStoriesByChatId.remove(active.chatId)
            republishActiveStories()
            return
        }
        chatActiveStoriesByChatId[active.chatId] = active
        if (!rawChats.containsKey(active.chatId)) {
            (driver.getChat(active.chatId) as? TdlResult.Success)?.result?.let { c ->
                rawChats[c.id] = c
                hydrateChatPeerMetadata(driver, c)
            }
        } else {
            rawChats[active.chatId]?.let { c ->
                scheduleAvatarDownloadIfNeeded(driver, c.photo?.small ?: c.photo?.big)
            }
        }
        for (info in active.stories) {
            if (driver !== activeDriver) return
            val key = active.chatId to info.storyId
            val existing = storiesByKey[key]
            if (existing == null) {
                val res = runCatching { driver.getStory(active.chatId, info.storyId, onlyLocal = false) }.getOrNull()
                when (res) {
                    is TdlResult.Success -> {
                        unavailableStoryKeys.remove(key)
                        storiesByKey[key] = res.result
                        scheduleStoryMediaDownloads(driver, res.result, priority = 16)
                    }
                    is TdlResult.Failure -> {
                        val isPermanentMissing = res.code == 404 || res.code == 403 ||
                            res.message.contains("not found", ignoreCase = true) ||
                            res.message.contains("expired", ignoreCase = true) ||
                            res.message.contains("private", ignoreCase = true)
                        if (isPermanentMissing) {
                            unavailableStoryKeys.add(key)
                        }
                    }
                    null -> Unit
                }
            } else {
                unavailableStoryKeys.remove(key)
                scheduleStoryMediaDownloads(driver, existing, priority = 16)
            }
        }
        republishActiveStories()
    }

    private fun scheduleStoryMediaDownloads(
        driver: TdLibSessionDriver,
        story: Story,
        priority: Int = 16,
        forceBumpPriority: Boolean = false
    ) {
        val previewFile = TdLibDtoMappers.extractStoryPreviewFile(story)
        val videoFile = TdLibDtoMappers.extractStoryVideoFile(story)
        listOfNotNull(previewFile, videoFile).distinctBy { it.id }.forEach { rawFile ->
            val currentFile = latestFilesById[rawFile.id] ?: rawFile
            latestFilesById[currentFile.id] = currentFile
            avatarFileIds.add(currentFile.id)
            val completed = TdLibDtoMappers.completedFilePath(currentFile)
                ?: downloadedAvatarPathsByFileId[currentFile.id]
            if (completed != null) {
                downloadedAvatarPathsByFileId[currentFile.id] = completed
                storyDownloadPriorityByFileId.remove(currentFile.id)
                return@forEach
            }
            val effectivePriority = if (videoFile != null && rawFile.id == videoFile.id) {
                priority
            } else {
                priority.coerceAtLeast(16)
            }
            val prevPriority = storyDownloadPriorityByFileId[currentFile.id] ?: 0
            val shouldStart = currentFile.local.canBeDownloaded &&
                !currentFile.local.isDownloadingCompleted &&
                (
                    forceBumpPriority && prevPriority < effectivePriority ||
                        (!currentFile.local.isDownloadingActive && autoDownloadAttemptedIds.add(currentFile.id)) ||
                        prevPriority < effectivePriority
                    )
            if (shouldStart) {
                storyDownloadPriorityByFileId[currentFile.id] = effectivePriority
                scope.launch {
                    if (driver !== activeDriver) return@launch
                    val dl = runCatching { driver.downloadFile(currentFile.id, priority = effectivePriority) }.getOrNull()
                    if (dl is TdlResult.Success && driver === activeDriver) {
                        handleFileUpdate(dl.result)
                    } else {
                        autoDownloadAttemptedIds.remove(currentFile.id)
                        storyDownloadPriorityByFileId.remove(currentFile.id)
                    }
                }
            }
        }
    }

    private fun republishActiveStories() {
        val circles = chatActiveStoriesByChatId.values
            .filter { it.list is StoryListMain && it.stories.isNotEmpty() }
            .mapNotNull { active ->
                val chat = rawChats[active.chatId]
                val mappedChat = chat?.let { mapChatWithAvatars(it) }
                val privateUser = mappedChat?.privateUserId?.let { rawUsers[it] }
                val title = mappedChat?.title
                    ?: TdLibDtoMappers.resolveUserName(privateUser)
                    ?: "Telegram #${active.chatId}"
                val avatarPath = mappedChat?.photoPath
                    ?: TdLibDtoMappers.completedFilePath(privateUser?.profilePhoto?.small)
                    ?: privateUser?.profilePhoto?.small?.id?.let { downloadedAvatarPathsByFileId[it] }
                val mappedStories = active.stories.mapNotNull { info ->
                    val key = active.chatId to info.storyId
                    if (unavailableStoryKeys.contains(key)) {
                        return@mapNotNull null
                    }
                    val raw = storiesByKey[key]
                    if (raw != null) {
                        TdLibDtoMappers.mapStory(
                            story = raw,
                            downloadedPaths = downloadedAvatarPathsByFileId,
                            latestFilesById = latestFilesById,
                            isLive = info.isLive
                        )
                    } else {
                        TdLibProfileStoryUi(
                            storyId = info.storyId,
                            chatId = active.chatId,
                            mediaKind = if (info.isLive) ProfileStoryMediaKind.UNSUPPORTED else ProfileStoryMediaKind.PHOTO,
                            previewLocalPath = null,
                            dateSec = info.date,
                            isPostedToProfile = true,
                            canTogglePosted = false,
                            isUnsupported = info.isLive,
                            isLive = info.isLive
                        )
                    }
                }.sortedBy { it.dateSec }
                if (mappedStories.isEmpty()) {
                    return@mapNotNull null
                }
                val latestInfo = active.stories.maxByOrNull { it.storyId }
                val latestId = latestInfo?.storyId ?: 0
                TdLibChatStoryCircleUi(
                    chatId = active.chatId,
                    title = title,
                    avatarPath = avatarPath,
                    hasUnread = latestId > active.maxReadStoryId,
                    isLive = active.stories.any { it.isLive },
                    maxReadStoryId = active.maxReadStoryId,
                    latestStoryId = latestId,
                    latestDateSec = latestInfo?.date ?: 0,
                    stories = mappedStories
                )
            }
            .sortedWith(
                compareByDescending<TdLibChatStoryCircleUi> { it.hasUnread }
                    .thenByDescending { it.latestDateSec }
            )
        _activeStoryCircles.value = circles
    }

    fun snapshotLatestFile(fileId: Int): TdLibFileStreamStatus? {
        val transfer = _fileTransfers.value.firstOrNull { it.fileId == fileId }
        val file = latestFilesById[fileId]
        val localPath = file?.local?.path?.takeIf { it.isNotBlank() }
            ?: downloadedAvatarPathsByFileId[fileId]
            ?: transfer?.localPath
        if (file == null && localPath == null && transfer == null) return null
        return TdLibFileStreamStatus(
            fileId = fileId,
            localPath = localPath,
            expectedSizeBytes = maxOf(file?.expectedSize ?: 0L, file?.size ?: 0L, transfer?.totalBytes ?: 0L),
            downloadedSizeBytes = file?.local?.downloadedSize ?: transfer?.transferredBytes ?: 0L,
            downloadOffsetBytes = file?.local?.downloadOffset ?: 0L,
            downloadedPrefixBytes = file?.local?.downloadedPrefixSize ?: if (transfer?.isCompleted == true) (transfer.totalBytes) else 0L,
            isDownloadingActive = file?.local?.isDownloadingActive ?: (transfer?.isActive == true),
            isDownloadingCompleted = file?.local?.isDownloadingCompleted ?: (transfer?.isCompleted == true),
            errorMessage = transfer?.errorMessage
        )
    }

    suspend fun ensureFileDownloadAt(
        fileId: Int,
        offset: Long,
        priority: Int = 32
    ): TdLibFileStreamStatus? {
        val driver = activeDriver ?: return snapshotLatestFile(fileId)
        val existing = latestFilesById[fileId]
        if (existing?.local?.isDownloadingCompleted == true && existing.local.path.isNotBlank()) {
            return snapshotLatestFile(fileId)
        }
        val res = runCatching {
            driver.downloadFileWithOffset(
                fileId = fileId,
                priority = priority,
                offset = offset.coerceAtLeast(0L),
                limit = 0L,
                synchronous = false
            )
        }.getOrNull()
        if (res is TdlResult.Success) {
            val file = res.result
            latestFilesById[file.id] = file
            val existingTransfer = _fileTransfers.value.firstOrNull { it.fileId == file.id }
            if (existingTransfer == null) {
                upsertTransfer(
                    TdLibFileTransfer(
                        fileId = file.id,
                        chatId = null,
                        fileName = file.local.path.substringAfterLast('/', "video_${file.id}.mp4"),
                        mimeType = "video/mp4",
                        direction = TdLibTransferDirection.DOWNLOAD,
                        totalBytes = maxOf(file.expectedSize, file.size, 1L),
                        transferredBytes = file.local.downloadedSize,
                        speedBytesPerSec = 0.0,
                        etaSeconds = 0L,
                        isActive = file.local.isDownloadingActive,
                        isCompleted = file.local.isDownloadingCompleted,
                        localPath = TdLibDtoMappers.completedFilePath(file)
                    )
                )
            }
            handleFileUpdate(file)
        }
        return snapshotLatestFile(fileId)
    }

    suspend fun loadAuthorizedChannelVideos(
        chatIdFilter: Long? = null,
        query: String = "",
        limitPerChannel: Int = 20
    ): Result<List<TdLibChannelVideoItem>> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (_authState.value !is TdLibAuthState.Ready) {
            return Result.success(emptyList())
        }
        val targetChats = rawChats.values
            .filter { chat ->
                (chatIdFilter == null || chat.id == chatIdFilter) &&
                    (chat.type is ChatTypeSupergroup || chat.type is ChatTypeBasicGroup || chat.type is ChatTypePrivate)
            }
            .sortedByDescending { it.lastMessage?.date ?: 0 }
            .take(if (chatIdFilter != null) 1 else 12)

        val collected = mutableListOf<TdLibChannelVideoItem>()
        for (chat in targetChats) {
            if (driver !== activeDriver) break
            val res = runCatching {
                driver.searchChatVideos(
                    chatId = chat.id,
                    query = query.trim(),
                    fromMessageId = 0L,
                    limit = limitPerChannel
                )
            }.getOrNull()
            val msgs = (res as? TdlResult.Success)?.result?.messages?.toList().orEmpty()
            for (msg in msgs) {
                val vidContent = msg.content as? MessageVideo ?: continue
                val v = vidContent.video
                latestFilesById[v.video.id] = v.video
                v.thumbnail?.file?.let { thumb ->
                    latestFilesById[thumb.id] = thumb
                    if (thumb.local.isDownloadingCompleted && thumb.local.path.isNotBlank()) {
                        downloadedAvatarPathsByFileId[thumb.id] = thumb.local.path
                    } else if (thumb.local.canBeDownloaded && autoDownloadAttemptedIds.add(thumb.id)) {
                        scope.launch {
                            if (driver !== activeDriver) return@launch
                            val dl = runCatching { driver.downloadFile(thumb.id, priority = 10) }.getOrNull()
                            if (dl is TdlResult.Success && driver === activeDriver) handleFileUpdate(dl.result)
                        }
                    }
                }
                val file = v.video
                val isProtected = chat.hasProtectedContent || !msg.canBeSaved
                val completedLocal = TdLibDtoMappers.completedFilePath(file)
                    ?: downloadedAvatarPathsByFileId[file.id]
                val thumbPath = TdLibDtoMappers.completedFilePath(v.thumbnail?.file)
                    ?: v.thumbnail?.file?.id?.let { downloadedAvatarPathsByFileId[it] }
                collected += TdLibChannelVideoItem(
                    chatId = chat.id,
                    channelTitle = chat.title.ifBlank { "Telegram #${chat.id}" },
                    messageId = msg.id,
                    fileId = file.id,
                    fileName = v.fileName.ifBlank {
                        vidContent.caption.text.lines().firstOrNull()?.take(48)?.takeIf { it.isNotBlank() }
                            ?: "telegram_video_${file.id}.mp4"
                    },
                    mimeType = v.mimeType.ifBlank { "video/mp4" },
                    durationSec = v.duration,
                    width = v.width,
                    height = v.height,
                    sizeBytes = maxOf(file.expectedSize, file.size),
                    caption = vidContent.caption.text,
                    dateSec = msg.date,
                    supportsStreaming = v.supportsStreaming,
                    isProtectedContent = isProtected,
                    localPath = completedLocal,
                    thumbnailLocalPath = thumbPath,
                    downloadedBytes = file.local.downloadedSize,
                    isDownloading = file.local.isDownloadingActive,
                    isDownloaded = file.local.isDownloadingCompleted && completedLocal != null
                )
            }
        }
        return Result.success(collected.sortedByDescending { it.dateSec })
    }

    suspend fun addContact(
        userId: Long,
        firstName: String,
        lastName: String = "",
        phoneNumber: String = ""
    ): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val cachedUser = rawUsers[userId]
            ?: (driver.getUser(userId) as? TdlResult.Success)?.result?.also { rawUsers[userId] = it }
        val resolvedFirst = firstName.trim().ifBlank {
            cachedUser?.firstName?.ifBlank { cachedUser.usernames?.activeUsernames?.firstOrNull() } ?: "User"
        }
        val resolvedLast = lastName.trim().ifBlank { cachedUser?.lastName.orEmpty() }
        val resolvedPhone = phoneNumber.trim().ifBlank { cachedUser?.phoneNumber.orEmpty() }
        val res = driver.addContact(
            userId = userId,
            firstName = resolvedFirst,
            lastName = resolvedLast,
            phoneNumber = resolvedPhone,
            sharePhoneNumber = false
        )
        if (res is TdlResult.Failure) {
            return Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
        (driver.getUser(userId) as? TdlResult.Success)?.result?.let { rawUsers[userId] = it }
        _contactUserIds.value = _contactUserIds.value + userId
        loadContacts()
        publishSortedChats()
        return Result.success(Unit)
    }

    suspend fun addContactByPhoneOrUsername(
        phoneOrUsername: String,
        firstName: String,
        lastName: String = ""
    ): Result<TdLibContact?> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val clean = phoneOrUsername.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a phone number (+...) or @username."))
        }
        val looksLikeUsername = clean.startsWith("@") || clean.any { it.isLetter() }
        if (looksLikeUsername) {
            val uname = clean.removePrefix("@").trim()
            if (uname.length < 3) {
                return Result.failure(IllegalArgumentException("Enter a valid @username (at least 3 characters)."))
            }
            val chatRes = driver.searchPublicChat(uname)
            if (chatRes is TdlResult.Failure) {
                return Result.failure(IllegalStateException("TDLib (${chatRes.code}): ${chatRes.message}"))
            }
            val chat = (chatRes as TdlResult.Success).result
            val uid = (chat.type as? ChatTypePrivate)?.userId
                ?: return Result.failure(IllegalArgumentException("@$uname is a group or channel, not a user contact."))
            val user = (driver.getUser(uid) as? TdlResult.Success)?.result?.also { rawUsers[uid] = it }
            val resolvedFirst = firstName.trim().ifBlank { user?.firstName ?: chat.title }
            addContact(uid, resolvedFirst, lastName.trim(), user?.phoneNumber.orEmpty())
                .onFailure { return Result.failure(it) }
            val refreshed = rawUsers[uid] ?: user
            return Result.success(refreshed?.let(::mapUserToContact))
        } else {
            val digitsAndPlus = clean.filter { it.isDigit() || it == '+' }
            if (digitsAndPlus.filter { it.isDigit() }.length < 6) {
                return Result.failure(IllegalArgumentException("Enter a valid phone number with country code."))
            }
            val resolvedFirst = firstName.trim().ifBlank { digitsAndPlus }
            val impRes = driver.importContact(
                phoneNumber = digitsAndPlus,
                firstName = resolvedFirst,
                lastName = lastName.trim()
            )
            if (impRes is TdlResult.Failure) {
                return Result.failure(IllegalStateException("TDLib (${impRes.code}): ${impRes.message}"))
            }
            val importedIds = (impRes as TdlResult.Success).result.userIds.filter { it > 0L }
            if (importedIds.isEmpty()) {
                return Result.failure(IllegalStateException("This phone number is not registered on Telegram."))
            }
            _contactUserIds.value = _contactUserIds.value + importedIds.toSet()
            loadContacts()
            val primaryUid = importedIds.first()
            return Result.success(rawUsers[primaryUid]?.let(::mapUserToContact))
        }
    }

    suspend fun removeContact(userId: Long): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val res = driver.removeContacts(longArrayOf(userId))
        if (res is TdlResult.Failure) {
            return Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
        _contactUserIds.value = _contactUserIds.value - userId
        _contacts.value = _contacts.value.filterNot { it.userId == userId }
        (driver.getUser(userId) as? TdlResult.Success)?.result?.let { rawUsers[userId] = it }
        loadContacts()
        publishSortedChats()
        return Result.success(Unit)
    }

    fun getPeerCallTarget(userId: Long): TdLibContact? =
        rawUsers[userId]?.let { mapUserToContact(it) }

    suspend fun openSavedMessages(): Result<TdLibChat> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val cachedUserId = (_authState.value as? TdLibAuthState.Ready)?.userId?.takeIf { it != 0L }
        val userId = cachedUserId ?: (driver.getMe() as? TdlResult.Success)?.result?.id
            ?: return Result.failure(IllegalStateException("Sign in to Telegram to open Saved Messages."))
        return openOrCreatePrivateChat(userId)
    }

    suspend fun createGroupChat(title: String, memberUserIds: List<Long> = emptyList()): Result<TdLibChat> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a group title."))
        }
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val res = if (memberUserIds.isNotEmpty()) {
            driver.createNewBasicGroupChat(memberUserIds.toLongArray(), cleanTitle)
        } else {
            driver.createNewSupergroupChat(cleanTitle, isChannel = false, description = "")
        }
        return when (res) {
            is TdlResult.Success -> {
                val chat = res.result
                rawChats[chat.id] = chat
                hydrateChatPeerMetadata(driver, chat)
                publishSortedChats()
                Result.success(mapChatWithAvatars(chat))
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun createChannel(title: String, description: String = ""): Result<TdLibChat> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a channel name."))
        }
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        return when (val res = driver.createNewSupergroupChat(cleanTitle, isChannel = true, description = description.trim())) {
            is TdlResult.Success -> {
                val chat = res.result
                rawChats[chat.id] = chat
                hydrateChatPeerMetadata(driver, chat)
                publishSortedChats()
                Result.success(mapChatWithAvatars(chat))
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun toggleChatMarkedUnread(chatId: Long, markAsUnread: Boolean): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val res = driver.toggleChatIsMarkedAsUnread(chatId, markAsUnread)
        if (res is TdlResult.Success) {
            (driver.getChat(chatId) as? TdlResult.Success)?.result?.let {
                rawChats[chatId] = it
                publishSortedChats()
            }
        }
        return res.toUnitResult()
    }

    suspend fun leaveChat(chatId: Long): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val res = driver.leaveChat(chatId)
        if (res is TdlResult.Success) {
            rawChats.remove(chatId)
            publishSortedChats()
        }
        return res.toUnitResult()
    }

    suspend fun openOrCreatePrivateChat(userId: Long): Result<TdLibChat> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        return when (val res = driver.createPrivateChat(userId)) {
            is TdlResult.Success -> {
                val chat = res.result
                rawChats[chat.id] = chat
                hydrateChatPeerMetadata(driver, chat)
                publishSortedChats()
                Result.success(mapChatWithAvatars(chat))
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun createSecretChat(userId: Long): Result<TdLibChat> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        return when (val res = driver.createNewSecretChat(userId)) {
            is TdlResult.Success -> {
                val chat = res.result
                rawChats[chat.id] = chat
                publishSortedChats()
                Result.success(mapChatWithAvatars(chat))
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun closeSecretChatByChatId(chatId: Long): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val secretChatId = (rawChats[chatId]?.type as? ChatTypeSecret)?.secretChatId
            ?: return Result.failure(IllegalArgumentException("This chat is not a Secret Chat."))
        return driver.closeSecretChat(secretChatId).toUnitResult()
    }

    suspend fun loadChatGroupInfo(chatId: Long): Result<TdLibChatGroupInfo> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val chat = rawChats[chatId]
            ?: (driver.getChat(chatId) as? TdlResult.Success)?.result?.also { rawChats[chatId] = it }
            ?: return Result.failure(IllegalStateException("Chat not found"))

        return when (val type = chat.type) {
            is ChatTypeBasicGroup -> {
                val bg = (driver.getBasicGroup(type.basicGroupId) as? TdlResult.Success)?.result
                val full = (driver.getBasicGroupFullInfo(type.basicGroupId) as? TdlResult.Success)?.result
                val status = bg?.status
                val isAdminOrCreator = status is ChatMemberStatusCreator || status is ChatMemberStatusAdministrator
                val adminRights = (status as? ChatMemberStatusAdministrator)?.rights
                val members = full?.members?.map { m ->
                    val uid = (m.memberId as? MessageSenderUser)?.userId
                    if (uid != null && !rawUsers.containsKey(uid)) {
                        (driver.getUser(uid) as? TdlResult.Success)?.result?.let { rawUsers[uid] = it }
                    }
                    TdLibDtoMappers.mapChatMember(m, rawUsers)
                }.orEmpty()
                Result.success(
                    TdLibChatGroupInfo(
                        chatId = chatId,
                        title = chat.title,
                        description = full?.description.orEmpty(),
                        memberCount = bg?.memberCount ?: members.size,
                        isChannel = false,
                        isSupergroup = false,
                        isAdminOrCreator = isAdminOrCreator,
                        canChangeInfo = status is ChatMemberStatusCreator || adminRights?.canChangeInfo == true,
                        canDeleteMessages = status is ChatMemberStatusCreator || adminRights?.canDeleteMessages == true,
                        canRestrictMembers = status is ChatMemberStatusCreator || adminRights?.canRestrictMembers == true,
                        canPromoteMembers = status is ChatMemberStatusCreator || adminRights?.canPromoteMembers == true,
                        canPinMessages = status is ChatMemberStatusCreator || adminRights?.canPinMessages == true,
                        canPostMessages = true,
                        inviteLink = full?.inviteLink?.inviteLink,
                        members = members
                    )
                )
            }
            is ChatTypeSupergroup -> {
                val sg = (driver.getSupergroup(type.supergroupId) as? TdlResult.Success)?.result
                val full = (driver.getSupergroupFullInfo(type.supergroupId) as? TdlResult.Success)?.result
                val status = sg?.status
                val isAdminOrCreator = status is ChatMemberStatusCreator || status is ChatMemberStatusAdministrator
                val adminRights = (status as? ChatMemberStatusAdministrator)?.rights
                val membersRes = if (full?.canGetMembers == true) {
                    (driver.getSupergroupMembers(type.supergroupId, 0, 50) as? TdlResult.Success)?.result?.members
                } else null
                val members = membersRes?.map { m ->
                    val uid = (m.memberId as? MessageSenderUser)?.userId
                    if (uid != null && !rawUsers.containsKey(uid)) {
                        (driver.getUser(uid) as? TdlResult.Success)?.result?.let { rawUsers[uid] = it }
                    }
                    TdLibDtoMappers.mapChatMember(m, rawUsers)
                }.orEmpty()
                val canPost = if (type.isChannel) {
                    status is ChatMemberStatusCreator || adminRights?.canPostMessages == true
                } else {
                    true
                }
                channelCanPostMap[chatId] = canPost
                Result.success(
                    TdLibChatGroupInfo(
                        chatId = chatId,
                        title = chat.title,
                        description = full?.description.orEmpty(),
                        memberCount = sg?.memberCount ?: full?.memberCount ?: members.size,
                        isChannel = type.isChannel,
                        isSupergroup = true,
                        isAdminOrCreator = isAdminOrCreator,
                        canChangeInfo = status is ChatMemberStatusCreator || adminRights?.canChangeInfo == true,
                        canDeleteMessages = status is ChatMemberStatusCreator || adminRights?.canDeleteMessages == true,
                        canRestrictMembers = status is ChatMemberStatusCreator || adminRights?.canRestrictMembers == true,
                        canPromoteMembers = status is ChatMemberStatusCreator || adminRights?.canPromoteMembers == true,
                        canPinMessages = status is ChatMemberStatusCreator || adminRights?.canPinMessages == true,
                        canPostMessages = canPost,
                        inviteLink = full?.inviteLink?.inviteLink,
                        members = members
                    )
                )
            }
            else -> Result.failure(IllegalArgumentException("Chat is not a group or channel."))
        }
    }

    suspend fun updateChatTitleAndDescription(chatId: Long, newTitle: String, newDescription: String): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (newTitle.isNotBlank()) {
            val r1 = driver.setChatTitle(chatId, newTitle.trim())
            if (r1 is TdlResult.Failure) return r1.toUnitResult()
        }
        val r2 = driver.setChatDescription(chatId, newDescription.trim())
        if (r2 is TdlResult.Failure) return r2.toUnitResult()
        (driver.getChat(chatId) as? TdlResult.Success)?.result?.let {
            rawChats[chatId] = it
            publishSortedChats()
        }
        return Result.success(Unit)
    }

    suspend fun applyMemberAdminAction(chatId: Long, userId: Long, action: TdLibAdminAction): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val status = buildChatMemberStatusForAction(action)
        return driver.setChatMemberStatus(chatId, userId, status).toUnitResult()
    }

    suspend fun loadBlockedUsers(): Result<List<TdLibContact>> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        return when (val res = driver.getBlockedMessageSenders(0, 100)) {
            is TdlResult.Success -> {
                blockedUserIds.clear()
                val blockedList = buildList {
                    for (sender in res.result.senders) {
                        val uid = (sender as? MessageSenderUser)?.userId ?: continue
                        blockedUserIds.add(uid)
                        val user = rawUsers[uid] ?: (driver.getUser(uid) as? TdlResult.Success)?.result?.also { rawUsers[uid] = it }
                        user?.let { add(TdLibDtoMappers.mapContact(it, blockedUserIds)) }
                    }
                }
                _blockedContacts.value = blockedList
                _blockedUserIdsFlow.value = blockedUserIds.toSet()
                _contacts.value = _contacts.value.map { it.copy(isBlocked = blockedUserIds.contains(it.userId)) }
                Result.success(blockedList)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun setUserBlocked(userId: Long, blocked: Boolean): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val res = driver.setUserBlocked(userId, blocked)
        if (res is TdlResult.Success) {
            if (blocked) blockedUserIds.add(userId) else blockedUserIds.remove(userId)
            _blockedUserIdsFlow.value = blockedUserIds.toSet()
            loadBlockedUsers()
        }
        return res.toUnitResult()
    }

    suspend fun loadActiveSessions(): Result<List<TdLibActiveSessionUi>> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        return when (val res = driver.getActiveSessions()) {
            is TdlResult.Success -> Result.success(res.result.sessions.map(TdLibDtoMappers::mapSession))
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun terminateSession(sessionId: Long): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        return driver.terminateSession(sessionId).toUnitResult()
    }

    suspend fun loadPrivacySettings(): Result<Map<TdLibPrivacyKey, TdLibPrivacyRuleLevel>> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val result = mutableMapOf<TdLibPrivacyKey, TdLibPrivacyRuleLevel>()
        for (key in TdLibPrivacyKey.entries) {
            val res = driver.getUserPrivacySettingRules(key.toTdSetting())
            if (res is TdlResult.Success) {
                result[key] = TdLibDtoMappers.mapPrivacyRules(res.result)
            }
        }
        return Result.success(result)
    }

    suspend fun setPrivacyRule(key: TdLibPrivacyKey, level: TdLibPrivacyRuleLevel): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val rule = when (level) {
            TdLibPrivacyRuleLevel.EVERYBODY -> UserPrivacySettingRuleAllowAll()
            TdLibPrivacyRuleLevel.MY_CONTACTS -> UserPrivacySettingRuleAllowContacts()
            TdLibPrivacyRuleLevel.NOBODY -> UserPrivacySettingRuleRestrictAll()
        }
        return driver.setUserPrivacySettingRules(key.toTdSetting(), UserPrivacySettingRules(arrayOf(rule))).toUnitResult()
    }

    suspend fun loadStorageStats(): Result<TdLibStorageStatsUi> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        return when (val res = driver.getStorageStatisticsFast()) {
            is TdlResult.Success -> {
                val s = res.result
                Result.success(
                    TdLibStorageStatsUi(
                        filesSizeBytes = s.filesSize,
                        fileCount = s.fileCount,
                        databaseSizeBytes = s.databaseSize,
                        logSizeBytes = s.logSize
                    )
                )
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun optimizeStorageCache(): Result<TdLibStorageStatsUi> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val opt = driver.optimizeStorage()
        if (opt is TdlResult.Failure) return Result.failure(IllegalStateException("TDLib (${opt.code}): ${opt.message}"))
        return loadStorageStats()
    }

    suspend fun loadScopeNotifications(): Result<Map<TdLibNotificationScope, TdLibScopeNotificationConfig>> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val map = mutableMapOf<TdLibNotificationScope, TdLibScopeNotificationConfig>()
        for (scopeEnum in TdLibNotificationScope.entries) {
            val res = driver.getScopeNotificationSettings(scopeEnum.toTdScope())
            if (res is TdlResult.Success) {
                map[scopeEnum] = TdLibDtoMappers.mapScopeNotification(scopeEnum, res.result)
            }
        }
        return Result.success(map)
    }

    suspend fun updateScopeNotification(config: TdLibScopeNotificationConfig): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        val existing = (driver.getScopeNotificationSettings(config.scope.toTdScope()) as? TdlResult.Success)?.result
        val settings = ScopeNotificationSettings(
            muteFor = if (config.isMuted) Int.MAX_VALUE else 0,
            soundId = existing?.soundId ?: 0L,
            showPreview = config.showPreview,
            useDefaultMuteStories = existing?.useDefaultMuteStories ?: true,
            muteStories = existing?.muteStories ?: false,
            storySoundId = existing?.storySoundId ?: 0L,
            showStoryPoster = existing?.showStoryPoster ?: true,
            disablePinnedMessageNotifications = config.disablePinned,
            disableMentionNotifications = config.disableMentions
        )
        return driver.setScopeNotificationSettings(config.scope.toTdScope(), settings).toUnitResult()
    }

    private fun TdLibPrivacyKey.toTdSetting(): UserPrivacySetting = when (this) {
        TdLibPrivacyKey.PHONE_NUMBER -> UserPrivacySettingShowPhoneNumber()
        TdLibPrivacyKey.LAST_SEEN -> UserPrivacySettingShowStatus()
        TdLibPrivacyKey.PROFILE_PHOTO -> UserPrivacySettingShowProfilePhoto()
        TdLibPrivacyKey.CHAT_INVITES -> UserPrivacySettingAllowChatInvites()
        TdLibPrivacyKey.FORWARD_LINKS -> UserPrivacySettingShowLinkInForwardedMessages()
    }

    private fun TdLibNotificationScope.toTdScope(): NotificationSettingsScope = when (this) {
        TdLibNotificationScope.PRIVATE_CHATS -> NotificationSettingsScopePrivateChats()
        TdLibNotificationScope.GROUP_CHATS -> NotificationSettingsScopeGroupChats()
        TdLibNotificationScope.CHANNEL_CHATS -> NotificationSettingsScopeChannelChats()
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Native C++ NTgCalls VoIP & TDLib P2P Call Signaling
    // ─────────────────────────────────────────────────────────────────────────────

    fun attachCallVideoSinks(localSink: org.webrtc.VideoSink?, remoteSink: org.webrtc.VideoSink?) {
        voipEngine.attachVideoSinks(localSink, remoteSink)
    }

    suspend fun startTelegramCall(userId: Long, isVideo: Boolean): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (_authState.value !is TdLibAuthState.Ready) {
            return Result.failure(IllegalStateException("Sign in to Telegram before placing a call."))
        }
        if (userId <= 0L) {
            return Result.failure(IllegalArgumentException("Invalid Telegram user for call."))
        }
        val existing = _activeCall.value
        if (existing != null && existing.phase != TelegramCallPhase.ENDED && existing.phase != TelegramCallPhase.ERROR) {
            return Result.failure(IllegalStateException("Another call is already in progress."))
        }
        if (!startingOutgoingCall.compareAndSet(false, true)) {
            return Result.failure(IllegalStateException("Another call is already starting."))
        }
        return try {
            val proto = buildTdCallProtocol(withContext(Dispatchers.IO) { voipEngine.getProtocol() })
            val peerName = resolveCallPeerName(userId)
            val peerPhoto = resolveCallPeerPhoto(userId)
            when (val res = driver.createCall(userId = userId, protocol = proto, isVideo = isVideo)) {
                is TdlResult.Success -> {
                    val callId = res.result.id
                    callWasVideoMap[callId] = isVideo
                    _activeCall.update { cur ->
                        if (cur != null && cur.callId == callId) {
                            cur
                        } else {
                            ActiveCallUi(
                                callId = callId,
                                peerUserId = userId,
                                peerName = peerName,
                                peerPhotoPath = peerPhoto,
                                isOutgoing = true,
                                isVideo = isVideo,
                                phase = TelegramCallPhase.DIALING,
                                isSpeakerOn = isVideo,
                                isCameraEnabled = isVideo,
                                isUsingFrontCamera = true,
                                statusSubtitle = "Calling via Telegram...",
                                audioRoute = if (isVideo) CallAudioOutputRoute.SPEAKER else voipEngine.currentAudioRoute.value
                            )
                        }
                    }
                    refreshCallPeerAsync(driver, callId, userId)
                    Result.success(Unit)
                }
                is TdlResult.Failure -> {
                    Result.failure(IllegalStateException("Telegram Call (${res.code}): ${res.message}"))
                }
            }
        } finally {
            startingOutgoingCall.set(false)
        }
    }

    suspend fun startTelegramCallByPhone(rawPhone: String, isVideo: Boolean): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (_authState.value !is TdLibAuthState.Ready) {
            return Result.failure(IllegalStateException("Sign in to Telegram before placing a call."))
        }
        val digits = rawPhone.filter { it.isDigit() }
        if (digits.length < 7) {
            return Result.failure(IllegalArgumentException("Enter a valid phone number."))
        }
        val formatted = if (rawPhone.trim().startsWith("+")) "+$digits" else digits
        val localMatch = _contacts.value.firstOrNull { c ->
            c.phoneNumber.filter { it.isDigit() } == digits
        }
        val targetUserId = localMatch?.userId ?: when (val found = driver.searchUserByPhoneNumber(formatted)) {
            is TdlResult.Success -> {
                rawUsers[found.result.id] = found.result
                found.result.id
            }
            is TdlResult.Failure -> {
                return Result.failure(
                    IllegalStateException("No Telegram account found for $formatted (${found.message}).")
                )
            }
        }
        return startTelegramCall(userId = targetUserId, isVideo = isVideo)
    }

    suspend fun acceptIncomingCall(callId: Int): Result<Unit> {
        return acceptIncomingCallInternal(callId = callId, voiceOnly = false)
    }

    suspend fun acceptIncomingCallVoiceOnly(callId: Int): Result<Unit> {
        return acceptIncomingCallInternal(callId = callId, voiceOnly = true)
    }

    private suspend fun acceptIncomingCallInternal(callId: Int, voiceOnly: Boolean): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (isCallEnded(callId)) {
            return Result.failure(IllegalStateException("Call already ended."))
        }
        val current = _activeCall.value
        if (current != null && current.callId == callId && current.phase != TelegramCallPhase.RINGING_INCOMING) {
            return Result.success(Unit)
        }
        if (!acceptingCallIds.add(callId)) {
            return Result.success(Unit)
        }
        if (isCallEnded(callId)) {
            acceptingCallIds.remove(callId)
            return Result.failure(IllegalStateException("Call already ended."))
        }
        if (voiceOnly) {
            voiceOnlyCallIds.add(callId)
        }
        val proto = try {
            buildTdCallProtocol(withContext(Dispatchers.IO) { voipEngine.getProtocol() })
        } catch (ce: CancellationException) {
            acceptingCallIds.remove(callId)
            throw ce
        }
        if (isCallEnded(callId)) {
            acceptingCallIds.remove(callId)
            voiceOnlyCallIds.remove(callId)
            return Result.failure(IllegalStateException("Call already ended."))
        }
        _activeCall.update { cur ->
            if (cur != null && cur.callId == callId && cur.phase == TelegramCallPhase.RINGING_INCOMING) {
                if (voiceOnly) {
                    cur.copy(
                        phase = TelegramCallPhase.EXCHANGING_KEYS,
                        isCameraEnabled = false,
                        isVoiceOnlyFallback = true,
                        statusSubtitle = "Accepting voice-only call..."
                    )
                } else {
                    cur.copy(
                        phase = TelegramCallPhase.EXCHANGING_KEYS,
                        statusSubtitle = "Accepting call..."
                    )
                }
            } else cur
        }
        val res = try {
            driver.acceptCall(callId = callId, protocol = proto).toUnitResult()
        } catch (ce: CancellationException) {
            acceptingCallIds.remove(callId)
            throw ce
        } catch (err: Throwable) {
            Result.failure(err)
        }
        res.onFailure { err ->
            acceptingCallIds.remove(callId)
            _activeCall.update { cur ->
                if (cur != null && cur.callId == callId && cur.phase == TelegramCallPhase.EXCHANGING_KEYS && !isCallEnded(callId)) {
                    cur.copy(
                        phase = TelegramCallPhase.ERROR,
                        errorMessage = err.message ?: "Unable to accept Telegram call.",
                        statusSubtitle = "Accept failed"
                    )
                } else cur
            }
        }
        return res
    }

    private fun markCallEnded(callId: Int) {
        synchronized(inboundSignalingLock) {
            endedCallIds.remove(callId)
            endedCallIds.add(callId)
            while (endedCallIds.size > 128) {
                val iterator = endedCallIds.iterator()
                if (iterator.hasNext()) {
                    iterator.next()
                    iterator.remove()
                } else {
                    break
                }
            }
            readyNativeCallIds.remove(callId)
            pendingSignalingByCallId.remove(callId)
        }
    }

    private fun isCallEnded(callId: Int): Boolean = synchronized(inboundSignalingLock) {
        endedCallIds.contains(callId)
    }

    private fun clearCallTrackingState(callId: Int, removeVideoFlag: Boolean = true) {
        synchronized(inboundSignalingLock) {
            readyNativeCallIds.remove(callId)
            pendingSignalingByCallId.remove(callId)
        }
        startedNativeCallIds.remove(callId)
        acceptingCallIds.remove(callId)
        voiceOnlyCallIds.remove(callId)
        if (removeVideoFlag) {
            callWasVideoMap.remove(callId)
        }
    }

    fun fallbackToVoiceOnlyIfCameraDenied() {
        var changedCall: ActiveCallUi? = null
        _activeCall.update { cur ->
            if (cur == null || (!cur.isCameraEnabled && cur.isVoiceOnlyFallback)) {
                cur
            } else {
                voiceOnlyCallIds.add(cur.callId)
                cur.copy(
                    isCameraEnabled = false,
                    isVoiceOnlyFallback = true
                ).also { changedCall = it }
            }
        }
        val current = changedCall ?: return
        if (startedNativeCallIds.contains(current.callId)) {
            voipEngine.setVideoEnabled(current.callId.toLong(), false, current.isUsingFrontCamera)
        }
    }

    suspend fun handleMicrophonePermissionRevoked() {
        val current = _activeCall.value ?: return
        if (current.phase == TelegramCallPhase.ENDED || current.phase == TelegramCallPhase.ERROR) return
        val callId = current.callId
        val durationSec = current.connectedAtEpochMs?.let { started ->
            ((System.currentTimeMillis() - started) / 1000L).toInt().coerceAtLeast(0)
        } ?: 0
        val wasConnected = current.phase == TelegramCallPhase.ACTIVE || current.phase == TelegramCallPhase.CONNECTING
        callDiagnosticsJob.getAndSet(null)?.cancel()
        callReconnectGraceJobs.remove(callId)?.cancel()
        markCallEnded(callId)
        clearCallTrackingState(callId, removeVideoFlag = true)
        voipEngine.stopCall(callId.toLong())
        _activeCall.update { cur ->
            if (cur != null && cur.callId == callId) {
                cur.copy(
                    phase = TelegramCallPhase.ERROR,
                    errorMessage = "Microphone permission is required for Telegram calls.",
                    statusSubtitle = "Microphone permission revoked"
                )
            } else cur
        }
        activeDriver?.discardCall(
            callId = callId,
            isDisconnected = !wasConnected,
            duration = durationSec,
            isVideo = false
        )
    }

    suspend fun endOrDeclineCall(): Result<Unit> {
        val current = _activeCall.value ?: return Result.success(Unit)
        val callId = current.callId
        val durationSec = current.connectedAtEpochMs?.let { started ->
            ((System.currentTimeMillis() - started) / 1000L).toInt().coerceAtLeast(0)
        } ?: 0
        val wasConnected = current.phase == TelegramCallPhase.ACTIVE || current.phase == TelegramCallPhase.CONNECTING
        callDiagnosticsJob.getAndSet(null)?.cancel()
        callReconnectGraceJobs.remove(callId)?.cancel()
        markCallEnded(callId)
        clearCallTrackingState(callId, removeVideoFlag = false)
        voipEngine.stopCall(callId.toLong())

        val driver = activeDriver
        if (driver != null && current.phase != TelegramCallPhase.ENDED && current.phase != TelegramCallPhase.ERROR) {
            _activeCall.update { cur ->
                if (cur != null && cur.callId == callId) cur.copy(statusSubtitle = "Ending call...") else cur
            }
            driver.discardCall(
                callId = callId,
                isDisconnected = !wasConnected,
                duration = durationSec,
                isVideo = current.isCameraEnabled || current.isVideo
            )
        } else {
            _activeCall.value = null
        }
        return Result.success(Unit)
    }

    fun toggleCallMute() {
        var updated: ActiveCallUi? = null
        _activeCall.update { cur ->
            cur?.copy(isMicMuted = !cur.isMicMuted)?.also { updated = it }
        }
        val current = updated ?: return
        voipEngine.setMicMuted(current.callId.toLong(), current.isMicMuted)
    }

    fun toggleCallSpeaker() {
        var updated: ActiveCallUi? = null
        _activeCall.update { cur ->
            if (cur == null) null else {
                val nextSpeaker = !cur.isSpeakerOn
                cur.copy(isSpeakerOn = nextSpeaker).also { updated = it }
            }
        }
        val current = updated ?: return
        voipEngine.setSpeakerphoneEnabled(current.isSpeakerOn)
        val newRoute = voipEngine.currentAudioRoute.value
        val transportInfo = voipEngine.queryCallTransportSummary(current.callId.toLong())
        _activeCall.update { cur ->
            if (cur != null && cur.callId == current.callId) {
                cur.copy(
                    audioRoute = newRoute,
                    nativeTransportInfo = transportInfo ?: cur.nativeTransportInfo
                )
            } else cur
        }
    }

    fun toggleCallCamera() {
        var prevSpeaker = false
        var updated: ActiveCallUi? = null
        _activeCall.update { cur ->
            if (cur == null) null else {
                prevSpeaker = cur.isSpeakerOn
                val nextCamera = !cur.isCameraEnabled
                if (nextCamera) {
                    voiceOnlyCallIds.remove(cur.callId)
                }
                val nextSpeaker = if (nextCamera && !cur.isSpeakerOn) true else cur.isSpeakerOn
                cur.copy(
                    isVideo = cur.isVideo || nextCamera,
                    isCameraEnabled = nextCamera,
                    isVoiceOnlyFallback = if (nextCamera) false else cur.isVoiceOnlyFallback,
                    isSpeakerOn = nextSpeaker
                ).also { updated = it }
            }
        }
        val current = updated ?: return
        voipEngine.setVideoEnabled(current.callId.toLong(), current.isCameraEnabled, current.isUsingFrontCamera)
        if (current.isSpeakerOn != prevSpeaker) {
            voipEngine.setSpeakerphoneEnabled(current.isSpeakerOn)
        }
    }

    fun switchCallCamera() {
        var updated: ActiveCallUi? = null
        _activeCall.update { cur ->
            cur?.copy(isUsingFrontCamera = !cur.isUsingFrontCamera)?.also { updated = it }
        }
        val current = updated ?: return
        if (current.isCameraEnabled) {
            voipEngine.setVideoEnabled(current.callId.toLong(), true, current.isUsingFrontCamera)
        }
    }

    suspend fun submitCallRating(callId: Int, rating: Int, comment: String = ""): Result<Unit> {
        val driver = activeDriver
        _activeCall.value = null
        if (driver == null) return Result.success(Unit)
        return driver.sendCallRating(
            call = InputCallDiscarded(callId),
            rating = rating.coerceIn(1, 5),
            comment = comment.trim()
        ).toUnitResult()
    }

    fun dismissCallOverlay() {
        val current = _activeCall.value ?: return
        if (current.phase == TelegramCallPhase.ENDED || current.phase == TelegramCallPhase.ERROR) {
            _activeCall.value = null
        }
    }

    private fun buildTdCallProtocol(cfg: VoipProtocolConfig): CallProtocol = CallProtocol(
        udpP2p = cfg.udpP2p,
        udpReflector = cfg.udpReflector,
        minLayer = cfg.minLayer,
        maxLayer = cfg.maxLayer,
        libraryVersions = cfg.libraryVersions.toTypedArray()
    )

    private fun resolveCallPeerName(userId: Long): String {
        return TdLibDtoMappers.resolveUserName(rawUsers[userId]) ?: "Telegram User #$userId"
    }

    private fun resolveCallPeerPhoto(userId: Long): String? {
        val user = rawUsers[userId] ?: return null
        return TdLibDtoMappers.completedFilePath(user.profilePhoto?.small)
            ?: TdLibDtoMappers.completedFilePath(user.profilePhoto?.big)
            ?: user.profilePhoto?.small?.id?.let { downloadedAvatarPathsByFileId[it] }
            ?: user.profilePhoto?.big?.id?.let { downloadedAvatarPathsByFileId[it] }
    }

    private fun refreshCallPeerAsync(driver: TdLibSessionDriver, callId: Int, userId: Long) {
        if (rawUsers.containsKey(userId)) {
            val u = rawUsers[userId]
            scheduleAvatarDownloadIfNeeded(driver, u?.profilePhoto?.small ?: u?.profilePhoto?.big)
            return
        }
        scope.launch {
            val res = runCatching { driver.getUser(userId) }.getOrNull()
            if (res is TdlResult.Success && driver === activeDriver) {
                val u = res.result
                rawUsers[userId] = u
                val photoPath = scheduleAvatarDownloadIfNeeded(driver, u.profilePhoto?.small ?: u.profilePhoto?.big)
                val resolvedName = TdLibDtoMappers.resolveUserName(u) ?: return@launch
                _activeCall.update { cur ->
                    if (cur != null && cur.callId == callId) {
                        cur.copy(
                            peerName = resolvedName,
                            peerPhotoPath = photoPath ?: cur.peerPhotoPath
                        )
                    } else cur
                }
            }
        }
    }

    private suspend fun handleCallUpdate(driver: TdLibSessionDriver, call: Call) {
        val isTerminalUpdate = call.state is CallStateDiscarded || call.state is CallStateError
        if (!isTerminalUpdate && isCallEnded(call.id)) {
            return
        }
        callWasVideoMap[call.id] = call.isVideo || (callWasVideoMap[call.id] == true)
        val existing = _activeCall.value
        if (existing != null && existing.callId != call.id &&
            existing.phase != TelegramCallPhase.ENDED && existing.phase != TelegramCallPhase.ERROR
        ) {
            if (!call.isOutgoing && call.state is CallStatePending) {
                markCallEnded(call.id)
                driver.discardCall(callId = call.id, isDisconnected = false, isVideo = call.isVideo)
            }
            return
        }

        val base = if (existing != null && existing.callId == call.id) {
            existing
        } else {
            ActiveCallUi(
                callId = call.id,
                peerUserId = call.userId,
                peerName = resolveCallPeerName(call.userId),
                peerPhotoPath = resolveCallPeerPhoto(call.userId),
                isOutgoing = call.isOutgoing,
                isVideo = call.isVideo,
                phase = TelegramCallPhase.DIALING,
                isSpeakerOn = call.isVideo,
                isCameraEnabled = call.isVideo
            )
        }
        refreshCallPeerAsync(driver, call.id, call.userId)

        when (val st = call.state) {
            is CallStatePending -> {
                val phase = if (call.isOutgoing) TelegramCallPhase.DIALING else TelegramCallPhase.RINGING_INCOMING
                val sub = when {
                    !call.isOutgoing -> if (call.isVideo) "Incoming Telegram Video Call" else "Incoming Telegram Voice Call"
                    st.isReceived -> "Ringing..."
                    else -> "Calling..."
                }
                _activeCall.update { cur ->
                    if (cur != null && cur.callId == call.id &&
                        cur.phase != TelegramCallPhase.DIALING &&
                        cur.phase != TelegramCallPhase.RINGING_INCOMING
                    ) {
                        cur
                    } else {
                        val target = if (cur != null && cur.callId == call.id) cur else base
                        target.copy(phase = phase, statusSubtitle = sub)
                    }
                }
            }

            is CallStateExchangingKeys -> {
                _activeCall.update { cur ->
                    if (cur != null && cur.callId == call.id && (
                            cur.phase == TelegramCallPhase.CONNECTING ||
                                cur.phase == TelegramCallPhase.ACTIVE ||
                                cur.phase == TelegramCallPhase.ENDED ||
                                cur.phase == TelegramCallPhase.ERROR
                            )
                    ) {
                        cur
                    } else {
                        val target = if (cur != null && cur.callId == call.id) cur else base
                        target.copy(
                            phase = TelegramCallPhase.EXCHANGING_KEYS,
                            statusSubtitle = "Exchanging encryption keys..."
                        )
                    }
                }
            }

            is CallStateReady -> {
                val emojisList = st.emojis.toList()
                _activeCall.update { cur ->
                    val target = if (cur != null && cur.callId == call.id) cur else base
                    val mergedEmojis = emojisList.ifEmpty { target.emojis }
                    if (cur != null && cur.callId == call.id && (
                            cur.phase == TelegramCallPhase.ACTIVE ||
                                cur.phase == TelegramCallPhase.ENDED ||
                                cur.phase == TelegramCallPhase.ERROR
                            )
                    ) {
                        cur.copy(emojis = mergedEmojis)
                    } else {
                        target.copy(
                            phase = TelegramCallPhase.CONNECTING,
                            emojis = mergedEmojis,
                            statusSubtitle = "Connecting encrypted P2P media..."
                        )
                    }
                }
                val isAlreadyTerminal = existing != null && existing.callId == call.id &&
                    (existing.phase == TelegramCallPhase.ENDED || existing.phase == TelegramCallPhase.ERROR)
                if (!isAlreadyTerminal && startedNativeCallIds.add(call.id)) {
                    val servers = st.servers.map { srv ->
                        when (val type = srv.type) {
                            is CallServerTypeTelegramReflector -> VoipRtcServer(
                                id = srv.id,
                                ipv4 = srv.ipAddress,
                                ipv6 = srv.ipv6Address,
                                port = srv.port,
                                username = null,
                                password = null,
                                turn = false,
                                stun = false,
                                tcp = type.isTcp,
                                peerTag = type.peerTag.takeIf { it.isNotEmpty() }
                            )
                            is CallServerTypeWebrtc -> VoipRtcServer(
                                id = srv.id,
                                ipv4 = srv.ipAddress,
                                ipv6 = srv.ipv6Address,
                                port = srv.port,
                                username = type.username.takeIf { it.isNotEmpty() },
                                password = type.password.takeIf { it.isNotEmpty() },
                                turn = type.supportsTurn,
                                stun = type.supportsStun,
                                tcp = false,
                                peerTag = null
                            )
                        }
                    }
                    val forceVoiceOnly = voiceOnlyCallIds.contains(call.id)
                    val latestUi = _activeCall.value?.takeIf { it.callId == call.id } ?: base
                    val connectRes = voipEngine.createAndConnectP2pCall(
                        callId = call.id.toLong(),
                        isOutgoing = call.isOutgoing,
                        isVideo = !forceVoiceOnly && (latestUi.isCameraEnabled || call.isVideo),
                        encryptionKey = st.encryptionKey,
                        servers = servers,
                        libraryVersions = st.protocol.libraryVersions.toList(),
                        allowP2p = st.allowP2p,
                        customParameters = st.customParameters,
                        useFrontCamera = latestUi.isUsingFrontCamera
                    )
                    if (connectRes.isSuccess) {
                        var abortedMidConnect = false
                        synchronized(inboundSignalingLock) {
                            if (startedNativeCallIds.contains(call.id) && !endedCallIds.contains(call.id)) {
                                val queued = pendingSignalingByCallId.remove(call.id)
                                readyNativeCallIds.add(call.id)
                                queued?.forEach { pkt ->
                                    if (pkt.isNotEmpty()) {
                                        voipEngine.sendSignalingData(call.id.toLong(), pkt)
                                    }
                                }
                            } else {
                                pendingSignalingByCallId.remove(call.id)
                                abortedMidConnect = true
                            }
                        }
                        if (abortedMidConnect) {
                            voipEngine.stopCall(call.id.toLong())
                        } else {
                            val routeNow = voipEngine.currentAudioRoute.value
                            val diag = voipEngine.queryCallTransportSummary(call.id.toLong())
                            _activeCall.update { cur ->
                                if (cur != null && cur.callId == call.id) {
                                    cur.copy(
                                        audioRoute = routeNow,
                                        nativeTransportInfo = diag ?: cur.nativeTransportInfo
                                    )
                                } else cur
                            }
                        }
                    } else {
                        val alreadyEnded = isCallEnded(call.id)
                        markCallEnded(call.id)
                        clearCallTrackingState(call.id, removeVideoFlag = false)
                        if (!alreadyEnded) {
                            val msg = connectRes.exceptionOrNull()?.message ?: "Failed to start native NTgCalls stream."
                            _activeCall.update { cur ->
                                val target = if (cur != null && cur.callId == call.id) cur else base
                                target.copy(
                                    phase = TelegramCallPhase.ERROR,
                                    emojis = st.emojis.toList(),
                                    errorMessage = msg,
                                    statusSubtitle = msg
                                )
                            }
                            driver.discardCall(callId = call.id, isDisconnected = true, isVideo = call.isVideo)
                        }
                    }
                }
            }

            is CallStateHangingUp -> {
                _activeCall.update { cur ->
                    val target = if (cur != null && cur.callId == call.id) cur else base
                    target.copy(statusSubtitle = "Ending call...")
                }
            }

            is CallStateDiscarded -> {
                callDiagnosticsJob.getAndSet(null)?.cancel()
                callReconnectGraceJobs.remove(call.id)?.cancel()
                markCallEnded(call.id)
                clearCallTrackingState(call.id, removeVideoFlag = true)
                voipEngine.stopCall(call.id.toLong())
                if (st.needRating) {
                    _activeCall.update { cur ->
                        val target = if (cur != null && cur.callId == call.id) cur else base
                        target.copy(
                            phase = TelegramCallPhase.ENDED,
                            discardNeedRating = true,
                            isReconnecting = false,
                            statusSubtitle = "Call ended"
                        )
                    }
                } else {
                    _activeCall.update { cur -> if (cur?.callId == call.id) null else cur }
                }
            }

            is CallStateError -> {
                callDiagnosticsJob.getAndSet(null)?.cancel()
                callReconnectGraceJobs.remove(call.id)?.cancel()
                markCallEnded(call.id)
                clearCallTrackingState(call.id, removeVideoFlag = true)
                voipEngine.stopCall(call.id.toLong())
                _activeCall.update { cur ->
                    val target = if (cur != null && cur.callId == call.id) cur else base
                    target.copy(
                        phase = TelegramCallPhase.ERROR,
                        isReconnecting = false,
                        errorMessage = st.error.message,
                        statusSubtitle = st.error.message
                    )
                }
            }
        }
    }

    private fun handleIncomingSignalingData(callId: Int, data: ByteArray) {
        if (data.isEmpty()) return
        synchronized(inboundSignalingLock) {
            if (endedCallIds.contains(callId)) return
            val pkt = data.copyOf()
            if (readyNativeCallIds.contains(callId)) {
                voipEngine.sendSignalingData(callId.toLong(), pkt)
            } else {
                pendingSignalingByCallId.getOrPut(callId) { mutableListOf() }.add(pkt)
            }
        }
    }

    private fun handleVoipEngineConnectionChanged(callId: Int, state: VoipConnectionState) {
        if (isCallEnded(callId)) return
        val snapshot = _activeCall.value ?: return
        if (snapshot.callId != callId ||
            snapshot.phase == TelegramCallPhase.ENDED ||
            snapshot.phase == TelegramCallPhase.ERROR
        ) return
        when (state) {
            VoipConnectionState.CONNECTING -> {
                _activeCall.update { cur ->
                    if (cur == null || cur.callId != callId) cur else if (cur.phase != TelegramCallPhase.ACTIVE) {
                        cur.copy(
                            phase = TelegramCallPhase.CONNECTING,
                            isReconnecting = false,
                            statusSubtitle = "Connecting peer-to-peer..."
                        )
                    } else {
                        cur.copy(
                            isReconnecting = true,
                            statusSubtitle = "Reconnecting encrypted media..."
                        )
                    }
                }
            }
            VoipConnectionState.CONNECTED -> {
                callReconnectGraceJobs.remove(callId)?.cancel()
                val transport = voipEngine.queryCallTransportSummary(callId.toLong())
                val routeNow = voipEngine.currentAudioRoute.value
                _activeCall.update { cur ->
                    if (cur == null || cur.callId != callId ||
                        cur.phase == TelegramCallPhase.ENDED ||
                        cur.phase == TelegramCallPhase.ERROR
                    ) cur else cur.copy(
                        phase = TelegramCallPhase.ACTIVE,
                        isReconnecting = false,
                        audioRoute = routeNow,
                        nativeTransportInfo = transport ?: cur.nativeTransportInfo,
                        connectedAtEpochMs = cur.connectedAtEpochMs ?: System.currentTimeMillis(),
                        statusSubtitle = "End-to-End Encrypted"
                    )
                }
                startCallDiagnosticsLoop(callId)
            }
            VoipConnectionState.FAILED,
            VoipConnectionState.TIMEOUT -> {
                val cur = _activeCall.value
                if (cur != null && cur.callId == callId && cur.phase == TelegramCallPhase.ACTIVE && !cur.isReconnecting) {
                    _activeCall.update { latest ->
                        if (latest != null && latest.callId == callId) {
                            latest.copy(
                                isReconnecting = true,
                                statusSubtitle = "Weak network — reconnecting peer-to-peer..."
                            )
                        } else latest
                    }
                    callReconnectGraceJobs.remove(callId)?.cancel()
                    callReconnectGraceJobs[callId] = scope.launch {
                        delay(2_500L)
                        val latest = _activeCall.value
                        if (latest != null && latest.callId == callId && latest.isReconnecting &&
                            latest.phase != TelegramCallPhase.ENDED && latest.phase != TelegramCallPhase.ERROR
                        ) {
                            finalizeCallFailure(callId, state)
                        }
                    }
                    return
                }
                callReconnectGraceJobs.remove(callId)?.cancel()
                finalizeCallFailure(callId, state)
            }
            VoipConnectionState.CLOSED -> {
                callDiagnosticsJob.getAndSet(null)?.cancel()
                callReconnectGraceJobs.remove(callId)?.cancel()
                markCallEnded(callId)
                clearCallTrackingState(callId, removeVideoFlag = false)
                voipEngine.stopCall(callId.toLong())
                _activeCall.update { cur ->
                    if (cur != null && cur.callId == callId &&
                        cur.phase != TelegramCallPhase.ENDED && cur.phase != TelegramCallPhase.ERROR
                    ) {
                        null
                    } else {
                        cur
                    }
                }
            }
        }
    }

    private fun startCallDiagnosticsLoop(callId: Int) {
        callDiagnosticsJob.getAndSet(null)?.cancel()
        val job = scope.launch {
            while (true) {
                delay(3_500L)
                val cur = _activeCall.value
                if (cur == null || cur.callId != callId || cur.phase != TelegramCallPhase.ACTIVE) {
                    break
                }
                val summary = voipEngine.queryCallTransportSummary(callId.toLong())
                val route = voipEngine.currentAudioRoute.value
                if (summary != null || cur.audioRoute != route) {
                    _activeCall.update { latest ->
                        if (latest != null && latest.callId == callId && latest.phase == TelegramCallPhase.ACTIVE) {
                            latest.copy(
                                audioRoute = route,
                                nativeTransportInfo = summary ?: latest.nativeTransportInfo
                            )
                        } else latest
                    }
                }
            }
        }
        callDiagnosticsJob.getAndSet(job)?.cancel()
        if (isCallEnded(callId)) {
            job.cancel()
            callDiagnosticsJob.compareAndSet(job, null)
        }
    }

    private fun finalizeCallFailure(
        callId: Int,
        state: VoipConnectionState
    ) {
        callDiagnosticsJob.getAndSet(null)?.cancel()
        markCallEnded(callId)
        clearCallTrackingState(callId, removeVideoFlag = false)
        voipEngine.stopCall(callId.toLong())
        var isVideoCall = false
        _activeCall.update { cur ->
            if (cur != null && cur.callId == callId) {
                isVideoCall = cur.isVideo
                cur.copy(
                    phase = TelegramCallPhase.ERROR,
                    isReconnecting = false,
                    errorMessage = if (state == VoipConnectionState.TIMEOUT) "Call connection timed out." else "Call connection failed.",
                    statusSubtitle = if (state == VoipConnectionState.TIMEOUT) "Connection timed out" else "Connection failed"
                )
            } else cur
        }
        scope.launch {
            activeDriver?.discardCall(callId = callId, isDisconnected = true, isVideo = isVideoCall)
        }
    }

    private fun startCollectors(driver: TdLibSessionDriver) {
        val jobs = mutableListOf<Job>()

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.authorizationStateUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                handleAuthorizationState(driver, update.authorizationState)
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.connectionStateUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val mapped = TdLibDtoMappers.mapConnectionState(update.state)
                val previous = _connectionState.value
                _connectionState.value = mapped
                if (mapped == TdLibConnectionState.READY && _authState.value is TdLibAuthState.Ready) {
                    if (previous != TdLibConnectionState.READY || rawChats.isEmpty() || _contacts.value.isEmpty()) {
                        scope.launch {
                            if (driver !== activeDriver) return@launch
                            refreshChats()
                            loadContacts()
                        }
                    }
                }
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.newChatUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                rawChats[update.chat.id] = update.chat
                publishSortedChats()
                scope.launch {
                    if (driver !== activeDriver) return@launch
                    hydrateChatPeerMetadata(driver, update.chat)
                    publishSortedChats()
                }
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.chatTitleUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val existing = rawChats[update.chatId]
                if (existing != null) {
                    rawChats[update.chatId] = copyChatWithUpdates(
                        chat = existing,
                        title = update.title
                    )
                    publishSortedChats()
                } else {
                    scope.launch {
                        if (driver !== activeDriver) return@launch
                        (driver.getChat(update.chatId) as? TdlResult.Success)?.result?.let {
                            if (driver !== activeDriver) return@launch
                            rawChats[it.id] = it
                            hydrateChatPeerMetadata(driver, it)
                            publishSortedChats()
                        }
                    }
                }
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.chatPhotoUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val existing = rawChats[update.chatId]
                if (existing != null) {
                    rawChats[update.chatId] = copyChatWithUpdates(
                        chat = existing,
                        photo = update.photo
                    )
                    scheduleAvatarDownloadIfNeeded(driver, update.photo?.small ?: update.photo?.big)
                    publishSortedChats()
                }
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.chatLastMessageUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val existing = rawChats[update.chatId]
                if (existing != null) {
                    rawChats[update.chatId] = copyChatWithUpdates(
                        chat = existing,
                        lastMessage = update.lastMessage,
                        positions = update.positions
                    )
                    publishSortedChats()
                } else {
                    scope.launch {
                        if (driver !== activeDriver) return@launch
                        (driver.getChat(update.chatId) as? TdlResult.Success)?.result?.let {
                            if (driver !== activeDriver) return@launch
                            rawChats[it.id] = it
                            hydrateChatPeerMetadata(driver, it)
                            publishSortedChats()
                        }
                    }
                }
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.chatPositionUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val existing = rawChats[update.chatId]
                if (existing != null) {
                    if (update.position.list is ChatListArchive && update.position.order > 0L) {
                        archivedChatIds.add(update.chatId)
                    } else if (update.position.list is ChatListMain && update.position.order > 0L) {
                        archivedChatIds.remove(update.chatId)
                    }
                    val updatedPositions = (existing.positions.filterNot {
                        it.list::class == update.position.list::class
                    } + update.position).toTypedArray()
                    rawChats[update.chatId] = copyChatWithUpdates(
                        chat = existing,
                        positions = updatedPositions
                    )
                    publishSortedChats()
                }
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.chatReadInboxUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val existing = rawChats[update.chatId]
                if (existing != null) {
                    rawChats[update.chatId] = copyChatWithUpdates(
                        chat = existing,
                        unreadCount = update.unreadCount,
                        lastReadInboxMessageId = update.lastReadInboxMessageId
                    )
                    publishSortedChats()
                    if (update.unreadCount == 0) {
                        _messageNotificationClearEvents.tryEmit(
                            MessageNotificationClearEvent.ChatRead(currentSessionAccountId, update.chatId)
                        )
                    }
                }
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.chatReadOutboxUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val existing = rawChats[update.chatId]
                if (existing != null) {
                    rawChats[update.chatId] = copyChatWithUpdates(
                        chat = existing,
                        lastReadOutboxMessageId = update.lastReadOutboxMessageId
                    )
                    publishChatMessages(update.chatId)
                }
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.chatNotificationSettingsUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val existing = rawChats[update.chatId] ?: return@collect
                rawChats[update.chatId] = copyChatWithUpdates(
                    chat = existing,
                    notificationSettings = update.notificationSettings
                )
                publishSortedChats()
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.chatActionUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val senderUid = (update.senderId as? MessageSenderUser)?.userId
                if (senderUid != null && senderUid == meUserId && meUserId != 0L) return@collect
                val chat = rawChats[update.chatId]
                val isGroup = chat?.type is ChatTypeBasicGroup ||
                    (chat?.type is ChatTypeSupergroup && !(chat.type as ChatTypeSupergroup).isChannel)
                val senderName = when (val s = update.senderId) {
                    is MessageSenderUser -> TdLibDtoMappers.resolveUserName(rawUsers[s.userId])
                    is MessageSenderChat -> rawChats[s.chatId]?.title
                }
                val label = TdLibDtoMappers.mapChatAction(update.action, senderName, isGroup)
                typingClearJobs.remove(update.chatId)?.cancel()
                if (label == null) {
                    typingStatusByChat.remove(update.chatId)
                } else {
                    typingStatusByChat[update.chatId] = label
                    typingClearJobs[update.chatId] = scope.launch {
                        delay(6_000L)
                        if (typingStatusByChat[update.chatId] == label) {
                            typingStatusByChat.remove(update.chatId)
                            publishSortedChats()
                        }
                    }
                }
                publishSortedChats()
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.chatDraftMessageUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val existing = rawChats[update.chatId] ?: return@collect
                rawChats[update.chatId] = copyChatWithUpdates(
                    chat = existing,
                    positions = if (update.positions.isNotEmpty()) update.positions else existing.positions,
                    draftMessage = update.draftMessage,
                    clearDraft = (update.draftMessage == null)
                )
                publishSortedChats()
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.chatMessageAutoDeleteTimeUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val existing = rawChats[update.chatId] ?: return@collect
                rawChats[update.chatId] = copyChatWithUpdates(
                    chat = existing,
                    messageAutoDeleteTime = update.messageAutoDeleteTime
                )
                publishSortedChats()
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.chatFoldersUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val mapped = update.chatFolders.map { TdLibDtoMappers.mapChatFolder(it) }
                _chatFolders.value = mapped
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.newMessageUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val msg = update.message
                if (!msg.isOutgoing) {
                    typingClearJobs.remove(msg.chatId)?.cancel()
                    if (typingStatusByChat.remove(msg.chatId) != null) {
                        publishSortedChats()
                    }
                }
                rawMessages.getOrPut(msg.chatId) { ConcurrentHashMap() }[msg.id] = msg
                ensureSenderLoaded(msg)
                scheduleMessageMediaAutoDownloadIfNeeded(driver, msg)
                when (val rm = msg.replyMarkup) {
                    is ReplyMarkupShowKeyboard -> {
                        _replyKeyboardByChat.value = _replyKeyboardByChat.value + (msg.chatId to TdLibDtoMappers.mapReplyKeyboard(rm))
                    }
                    is ReplyMarkupRemoveKeyboard -> {
                        _replyKeyboardByChat.value = _replyKeyboardByChat.value + (msg.chatId to null)
                    }
                    else -> Unit
                }
                publishChatMessages(msg.chatId)
                val existingChat = rawChats[msg.chatId]
                if (existingChat != null) {
                    val currentLastId = existingChat.lastMessage?.id ?: 0L
                    if (msg.id >= currentLastId) {
                        rawChats[msg.chatId] = copyChatWithUpdates(
                            chat = existingChat,
                            lastMessage = msg
                        )
                        publishSortedChats()
                    }
                    maybeEmitIncomingMessageAlert(msg, existingChat)
                } else {
                    scope.launch {
                        if (driver !== activeDriver) return@launch
                        (driver.getChat(msg.chatId) as? TdlResult.Success)?.result?.let { fetched ->
                            if (driver !== activeDriver) return@launch
                            rawChats[fetched.id] = fetched
                            hydrateChatPeerMetadata(driver, fetched)
                            publishSortedChats()
                            maybeEmitIncomingMessageAlert(msg, fetched)
                        }
                    }
                }
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.messageSendSucceededUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val msg = update.message
                val chatMap = rawMessages.getOrPut(msg.chatId) { ConcurrentHashMap() }
                chatMap.remove(update.oldMessageId)
                chatMap[msg.id] = msg
                val oldKey = msg.chatId to update.oldMessageId
                val newKey = msg.chatId to msg.id
                val trackedFileId = messageIdToTransferFileId.remove(oldKey) ?: messageIdToTransferFileId.remove(newKey)
                if (trackedFileId != null) {
                    val mapped = TdLibDtoMappers.mapMessage(msg, rawUsers, rawChats, 0L)
                    val finalFileId = mapped.media?.fileId ?: trackedFileId
                    if (finalFileId != trackedFileId) {
                        migrateTransferFileId(trackedFileId, finalFileId)
                    }
                    fileIdToMessageKey.remove(trackedFileId)
                    fileIdToMessageKey.remove(finalFileId)
                    markChatUploadCompleted(finalFileId)
                }
                publishChatMessages(msg.chatId)
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.messageSendFailedUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val msg = update.message
                val chatMap = rawMessages.getOrPut(msg.chatId) { ConcurrentHashMap() }
                chatMap.remove(update.oldMessageId)
                chatMap[msg.id] = msg
                val oldKey = msg.chatId to update.oldMessageId
                val newKey = msg.chatId to msg.id
                val trackedFileId = messageIdToTransferFileId.remove(oldKey) ?: messageIdToTransferFileId.remove(newKey)
                if (trackedFileId != null) {
                    fileIdToMessageKey.remove(trackedFileId)
                    markChatUploadFailed(trackedFileId, "TDLib (${update.error.code}): ${update.error.message}")
                }
                publishChatMessages(msg.chatId)
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.messageContentUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val chatMap = rawMessages[update.chatId] ?: return@collect
                val existing = chatMap[update.messageId] ?: return@collect
                val oldText = TdLibDtoMappers.describeMessageContent(existing.content)
                val newText = TdLibDtoMappers.describeMessageContent(update.newContent)
                if (oldText.isNotBlank() && oldText != newText) {
                    val senderLabel = TdLibDtoMappers.mapMessage(existing, rawUsers, rawChats, 0L).senderName
                    recordGhostEvent(
                        GhostCapturedEvent(
                            id = "edit_${update.chatId}_${update.messageId}_${System.nanoTime()}",
                            chatId = update.chatId,
                            messageId = update.messageId,
                            senderName = senderLabel,
                            originalText = oldText,
                            updatedText = newText,
                            timestampLabel = formatUnixTimestamp((System.currentTimeMillis() / 1000L).toInt()),
                            kind = GhostEventKind.EDITED
                        )
                    )
                }
                val updatedMsg = copyMessageWithUpdates(existing, content = update.newContent)
                chatMap[update.messageId] = updatedMsg
                val msgKey = update.chatId to update.messageId
                val trackedFileId = messageIdToTransferFileId[msgKey]
                if (trackedFileId != null) {
                    val newMediaFileId = TdLibDtoMappers.mapMessage(updatedMsg, rawUsers, rawChats, 0L).media?.fileId
                    if (newMediaFileId != null && newMediaFileId != trackedFileId) {
                        migrateTransferFileId(trackedFileId, newMediaFileId)
                    }
                }
                publishChatMessages(update.chatId)
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.messageEditedUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val chatMap = rawMessages[update.chatId] ?: return@collect
                val existing = chatMap[update.messageId] ?: return@collect
                chatMap[update.messageId] = copyMessageWithUpdates(existing, editDate = update.editDate)
                publishChatMessages(update.chatId)
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.messageIsPinnedUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val chatMap = rawMessages[update.chatId] ?: return@collect
                val existing = chatMap[update.messageId] ?: return@collect
                chatMap[update.messageId] = copyMessageWithUpdates(existing, isPinned = update.isPinned)
                publishChatMessages(update.chatId)
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.messageInteractionInfoUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val chatMap = rawMessages[update.chatId] ?: return@collect
                val existing = chatMap[update.messageId] ?: return@collect
                chatMap[update.messageId] = copyMessageWithUpdates(existing, interactionInfo = update.interactionInfo)
                publishChatMessages(update.chatId)
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.deleteMessagesUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                if (!update.fromCache) {
                    val chatMap = rawMessages[update.chatId]
                    update.messageIds.forEach { msgId ->
                        val removed = chatMap?.remove(msgId)
                        if (removed != null) {
                            val mapped = TdLibDtoMappers.mapMessage(removed, rawUsers, rawChats, 0L)
                            val desc = TdLibDtoMappers.describeMessageContent(removed.content)
                            recordGhostEvent(
                                GhostCapturedEvent(
                                    id = "del_${update.chatId}_${msgId}_${System.nanoTime()}",
                                    chatId = update.chatId,
                                    messageId = msgId,
                                    senderName = mapped.senderName,
                                    originalText = desc.ifBlank { mapped.media?.fileName ?: "Deleted message" },
                                    attachmentSummary = mapped.media?.fileName,
                                    timestampLabel = formatUnixTimestamp(removed.date),
                                    kind = GhostEventKind.DELETED
                                )
                            )
                        }
                        messageIdToTransferFileId.remove(update.chatId to msgId)?.let { fid ->
                            fileIdToMessageKey.remove(fid)
                        }
                    }
                    if (chatMap != null) {
                        publishChatMessages(update.chatId)
                    }
                    val accountId = currentSessionAccountId
                    val deletedIds = update.messageIds.toList()
                    _deletedMessageEvents.tryEmit(update.chatId to deletedIds.toSet())
                    scope.launch {
                        runCatching { localCacheStore.deleteMessages(accountId, update.chatId, deletedIds) }
                    }
                }
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.userUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val updatedUser = update.user
                rawUsers[updatedUser.id] = updatedUser
                val isMe = (updatedUser.id == meUserId && meUserId != 0L)
                val resolvedAvatarPath = scheduleAvatarDownloadIfNeeded(
                    driver = driver,
                    file = updatedUser.profilePhoto?.small ?: updatedUser.profilePhoto?.big,
                    isMeAvatar = isMe
                )
                if (isMe) {
                    val ready = _authState.value as? TdLibAuthState.Ready
                    if (ready != null) {
                        val displayName = TdLibDtoMappers.resolveUserName(updatedUser) ?: ready.userDisplayName
                        val phone = updatedUser.phoneNumber.takeIf { it.isNotBlank() }
                            ?.let { maskPhoneNumber("+$it") }
                            ?: ready.phoneMasked
                        val username = updatedUser.usernames?.activeUsernames?.firstOrNull() ?: ready.username
                        val nextPhoto = if (updatedUser.profilePhoto == null) null else (resolvedAvatarPath ?: ready.profilePhotoPath)
                        _authState.value = ready.copy(
                            userDisplayName = displayName,
                            phoneMasked = phone,
                            username = username,
                            profilePhotoPath = nextPhoto
                        )
                        val sessionAccountId = currentSessionAccountId
                        scope.launch {
                            if (driver !== activeDriver || sessionAccountId != currentSessionAccountId) return@launch
                            persistActiveAccountSummary(
                                accountId = sessionAccountId,
                                userId = updatedUser.id,
                                displayName = displayName,
                                phoneMasked = phone,
                                username = username,
                                profilePhotoPath = nextPhoto
                            )
                        }
                    }
                }
                publishSortedChats()
                val accountId = currentSessionAccountId
                val cachedUser = updatedUser.toCacheEntity(
                    accountId = accountId,
                    isBlocked = blockedUserIds.contains(updatedUser.id)
                )
                scope.launch {
                    runCatching { localCacheStore.upsertUsers(listOf(cachedUser)) }
                }

                val currentContacts = _contacts.value
                val inContacts = currentContacts.any { it.userId == updatedUser.id }
                if (updatedUser.isContact) {
                    _contactUserIds.value = _contactUserIds.value + updatedUser.id
                    val mappedContact = mapUserToContact(updatedUser)
                    _contacts.value = if (inContacts) {
                        currentContacts.map { if (it.userId == updatedUser.id) mappedContact else it }
                    } else {
                        currentContacts + mappedContact
                    }
                } else {
                    _contactUserIds.value = _contactUserIds.value - updatedUser.id
                    if (inContacts) {
                        _contacts.value = currentContacts.filterNot { it.userId == updatedUser.id }
                    }
                }

                rawChats.values
                    .filter { (it.type as? dev.g000sha256.tdl.dto.ChatTypePrivate)?.userId == updatedUser.id }
                    .forEach { chat ->
                        if (rawMessages.containsKey(chat.id)) {
                            publishChatMessages(chat.id)
                        }
                    }
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.fileUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                handleFileUpdate(update.file)
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.chatReplyMarkupUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val kb = TdLibDtoMappers.mapReplyKeyboard(update.replyMarkupMessage?.replyMarkup)
                _replyKeyboardByChat.value = _replyKeyboardByChat.value + (update.chatId to kb)
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.pollUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val updatedPoll = update.poll
                for ((chatId, msgMap) in rawMessages) {
                    var changed = false
                    for ((msgId, msg) in msgMap) {
                        val content = msg.content
                        if (content is MessagePoll && content.poll.id == updatedPoll.id) {
                            msgMap[msgId] = copyMessageWithUpdates(
                                msg = msg,
                                content = MessagePoll(
                                    poll = updatedPoll,
                                    description = content.description,
                                    media = content.media,
                                    canAddOption = content.canAddOption
                                )
                            )
                            changed = true
                        }
                    }
                    if (changed) {
                        publishChatMessages(chatId)
                    }
                }
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.callUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                runCatching {
                    handleCallUpdate(driver, update.call)
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    val cur = _activeCall.value
                    if (cur != null && cur.callId == update.call.id &&
                        cur.phase != TelegramCallPhase.ENDED && cur.phase != TelegramCallPhase.ERROR
                    ) {
                        callDiagnosticsJob.getAndSet(null)?.cancel()
                        callReconnectGraceJobs.remove(update.call.id)?.cancel()
                        markCallEnded(update.call.id)
                        clearCallTrackingState(update.call.id, removeVideoFlag = true)
                        runCatching { voipEngine.stopCall(update.call.id.toLong()) }
                        _activeCall.value = cur.copy(
                            phase = TelegramCallPhase.ERROR,
                            errorMessage = err.message ?: "Telegram call state error.",
                            statusSubtitle = "Call error"
                        )
                    }
                }
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.newCallSignalingDataUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                runCatching {
                    handleIncomingSignalingData(update.callId, update.data)
                }
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.chatActiveStoriesUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                handleChatActiveStoriesUpdate(driver, update.activeStories)
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.storyUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                val s = update.story
                unavailableStoryKeys.remove(s.posterChatId to s.id)
                storiesByKey[s.posterChatId to s.id] = s
                scheduleStoryMediaDownloads(driver, s, priority = 16)
                republishActiveStories()
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.storyDeletedUpdates.collect { update ->
                if (driver !== activeDriver) return@collect
                storiesByKey.remove(update.storyPosterChatId to update.storyId)
                chatActiveStoriesByChatId[update.storyPosterChatId]?.let { cur ->
                    val remaining = cur.stories.filterNot { it.storyId == update.storyId }.toTypedArray()
                    if (remaining.isEmpty()) {
                        chatActiveStoriesByChatId.remove(update.storyPosterChatId)
                    } else {
                        chatActiveStoriesByChatId[update.storyPosterChatId] = ChatActiveStories(
                            chatId = cur.chatId,
                            list = cur.list,
                            order = cur.order,
                            canBeArchived = cur.canBeArchived,
                            maxReadStoryId = cur.maxReadStoryId,
                            stories = remaining
                        )
                    }
                }
                republishActiveStories()
            }
        }

        collectorJobs = jobs
    }

    private fun recordGhostEvent(event: GhostCapturedEvent) {
        val existingList = _ghostEventsByChat.value[event.chatId].orEmpty()
        val updated = (listOf(event) + existingList).take(50)
        _ghostEventsByChat.value = _ghostEventsByChat.value + (event.chatId to updated)
    }

    private suspend fun handleAuthorizationState(
        driver: TdLibSessionDriver,
        state: AuthorizationState
    ) {
        var shouldRestartAfterUnlock = false
        var closedAccountToRemove: String? = null
        authMutex.withLock {
            if (driver !== activeDriver) return@withLock
            try {
                when (state) {
                    is AuthorizationStateWaitTdlibParameters -> {
                        if (activeDriverParametersSent) {
                            return@withLock
                        }
                        activeDriverParametersSent = true
                        _authState.value = TdLibAuthState.WaitTdlibParameters
                        val acctId = currentSessionAccountId
                        val dbDir = environment.databaseDirFor(acctId).apply { mkdirs() }
                        val filesDir = environment.filesDirFor(acctId).apply { mkdirs() }
                        val dbKey = accountStore.getOrCreateDbKeyForAccount(acctId)
                        val res = try {
                            driver.setTdlibParameters(
                                databaseDirectory = dbDir.absolutePath,
                                filesDirectory = filesDir.absolutePath,
                                databaseEncryptionKey = dbKey,
                                apiId = environment.apiId,
                                apiHash = environment.apiHash,
                                systemLanguageCode = environment.systemLanguageCode,
                                deviceModel = environment.deviceModel,
                                systemVersion = environment.systemVersion,
                                applicationVersion = environment.applicationVersion
                            )
                        } finally {
                            dbKey.fill(0)
                        }
                        if (res is TdlResult.Failure) {
                            activeDriverParametersSent = false
                            _authState.value = TdLibAuthState.Error("SetTdlibParameters failed (${res.code}): ${res.message}")
                        }
                    }

                    is AuthorizationStateWaitPhoneNumber -> {
                        clearInMemoryCaches()
                        val acctId = currentSessionAccountId
                        val saved = accountStore.accountsFlow.first()
                        if (saved.any { it.accountId == acctId }) {
                            accountStore.removeAccount(acctId)
                            localCacheStore.clearAccountCache(acctId)
                        }
                        _authState.value = TdLibAuthState.WaitPhoneNumber
                    }

                    is AuthorizationStateWaitCode -> {
                        clearInMemoryCaches()
                        val masked = maskPhoneNumber(
                            state.codeInfo.phoneNumber.ifBlank { lastSubmittedPhone }
                        )
                        val codeType = state.codeInfo.type
                        _authState.value = TdLibAuthState.WaitCode(
                            phoneNumberMasked = masked,
                            deliveryMethod = TdLibDtoMappers.mapCodeDeliveryMethod(codeType),
                            timeoutSec = state.codeInfo.timeout.coerceAtLeast(0),
                            canResend = state.codeInfo.nextType != null,
                            codeLength = TdLibDtoMappers.mapCodeLength(codeType),
                            deliveryInstruction = TdLibDtoMappers.mapCodeDeliveryInstruction(codeType, masked),
                            nextDeliveryMethod = state.codeInfo.nextType?.let { TdLibDtoMappers.mapCodeDeliveryMethod(it) },
                            isTextCode = TdLibDtoMappers.mapIsTextCode(codeType)
                        )
                    }

                    is AuthorizationStateWaitEmailAddress -> {
                        clearInMemoryCaches()
                        _authState.value = TdLibAuthState.WaitEmailAddress(
                            allowAppleId = state.allowAppleId,
                            allowGoogleId = state.allowGoogleId
                        )
                    }

                    is AuthorizationStateWaitEmailCode -> {
                        clearInMemoryCaches()
                        _authState.value = TdLibAuthState.WaitEmailCode(
                            emailPattern = state.codeInfo.emailAddressPattern,
                            length = state.codeInfo.length,
                            allowAppleId = state.allowAppleId,
                            allowGoogleId = state.allowGoogleId
                        )
                    }

                    is AuthorizationStateWaitRegistration -> {
                        clearInMemoryCaches()
                        _authState.value = TdLibAuthState.WaitRegistration(
                            termsOfServiceText = state.termsOfService.text.text,
                            minUserAge = state.termsOfService.minUserAge,
                            showTermsPopup = state.termsOfService.showPopup
                        )
                    }

                    is AuthorizationStateWaitPassword -> {
                        clearInMemoryCaches()
                        _authState.value = TdLibAuthState.WaitPassword(
                            hint = state.passwordHint.takeIf { it.isNotBlank() },
                            hasRecoveryEmailAddress = state.hasRecoveryEmailAddress,
                            recoveryEmailPattern = state.recoveryEmailAddressPattern.takeIf { it.isNotBlank() }
                        )
                    }

                    is AuthorizationStateReady -> {
                        val sessionAccountId = currentSessionAccountId
                        previousAccountBeforePendingAdd = null
                        sessionReadyEpochSec = System.currentTimeMillis() / 1000L
                        val meRes = driver.getMe()
                        val me = (meRes as? TdlResult.Success)?.result
                        if (me != null) {
                            meUserId = me.id
                            rawUsers[me.id] = me
                            me.profilePhoto?.small?.id?.let {
                                avatarFileIds.add(it)
                                meAvatarFileIds.add(it)
                            }
                            me.profilePhoto?.big?.id?.let {
                                avatarFileIds.add(it)
                                meAvatarFileIds.add(it)
                            }
                        }
                        val initialPhoto = TdLibDtoMappers.completedFilePath(me?.profilePhoto?.small)
                            ?: TdLibDtoMappers.completedFilePath(me?.profilePhoto?.big)
                        if (initialPhoto != null) {
                            me?.profilePhoto?.small?.id?.let { downloadedAvatarPathsByFileId[it] = initialPhoto }
                        }
                        val displayName = TdLibDtoMappers.resolveUserName(me) ?: "Telegram User"
                        val phone = me?.phoneNumber?.takeIf { it.isNotBlank() }
                            ?.let { maskPhoneNumber("+$it") }
                            ?: maskPhoneNumber(lastSubmittedPhone)
                        val username = me?.usernames?.activeUsernames?.firstOrNull()
                        _authState.value = TdLibAuthState.Ready(
                            userDisplayName = displayName,
                            phoneMasked = phone,
                            userId = me?.id ?: 0L,
                            username = username,
                            profilePhotoPath = initialPhoto,
                            isPremium = me?.isPremium == true
                        )
                        if (me != null) {
                            persistActiveAccountSummary(
                                accountId = sessionAccountId,
                                userId = me.id,
                                displayName = displayName,
                                phoneMasked = phone,
                                username = username,
                                profilePhotoPath = initialPhoto,
                                isPremium = me.isPremium
                            )
                        }
                        scope.launch {
                            if (driver !== activeDriver || sessionAccountId != currentSessionAccountId) return@launch
                            refreshMeProfileInternal(driver, sessionAccountId)
                            if (driver !== activeDriver || sessionAccountId != currentSessionAccountId) return@launch
                            refreshChats()
                            loadContacts()
                            refreshActiveStories()
                        }
                    }

                    is AuthorizationStateLoggingOut -> {
                        _authState.value = TdLibAuthState.LoggingOut
                        clearInMemoryCaches()
                    }

                    is AuthorizationStateClosing -> {
                        _authState.value = TdLibAuthState.Closing
                    }

                    is AuthorizationStateClosed -> {
                        _authState.value = TdLibAuthState.Closed
                        val shouldRestart = restartAfterClose
                        restartAfterClose = false
                        closedAccountToRemove = pendingRemoveAccountId
                        pendingRemoveAccountId = null
                        tearDownCollectorsLocked()
                        activeDriver = null
                        activeDriverParametersSent = false
                        shouldRestartAfterUnlock = shouldRestart
                    }

                    else -> {
                        _authState.value = TdLibAuthState.Error(
                            "Unsupported Telegram authorization state: ${state::class.simpleName}"
                        )
                    }
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                _authState.value = TdLibAuthState.Error(
                    t.message ?: "TDLib authorization step failed."
                )
            }
        }
        if (shouldRestartAfterUnlock) {
            val removedId = closedAccountToRemove
            scope.launch {
                if (removedId != null) {
                    finalizeRemovedAccount(removedId)
                }
                initializeClient(forceRestart = true)
            }
        }
    }

    private suspend fun persistActiveAccountSummary(
        accountId: String = currentSessionAccountId,
        userId: Long,
        displayName: String,
        phoneMasked: String,
        username: String?,
        profilePhotoPath: String?,
        isPremium: Boolean = false
    ) {
        if (userId == 0L) return
        val saved = accountStore.accountsFlow.first()
        val duplicateOldSlot = saved.firstOrNull {
            it.userId == userId && it.accountId != accountId
        }
        if (duplicateOldSlot != null) {
            accountStore.removeAccount(duplicateOldSlot.accountId)
            accountStore.clearDbKeyForAccount(duplicateOldSlot.accountId)
            environment.deleteAccountDirectories(duplicateOldSlot.accountId)
            localCacheStore.clearAccountCache(duplicateOldSlot.accountId)
        }
        val unreadTotal = if (accountId == currentSessionAccountId) _chats.value.sumOf { it.unreadCount } else 0
        accountStore.upsertAccount(
            TelegramAccountSummary(
                accountId = accountId,
                userId = userId,
                displayName = displayName,
                phoneMasked = phoneMasked,
                username = username,
                profilePhotoPath = profilePhotoPath,
                unreadCount = unreadTotal,
                isActive = accountId == currentSessionAccountId,
                isPremium = isPremium
            )
        )
        localCacheStore.upsertAccountCache(
            TgAccountCacheEntity(
                accountId = accountId,
                tgUserId = userId,
                displayName = displayName,
                phoneMasked = phoneMasked,
                username = username,
                profilePhotoPath = profilePhotoPath,
                unreadTotal = unreadTotal,
                isActive = accountId == currentSessionAccountId
            )
        )
        if (accountId == currentSessionAccountId) {
            localCacheStore.markActiveAccount(accountId)
        }
    }

    private suspend fun finalizeRemovedAccount(removedId: String) {
        accountStore.removeAccount(removedId)
        accountStore.clearDbKeyForAccount(removedId)
        environment.deleteAccountDirectories(removedId)
        localCacheStore.clearAccountCache(removedId)
        val remaining = accountStore.accountsFlow.first()
        val nextActiveId = remaining.firstOrNull()?.accountId ?: TdLibEnvironmentProvider.DEFAULT_ACCOUNT_ID
        accountStore.setActiveAccountId(nextActiveId)
        _activeAccountId.value = nextActiveId
        if (remaining.isNotEmpty()) {
            localCacheStore.markActiveAccount(nextActiveId)
        }
    }

    private fun migrateTransferFileId(oldFileId: Int, newFileId: Int) {
        if (oldFileId == newFileId) return
        stagedPathsByFileId.remove(oldFileId)?.let { stagedPathsByFileId[newFileId] = it }
        transferSpeeds.remove(oldFileId)?.let { transferSpeeds[newFileId] = it }
        fileIdToMessageKey.remove(oldFileId)?.let { key ->
            messageIdToTransferFileId[key] = newFileId
            fileIdToMessageKey[newFileId] = key
        }
        synchronized(transferLock) {
            val current = _fileTransfers.value.toMutableList()
            val idx = current.indexOfFirst { it.fileId == oldFileId }
            if (idx >= 0) {
                current[idx] = current[idx].copy(
                    fileId = newFileId,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
                _fileTransfers.value = current
            }
        }
    }

    private fun markChatUploadCompleted(fileId: Int) {
        transferSpeeds.remove(fileId)
        stagedPathsByFileId.remove(fileId)?.let {
            mediaStaging.cleanupStagedFile(it, environment.stagingDir)
        }
        synchronized(transferLock) {
            val current = _fileTransfers.value.toMutableList()
            val idx = current.indexOfFirst { it.fileId == fileId }
            if (idx >= 0) {
                val existing = current[idx]
                if (!existing.isCancelled && existing.errorMessage == null) {
                    current[idx] = existing.copy(
                        transferredBytes = max(existing.totalBytes, existing.transferredBytes),
                        speedBytesPerSec = 0.0,
                        etaSeconds = 0L,
                        isActive = false,
                        isCompleted = true,
                        updatedAtEpochMs = System.currentTimeMillis()
                    )
                    _fileTransfers.value = current
                }
            }
        }
    }

    private fun markChatUploadFailed(fileId: Int, reason: String) {
        transferSpeeds.remove(fileId)
        stagedPathsByFileId.remove(fileId)?.let {
            mediaStaging.cleanupStagedFile(it, environment.stagingDir)
        }
        synchronized(transferLock) {
            val current = _fileTransfers.value.toMutableList()
            val idx = current.indexOfFirst { it.fileId == fileId }
            if (idx >= 0) {
                val existing = current[idx]
                current[idx] = existing.copy(
                    speedBytesPerSec = 0.0,
                    etaSeconds = 0L,
                    isActive = false,
                    isCompleted = false,
                    errorMessage = reason,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
                _fileTransfers.value = current
            }
        }
    }

    private fun handleFileUpdate(file: File) {
        val fileId = file.id
        latestFilesById[fileId] = file
        val existing = _fileTransfers.value.firstOrNull { it.fileId == fileId }
        val isUpload = existing?.direction == TdLibTransferDirection.UPLOAD ||
            file.remote.isUploadingActive ||
            (file.remote.uploadedSize > 0L && !file.local.isDownloadingActive)

        val transferred = if (isUpload) file.remote.uploadedSize else file.local.downloadedSize
        val total = maxOf(file.expectedSize, file.size, existing?.totalBytes ?: 0L, 1L)
        val isCompleted = if (isUpload) file.remote.isUploadingCompleted else file.local.isDownloadingCompleted
        val isActive = if (isUpload) file.remote.isUploadingActive else file.local.isDownloadingActive

        val nowNs = System.nanoTime()
        val prevSample = transferSpeeds[fileId]
        val emaSpeed = if (!isActive || isCompleted) {
            0.0
        } else if (prevSample == null) {
            transferSpeeds[fileId] = SpeedSample(transferred, nowNs, 0.0)
            0.0
        } else {
            val deltaBytes = max(transferred - prevSample.lastBytes, 0L)
            val elapsedSec = max((nowNs - prevSample.lastTimeNs) / 1_000_000_000.0, 0.05)
            val instant = deltaBytes / elapsedSec
            val nextEma = if (prevSample.emaSpeed <= 0.0) instant else (0.3 * instant + 0.7 * prevSample.emaSpeed)
            transferSpeeds[fileId] = SpeedSample(transferred, nowNs, nextEma)
            nextEma
        }

        val remaining = max(total - transferred, 0L)
        val eta = if (isCompleted || emaSpeed <= 0.0) 0L else (remaining / emaSpeed).roundToLong()

        if (isCompleted) {
            transferSpeeds.remove(fileId)
            activeDownloadFileIds.remove(fileId)
            storyDownloadPriorityByFileId.remove(fileId)
            if (isUpload) {
                fileIdToMessageKey.remove(fileId)?.let { messageIdToTransferFileId.remove(it) }
                stagedPathsByFileId.remove(fileId)?.let {
                    mediaStaging.cleanupStagedFile(it, environment.stagingDir)
                }
            }
        } else if (!isActive) {
            // Allow stalled or cancelled downloads (including stories) to retry cleanly on next view.
            activeDownloadFileIds.remove(fileId)
            autoDownloadAttemptedIds.remove(fileId)
            storyDownloadPriorityByFileId.remove(fileId)
        }

        val completedLocalPath = TdLibDtoMappers.completedFilePath(file)
        if (existing != null) {
            upsertTransfer(
                existing.copy(
                    totalBytes = total,
                    transferredBytes = transferred,
                    speedBytesPerSec = emaSpeed,
                    etaSeconds = eta,
                    isActive = isActive && !isCompleted,
                    isCompleted = isCompleted,
                    localPath = completedLocalPath ?: existing.localPath,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }

        if (completedLocalPath != null) {
            downloadedAvatarPathsByFileId[fileId] = completedLocalPath
        }

        var touchedAnyChat = false
        for ((chatId, msgMap) in rawMessages) {
            val match = msgMap.values.firstOrNull { msg ->
                val mapped = TdLibDtoMappers.mapMessage(msg, rawUsers, rawChats, 0L)
                mapped.media?.fileId == fileId || mapped.media?.thumbnailFileId == fileId
            }
            if (match != null) {
                touchedAnyChat = true
                publishChatMessages(chatId, updatedFile = file)
            }
        }

        val meUser = meUserId.takeIf { it != 0L }?.let { rawUsers[it] }
        val isMeAvatar = meAvatarFileIds.contains(fileId) ||
            (meUser != null && (meUser.profilePhoto?.small?.id == fileId || meUser.profilePhoto?.big?.id == fileId))
        if (isMeAvatar && completedLocalPath != null) {
            val ready = _authState.value as? TdLibAuthState.Ready
            if (ready != null && ready.profilePhotoPath != completedLocalPath) {
                val updatedReady = ready.copy(profilePhotoPath = completedLocalPath)
                _authState.value = updatedReady
                val sessionAccountId = currentSessionAccountId
                val expectedDriver = activeDriver
                if (updatedReady.userId != 0L) {
                    scope.launch {
                        if (expectedDriver !== activeDriver || sessionAccountId != currentSessionAccountId) return@launch
                        persistActiveAccountSummary(
                            accountId = sessionAccountId,
                            userId = updatedReady.userId,
                            displayName = updatedReady.userDisplayName,
                            phoneMasked = updatedReady.phoneMasked,
                            username = updatedReady.username,
                            profilePhotoPath = completedLocalPath
                        )
                    }
                }
            }
        }

        val isAvatarFile = avatarFileIds.contains(fileId) || isMeAvatar
        val avatarUsedInChats = completedLocalPath != null && rawChats.values.any { c ->
            c.photo?.small?.id == fileId || c.photo?.big?.id == fileId ||
                ((c.type as? dev.g000sha256.tdl.dto.ChatTypePrivate)?.userId?.let { uid ->
                    val u = rawUsers[uid]
                    u?.profilePhoto?.small?.id == fileId || u?.profilePhoto?.big?.id == fileId
                } == true) ||
                ((c.type as? ChatTypeSecret)?.userId?.let { uid ->
                    val u = rawUsers[uid]
                    u?.profilePhoto?.small?.id == fileId || u?.profilePhoto?.big?.id == fileId
                } == true)
        }
        if (avatarUsedInChats || (isMeAvatar && completedLocalPath != null)) {
            publishSortedChats()
        }
        if (completedLocalPath != null && _contacts.value.any { c ->
                val u = rawUsers[c.userId]
                u?.profilePhoto?.small?.id == fileId || u?.profilePhoto?.big?.id == fileId
            }
        ) {
            _contacts.value = _contacts.value.map { c ->
                val u = rawUsers[c.userId]
                if (u?.profilePhoto?.small?.id == fileId || u?.profilePhoto?.big?.id == fileId) {
                    c.copy(photoPath = completedLocalPath)
                } else c
            }
        }
        if (completedLocalPath != null) {
            val own = _ownProfilePosts.value
            if (own.posted.any { it.mediaFileId == fileId || it.videoFileId == fileId } ||
                own.archived.any { it.mediaFileId == fileId || it.videoFileId == fileId }
            ) {
                _ownProfilePosts.value = own.copy(
                    posted = own.posted.map {
                        it.copy(
                            previewLocalPath = if (it.mediaFileId == fileId) completedLocalPath else it.previewLocalPath,
                            videoLocalPath = if (it.videoFileId == fileId) completedLocalPath else it.videoLocalPath
                        )
                    },
                    archived = own.archived.map {
                        it.copy(
                            previewLocalPath = if (it.mediaFileId == fileId) completedLocalPath else it.previewLocalPath,
                            videoLocalPath = if (it.videoFileId == fileId) completedLocalPath else it.videoLocalPath
                        )
                    }
                )
            }
            val peers = _peerPostsByUserId.value
            if (peers.values.any { p ->
                    p.posted.any { it.mediaFileId == fileId || it.videoFileId == fileId } ||
                        p.archived.any { it.mediaFileId == fileId || it.videoFileId == fileId }
                }
            ) {
                _peerPostsByUserId.value = peers.mapValues { (_, p) ->
                    p.copy(
                        posted = p.posted.map {
                            it.copy(
                                previewLocalPath = if (it.mediaFileId == fileId) completedLocalPath else it.previewLocalPath,
                                videoLocalPath = if (it.videoFileId == fileId) completedLocalPath else it.videoLocalPath
                            )
                        },
                        archived = p.archived.map {
                            it.copy(
                                previewLocalPath = if (it.mediaFileId == fileId) completedLocalPath else it.previewLocalPath,
                                videoLocalPath = if (it.videoFileId == fileId) completedLocalPath else it.videoLocalPath
                            )
                        }
                    )
                }
            }
            if (storiesByKey.values.any { s ->
                    TdLibDtoMappers.extractStoryPreviewFile(s)?.id == fileId ||
                        TdLibDtoMappers.extractStoryVideoFile(s)?.id == fileId
                }
            ) {
                republishActiveStories()
            }
            if (cachedRawStickerSets.isNotEmpty() && _installedStickerSets.value.any { set ->
                    set.stickers.any { it.fileId == fileId || it.thumbnailFileId == fileId }
                }
            ) {
                _installedStickerSets.value = cachedRawStickerSets.values.map {
                    TdLibDtoMappers.mapStickerSet(it, downloadedAvatarPathsByFileId)
                }
            }
            if (cachedRawAnimations.isNotEmpty() && _savedAnimations.value.any {
                    it.fileId == fileId || it.thumbnailFileId == fileId
                }
            ) {
                val snapshot = synchronized(cachedRawAnimations) { cachedRawAnimations.toList() }
                _savedAnimations.value = snapshot.map {
                    TdLibDtoMappers.mapAnimation(it, downloadedAvatarPathsByFileId)
                }
            }
        }
        if (!touchedAnyChat && !avatarUsedInChats && !isAvatarFile && existing == null && (isActive || isCompleted)) {
            upsertTransfer(
                TdLibFileTransfer(
                    fileId = fileId,
                    chatId = null,
                    fileName = file.local.path.substringAfterLast('/', "tdlib_file_$fileId"),
                    mimeType = "application/octet-stream",
                    direction = if (isUpload) TdLibTransferDirection.UPLOAD else TdLibTransferDirection.DOWNLOAD,
                    totalBytes = total,
                    transferredBytes = transferred,
                    speedBytesPerSec = emaSpeed,
                    etaSeconds = eta,
                    isActive = isActive && !isCompleted,
                    isCompleted = isCompleted,
                    localPath = completedLocalPath
                )
            )
        }
    }

    private fun upsertTransfer(transfer: TdLibFileTransfer) {
        synchronized(transferLock) {
            val current = _fileTransfers.value.toMutableList()
            val idx = current.indexOfFirst { it.fileId == transfer.fileId }
            if (idx >= 0) {
                current[idx] = transfer
            } else {
                current.add(0, transfer)
            }
            _fileTransfers.value = current
        }
    }

    private fun mapChatWithAvatars(chat: Chat): TdLibChat {
        val base = TdLibDtoMappers.mapChat(
            chat = chat,
            usersById = rawUsers,
            archivedChatIds = archivedChatIds,
            canPostChannelOverride = channelCanPostMap[chat.id]
        )
        val typingLabel = typingStatusByChat[chat.id]
        val extraFolderIds = _folderChatIds.value.entries
            .filter { chat.id in it.value }
            .map { it.key }
        val mergedFolderIds = if (extraFolderIds.isEmpty()) base.folderIds else base.folderIds + extraFolderIds
        val withLiveMeta = base.copy(
            typingStatusLabel = typingLabel,
            folderIds = mergedFolderIds
        )
        if (!withLiveMeta.photoPath.isNullOrBlank()) return withLiveMeta
        val peerUser = withLiveMeta.privateUserId?.let { rawUsers[it] }
        val candidateIds = listOfNotNull(
            chat.photo?.small?.id,
            chat.photo?.big?.id,
            peerUser?.profilePhoto?.small?.id,
            peerUser?.profilePhoto?.big?.id
        )
        val resolved = candidateIds.firstNotNullOfOrNull { downloadedAvatarPathsByFileId[it] }
        return if (resolved != null) withLiveMeta.copy(photoPath = resolved) else withLiveMeta
    }

    private fun mapUserToContact(user: User): TdLibContact {
        val base = TdLibDtoMappers.mapContact(user, blockedUserIds)
        if (!base.photoPath.isNullOrBlank()) return base
        val resolved = user.profilePhoto?.small?.id?.let { downloadedAvatarPathsByFileId[it] }
            ?: user.profilePhoto?.big?.id?.let { downloadedAvatarPathsByFileId[it] }
        return if (resolved != null) base.copy(photoPath = resolved) else base
    }

    private fun scheduleAvatarDownloadIfNeeded(
        driver: TdLibSessionDriver,
        file: File?,
        isMeAvatar: Boolean = false
    ): String? {
        if (file == null) return null
        avatarFileIds.add(file.id)
        if (isMeAvatar) {
            meAvatarFileIds.add(file.id)
        }
        val path = TdLibDtoMappers.completedFilePath(file)
        if (path != null) {
            downloadedAvatarPathsByFileId[file.id] = path
            return path
        }
        val cached = downloadedAvatarPathsByFileId[file.id]
        if (cached != null) return cached

        if (file.local.canBeDownloaded && !file.local.isDownloadingCompleted && autoDownloadAttemptedIds.add(file.id)) {
            scope.launch {
                if (driver !== activeDriver) return@launch
                val dl = runCatching { driver.downloadFile(file.id, priority = if (isMeAvatar) 16 else 8) }.getOrNull()
                if (dl is TdlResult.Success) {
                    if (driver !== activeDriver) return@launch
                    handleFileUpdate(dl.result)
                } else {
                    autoDownloadAttemptedIds.remove(file.id)
                }
            }
        }
        return null
    }

    private fun scheduleMessageMediaAutoDownloadIfNeeded(driver: TdLibSessionDriver, msg: Message) {
        val mapped = TdLibDtoMappers.mapMessage(msg, rawUsers, rawChats, 0L)
        val media = mapped.media ?: return
        val thumbId = media.thumbnailFileId
        if (thumbId != null && media.thumbnailLocalPath.isNullOrBlank() && autoDownloadAttemptedIds.add(thumbId)) {
            scope.launch {
                if (driver !== activeDriver) return@launch
                val dl = runCatching { driver.downloadFile(thumbId, priority = 12) }.getOrNull()
                if (dl is TdlResult.Success && driver === activeDriver) {
                    handleFileUpdate(dl.result)
                }
            }
        }
        val shouldAutoDownloadMain = when {
            media.kind == com.example.core.model.AttachmentKind.IMAGE -> true
            media.isSticker -> true
            media.isAnimation && media.expectedSizeBytes in 1L..(8L * 1024L * 1024L) -> true
            else -> false
        }
        if (shouldAutoDownloadMain && !media.isDownloadingCompleted && !media.isDownloadingActive && autoDownloadAttemptedIds.add(media.fileId)) {
            scope.launch {
                if (driver !== activeDriver) return@launch
                val dl = runCatching { driver.downloadFile(media.fileId, priority = 10) }.getOrNull()
                if (dl is TdlResult.Success && driver === activeDriver) {
                    handleFileUpdate(dl.result)
                }
            }
        }
    }

    private fun publishSortedChats() {
        val mapped = rawChats.values
            .map { mapChatWithAvatars(it) }
            .sortedWith(
                compareByDescending<TdLibChat> { it.isPinned }
                    .thenByDescending { it.order }
                    .thenByDescending { it.lastMessageDateSec }
            )
        _chats.value = mapped
        val accountId = currentSessionAccountId
        scope.launch {
            runCatching { localCacheStore.upsertChats(accountId, mapped) }
        }
    }

    private fun publishChatMessages(chatId: Long, updatedFile: File? = null) {
        val chatMessages = rawMessages[chatId]?.values.orEmpty()
        val lastReadOutbox = rawChats[chatId]?.lastReadOutboxMessageId ?: 0L
        val mapped = chatMessages
            .sortedBy { it.id }
            .map { msg ->
                val domain = TdLibDtoMappers.mapMessage(msg, rawUsers, rawChats, lastReadOutbox)
                val patchedMedia = domain.media?.let { m ->
                    val afterFile = if (updatedFile != null && (m.fileId == updatedFile.id || m.thumbnailFileId == updatedFile.id)) {
                        TdLibDtoMappers.mapFileToMedia(updatedFile, m)
                    } else {
                        m
                    }
                    val resolvedLocal = afterFile.localPath ?: downloadedAvatarPathsByFileId[afterFile.fileId]
                    val resolvedThumb = afterFile.thumbnailLocalPath ?: afterFile.thumbnailFileId?.let { downloadedAvatarPathsByFileId[it] }
                    afterFile.copy(localPath = resolvedLocal, thumbnailLocalPath = resolvedThumb)
                }
                if (patchedMedia !== domain.media) domain.copy(media = patchedMedia) else domain
            }
        _messagesByChat.value = _messagesByChat.value + (chatId to mapped)
        val accountId = currentSessionAccountId
        scope.launch {
            runCatching { localCacheStore.upsertMessages(accountId, chatId, mapped) }
        }
    }

    private fun User.toCacheEntity(accountId: String, isBlocked: Boolean): TgUserCacheEntity {
        val contact = mapUserToContact(this)
        return TgUserCacheEntity(
            accountId = accountId,
            userId = id,
            firstName = firstName,
            lastName = lastName,
            displayName = contact.displayName,
            username = contact.username,
            phoneNumber = contact.phoneNumber,
            statusLabel = contact.statusLabel,
            profilePhotoPath = contact.photoPath,
            isContact = isContact,
            isMutualContact = isMutualContact,
            isBot = contact.isBot,
            isBlocked = contact.isBlocked
        )
    }

    private fun ensureSenderLoaded(msg: Message) {
        val senderUser = (msg.senderId as? MessageSenderUser)?.userId ?: return
        if (!rawUsers.containsKey(senderUser)) {
            scope.launch {
                val res = activeDriver?.getUser(senderUser)
                if (res is TdlResult.Success) {
                    rawUsers[senderUser] = res.result
                    publishChatMessages(msg.chatId)
                }
            }
        }
    }

    private fun maybeEmitIncomingMessageAlert(msg: Message, chat: Chat) {
        if (_authState.value !is TdLibAuthState.Ready) return
        if (msg.isOutgoing) return
        val senderUid = (msg.senderId as? MessageSenderUser)?.userId
        if (senderUid != null && senderUid != 0L && senderUid == meUserId) return
        if (activeOpenChatId == msg.chatId) return
        val readyAt = sessionReadyEpochSec
        if (readyAt <= 0L || msg.date < (readyAt - 120L)) return
        val isMuted = chat.notificationSettings.muteFor > 0
        if (isMuted) return
        val isGroup = chat.type is ChatTypeBasicGroup ||
            (chat.type is ChatTypeSupergroup && !(chat.type as ChatTypeSupergroup).isChannel)
        val senderName = when (val s = msg.senderId) {
            is MessageSenderUser -> TdLibDtoMappers.resolveUserName(rawUsers[s.userId]).orEmpty()
            is MessageSenderChat -> rawChats[s.chatId]?.title.orEmpty()
        }
        val preview = TdLibDtoMappers.describeMessageContent(msg.content).ifBlank { "New message" }
        _incomingMessageAlerts.tryEmit(
            TelegramIncomingMessageAlert(
                accountId = currentSessionAccountId,
                chatId = msg.chatId,
                messageId = msg.id,
                chatTitle = chat.title,
                senderName = senderName,
                previewText = preview,
                isGroup = isGroup,
                isMuted = false,
                dateSec = msg.date.toLong()
            )
        )
    }

    private fun clearInMemoryCaches() {
        meUserId = 0L
        activeOpenChatId = null
        sessionReadyEpochSec = 0L
        _messageNotificationClearEvents.tryEmit(MessageNotificationClearEvent.ClearAll)
        rawChats.clear()
        archivedChatIds.clear()
        channelCanPostMap.clear()
        rawUsers.clear()
        rawMessages.clear()
        blockedUserIds.clear()
        transferSpeeds.clear()
        stagedPathsByFileId.clear()
        activeUploadUriKeys.clear()
        activeDownloadFileIds.clear()
        autoDownloadAttemptedIds.clear()
        downloadedAvatarPathsByFileId.clear()
        avatarFileIds.clear()
        meAvatarFileIds.clear()
        messageIdToTransferFileId.clear()
        fileIdToMessageKey.clear()
        _chats.value = emptyList()
        _messagesByChat.value = emptyMap()
        _contacts.value = emptyList()
        _contactUserIds.value = emptySet()
        _blockedContacts.value = emptyList()
        _blockedUserIdsFlow.value = emptySet()
        _fileTransfers.value = emptyList()
        _botInfoByChat.value = emptyMap()
        _replyKeyboardByChat.value = emptyMap()
        _ghostEventsByChat.value = emptyMap()
        _ownProfilePosts.value = TdLibProfilePostsUi()
        _peerPostsByUserId.value = emptyMap()
        typingStatusByChat.clear()
        typingClearJobs.values.forEach { it.cancel() }
        typingClearJobs.clear()
        cachedRawStickerSets.clear()
        synchronized(cachedRawAnimations) { cachedRawAnimations.clear() }
        _chatFolders.value = emptyList()
        _folderChatIds.value = emptyMap()
        _installedStickerSets.value = emptyList()
        _savedAnimations.value = emptyList()
        chatActiveStoriesByChatId.clear()
        storiesByKey.clear()
        unavailableStoryKeys.clear()
        storyDownloadPriorityByFileId.clear()
        latestFilesById.clear()
        _activeStoryCircles.value = emptyList()
        callDiagnosticsJob.getAndSet(null)?.cancel()
        callReconnectGraceJobs.values.forEach { it.cancel() }
        callReconnectGraceJobs.clear()
        _activeCall.value?.let { voipEngine.stopCall(it.callId.toLong()) }
        synchronized(inboundSignalingLock) {
            readyNativeCallIds.clear()
            pendingSignalingByCallId.clear()
            endedCallIds.clear()
        }
        startedNativeCallIds.clear()
        acceptingCallIds.clear()
        callWasVideoMap.clear()
        voiceOnlyCallIds.clear()
        _activeCall.value = null
    }

    private fun tearDownCollectorsLocked() {
        collectorJobs.forEach { it.cancel() }
        collectorJobs = emptyList()
    }

    private fun buildEnvironmentReport(
        nativeLoaded: Boolean,
        accountId: String = currentSessionAccountId
    ): TdLibEnvironmentReport {
        val apiIdOk = environment.apiId > 0
        val rawHash = environment.apiHash
        val apiHashOk = rawHash.isNotBlank() &&
            !rawHash.startsWith("REPLACE_WITH", ignoreCase = true) &&
            rawHash.length >= 16

        val notice = buildString {
            append("Official Telegram TDLib MTProto Client (TDLib 1.8.70 / libtdjsonjava.so). ")
            if (!apiIdOk || !apiHashOk) {
                append("Set TELEGRAM_API_ID and TELEGRAM_API_HASH in AI Studio Secrets (from my.telegram.org). ")
            }
            if (!nativeLoaded) {
                append("Native libtdjsonjava.so could not be loaded on this host.")
            }
        }.trim()

        return TdLibEnvironmentReport(
            apiIdConfigured = apiIdOk,
            apiHashConfigured = apiHashOk,
            nativeLibraryLoaded = nativeLoaded,
            databaseEncryptedPath = environment.databaseDirFor(accountId).absolutePath,
            notice = notice,
            tdlibVersion = "1.8.70"
        )
    }

    private fun buildMissingRequirementsMessage(report: TdLibEnvironmentReport): String {
        val missing = buildList {
            if (!report.apiIdConfigured) add("TELEGRAM_API_ID (> 0 from my.telegram.org)")
            if (!report.apiHashConfigured) add("TELEGRAM_API_HASH (from my.telegram.org)")
            if (!report.nativeLibraryLoaded) add("Native TDLib JNI binary (libtdjsonjava.so)")
        }
        return "App API credentials required for live Telegram MTProto: ${missing.joinToString(", ")}. " +
            "Note: TELEGRAM_API_ID & TELEGRAM_API_HASH identify this app from my.telegram.org and are separate from your phone login."
    }

    private fun <T : Any> TdlResult<T>.toUnitResult(): Result<Unit> = when (this) {
        is TdlResult.Success -> Result.success(Unit)
        is TdlResult.Failure -> Result.failure(IllegalStateException("Telegram TDLib ($code): $message"))
    }

    private fun copyChatWithUpdates(
        chat: Chat,
        title: String = chat.title,
        photo: ChatPhotoInfo? = chat.photo,
        lastMessage: Message? = chat.lastMessage,
        positions: Array<dev.g000sha256.tdl.dto.ChatPosition> = chat.positions,
        unreadCount: Int = chat.unreadCount,
        lastReadInboxMessageId: Long = chat.lastReadInboxMessageId,
        lastReadOutboxMessageId: Long = chat.lastReadOutboxMessageId,
        notificationSettings: ChatNotificationSettings = chat.notificationSettings,
        messageAutoDeleteTime: Int = chat.messageAutoDeleteTime,
        draftMessage: DraftMessage? = chat.draftMessage,
        clearDraft: Boolean = false
    ): Chat = Chat(
        id = chat.id,
        type = chat.type,
        title = title,
        photo = photo,
        accentColorId = chat.accentColorId,
        backgroundCustomEmojiId = chat.backgroundCustomEmojiId,
        upgradedGiftColors = chat.upgradedGiftColors,
        profileAccentColorId = chat.profileAccentColorId,
        profileBackgroundCustomEmojiId = chat.profileBackgroundCustomEmojiId,
        permissions = chat.permissions,
        lastMessage = lastMessage,
        positions = positions,
        chatLists = chat.chatLists,
        messageSenderId = chat.messageSenderId,
        blockList = chat.blockList,
        hasProtectedContent = chat.hasProtectedContent,
        isTranslatable = chat.isTranslatable,
        isMarkedAsUnread = chat.isMarkedAsUnread,
        viewAsTopics = chat.viewAsTopics,
        hasScheduledMessages = chat.hasScheduledMessages,
        hasWelcomeMessages = chat.hasWelcomeMessages,
        canBeDeletedOnlyForSelf = chat.canBeDeletedOnlyForSelf,
        canBeDeletedForAllUsers = chat.canBeDeletedForAllUsers,
        canBeReported = chat.canBeReported,
        defaultDisableNotification = chat.defaultDisableNotification,
        unreadCount = unreadCount,
        lastReadInboxMessageId = lastReadInboxMessageId,
        lastReadOutboxMessageId = lastReadOutboxMessageId,
        unreadMentionCount = chat.unreadMentionCount,
        unreadReactionCount = chat.unreadReactionCount,
        unreadPollVoteCount = chat.unreadPollVoteCount,
        notificationSettings = notificationSettings,
        availableReactions = chat.availableReactions,
        messageAutoDeleteTime = messageAutoDeleteTime,
        emojiStatus = chat.emojiStatus,
        background = chat.background,
        theme = chat.theme,
        actionBar = chat.actionBar,
        businessBotManageBar = chat.businessBotManageBar,
        videoChat = chat.videoChat,
        pendingJoinRequests = chat.pendingJoinRequests,
        replyMarkupMessageId = chat.replyMarkupMessageId,
        draftMessage = if (clearDraft) null else draftMessage,
        clientData = chat.clientData
    )

    private fun copyMessageWithUpdates(
        msg: Message,
        content: dev.g000sha256.tdl.dto.MessageContent = msg.content,
        editDate: Int = msg.editDate,
        isPinned: Boolean = msg.isPinned,
        interactionInfo: MessageInteractionInfo? = msg.interactionInfo
    ): Message = Message(
        id = msg.id,
        senderId = msg.senderId,
        receiverId = msg.receiverId,
        chatId = msg.chatId,
        sendingState = msg.sendingState,
        schedulingState = msg.schedulingState,
        isOutgoing = msg.isOutgoing,
        isPinned = isPinned,
        isFromOffline = msg.isFromOffline,
        canBeSaved = msg.canBeSaved,
        hasTimestampedMedia = msg.hasTimestampedMedia,
        isChannelPost = msg.isChannelPost,
        isPaidStarSuggestedPost = msg.isPaidStarSuggestedPost,
        isPaidGramSuggestedPost = msg.isPaidGramSuggestedPost,
        containsUnreadMention = msg.containsUnreadMention,
        containsUnreadPollVotes = msg.containsUnreadPollVotes,
        date = msg.date,
        editDate = editDate,
        forwardInfo = msg.forwardInfo,
        importInfo = msg.importInfo,
        interactionInfo = interactionInfo,
        unreadReactions = msg.unreadReactions,
        factCheck = msg.factCheck,
        suggestedPostInfo = msg.suggestedPostInfo,
        replyTo = msg.replyTo,
        topicId = msg.topicId,
        selfDestructType = msg.selfDestructType,
        selfDestructIn = msg.selfDestructIn,
        autoDeleteIn = msg.autoDeleteIn,
        viaBotUserId = msg.viaBotUserId,
        guestBotCallerId = msg.guestBotCallerId,
        senderBusinessBotUserId = msg.senderBusinessBotUserId,
        senderBoostCount = msg.senderBoostCount,
        senderTag = msg.senderTag,
        paidMessageStarCount = msg.paidMessageStarCount,
        authorSignature = msg.authorSignature,
        mediaAlbumId = msg.mediaAlbumId,
        effectId = msg.effectId,
        restrictionInfo = msg.restrictionInfo,
        summaryLanguageCode = msg.summaryLanguageCode,
        content = content,
        ephemeralContent = msg.ephemeralContent,
        replyMarkup = msg.replyMarkup,
        ephemeralMessageId = msg.ephemeralMessageId,
        chatInstance = msg.chatInstance
    )
}
