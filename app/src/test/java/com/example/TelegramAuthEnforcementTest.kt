package com.example

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.local.RoomTelegramLocalCacheStore
import com.example.core.data.local.TgAccountCacheEntity
import com.example.core.data.local.TgChatCacheEntity
import com.example.core.data.local.TgCacheDao
import com.example.core.data.local.TgMessageCacheEntity
import com.example.core.data.local.TgUserCacheEntity
import com.example.core.model.ChatType
import com.example.core.model.ThemePreference
import com.example.core.security.InMemoryMultiAccountStore
import com.example.core.security.KeystoreCryptoManager
import com.example.core.security.SecureTokenStore
import com.example.navigation.AuthGateDecision
import com.example.navigation.AuthNavigationPolicy
import com.example.navigation.RequireTelegramAuth
import com.example.navigation.SplashRoute
import com.example.navigation.OnboardingRoute
import com.example.navigation.LoginRoute
import com.example.navigation.HomeRoute
import com.example.navigation.ChatsRoute
import com.example.navigation.ContactsRoute
import com.example.navigation.CallsRoute
import com.example.navigation.ProfileRoute
import com.example.navigation.SettingsRoute
import com.example.navigation.PrivacySecurityRoute
import com.example.navigation.StorageRoute
import com.example.navigation.NotificationSettingsRoute
import com.example.navigation.ChatDetailRoute
import com.example.navigation.UploadManagerRoute
import com.example.navigation.TelegramAuthRoute
import com.example.navigation.ArchitectureRoute
import com.example.navigation.CloudSyncRoute
import com.example.navigation.VideoPlayerRoute
import com.example.tdlib.CountryCodeCatalog
import com.example.tdlib.TdLibAuthErrorKind
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TelegramAccountSummary
import com.example.tdlib.TelegramRepository
import com.example.ui.auth.LoginContent
import com.example.ui.auth.LoginScreen
import com.example.ui.auth.LoginViewModel
import com.example.ui.auth.TelegramAuthUiState
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.onboarding.OnboardingViewModel
import com.example.ui.onboarding.SplashDestination
import com.example.ui.onboarding.SplashViewModel
import com.example.ui.onboarding.resolveSplashDestination
import com.example.ui.theme.BlackMessengerTheme
import dev.g000sha256.tdl.dto.AuthenticationCodeInfo
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeTelegramMessage
import dev.g000sha256.tdl.dto.AuthorizationStateClosed
import dev.g000sha256.tdl.dto.AuthorizationStateClosing
import dev.g000sha256.tdl.dto.AuthorizationStateLoggingOut
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitCode
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPassword
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPhoneNumber
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import dev.g000sha256.tdl.dto.Ok
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.Key
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.Security
import java.security.cert.Certificate
import java.util.Collections
import java.util.Date
import java.util.Enumeration
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@OptIn(ExperimentalCoroutinesApi::class)
class TelegramAuthEnforcementTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val mainDispatcher: TestDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        ensureTestAndroidKeyStoreProvider()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun ensureTestAndroidKeyStoreProvider() {
        if (Security.getProvider("AndroidKeyStore") != null) return
        val provider = object : Provider("AndroidKeyStore", 1.0, "Robolectric Test KeyStore") {
            init {
                put("KeyStore.AndroidKeyStore", TestKeyStoreSpi::class.java.name)
            }
        }
        Security.addProvider(provider)
    }

    class TestKeyStoreSpi : KeyStoreSpi() {
        override fun engineGetKey(alias: String?, password: CharArray?): Key? = null
        override fun engineGetCertificateChain(alias: String?): Array<Certificate>? = null
        override fun engineGetCertificate(alias: String?): Certificate? = null
        override fun engineGetCreationDate(alias: String?): Date? = null
        override fun engineSetKeyEntry(alias: String?, key: Key?, password: CharArray?, chain: Array<out Certificate>?) {}
        override fun engineSetKeyEntry(alias: String?, key: ByteArray?, chain: Array<out Certificate>?) {}
        override fun engineSetCertificateEntry(alias: String?, cert: Certificate?) {}
        override fun engineDeleteEntry(alias: String?) {}
        override fun engineAliases(): Enumeration<String> = Collections.emptyEnumeration()
        override fun engineContainsAlias(alias: String?): Boolean = false
        override fun engineSize(): Int = 0
        override fun engineIsKeyEntry(alias: String?): Boolean = false
        override fun engineIsCertificateEntry(alias: String?): Boolean = false
        override fun engineGetCertificateAlias(cert: Certificate?): String? = null
        override fun engineStore(stream: OutputStream?, password: CharArray?) {}
        override fun engineLoad(stream: InputStream?, password: CharArray?) {}
    }

    private fun createTestTokenStore(scope: CoroutineScope): Pair<SecureTokenStore, File> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dsFile = File(context.cacheDir, "auth_enforce_${UUID.randomUUID()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) { dsFile }
        return SecureTokenStore(dataStore, KeystoreCryptoManager()) to dsFile
    }

    // 1. Fresh installation
    @Test
    fun `fresh installation routes to Onboarding when settled WaitPhoneNumber and UI exposes no skip or demo bypass`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val (tokenStore, dsFile) = createTestTokenStore(scope)
        val driver = FakeTdLibSessionDriver()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            accountStore = InMemoryMultiAccountStore(keyProvider)
        )
        val splashVm = SplashViewModel(tokenStore, repo)
        val collector = launch(mainDispatcher) { splashVm.destination.collect {} }

        try {
            // While initializing/waiting parameters on fresh install -> Pending
            assertEquals(SplashDestination.Pending, splashVm.destination.value)
            driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
            assertEquals(SplashDestination.Pending, splashVm.destination.value)

            // Settled unauthenticated on fresh install -> Onboarding (NOT Home)
            driver.emitAuthState(AuthorizationStateWaitPhoneNumber())
            assertEquals(SplashDestination.Onboarding, splashVm.destination.value)

            val onboardingVm = OnboardingViewModel(tokenStore)
            val authVm = LoginViewModel(repo)
            var startedSignIn = false
            var finishedCount = 0

            composeRule.setContent {
                BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                    OnboardingScreen(
                        onFinished = { finishedCount++ },
                        onStartMessaging = { startedSignIn = true },
                        viewModel = onboardingVm,
                        authViewModel = authVm
                    )
                }
            }

            composeRule.waitForIdle()
            composeRule.onAllNodesWithTag("onboarding_skip_btn").assertCountEquals(0)
            composeRule.onAllNodesWithText("Explore Later").assertCountEquals(0)
            composeRule.onAllNodesWithText("Guest", substring = true, ignoreCase = true).assertCountEquals(0)
            composeRule.onAllNodesWithText("Demo", substring = true, ignoreCase = true).assertCountEquals(0)
            composeRule.onAllNodesWithText("Skip", substring = true, ignoreCase = true).assertCountEquals(0)
            composeRule.onAllNodesWithText("Permissions →").assertCountEquals(0)

            composeRule.onNodeWithTag("onboarding_start_messaging_btn").assertIsDisplayed().performClick()
            assertTrue(startedSignIn)
            assertEquals(0, finishedCount)
        } finally {
            collector.cancel()
            scope.cancel()
            dsFile.delete()
        }
    }

    // 2. Unauthorized launch
    @Test
    fun `unauthorized launch with onboarding already completed routes to Login and never Home`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val (tokenStore, dsFile) = createTestTokenStore(scope)
        tokenStore.setOnboardingCompleted(true)
        val driver = FakeTdLibSessionDriver()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            accountStore = InMemoryMultiAccountStore(keyProvider)
        )
        val splashVm = SplashViewModel(tokenStore, repo)
        val collector = launch(mainDispatcher) { splashVm.destination.collect {} }

        try {
            driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver.emitAuthState(AuthorizationStateWaitPhoneNumber())
            assertEquals(SplashDestination.Login, splashVm.destination.value)
        } finally {
            collector.cancel()
            scope.cancel()
            dsFile.delete()
        }
    }

    // 3. Authorization in progress -> loading state
    @Test
    fun `authorization in progress keeps SplashDestination Pending and RequireTelegramAuth shows loading blocker`() {
        val inProgressStates = listOf(
            TdLibAuthState.Uninitialized,
            TdLibAuthState.WaitTdlibParameters,
            TdLibAuthState.LoggingOut,
            TdLibAuthState.Closing
        )
        for (st in inProgressStates) {
            assertEquals(SplashDestination.Pending, resolveSplashDestination(onboardingCompleted = true, authState = st))
            assertEquals(SplashDestination.Pending, resolveSplashDestination(onboardingCompleted = false, authState = st))
            assertEquals(AuthGateDecision.SHOW_LOADING, AuthNavigationPolicy.evaluateProtectedRoute(st))
        }

        // Timed out waiting on TDLib -> falls back to Login (when onboarded) or Onboarding, NEVER Home
        assertEquals(
            SplashDestination.Login,
            resolveSplashDestination(onboardingCompleted = true, authState = TdLibAuthState.WaitTdlibParameters, timedOutWaitingTdLib = true)
        )

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                RequireTelegramAuth(authState = TdLibAuthState.WaitTdlibParameters) {
                    Text("PROTECTED_HOME_CONTENT")
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_gate_loading").assertIsDisplayed()
        composeRule.onAllNodesWithText("PROTECTED_HOME_CONTENT").assertCountEquals(0)
    }

    // 4. Correct OTP
    @Test
    fun `correct OTP authenticates TDLib to Ready and clears OTP input from memory`() = runTest {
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
                    AuthenticationCodeInfo("+8801711223344", AuthenticationCodeTypeTelegramMessage(5), null, 60)
                )
            )
            vm.updateOtp("98765")
            assertEquals("98765", vm.uiState.value.otpInput)

            vm.submitOtp()
            assertEquals("98765", driver.submittedCode)
            assertEquals("", vm.uiState.value.otpInput)

            driver.emitAuthState(AuthorizationStateReady())
            assertTrue(vm.uiState.value.authState is TdLibAuthState.Ready)
            assertEquals("", vm.uiState.value.otpInput)
        } finally {
            collector.cancel()
            repoScope.cancel()
        }
    }

    // 5. Incorrect OTP & Expired OTP
    @Test
    fun `incorrect OTP and expired OTP display explicit errors, clear input for retry, and never simulate Ready`() = runTest {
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
                    AuthenticationCodeInfo("+8801711223344", AuthenticationCodeTypeTelegramMessage(5), null, 60)
                )
            )

            // Wrong OTP
            driver.checkAuthCodeResultProvider = { tdlFailure(400, "PHONE_CODE_INVALID") }
            vm.updateOtp("11111")
            vm.submitOtp()
            assertEquals(TdLibAuthErrorKind.INVALID_CODE, vm.uiState.value.lastAuthError?.kind)
            assertTrue(vm.uiState.value.feedbackMessage?.contains("Incorrect Telegram verification code", ignoreCase = true) == true)
            assertEquals("", vm.uiState.value.otpInput)
            assertTrue(vm.uiState.value.authState is TdLibAuthState.WaitCode)

            // Expired OTP
            driver.checkAuthCodeResultProvider = { tdlFailure(400, "PHONE_CODE_EXPIRED") }
            vm.updateOtp("22222")
            vm.submitOtp()
            assertEquals(TdLibAuthErrorKind.EXPIRED_CODE, vm.uiState.value.lastAuthError?.kind)
            assertTrue(vm.uiState.value.feedbackMessage?.contains("expired", ignoreCase = true) == true)
            assertEquals("", vm.uiState.value.otpInput)
            assertTrue(vm.uiState.value.authState is TdLibAuthState.WaitCode)
            assertFalse(vm.uiState.value.authState is TdLibAuthState.Ready)
        } finally {
            collector.cancel()
            repoScope.cancel()
        }
    }

    // 6. 2FA password
    @Test
    fun `two-factor password validates failures, authenticates on success, and never stores secrets on disk or memory`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val (tokenStore, dsFile) = createTestTokenStore(scope)
        val driver = FakeTdLibSessionDriver()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            accountStore = InMemoryMultiAccountStore(keyProvider)
        )
        val vm = LoginViewModel(repo)
        val collector = launch(mainDispatcher) { vm.uiState.collect {} }

        try {
            driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver.emitAuthState(AuthorizationStateWaitPassword("pet-name", true, false, "y***@gmail.com"))

            // Wrong 2FA password
            driver.checkPasswordResultProvider = { tdlFailure(400, "PASSWORD_HASH_INVALID") }
            vm.updatePassword("wrong-secret-999")
            vm.submitPassword()
            assertEquals(TdLibAuthErrorKind.INVALID_PASSWORD, vm.uiState.value.lastAuthError?.kind)
            assertTrue(vm.uiState.value.feedbackMessage?.contains("Incorrect two-step verification password", ignoreCase = true) == true)
            assertEquals("", vm.uiState.value.passwordInput)
            assertTrue(vm.uiState.value.authState is TdLibAuthState.WaitPassword)

            // Correct 2FA password
            driver.checkPasswordResultProvider = { tdlSuccess(Ok()) }
            vm.updatePassword("correct-secret-2fa")
            vm.submitPassword()
            assertEquals("correct-secret-2fa", driver.submittedPassword)
            assertEquals("", vm.uiState.value.passwordInput)

            driver.emitAuthState(AuthorizationStateReady())
            assertTrue(vm.uiState.value.authState is TdLibAuthState.Ready)
            assertEquals("", vm.uiState.value.passwordInput)

            // Verify DataStore file never contains plaintext OTP or 2FA password
            val rawStoreText = if (dsFile.exists()) dsFile.readBytes().toString(Charsets.ISO_8859_1) else ""
            assertFalse(rawStoreText.contains("correct-secret-2fa"))
            assertFalse(rawStoreText.contains("wrong-secret-999"))
            assertNotNull(tokenStore)
        } finally {
            collector.cancel()
            scope.cancel()
            dsFile.delete()
        }
    }

    // 7. Successful authorization
    @Test
    fun `successful TDLib authorization unlocks protected routes and invokes onLoginSuccess`() = runTest {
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
        val loginVm = LoginViewModel(repo)
        var successTransitions = 0
        val authStateFlow = MutableStateFlow<TdLibAuthState>(TdLibAuthState.WaitPhoneNumber)

        try {
            composeRule.setContent {
                BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                    LoginScreen(
                        canNavigateBack = false,
                        onBack = {},
                        onLoginSuccess = { successTransitions++ },
                        viewModel = loginVm
                    )
                    RequireTelegramAuth(authState = authStateFlow.collectAsState().value) {
                        // Only visible once Ready
                    }
                }
            }

            driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver.emitAuthState(AuthorizationStateWaitPhoneNumber())
            composeRule.waitForIdle()
            assertEquals(0, successTransitions)

            driver.emitAuthState(AuthorizationStateReady())
            composeRule.waitForIdle()
            assertEquals(1, successTransitions)
            assertEquals(AuthGateDecision.ALLOW, AuthNavigationPolicy.evaluateProtectedRoute(repo.authState.value))
        } finally {
            repoScope.cancel()
        }
    }

    // 8. App restart with an existing session
    @Test
    fun `app restart with valid TDLib session transitions directly from Pending to Home without re-login`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val (tokenStore, dsFile) = createTestTokenStore(scope)
        tokenStore.setOnboardingCompleted(true)
        val driver = FakeTdLibSessionDriver()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            accountStore = InMemoryMultiAccountStore(keyProvider)
        )
        val splashVm = SplashViewModel(tokenStore, repo)
        val collector = launch(mainDispatcher) { splashVm.destination.collect {} }

        try {
            assertEquals(SplashDestination.Pending, splashVm.destination.value)
            driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
            assertEquals(SplashDestination.Pending, splashVm.destination.value)

            // Valid persisted TDLib session emits Ready directly without asking for phone/OTP
            driver.emitAuthState(AuthorizationStateReady())
            assertEquals(SplashDestination.Home, splashVm.destination.value)
            assertEquals(0, driver.submittedPhone?.length ?: 0)
        } finally {
            collector.cancel()
            scope.cancel()
            dsFile.delete()
        }
    }

    // 9. Logout
    @Test
    fun `logout cleans account session, clears cache, reinitializes to WaitPhoneNumber, and forces Login redirect`() = runTest {
        val fakeDao = InMemorySimpleCacheDao()
        val cacheStore = RoomTelegramLocalCacheStore(fakeDao)
        val driver1 = FakeTdLibSessionDriver().apply {
            chatsById[101L] = TdLibTestFactories.makeChat(101L, "Private Chat", unreadCount = 1)
        }
        val driver2 = FakeTdLibSessionDriver()
        val drivers = ArrayDeque(listOf(driver1, driver2))
        val env = FakeTdLibEnvironmentProvider()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val accountStore = InMemoryMultiAccountStore(keyProvider)
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val repo = TelegramRepository.createForTest(
            environment = env,
            driverFactory = FakeTdLibSessionDriverFactory { drivers.removeFirst() },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            accountStore = accountStore,
            localCacheStore = cacheStore
        )

        try {
            repo.initializeClient()
            driver1.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver1.emitAuthState(AuthorizationStateReady())
            val accountId = repo.activeAccountId.value
            assertTrue(repo.authState.value is TdLibAuthState.Ready)
            assertEquals(1, accountStore.accountsFlow.first().size)

            // Log out -> LoggingOut -> Closing -> Closed
            val logoutResult = repo.logOut()
            assertTrue(logoutResult.isSuccess)
            driver1.emitAuthState(AuthorizationStateLoggingOut())
            assertTrue(repo.authState.value is TdLibAuthState.LoggingOut)
            assertTrue(AuthNavigationPolicy.shouldRedirectProtectedRouteToLogin(false, repo.authState.value))
            assertTrue(repo.chats.value.isEmpty())

            driver1.emitAuthState(AuthorizationStateClosing())
            driver1.emitAuthState(AuthorizationStateClosed())

            // Reinitialized driver starts fresh on WaitPhoneNumber with account/cache cleaned up
            driver2.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver2.emitAuthState(AuthorizationStateWaitPhoneNumber())

            assertTrue(repo.authState.value is TdLibAuthState.WaitPhoneNumber)
            assertTrue(accountStore.accountsFlow.first().isEmpty())
            assertTrue(env.deletedAccountIds.contains(accountId))
            assertTrue(fakeDao.chatsFor(accountId).isEmpty())
            assertTrue(AuthNavigationPolicy.shouldRedirectProtectedRouteToLogin(false, repo.authState.value))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `logout succeeds and cleans up even when TDLib session was already revoked remotely`() = runTest {
        val fakeDao = InMemorySimpleCacheDao()
        val cacheStore = RoomTelegramLocalCacheStore(fakeDao)
        val driver1 = FakeTdLibSessionDriver().apply {
            logOutResultProvider = { tdlFailure(401, "SESSION_REVOKED") }
        }
        val driver2 = FakeTdLibSessionDriver()
        val drivers = ArrayDeque(listOf(driver1, driver2))
        val env = FakeTdLibEnvironmentProvider()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val accountStore = InMemoryMultiAccountStore(keyProvider)
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val repo = TelegramRepository.createForTest(
            environment = env,
            driverFactory = FakeTdLibSessionDriverFactory { drivers.removeFirst() },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            accountStore = accountStore,
            localCacheStore = cacheStore
        )

        try {
            repo.initializeClient()
            driver1.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver1.emitAuthState(AuthorizationStateReady())
            val accountId = repo.activeAccountId.value

            val res = repo.logOut()
            assertTrue(res.isSuccess)
            driver2.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver2.emitAuthState(AuthorizationStateWaitPhoneNumber())

            assertTrue(repo.authState.value is TdLibAuthState.WaitPhoneNumber)
            assertTrue(accountStore.accountsFlow.first().isEmpty())
            assertTrue(env.deletedAccountIds.contains(accountId))
        } finally {
            scope.cancel()
        }
    }

    // 10. Invalid or expired session & blocked protected screens
    @Test
    fun `invalid or expired session wipes preloaded caches, removes stale account, and blocks every protected screen`() = runTest {
        val fakeDao = InMemorySimpleCacheDao()
        val cacheStore = RoomTelegramLocalCacheStore(fakeDao)
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val accountStore = InMemoryMultiAccountStore(keyProvider)
        val acctId = "default"
        accountStore.upsertAccount(
            TelegramAccountSummary(
                accountId = acctId,
                userId = 777L,
                displayName = "Expired User",
                phoneMasked = "+8801700000001",
                isActive = true
            )
        )
        cacheStore.upsertChats(
            acctId,
            listOf(
                com.example.tdlib.TdLibChat(
                    id = 55L,
                    title = "Secret Thread",
                    chatType = ChatType.PRIVATE,
                    subtitle = "Private",
                    lastMessagePreview = "Cached confidential",
                    lastMessageDateSec = 1_700_000_000,
                    unreadCount = 2
                )
            )
        )

        val driver = FakeTdLibSessionDriver()
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            accountStore = accountStore,
            localCacheStore = cacheStore
        )

        try {
            repo.initializeClient()
            driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
            // Telegram invalidates session and requests phone login again
            driver.emitAuthState(AuthorizationStateWaitPhoneNumber())

            assertTrue(repo.authState.value is TdLibAuthState.WaitPhoneNumber)
            assertTrue(repo.chats.value.isEmpty())
            assertTrue(accountStore.accountsFlow.first().isEmpty())
            assertTrue(fakeDao.chatsFor(acctId).isEmpty())

            // Verify every protected route class requires Ready
            val protectedRoutes = listOf(
                HomeRoute::class,
                ChatsRoute::class,
                ContactsRoute::class,
                CallsRoute::class,
                ProfileRoute::class,
                SettingsRoute::class,
                PrivacySecurityRoute::class,
                StorageRoute::class,
                NotificationSettingsRoute::class,
                ChatDetailRoute::class,
                UploadManagerRoute::class,
                TelegramAuthRoute::class,
                ArchitectureRoute::class,
                CloudSyncRoute::class,
                VideoPlayerRoute::class
            )
            for (routeClass in protectedRoutes) {
                assertFalse("Route $routeClass must not be public", AuthNavigationPolicy.isPublicAuthRoute(routeClass))
            }
            val publicRoutes = listOf(SplashRoute::class, OnboardingRoute::class, LoginRoute::class)
            for (routeClass in publicRoutes) {
                assertTrue("Route $routeClass must be public", AuthNavigationPolicy.isPublicAuthRoute(routeClass))
            }

            // Unauthenticated UI guard never renders protected child composables
            composeRule.setContent {
                BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                    RequireTelegramAuth(authState = TdLibAuthState.WaitPhoneNumber) {
                        Text("SECRET_HOME_SCREEN")
                    }
                    LoginContent(
                        state = TelegramAuthUiState(authState = TdLibAuthState.WaitPhoneNumber),
                        canNavigateBack = false
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onAllNodesWithText("SECRET_HOME_SCREEN").assertCountEquals(0)
            composeRule.onAllNodesWithTag("login_back_btn").assertCountEquals(0)
            composeRule.onNodeWithTag("login_brand_emblem").assertIsDisplayed()
            composeRule.onNodeWithTag("login_next_btn").performScrollTo().assertIsDisplayed()
        } finally {
            scope.cancel()
        }
    }

    private class InMemorySimpleCacheDao : TgCacheDao {
        private val accounts = linkedMapOf<String, TgAccountCacheEntity>()
        private val users = linkedMapOf<Pair<String, Long>, TgUserCacheEntity>()
        private val chats = linkedMapOf<Pair<String, Long>, TgChatCacheEntity>()
        private val messages = linkedMapOf<Triple<String, Long, Long>, TgMessageCacheEntity>()
        private val tick = MutableStateFlow(0)

        fun chatsFor(accountId: String): List<TgChatCacheEntity> =
            chats.values.filter { it.accountId == accountId }

        override suspend fun getAccount(accountId: String): TgAccountCacheEntity? = accounts[accountId]
        override fun observeAccounts(): Flow<List<TgAccountCacheEntity>> = tick.map { accounts.values.toList() }
        override suspend fun insertAccountIfMissing(account: TgAccountCacheEntity) {
            if (!accounts.containsKey(account.accountId)) {
                accounts[account.accountId] = account
                tick.value++
            }
        }
        override suspend fun upsertAccount(account: TgAccountCacheEntity) {
            accounts[account.accountId] = account
            tick.value++
        }
        override suspend fun markActiveAccount(activeAccountId: String) {
            accounts.keys.toList().forEach { id ->
                accounts[id] = accounts[id]!!.copy(isActive = id == activeAccountId)
            }
            tick.value++
        }
        override suspend fun deleteAccountCascade(accountId: String) {
            accounts.remove(accountId)
            users.keys.removeAll { it.first == accountId }
            chats.keys.removeAll { it.first == accountId }
            messages.keys.removeAll { it.first == accountId }
            tick.value++
        }
        override fun observeUsers(accountId: String): Flow<List<TgUserCacheEntity>> =
            tick.map { userRows(accountId) }
        override fun observeContacts(accountId: String): Flow<List<TgUserCacheEntity>> =
            tick.map { userRows(accountId).filter { it.isContact } }
        private fun userRows(accountId: String): List<TgUserCacheEntity> =
            users.values.filter { it.accountId == accountId }
        override suspend fun upsertUsers(users: List<TgUserCacheEntity>) {
            users.forEach { this.users[it.accountId to it.userId] = it }
            tick.value++
        }
        override fun observeChats(accountId: String): Flow<List<TgChatCacheEntity>> =
            tick.map { chatsFor(accountId) }
        override suspend fun getChatsSnapshot(accountId: String): List<TgChatCacheEntity> =
            chatsFor(accountId)
        override suspend fun insertChatIfMissing(chat: TgChatCacheEntity) {
            val key = chat.accountId to chat.chatId
            if (!chats.containsKey(key)) {
                chats[key] = chat
                tick.value++
            }
        }
        override suspend fun upsertChats(chats: List<TgChatCacheEntity>) {
            chats.forEach { this.chats[it.accountId to it.chatId] = it }
            tick.value++
        }
        override suspend fun deleteChat(accountId: String, chatId: Long) {
            chats.remove(accountId to chatId)
            messages.keys.removeAll { it.first == accountId && it.second == chatId }
            tick.value++
        }
        override fun observeMessagesForChat(accountId: String, chatId: Long): Flow<List<TgMessageCacheEntity>> =
            tick.map { messages.values.filter { it.accountId == accountId && it.chatId == chatId } }
        override suspend fun getMessagesSnapshot(accountId: String, chatId: Long): List<TgMessageCacheEntity> =
            messages.values.filter { it.accountId == accountId && it.chatId == chatId }
        override suspend fun searchMessagesInChat(
            accountId: String,
            chatId: Long,
            query: String,
            limit: Int
        ): List<TgMessageCacheEntity> = messages.values
            .filter { it.accountId == accountId && it.chatId == chatId && it.textBody.contains(query, ignoreCase = true) }
            .take(limit)
        override suspend fun searchMessagesAcrossChats(
            accountId: String,
            query: String,
            limit: Int
        ): List<TgMessageCacheEntity> = messages.values
            .filter { it.accountId == accountId && it.textBody.contains(query, ignoreCase = true) }
            .sortedByDescending { it.dateSec }
            .take(limit)
        override suspend fun upsertMessages(messages: List<TgMessageCacheEntity>) {
            messages.forEach { this.messages[Triple(it.accountId, it.chatId, it.messageId)] = it }
            tick.value++
        }
        override suspend fun deleteMessages(accountId: String, chatId: Long, messageIds: List<Long>) {
            messageIds.forEach { messages.remove(Triple(accountId, chatId, it)) }
            tick.value++
        }
    }
}
