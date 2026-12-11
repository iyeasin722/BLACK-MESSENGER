package com.example

import com.example.tdlib.ProfileStoryMediaKind
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibDtoMappers
import com.example.tdlib.TelegramLinkResolution
import com.example.tdlib.TelegramRepository
import dev.g000sha256.tdl.dto.AcceptedGiftTypes
import dev.g000sha256.tdl.dto.AffiliateProgramInfo
import dev.g000sha256.tdl.dto.AffiliateProgramParameters
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.Birthdate
import dev.g000sha256.tdl.dto.BotInfo
import dev.g000sha256.tdl.dto.BotMenuButton
import dev.g000sha256.tdl.dto.BotVerification
import dev.g000sha256.tdl.dto.ChatMemberStatusMember
import dev.g000sha256.tdl.dto.ChatTypeSupergroup
import dev.g000sha256.tdl.dto.FormattedText
import dev.g000sha256.tdl.dto.GiftSettings
import dev.g000sha256.tdl.dto.InternalLinkTypeMainWebApp
import dev.g000sha256.tdl.dto.MessageSenderUser
import dev.g000sha256.tdl.dto.Photo
import dev.g000sha256.tdl.dto.PhotoSize
import dev.g000sha256.tdl.dto.StarAmount
import dev.g000sha256.tdl.dto.Story
import dev.g000sha256.tdl.dto.StoryContentPhoto
import dev.g000sha256.tdl.dto.StoryPrivacySettingsEveryone
import dev.g000sha256.tdl.dto.UserFullInfo
import dev.g000sha256.tdl.dto.WebAppOpenModeFullSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
class ProfilePostsAndMiniAppBotTest {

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

    private fun makeUserFullInfo(
        bio: String = "",
        birthdate: Birthdate? = null,
        botInfo: BotInfo? = null,
        botVerification: BotVerification? = null
    ): UserFullInfo = UserFullInfo(
        personalPhoto = null,
        photo = null,
        publicPhoto = null,
        communityId = 0L,
        blockList = null,
        canBeCalled = true,
        supportsVideoCalls = true,
        hasPrivateCalls = false,
        hasPrivateForwards = false,
        hasRestrictedVoiceAndVideoNoteMessages = false,
        hasPostedToProfileStories = true,
        hasSponsoredMessagesEnabled = false,
        needPhoneNumberPrivacyException = false,
        setChatBackground = false,
        usesUnofficialApp = false,
        bio = FormattedText(bio, emptyArray()),
        birthdate = birthdate,
        personalChatId = 0L,
        giftCount = 0,
        groupInCommonCount = 1,
        incomingPaidMessageStarCount = 0L,
        outgoingPaidMessageStarCount = 0L,
        giftSettings = GiftSettings(false, AcceptedGiftTypes(false, false, false, false, false)),
        botVerification = botVerification,
        mainProfileTab = null,
        firstProfileAudio = null,
        rating = null,
        pendingRating = null,
        pendingRatingDate = 0,
        note = null,
        tonWalletCard = null,
        shareTheme = null,
        businessInfo = null,
        botInfo = botInfo
    )

    private fun makeStory(
        id: Int,
        posterChatId: Long,
        posterUserId: Long,
        isPosted: Boolean,
        caption: String,
        fileId: Int,
        localPath: String = "/tmp/story_$id.jpg"
    ): Story {
        val photoFile = TdLibTestFactories.makeFile(
            id = fileId,
            size = 4096L,
            localPath = localPath,
            isDownloadingCompleted = true,
            downloadedSize = 4096L
        )
        return Story(
            id = id,
            posterChatId = posterChatId,
            posterId = MessageSenderUser(posterUserId),
            date = 1_735_000_000 + id,
            isBeingPosted = false,
            isBeingEdited = false,
            isEdited = false,
            isPostedToChatPage = isPosted,
            isVisibleOnlyForSelf = false,
            canBeAddedToAlbum = true,
            canBeDeleted = true,
            canBeEdited = true,
            canBeForwarded = true,
            canBeReplied = true,
            canSetPrivacySettings = true,
            canToggleIsPostedToChatPage = true,
            canGetStatistics = false,
            canGetInteractions = false,
            hasExpiredViewers = false,
            repostInfo = null,
            interactionInfo = null,
            chosenReactionType = null,
            privacySettings = StoryPrivacySettingsEveryone(longArrayOf()),
            content = StoryContentPhoto(
                Photo(
                    hasStickers = false,
                    minithumbnail = null,
                    sizes = arrayOf(PhotoSize("m", photoFile, 720, 1280, intArrayOf()))
                )
            ),
            areas = emptyArray(),
            caption = FormattedText(caption, emptyArray()),
            music = null,
            albumIds = intArrayOf()
        )
    }

    @Test
    fun `formatBirthdateWithAge handles past birthday, upcoming birthday, and hidden year`() {
        val refNow = Calendar.getInstance().apply {
            set(2026, Calendar.JUNE, 15, 12, 0, 0)
        }

        val pastBirthday = Birthdate(day = 10, month = 3, year = 2000)
        assertEquals("Mar 10, 2000 (26 years old)", TdLibDtoMappers.formatBirthdateWithAge(pastBirthday, refNow))

        val upcomingBirthday = Birthdate(day = 20, month = 11, year = 2000)
        assertEquals("Nov 20, 2000 (25 years old)", TdLibDtoMappers.formatBirthdateWithAge(upcomingBirthday, refNow))

        val hiddenYear = Birthdate(day = 5, month = 8, year = 0)
        assertEquals("Aug 5", TdLibDtoMappers.formatBirthdateWithAge(hiddenYear, refNow))
    }

    @Test
    fun `updateBirthdate and refreshMeProfile populate Ready state without creating synthetic self chat`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val (repo, driver) = createReadyRepo(scope)
        driver.userFullInfoById[driver.meUser.id] = makeUserFullInfo(
            bio = "Android Builder",
            birthdate = Birthdate(day = 14, month = 2, year = 1998)
        )

        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateReady())

        val initialReady = repo.authState.value as? TdLibAuthState.Ready
        assertNotNull(initialReady)
        assertEquals(driver.meUser.id, initialReady!!.userId)
        assertEquals(14, initialReady.birthdate?.day)
        assertEquals(2, initialReady.birthdate?.month)
        assertEquals(1998, initialReady.birthdate?.year)
        assertTrue(initialReady.birthdateLabel?.startsWith("Feb 14, 1998") == true)
        assertFalse(driver.chatsById.values.any { it.id == driver.meUser.id + 100_000L })

        repo.updateBirthdate(day = 1, month = 5, year = 2002).getOrThrow()
        assertEquals(Birthdate(1, 5, 2002), driver.updatedBirthdate)
        val updatedReady = repo.authState.value as TdLibAuthState.Ready
        assertEquals(TdLibAuthState.BirthdateValue(1, 5, 2002), updatedReady.birthdate)
        assertTrue(updatedReady.birthdateLabel?.startsWith("May 1, 2002") == true)

        repo.updateBirthdate(day = 0, month = 0, year = 0).getOrThrow()
        val clearedReady = repo.authState.value as TdLibAuthState.Ready
        assertEquals(null, clearedReady.birthdate)
        assertEquals(null, clearedReady.birthdateLabel)
        scope.cancel()
    }

    @Test
    fun `loadOwnProfilePosts and toggleStoryArchived move stories between posted and archived`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val (repo, driver) = createReadyRepo(scope)
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateReady())

        val selfChatId = 70010L
        driver.chatsById[selfChatId] = TdLibTestFactories.makeChat(
            id = selfChatId,
            title = "Saved",
            privateUserId = driver.meUser.id
        )
        driver.postedStoriesByChat[selfChatId] = mutableListOf(
            makeStory(id = 11, posterChatId = selfChatId, posterUserId = driver.meUser.id, isPosted = true, caption = "Public post", fileId = 801),
            makeStory(id = 12, posterChatId = selfChatId, posterUserId = driver.meUser.id, isPosted = true, caption = "Second post", fileId = 802)
        )
        driver.archivedStoriesByChat[selfChatId] = mutableListOf(
            makeStory(id = 13, posterChatId = selfChatId, posterUserId = driver.meUser.id, isPosted = false, caption = "Old archive", fileId = 803)
        )

        val initial = repo.loadOwnProfilePosts().getOrThrow()
        assertEquals(2, initial.posted.size)
        assertEquals(1, initial.archived.size)
        assertEquals(ProfileStoryMediaKind.PHOTO, initial.posted.first().mediaKind)

        repo.toggleStoryArchived(chatId = selfChatId, storyId = 11, currentlyPosted = true).getOrThrow()
        assertEquals(listOf(Triple(selfChatId, 11, false)), driver.toggledStoryPosts)

        val afterArchive = repo.ownProfilePosts.value
        assertEquals(listOf(12), afterArchive.posted.map { it.storyId })
        assertTrue(afterArchive.archived.any { it.storyId == 11 && !it.isPostedToProfile })

        repo.toggleStoryArchived(chatId = selfChatId, storyId = 11, currentlyPosted = false).getOrThrow()
        val afterRestore = repo.ownProfilePosts.value
        assertTrue(afterRestore.posted.any { it.storyId == 11 && it.isPostedToProfile })
        assertEquals(listOf(13), afterRestore.archived.map { it.storyId })
        scope.cancel()
    }

    @Test
    fun `loadPeerProfile maps Mini App Bot metadata, affiliate commission, verification, and botChatId`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val (repo, driver) = createReadyRepo(scope)
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateReady())

        val botUser = TdLibTestFactories.makeBotUser(
            id = 9901L,
            firstName = "Wallet Mini App",
            username = "wallet_app_bot"
        )
        driver.usersById[botUser.id] = botUser
        val botChat = TdLibTestFactories.makeChat(
            id = 55099L,
            title = "Wallet Mini App",
            privateUserId = botUser.id
        )
        driver.chatsById[botChat.id] = botChat
        driver.emitNewChat(botChat)

        val botInfo = BotInfo(
            shortDescription = "Fast TON & mini app store",
            description = "Full bot description",
            photo = null,
            animation = null,
            managerBotUserId = 0L,
            menuButton = BotMenuButton("Launch Store", "https://wallet.example.com/app"),
            commands = emptyArray(),
            privacyPolicyUrl = "https://wallet.example.com/privacy",
            defaultGroupAdministratorRights = null,
            defaultChannelAdministratorRights = null,
            affiliateProgram = AffiliateProgramInfo(
                parameters = AffiliateProgramParameters(commissionPerMille = 150, monthCount = 12),
                endDate = 0,
                dailyRevenuePerUserAmount = StarAmount(25L, 0)
            ),
            webAppBackgroundLightColor = 0,
            webAppBackgroundDarkColor = 0,
            webAppHeaderLightColor = 0,
            webAppHeaderDarkColor = 0,
            verificationParameters = null,
            canGetRevenueStatistics = false,
            canManageEmojiStatus = false,
            hasMediaPreviews = true,
            editCommandsLink = null,
            editDescriptionLink = null,
            editDescriptionMediaLink = null,
            editSettingsLink = null
        )
        driver.userFullInfoById[botUser.id] = makeUserFullInfo(
            bio = "Official Bot Bio",
            botInfo = botInfo,
            botVerification = BotVerification(
                botUserId = botUser.id,
                iconCustomEmojiId = 0L,
                customDescription = FormattedText("Verified by Open Platform", emptyArray())
            )
        )

        val profile = repo.loadPeerProfile(botUser.id).getOrThrow()
        assertTrue(profile.isBot)
        assertTrue(profile.hasMainWebApp)
        assertEquals(100, profile.botActiveUsers)
        assertEquals(150, profile.affiliateCommissionPermille)
        assertEquals("https://wallet.example.com/privacy", profile.botPrivacyPolicyUrl)
        assertEquals("Verified by Open Platform", profile.botVerificationLabel)
        assertEquals("Launch Store", profile.botMenuButtonText)
        assertEquals("https://wallet.example.com/app", profile.botMenuButtonUrl)
        assertTrue(profile.botCanJoinGroups)
        assertEquals(botChat.id, profile.botChatId)
        scope.cancel()
    }

    @Test
    fun `openMainMiniApp, addBotToChat, and resolveAndOpenTelegramLink handle startapp and MainWebApp`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val (repo, driver) = createReadyRepo(scope)
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateReady())

        val botUser = TdLibTestFactories.makeBotUser(
            id = 8801L,
            firstName = "Game Bot",
            username = "game_hub_bot"
        )
        driver.usersById[botUser.id] = botUser
        val botChat = TdLibTestFactories.makeChat(
            id = 66088L,
            title = "Game Hub",
            privateUserId = botUser.id
        )
        driver.publicChatsByUsername["game_hub_bot"] = botChat
        driver.chatsById[botChat.id] = botChat

        // 1. Direct openMainMiniApp call
        val directLaunch = repo.openMainMiniApp(
            botUserId = botUser.id,
            chatId = botChat.id,
            startParam = "promo_42",
            title = "Game Hub"
        ).getOrThrow()
        assertEquals("https://miniapp.example.com/main", directLaunch.url)
        assertEquals(botUser.id, directLaunch.botUserId)
        assertTrue(driver.openedMainWebApps.contains(Triple(botChat.id, botUser.id, "promo_42")))

        // 2. addBotToChat adds bot member status to target group chat
        val baseGroup = TdLibTestFactories.makeChat(id = 77700L, title = "Dev Group")
        val groupChat = DevGroupHelper.asSupergroup(baseGroup, 777L)
        driver.chatsById[groupChat.id] = groupChat
        repo.addBotToChat(botUserId = botUser.id, targetChatId = groupChat.id).getOrThrow()
        assertEquals(1, driver.chatMemberStatusUpdates.size)
        assertEquals(groupChat.id, driver.chatMemberStatusUpdates.first().first)
        assertEquals(botUser.id, driver.chatMemberStatusUpdates.first().second)
        assertTrue(driver.chatMemberStatusUpdates.first().third is ChatMemberStatusMember)

        // 3. resolveAndOpenTelegramLink with ?startapp= query param
        val startAppRes = repo.resolveAndOpenTelegramLink("https://t.me/game_hub_bot?startapp=quest99").getOrThrow()
        assertTrue(startAppRes is TelegramLinkResolution.OpenWebApp)
        assertTrue(driver.openedMainWebApps.any { it.third == "quest99" })

        // 4. resolveAndOpenTelegramLink when TDLib returns InternalLinkTypeMainWebApp
        val mainLinkUrl = "https://t.me/game_hub_bot/play?startapp=season2"
        driver.internalLinksByUrl[mainLinkUrl] = InternalLinkTypeMainWebApp(
            botUsername = "game_hub_bot",
            startParameter = "season2",
            mode = WebAppOpenModeFullSize()
        )
        val mainRes = repo.resolveAndOpenTelegramLink(mainLinkUrl).getOrThrow()
        assertTrue(mainRes is TelegramLinkResolution.OpenWebApp)
        assertTrue(driver.openedMainWebApps.any { it.third == "season2" })
        scope.cancel()
    }

    private object DevGroupHelper {
        fun asSupergroup(chat: dev.g000sha256.tdl.dto.Chat, supergroupId: Long): dev.g000sha256.tdl.dto.Chat =
            dev.g000sha256.tdl.dto.Chat(
                id = chat.id,
                type = ChatTypeSupergroup(supergroupId = supergroupId, isChannel = false),
                title = chat.title,
                photo = chat.photo,
                accentColorId = chat.accentColorId,
                backgroundCustomEmojiId = chat.backgroundCustomEmojiId,
                upgradedGiftColors = chat.upgradedGiftColors,
                profileAccentColorId = chat.profileAccentColorId,
                profileBackgroundCustomEmojiId = chat.profileBackgroundCustomEmojiId,
                permissions = chat.permissions,
                lastMessage = chat.lastMessage,
                positions = chat.positions,
                chatLists = chat.chatLists,
                messageSenderId = chat.messageSenderId,
                blockList = chat.blockList,
                hasProtectedContent = chat.hasProtectedContent,
                isTranslatable = chat.isTranslatable,
                isMarkedAsUnread = chat.isMarkedAsUnread,
                viewAsTopics = chat.viewAsTopics,
                hasScheduledMessages = chat.hasScheduledMessages,
                hasWelcomeMessages = chat.hasWelcomeMessages,
                canBeDeletedOnlyForSelf = chat.canBeDeletedOnlyForSelf,
                canBeDeletedForAllUsers = chat.canBeDeletedForAllUsers,
                canBeReported = chat.canBeReported,
                defaultDisableNotification = chat.defaultDisableNotification,
                unreadCount = chat.unreadCount,
                lastReadInboxMessageId = chat.lastReadInboxMessageId,
                lastReadOutboxMessageId = chat.lastReadOutboxMessageId,
                unreadMentionCount = chat.unreadMentionCount,
                unreadReactionCount = chat.unreadReactionCount,
                unreadPollVoteCount = chat.unreadPollVoteCount,
                notificationSettings = chat.notificationSettings,
                availableReactions = chat.availableReactions,
                messageAutoDeleteTime = chat.messageAutoDeleteTime,
                emojiStatus = chat.emojiStatus,
                background = chat.background,
                theme = chat.theme,
                actionBar = chat.actionBar,
                businessBotManageBar = chat.businessBotManageBar,
                videoChat = chat.videoChat,
                pendingJoinRequests = chat.pendingJoinRequests,
                replyMarkupMessageId = chat.replyMarkupMessageId,
                draftMessage = chat.draftMessage,
                clientData = chat.clientData
            )
    }
}
