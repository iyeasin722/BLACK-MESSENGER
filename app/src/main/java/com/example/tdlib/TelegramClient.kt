package com.example.tdlib

import com.example.core.security.InMemoryMultiAccountStore
import com.example.core.security.MultiAccountStore
import com.example.core.security.TdLibEncryptionKeyProvider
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Dedicated TDLib client wrapper built directly on `dev.g000sha256.tdl.TdlClient`
 * (`tdl-coroutines`). Initializes the native TDLib instance using `TELEGRAM_API_ID` and
 * `TELEGRAM_API_HASH` injected into `BuildConfig` from `.env` via the Secrets Gradle Plugin,
 * and drives the full official Telegram authorization state machine.
 */
@Singleton
class TelegramClient private constructor(
    private val environment: TdLibEnvironmentProvider,
    private val accountStore: MultiAccountStore,
    private val driverFactory: TdLibSessionDriverFactory,
    private val scope: CoroutineScope
) {
    @Inject
    constructor(
        environment: TdLibEnvironmentProvider,
        accountStore: MultiAccountStore,
        driverFactory: TdLibSessionDriverFactory
    ) : this(
        environment = environment,
        accountStore = accountStore,
        driverFactory = driverFactory,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    )

    companion object {
        internal fun createForTest(
            environment: TdLibEnvironmentProvider,
            encryptionKeyProvider: TdLibEncryptionKeyProvider,
            driverFactory: TdLibSessionDriverFactory,
            scope: CoroutineScope,
            accountStore: MultiAccountStore = InMemoryMultiAccountStore(encryptionKeyProvider)
        ): TelegramClient = TelegramClient(
            environment = environment,
            accountStore = accountStore,
            driverFactory = driverFactory,
            scope = scope
        )
    }

    private val initMutex = Mutex()
    private val authMutex = Mutex()

    private var activeDriver: TdLibSessionDriver? = null
    private var collectorJobs: List<Job> = emptyList()
    private var currentAccountId: String = TdLibEnvironmentProvider.DEFAULT_ACCOUNT_ID
    private var lastSubmittedPhone: String = ""

    private val _authState = MutableStateFlow<TdLibAuthState>(TdLibAuthState.Uninitialized)
    val authState: StateFlow<TdLibAuthState> = _authState.asStateFlow()

    private val _connectionState = MutableStateFlow(TdLibConnectionState.UNKNOWN)
    val connectionState: StateFlow<TdLibConnectionState> = _connectionState.asStateFlow()

    private val _environmentReport = MutableStateFlow(buildEnvironmentReport(nativeLoaded = false))
    val environmentReport: StateFlow<TdLibEnvironmentReport> = _environmentReport.asStateFlow()

    suspend fun initialize(
        accountId: String = TdLibEnvironmentProvider.DEFAULT_ACCOUNT_ID,
        forceRestart: Boolean = false
    ): Result<Unit> = initMutex.withLock {
        val cleanAccountId = accountId.trim().ifBlank { TdLibEnvironmentProvider.DEFAULT_ACCOUNT_ID }
        val current = _authState.value
        if (!forceRestart && activeDriver != null &&
            currentAccountId == cleanAccountId &&
            current !is TdLibAuthState.Closed &&
            current !is TdLibAuthState.Error
        ) {
            if (current is TdLibAuthState.Uninitialized) {
                val synced = runCatching { activeDriver?.getAuthorizationState() }.getOrNull()
                if (synced is TdlResult.Success) {
                    activeDriver?.let { handleAuthorizationState(it, synced.result) }
                }
            }
            return Result.success(Unit)
        }

        currentAccountId = cleanAccountId
        environment.databaseDirFor(cleanAccountId).mkdirs()
        environment.filesDirFor(cleanAccountId).mkdirs()
        environment.stagingDir.mkdirs()

        val nativeLoaded = environment.ensureNativeLibraryLoaded()
        val report = buildEnvironmentReport(nativeLoaded, cleanAccountId)
        _environmentReport.value = report

        if (!report.apiIdConfigured || !report.apiHashConfigured || !report.nativeLibraryLoaded) {
            _authState.value = TdLibAuthState.EnvironmentIncomplete(
                hasApiId = report.apiIdConfigured,
                hasApiHash = report.apiHashConfigured,
                hasNativeTdJni = report.nativeLibraryLoaded,
                detail = report.notice
            )
            return Result.failure(IllegalStateException(report.notice))
        }

        tearDownCollectorsLocked()
        activeDriver?.let { old -> runCatching { old.close() } }
        activeDriver = null
        _authState.value = TdLibAuthState.Uninitialized
        _connectionState.value = TdLibConnectionState.UNKNOWN

        val driver = try {
            driverFactory.create()
        } catch (t: Throwable) {
            val msg = t.message ?: "Failed to create TDLib client instance."
            _authState.value = TdLibAuthState.Error(msg)
            return Result.failure(t)
        }

        activeDriver = driver
        startCollectors(driver)
        runCatching { driver.setLogVerbosityLevel(if (com.example.BuildConfig.DEBUG) 1 else 0) }

        if (_authState.value is TdLibAuthState.Uninitialized) {
            val synced = runCatching { driver.getAuthorizationState() }.getOrNull()
            if (synced is TdlResult.Success && _authState.value is TdLibAuthState.Uninitialized) {
                handleAuthorizationState(driver, synced.result)
            }
        }
        Result.success(Unit)
    }

    suspend fun sendPhoneNumber(phoneE164: String): Result<Unit> {
        val cleaned = phoneE164.trim()
        if (!cleaned.startsWith("+") || cleaned.length < 8) {
            return Result.failure(
                IllegalArgumentException("Enter a valid E.164 phone number starting with +.")
            )
        }
        val driver = activeDriver
            ?: return Result.failure(IllegalStateException("TelegramClient is not initialized."))
        lastSubmittedPhone = cleaned
        return driver.setAuthenticationPhoneNumber(cleaned).toClientUnitResult()
    }

    suspend fun verifyAuthenticationCode(code: String): Result<Unit> {
        val cleaned = code.trim()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter the Telegram verification code."))
        }
        val driver = activeDriver
            ?: return Result.failure(IllegalStateException("TelegramClient is not initialized."))
        return driver.checkAuthenticationCode(cleaned).toClientUnitResult()
    }

    suspend fun resendAuthenticationCode(): Result<Unit> {
        val driver = activeDriver
            ?: return Result.failure(IllegalStateException("TelegramClient is not initialized."))
        return driver.resendAuthenticationCode().toClientUnitResult()
    }

    suspend fun registerUser(firstName: String, lastName: String = ""): Result<Unit> {
        val cleanFirst = firstName.trim()
        if (cleanFirst.isEmpty()) {
            return Result.failure(IllegalArgumentException("First name is required for registration."))
        }
        val driver = activeDriver
            ?: return Result.failure(IllegalStateException("TelegramClient is not initialized."))
        return driver.registerUser(cleanFirst, lastName.trim()).toClientUnitResult()
    }

    suspend fun verifyPassword(password: String): Result<Unit> {
        if (password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter your two-step verification password."))
        }
        val driver = activeDriver
            ?: return Result.failure(IllegalStateException("TelegramClient is not initialized."))
        return driver.checkAuthenticationPassword(password).toClientUnitResult()
    }

    suspend fun requestPasswordRecovery(): Result<String> {
        val driver = activeDriver
            ?: return Result.failure(IllegalStateException("TelegramClient is not initialized."))
        val pattern = (_authState.value as? TdLibAuthState.WaitPassword)?.recoveryEmailPattern.orEmpty()
        return when (val res = driver.requestAuthenticationPasswordRecovery()) {
            is TdlResult.Success -> Result.success(pattern)
            is TdlResult.Failure -> Result.failure(IllegalStateException("Telegram TDLib (${res.code}): ${res.message}"))
        }
    }

    suspend fun recoverPassword(
        recoveryCode: String,
        newPassword: String,
        newHint: String = ""
    ): Result<Unit> {
        val driver = activeDriver
            ?: return Result.failure(IllegalStateException("TelegramClient is not initialized."))
        return driver.recoverAuthenticationPassword(
            recoveryCode = recoveryCode.trim(),
            newPassword = newPassword,
            newHint = newHint.trim()
        ).toClientUnitResult()
    }

    suspend fun logOut(): Result<Unit> {
        val driver = activeDriver
            ?: return Result.failure(IllegalStateException("TelegramClient is not initialized."))
        return driver.logOut().toClientUnitResult()
    }

    suspend fun close(): Result<Unit> = initMutex.withLock {
        val driver = activeDriver ?: return Result.success(Unit)
        val res = driver.close().toClientUnitResult()
        tearDownCollectorsLocked()
        activeDriver = null
        _authState.value = TdLibAuthState.Closed
        res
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
        collectorJobs = jobs
    }

    private fun tearDownCollectorsLocked() {
        collectorJobs.forEach { it.cancel() }
        collectorJobs = emptyList()
    }

    private suspend fun handleAuthorizationState(
        driver: TdLibSessionDriver,
        state: AuthorizationState
    ) {
        authMutex.withLock {
            try {
                when (state) {
                    is AuthorizationStateWaitTdlibParameters -> {
                        if (_authState.value is TdLibAuthState.WaitTdlibParameters) return@withLock
                        _authState.value = TdLibAuthState.WaitTdlibParameters
                        val dbDir = environment.databaseDirFor(currentAccountId).apply { mkdirs() }
                        val filesDir = environment.filesDirFor(currentAccountId).apply { mkdirs() }
                        val dbKey = accountStore.getOrCreateDbKeyForAccount(currentAccountId)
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
                            _authState.value = TdLibAuthState.Error(
                                "SetTdlibParameters failed (${res.code}): ${res.message}"
                            )
                        }
                    }

                    is AuthorizationStateWaitPhoneNumber -> {
                        _authState.value = TdLibAuthState.WaitPhoneNumber
                    }

                    is AuthorizationStateWaitCode -> {
                        val rawPhone = state.codeInfo.phoneNumber.ifBlank { lastSubmittedPhone }
                        val masked = if (rawPhone.length >= 6) {
                            "${rawPhone.take(4)}***${rawPhone.takeLast(2)}"
                        } else {
                            rawPhone
                        }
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
                        _authState.value = TdLibAuthState.WaitEmailAddress(
                            allowAppleId = state.allowAppleId,
                            allowGoogleId = state.allowGoogleId
                        )
                    }

                    is AuthorizationStateWaitEmailCode -> {
                        _authState.value = TdLibAuthState.WaitEmailCode(
                            emailPattern = state.codeInfo.emailAddressPattern,
                            length = state.codeInfo.length,
                            allowAppleId = state.allowAppleId,
                            allowGoogleId = state.allowGoogleId
                        )
                    }

                    is AuthorizationStateWaitRegistration -> {
                        _authState.value = TdLibAuthState.WaitRegistration(
                            termsOfServiceText = state.termsOfService.text.text,
                            minUserAge = state.termsOfService.minUserAge,
                            showTermsPopup = state.termsOfService.showPopup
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
                        val me = (driver.getMe() as? TdlResult.Success)?.result
                        val displayName = TdLibDtoMappers.resolveUserName(me) ?: "Telegram User"
                        val phone = me?.phoneNumber?.takeIf { it.isNotBlank() }?.let { "+$it" }
                            ?: lastSubmittedPhone
                        val username = me?.usernames?.activeUsernames?.firstOrNull()
                        _authState.value = TdLibAuthState.Ready(
                            userDisplayName = displayName,
                            phoneMasked = phone,
                            userId = me?.id ?: 0L,
                            username = username,
                            isPremium = me?.isPremium == true
                        )
                    }

                    is AuthorizationStateLoggingOut -> {
                        _authState.value = TdLibAuthState.LoggingOut
                    }

                    is AuthorizationStateClosing -> {
                        _authState.value = TdLibAuthState.Closing
                    }

                    is AuthorizationStateClosed -> {
                        _authState.value = TdLibAuthState.Closed
                        tearDownCollectorsLocked()
                        activeDriver = null
                    }

                    else -> {
                        _authState.value = TdLibAuthState.Error(
                            "Unsupported TDLib authorization state: ${state::class.simpleName}"
                        )
                    }
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                _authState.value = TdLibAuthState.Error(t.message ?: "TDLib authorization failed.")
            }
        }
    }

    private fun buildEnvironmentReport(
        nativeLoaded: Boolean,
        accountId: String = currentAccountId
    ): TdLibEnvironmentReport {
        val validApiId = environment.apiId > 0
        val validApiHash = environment.apiHash.isNotBlank() &&
            !environment.apiHash.startsWith("REPLACE_WITH", ignoreCase = true)
        val missing = buildList {
            if (!validApiId) add("TELEGRAM_API_ID")
            if (!validApiHash) add("TELEGRAM_API_HASH")
            if (!nativeLoaded) add("libtdjsonjava.so")
        }
        val notice = if (missing.isEmpty()) {
            "TDLib 1.8.70 configured from .env credentials."
        } else {
            "Missing TDLib prerequisites: ${missing.joinToString(", ")}. Configure TELEGRAM_API_ID and TELEGRAM_API_HASH in .env or Secrets."
        }
        return TdLibEnvironmentReport(
            apiIdConfigured = validApiId,
            apiHashConfigured = validApiHash,
            nativeLibraryLoaded = nativeLoaded,
            databaseEncryptedPath = environment.databaseDirFor(accountId).absolutePath,
            notice = notice
        )
    }

    private fun <T> TdlResult<T>.toClientUnitResult(): Result<Unit> = when (this) {
        is TdlResult.Success -> Result.success(Unit)
        is TdlResult.Failure -> Result.failure(IllegalStateException("Telegram TDLib ($code): $message"))
    }
}
