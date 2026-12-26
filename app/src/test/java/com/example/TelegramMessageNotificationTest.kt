package com.example

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.security.InMemoryMultiAccountStore
import com.example.notifications.TelegramMessageNotificationHelper
import com.example.tdlib.MessageNotificationClearEvent
import com.example.tdlib.TelegramIncomingMessageAlert
import com.example.tdlib.TelegramRepository
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class TelegramMessageNotificationTest {

    private fun createRepo(
        scope: CoroutineScope,
        driver: FakeTdLibSessionDriver
    ): TelegramRepository {
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        return TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            accountStore = InMemoryMultiAccountStore(keyProvider)
        )
    }

    private fun sampleAlert(
        accountId: String = "acct_1",
        chatId: Long = 100L,
        messageId: Long = 1L,
        chatTitle: String = "Alice",
        senderName: String = "Alice",
        previewText: String = "Hi there",
        isGroup: Boolean = false,
        isMuted: Boolean = false,
        dateSec: Long = System.currentTimeMillis() / 1000L
    ) = TelegramIncomingMessageAlert(
        accountId = accountId,
        chatId = chatId,
        messageId = messageId,
        chatTitle = chatTitle,
        senderName = senderName,
        previewText = previewText,
        isGroup = isGroup,
        isMuted = isMuted,
        dateSec = dateSec
    )

    @Test
    fun `helper deduplicates alerts and skips muted messages`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val driver = FakeTdLibSessionDriver()
        val repoScope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = createRepo(repoScope, driver)
        val helper = TelegramMessageNotificationHelper(app, repo)

        try {
            assertTrue(helper.shouldPostAlert(sampleAlert(accountId = "a1", chatId = 10L, messageId = 55L)))
            assertFalse(helper.shouldPostAlert(sampleAlert(accountId = "a1", chatId = 10L, messageId = 55L)))
            assertTrue(helper.shouldPostAlert(sampleAlert(accountId = "a2", chatId = 10L, messageId = 55L)))
            assertFalse(helper.shouldPostAlert(sampleAlert(accountId = "a1", chatId = 10L, messageId = 56L, isMuted = true)))
        } finally {
            repoScope.cancel()
        }
    }

    @Test
    fun `helper enforces Android 13 notification permission and posts on messages channel`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowApp = shadowOf(app)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)

        val driver = FakeTdLibSessionDriver()
        val repoScope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = createRepo(repoScope, driver)
        val helper = TelegramMessageNotificationHelper(app, repo)

        try {
            // Permission denied on SDK 36 -> must not post
            shadowApp.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
            val postedDenied = helper.postIncomingMessageNotification(sampleAlert(messageId = 10L))
            assertFalse(postedDenied)
            assertEquals(0, shadowNm.allNotifications.size)

            // Permission granted -> posts notification on MESSAGES_CHANNEL_ID
            shadowApp.grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            val postedGranted = helper.postIncomingMessageNotification(sampleAlert(chatId = 42L, messageId = 11L, previewText = "Ping"))
            assertTrue(postedGranted)
            assertEquals(1, shadowNm.allNotifications.size)
            assertEquals(BlackMessengerApp.MESSAGES_CHANNEL_ID, shadowNm.allNotifications.first().channelId)

            // Clearing chat notification cancels it
            helper.clearChatNotification("acct_1", 42L)
            assertEquals(0, shadowNm.allNotifications.size)

            // clearAllNotifications resets dedup cache as well
            assertTrue(helper.postIncomingMessageNotification(sampleAlert(chatId = 43L, messageId = 12L)))
            helper.clearAllNotifications()
            assertEquals(0, shadowNm.allNotifications.size)
            assertTrue(helper.shouldPostAlert(sampleAlert(chatId = 43L, messageId = 12L)))
        } finally {
            repoScope.cancel()
        }
    }

    @Test
    fun `repository emits live alerts and suppresses outgoing backfill muted and open-chat messages`() = runTest {
        val driver = FakeTdLibSessionDriver().apply {
            meUser = TdLibTestFactories.makeUser(999L, "Me", "User", "me_user", "10000000000")
        }
        val repoScope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = createRepo(repoScope, driver)

        val alerts = mutableListOf<TelegramIncomingMessageAlert>()
        val clears = mutableListOf<MessageNotificationClearEvent>()
        val alertJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            repo.incomingMessageAlerts.collect { alerts += it }
        }
        val clearJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            repo.messageNotificationClearEvents.collect { clears += it }
        }

        try {
            repo.initializeClient()
            driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver.emitAuthState(AuthorizationStateReady())

            val nowSec = (System.currentTimeMillis() / 1000L).toInt()
            val peer = TdLibTestFactories.makeUser(200L, "Alice", "Smith", "alice", "12223334444")
            val activeChat = TdLibTestFactories.makeChat(id = 100L, title = "Alice", privateUserId = 200L, muteFor = 0)
            val mutedChat = TdLibTestFactories.makeChat(id = 200L, title = "Muted", privateUserId = 200L, muteFor = 3600)
            driver.emitUser(peer)
            driver.emitNewChat(activeChat)
            driver.emitNewChat(mutedChat)

            // 1. Live incoming message -> emitted
            driver.emitNewMessage(
                TdLibTestFactories.makeMessage(
                    id = 1L,
                    chatId = 100L,
                    senderUserId = 200L,
                    isOutgoing = false,
                    text = "Hello live",
                    date = nowSec
                )
            )
            assertEquals(1, alerts.size)
            assertEquals(1L, alerts.first().messageId)

            // 2. Outgoing message -> suppressed
            driver.emitNewMessage(
                TdLibTestFactories.makeMessage(
                    id = 2L,
                    chatId = 100L,
                    senderUserId = 999L,
                    isOutgoing = true,
                    text = "My reply",
                    date = nowSec
                )
            )
            assertEquals(1, alerts.size)

            // 3. Old backfill message -> suppressed
            driver.emitNewMessage(
                TdLibTestFactories.makeMessage(
                    id = 3L,
                    chatId = 100L,
                    senderUserId = 200L,
                    isOutgoing = false,
                    text = "Ancient history",
                    date = nowSec - 600
                )
            )
            assertEquals(1, alerts.size)

            // 4. Muted chat -> suppressed
            driver.emitNewMessage(
                TdLibTestFactories.makeMessage(
                    id = 4L,
                    chatId = 200L,
                    senderUserId = 200L,
                    isOutgoing = false,
                    text = "Muted msg",
                    date = nowSec
                )
            )
            assertEquals(1, alerts.size)

            // 5. Open chat -> emits ChatRead clear event and suppresses alerts for that chat
            repo.openChat(100L)
            assertTrue(clears.any { it is MessageNotificationClearEvent.ChatRead && it.chatId == 100L })
            driver.emitNewMessage(
                TdLibTestFactories.makeMessage(
                    id = 5L,
                    chatId = 100L,
                    senderUserId = 200L,
                    isOutgoing = false,
                    text = "While open",
                    date = nowSec
                )
            )
            assertEquals(1, alerts.size)

            // 6. Close chat -> alerts resume
            repo.closeChat(100L)
            driver.emitNewMessage(
                TdLibTestFactories.makeMessage(
                    id = 6L,
                    chatId = 100L,
                    senderUserId = 200L,
                    isOutgoing = false,
                    text = "After closing",
                    date = nowSec
                )
            )
            assertEquals(2, alerts.size)
            assertEquals(6L, alerts.last().messageId)
        } finally {
            alertJob.cancel()
            clearJob.cancel()
            repoScope.cancel()
        }
    }
}
