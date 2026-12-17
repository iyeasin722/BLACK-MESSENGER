package com.example.core.tdlib.wrapper

import com.example.core.tdlib.config.TdLibConfig
import com.example.core.tdlib.config.TdLibConfigValidationResult
import com.example.core.tdlib.config.TdLibStorageLayout
import com.example.core.tdlib.di.TdLibIoScope
import com.example.core.tdlib.jni.TdLibNativeBridge
import com.example.core.tdlib.security.TdLibKeyStore
import com.example.core.tdlib.security.useKey
import dev.g000sha256.tdl.TdlClient
import dev.g000sha256.tdl.TdlResult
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
import dev.g000sha256.tdl.dto.Chat
import dev.g000sha256.tdl.dto.ChatList
import dev.g000sha256.tdl.dto.ChatListMain
import dev.g000sha256.tdl.dto.Chats
import dev.g000sha256.tdl.dto.ConnectionState
import dev.g000sha256.tdl.dto.ConnectionStateConnecting
import dev.g000sha256.tdl.dto.ConnectionStateConnectingToProxy
import dev.g000sha256.tdl.dto.ConnectionStateReady
import dev.g000sha256.tdl.dto.ConnectionStateUpdating
import dev.g000sha256.tdl.dto.ConnectionStateWaitingForNetwork
import dev.g000sha256.tdl.dto.EmailAddressAuthenticationCode
import dev.g000sha256.tdl.dto.File
import dev.g000sha256.tdl.dto.FormattedText
import dev.g000sha256.tdl.dto.InputMessageReplyToMessage
import dev.g000sha256.tdl.dto.InputMessageText
import dev.g000sha256.tdl.dto.Message
import dev.g000sha256.tdl.dto.Messages
import dev.g000sha256.tdl.dto.Ok
import dev.g000sha256.tdl.dto.PhoneNumberAuthenticationSettings
import dev.g000sha256.tdl.dto.StorageStatisticsFast
import dev.g000sha256.tdl.dto.UpdateAuthorizationState
import dev.g000sha256.tdl.dto.UpdateConnectionState
import dev.g000sha256.tdl.dto.User
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Low-level coroutine transport directly backed by `dev.g000sha256.tdl.TdlClient`.
 */
interface TdLibClientTransport {
    val authorizationStateUpdates: Flow<UpdateAuthorizationState>
    val connectionStateUpdates: Flow<UpdateConnectionState>

    suspend fun getAuthorizationState(): TdlResult<AuthorizationState>
    suspend fun setLogVerbosityLevel(level: Int): TdlResult<Ok>
    suspend fun setTdlibParameters(
        databaseDirectory: String,
        filesDirectory: String,
        databaseEncryptionKey: ByteArray,
        config: TdLibConfig
    ): TdlResult<Ok>

    suspend fun setAuthenticationPhoneNumber(phoneE164: String): TdlResult<Ok>
    suspend fun checkAuthenticationCode(code: String): TdlResult<Ok>
    suspend fun resendAuthenticationCode(): TdlResult<Ok>
    suspend fun setAuthenticationEmailAddress(emailAddress: String): TdlResult<Ok>
    suspend fun checkAuthenticationEmailCode(code: String): TdlResult<Ok>
    suspend fun registerUser(firstName: String, lastName: String): TdlResult<Ok>
    suspend fun checkAuthenticationPassword(password: String): TdlResult<Ok>
    suspend fun requestAuthenticationPasswordRecovery(): TdlResult<Ok>
    suspend fun recoverAuthenticationPassword(
        recoveryCode: String,
        newPassword: String,
        newHint: String
    ): TdlResult<Ok>

    suspend fun getMe(): TdlResult<User>
    suspend fun loadChats(chatList: ChatList = ChatListMain(), limit: Int = 40): TdlResult<Ok>
    suspend fun getChats(chatList: ChatList = ChatListMain(), limit: Int = 40): TdlResult<Chats>
    suspend fun getChat(chatId: Long): TdlResult<Chat>
    suspend fun getChatHistory(chatId: Long, fromMessageId: Long, offset: Int, limit: Int): TdlResult<Messages>
    suspend fun sendTextMessage(chatId: Long, text: String, replyToMessageId: Long? = null): TdlResult<Message>
    suspend fun downloadFile(fileId: Int, priority: Int = 16): TdlResult<File>
    suspend fun cancelDownloadFile(fileId: Int): TdlResult<Ok>
    suspend fun getStorageStatisticsFast(): TdlResult<StorageStatisticsFast>
    suspend fun logOut(): TdlResult<Ok>
    suspend fun close(): TdlResult<Ok>
}

fun interface TdLibClientTransportFactory {
    fun create(): TdLibClientTransport
}

@Singleton
class NativeTdLibClientTransportFactory @Inject constructor(
    private val nativeBridge: TdLibNativeBridge
) : TdLibClientTransportFactory {
    override fun create(): TdLibClientTransport = TdlClientTransport(nativeBridge.createClient())
}

class TdlClientTransport(
    private val client: TdlClient
) : TdLibClientTransport {

    override val authorizationStateUpdates: Flow<UpdateAuthorizationState>
        get() = client.authorizationStateUpdates

    override val connectionStateUpdates: Flow<UpdateConnectionState>
        get() = client.connectionStateUpdates

    override suspend fun getAuthorizationState(): TdlResult<AuthorizationState> =
        client.getAuthorizationState()

    override suspend fun setLogVerbosityLevel(level: Int): TdlResult<Ok> =
        client.setLogVerbosityLevel(newVerbosityLevel = level)

    override suspend fun setTdlibParameters(
        databaseDirectory: String,
        filesDirectory: String,
        databaseEncryptionKey: ByteArray,
        config: TdLibConfig
    ): TdlResult<Ok> = client.setTdlibParameters(
        useTestDc = config.useTestDc,
        databaseDirectory = databaseDirectory,
        filesDirectory = filesDirectory,
        databaseEncryptionKey = databaseEncryptionKey,
        useFileDatabase = config.useFileDatabase,
        useChatInfoDatabase = config.useChatInfoDatabase,
        useMessageDatabase = config.useMessageDatabase,
        useSecretChats = config.useSecretChats,
        apiId = config.apiId,
        apiHash = config.apiHash.trim(),
        systemLanguageCode = config.systemLanguageCode,
        deviceModel = config.deviceModel,
        systemVersion = config.systemVersion,
        applicationVersion = config.applicationVersion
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

    override suspend fun setAuthenticationEmailAddress(emailAddress: String): TdlResult<Ok> =
        client.setAuthenticationEmailAddress(emailAddress = emailAddress)

    override suspend fun checkAuthenticationEmailCode(code: String): TdlResult<Ok> =
        client.checkAuthenticationEmailCode(code = EmailAddressAuthenticationCode(code))

    override suspend fun registerUser(firstName: String, lastName: String): TdlResult<Ok> =
        client.registerUser(firstName = firstName, lastName = lastName, disableNotification = false)

    override suspend fun checkAuthenticationPassword(password: String): TdlResult<Ok> =
        client.checkAuthenticationPassword(password = password)

    override suspend fun requestAuthenticationPasswordRecovery(): TdlResult<Ok> =
        client.requestAuthenticationPasswordRecovery()

    override suspend fun recoverAuthenticationPassword(
        recoveryCode: String,
        newPassword: String,
        newHint: String
    ): TdlResult<Ok> = client.recoverAuthenticationPassword(
        recoveryCode = recoveryCode,
        newPassword = newPassword,
        newHint = newHint
    )

    override suspend fun getMe(): TdlResult<User> = client.getMe()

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

    override suspend fun sendTextMessage(
        chatId: Long,
        text: String,
        replyToMessageId: Long?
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
        options = null,
        replyMarkup = null,
        inputMessageContent = InputMessageText(
            text = FormattedText(text, emptyArray()),
            linkPreviewOptions = null,
            clearDraft = true
        )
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

    override suspend fun getStorageStatisticsFast(): TdlResult<StorageStatisticsFast> =
        client.getStorageStatisticsFast()

    override suspend fun logOut(): TdlResult<Ok> = client.logOut()

    override suspend fun close(): TdlResult<Ok> = client.close()
}

/**
 * High-level Kotlin coroutine wrapper around TDLib 1.8.70 for Telegram Mode.
 *
 * Manages native library readiness, isolated per-account storage, automatic encrypted
 * `setTdlibParameters` with in-memory key zeroization, and reactive auth/connection flows.
 */
@Singleton
class TdLibCoroutineClient @Inject constructor(
    private val nativeBridge: TdLibNativeBridge,
    private val transportFactory: TdLibClientTransportFactory,
    private val storageLayout: TdLibStorageLayout,
    private val keyStore: TdLibKeyStore,
    @TdLibIoScope private val scope: CoroutineScope
) {
    private val lifecycleMutex = Mutex()
    private val authMutex = Mutex()

    @Volatile
    private var activeTransport: TdLibClientTransport? = null
    private var activeConfig: TdLibConfig? = null
    private var collectorJobs: List<Job> = emptyList()
    private var parametersSentForActive = false
    private var lastSubmittedPhoneMasked: String = ""

    private val _activeAccountId = MutableStateFlow(TdLibStorageLayout.DEFAULT_ACCOUNT_ID)
    val activeAccountId: StateFlow<String> = _activeAccountId.asStateFlow()

    private val _authStatus = MutableStateFlow<TdLibAuthStatus>(TdLibAuthStatus.Uninitialized)
    val authStatus: StateFlow<TdLibAuthStatus> = _authStatus.asStateFlow()

    private val _connectionStatus = MutableStateFlow(TdLibConnectionStatus.UNKNOWN)
    val connectionStatus: StateFlow<TdLibConnectionStatus> = _connectionStatus.asStateFlow()

    suspend fun start(
        config: TdLibConfig,
        accountId: String = TdLibStorageLayout.DEFAULT_ACCOUNT_ID,
        forceRestart: Boolean = false
    ): TdLibCallResult<Unit> = lifecycleMutex.withLock {
        val cleanAccountId = accountId.trim().ifEmpty { TdLibStorageLayout.DEFAULT_ACCOUNT_ID }
        val currentStatus = _authStatus.value
        val existing = activeTransport
        if (!forceRestart && existing != null &&
            _activeAccountId.value == cleanAccountId &&
            currentStatus !is TdLibAuthStatus.Closed &&
            currentStatus !is TdLibAuthStatus.Error &&
            currentStatus !is TdLibAuthStatus.EnvironmentIncomplete
        ) {
            if (currentStatus is TdLibAuthStatus.Uninitialized) {
                syncInitialAuthState(existing, cleanAccountId, config)
            }
            return@withLock TdLibCallResult.Success(Unit)
        }

        val missing = mutableListOf<String>()
        val validation = config.validate()
        if (validation is TdLibConfigValidationResult.Invalid) {
            missing.addAll(validation.missingOrInvalidFields)
        }
        val nativeLoaded = nativeBridge.ensureLoaded()
        if (!nativeLoaded) {
            missing.add("libtdjsonjava.so")
        }
        if (missing.isNotEmpty()) {
            val detail = "Missing TDLib prerequisites: ${missing.joinToString(", ")}."
            _authStatus.value = TdLibAuthStatus.EnvironmentIncomplete(missing, detail)
            return@withLock TdLibCallResult.Failure(TDLIB_LOCAL_ERROR_CODE, detail)
        }

        storageLayout.ensureDirectories(cleanAccountId)
        tearDownLocked(closeTransport = true)

        val transport = try {
            transportFactory.create()
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            if (t is Error && t !is LinkageError) throw t
            val message = t.message ?: "Failed to create TDLib transport."
            _authStatus.value = TdLibAuthStatus.Error(message)
            return@withLock TdLibCallResult.Failure(TDLIB_LOCAL_ERROR_CODE, message, cause = t)
        }

        activeTransport = transport
        activeConfig = config
        parametersSentForActive = false
        _activeAccountId.value = cleanAccountId
        _authStatus.value = TdLibAuthStatus.Uninitialized
        _connectionStatus.value = TdLibConnectionStatus.UNKNOWN

        collectorJobs = listOf(
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                transport.authorizationStateUpdates.collect { update ->
                    handleAuthorizationState(transport, cleanAccountId, config, update.authorizationState)
                }
            },
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                transport.connectionStateUpdates.collect { update ->
                    if (transport === activeTransport) {
                        _connectionStatus.value = mapConnectionState(update.state)
                    }
                }
            }
        )

        runCatching { transport.setLogVerbosityLevel(config.logLevel.nativeValue) }
        if (_authStatus.value is TdLibAuthStatus.Uninitialized) {
            syncInitialAuthState(transport, cleanAccountId, config)
        }
        TdLibCallResult.Success(Unit)
    }

    suspend fun sendPhoneNumber(phoneE164: String): TdLibCallResult<Unit> {
        val normalized = TdLibConfig.sanitizePhoneE164(phoneE164)
            ?: return TdLibCallResult.Failure(
                TDLIB_LOCAL_ERROR_CODE,
                "Enter a valid E.164 phone number starting with +."
            )
        lastSubmittedPhoneMasked = TdLibConfig.maskPhone(normalized)
        return withActiveTransport { it.setAuthenticationPhoneNumber(normalized) }.mapSuccess { }
    }

    suspend fun checkAuthCode(code: String): TdLibCallResult<Unit> {
        val cleaned = code.trim()
        if (cleaned.isEmpty()) {
            return TdLibCallResult.Failure(TDLIB_LOCAL_ERROR_CODE, "Verification code is required.")
        }
        return withActiveTransport { it.checkAuthenticationCode(cleaned) }.mapSuccess { }
    }

    suspend fun resendAuthCode(): TdLibCallResult<Unit> =
        withActiveTransport { it.resendAuthenticationCode() }.mapSuccess { }

    suspend fun setEmailAddress(emailAddress: String): TdLibCallResult<Unit> {
        val cleaned = emailAddress.trim()
        if (cleaned.isEmpty() || !cleaned.contains("@")) {
            return TdLibCallResult.Failure(TDLIB_LOCAL_ERROR_CODE, "Enter a valid email address.")
        }
        return withActiveTransport { it.setAuthenticationEmailAddress(cleaned) }.mapSuccess { }
    }

    suspend fun checkEmailCode(code: String): TdLibCallResult<Unit> {
        val cleaned = code.trim()
        if (cleaned.isEmpty()) {
            return TdLibCallResult.Failure(TDLIB_LOCAL_ERROR_CODE, "Email verification code is required.")
        }
        return withActiveTransport { it.checkAuthenticationEmailCode(cleaned) }.mapSuccess { }
    }

    suspend fun registerUser(firstName: String, lastName: String = ""): TdLibCallResult<Unit> {
        val cleanFirst = firstName.trim()
        if (cleanFirst.isEmpty()) {
            return TdLibCallResult.Failure(TDLIB_LOCAL_ERROR_CODE, "First name is required.")
        }
        return withActiveTransport { it.registerUser(cleanFirst, lastName.trim()) }.mapSuccess { }
    }

    suspend fun checkPassword(password: String): TdLibCallResult<Unit> {
        if (password.isEmpty()) {
            return TdLibCallResult.Failure(TDLIB_LOCAL_ERROR_CODE, "Two-step verification password is required.")
        }
        return withActiveTransport { it.checkAuthenticationPassword(password) }.mapSuccess { }
    }

    suspend fun requestPasswordRecovery(): TdLibCallResult<Unit> =
        withActiveTransport { it.requestAuthenticationPasswordRecovery() }.mapSuccess { }

    suspend fun recoverPassword(
        recoveryCode: String,
        newPassword: String,
        newHint: String = ""
    ): TdLibCallResult<Unit> = withActiveTransport {
        it.recoverAuthenticationPassword(recoveryCode.trim(), newPassword, newHint.trim())
    }.mapSuccess { }

    suspend fun getMe(): TdLibCallResult<User> = withActiveTransport { it.getMe() }

    suspend fun loadChats(chatList: ChatList = ChatListMain(), limit: Int = 40): TdLibCallResult<Unit> =
        withActiveTransport { it.loadChats(chatList, limit.coerceIn(1, 200)) }.mapSuccess { }

    suspend fun getChats(chatList: ChatList = ChatListMain(), limit: Int = 40): TdLibCallResult<Chats> =
        withActiveTransport { it.getChats(chatList, limit.coerceIn(1, 200)) }

    suspend fun getChat(chatId: Long): TdLibCallResult<Chat> =
        withActiveTransport { it.getChat(chatId) }

    suspend fun getChatHistory(
        chatId: Long,
        fromMessageId: Long = 0L,
        offset: Int = 0,
        limit: Int = 40
    ): TdLibCallResult<Messages> = withActiveTransport {
        it.getChatHistory(chatId, fromMessageId, offset, limit.coerceIn(1, 100))
    }

    suspend fun sendTextMessage(
        chatId: Long,
        text: String,
        replyToMessageId: Long? = null
    ): TdLibCallResult<Message> {
        if (text.isBlank()) {
            return TdLibCallResult.Failure(TDLIB_LOCAL_ERROR_CODE, "Message text cannot be empty.")
        }
        return withActiveTransport { it.sendTextMessage(chatId, text, replyToMessageId) }
    }

    suspend fun downloadFile(fileId: Int, priority: Int = 16): TdLibCallResult<File> =
        withActiveTransport { it.downloadFile(fileId, priority.coerceIn(1, 32)) }

    suspend fun cancelDownloadFile(fileId: Int): TdLibCallResult<Unit> =
        withActiveTransport { it.cancelDownloadFile(fileId) }.mapSuccess { }

    suspend fun getStorageStatisticsFast(): TdLibCallResult<StorageStatisticsFast> =
        withActiveTransport { it.getStorageStatisticsFast() }

    suspend fun logOut(): TdLibCallResult<Unit> =
        withActiveTransport { it.logOut() }.mapSuccess { }

    suspend fun close(): TdLibCallResult<Unit> = lifecycleMutex.withLock {
        val result = activeTransport?.let { transport ->
            runTdLibCatching { transport.close().toCallResult() }.mapSuccess { }
        } ?: TdLibCallResult.Success(Unit)
        tearDownLocked(closeTransport = false)
        _authStatus.value = TdLibAuthStatus.Closed
        _connectionStatus.value = TdLibConnectionStatus.UNKNOWN
        result
    }

    private suspend inline fun <T> withActiveTransport(
        block: (TdLibClientTransport) -> TdlResult<T>
    ): TdLibCallResult<T> {
        val transport = activeTransport
            ?: return TdLibCallResult.Failure(TDLIB_LOCAL_ERROR_CODE, "TDLib client is not initialized.")
        return runTdLibCatching { block(transport).toCallResult() }
    }

    private suspend fun syncInitialAuthState(
        transport: TdLibClientTransport,
        accountId: String,
        config: TdLibConfig
    ) {
        val synced = runCatching { transport.getAuthorizationState() }.getOrNull()
        if (synced is TdlResult.Success && _authStatus.value is TdLibAuthStatus.Uninitialized) {
            handleAuthorizationState(transport, accountId, config, synced.result)
        }
    }

    private suspend fun handleAuthorizationState(
        transport: TdLibClientTransport,
        accountId: String,
        config: TdLibConfig,
        state: AuthorizationState
    ) {
        authMutex.withLock {
            if (transport !== activeTransport) return@withLock
            try {
                when (state) {
                    is AuthorizationStateWaitTdlibParameters -> {
                        if (parametersSentForActive) return@withLock
                        parametersSentForActive = true
                        _authStatus.value = TdLibAuthStatus.WaitTdlibParameters
                        val dirs = storageLayout.ensureDirectories(accountId)
                        val result = keyStore.useKey(accountId) { dbKey ->
                            transport.setTdlibParameters(
                                databaseDirectory = dirs.databaseDir.absolutePath,
                                filesDirectory = dirs.filesDir.absolutePath,
                                databaseEncryptionKey = dbKey,
                                config = config
                            )
                        }
                        if (result is TdlResult.Failure) {
                            parametersSentForActive = false
                            _authStatus.value = TdLibAuthStatus.Error(
                                message = "setTdlibParameters failed: ${result.message}",
                                code = result.code
                            )
                        }
                    }

                    is AuthorizationStateWaitPhoneNumber -> {
                        _authStatus.value = TdLibAuthStatus.WaitPhoneNumber
                    }

                    is AuthorizationStateWaitCode -> {
                        val masked = TdLibConfig.maskPhone(state.codeInfo.phoneNumber)
                            .ifEmpty { lastSubmittedPhoneMasked }
                        _authStatus.value = TdLibAuthStatus.WaitCode(
                            phoneNumberMasked = masked,
                            deliveryType = state.codeInfo.type::class.java.simpleName,
                            timeoutSeconds = state.codeInfo.timeout,
                            canResend = state.codeInfo.nextType != null
                        )
                    }

                    is AuthorizationStateWaitEmailAddress -> {
                        _authStatus.value = TdLibAuthStatus.WaitEmailAddress(
                            allowAppleId = state.allowAppleId,
                            allowGoogleId = state.allowGoogleId
                        )
                    }

                    is AuthorizationStateWaitEmailCode -> {
                        _authStatus.value = TdLibAuthStatus.WaitEmailCode(
                            emailPattern = state.codeInfo.emailAddressPattern,
                            length = state.codeInfo.length,
                            allowAppleId = state.allowAppleId,
                            allowGoogleId = state.allowGoogleId
                        )
                    }

                    is AuthorizationStateWaitRegistration -> {
                        _authStatus.value = TdLibAuthStatus.WaitRegistration(
                            termsOfServiceText = state.termsOfService.text.text
                        )
                    }

                    is AuthorizationStateWaitPassword -> {
                        _authStatus.value = TdLibAuthStatus.WaitPassword(
                            hint = state.passwordHint.takeIf { it.isNotBlank() },
                            hasRecoveryEmailAddress = state.hasRecoveryEmailAddress,
                            recoveryEmailPattern = state.recoveryEmailAddressPattern.takeIf { it.isNotBlank() }
                        )
                    }

                    is AuthorizationStateReady -> {
                        val me = (transport.getMe() as? TdlResult.Success)?.result
                        val displayName = listOfNotNull(
                            me?.firstName?.takeIf { it.isNotBlank() },
                            me?.lastName?.takeIf { it.isNotBlank() }
                        ).joinToString(" ").ifBlank { "Telegram User" }
                        val masked = me?.phoneNumber?.takeIf { it.isNotBlank() }
                            ?.let { TdLibConfig.maskPhone("+$it") }
                            ?: lastSubmittedPhoneMasked
                        val username = me?.usernames?.activeUsernames?.firstOrNull()
                        _authStatus.value = TdLibAuthStatus.Ready(
                            userId = me?.id ?: 0L,
                            displayName = displayName,
                            phoneNumberMasked = masked,
                            username = username
                        )
                    }

                    is AuthorizationStateLoggingOut -> {
                        _authStatus.value = TdLibAuthStatus.LoggingOut
                    }

                    is AuthorizationStateClosing -> {
                        _authStatus.value = TdLibAuthStatus.Closing
                    }

                    is AuthorizationStateClosed -> {
                        _authStatus.value = TdLibAuthStatus.Closed
                        collectorJobs.forEach { it.cancel() }
                        collectorJobs = emptyList()
                        activeTransport = null
                        activeConfig = null
                        parametersSentForActive = false
                    }

                    else -> {
                        _authStatus.value = TdLibAuthStatus.Error(
                            "Unsupported authorization state: ${state::class.java.simpleName}"
                        )
                    }
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                if (t is Error && t !is LinkageError) throw t
                _authStatus.value = TdLibAuthStatus.Error(t.message ?: "TDLib authorization failed.")
            }
        }
    }

    private suspend fun tearDownLocked(closeTransport: Boolean) {
        collectorJobs.forEach { it.cancel() }
        collectorJobs = emptyList()
        val old = activeTransport
        activeTransport = null
        activeConfig = null
        parametersSentForActive = false
        if (closeTransport && old != null) {
            runCatching { old.close() }
        }
    }

    private fun mapConnectionState(state: ConnectionState): TdLibConnectionStatus = when (state) {
        is ConnectionStateWaitingForNetwork -> TdLibConnectionStatus.WAITING_FOR_NETWORK
        is ConnectionStateConnectingToProxy -> TdLibConnectionStatus.CONNECTING_TO_PROXY
        is ConnectionStateConnecting -> TdLibConnectionStatus.CONNECTING
        is ConnectionStateUpdating -> TdLibConnectionStatus.UPDATING
        is ConnectionStateReady -> TdLibConnectionStatus.READY
        else -> TdLibConnectionStatus.UNKNOWN
    }
}
