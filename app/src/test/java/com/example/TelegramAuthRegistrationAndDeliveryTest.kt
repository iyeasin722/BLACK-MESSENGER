package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.core.model.ThemePreference
import com.example.core.security.InMemoryMultiAccountStore
import com.example.tdlib.CountryCodeCatalog
import com.example.tdlib.TdLibAuthErrorKind
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibDtoMappers
import com.example.tdlib.TelegramRepository
import com.example.tdlib.parseTdLibAuthError
import com.example.ui.auth.LoginContent
import com.example.ui.auth.LoginViewModel
import com.example.ui.auth.TelegramAuthUiState
import com.example.ui.theme.BlackMessengerTheme
import dev.g000sha256.tdl.dto.AuthenticationCodeInfo
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeCall
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeFirebaseAndroid
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeFirebaseIos
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeFlashCall
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeFragment
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeMissedCall
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeSms
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeSmsPhrase
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeSmsWord
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeTelegramMessage
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitCode
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPassword
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPhoneNumber
import dev.g000sha256.tdl.dto.AuthorizationStateWaitRegistration
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import dev.g000sha256.tdl.dto.FirebaseDeviceVerificationParametersPlayIntegrity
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class TelegramAuthRegistrationAndDeliveryTest {

    @get:Rule
    val composeRule = createComposeRule()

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
    fun `existing account login preserves real AuthenticationCodeInfo delivery, nextType, and zero timeout`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val repoScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = repoScope,
            accountStore = InMemoryMultiAccountStore(keyProvider)
        )
        val vm = LoginViewModel(repo)
        val collector = launch(mainDispatcher) { vm.uiState.collect {} }

        try {
            driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver.emitAuthState(AuthorizationStateWaitPhoneNumber())

            vm.selectCountry(CountryCodeCatalog.defaultCountry)
            vm.updatePhone("01711223344")
            vm.onNextClicked()
            assertEquals("+8801711223344", driver.submittedPhone)

            driver.emitAuthState(
                AuthorizationStateWaitCode(
                    AuthenticationCodeInfo(
                        "+8801711223344",
                        AuthenticationCodeTypeTelegramMessage(5),
                        AuthenticationCodeTypeCall(5),
                        0
                    )
                )
            )
            val waitCode = vm.uiState.value.authState as TdLibAuthState.WaitCode
            assertEquals("Telegram App Message", waitCode.deliveryMethod)
            assertEquals("Phone Call", waitCode.nextDeliveryMethod)
            assertTrue(waitCode.canResend)
            assertEquals(0, waitCode.timeoutSec)
            assertEquals(0, vm.uiState.value.resendCountdownSec)
            assertTrue(waitCode.deliveryInstruction.contains("official Telegram app", ignoreCase = true))
            assertFalse(waitCode.deliveryInstruction.contains("SMS", ignoreCase = true))
            assertFalse(waitCode.isTextCode)

            // Resend calls TDLib and reports actual next delivery method without inventing a 60s wait
            vm.resendCode()
            assertEquals(1, driver.resendCodeCount)
            assertEquals(0, vm.uiState.value.resendCountdownSec)
            assertTrue(vm.uiState.value.feedbackMessage?.contains("Phone Call") == true)

            vm.updateOtp("12345")
            vm.submitOtp()
            assertEquals("12345", driver.submittedCode)

            driver.emitAuthState(AuthorizationStateWaitPassword("cloud-hint", false, false, ""))
            vm.updatePassword("pw-2fa")
            vm.submitPassword()
            assertEquals("pw-2fa", driver.submittedPassword)

            driver.emitAuthState(AuthorizationStateReady())
            assertTrue(vm.uiState.value.authState is TdLibAuthState.Ready)
        } finally {
            collector.cancel()
            repoScope.cancel()
        }
    }

    @Test
    fun `resend is blocked honestly without promising SMS when TDLib returns nextType null`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val repoScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = repoScope,
            accountStore = InMemoryMultiAccountStore(keyProvider)
        )
        val vm = LoginViewModel(repo)
        val collector = launch(mainDispatcher) { vm.uiState.collect {} }

        try {
            driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver.emitAuthState(
                AuthorizationStateWaitCode(
                    AuthenticationCodeInfo(
                        "+8801711223344",
                        AuthenticationCodeTypeFragment("https://fragment.com/login", 6),
                        null,
                        0
                    )
                )
            )
            val waitCode = vm.uiState.value.authState as TdLibAuthState.WaitCode
            assertEquals("Fragment", waitCode.deliveryMethod)
            assertNull(waitCode.nextDeliveryMethod)
            assertFalse(waitCode.canResend)
            assertTrue(waitCode.deliveryInstruction.contains("https://fragment.com/login"))

            vm.resendCode()
            assertEquals(0, driver.resendCodeCount)
            assertTrue(vm.uiState.value.feedbackMessage?.contains("Fragment") == true)
            assertFalse(vm.uiState.value.feedbackMessage?.contains("SMS", ignoreCase = true) == true)

            val resendErr = parseTdLibAuthError("400: CODE_RESEND_NOT_ALLOWED")
            assertFalse(resendErr.userMessage.contains("SMS", ignoreCase = true))
        } finally {
            collector.cancel()
            repoScope.cancel()
        }
    }

    @Test
    fun `all TDLib AuthenticationCodeType variants map accurately without false SMS claims`() {
        val phone = "+880***44"
        assertTrue(
            TdLibDtoMappers.mapCodeDeliveryInstruction(AuthenticationCodeTypeTelegramMessage(5), phone)
                .contains("official Telegram app")
        )
        assertTrue(
            TdLibDtoMappers.mapCodeDeliveryInstruction(AuthenticationCodeTypeSms(6), phone)
                .contains("6-digit code by SMS")
        )
        val smsWord = AuthenticationCodeTypeSmsWord("B")
        assertTrue(TdLibDtoMappers.mapIsTextCode(smsWord))
        assertTrue(TdLibDtoMappers.mapCodeDeliveryInstruction(smsWord, phone).contains("\"B\""))

        val smsPhrase = AuthenticationCodeTypeSmsPhrase("blue")
        assertTrue(TdLibDtoMappers.mapIsTextCode(smsPhrase))
        assertTrue(TdLibDtoMappers.mapCodeDeliveryInstruction(smsPhrase, phone).contains("\"blue\""))

        val call = AuthenticationCodeTypeCall(5)
        assertFalse(TdLibDtoMappers.mapIsTextCode(call))
        assertTrue(TdLibDtoMappers.mapCodeDeliveryInstruction(call, phone).contains("phone call"))

        val flashCall = AuthenticationCodeTypeFlashCall("+1234*")
        assertEquals(0, TdLibDtoMappers.mapCodeLength(flashCall))
        assertTrue(TdLibDtoMappers.mapCodeDeliveryInstruction(flashCall, phone).contains("+1234*"))

        val missedCall = AuthenticationCodeTypeMissedCall("+8801", 4)
        assertEquals(4, TdLibDtoMappers.mapCodeLength(missedCall))
        assertTrue(TdLibDtoMappers.mapCodeDeliveryInstruction(missedCall, phone).contains("+8801"))

        val fragment = AuthenticationCodeTypeFragment("https://fragment.com", 6)
        assertTrue(TdLibDtoMappers.mapCodeDeliveryInstruction(fragment, phone).contains("Fragment"))

        assertTrue(
            TdLibDtoMappers.mapCodeDeliveryInstruction(
                AuthenticationCodeTypeFirebaseAndroid(
                    FirebaseDeviceVerificationParametersPlayIntegrity("nonce", 12345L),
                    6
                ),
                phone
            ).contains("Firebase Android")
        )
        assertTrue(
            TdLibDtoMappers.mapCodeDeliveryInstruction(
                AuthenticationCodeTypeFirebaseIos("receipt", 30, 6),
                phone
            ).contains("Firebase iOS")
        )
    }

    @Test
    fun `SmsWord OTP preserves letters and spaces instead of stripping to digits`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val repoScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = repoScope,
            accountStore = InMemoryMultiAccountStore(keyProvider)
        )
        val vm = LoginViewModel(repo)
        val collector = launch(mainDispatcher) { vm.uiState.collect {} }

        try {
            driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver.emitAuthState(
                AuthorizationStateWaitCode(
                    AuthenticationCodeInfo(
                        "+8801711223344",
                        AuthenticationCodeTypeSmsPhrase("alpha"),
                        null,
                        30
                    )
                )
            )
            val waitCode = vm.uiState.value.authState as TdLibAuthState.WaitCode
            assertTrue(waitCode.isTextCode)
            assertEquals(30, vm.uiState.value.resendCountdownSec)

            vm.updateOtp("alpha bravo")
            assertEquals("alpha bravo", vm.uiState.value.otpInput)
            vm.submitOtp()
            assertEquals("alpha bravo", driver.submittedCode)
        } finally {
            collector.cancel()
            repoScope.cancel()
        }
    }

    @Test
    fun `new account registration maps TermsOfService, handles errors, and completes via registerUser`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val repoScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = repoScope,
            accountStore = InMemoryMultiAccountStore(keyProvider)
        )
        val vm = LoginViewModel(repo)
        val collector = launch(mainDispatcher) { vm.uiState.collect {} }

        try {
            driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver.emitAuthState(AuthorizationStateWaitPhoneNumber())
            vm.updatePhone("01911223344")
            vm.onNextClicked()

            driver.emitAuthState(
                AuthorizationStateWaitCode(
                    AuthenticationCodeInfo("+8801911223344", AuthenticationCodeTypeSms(5), null, 45)
                )
            )
            vm.updateOtp("55443")
            vm.submitOtp()

            driver.emitAuthState(
                AuthorizationStateWaitRegistration(
                    TermsOfService(FormattedText("Official Telegram Terms apply.", emptyArray()), 16, true)
                )
            )
            val waitReg = vm.uiState.value.authState as TdLibAuthState.WaitRegistration
            assertEquals("Official Telegram Terms apply.", waitReg.termsOfServiceText)
            assertEquals(16, waitReg.minUserAge)
            assertTrue(waitReg.showTermsPopup)

            // Blank first name rejected locally
            vm.submitRegistration()
            assertNull(driver.registeredFirstName)

            // Telegram server-side signup restriction error surfaced honestly
            driver.registerUserResultProvider = { _, _ -> tdlFailure(400, "PHONE_NUMBER_APP_SIGNUP_FORBIDDEN") }
            vm.updateFirstName("  Nadia  ")
            vm.updateLastName("  Karim  ")
            vm.submitRegistration()
            assertEquals("Nadia", driver.registeredFirstName)
            assertEquals("Karim", driver.registeredLastName)
            assertEquals(TdLibAuthErrorKind.CREDENTIALS, vm.uiState.value.lastAuthError?.kind)
            assertTrue(vm.uiState.value.feedbackMessage?.contains("official Telegram app", ignoreCase = true) == true)

            // Successful registration transitions to Ready when TDLib emits Ready
            driver.registerUserResultProvider = { _, _ -> tdlSuccess(dev.g000sha256.tdl.dto.Ok()) }
            vm.submitRegistration()
            driver.emitAuthState(AuthorizationStateReady())
            assertTrue(vm.uiState.value.authState is TdLibAuthState.Ready)
        } finally {
            collector.cancel()
            repoScope.cancel()
        }
    }

    @Test
    fun `LoginContent shows honest WaitCode delivery notice and Terms popup for WaitRegistration`() {
        var registerSubmittedCount = 0

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                LoginContent(
                    state = TelegramAuthUiState(
                        authState = TdLibAuthState.WaitRegistration(
                            termsOfServiceText = "By signing up you agree to Telegram Terms.",
                            minUserAge = 16,
                            showTermsPopup = true
                        ),
                        firstNameInput = "Nadia",
                        lastNameInput = "Karim"
                    ),
                    onSubmitRegistration = { registerSubmittedCount++ }
                )
            }
        }

        composeRule.onNodeWithTag("login_reg_min_age").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login_reg_terms").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login_submit_reg_btn").performScrollTo().performClick()

        // Popup must appear before calling registerUser when showTermsPopup == true
        assertEquals(0, registerSubmittedCount)
        composeRule.onNodeWithText("Terms of Service").assertIsDisplayed()
        composeRule.onNodeWithTag("login_reg_terms_accept_btn").performClick()
        assertEquals(1, registerSubmittedCount)
    }

    @Test
    fun `LoginContent WaitCode displays deliveryInstruction and honest no-resend message`() {
        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                LoginContent(
                    state = TelegramAuthUiState(
                        authState = TdLibAuthState.WaitCode(
                            phoneNumberMasked = "+880***44",
                            deliveryMethod = "Telegram App Message",
                            timeoutSec = 0,
                            canResend = false,
                            codeLength = 5,
                            deliveryInstruction = "Telegram sent a 5-digit code as a message inside the official Telegram app for +880***44.",
                            nextDeliveryMethod = null,
                            isTextCode = false
                        )
                    )
                )
            }
        }

        composeRule.onNodeWithTag("login_otp_delivery_info").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login_otp_no_resend_notice").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(
            "Delivered via Telegram App Message. Telegram does not offer another resend option for this login attempt."
        ).performScrollTo().assertIsDisplayed()
    }
}
