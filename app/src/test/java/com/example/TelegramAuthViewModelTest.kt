package com.example

import com.example.tdlib.CountryCodeCatalog
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TelegramRepository
import com.example.ui.auth.TelegramAuthViewModel
import dev.g000sha256.tdl.dto.AuthenticationCodeInfo
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeTelegramMessage
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitCode
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPassword
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPhoneNumber
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TelegramAuthViewModelTest {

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
    fun `auth viewModel formats E164 phone numbers and drives phone, OTP, 2FA, and logout actions`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val repoScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val repo = TelegramRepository.createForTest(
            FakeTdLibEnvironmentProvider(),
            FakeTdLibSessionDriverFactory { driver },
            FakeTdLibEncryptionKeyProvider(),
            FakeTelegramMediaStaging(),
            repoScope
        )

        val vm = TelegramAuthViewModel(repo)
        val collector = launch(mainDispatcher) { vm.uiState.collect {} }

        try {
            driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver.emitAuthState(AuthorizationStateWaitPhoneNumber())

            vm.selectCountry(CountryCodeCatalog.defaultCountry)
            vm.updatePhone("01711-223344")
            vm.submitPhone()
            assertEquals("+8801711223344", driver.submittedPhone)

            driver.emitAuthState(
                AuthorizationStateWaitCode(
                    AuthenticationCodeInfo("+8801711223344", AuthenticationCodeTypeTelegramMessage(5), null, 60)
                )
            )
            assertTrue(vm.uiState.value.authState is TdLibAuthState.WaitCode)
            assertEquals(60, vm.uiState.value.resendCountdownSec)

            vm.updateOtp("54321")
            vm.submitOtp()
            assertEquals("54321", driver.submittedCode)
            assertEquals("", vm.uiState.value.otpInput)

            driver.emitAuthState(AuthorizationStateWaitPassword("hint-xyz", false, false, ""))
            vm.updatePassword("my-2fa-pass")
            vm.submitPassword()
            assertEquals("my-2fa-pass", driver.submittedPassword)
            assertEquals("", vm.uiState.value.passwordInput)

            driver.emitAuthState(AuthorizationStateReady())
            assertTrue(vm.uiState.value.authState is TdLibAuthState.Ready)

            vm.logout()
            assertEquals(1, driver.logOutCount)
        } finally {
            collector.cancel()
            repoScope.cancel()
        }
    }
}
