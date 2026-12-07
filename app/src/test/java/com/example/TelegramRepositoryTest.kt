package com.example

import com.example.core.model.AttachmentKind
import com.example.core.model.ChatType
import com.example.tdlib.StagedTdLibMedia
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TdLibMessageSendState
import com.example.tdlib.TdLibPrivacyKey
import com.example.tdlib.TdLibPrivacyRuleLevel
import com.example.tdlib.TdLibTransferDirection
import com.example.tdlib.TelegramRepository
import dev.g000sha256.tdl.dto.Animation
import dev.g000sha256.tdl.dto.AuthenticationCodeInfo
import dev.g000sha256.tdl.dto.AuthenticationCodeTypeSms
import dev.g000sha256.tdl.dto.AuthorizationStateClosed
import dev.g000sha256.tdl.dto.AuthorizationStateLoggingOut
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitCode
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPassword
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPhoneNumber
import dev.g000sha256.tdl.dto.AuthorizationStateWaitRegistration
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import dev.g000sha256.tdl.dto.ConnectionStateReady
import dev.g000sha256.tdl.dto.ConnectionStateWaitingForNetwork
import dev.g000sha256.tdl.dto.FileTypeDocument
import dev.g000sha256.tdl.dto.FormattedText
import dev.g000sha256.tdl.dto.MessageAnimation
import dev.g000sha256.tdl.dto.MessagePhoto
import dev.g000sha256.tdl.dto.MessageSendingStatePending
import dev.g000sha256.tdl.dto.Photo
import dev.g000sha256.tdl.dto.PhotoSize
import dev.g000sha256.tdl.dto.TermsOfService
import dev.g000sha256.tdl.dto.Thumbnail
import dev.g000sha256.tdl.dto.ThumbnailFormatJpeg
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TelegramRepositoryTest {

    @Test
    fun `missing api credentials or native binary enters EnvironmentIncomplete and never fakes Ready`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val env = FakeTdLibEnvironmentProvider(apiId = 0, apiHash = "REPLACE_WITH_TELEGRAM_API_HASH", nativeLoaded = false)
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = env,
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = FakeTdLibEncryptionKeyProvider(),
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope
        )

        repo.initializeClient()

        val state = repo.authState.value as TdLibAuthState.EnvironmentIncomplete
        assertFalse(state.hasApiId)
        assertFalse(state.hasApiHash)
        assertFalse(state.hasNativeTdJni)
        assertTrue(state.detail.contains("TELEGRAM_API_ID"))
        scope.cancel()
    }

    @Test
    fun `full TDLib auth lifecycle passes Keystore key, supports OTP 2FA registration, and restarts cleanly on logout`() = runTest {
        val drivers = mutableListOf<FakeTdLibSessionDriver>()
        val env = FakeTdLibEnvironmentProvider()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val factory = FakeTdLibSessionDriverFactory { FakeTdLibSessionDriver().also { drivers += it } }
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(env, factory, keyProvider, FakeTelegramMediaStaging(), scope)

        repo.initializeClient()
        val d1 = drivers.first()
        assertEquals(1, d1.logVerbosityLevel)

        d1.emitAuthState(AuthorizationStateWaitTdlibParameters())
        assertArrayEquals(keyProvider.fixedKey, d1.capturedDbKey)
        assertEquals(env.apiId, d1.capturedApiId)
        assertEquals(env.apiHash, d1.capturedApiHash)

        d1.emitAuthState(AuthorizationStateWaitPhoneNumber())
        assertEquals(TdLibAuthState.WaitPhoneNumber, repo.authState.value)

        assertTrue(repo.submitPhoneNumber("+8801700000001").isSuccess)
        assertEquals("+8801700000001", d1.submittedPhone)

        d1.emitAuthState(
            AuthorizationStateWaitCode(
                AuthenticationCodeInfo("+8801700000001", AuthenticationCodeTypeSms(5), null, 60)
            )
        )
        val waitCode = repo.authState.value as TdLibAuthState.WaitCode
        assertEquals("SMS", waitCode.deliveryMethod)
        assertEquals(60, waitCode.timeoutSec)

        assertTrue(repo.submitAuthenticationCode("12345").isSuccess)
        assertEquals("12345", d1.submittedCode)

        d1.emitAuthState(AuthorizationStateWaitRegistration(TermsOfService(FormattedText("Telegram ToS", emptyArray()), 13, true)))
        val waitReg = repo.authState.value as TdLibAuthState.WaitRegistration
        assertEquals("Telegram ToS", waitReg.termsOfServiceText)
        assertTrue(repo.registerUser("Yeasin", "Ali").isSuccess)
        assertEquals("Yeasin", d1.registeredFirstName)

        d1.emitAuthState(AuthorizationStateWaitPassword("pet-name", hasRecoveryEmailAddress = true, hasPassportData = false, recoveryEmailAddressPattern = "y***@xyz.com"))
        val waitPw = repo.authState.value as TdLibAuthState.WaitPassword
        assertEquals("pet-name", waitPw.hint)
        assertTrue(repo.submitTwoFactorPassword("super-secret").isSuccess)
        assertEquals("super-secret", d1.submittedPassword)

        d1.emitAuthState(AuthorizationStateReady())
        val ready = repo.authState.value as TdLibAuthState.Ready
        assertEquals("Yeasin Ali", ready.userDisplayName)
        assertEquals("yeasin_tg", ready.username)

        assertTrue(repo.logOut().isSuccess)
        assertEquals(1, d1.logOutCount)
        d1.emitAuthState(AuthorizationStateLoggingOut())
        assertEquals(TdLibAuthState.LoggingOut, repo.authState.value)

        d1.emitAuthState(AuthorizationStateClosed())
        assertEquals(2, factory.createCount)
        scope.cancel()
    }

    @Test
    fun `chats, pagination, send, reply, forward, and read receipts reflect real TDLib updates`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val peer = TdLibTestFactories.makeUser(2002L, "Rafi", "Hasan", "rafi_h")
        driver.usersById[peer.id] = peer
        driver.contactsUserIds = longArrayOf(peer.id)

        val chat = TdLibTestFactories.makeChat(5001L, "Rafi Hasan", privateUserId = peer.id)
        val targetChat = TdLibTestFactories.makeChat(5002L, "Engineering Group", privateUserId = peer.id)
        driver.chatsById[chat.id] = chat
        driver.chatsById[targetChat.id] = targetChat

        val recentMsg = TdLibTestFactories.makeMessage(200L, chat.id, peer.id, isOutgoing = false, text = "Latest message")
        val olderMsg = TdLibTestFactories.makeMessage(100L, chat.id, peer.id, isOutgoing = false, text = "Older history page")
        driver.historyByChatAndFromId[chat.id to 0L] = listOf(recentMsg)
        driver.historyByChatAndFromId[chat.id to 200L] = listOf(olderMsg)

        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            FakeTdLibEnvironmentProvider(),
            FakeTdLibSessionDriverFactory { driver },
            FakeTdLibEncryptionKeyProvider(),
            FakeTelegramMediaStaging(),
            scope
        )
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver.emitAuthState(AuthorizationStateReady())
        driver.emitConnectionState(ConnectionStateReady())

        assertEquals(TdLibConnectionState.READY, repo.connectionState.value)
        assertEquals(2, repo.chats.value.size)
        assertEquals(1, repo.contacts.value.size)

        assertTrue(repo.openChat(chat.id).isSuccess)
        assertEquals(listOf(200L), repo.messagesByChat.value[chat.id]?.map { it.id })

        assertTrue(repo.loadChatHistory(chat.id, fromMessageId = 200L, limit = 30).isSuccess)
        assertEquals(listOf(100L, 200L), repo.messagesByChat.value[chat.id]?.map { it.id })

        driver.nextSentMessageProvider = { cid, _, _ ->
            tdlSuccess(
                TdLibTestFactories.makeMessage(
                    id = 300L,
                    chatId = cid,
                    senderUserId = driver.meUser.id,
                    isOutgoing = true,
                    text = "Reply text",
                    sendingState = MessageSendingStatePending(0)
                )
            )
        }
        assertTrue(repo.sendTextMessage(chat.id, "Reply text", replyToMessageId = 200L).isSuccess)
        assertEquals(200L, driver.sentPayloads.single().second)
        assertEquals(TdLibMessageSendState.SENDING, repo.messagesByChat.value[chat.id]?.last()?.sendState)

        val confirmedMsg = TdLibTestFactories.makeMessage(id = 301L, chatId = chat.id, senderUserId = driver.meUser.id, isOutgoing = true, text = "Reply text")
        driver.emitSendSucceeded(oldMessageId = 300L, message = confirmedMsg)
        driver.emitReadOutbox(chat.id, lastReadOutboxId = 301L)

        val stored = repo.messagesByChat.value[chat.id]?.last()
        assertEquals(301L, stored?.id)
        assertEquals(TdLibMessageSendState.SENT, stored?.sendState)
        assertTrue(stored?.isReadByPeer == true)

        assertTrue(repo.forwardMessages(targetChat.id, chat.id, longArrayOf(301L)).isSuccess)
        val forwardedMsg = repo.messagesByChat.value[targetChat.id]?.single()
        assertEquals("Yeasin Ali", forwardedMsg?.forwardFromLabel)
        scope.cancel()
    }

    @Test
    fun `real UpdateFile tracks upload and download progress, blocks duplicates, cancels cleanly, and reflects network loss`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val staging = FakeTelegramMediaStaging()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            FakeTdLibEnvironmentProvider(),
            FakeTdLibSessionDriverFactory { driver },
            FakeTdLibEncryptionKeyProvider(),
            staging,
            scope
        )
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver.emitAuthState(AuthorizationStateReady())

        val staged = StagedTdLibMedia(
            localPath = "/tmp/staged_spec.pdf",
            fileName = "spec.pdf",
            mimeType = "application/pdf",
            sizeBytes = 10_000L,
            kind = AttachmentKind.DOCUMENT,
            tdFileType = FileTypeDocument(),
            isTemporaryCopy = true
        )

        val msgFile = TdLibTestFactories.makeFile(id = 55, size = 10_000L, isUploadingActive = true, uploadedSize = 1_000L)
        driver.nextSentMessageProvider = { cid, _, _ ->
            tdlSuccess(TdLibTestFactories.makeDocumentMessage(990L, cid, driver.meUser.id, true, msgFile, "spec.pdf", MessageSendingStatePending(0)))
        }

        val firstRes = repo.sendPreparedMedia(chatId = 5001L, sourceKey = "content://docs/spec.pdf", staged = staged)
        assertTrue(firstRes.isSuccess)

        val dupRes = repo.sendPreparedMedia(chatId = 5001L, sourceKey = "content://docs/spec.pdf", staged = staged)
        assertTrue(dupRes.isFailure)

        driver.emitFile(TdLibTestFactories.makeFile(id = 55, size = 10_000L, isUploadingActive = true, uploadedSize = 6_000L))
        assertEquals(6_000L, repo.fileTransfers.value.first { it.fileId == 55 }.transferredBytes)

        driver.emitFile(TdLibTestFactories.makeFile(id = 55, size = 10_000L, isUploadingActive = false, isUploadingCompleted = true, uploadedSize = 10_000L))
        val completed = repo.fileTransfers.value.first { it.fileId == 55 }
        assertTrue(completed.isCompleted)
        assertFalse(completed.isActive)
        assertTrue(staging.cleanedPaths.contains("/tmp/staged_spec.pdf"))

        driver.emitConnectionState(ConnectionStateWaitingForNetwork())
        assertEquals(TdLibConnectionState.WAITING_FOR_NETWORK, repo.connectionState.value)

        assertTrue(repo.downloadMediaFile(88, 5001L, "manual.pdf", "application/pdf").isSuccess)
        assertTrue(repo.cancelTransfer(88, TdLibTransferDirection.DOWNLOAD).isSuccess)
        assertEquals(listOf(88), driver.cancelledDownloadIds)
        assertTrue(repo.fileTransfers.value.first { it.fileId == 88 }.isCancelled)
        scope.cancel()
    }

    @Test
    fun `edit, delete, react, archive, secret chat, privacy, sessions, storage, and blocking delegate cleanly`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val peer = TdLibTestFactories.makeUser(3003L, "Sara", "Ahmed", "sara_sec")
        driver.usersById[peer.id] = peer
        val chat = TdLibTestFactories.makeChat(6001L, "Sara Ahmed", privateUserId = peer.id)
        driver.chatsById[chat.id] = chat
        val msg = TdLibTestFactories.makeMessage(401L, chat.id, driver.meUser.id, isOutgoing = true, text = "Draft")
        driver.historyByChatAndFromId[chat.id to 0L] = listOf(msg)

        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            FakeTdLibEnvironmentProvider(),
            FakeTdLibSessionDriverFactory { driver },
            FakeTdLibEncryptionKeyProvider(),
            FakeTelegramMediaStaging(),
            scope
        )
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver.emitAuthState(AuthorizationStateReady())
        repo.openChat(chat.id)

        assertTrue(repo.editMessageText(chat.id, 401L, "Edited draft").isSuccess)
        assertEquals("Edited draft", repo.messagesByChat.value[chat.id]?.single()?.text)

        assertTrue(repo.toggleReaction(chat.id, 401L, "🔥", alreadyChosen = false).isSuccess)
        assertEquals(Triple(chat.id, 401L, "🔥"), driver.reactionAdditions.single())

        assertTrue(repo.pinMessage(chat.id, 401L).isSuccess)
        assertEquals(chat.id to 401L, driver.pinnedCalls.single())

        assertTrue(repo.deleteMessages(chat.id, longArrayOf(401L)).isSuccess)
        assertTrue(repo.messagesByChat.value[chat.id].isNullOrEmpty())

        assertTrue(repo.setChatArchived(chat.id, archived = true).isSuccess)
        assertTrue(repo.chats.value.first { it.id == chat.id }.isArchived)

        val secretRes = repo.createSecretChat(peer.id)
        assertTrue(secretRes.isSuccess)
        assertTrue(secretRes.getOrThrow().isSecret)

        assertTrue(repo.setPrivacyRule(TdLibPrivacyKey.PHONE_NUMBER, TdLibPrivacyRuleLevel.NOBODY).isSuccess)
        val privacyMap = repo.loadPrivacySettings().getOrThrow()
        assertEquals(TdLibPrivacyRuleLevel.NOBODY, privacyMap[TdLibPrivacyKey.PHONE_NUMBER])

        val sessions = repo.loadActiveSessions().getOrThrow()
        assertEquals(2, sessions.size)
        assertTrue(repo.terminateSession(7002L).isSuccess)
        assertEquals(listOf(7002L), driver.terminatedSessionIds)

        val beforeStorage = repo.loadStorageStats().getOrThrow()
        assertTrue(beforeStorage.totalBytes > 4_000_000L)
        val optimized = repo.optimizeStorageCache().getOrThrow()
        assertTrue(optimized.totalBytes < beforeStorage.totalBytes)

        assertTrue(repo.setUserBlocked(peer.id, blocked = true).isSuccess)
        assertEquals(listOf(peer.id), repo.blockedContacts.value.map { it.userId })

        scope.cancel()
    }

    @Test
    fun `saved messages, group & channel creation, unread toggle, leave chat, and photo or GIF updates work via TDLib`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val peer = TdLibTestFactories.makeUser(4004L, "Nadia", "Karim", "nadia_k")
        driver.usersById[peer.id] = peer
        val chat = TdLibTestFactories.makeChat(7001L, "Nadia Karim", privateUserId = peer.id)
        driver.chatsById[chat.id] = chat

        val fullPhotoFile = TdLibTestFactories.makeFile(id = 710, size = 120_000L)
        val thumbPhotoFile = TdLibTestFactories.makeFile(id = 711, size = 4_000L)
        val gifFile = TdLibTestFactories.makeFile(id = 712, size = 250_000L)
        val gifThumbFile = TdLibTestFactories.makeFile(id = 713, size = 8_000L)

        val photoMsg = TdLibTestFactories.makeMessage(
            id = 801L,
            chatId = chat.id,
            senderUserId = peer.id,
            isOutgoing = false,
            content = MessagePhoto(
                photo = Photo(
                    hasStickers = false,
                    minithumbnail = null,
                    sizes = arrayOf(
                        PhotoSize("s", thumbPhotoFile, 160, 120, intArrayOf()),
                        PhotoSize("x", fullPhotoFile, 1280, 960, intArrayOf())
                    )
                ),
                video = null,
                caption = FormattedText("", emptyArray()),
                showCaptionAboveMedia = false,
                hasSpoiler = false,
                isSecret = false
            )
        )
        val gifMsg = TdLibTestFactories.makeMessage(
            id = 802L,
            chatId = chat.id,
            senderUserId = peer.id,
            isOutgoing = false,
            content = MessageAnimation(
                animation = Animation(
                    duration = 4,
                    width = 480,
                    height = 360,
                    fileName = "loop.mp4",
                    mimeType = "video/mp4",
                    hasStickers = false,
                    minithumbnail = null,
                    thumbnail = Thumbnail(ThumbnailFormatJpeg(), 160, 120, gifThumbFile),
                    animation = gifFile
                ),
                caption = FormattedText("Funny loop", emptyArray()),
                showCaptionAboveMedia = false,
                hasSpoiler = false,
                isSecret = false
            )
        )
        driver.historyByChatAndFromId[chat.id to 0L] = listOf(photoMsg, gifMsg)

        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            FakeTdLibEnvironmentProvider(),
            FakeTdLibSessionDriverFactory { driver },
            FakeTdLibEncryptionKeyProvider(),
            FakeTelegramMediaStaging(),
            scope
        )
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver.emitAuthState(AuthorizationStateReady())

        assertTrue(repo.openChat(chat.id).isSuccess)
        val loaded = repo.messagesByChat.value[chat.id].orEmpty()
        assertEquals(2, loaded.size)
        assertEquals(AttachmentKind.IMAGE, loaded[0].media?.kind)
        assertEquals(AttachmentKind.VIDEO, loaded[1].media?.kind)
        assertTrue(loaded[1].media?.isAnimation == true)

        driver.emitFile(
            TdLibTestFactories.makeFile(
                id = 710,
                size = 120_000L,
                localPath = "/tmp/photo_710.jpg",
                isDownloadingCompleted = true,
                downloadedSize = 120_000L
            )
        )
        driver.emitFile(
            TdLibTestFactories.makeFile(
                id = 713,
                size = 8_000L,
                localPath = "/tmp/gif_thumb_713.jpg",
                isDownloadingCompleted = true,
                downloadedSize = 8_000L
            )
        )

        val updated = repo.messagesByChat.value[chat.id].orEmpty()
        assertEquals("/tmp/photo_710.jpg", updated[0].toChatMessage().localFilePath)
        assertEquals("/tmp/gif_thumb_713.jpg", updated[1].toChatMessage().thumbnailLocalPath)

        val saved = repo.openSavedMessages()
        assertTrue(saved.isSuccess)
        assertEquals(driver.meUser.id, saved.getOrThrow().privateUserId)

        val group = repo.createGroupChat("Black Devs")
        assertTrue(group.isSuccess)
        assertEquals(ChatType.GROUP, group.getOrThrow().chatType)

        val channel = repo.createChannel("Black Announcements", "Updates")
        assertTrue(channel.isSuccess)
        assertEquals(ChatType.CHANNEL, channel.getOrThrow().chatType)

        assertTrue(repo.toggleChatMarkedUnread(chat.id, true).isSuccess)
        assertTrue(repo.chats.value.first { it.id == chat.id }.unreadCount >= 1)

        assertTrue(repo.leaveChat(group.getOrThrow().id).isSuccess)
        assertFalse(repo.chats.value.any { it.id == group.getOrThrow().id })
        scope.cancel()
    }

    @Test
    fun `chat upload tracks TDLib file ID migration, send failure cleanup, and revoke-delete cancellation`() = runTest {
        val driver = FakeTdLibSessionDriver()
        val staging = FakeTelegramMediaStaging()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            FakeTdLibEnvironmentProvider(),
            FakeTdLibSessionDriverFactory { driver },
            FakeTdLibEncryptionKeyProvider(),
            staging,
            scope
        )
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver.emitAuthState(AuthorizationStateReady())

        // 1. Upload whose TDLib File.id migrates mid-flight (55 -> 56) before send succeeds
        val staged1 = StagedTdLibMedia(
            localPath = "/tmp/staged_migrate.pdf",
            fileName = "migrate.pdf",
            mimeType = "application/pdf",
            sizeBytes = 10_000L,
            kind = AttachmentKind.DOCUMENT,
            tdFileType = FileTypeDocument(),
            isTemporaryCopy = true
        )
        val initialFile = TdLibTestFactories.makeFile(id = 55, size = 10_000L, isUploadingActive = true, uploadedSize = 1_000L)
        driver.nextSentMessageProvider = { cid, _, _ ->
            tdlSuccess(TdLibTestFactories.makeDocumentMessage(990L, cid, driver.meUser.id, true, initialFile, "migrate.pdf", MessageSendingStatePending(0)))
        }
        assertTrue(repo.sendPreparedMedia(chatId = 5001L, sourceKey = "file:///tmp/staged_migrate.pdf", staged = staged1).isSuccess)

        val migratedFile = TdLibTestFactories.makeFile(id = 56, size = 10_000L, isUploadingActive = true, uploadedSize = 4_000L)
        driver.emitMessageContent(
            chatId = 5001L,
            messageId = 990L,
            newContent = dev.g000sha256.tdl.dto.MessageDocument(
                document = dev.g000sha256.tdl.dto.Document("migrate.pdf", "application/pdf", null, null, migratedFile),
                caption = FormattedText("", emptyArray())
            )
        )
        driver.emitFile(TdLibTestFactories.makeFile(id = 56, size = 10_000L, isUploadingActive = true, uploadedSize = 8_000L))
        assertEquals(8_000L, repo.fileTransfers.value.first { it.fileId == 56 }.transferredBytes)
        assertFalse(repo.fileTransfers.value.any { it.fileId == 55 })

        val confirmedFile = TdLibTestFactories.makeFile(id = 56, size = 10_000L, isUploadingActive = false, isUploadingCompleted = true, uploadedSize = 10_000L)
        driver.emitSendSucceeded(
            oldMessageId = 990L,
            message = TdLibTestFactories.makeDocumentMessage(991L, 5001L, driver.meUser.id, true, confirmedFile, "migrate.pdf", sendingState = null)
        )
        val completed = repo.fileTransfers.value.first { it.fileId == 56 }
        assertTrue(completed.isCompleted)
        assertFalse(completed.isActive)
        assertTrue(staging.cleanedPaths.contains("/tmp/staged_migrate.pdf"))

        // 2. Upload failure via UpdateMessageSendFailed marks transfer failed and cleans staged file
        val staged2 = staged1.copy(localPath = "/tmp/staged_fail.pdf", fileName = "fail.pdf")
        val failFile = TdLibTestFactories.makeFile(id = 60, size = 10_000L, isUploadingActive = true, uploadedSize = 2_000L)
        driver.nextSentMessageProvider = { cid, _, _ ->
            tdlSuccess(TdLibTestFactories.makeDocumentMessage(995L, cid, driver.meUser.id, true, failFile, "fail.pdf", MessageSendingStatePending(0)))
        }
        assertTrue(repo.sendPreparedMedia(chatId = 5001L, sourceKey = "file:///tmp/staged_fail.pdf", staged = staged2).isSuccess)
        driver.emitSendFailed(
            oldMessageId = 995L,
            message = TdLibTestFactories.makeDocumentMessage(995L, 5001L, driver.meUser.id, true, failFile, "fail.pdf"),
            code = 500,
            reason = "NETWORK_ERROR"
        )
        val failed = repo.fileTransfers.value.first { it.fileId == 60 }
        assertEquals("TDLib (500): NETWORK_ERROR", failed.errorMessage)
        assertFalse(failed.isCompleted)
        assertFalse(failed.isActive)
        assertTrue(staging.cleanedPaths.contains("/tmp/staged_fail.pdf"))

        // 3. Cancelling active chat upload calls deleteMessages instead of cancelPreliminaryUploadFile
        val staged3 = staged1.copy(localPath = "/tmp/staged_cancel.pdf", fileName = "cancel.pdf")
        val cancelFile = TdLibTestFactories.makeFile(id = 61, size = 10_000L, isUploadingActive = true, uploadedSize = 1_500L)
        driver.nextSentMessageProvider = { cid, _, _ ->
            tdlSuccess(TdLibTestFactories.makeDocumentMessage(996L, cid, driver.meUser.id, true, cancelFile, "cancel.pdf", MessageSendingStatePending(0)))
        }
        assertTrue(repo.sendPreparedMedia(chatId = 5001L, sourceKey = "file:///tmp/staged_cancel.pdf", staged = staged3).isSuccess)
        assertTrue(repo.cancelTransfer(61, TdLibTransferDirection.UPLOAD).isSuccess)
        assertTrue(driver.deletedMessagesCalls.any { it.first == 5001L && it.second == listOf(996L) })
        assertTrue(repo.fileTransfers.value.first { it.fileId == 61 }.isCancelled)
        assertTrue(staging.cleanedPaths.contains("/tmp/staged_cancel.pdf"))

        scope.cancel()
    }
}
