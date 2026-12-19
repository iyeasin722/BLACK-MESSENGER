package com.example

import com.example.tdlib.CountryCodeCatalog
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TelegramRepository
import com.example.ui.auth.LoginViewModel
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
class LoginViewModelTest {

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
    fun `Next button validates phone number and drives TDLib phone, OTP, and 2FA authentication`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val repoScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val repo = TelegramRepository.createForTest(
            FakeTdLibEnvironmentProvider(),
            FakeTdLibSessionDriverFactory { driver },
            FakeTdLibEncryptionKeyProvider(),
            FakeTelegramMediaStaging(),
            repoScope
        )

        val vm = LoginViewModel(repo)
        val collector = launch(mainDispatcher) { vm.uiState.collect {} }

        try {
            driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver.emitAuthState(AuthorizationStateWaitPhoneNumber())

            vm.selectCountry(CountryCodeCatalog.defaultCountry)
            vm.updatePhone("01711-223344")
            vm.onNextClicked()
            assertEquals("+8801711223344", driver.submittedPhone)

            driver.emitAuthState(
                AuthorizationStateWaitCode(
                    AuthenticationCodeInfo("+8801711223344", AuthenticationCodeTypeTelegramMessage(5), null, 60)
                )
            )
            assertTrue(vm.uiState.value.authState is TdLibAuthState.WaitCode)

            vm.updateOtp("54321")
            vm.submitOtp()
            assertEquals("54321", driver.submittedCode)

            driver.emitAuthState(AuthorizationStateWaitPassword("hint-xyz", false, false, ""))
            vm.updatePassword("my-2fa-pass")
            vm.submitPassword()
            assertEquals("my-2fa-pass", driver.submittedPassword)

            driver.emitAuthState(AuthorizationStateReady())
            assertTrue(vm.uiState.value.authState is TdLibAuthState.Ready)
        } finally {
            collector.cancel()
            repoScope.cancel()
        }
    }

    @Test
    fun `pasted E164 auto-selects country, preserves shared +1 selection, and respects dynamic TDLib codeLength`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val repoScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val repo = TelegramRepository.createForTest(
            FakeTdLibEnvironmentProvider(),
            FakeTdLibSessionDriverFactory { driver },
            FakeTdLibEncryptionKeyProvider(),
            FakeTelegramMediaStaging(),
            repoScope
        )

        val canada = CountryCodeCatalog.countries.first { it.iso2 == "CA" }
        assertEquals("CA", CountryCodeCatalog.findByDialCode("1", canada)?.iso2)
        assertEquals("IN", CountryCodeCatalog.findByDialCode("91", canada)?.iso2)

        val vm = LoginViewModel(repo)
        val collector = launch(mainDispatcher) { vm.uiState.collect {} }

        try {
            driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver.emitAuthState(AuthorizationStateWaitPhoneNumber())

            vm.updatePhone("+919876543210")
            assertEquals("IN", vm.uiState.value.selectedCountry.iso2)
            assertEquals("9876543210", vm.uiState.value.phoneInput)
            vm.onNextClicked()
            assertEquals("+919876543210", driver.submittedPhone)

            driver.emitAuthState(
                AuthorizationStateWaitCode(
                    AuthenticationCodeInfo(
                        "+919876543210",
                        AuthenticationCodeTypeTelegramMessage(6),
                        null,
                        60
                    )
                )
            )
            val waitCode = vm.uiState.value.authState as TdLibAuthState.WaitCode
            assertEquals(6, waitCode.codeLength)
            vm.updateOtp("12345678")
            assertEquals("123456", vm.uiState.value.otpInput)
        } finally {
            collector.cancel()
            repoScope.cancel()
        }
    }
}
