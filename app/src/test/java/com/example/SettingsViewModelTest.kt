package com.example

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.local.UploadDao
import com.example.core.data.local.UploadTaskEntity
import com.example.core.security.KeystoreCryptoManager
import com.example.core.security.SecureTokenStore
import com.example.tdlib.CountryCodeCatalog
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TelegramRepository
import com.example.ui.settings.SettingsViewModel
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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
class SettingsViewModelTest {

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
                put("KeyStore.AndroidKeyStore", TestAndroidKeyStoreSpi::class.java.name)
            }
        }
        Security.addProvider(provider)
    }

    class TestAndroidKeyStoreSpi : KeyStoreSpi() {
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

    private class NoOpUploadDao : UploadDao {
        private val uploads = MutableStateFlow<List<UploadTaskEntity>>(emptyList())
        override fun observeAllUploads(): Flow<List<UploadTaskEntity>> = uploads
        override fun observeUploadsForAccount(accountId: String): Flow<List<UploadTaskEntity>> = uploads
        override suspend fun getUploadById(id: String): UploadTaskEntity? = null
        override suspend fun getPendingOrRetryableUploads(): List<UploadTaskEntity> = emptyList()
        override suspend fun upsertUpload(task: UploadTaskEntity) {}
        override suspend fun deleteUpload(id: String) {}
        override suspend fun clearFinishedUploads() {}
        override suspend fun clearFinishedUploadsForAccount(accountId: String) {}
    }

    @Test
    fun `settings viewModel drives official TDLib phone number, OTP, 2FA, and Ready flow`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val dsFile = File(context.cacheDir, "settings_auth_test_${UUID.randomUUID()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) { dsFile }
        val crypto = KeystoreCryptoManager()
        val tokenStore = SecureTokenStore(dataStore, crypto)

        val driver = FakeTdLibSessionDriver()
        val repo = TelegramRepository.createForTest(
            FakeTdLibEnvironmentProvider(),
            FakeTdLibSessionDriverFactory { driver },
            FakeTdLibEncryptionKeyProvider(),
            FakeTelegramMediaStaging(),
            scope
        )

        val vm = SettingsViewModel(
            context = context,
            tokenStore = tokenStore,
            telegramRepository = repo,
            keystoreCryptoManager = crypto,
            uploadDao = NoOpUploadDao()
        )
        val collector = launch(mainDispatcher) { vm.uiState.collect {} }

        try {
            driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver.emitAuthState(AuthorizationStateWaitPhoneNumber())

            // Empty/invalid phone displays validation error without calling TDLib
            vm.updateAuthPhone("")
            vm.submitTelegramPhoneNumber()
            assertNotNull(vm.uiState.value.authErrorMessage)
            assertNull(driver.submittedPhone)

            // Valid phone submits E.164 to TDLib
            vm.selectAuthCountry(CountryCodeCatalog.defaultCountry)
            vm.updateAuthPhone("01711-223344")
            vm.submitTelegramPhoneNumber()
            assertEquals("+8801711223344", driver.submittedPhone)
            assertNull(vm.uiState.value.authErrorMessage)

            // TDLib moves to WaitCode
            driver.emitAuthState(
                AuthorizationStateWaitCode(
                    AuthenticationCodeInfo(
                        "+8801711223344",
                        AuthenticationCodeTypeTelegramMessage(5),
                        null,
                        60
                    )
                )
            )
            assertTrue(vm.uiState.value.tdAuthState is TdLibAuthState.WaitCode)
            assertEquals(60, vm.uiState.value.resendCountdownSec)

            // Edit phone restarts pending login back to phone entry
            vm.editTelegramPhoneNumber()
            driver.emitAuthState(AuthorizationStateWaitPhoneNumber())
            assertTrue(vm.uiState.value.tdAuthState is TdLibAuthState.WaitPhoneNumber)

            // Resend OTP when timeoutSec = 0 (canResend = true)
            vm.updateAuthPhone("01711-223344")
            vm.submitTelegramPhoneNumber()
            driver.emitAuthState(
                AuthorizationStateWaitCode(
                    AuthenticationCodeInfo(
                        "+8801711223344",
                        AuthenticationCodeTypeTelegramMessage(5),
                        null,
                        0
                    )
                )
            )
            // Note: WaitCode with timeoutSec=0 starts default 60s countdown; verify submitOtp works cleanly
            vm.updateAuthOtp("12ab345")
            assertEquals("12345", vm.uiState.value.otpInput)
            vm.submitTelegramOtp()
            assertEquals("12345", driver.submittedCode)
            assertEquals("", vm.uiState.value.otpInput)

            // 2FA password step
            driver.emitAuthState(AuthorizationStateWaitPassword("cloud-hint", false, false, ""))
            assertTrue(vm.uiState.value.tdAuthState is TdLibAuthState.WaitPassword)
            vm.updateAuthPassword("secret-pass")
            vm.submitTelegramTwoFactorPassword()
            assertEquals("secret-pass", driver.submittedPassword)
            assertEquals("", vm.uiState.value.twoFactorPasswordInput)

            // Authenticated Ready state
            driver.emitAuthState(AuthorizationStateReady())
            assertTrue(vm.uiState.value.tdLibConnected)
            assertTrue(vm.uiState.value.tdAuthState is TdLibAuthState.Ready)
        } finally {
            collector.cancel()
            scope.cancel()
            dsFile.delete()
        }
    }
}
