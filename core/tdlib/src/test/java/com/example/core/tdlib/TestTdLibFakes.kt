package com.example.core.tdlib

import com.example.core.tdlib.config.TdLibConfig
import com.example.core.tdlib.jni.NativeLibraryState
import com.example.core.tdlib.jni.TdLibNativeBridge
import com.example.core.tdlib.jni.TdLibNativeDiagnostics
import com.example.core.tdlib.jni.TdLibNativeLibraryLoader
import com.example.core.tdlib.security.TdLibCipher
import com.example.core.tdlib.security.TdLibDatabaseKeyManager
import com.example.core.tdlib.security.TdLibKeyStore
import com.example.core.tdlib.wrapper.TdLibClientTransport
import dev.g000sha256.tdl.TdlClient
import dev.g000sha256.tdl.TdlResult
import dev.g000sha256.tdl.dto.AuthorizationState
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import dev.g000sha256.tdl.dto.Chat
import dev.g000sha256.tdl.dto.ChatList
import dev.g000sha256.tdl.dto.Chats
import dev.g000sha256.tdl.dto.ConnectionState
import dev.g000sha256.tdl.dto.File
import dev.g000sha256.tdl.dto.Message
import dev.g000sha256.tdl.dto.Messages
import dev.g000sha256.tdl.dto.Ok
import dev.g000sha256.tdl.dto.StorageStatisticsFast
import dev.g000sha256.tdl.dto.UpdateAuthorizationState
import dev.g000sha256.tdl.dto.UpdateConnectionState
import dev.g000sha256.tdl.dto.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

internal fun <T : Any> tdlSuccess(value: T): TdlResult<T> {
    val ctor = TdlResult.Success::class.java.declaredConstructors.first()
    ctor.isAccessible = true
    @Suppress("UNCHECKED_CAST")
    return ctor.newInstance(value) as TdlResult<T>
}

internal fun tdlFailure(code: Int, message: String): TdlResult<Nothing> {
    val ctor = TdlResult.Failure::class.java.declaredConstructors.first()
    ctor.isAccessible = true
    @Suppress("UNCHECKED_CAST")
    return ctor.newInstance(code, message) as TdlResult<Nothing>
}

/**
 * Software AES-256-GCM cipher for JVM and Robolectric tests, mirroring `AndroidKeystoreTdLibCipher`
 * wire format with randomized 12-byte IVs and 128-bit GCM tags.
 */
internal class TestAesGcmCipher : TdLibCipher {
    private val random = SecureRandom()
    private val secretKey: SecretKeySpec = run {
        val raw = ByteArray(32).also(random::nextBytes)
        SecretKeySpec(raw, "AES")
    }

    override fun encryptBytes(plaintext: ByteArray): ByteArray {
        val iv = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plaintext)
        return ByteBuffer.allocate(Int.SIZE_BYTES + iv.size + ciphertext.size)
            .putInt(iv.size)
            .put(iv)
            .put(ciphertext)
            .array()
    }

    override fun decryptBytes(encoded: ByteArray): ByteArray? = runCatching {
        val buffer = ByteBuffer.wrap(encoded)
        val ivSize = buffer.int
        require(ivSize in 12..16)
        require(buffer.remaining() > 16)
        val iv = ByteArray(ivSize).also(buffer::get)
        val ciphertext = ByteArray(buffer.remaining()).also(buffer::get)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        cipher.doFinal(ciphertext)
    }.getOrNull()

    override fun encryptString(plaintext: String): String =
        if (plaintext.isEmpty()) "" else Base64.getEncoder().encodeToString(encryptBytes(plaintext.toByteArray()))

    override fun decryptString(encodedBase64: String): String? = runCatching {
        if (encodedBase64.isEmpty()) return null
        val bytes = decryptBytes(Base64.getDecoder().decode(encodedBase64)) ?: return null
        String(bytes, Charsets.UTF_8)
    }.getOrNull()

    override fun isAvailable(): Boolean = true
}

internal class FakeTdLibKeyStore(
    private val seedByte: Byte = 0x5A
) : TdLibKeyStore {
    val keys = mutableMapOf<String, ByteArray>()
    val clearedAccounts = mutableListOf<String>()
    var clearedAllCount = 0

    override suspend fun getOrCreateKey(accountId: String): ByteArray {
        val existing = keys.getOrPut(accountId) {
            ByteArray(TdLibDatabaseKeyManager.KEY_LENGTH_BYTES) { idx -> (seedByte + idx).toByte() }
        }
        return existing.copyOf()
    }

    override suspend fun clearKey(accountId: String) {
        clearedAccounts += accountId
        keys.remove(accountId)
    }

    override suspend fun clearAllKeys() {
        clearedAllCount += 1
        keys.clear()
    }
}

internal class FakeTdLibNativeBridge(
    var shouldLoad: Boolean = true
) : TdLibNativeBridge {
    private val _state = MutableStateFlow<NativeLibraryState>(NativeLibraryState.Unloaded)
    override val state: StateFlow<NativeLibraryState> = _state

    override fun ensureLoaded(forceRetry: Boolean): Boolean {
        _state.value = if (shouldLoad) {
            NativeLibraryState.Loaded(TdLibNativeLibraryLoader.DEFAULT_LIBRARY_NAME, 1)
        } else {
            NativeLibraryState.Failed(
                TdLibNativeLibraryLoader.DEFAULT_LIBRARY_NAME,
                "Missing test library",
                "UnsatisfiedLinkError",
                1
            )
        }
        return shouldLoad
    }

    override fun isJsonClientAvailable(): Boolean = shouldLoad

    override fun diagnostics(): TdLibNativeDiagnostics = TdLibNativeDiagnostics(
        libraryName = TdLibNativeLibraryLoader.DEFAULT_LIBRARY_NAME,
        expectedTdLibVersion = TdLibNativeLibraryLoader.EXPECTED_TDLIB_VERSION,
        state = _state.value,
        jsonClientClassPresent = shouldLoad,
        supportedAbis = listOf("arm64-v8a")
    )

    override fun createClient(): TdlClient {
        error("FakeTdLibNativeBridge.createClient() must not be called in JVM tests.")
    }

    override fun executeSync(requestJson: String): Result<String> =
        if (shouldLoad) Result.success("{\"@type\":\"ok\"}")
        else Result.failure(IllegalStateException("Not loaded"))
}

internal class FakeTdLibClientTransport : TdLibClientTransport {
    private val _authUpdates = MutableSharedFlow<UpdateAuthorizationState>(extraBufferCapacity = 32)
    private val _connUpdates = MutableSharedFlow<UpdateConnectionState>(extraBufferCapacity = 32)

    override val authorizationStateUpdates: Flow<UpdateAuthorizationState> = _authUpdates
    override val connectionStateUpdates: Flow<UpdateConnectionState> = _connUpdates

    var initialAuthState: AuthorizationState = AuthorizationStateWaitTdlibParameters()
    var meResult: TdlResult<User> = tdlFailure(404, "No test user configured")
    var sendPhoneResult: TdlResult<Ok> = tdlSuccess(Ok())
    var checkCodeResult: TdlResult<Ok> = tdlSuccess(Ok())
    var checkPasswordResult: TdlResult<Ok> = tdlSuccess(Ok())
    var setParamsResult: TdlResult<Ok> = tdlSuccess(Ok())

    var capturedDbDir: String? = null
    var capturedFilesDir: String? = null
    var capturedDbKeyRef: ByteArray? = null
    var capturedDbKeyCopy: ByteArray? = null
    var capturedApiId: Int? = null
    var capturedLogLevel: Int? = null
    var setParamsCallCount = 0
    var submittedPhone: String? = null
    var submittedCode: String? = null
    var submittedPassword: String? = null
    var logOutCount = 0
    var closeCount = 0

    suspend fun emitAuth(state: AuthorizationState) {
        _authUpdates.emit(UpdateAuthorizationState(state))
    }

    suspend fun emitConnection(state: ConnectionState) {
        _connUpdates.emit(UpdateConnectionState(state))
    }

    override suspend fun getAuthorizationState(): TdlResult<AuthorizationState> =
        tdlSuccess(initialAuthState)

    override suspend fun setLogVerbosityLevel(level: Int): TdlResult<Ok> {
        capturedLogLevel = level
        return tdlSuccess(Ok())
    }

    override suspend fun setTdlibParameters(
        databaseDirectory: String,
        filesDirectory: String,
        databaseEncryptionKey: ByteArray,
        config: TdLibConfig
    ): TdlResult<Ok> {
        setParamsCallCount += 1
        capturedDbDir = databaseDirectory
        capturedFilesDir = filesDirectory
        capturedDbKeyRef = databaseEncryptionKey
        capturedDbKeyCopy = databaseEncryptionKey.copyOf()
        capturedApiId = config.apiId
        return setParamsResult
    }

    override suspend fun setAuthenticationPhoneNumber(phoneE164: String): TdlResult<Ok> {
        submittedPhone = phoneE164
        return sendPhoneResult
    }

    override suspend fun checkAuthenticationCode(code: String): TdlResult<Ok> {
        submittedCode = code
        return checkCodeResult
    }

    override suspend fun resendAuthenticationCode(): TdlResult<Ok> = tdlSuccess(Ok())
    override suspend fun setAuthenticationEmailAddress(emailAddress: String): TdlResult<Ok> = tdlSuccess(Ok())
    override suspend fun checkAuthenticationEmailCode(code: String): TdlResult<Ok> = tdlSuccess(Ok())
    override suspend fun registerUser(firstName: String, lastName: String): TdlResult<Ok> = tdlSuccess(Ok())

    override suspend fun checkAuthenticationPassword(password: String): TdlResult<Ok> {
        submittedPassword = password
        return checkPasswordResult
    }

    override suspend fun requestAuthenticationPasswordRecovery(): TdlResult<Ok> = tdlSuccess(Ok())
    override suspend fun recoverAuthenticationPassword(
        recoveryCode: String,
        newPassword: String,
        newHint: String
    ): TdlResult<Ok> = tdlSuccess(Ok())

    override suspend fun getMe(): TdlResult<User> = meResult
    override suspend fun loadChats(chatList: ChatList, limit: Int): TdlResult<Ok> = tdlSuccess(Ok())
    override suspend fun getChats(chatList: ChatList, limit: Int): TdlResult<Chats> = tdlFailure(501, "unused")
    override suspend fun getChat(chatId: Long): TdlResult<Chat> = tdlFailure(501, "unused")
    override suspend fun getChatHistory(chatId: Long, fromMessageId: Long, offset: Int, limit: Int): TdlResult<Messages> =
        tdlFailure(501, "unused")
    override suspend fun sendTextMessage(chatId: Long, text: String, replyToMessageId: Long?): TdlResult<Message> =
        tdlFailure(501, "unused")
    override suspend fun downloadFile(fileId: Int, priority: Int): TdlResult<File> = tdlFailure(501, "unused")
    override suspend fun cancelDownloadFile(fileId: Int): TdlResult<Ok> = tdlSuccess(Ok())
    override suspend fun getStorageStatisticsFast(): TdlResult<StorageStatisticsFast> = tdlFailure(501, "unused")

    override suspend fun logOut(): TdlResult<Ok> {
        logOutCount += 1
        return tdlSuccess(Ok())
    }

    override suspend fun close(): TdlResult<Ok> {
        closeCount += 1
        return tdlSuccess(Ok())
    }
}
