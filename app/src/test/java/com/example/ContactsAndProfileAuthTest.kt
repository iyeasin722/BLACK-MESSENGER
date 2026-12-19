package com.example

import com.example.tdlib.TdLibAuthErrorKind
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibDtoMappers
import com.example.tdlib.TelegramRepository
import com.example.tdlib.parseTdLibAuthError
import com.example.ui.auth.LoginViewModel
import dev.g000sha256.tdl.dto.AuthenticationCodeInfo
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeSms
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeTelegramMessage
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitCode
import dev.g000sha256.tdl.dto.AuthorizationStateWaitEmailAddress
import dev.g000sha256.tdl.dto.AuthorizationStateWaitEmailCode
import dev.g000sha256.tdl.dto.Birthdate
import dev.g000sha256.tdl.dto.EmailAddressAuthenticationCodeInfo
import dev.g000sha256.tdl.dto.UserStatusOffline
import dev.g000sha256.tdl.dto.UserStatusOnline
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
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ContactsAndProfileAuthTest {

    private val mainDispatcher: TestDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createRepo(
        driver: FakeTdLibSessionDriver = FakeTdLibSessionDriver(),
        scope: CoroutineScope
    ): Pair<TelegramRepository, FakeTdLibSessionDriver> {
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = FakeTdLibEncryptionKeyProvider(),
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope
        )
        return repo to driver
    }

    @Test
    fun `WaitCode canResend guard prevents TDLib 400 resend error and maps email auth steps`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val repoScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val (repo, _) = createRepo(driver, repoScope)
        val vm = LoginViewModel(repo)
        val collector = launch(mainDispatcher) { vm.uiState.collect {} }

        try {
            repo.initializeClient()

            // WaitCode with nextType == null disables resend cleanly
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
            val waitNoResend = vm.uiState.value.authState as TdLibAuthState.WaitCode
            assertFalse(waitNoResend.canResend)

            vm.resendCode()
            assertEquals(0, driver.resendCodeCount)
            assertTrue(vm.uiState.value.feedbackMessage?.contains("resend", ignoreCase = true) == true)

            // WaitCode with nextType != null allows resend
            driver.emitAuthState(
                AuthorizationStateWaitCode(
                    AuthenticationCodeInfo(
                        "+8801711223344",
                        AuthenticationCodeTypeTelegramMessage(5),
                        AuthenticationCodeTypeSms(5),
                        0
                    )
                )
            )
            val waitCanResend = vm.uiState.value.authState as TdLibAuthState.WaitCode
            assertTrue(waitCanResend.canResend)

            // Email address entry state
            driver.emitAuthState(
                AuthorizationStateWaitEmailAddress(allowAppleId = false, allowGoogleId = true)
            )
            val waitEmail = vm.uiState.value.authState as TdLibAuthState.WaitEmailAddress
            assertFalse(waitEmail.allowAppleId)
            assertTrue(waitEmail.allowGoogleId)

            vm.updateEmail("invalid-email")
            vm.submitEmail()
            assertNull(driver.submittedEmailAddress)
            assertTrue(vm.uiState.value.feedbackMessage?.contains("valid email", ignoreCase = true) == true)

            vm.updateEmail("yeasin@example.com")
            vm.submitEmail()
            assertEquals("yeasin@example.com", driver.submittedEmailAddress)

            // Email code verification state
            driver.emitAuthState(
                AuthorizationStateWaitEmailCode(
                    allowAppleId = false,
                    allowGoogleId = true,
                    codeInfo = EmailAddressAuthenticationCodeInfo("y***@example.com", 6),
                    emailAddressResetState = null
                )
            )
            val waitEmailCode = vm.uiState.value.authState as TdLibAuthState.WaitEmailCode
            assertEquals("y***@example.com", waitEmailCode.emailPattern)
            assertEquals(6, waitEmailCode.length)

            vm.updateEmailCode("654321")
            vm.submitEmailCode()
            assertEquals("654321", driver.submittedEmailCode)
        } finally {
            collector.cancel()
            repoScope.cancel()
        }
    }

    @Test
    fun `parseTdLibAuthError translates TDLib resend and email errors into readable copy`() {
        val resendErr = parseTdLibAuthError("Telegram TDLib (400): Authentication code can't be resend")
        assertEquals(TdLibAuthErrorKind.RATE_LIMIT, resendErr.kind)
        assertTrue(resendErr.userMessage.contains("does not allow resending", ignoreCase = true))

        val emailErr = parseTdLibAuthError("TDLib (400): EMAIL_INVALID")
        assertTrue(emailErr.userMessage.contains("valid email", ignoreCase = true))

        val emailCodeErr = parseTdLibAuthError("TDLib (400): EMAIL_CODE_INVALID")
        assertEquals(TdLibAuthErrorKind.INVALID_CODE, emailCodeErr.kind)
    }

    @Test
    fun `loadPeerProfile, addContact, addContactByPhoneOrUsername, removeContact and block sync state`() = runTest {
        val repoScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val (repo, driver) = createRepo(scope = repoScope)

        try {
            repo.initializeClient()
            driver.emitAuthState(AuthorizationStateReady())

            val stranger = TdLibTestFactories.makeUser(
                id = 401L,
                firstName = "Nadia",
                lastName = "Rahman",
                username = "nadia_tg",
                phone = "8801712345678",
                status = UserStatusOnline(Int.MAX_VALUE)
            )
            // Store initially as non-contact
            driver.usersById[stranger.id] = stranger
            val chat = TdLibTestFactories.makeChat(
                id = 5001L,
                title = "Nadia Rahman",
                privateUserId = stranger.id
            )
            driver.chatsById[chat.id] = chat
            driver.publicChatsByUsername["nadia_tg"] = chat

            // Initial contacts exclude stranger until added
            repo.loadContacts()
            assertFalse(repo.contactUserIds.value.contains(stranger.id))

            // Add via username lookup
            val addedByUsername = repo.addContactByPhoneOrUsername("@nadia_tg", "Nadia", "R.").getOrThrow()
            assertEquals("Nadia R.", addedByUsername?.displayName)
            assertTrue(repo.contactUserIds.value.contains(stranger.id))
            assertTrue(repo.contacts.value.any { it.userId == stranger.id })
            assertEquals(1, driver.addedContactCalls.size)

            // Load peer profile and verify fields
            val profile = repo.loadPeerProfile(stranger.id).getOrThrow()
            assertEquals(stranger.id, profile.userId)
            assertEquals("Nadia R.", profile.displayName)
            assertEquals("nadia_tg", profile.username)
            assertEquals("+8801712345678", profile.phoneNumber)
            assertTrue(profile.isContact)
            assertTrue(profile.isOnline)
            assertFalse(profile.isBlocked)

            // Block peer and confirm profile & blocked flow reflect it
            repo.setUserBlocked(stranger.id, true).getOrThrow()
            assertTrue(repo.blockedUserIdsFlow.value.contains(stranger.id))
            assertTrue(repo.loadPeerProfile(stranger.id).getOrThrow().isBlocked)

            // Unblock peer
            repo.setUserBlocked(stranger.id, false).getOrThrow()
            assertFalse(repo.blockedUserIdsFlow.value.contains(stranger.id))
            assertFalse(repo.loadPeerProfile(stranger.id).getOrThrow().isBlocked)

            // Remove contact and verify contact list + profile update
            repo.removeContact(stranger.id).getOrThrow()
            assertEquals(listOf(stranger.id), driver.removedContactIds)
            assertFalse(repo.contactUserIds.value.contains(stranger.id))
            assertFalse(repo.contacts.value.any { it.userId == stranger.id })
            assertFalse(repo.loadPeerProfile(stranger.id).getOrThrow().isContact)

            // Add by phone import
            val imported = repo.addContactByPhoneOrUsername("+8801811223344", "Karim", "Mia").getOrThrow()
            assertTrue(imported != null)
            assertEquals("Karim Mia", imported?.displayName)
            assertEquals(1, driver.importedContactCalls.size)
            assertTrue(repo.contactUserIds.value.contains(imported!!.userId))
        } finally {
            repoScope.cancel()
        }
    }

    @Test
    fun `formatBirthdate and mapUserStatus format Telegram profile metadata cleanly`() {
        assertEquals("Aug 15, 1998", TdLibDtoMappers.formatBirthdate(Birthdate(15, 8, 1998)))
        assertEquals("Jan 5", TdLibDtoMappers.formatBirthdate(Birthdate(5, 1, 0)))
        assertNull(TdLibDtoMappers.formatBirthdate(null))

        val onlineUser = TdLibTestFactories.makeUser(1L, "Online", status = UserStatusOnline(Int.MAX_VALUE))
        val (onlineLabel, isOnline) = TdLibDtoMappers.mapUserStatus(onlineUser)
        assertEquals("online", onlineLabel)
        assertTrue(isOnline)

        val offlineUser = TdLibTestFactories.makeUser(2L, "Offline", status = UserStatusOffline(1_735_000_000))
        val (offlineLabel, offlineOnline) = TdLibDtoMappers.mapUserStatus(offlineUser)
        assertFalse(offlineOnline)
        assertTrue(offlineLabel.startsWith("last seen "))
    }
}
