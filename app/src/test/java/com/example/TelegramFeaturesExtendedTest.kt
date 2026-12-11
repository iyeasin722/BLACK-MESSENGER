package com.example

import com.example.tdlib.TelegramRepository
import com.example.tdlib.formatAutoDeleteDuration
import dev.g000sha256.tdl.dto.Animation
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.ChatActionCancel
import dev.g000sha256.tdl.dto.ChatActionRecordingVoiceNote
import dev.g000sha256.tdl.dto.ChatActionTyping
import dev.g000sha256.tdl.dto.ChatFolderIcon
import dev.g000sha256.tdl.dto.ChatFolderInfo
import dev.g000sha256.tdl.dto.ChatFolderName
import dev.g000sha256.tdl.dto.DraftMessage
import dev.g000sha256.tdl.dto.FormattedText
import dev.g000sha256.tdl.dto.InputMessageAnimation
import dev.g000sha256.tdl.dto.InputMessageSticker
import dev.g000sha256.tdl.dto.InputMessageText
import dev.g000sha256.tdl.dto.Sticker
import dev.g000sha256.tdl.dto.StickerFormatWebp
import dev.g000sha256.tdl.dto.StickerFullTypeRegular
import dev.g000sha256.tdl.dto.StickerSet
import dev.g000sha256.tdl.dto.StickerTypeRegular
import dev.g000sha256.tdl.dto.Thumbnail
import dev.g000sha256.tdl.dto.ThumbnailFormatWebp
import dev.g000sha256.tdl.dto.ThumbnailFormatJpeg
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TelegramFeaturesExtendedTest {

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
    fun `typing and recording actions update chat meta and auto clear on message or cancel`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val (repo, driver) = createReadyRepo(scope)
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateReady())

        val peer = TdLibTestFactories.makeUser(id = 201L, firstName = "Tariq")
        driver.usersById[peer.id] = peer
        val chat = TdLibTestFactories.makeChat(id = 3001L, title = "Tariq", privateUserId = peer.id)
        driver.emitNewChat(chat)

        driver.emitChatAction(chat.id, peer.id, ChatActionTyping())
        val typingChat = repo.chats.value.first { it.id == chat.id }
        assertEquals("typing...", typingChat.typingStatusLabel)
        assertEquals("typing...", typingChat.toChatSummary().typingStatusLabel)

        driver.emitChatAction(chat.id, peer.id, ChatActionRecordingVoiceNote())
        assertEquals("recording voice...", repo.chats.value.first { it.id == chat.id }.typingStatusLabel)

        driver.emitChatAction(chat.id, peer.id, ChatActionCancel())
        assertNull(repo.chats.value.first { it.id == chat.id }.typingStatusLabel)

        driver.emitChatAction(chat.id, peer.id, ChatActionTyping())
        assertEquals("typing...", repo.chats.value.first { it.id == chat.id }.typingStatusLabel)
        advanceTimeBy(6_500L)
        assertNull(repo.chats.value.first { it.id == chat.id }.typingStatusLabel)

        repo.sendTypingAction(chat.id)
        repo.sendRecordingVoiceAction(chat.id)
        repo.cancelChatAction(chat.id)
        assertEquals(3, driver.sentChatActions.size)
        assertTrue(driver.sentChatActions[0].second is ChatActionTyping)
        assertTrue(driver.sentChatActions[1].second is ChatActionRecordingVoiceNote)
        assertTrue(driver.sentChatActions[2].second is ChatActionCancel)
        scope.cancel()
    }

    @Test
    fun `cloud message drafts save, update chat summary, and clear cleanly`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val (repo, driver) = createReadyRepo(scope)
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateReady())

        val peer = TdLibTestFactories.makeUser(id = 202L, firstName = "Nadia")
        driver.usersById[peer.id] = peer
        val chat = TdLibTestFactories.makeChat(id = 3002L, title = "Nadia", privateUserId = peer.id)
        driver.emitNewChat(chat)

        repo.saveChatDraft(chat.id, "Half written message", replyToMessageId = 77L).getOrThrow()
        val afterSave = repo.chats.value.first { it.id == chat.id }
        assertEquals("Half written message", afterSave.draftText)
        assertEquals(77L, afterSave.draftReplyToMessageId)
        assertEquals("Half written message", afterSave.toChatSummary().draftText)
        assertTrue(driver.savedDraftsByChat[chat.id] is DraftMessage)

        repo.saveChatDraft(chat.id, "", null).getOrThrow()
        val afterClear = repo.chats.value.first { it.id == chat.id }
        assertNull(afterClear.draftText)
        assertNull(driver.savedDraftsByChat[chat.id])
        scope.cancel()
    }

    @Test
    fun `auto delete timer updates chat state and formats durations accurately`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val (repo, driver) = createReadyRepo(scope)
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateReady())

        val chat = TdLibTestFactories.makeChat(id = 3003L, title = "Ephemeral Chat")
        driver.emitNewChat(chat)

        repo.setChatAutoDeleteTime(chat.id, 86_400).getOrThrow()
        assertEquals(86_400, repo.chats.value.first { it.id == chat.id }.messageAutoDeleteTimeSec)
        assertEquals("24 hours", formatAutoDeleteDuration(86_400))
        assertEquals("7 days", formatAutoDeleteDuration(604_800))
        assertEquals("1 month", formatAutoDeleteDuration(2_592_000))
        assertEquals("Off", formatAutoDeleteDuration(0))

        repo.setChatAutoDeleteTime(chat.id, 0).getOrThrow()
        assertEquals(0, repo.chats.value.first { it.id == chat.id }.messageAutoDeleteTimeSec)
        scope.cancel()
    }

    @Test
    fun `silent send sets disableNotification true via TDLib sendMessageWithOptions`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val (repo, driver) = createReadyRepo(scope)
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateReady())

        val chat = TdLibTestFactories.makeChat(id = 3004L, title = "Quiet Group")
        driver.emitNewChat(chat)

        repo.sendSilentTextMessage(chat.id, "Ping without sound", replyToMessageId = 15L).getOrThrow()
        assertEquals(1, driver.scheduledPayloads.size)
        val (targetChatId, options, content) = driver.scheduledPayloads.first()
        assertEquals(chat.id, targetChatId)
        assertTrue(options?.disableNotification == true)
        assertNull(options?.schedulingState)
        assertEquals("Ping without sound", (content as InputMessageText).text.text)
        scope.cancel()
    }

    @Test
    fun `stickers and saved animations load and send via TDLib`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val (repo, driver) = createReadyRepo(scope)
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateReady())

        val stickerFile = TdLibTestFactories.makeFile(id = 501, size = 4096L, localPath = "/tmp/sticker_501.webp", isDownloadingCompleted = true, downloadedSize = 4096L)
        val stickerThumb = TdLibTestFactories.makeFile(id = 502, size = 1024L, localPath = "/tmp/sticker_thumb_502.webp", isDownloadingCompleted = true, downloadedSize = 1024L)
        val sticker = Sticker(
            id = 900L,
            setId = 800L,
            width = 512,
            height = 512,
            emoji = "🔥",
            format = StickerFormatWebp(),
            fullType = StickerFullTypeRegular(null),
            thumbnail = Thumbnail(ThumbnailFormatWebp(), 128, 128, stickerThumb),
            sticker = stickerFile
        )
        driver.fakeStickerSets[800L] = StickerSet(
            id = 800L,
            title = "Black Pack",
            name = "black_pack",
            thumbnail = null,
            thumbnailOutline = null,
            isOwned = false,
            isInstalled = true,
            isArchived = false,
            isOfficial = true,
            stickerType = StickerTypeRegular(),
            needsRepainting = false,
            isAllowedAsChatEmojiStatus = false,
            isViewed = true,
            stickers = arrayOf(sticker),
            emojis = emptyArray()
        )

        val animFile = TdLibTestFactories.makeFile(id = 601, size = 20_000L, localPath = "/tmp/anim_601.mp4", isDownloadingCompleted = true, downloadedSize = 20_000L)
        val animThumb = TdLibTestFactories.makeFile(id = 602, size = 2_000L, localPath = "/tmp/anim_thumb_602.jpg", isDownloadingCompleted = true, downloadedSize = 2_000L)
        driver.fakeSavedAnimations = listOf(
            Animation(
                duration = 3,
                width = 320,
                height = 240,
                fileName = "wave.mp4",
                mimeType = "video/mp4",
                hasStickers = false,
                minithumbnail = null,
                thumbnail = Thumbnail(ThumbnailFormatJpeg(), 160, 120, animThumb),
                animation = animFile
            )
        )

        repo.loadStickersAndSavedAnimations().getOrThrow()
        assertEquals(1, repo.installedStickerSets.value.size)
        val loadedSticker = repo.installedStickerSets.value.first().stickers.first()
        assertEquals("🔥", loadedSticker.emoji)
        assertEquals("/tmp/sticker_thumb_502.webp", loadedSticker.thumbnailLocalPath)

        assertEquals(1, repo.savedAnimations.value.size)
        val loadedAnim = repo.savedAnimations.value.first()
        assertEquals(3, loadedAnim.durationSec)

        repo.sendSticker(3005L, loadedSticker).getOrThrow()
        repo.sendSavedAnimation(3005L, loadedAnim).getOrThrow()
        assertTrue(driver.sentPayloads.any { it.third is InputMessageSticker })
        assertTrue(driver.sentPayloads.any { it.third is InputMessageAnimation })
        scope.cancel()
    }

    @Test
    fun `cloud chat folders update state and load folder chat memberships`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val (repo, driver) = createReadyRepo(scope)
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateReady())

        val workChat = TdLibTestFactories.makeChat(id = 4001L, title = "Work Team")
        val personalChat = TdLibTestFactories.makeChat(id = 4002L, title = "Family")
        driver.emitNewChat(workChat)
        driver.emitNewChat(personalChat)

        driver.folderChatIds[12] = mutableSetOf(workChat.id)
        driver.emitChatFolders(
            listOf(
                ChatFolderInfo(
                    id = 12,
                    name = ChatFolderName(FormattedText("Work", emptyArray()), false),
                    icon = ChatFolderIcon(""),
                    colorId = 0,
                    isShareable = false,
                    hasMyInviteLinks = false
                )
            )
        )

        assertEquals(1, repo.chatFolders.value.size)
        assertEquals("Work", repo.chatFolders.value.first().title)

        repo.loadFolderChats(12).getOrThrow()
        val chats = repo.chats.value
        assertTrue(12 in chats.first { it.id == workChat.id }.folderIds)
        assertFalse(12 in chats.first { it.id == personalChat.id }.folderIds)
        scope.cancel()
    }

    @Test
    fun `openMainMiniApp never falls back to external t me url when Mini App is unavailable`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val (repo, driver) = createReadyRepo(scope)
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateReady())

        val botUser = TdLibTestFactories.makeBotUser(id = 7101L, firstName = "NoApp Bot", username = "no_app_bot")
        driver.usersById[botUser.id] = botUser
        val botChat = TdLibTestFactories.makeChat(id = 71001L, title = "NoApp Bot", privateUserId = botUser.id)
        driver.chatsById[botChat.id] = botChat
        driver.publicChatsByUsername["no_app_bot"] = botChat

        driver.nextMainWebAppResult = tdlFailure(400, "WEBAPP_NOT_AVAILABLE")
        val failRes = repo.openMainMiniApp(botUserId = botUser.id, chatId = botChat.id, startParam = "ref1", title = "NoApp Bot")
        assertTrue(failRes.isFailure)

        val fallbackLinkRes = repo.resolveAndOpenTelegramLink("https://t.me/no_app_bot?startapp=ref1").getOrThrow()
        assertTrue(fallbackLinkRes is com.example.tdlib.TelegramLinkResolution.OpenChat)
        assertEquals("71001", (fallbackLinkRes as com.example.tdlib.TelegramLinkResolution.OpenChat).chat.id)
        scope.cancel()
    }

    @Test
    fun `resolveAndOpenTelegramLink handles named WebApp, tg user id, phone resolve, and keeps unknown tg links in-app`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val (repo, driver) = createReadyRepo(scope)
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateReady())

        val botUser = TdLibTestFactories.makeBotUser(id = 7201L, firstName = "MyAgeApp", username = "MyAgeApp")
        driver.usersById[botUser.id] = botUser
        val botChat = TdLibTestFactories.makeChat(id = 72001L, title = "MyAgeApp", privateUserId = botUser.id)
        driver.chatsById[botChat.id] = botChat
        driver.publicChatsByUsername["myageapp"] = botChat
        driver.publicChatsByUsername["MyAgeApp"] = botChat

        val namedUrl = "https://t.me/MyAgeApp/calc?startapp=r6733542053"
        driver.internalLinksByUrl[namedUrl] = dev.g000sha256.tdl.dto.InternalLinkTypeWebApp(
            botUsername = "MyAgeApp",
            webAppShortName = "calc",
            startParameter = "r6733542053",
            mode = dev.g000sha256.tdl.dto.WebAppOpenModeFullSize()
        )
        val namedRes = repo.resolveAndOpenTelegramLink(namedUrl).getOrThrow()
        assertTrue(namedRes is com.example.tdlib.TelegramLinkResolution.OpenWebApp)
        assertEquals("https://miniapp.example.com/named", (namedRes as com.example.tdlib.TelegramLinkResolution.OpenWebApp).launch.url)
        assertEquals(listOf(Triple(7201L, "calc", "r6733542053")), driver.requestedWebAppLinks)

        val peerUser = TdLibTestFactories.makeUser(id = 555L, firstName = "Karim", phone = "8801711223344")
        driver.usersById[peerUser.id] = peerUser

        val userIdRes = repo.resolveAndOpenTelegramLink("tg://user?id=555").getOrThrow()
        assertTrue(userIdRes is com.example.tdlib.TelegramLinkResolution.OpenChat)

        val phoneRes = repo.resolveAndOpenTelegramLink("tg://resolve?phone=+8801711223344").getOrThrow()
        assertTrue(phoneRes is com.example.tdlib.TelegramLinkResolution.OpenChat)

        val unknownTgRes = repo.resolveAndOpenTelegramLink("tg://unknown_action?foo=bar").getOrThrow()
        assertTrue(unknownTgRes is com.example.tdlib.TelegramLinkResolution.Notice)

        val unknownDogRes = repo.resolveAndOpenTelegramLink("https://telegram.dog/c/12345/99").getOrThrow()
        assertTrue(unknownDogRes is com.example.tdlib.TelegramLinkResolution.Notice)
        scope.cancel()
    }
}
