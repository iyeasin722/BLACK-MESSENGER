package com.example.core.tdlib

import com.example.core.tdlib.config.TdLibConfig
import com.example.core.tdlib.config.TdLibLogLevel
import com.example.core.tdlib.config.TdLibStorageLayout
import com.example.core.tdlib.wrapper.TdLibAuthStatus
import com.example.core.tdlib.wrapper.TdLibCallResult
import com.example.core.tdlib.wrapper.TdLibConnectionStatus
import com.example.core.tdlib.wrapper.TdLibCoroutineClient
import com.example.core.tdlib.wrapper.parseFloodWaitSeconds
import com.example.core.tdlib.wrapper.runTdLibCatching
import dev.g000sha256.tdl.dto.AuthenticationCodeInfo
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeSms
import dev.g000sha256.tdl.dto.AuthorizationStateClosed
import dev.g000sha256.tdl.dto.AuthorizationStateLoggingOut
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitCode
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPassword
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPhoneNumber
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import dev.g000sha256.tdl.dto.ConnectionStateReady
import dev.g000sha256.tdl.dto.User
import dev.g000sha256.tdl.dto.UserStatusOnline
import dev.g000sha256.tdl.dto.UserTypeRegular
import dev.g000sha256.tdl.dto.Usernames
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

@OptIn(ExperimentalCoroutinesApi::class)
class TdLibCoroutineClientTest {

    private lateinit var tempDir: File

    @Before
    fun setUp() {
        tempDir = createTempDirectory("tdlib_client_test").toFile()
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun `start reports EnvironmentIncomplete when credentials or native library are missing`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val client = TdLibCoroutineClient(
            nativeBridge = FakeTdLibNativeBridge(shouldLoad = false),
            transportFactory = { error("transport must not be created") },
            storageLayout = TdLibStorageLayout(tempDir),
            keyStore = FakeTdLibKeyStore(),
            scope = scope
        )

        val result = client.start(
            TdLibConfig(apiId = 0, apiHash = "REPLACE_WITH_HASH")
        )

        assertTrue(result is TdLibCallResult.Failure)
        val status = client.authStatus.value as TdLibAuthStatus.EnvironmentIncomplete
        assertTrue(status.missingFields.containsAll(listOf("TELEGRAM_API_ID", "TELEGRAM_API_HASH", "libtdjsonjava.so")))
        scope.cancel()
    }

    @Test
    fun `config redacts apiHash in toString and validates E164 phone numbers`() {
        val config = TdLibConfig(apiId = 42, apiHash = "super_secret_api_hash_value")
        assertFalse(config.toString().contains("super_secret_api_hash_value"))
        assertTrue(config.toString().contains("apiHashConfigured=true"))

        assertEquals("+8801712345678", TdLibConfig.sanitizePhoneE164(" +880 171-234 (5678) "))
        assertNull(TdLibConfig.sanitizePhoneE164("01712345678"))
        assertNull(TdLibConfig.sanitizePhoneE164("+012345678"))
        assertNull(TdLibConfig.sanitizePhoneE164("+123"))
        assertEquals("+880***78", TdLibConfig.maskPhone("+8801712345678"))
    }

    @Test
    fun `full auth flow sends 32-byte key, zeroizes buffer after call, and masks phone in Ready`() = runTest {
        val transport = FakeTdLibClientTransport().apply {
            meResult = tdlSuccess(
                User(
                    id = 777L,
                    firstName = "Yeasin",
                    lastName = "Ali",
                    usernames = Usernames(arrayOf("iyeasin"), emptyArray(), "iyeasin", emptyArray(), ""),
                    phoneNumber = "8801712345678",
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
            )
        }
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val client = TdLibCoroutineClient(
            nativeBridge = FakeTdLibNativeBridge(shouldLoad = true),
            transportFactory = { transport },
            storageLayout = TdLibStorageLayout(tempDir),
            keyStore = FakeTdLibKeyStore(),
            scope = scope
        )

        val config = TdLibConfig(
            apiId = 998877,
            apiHash = "0123456789abcdef0123456789abcdef",
            logLevel = TdLibLogLevel.ERRORS
        )
        assertTrue(client.start(config, accountId = "default") is TdLibCallResult.Success)
        assertEquals(TdLibLogLevel.ERRORS.nativeValue, transport.capturedLogLevel)

        // WaitTdlibParameters runs during initial sync; duplicate event is ignored.
        transport.emitAuth(AuthorizationStateWaitTdlibParameters())
        assertEquals(1, transport.setParamsCallCount)
        assertEquals(998877, transport.capturedApiId)
        assertEquals(32, transport.capturedDbKeyCopy?.size)
        assertTrue(transport.capturedDbKeyCopy!!.any { it != 0.toByte() })
        assertTrue(
            "Database encryption key buffer must be zeroized immediately after setTdlibParameters",
            transport.capturedDbKeyRef!!.all { it == 0.toByte() }
        )

        transport.emitAuth(AuthorizationStateWaitPhoneNumber())
        assertEquals(TdLibAuthStatus.WaitPhoneNumber, client.authStatus.value)

        assertTrue(client.sendPhoneNumber("12345") is TdLibCallResult.Failure)
        assertTrue(client.sendPhoneNumber("+880 1712-345678") is TdLibCallResult.Success)
        assertEquals("+8801712345678", transport.submittedPhone)

        transport.emitAuth(
            AuthorizationStateWaitCode(
                AuthenticationCodeInfo(
                    phoneNumber = "+8801712345678",
                    type = AuthenticationCodeTypeSms(5),
                    nextType = null,
                    timeout = 60
                )
            )
        )
        val waitCode = client.authStatus.value as TdLibAuthStatus.WaitCode
        assertEquals("+880***78", waitCode.phoneNumberMasked)
        assertFalse(waitCode.phoneNumberMasked.contains("1712345"))

        assertTrue(client.checkAuthCode("54321") is TdLibCallResult.Success)
        assertEquals("54321", transport.submittedCode)

        transport.emitAuth(
            AuthorizationStateWaitPassword(
                passwordHint = "hint",
                hasRecoveryEmailAddress = true,
                hasPassportData = false,
                recoveryEmailAddressPattern = "y***@example.com"
            )
        )
        val waitPass = client.authStatus.value as TdLibAuthStatus.WaitPassword
        assertEquals("hint", waitPass.hint)

        assertTrue(client.checkPassword("pass-2fa") is TdLibCallResult.Success)
        assertEquals("pass-2fa", transport.submittedPassword)

        transport.emitAuth(AuthorizationStateReady())
        val ready = client.authStatus.value as TdLibAuthStatus.Ready
        assertEquals(777L, ready.userId)
        assertEquals("Yeasin Ali", ready.displayName)
        assertEquals("iyeasin", ready.username)
        assertEquals("+880***78", ready.phoneNumberMasked)

        transport.emitConnection(ConnectionStateReady())
        assertEquals(TdLibConnectionStatus.READY, client.connectionStatus.value)

        assertTrue(client.logOut() is TdLibCallResult.Success)
        transport.emitAuth(AuthorizationStateLoggingOut())
        assertEquals(TdLibAuthStatus.LoggingOut, client.authStatus.value)
        transport.emitAuth(AuthorizationStateClosed())
        assertEquals(TdLibAuthStatus.Closed, client.authStatus.value)

        scope.cancel()
    }

    @Test
    fun `flood wait parsing and CancellationException propagation work as expected`() = runTest {
        assertEquals(42, parseFloodWaitSeconds("Too Many Requests: retry after 42"))
        assertEquals(15, parseFloodWaitSeconds("FLOOD_WAIT_15"))
        assertNull(parseFloodWaitSeconds("PHONE_NUMBER_INVALID"))

        var cancelled = false
        try {
            runTdLibCatching<Unit> { throw CancellationException("cancelled") }
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertTrue(cancelled)
    }
}
