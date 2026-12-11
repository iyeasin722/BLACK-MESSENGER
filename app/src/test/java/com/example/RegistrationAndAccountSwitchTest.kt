package com.example

import com.example.core.security.InMemoryMultiAccountStore
import com.example.tdlib.CountryCodeCatalog
import com.example.tdlib.TdLibAuthErrorKind
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TelegramRepository
import com.example.tdlib.parseTdLibAuthError
import com.example.ui.auth.LoginViewModel
import com.example.ui.auth.TelegramAuthViewModel
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPhoneNumber
import dev.g000sha256.tdl.dto.AuthorizationStateWaitRegistration
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import dev.g000sha256.tdl.dto.FormattedText
import dev.g000sha256.tdl.dto.TermsOfService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RegistrationAndAccountSwitchTest {

    private val mainDispatcher: TestDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `wait registration validates blank first name, submits registration, and supports Wrong Number`() = runTest {
        val driver1 = FakeTdLibSessionDriver()
        val driver2 = FakeTdLibSessionDriver()
        val drivers = ArrayDeque(listOf(driver1, driver2))
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val repoScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { drivers.removeFirst() },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = repoScope,
            accountStore = InMemoryMultiAccountStore(keyProvider)
        )
        val vm = LoginViewModel(repo)
        val collector = launch(mainDispatcher) { vm.uiState.collect {} }

        try {
            driver1.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver1.emitAuthState(
                AuthorizationStateWaitRegistration(
                    TermsOfService(FormattedText("Accept Telegram Terms", emptyArray()), 13, false)
                )
            )
            assertTrue(vm.uiState.value.authState is TdLibAuthState.WaitRegistration)

            // Blank first name fails locally before touching TDLib
            vm.submitRegistration()
            assertNull(driver1.registeredFirstName)
            assertTrue(vm.uiState.value.feedbackMessage?.contains("First name", ignoreCase = true) == true)

            vm.updateFirstName("Yeasin")
            vm.updateLastName("New")
            vm.submitRegistration()
            assertEquals("Yeasin", driver1.registeredFirstName)
            assertEquals("New", driver1.registeredLastName)

            // Tapping Wrong Number during registration restarts pending login cleanly
            vm.editPhoneNumber()
            driver2.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver2.emitAuthState(AuthorizationStateWaitPhoneNumber())
            assertTrue(vm.uiState.value.authState is TdLibAuthState.WaitPhoneNumber)
        } finally {
            collector.cancel()
            repoScope.cancel()
        }
    }

    @Test
    fun `startAddAccount clears stale registration and login inputs across both auth viewModels`() = runTest {
        val driver1 = FakeTdLibSessionDriver()
        val driver2 = FakeTdLibSessionDriver()
        val queue = ArrayDeque(listOf(driver1, driver2))
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val repoScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { queue.removeFirst() },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = repoScope,
            accountStore = InMemoryMultiAccountStore(keyProvider)
        )
        val loginVm = LoginViewModel(repo)
        val authVm = TelegramAuthViewModel(repo)
        val collector1 = launch(mainDispatcher) { loginVm.uiState.collect {} }
        val collector2 = launch(mainDispatcher) { authVm.uiState.collect {} }

        try {
            driver1.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver1.emitAuthState(AuthorizationStateReady())

            loginVm.updatePhone("01711223344")
            loginVm.updateFirstName("Old")
            loginVm.updateLastName("Name")
            loginVm.updateEmail("old@example.com")
            loginVm.updateEmailCode("AB12")
            loginVm.updateOtp("12345")
            loginVm.updatePassword("secret")

            authVm.updatePhone("01811223344")
            authVm.updateFirstName("Legacy")
            authVm.updateEmail("legacy@example.com")

            loginVm.startAddAccount()
            driver2.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver2.emitAuthState(AuthorizationStateWaitPhoneNumber())

            val loginState = loginVm.uiState.value
            assertEquals("", loginState.phoneInput)
            assertEquals("", loginState.firstNameInput)
            assertEquals("", loginState.lastNameInput)
            assertEquals("", loginState.emailInput)
            assertEquals("", loginState.emailCodeInput)
            assertEquals("", loginState.otpInput)
            assertEquals("", loginState.passwordInput)
            assertNull(loginState.pendingRegistrationPhotoUri)
            assertNull(loginState.feedbackMessage)
            assertTrue(loginState.authState is TdLibAuthState.WaitPhoneNumber)

            val authState = authVm.uiState.value
            assertEquals("", authState.phoneInput)
            assertEquals("", authState.firstNameInput)
            assertEquals("", authState.emailInput)

            // Submitting phone on TelegramAuthViewModel waits/formats cleanly too
            authVm.selectCountry(CountryCodeCatalog.defaultCountry)
            authVm.updatePhone("01911223344")
            authVm.submitPhone()
            assertEquals("+8801911223344", driver2.submittedPhone)
        } finally {
            collector1.cancel()
            collector2.cancel()
            repoScope.cancel()
        }
    }

    @Test
    fun `parseTdLibAuthError explains Telegram signup restriction and session revocation`() {
        val blocked = parseTdLibAuthError("Telegram TDLib (406): UPDATE_APP_TO_LOGIN")
        assertEquals(TdLibAuthErrorKind.CREDENTIALS, blocked.kind)
        assertTrue(blocked.userMessage.contains("official Telegram app", ignoreCase = true))

        val forbidden = parseTdLibAuthError("400: PHONE_NUMBER_APP_SIGNUP_FORBIDDEN")
        assertEquals(TdLibAuthErrorKind.CREDENTIALS, forbidden.kind)
        assertTrue(forbidden.userMessage.contains("official Telegram app", ignoreCase = true))

        val unoccupied = parseTdLibAuthError("400: PHONE_NUMBER_UNOCCUPIED")
        assertEquals(TdLibAuthErrorKind.INVALID_PHONE, unoccupied.kind)
        assertTrue(unoccupied.userMessage.contains("does not have a Telegram account", ignoreCase = true))

        val badName = parseTdLibAuthError("400: FIRSTNAME_INVALID")
        assertNotNull(badName.userMessage)
        assertTrue(badName.userMessage.contains("first and last name", ignoreCase = true))

        val revoked = parseTdLibAuthError("401: SESSION_REVOKED")
        assertEquals(TdLibAuthErrorKind.CREDENTIALS, revoked.kind)
        assertTrue(revoked.userMessage.contains("revoked", ignoreCase = true))
    }
}
