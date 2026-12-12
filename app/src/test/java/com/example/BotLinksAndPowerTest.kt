package com.example

import com.example.core.model.ChatType
import com.example.core.model.GhostEventKind
import com.example.core.model.InlineButtonKind
import com.example.tdlib.InlineButtonOutcome
import com.example.tdlib.TelegramLinkResolution
import com.example.tdlib.TelegramRepository
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.ButtonStyleDefault
import dev.g000sha256.tdl.dto.CallbackQueryPayloadData
import dev.g000sha256.tdl.dto.FormattedText
import dev.g000sha256.tdl.dto.InlineKeyboardButton
import dev.g000sha256.tdl.dto.InlineKeyboardButtonTypeCallback
import dev.g000sha256.tdl.dto.InlineKeyboardButtonTypeWebApp
import dev.g000sha256.tdl.dto.MessagePoll
import dev.g000sha256.tdl.dto.MessageSchedulingStateSendAtDate
import dev.g000sha256.tdl.dto.MessageText
import dev.g000sha256.tdl.dto.Poll
import dev.g000sha256.tdl.dto.PollOption
import dev.g000sha256.tdl.dto.PollTypeRegular
import dev.g000sha256.tdl.dto.ReplyMarkupInlineKeyboard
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
class BotLinksAndPowerTest {

    private fun createReadyRepo(scope: CoroutineScope): Pair<TelegramRepository, FakeTdLibSessionDriver> {
        val driver = FakeTdLibSessionDriver()
        val env = FakeTdLibEnvironmentProvider()
        val repo = TelegramRepository.createForTest(
            environment = env,
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = FakeTdLibEncryptionKeyProvider(),
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope
        )
        return repo to driver
    }

    @Test
    fun `resolving t me bot start link and @username opens bot chat and runs sendBotStartMessage`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val (repo, driver) = createReadyRepo(scope)
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateReady())

        val botUser = TdLibTestFactories.makeBotUser(id = 777L, firstName = "Helper Bot", username = "my_helper_bot")
        driver.usersById[botUser.id] = botUser
        val botChat = TdLibTestFactories.makeChat(id = 88801L, title = "Helper Bot", privateUserId = botUser.id)
        driver.publicChatsByUsername["my_helper_bot"] = botChat

        val res = repo.resolveAndOpenTelegramLink("https://t.me/my_helper_bot?start=promo99").getOrThrow()
        assertTrue(res is TelegramLinkResolution.OpenChat)
        val open = res as TelegramLinkResolution.OpenChat
        assertEquals("88801", open.chat.id)
        assertEquals(ChatType.BOT, open.chat.chatType)
        assertEquals(1, driver.sendBotStartCalls.size)
        assertEquals(Triple(777L, 88801L, "promo99"), driver.sendBotStartCalls.first())

        val mentionRes = repo.resolveAndOpenTelegramLink("@my_helper_bot").getOrThrow()
        assertTrue(mentionRes is TelegramLinkResolution.OpenChat)
        assertEquals("88801", (mentionRes as TelegramLinkResolution.OpenChat).chat.id)

        val externalRes = repo.resolveAndOpenTelegramLink("https://example.com/docs").getOrThrow()
        assertTrue(externalRes is TelegramLinkResolution.OpenExternalUrl)
        assertEquals("https://example.com/docs", (externalRes as TelegramLinkResolution.OpenExternalUrl).url)
        scope.cancel()
    }

    @Test
    fun `inline keyboard callback, mini app open and close dispatch cleanly through TDLib`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val (repo, driver) = createReadyRepo(scope)
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateReady())

        val botUser = TdLibTestFactories.makeBotUser(id = 505L, firstName = "Shop Bot", username = "shop_bot")
        driver.usersById[botUser.id] = botUser
        val botChat = TdLibTestFactories.makeChat(id = 9901L, title = "Shop Bot", privateUserId = botUser.id)
        driver.chatsById[botChat.id] = botChat

        val payloadBytes = "buy_item_42".encodeToByteArray()
        val markup = ReplyMarkupInlineKeyboard(
            rows = arrayOf(
                arrayOf(
                    InlineKeyboardButton("Confirm Order", 0L, ButtonStyleDefault(), InlineKeyboardButtonTypeCallback(payloadBytes)),
                    InlineKeyboardButton("Open App", 0L, ButtonStyleDefault(), InlineKeyboardButtonTypeWebApp("https://shop.example/app"))
                )
            ),
            forceReply = false
        )
        val msg = TdLibTestFactories.makeMessage(
            id = 3001L,
            chatId = botChat.id,
            senderUserId = botUser.id,
            isOutgoing = false,
            text = "Choose an action:",
            replyMarkup = markup
        )
        driver.historyByChatAndFromId[botChat.id to 0L] = listOf(msg)
        repo.openChat(botChat.id)

        val mapped = repo.messagesByChat.value[botChat.id].orEmpty().single()
        assertEquals(2, mapped.inlineKeyboardRows.first().size)
        val callbackBtn = mapped.inlineKeyboardRows.first()[0]
        val webAppBtn = mapped.inlineKeyboardRows.first()[1]
        assertEquals(InlineButtonKind.CALLBACK, callbackBtn.kind)
        assertEquals(InlineButtonKind.WEB_APP, webAppBtn.kind)

        val cbOutcome = repo.pressInlineButton(botChat.id, msg.id, callbackBtn).getOrThrow()
        assertTrue(cbOutcome is InlineButtonOutcome.Banner)
        assertEquals(1, driver.callbackQueries.size)
        val recordedPayload = driver.callbackQueries.first().third as CallbackQueryPayloadData
        assertArrayEquals(payloadBytes, recordedPayload.data)

        val webOutcome = repo.pressInlineButton(botChat.id, msg.id, webAppBtn).getOrThrow()
        assertTrue(webOutcome is InlineButtonOutcome.OpenWebApp)
        val launch = (webOutcome as InlineButtonOutcome.OpenWebApp).launch
        assertEquals(4242L, launch.launchId)
        assertEquals(1, driver.openedWebApps.size)

        repo.closeBotWebApp(launch.launchId)
        assertEquals(listOf(4242L), driver.closedWebAppIds)
        scope.cancel()
    }

    @Test
    fun `ghost read suppresses viewMessages while anti-delete and edit history capture events`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val (repo, driver) = createReadyRepo(scope)
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateReady())

        val peer = TdLibTestFactories.makeUser(id = 301L, firstName = "Karim", username = "karim_dev")
        driver.usersById[peer.id] = peer
        val chat = TdLibTestFactories.makeChat(id = 4401L, title = "Karim", privateUserId = peer.id)
        driver.chatsById[chat.id] = chat

        val m1 = TdLibTestFactories.makeMessage(id = 101L, chatId = chat.id, senderUserId = peer.id, isOutgoing = false, text = "Secret before edit")
        val m2 = TdLibTestFactories.makeMessage(id = 102L, chatId = chat.id, senderUserId = peer.id, isOutgoing = false, text = "Will be deleted soon")
        driver.historyByChatAndFromId[chat.id to 0L] = listOf(m1, m2)

        repo.setGhostReadEnabled(true)
        repo.openChat(chat.id)
        assertTrue(driver.viewMessagesCalls.isEmpty())

        driver.emitMessageContent(
            chatId = chat.id,
            messageId = m1.id,
            newContent = MessageText(FormattedText("Edited innocuous text", emptyArray()), null, null)
        )
        driver.emitDeleteMessages(chatId = chat.id, messageIds = longArrayOf(m2.id), fromCache = false)

        val events = repo.ghostEventsByChat.value[chat.id].orEmpty()
        assertEquals(2, events.size)
        val delEvent = events.first { it.kind == GhostEventKind.DELETED }
        assertEquals("Will be deleted soon", delEvent.originalText)
        val editEvent = events.first { it.kind == GhostEventKind.EDITED }
        assertEquals("Secret before edit", editEvent.originalText)
        assertEquals("Edited innocuous text", editEvent.updatedText)

        repo.markChatReadNow(chat.id)
        assertEquals(1, driver.viewMessagesCalls.size)
        scope.cancel()
    }

    @Test
    fun `translation, message scheduling, and live poll voting work through TDLib`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val (repo, driver) = createReadyRepo(scope)
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateReady())

        val translated = repo.translateMessageText("Hello world", "bn").getOrThrow()
        assertEquals("[Translated] (bn): Hello world", translated)

        val chat = TdLibTestFactories.makeChat(id = 5501L, title = "Team", privateUserId = 200L)
        driver.chatsById[chat.id] = chat
        repo.sendScheduledTextMessage(chatId = chat.id, text = "Deploy at 9 AM", sendAtEpochSec = 1_800_000_000).getOrThrow()
        assertEquals(1, driver.scheduledPayloads.size)
        val schedState = driver.scheduledPayloads.first().second?.schedulingState as MessageSchedulingStateSendAtDate
        assertEquals(1_800_000_000, schedState.sendDate)

        val poll = Poll(
            id = 999L,
            question = FormattedText("Best language?", emptyArray()),
            options = arrayOf(
                PollOption("0", FormattedText("Kotlin", emptyArray()), null, 3, 75, emptyArray(), false, false, null, 0),
                PollOption("1", FormattedText("Java", emptyArray()), null, 1, 25, emptyArray(), false, false, null, 0)
            ),
            totalVoterCount = 4,
            recentVoterIds = emptyArray(),
            canGetVoters = false,
            canSeeResults = true,
            isAnonymous = true,
            allowsMultipleAnswers = false,
            allowsRevoting = true,
            membersOnly = false,
            countryCodes = emptyArray(),
            optionOrder = intArrayOf(0, 1),
            type = PollTypeRegular(),
            openPeriod = 0,
            closeDate = 0,
            isClosed = false,
            voteRestrictionReason = null
        )
        val pollMsg = TdLibTestFactories.makeMessage(
            id = 601L,
            chatId = chat.id,
            senderUserId = 200L,
            isOutgoing = false,
            content = MessagePoll(poll, FormattedText("", emptyArray()), null, false)
        )
        driver.historyByChatAndFromId[chat.id to 0L] = listOf(pollMsg)
        repo.openChat(chat.id)

        repo.votePoll(chat.id, pollMsg.id, 0).getOrThrow()
        assertEquals(listOf(Triple(chat.id, pollMsg.id, listOf(0))), driver.pollVotes)

        val updatedPoll = Poll(
            id = 999L,
            question = FormattedText("Best language?", emptyArray()),
            options = arrayOf(
                PollOption("0", FormattedText("Kotlin", emptyArray()), null, 4, 80, emptyArray(), true, false, null, 0),
                PollOption("1", FormattedText("Java", emptyArray()), null, 1, 20, emptyArray(), false, false, null, 0)
            ),
            totalVoterCount = 5,
            recentVoterIds = emptyArray(),
            canGetVoters = false,
            canSeeResults = true,
            isAnonymous = true,
            allowsMultipleAnswers = false,
            allowsRevoting = true,
            membersOnly = false,
            countryCodes = emptyArray(),
            optionOrder = intArrayOf(0, 1),
            type = PollTypeRegular(),
            openPeriod = 0,
            closeDate = 0,
            isClosed = false,
            voteRestrictionReason = null
        )
        driver.emitPoll(updatedPoll)
        val refreshedPoll = repo.messagesByChat.value[chat.id].orEmpty().single { it.id == pollMsg.id }.poll!!
        assertEquals(5, refreshedPoll.totalVoterCount)
        assertTrue(refreshedPoll.options[0].isChosen)
        scope.cancel()
    }

    @Test
    fun `TdlCoroutinesSessionDriver uses valid Telegram android platform for WebApp launches`() {
        assertEquals("android", com.example.tdlib.TdlCoroutinesSessionDriver.TELEGRAM_WEB_APP_PLATFORM)
    }
}
