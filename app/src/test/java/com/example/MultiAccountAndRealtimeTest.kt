package com.example

import com.example.core.security.InMemoryMultiAccountStore
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TdLibEnvironmentProvider
import com.example.tdlib.TelegramRepository
import dev.g000sha256.tdl.dto.AuthorizationStateClosed
import dev.g000sha256.tdl.dto.AuthorizationStateLoggingOut
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPhoneNumber
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import dev.g000sha256.tdl.dto.ConnectionStateReady
import dev.g000sha256.tdl.dto.UserStatusOffline
import dev.g000sha256.tdl.dto.UserStatusOnline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MultiAccountAndRealtimeTest {

    @Test
    fun `multiple accounts isolate TDLib directories, switch without logging out, and remove cleanly`() = runTest {
        val driver1 = FakeTdLibSessionDriver().apply {
            meUser = TdLibTestFactories.makeUser(1001L, "Yeasin", "Ali", "yeasin_1", "8801700000001")
            chatsById[11L] = TdLibTestFactories.makeChat(11L, "Account 1 Chat", unreadCount = 3)
        }
        val driver2 = FakeTdLibSessionDriver().apply {
            meUser = TdLibTestFactories.makeUser(2002L, "Yeasin", "Work", "yeasin_2", "8801800000002")
            chatsById[22L] = TdLibTestFactories.makeChat(22L, "Account 2 Chat", unreadCount = 1)
        }
        val driver1Reloaded = FakeTdLibSessionDriver().apply {
            meUser = driver1.meUser
            chatsById[11L] = driver1.chatsById[11L]!!
        }
        val driverQueue = ArrayDeque(listOf(driver1, driver2, driver1Reloaded, FakeTdLibSessionDriver()))

        val env = FakeTdLibEnvironmentProvider()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val accountStore = InMemoryMultiAccountStore(keyProvider)
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = env,
            driverFactory = FakeTdLibSessionDriverFactory { driverQueue.removeFirst() },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            accountStore = accountStore
        )

        // Sign in Account 1
        repo.initializeClient()
        driver1.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver1.emitAuthState(AuthorizationStateReady())

        val account1Id = repo.activeAccountId.value
        assertEquals(TdLibEnvironmentProvider.DEFAULT_ACCOUNT_ID, account1Id)
        assertEquals(1, repo.accounts.value.size)
        assertEquals("Yeasin Ali", repo.accounts.value.first().displayName)
        assertEquals(listOf("Account 1 Chat"), repo.chats.value.map { it.title })

        // Add Account 2
        assertTrue(repo.startAddAccount().isSuccess)
        assertEquals(0, driver1.logOutCount)
        assertTrue(repo.chats.value.isEmpty())

        val account2Id = repo.activeAccountId.value
        assertNotEquals(account1Id, account2Id)

        driver2.emitAuthState(AuthorizationStateWaitTdlibParameters())
        assertNotEquals(driver1.capturedDatabaseDir, driver2.capturedDatabaseDir)
        assertNotEquals(driver1.capturedFilesDir, driver2.capturedFilesDir)

        driver2.emitAuthState(AuthorizationStateReady())
        assertEquals(2, repo.accounts.value.size)
        assertEquals(listOf("Account 2 Chat"), repo.chats.value.map { it.title })
        assertTrue(repo.accounts.value.first { it.accountId == account2Id }.isActive)

        // Switch back to Account 1 without calling logOut on Account 2
        assertTrue(repo.switchAccount(account1Id).isSuccess)
        assertEquals(0, driver2.logOutCount)
        assertEquals(account1Id, repo.activeAccountId.value)

        driver1Reloaded.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver1Reloaded.emitAuthState(AuthorizationStateReady())
        assertEquals(listOf("Account 1 Chat"), repo.chats.value.map { it.title })
        assertEquals(2, repo.accounts.value.size)
        assertTrue(repo.accounts.value.first { it.accountId == account1Id }.isActive)
        assertFalse(repo.accounts.value.first { it.accountId == account2Id }.isActive)

        // Remove active account (Account 1) -> logs out and falls back to Account 2
        assertTrue(repo.removeAccount(account1Id).isSuccess)
        assertEquals(1, driver1Reloaded.logOutCount)
        driver1Reloaded.emitAuthState(AuthorizationStateLoggingOut())
        driver1Reloaded.emitAuthState(AuthorizationStateClosed())

        assertEquals(account2Id, repo.activeAccountId.value)
        assertEquals(1, repo.accounts.value.size)
        assertEquals(account2Id, repo.accounts.value.single().accountId)
        assertTrue(env.deletedAccountIds.contains(account1Id))

        scope.cancel()
    }

    @Test
    fun `canceling incomplete Add Account restores previous signed-in account`() = runTest {
        val driver1 = FakeTdLibSessionDriver()
        val driver2 = FakeTdLibSessionDriver()
        val driver1Restored = FakeTdLibSessionDriver()
        val queue = ArrayDeque(listOf(driver1, driver2, driver1Restored))

        val env = FakeTdLibEnvironmentProvider()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = env,
            driverFactory = FakeTdLibSessionDriverFactory { queue.removeFirst() },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            accountStore = InMemoryMultiAccountStore(keyProvider)
        )

        repo.initializeClient()
        driver1.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver1.emitAuthState(AuthorizationStateReady())
        val firstId = repo.activeAccountId.value

        repo.startAddAccount()
        val pendingId = repo.activeAccountId.value
        driver2.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver2.emitAuthState(AuthorizationStateWaitPhoneNumber())
        assertEquals(TdLibAuthState.WaitPhoneNumber, repo.authState.value)

        repo.cancelPendingAddAccount()
        assertEquals(firstId, repo.activeAccountId.value)
        assertTrue(env.deletedAccountIds.contains(pendingId))

        scope.cancel()
    }

    @Test
    fun `real-time updates propagate chat title edits, uncached chat messages, live user presence, and reconnect sync`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val peer = TdLibTestFactories.makeUser(
            id = 4004L,
            firstName = "Nadia",
            lastName = "Karim",
            username = "nadia_k",
            status = UserStatusOffline(wasOnline = 1_735_000_000)
        )
        driver.usersById[peer.id] = peer
        driver.contactsUserIds = longArrayOf(peer.id)
        val mainChat = TdLibTestFactories.makeChat(7001L, "Initial Group", privateUserId = peer.id)
        driver.chatsById[mainChat.id] = mainChat

        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = FakeTdLibEncryptionKeyProvider(),
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope
        )

        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver.emitAuthState(AuthorizationStateReady())

        assertEquals(1, repo.contacts.value.size)
        assertNotEquals("Online", repo.contacts.value.single().statusLabel)

        // Real-time chat title update
        driver.emitChatTitle(mainChat.id, "Renamed Realtime Group")
        assertEquals("Renamed Realtime Group", repo.chats.value.first { it.id == mainChat.id }.title)

        // Real-time incoming message for an uncached chat fetches and inserts chat immediately
        val uncachedChat = TdLibTestFactories.makeChat(7002L, "Breaking Alert Chat", privateUserId = peer.id)
        driver.chatsById[uncachedChat.id] = uncachedChat
        val incomingMsg = TdLibTestFactories.makeMessage(801L, uncachedChat.id, peer.id, isOutgoing = false, text = "Live ping!")
        driver.emitNewMessage(incomingMsg)

        assertTrue(repo.chats.value.any { it.id == uncachedChat.id && it.title == "Breaking Alert Chat" })
        assertEquals("Live ping!", repo.messagesByChat.value[uncachedChat.id]?.single()?.text)

        // Real-time user online presence update updates contacts without calling loadContacts()
        driver.emitUser(
            TdLibTestFactories.makeUser(
                id = peer.id,
                firstName = "Nadia",
                lastName = "Karim Online",
                username = "nadia_k",
                status = UserStatusOnline(expires = Int.MAX_VALUE)
            )
        )
        val updatedContact = repo.contacts.value.first { it.userId == peer.id }
        assertEquals("Online", updatedContact.statusLabel)
        assertEquals("Nadia Karim Online", updatedContact.displayName)

        // Connection recovery triggers fresh sync
        val lateChat = TdLibTestFactories.makeChat(7003L, "Synced On Reconnect", privateUserId = peer.id)
        driver.chatsById[lateChat.id] = lateChat
        driver.emitConnectionState(ConnectionStateReady())
        assertEquals(TdLibConnectionState.READY, repo.connectionState.value)
        assertTrue(repo.chats.value.any { it.id == lateChat.id })

        scope.cancel()
    }

    @Test
    fun `supports 4 plus unlimited accounts, deduplicates same userId re-login, and restarts pending phone login cleanly`() = runTest {
        val drivers = (1..6).map { idx ->
            val uid = if (idx <= 4) idx * 1000L + idx else 2002L
            FakeTdLibSessionDriver().apply {
                meUser = TdLibTestFactories.makeUser(
                    id = uid,
                    firstName = "User$idx",
                    lastName = "Account",
                    username = "user_$idx",
                    phone = "880170000000$idx"
                )
            }
        }
        val queue = ArrayDeque(drivers + FakeTdLibSessionDriver())
        val env = FakeTdLibEnvironmentProvider()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val accountStore = InMemoryMultiAccountStore(keyProvider)
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = env,
            driverFactory = FakeTdLibSessionDriverFactory { queue.removeFirst() },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            accountStore = accountStore
        )

        // Login Account 1
        repo.initializeClient()
        drivers[0].emitAuthState(AuthorizationStateWaitTdlibParameters())
        drivers[0].emitAuthState(AuthorizationStateReady())
        assertEquals(1, repo.accounts.value.size)

        // Add Accounts 2, 3, and 4 (exceeding any 2-account ceiling)
        for (i in 1..3) {
            assertTrue(repo.startAddAccount().isSuccess)
            drivers[i].emitAuthState(AuthorizationStateWaitTdlibParameters())
            drivers[i].emitAuthState(AuthorizationStateReady())
            assertEquals(i + 1, repo.accounts.value.size)
        }
        assertEquals(4, repo.accounts.value.size)

        // Start Account 5, enter WaitCode, then call restartPendingPhoneLogin() ("Wrong Number?")
        assertTrue(repo.startAddAccount().isSuccess)
        drivers[4].emitAuthState(AuthorizationStateWaitTdlibParameters())
        drivers[4].emitAuthState(
            dev.g000sha256.tdl.dto.AuthorizationStateWaitCode(
                dev.g000sha256.tdl.dto.AuthenticationCodeInfo(
                    "+8801700000099",
                    dev.g000sha256.tdl.dto.AuthenticationCodeTypeSms(5),
                    null,
                    60
                )
            )
        )
        assertTrue(repo.authState.value is TdLibAuthState.WaitCode)

        assertTrue(repo.restartPendingPhoneLogin().isSuccess)
        drivers[5].emitAuthState(AuthorizationStateWaitTdlibParameters())
        drivers[5].emitAuthState(AuthorizationStateWaitPhoneNumber())
        assertEquals(TdLibAuthState.WaitPhoneNumber, repo.authState.value)
        assertEquals(4, repo.accounts.value.size)

        // Re-login with existing userId = 2002L deduplicates slot count cleanly
        drivers[5].emitAuthState(AuthorizationStateReady())
        assertEquals(4, repo.accounts.value.size)
        assertEquals(1, repo.accounts.value.count { it.userId == 2002L })

        scope.cancel()
    }

    @Test
    fun `async avatar UpdateFile downloads populate Ready profilePhotoPath, accounts, chats, and contacts without entering fileTransfers`() = runTest {
        val meSmall = TdLibTestFactories.makeFile(id = 910, size = 4_000L, isDownloadingCompleted = false)
        val peerSmall = TdLibTestFactories.makeFile(id = 911, size = 4_000L, isDownloadingCompleted = false)
        val chatSmall = TdLibTestFactories.makeFile(id = 912, size = 4_000L, isDownloadingCompleted = false)

        val driver = FakeTdLibSessionDriver().apply {
            meUser = TdLibTestFactories.makeUser(
                id = 1001L,
                firstName = "Yeasin",
                lastName = "Ali",
                username = "yeasin_tg",
                profilePhoto = TdLibTestFactories.makeProfilePhoto(1L, meSmall)
            )
            val peer = TdLibTestFactories.makeUser(
                id = 2002L,
                firstName = "Nadia",
                lastName = "Karim",
                username = "nadia_k",
                profilePhoto = TdLibTestFactories.makeProfilePhoto(2L, peerSmall)
            )
            usersById[peer.id] = peer
            contactsUserIds = longArrayOf(peer.id)
            chatsById[7001L] = TdLibTestFactories.makeChat(
                id = 7001L,
                title = "Nadia Karim",
                privateUserId = peer.id,
                photo = TdLibTestFactories.makeChatPhoto(chatSmall)
            )
            downloadFileProvider = { fid ->
                tdlSuccess(TdLibTestFactories.makeFile(id = fid, size = 4_000L, isDownloadingActive = true, isDownloadingCompleted = false))
            }
        }

        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = FakeTdLibEncryptionKeyProvider(),
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope
        )

        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver.emitAuthState(AuthorizationStateReady())

        val initialReady = repo.authState.value as TdLibAuthState.Ready
        assertEquals(null, initialReady.profilePhotoPath)
        assertTrue(driver.downloadedFileIds.containsAll(listOf(910, 911, 912)))
        assertTrue(repo.fileTransfers.value.isEmpty())

        driver.emitFile(
            TdLibTestFactories.makeFile(
                id = 910,
                size = 4_000L,
                localPath = "/tmp/me_avatar_910.jpg",
                isDownloadingCompleted = true,
                downloadedSize = 4_000L
            )
        )
        driver.emitFile(
            TdLibTestFactories.makeFile(
                id = 911,
                size = 4_000L,
                localPath = "/tmp/peer_avatar_911.jpg",
                isDownloadingCompleted = true,
                downloadedSize = 4_000L
            )
        )
        driver.emitFile(
            TdLibTestFactories.makeFile(
                id = 912,
                size = 4_000L,
                localPath = "/tmp/chat_avatar_912.jpg",
                isDownloadingCompleted = true,
                downloadedSize = 4_000L
            )
        )

        val updatedReady = repo.authState.value as TdLibAuthState.Ready
        assertEquals("/tmp/me_avatar_910.jpg", updatedReady.profilePhotoPath)
        assertEquals("/tmp/me_avatar_910.jpg", repo.accounts.value.single().profilePhotoPath)
        assertEquals("/tmp/peer_avatar_911.jpg", repo.contacts.value.single().photoPath)
        assertEquals("/tmp/chat_avatar_912.jpg", repo.chats.value.single().photoPath)
        assertTrue(repo.fileTransfers.value.isEmpty())

        scope.cancel()
    }

    @Test
    fun `canceling unsaved pending account closes active driver before deleting its directories`() = runTest {
        val events = mutableListOf<String>()
        val driver1 = FakeTdLibSessionDriver()
        val driver2 = FakeTdLibSessionDriver().apply { onClose = { events += "close:pending" } }
        val driver1Restored = FakeTdLibSessionDriver()
        val queue = ArrayDeque(listOf(driver1, driver2, driver1Restored))

        val env = FakeTdLibEnvironmentProvider().apply {
            onDeleteAccount = { id -> events += "delete:$id" }
        }
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = env,
            driverFactory = FakeTdLibSessionDriverFactory { queue.removeFirst() },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            accountStore = InMemoryMultiAccountStore(keyProvider)
        )

        repo.initializeClient()
        driver1.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver1.emitAuthState(AuthorizationStateReady())

        repo.startAddAccount()
        val pendingId = repo.activeAccountId.value
        driver2.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver2.emitAuthState(AuthorizationStateWaitPhoneNumber())

        repo.cancelPendingAddAccount()

        assertEquals(listOf("close:pending", "delete:$pendingId"), events)
        assertEquals(1, driver2.closeCount)
        scope.cancel()
    }

    @Test
    fun `failed transient logOut resets removal flags so later AuthorizationStateClosed preserves account`() = runTest {
        val driver = FakeTdLibSessionDriver().apply {
            meUser = TdLibTestFactories.makeUser(1001L, "Yeasin", "Ali", "yeasin_1", "8801700000001")
            logOutResultProvider = { tdlFailure(500, "NETWORK_UNAVAILABLE") }
        }
        val env = FakeTdLibEnvironmentProvider()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = env,
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            accountStore = InMemoryMultiAccountStore(keyProvider)
        )

        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver.emitAuthState(AuthorizationStateReady())
        val accountId = repo.activeAccountId.value

        val logoutResult = repo.logOut()
        assertTrue(logoutResult.isFailure)

        driver.emitAuthState(AuthorizationStateClosed())
        assertFalse(env.deletedAccountIds.contains(accountId))
        assertEquals(1, repo.accounts.value.size)
        assertEquals(0, keyProvider.clearedCount)
        scope.cancel()
    }
}
