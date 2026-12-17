package com.example

import com.example.core.security.InMemoryMultiAccountStore
import com.example.core.security.MultiAccountStore
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TelegramClient
import dev.g000sha256.tdl.dto.AuthenticationCodeInfo
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeSms
import dev.g000sha256.tdl.dto.AuthorizationStateClosed
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitCode
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPassword
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPhoneNumber
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TelegramClientTest {

    @Test
    fun `initialize fails cleanly with EnvironmentIncomplete when env API credentials are missing`() = runTest {
        val env = FakeTdLibEnvironmentProvider(apiId = 0, apiHash = "REPLACE_WITH_TELEGRAM_API_HASH")
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val driver = FakeTdLibSessionDriver()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val client = TelegramClient.createForTest(
            environment = env,
            encryptionKeyProvider = keyProvider,
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            scope = scope
        )

        val result = client.initialize()

        assertTrue(result.isFailure)
        val auth = client.authState.value
        assertTrue(auth is TdLibAuthState.EnvironmentIncomplete)
        auth as TdLibAuthState.EnvironmentIncomplete
        assertEquals(false, auth.hasApiId)
        assertEquals(false, auth.hasApiHash)
        scope.cancel()
    }

    @Test
    fun `initialize configures TDLib parameters from env credentials and completes phone OTP 2FA flow`() = runTest {
        val env = FakeTdLibEnvironmentProvider(
            apiId = 2468135,
            apiHash = "fedcba9876543210fedcba9876543210"
        )
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val driver = FakeTdLibSessionDriver().apply {
            meUser = TdLibTestFactories.makeUser(
                id = 9001L,
                firstName = "Yeasin",
                lastName = "Ali",
                username = "iyeasin",
                phone = "8801712345678"
            )
        }
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val client = TelegramClient.createForTest(
            environment = env,
            encryptionKeyProvider = keyProvider,
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            scope = scope
        )

        assertTrue(client.initialize().isSuccess)

        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
        assertEquals(2468135, driver.capturedApiId)
        assertEquals("fedcba9876543210fedcba9876543210", driver.capturedApiHash)

        driver.emitAuthState(AuthorizationStateWaitPhoneNumber())
        assertEquals(TdLibAuthState.WaitPhoneNumber, client.authState.value)

        assertTrue(client.sendPhoneNumber("+8801712345678").isSuccess)
        assertEquals("+8801712345678", driver.submittedPhone)

        driver.emitAuthState(
            AuthorizationStateWaitCode(
                AuthenticationCodeInfo(
                    phoneNumber = "+8801712345678",
                    type = AuthenticationCodeTypeSms(5),
                    nextType = null,
                    timeout = 60
                )
            )
        )
        assertTrue(client.authState.value is TdLibAuthState.WaitCode)

        assertTrue(client.verifyAuthenticationCode("12345").isSuccess)
        assertEquals("12345", driver.submittedCode)

        driver.emitAuthState(
            AuthorizationStateWaitPassword(
                passwordHint = "secret-hint",
                hasRecoveryEmailAddress = true,
                hasPassportData = false,
                recoveryEmailAddressPattern = "y***@gmail.com"
            )
        )
        val waitPass = client.authState.value as TdLibAuthState.WaitPassword
        assertEquals("secret-hint", waitPass.hint)

        assertTrue(client.verifyPassword("my-2fa-pass").isSuccess)
        assertEquals("my-2fa-pass", driver.submittedPassword)

        driver.emitAuthState(AuthorizationStateReady())
        val ready = client.authState.value as TdLibAuthState.Ready
        assertEquals("Yeasin Ali", ready.userDisplayName)
        assertEquals(9001L, ready.userId)
        assertEquals("iyeasin", ready.username)

        assertTrue(client.close().isSuccess)
        assertEquals(1, driver.closeCount)
        assertEquals(TdLibAuthState.Closed, client.authState.value)

        scope.cancel()
    }

    @Test
    fun `initialize uses per-account DB encryption key from MultiAccountStore`() = runTest {
        val env = FakeTdLibEnvironmentProvider(
            apiId = 2468135,
            apiHash = "fedcba9876543210fedcba9876543210"
        )
        val defaultKey = ByteArray(32) { 0x11 }
        val secondKey = ByteArray(32) { 0x22 }
        val requestedIds = mutableListOf<String>()
        val delegate = InMemoryMultiAccountStore(FakeTdLibEncryptionKeyProvider(defaultKey))
        val accountStore = object : MultiAccountStore by delegate {
            override suspend fun getOrCreateDbKeyForAccount(accountId: String): ByteArray {
                requestedIds += accountId
                return (if (accountId == "acct_2") secondKey else defaultKey).copyOf()
            }
        }
        val driver = FakeTdLibSessionDriver()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val client = TelegramClient.createForTest(
            environment = env,
            encryptionKeyProvider = FakeTdLibEncryptionKeyProvider(defaultKey),
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            scope = scope,
            accountStore = accountStore
        )

        assertTrue(client.initialize(accountId = " acct_2 ").isSuccess)
        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())

        assertEquals(listOf("acct_2"), requestedIds)
        assertArrayEquals(secondKey, driver.capturedDbKey)
        scope.cancel()
    }
}
