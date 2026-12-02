package com.example.tdlib

import android.net.Uri
import com.example.core.security.TdLibEncryptionKeyProvider
import dev.g000sha256.tdl.TdlResult
import dev.g000sha256.tdl.dto.AuthorizationStateClosed
import dev.g000sha256.tdl.dto.AuthorizationStateClosing
import dev.g000sha256.tdl.dto.AuthorizationStateLoggingOut
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitCode
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPassword
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPhoneNumber
import dev.g000sha256.tdl.dto.AuthorizationStateWaitRegistration
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import dev.g000sha256.tdl.dto.Chat
import dev.g000sha256.tdl.dto.File
import dev.g000sha256.tdl.dto.FormattedText
import dev.g000sha256.tdl.dto.InputMessageText
import dev.g000sha256.tdl.dto.Message
import dev.g000sha256.tdl.dto.User
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToLong

@Singleton
class TelegramRepository private constructor(
    private val environment: TdLibEnvironmentProvider,
    private val driverFactory: TdLibSessionDriverFactory,
    private val encryptionKeyProvider: TdLibEncryptionKeyProvider,
    private val mediaStaging: TelegramMediaStaging,
    private val scope: CoroutineScope
) {
    @Inject
    constructor(
        environment: TdLibEnvironmentProvider,
        driverFactory: TdLibSessionDriverFactory,
        encryptionKeyProvider: TdLibEncryptionKeyProvider,
        mediaStaging: TelegramMediaStaging
    ) : this(
        environment = environment,
        driverFactory = driverFactory,
        encryptionKeyProvider = encryptionKeyProvider,
        mediaStaging = mediaStaging,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    )

    companion object {
        internal fun createForTest(
            environment: TdLibEnvironmentProvider,
            driverFactory: TdLibSessionDriverFactory,
            encryptionKeyProvider: TdLibEncryptionKeyProvider,
            mediaStaging: TelegramMediaStaging,
            scope: CoroutineScope
        ): TelegramRepository = TelegramRepository(
            environment = environment,
            driverFactory = driverFactory,
            encryptionKeyProvider = encryptionKeyProvider,
            mediaStaging = mediaStaging,
            scope = scope
        )
    }

    private val initMutex = Mutex()
    private val transferLock = Any()

    private var activeDriver: TdLibSessionDriver? = null
    private var collectorJobs: List<Job> = emptyList()
    private var restartAfterClose = false
    private var lastSubmittedPhone: String = ""

    private val rawChats = ConcurrentHashMap<Long, Chat>()
    private val rawUsers = ConcurrentHashMap<Long, User>()
    private val rawMessages = ConcurrentHashMap<Long, ConcurrentHashMap<Long, Message>>()
    private val transferSpeeds = ConcurrentHashMap<Int, SpeedSample>()
    private val stagedPathsByFileId = ConcurrentHashMap<Int, String>()
    private val activeUploadUriKeys = ConcurrentHashMap.newKeySet<String>()
    private val activeDownloadFileIds = ConcurrentHashMap.newKeySet<Int>()

    private val _authState = MutableStateFlow<TdLibAuthState>(TdLibAuthState.Uninitialized)
    val authState: StateFlow<TdLibAuthState> = _authState.asStateFlow()

    private val _connectionState = MutableStateFlow(TdLibConnectionState.UNKNOWN)
    val connectionState: StateFlow<TdLibConnectionState> = _connectionState.asStateFlow()

    private val _environmentReport = MutableStateFlow(buildEnvironmentReport(nativeLoaded = false))
    val environmentReport: StateFlow<TdLibEnvironmentReport> = _environmentReport.asStateFlow()

    private val _callCapabilityStatus = MutableStateFlow(TdLibCallCapabilityStatus())
    val callCapabilityStatus: StateFlow<TdLibCallCapabilityStatus> = _callCapabilityStatus.asStateFlow()

    private val _chats = MutableStateFlow<List<TdLibChat>>(emptyList())
    val chats: StateFlow<List<TdLibChat>> = _chats.asStateFlow()

    private val _messagesByChat = MutableStateFlow<Map<Long, List<TdLibMessage>>>(emptyMap())
    val messagesByChat: StateFlow<Map<Long, List<TdLibMessage>>> = _messagesByChat.asStateFlow()

    private val _contacts = MutableStateFlow<List<TdLibContact>>(emptyList())
    val contacts: StateFlow<List<TdLibContact>> = _contacts.asStateFlow()

    private val _fileTransfers = MutableStateFlow<List<TdLibFileTransfer>>(emptyList())
    val fileTransfers: StateFlow<List<TdLibFileTransfer>> = _fileTransfers.asStateFlow()

    private data class SpeedSample(
        val lastBytes: Long,
        val lastTimeNs: Long,
        val emaSpeed: Double
    )

    fun messagesForChat(chatId: Long): Flow<List<TdLibMessage>> =
        _messagesByChat.map { it[chatId].orEmpty() }

    suspend fun initializeClient(forceRestart: Boolean = false) {
        initMutex.withLock {
            if (!forceRestart && activeDriver != null && _authState.value !is TdLibAuthState.Closed) {
                return
            }

            environment.databaseDir.mkdirs()
            environment.filesDir.mkdirs()
            environment.stagingDir.mkdirs()

            val nativeLoaded = environment.ensureNativeLibraryLoaded()
            val report = buildEnvironmentReport(nativeLoaded)
            _environmentReport.value = report
            _callCapabilityStatus.value = TdLibCallCapabilityStatus(
                isSupported = false,
                hasNativeVoipEngine = false,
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

            tearDownCollectorsLocked()

            val driver = try {
                driverFactory.create()
            } catch (t: Throwable) {
                _authState.value = TdLibAuthState.Error(
                    t.message ?: "Failed to initialize TDLib native client."
                )
                return
            }

            activeDriver = driver
            // Keep native TDLib log verbosity restricted to fatal/error (1) so secrets & payloads are never logged.
            runCatching { driver.setLogVerbosityLevel(1) }
            startCollectors(driver)
        }
    }

    suspend fun submitPhoneNumber(phoneE164: String): Result<Unit> {
        val cleaned = phoneE164.trim()
        if (!cleaned.startsWith("+") || cleaned.length < 8) {
            return Result.failure(
                IllegalArgumentException("Enter a valid international E.164 phone number starting with + (e.g. +8801XXXXXXXXX).")
            )
        }
        val driver = activeDriver ?: return Result.failure(
            IllegalStateException("TDLib client is not initialized.")
        )
        lastSubmittedPhone = cleaned
        return driver.setAuthenticationPhoneNumber(cleaned).toUnitResult()
    }

    suspend fun submitAuthenticationCode(otpCode: String): Result<Unit> {
        val cleaned = otpCode.trim()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter the verification code sent by Telegram."))
        }
        val driver = activeDriver ?: return Result.failure(
            IllegalStateException("TDLib client is not initialized.")
        )
        return driver.checkAuthenticationCode(cleaned).toUnitResult()
    }

    suspend fun resendAuthenticationCode(): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(
            IllegalStateException("TDLib client is not initialized.")
        )
        return driver.resendAuthenticationCode().toUnitResult()
    }

    suspend fun registerUser(firstName: String, lastName: String): Result<Unit> {
        val first = firstName.trim()
        if (first.isEmpty()) {
            return Result.failure(IllegalArgumentException("First name is required to register a Telegram account."))
        }
        val driver = activeDriver ?: return Result.failure(
            IllegalStateException("TDLib client is not initialized.")
        )
        return driver.registerUser(first, lastName.trim()).toUnitResult()
    }

    suspend fun submitTwoFactorPassword(password: String): Result<Unit> {
        if (password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter your Telegram two-step verification password."))
        }
        val driver = activeDriver ?: return Result.failure(
            IllegalStateException("TDLib client is not initialized.")
        )
        return driver.checkAuthenticationPassword(password).toUnitResult()
    }

    suspend fun logOut(): Result<Unit> {
        val driver = activeDriver ?: run {
            clearInMemoryCaches()
            _authState.value = TdLibAuthState.Uninitialized
            return Result.success(Unit)
        }
        restartAfterClose = true
        return driver.logOut().toUnitResult()
    }

    suspend fun resetSession() {
        logOut()
    }

    suspend fun refreshChats(limit: Int = 50): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        if (_authState.value !is TdLibAuthState.Ready) {
            return Result.failure(IllegalStateException("Sign in to Telegram Mode first."))
        }
        driver.loadChats(limit)
        return when (val chatsRes = driver.getChats(limit)) {
            is TdlResult.Success -> {
                for (id in chatsRes.result.chatIds) {
                    if (!rawChats.containsKey(id)) {
                        val c = driver.getChat(id)
                        if (c is TdlResult.Success) {
                            rawChats[c.result.id] = c.result
                        }
                    }
                }
                publishSortedChats()
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${chatsRes.code}): ${chatsRes.message}"))
        }
    }

    suspend fun openChat(chatId: Long): Result<Unit> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        driver.openChat(chatId)
        val chatRes = driver.getChat(chatId)
        if (chatRes is TdlResult.Success) {
            rawChats[chatId] = chatRes.result
            publishSortedChats()
        }
        return loadChatHistory(chatId = chatId, fromMessageId = 0L, limit = 30)
    }

    suspend fun closeChat(chatId: Long) {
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
                    }
                }
                publishChatMessages(chatId)
                val readIds = res.result.messages.mapNotNull { it?.id }.toLongArray()
                if (readIds.isNotEmpty()) {
                    driver.viewMessages(chatId, readIds)
                }
                Result.success(Unit)
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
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
                if (staged.isTemporaryCopy) {
                    stagedPathsByFileId[fileId] = staged.localPath
                }
                val transfer = TdLibFileTransfer(
                    fileId = fileId,
                    chatId = chatId,
                    fileName = staged.fileName,
                    mimeType = staged.mimeType,
                    direction = TdLibTransferDirection.UPLOAD,
                    totalBytes = max(staged.sizeBytes, 1L),
                    transferredBytes = mapped.media?.uploadedBytes ?: 0L,
                    speedBytesPerSec = 0.0,
                    etaSeconds = 0L,
                    isActive = true,
                    isCompleted = mapped.media?.isUploadingCompleted == true,
                    localPath = staged.localPath,
                    sourceUri = sourceKey
                )
                upsertTransfer(transfer)
                Result.success(transfer)
            }
            is TdlResult.Failure -> {
                if (staged.isTemporaryCopy) mediaStaging.cleanupStagedFile(staged.localPath, environment.stagingDir)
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
            return Result.failure(IllegalStateException("Sign in to Telegram Mode before starting a TDLib upload."))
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
                if (staged.isTemporaryCopy) mediaStaging.cleanupStagedFile(staged.localPath, environment.stagingDir)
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
            TdLibTransferDirection.UPLOAD -> driver.cancelPreliminaryUploadFile(fileId)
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
                    localPath = file.local.path.takeIf { it.isNotBlank() }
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
        return when (val res = driver.getContacts()) {
            is TdlResult.Success -> {
                val mapped = buildList {
                    for (uid in res.result.userIds) {
                        val cached = rawUsers[uid]
                        val user = cached ?: (driver.getUser(uid) as? TdlResult.Success)?.result?.also { rawUsers[uid] = it }
                        user?.let { add(TdLibDtoMappers.mapContact(it)) }
                    }
                }
                _contacts.value = mapped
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
                    user?.let { add(TdLibDtoMappers.mapContact(it)) }
                }
            }
        }
        return _contacts.value.filter {
            it.displayName.contains(trimmed, ignoreCase = true) ||
                (it.username?.contains(trimmed, ignoreCase = true) == true) ||
                it.phoneNumber.contains(trimmed, ignoreCase = true)
        }
    }

    suspend fun openOrCreatePrivateChat(userId: Long): Result<TdLibChat> {
        val driver = activeDriver ?: return Result.failure(IllegalStateException("TDLib not initialized."))
        return when (val res = driver.createPrivateChat(userId)) {
            is TdlResult.Success -> {
                val chat = res.result
                rawChats[chat.id] = chat
                publishSortedChats()
                Result.success(TdLibDtoMappers.mapChat(chat, rawUsers))
            }
            is TdlResult.Failure -> Result.failure(IllegalStateException("TDLib (${res.code}): ${res.message}"))
        }
    }

    private fun startCollectors(driver: TdLibSessionDriver) {
        val jobs = mutableListOf<Job>()

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.authorizationStateUpdates.collect { update ->
                handleAuthorizationState(driver, update.authorizationState)
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.connectionStateUpdates.collect { update ->
                _connectionState.value = TdLibDtoMappers.mapConnectionState(update.state)
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.newChatUpdates.collect { update ->
                rawChats[update.chat.id] = update.chat
                publishSortedChats()
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.chatLastMessageUpdates.collect { update ->
                val existing = rawChats[update.chatId]
                if (existing != null) {
                    rawChats[update.chatId] = copyChatWithUpdates(
                        chat = existing,
                        lastMessage = update.lastMessage,
                        positions = update.positions
                    )
                    publishSortedChats()
                }
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.chatPositionUpdates.collect { update ->
                val existing = rawChats[update.chatId]
                if (existing != null) {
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
                val existing = rawChats[update.chatId]
                if (existing != null) {
                    rawChats[update.chatId] = copyChatWithUpdates(
                        chat = existing,
                        unreadCount = update.unreadCount,
                        lastReadInboxMessageId = update.lastReadInboxMessageId
                    )
                    publishSortedChats()
                }
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.chatReadOutboxUpdates.collect { update ->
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
            driver.newMessageUpdates.collect { update ->
                val msg = update.message
                rawMessages.getOrPut(msg.chatId) { ConcurrentHashMap() }[msg.id] = msg
                ensureSenderLoaded(msg)
                publishChatMessages(msg.chatId)
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.messageSendSucceededUpdates.collect { update ->
                val msg = update.message
                val chatMap = rawMessages.getOrPut(msg.chatId) { ConcurrentHashMap() }
                chatMap.remove(update.oldMessageId)
                chatMap[msg.id] = msg
                publishChatMessages(msg.chatId)
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.messageSendFailedUpdates.collect { update ->
                val msg = update.message
                val chatMap = rawMessages.getOrPut(msg.chatId) { ConcurrentHashMap() }
                chatMap.remove(update.oldMessageId)
                chatMap[msg.id] = msg
                publishChatMessages(msg.chatId)
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.messageContentUpdates.collect { update ->
                val chatMap = rawMessages[update.chatId] ?: return@collect
                val existing = chatMap[update.messageId] ?: return@collect
                chatMap[update.messageId] = copyMessageWithContent(existing, update.newContent)
                publishChatMessages(update.chatId)
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.userUpdates.collect { update ->
                rawUsers[update.user.id] = update.user
            }
        }

        jobs += scope.launch(start = CoroutineStart.UNDISPATCHED) {
            driver.fileUpdates.collect { update ->
                handleFileUpdate(update.file)
            }
        }

        collectorJobs = jobs
    }

    private suspend fun handleAuthorizationState(
        driver: TdLibSessionDriver,
        state: dev.g000sha256.tdl.dto.AuthorizationState
    ) {
        when (state) {
            is AuthorizationStateWaitTdlibParameters -> {
                _authState.value = TdLibAuthState.WaitTdlibParameters
                val dbKey = encryptionKeyProvider.getOrCreateTdLibDbEncryptionKey()
                val res = driver.setTdlibParameters(
                    databaseDirectory = environment.databaseDir.absolutePath,
                    filesDirectory = environment.filesDir.absolutePath,
                    databaseEncryptionKey = dbKey,
                    apiId = environment.apiId,
                    apiHash = environment.apiHash,
                    systemLanguageCode = environment.systemLanguageCode,
                    deviceModel = environment.deviceModel,
                    systemVersion = environment.systemVersion,
                    applicationVersion = environment.applicationVersion
                )
                if (res is TdlResult.Failure) {
                    _authState.value = TdLibAuthState.Error("SetTdlibParameters failed (${res.code}): ${res.message}")
                }
            }

            is AuthorizationStateWaitPhoneNumber -> {
                _authState.value = TdLibAuthState.WaitPhoneNumber
            }

            is AuthorizationStateWaitCode -> {
                val masked = maskPhoneNumber(
                    state.codeInfo.phoneNumber.ifBlank { lastSubmittedPhone }
                )
                _authState.value = TdLibAuthState.WaitCode(
                    phoneNumberMasked = masked,
                    deliveryMethod = TdLibDtoMappers.mapCodeDeliveryMethod(state.codeInfo.type),
                    timeoutSec = state.codeInfo.timeout
                )
            }

            is AuthorizationStateWaitRegistration -> {
                _authState.value = TdLibAuthState.WaitRegistration(
                    termsOfServiceText = state.termsOfService.text.text
                )
            }

            is AuthorizationStateWaitPassword -> {
                _authState.value = TdLibAuthState.WaitPassword(
                    hint = state.passwordHint.takeIf { it.isNotBlank() },
                    hasRecoveryEmailAddress = state.hasRecoveryEmailAddress,
                    recoveryEmailPattern = state.recoveryEmailAddressPattern.takeIf { it.isNotBlank() }
                )
            }

            is AuthorizationStateReady -> {
                val meRes = driver.getMe()
                val me = (meRes as? TdlResult.Success)?.result
                if (me != null) {
                    rawUsers[me.id] = me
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
                    username = username
                )
                scope.launch {
                    refreshChats()
                    loadContacts()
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
                tearDownCollectorsLocked()
                activeDriver = null
                if (shouldRestart) {
                    initializeClient(forceRestart = true)
                }
            }

            else -> {
                _authState.value = TdLibAuthState.Error(
                    "Unsupported Telegram authorization state: ${state::class.simpleName}"
                )
            }
        }
    }

    private fun handleFileUpdate(file: File) {
        val fileId = file.id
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
            if (isUpload) {
                stagedPathsByFileId.remove(fileId)?.let {
                    mediaStaging.cleanupStagedFile(it, environment.stagingDir)
                }
            }
        }

        if (existing != null) {
            upsertTransfer(
                existing.copy(
                    totalBytes = total,
                    transferredBytes = transferred,
                    speedBytesPerSec = emaSpeed,
                    etaSeconds = eta,
                    isActive = isActive && !isCompleted,
                    isCompleted = isCompleted,
                    localPath = file.local.path.takeIf { it.isNotBlank() } ?: existing.localPath,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }

        // Also update any message attachment referencing this TDLib fileId.
        var touchedAnyChat = false
        for ((chatId, msgMap) in rawMessages) {
            val match = msgMap.values.firstOrNull { msg ->
                val mapped = TdLibDtoMappers.mapMessage(msg, rawUsers, rawChats, 0L)
                mapped.media?.fileId == fileId
            }
            if (match != null) {
                touchedAnyChat = true
                publishChatMessages(chatId, updatedFile = file)
            }
        }
        if (!touchedAnyChat && existing == null && (isActive || isCompleted)) {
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
                    localPath = file.local.path.takeIf { it.isNotBlank() }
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

    private fun publishSortedChats() {
        val mapped = rawChats.values
            .map { TdLibDtoMappers.mapChat(it, rawUsers) }
            .sortedWith(compareByDescending<TdLibChat> { it.isPinned }.thenByDescending { it.order }.thenByDescending { it.lastMessageDateSec })
        _chats.value = mapped
    }

    private fun publishChatMessages(chatId: Long, updatedFile: File? = null) {
        val chatMessages = rawMessages[chatId]?.values.orEmpty()
        val lastReadOutbox = rawChats[chatId]?.lastReadOutboxMessageId ?: 0L
        val mapped = chatMessages
            .sortedBy { it.id }
            .map { msg ->
                val domain = TdLibDtoMappers.mapMessage(msg, rawUsers, rawChats, lastReadOutbox)
                if (updatedFile != null && domain.media?.fileId == updatedFile.id) {
                    domain.copy(media = TdLibDtoMappers.mapFileToMedia(updatedFile, domain.media))
                } else {
                    domain
                }
            }
        _messagesByChat.value = _messagesByChat.value + (chatId to mapped)
    }

    private fun ensureSenderLoaded(msg: Message) {
        val senderUser = (msg.senderId as? dev.g000sha256.tdl.dto.MessageSenderUser)?.userId ?: return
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

    private fun clearInMemoryCaches() {
        rawChats.clear()
        rawMessages.clear()
        transferSpeeds.clear()
        activeUploadUriKeys.clear()
        activeDownloadFileIds.clear()
        _chats.value = emptyList()
        _messagesByChat.value = emptyMap()
        _contacts.value = emptyList()
        _fileTransfers.value = emptyList()
    }

    private fun tearDownCollectorsLocked() {
        collectorJobs.forEach { it.cancel() }
        collectorJobs = emptyList()
    }

    private fun buildEnvironmentReport(nativeLoaded: Boolean): TdLibEnvironmentReport {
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
            databaseEncryptedPath = environment.databaseDir.absolutePath,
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
        lastMessage: Message? = chat.lastMessage,
        positions: Array<dev.g000sha256.tdl.dto.ChatPosition> = chat.positions,
        unreadCount: Int = chat.unreadCount,
        lastReadInboxMessageId: Long = chat.lastReadInboxMessageId,
        lastReadOutboxMessageId: Long = chat.lastReadOutboxMessageId
    ): Chat = Chat(
        id = chat.id,
        type = chat.type,
        title = chat.title,
        photo = chat.photo,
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
        notificationSettings = chat.notificationSettings,
        availableReactions = chat.availableReactions,
        messageAutoDeleteTime = chat.messageAutoDeleteTime,
        emojiStatus = chat.emojiStatus,
        background = chat.background,
        theme = chat.theme,
        actionBar = chat.actionBar,
        businessBotManageBar = chat.businessBotManageBar,
        videoChat = chat.videoChat,
        pendingJoinRequests = chat.pendingJoinRequests,
        replyMarkupMessageId = chat.replyMarkupMessageId,
        draftMessage = chat.draftMessage,
        clientData = chat.clientData
    )

    private fun copyMessageWithContent(
        msg: Message,
        newContent: dev.g000sha256.tdl.dto.MessageContent
    ): Message = Message(
        id = msg.id,
        senderId = msg.senderId,
        receiverId = msg.receiverId,
        chatId = msg.chatId,
        sendingState = msg.sendingState,
        schedulingState = msg.schedulingState,
        isOutgoing = msg.isOutgoing,
        isPinned = msg.isPinned,
        isFromOffline = msg.isFromOffline,
        canBeSaved = msg.canBeSaved,
        hasTimestampedMedia = msg.hasTimestampedMedia,
        isChannelPost = msg.isChannelPost,
        isPaidStarSuggestedPost = msg.isPaidStarSuggestedPost,
        isPaidGramSuggestedPost = msg.isPaidGramSuggestedPost,
        containsUnreadMention = msg.containsUnreadMention,
        containsUnreadPollVotes = msg.containsUnreadPollVotes,
        date = msg.date,
        editDate = msg.editDate,
        forwardInfo = msg.forwardInfo,
        importInfo = msg.importInfo,
        interactionInfo = msg.interactionInfo,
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
        content = newContent,
        ephemeralContent = msg.ephemeralContent,
        replyMarkup = msg.replyMarkup,
        ephemeralMessageId = msg.ephemeralMessageId,
        chatInstance = msg.chatInstance
    )
}
