package com.example.tdlib

import com.example.core.model.AttachmentKind
import com.example.core.model.BotChatInfoUi
import com.example.core.model.BotCommandUi
import com.example.core.model.BotReplyButtonUi
import com.example.core.model.BotReplyKeyboardUi
import com.example.core.model.ChatType
import com.example.core.model.InlineButtonKind
import com.example.core.model.MessageInlineButtonUi
import com.example.core.model.MessagePollUi
import com.example.core.model.MessageReactionUi
import com.example.core.model.MessageTextEntityUi
import com.example.core.model.PollOptionUi
import com.example.core.model.TextEntityKind
import dev.g000sha256.tdl.dto.Animation
import dev.g000sha256.tdl.dto.AuthenticationCodeType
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
import dev.g000sha256.tdl.dto.Birthdate
import dev.g000sha256.tdl.dto.Chat
import dev.g000sha256.tdl.dto.ChatAction
import dev.g000sha256.tdl.dto.ChatActionCancel
import dev.g000sha256.tdl.dto.ChatActionChoosingContact
import dev.g000sha256.tdl.dto.ChatActionChoosingLocation
import dev.g000sha256.tdl.dto.ChatActionChoosingSticker
import dev.g000sha256.tdl.dto.ChatActionRecordingVideo
import dev.g000sha256.tdl.dto.ChatActionRecordingVideoNote
import dev.g000sha256.tdl.dto.ChatActionRecordingVoiceNote
import dev.g000sha256.tdl.dto.ChatActionStartPlayingGame
import dev.g000sha256.tdl.dto.ChatActionTyping
import dev.g000sha256.tdl.dto.ChatActionUploadingDocument
import dev.g000sha256.tdl.dto.ChatActionUploadingPhoto
import dev.g000sha256.tdl.dto.ChatActionUploadingVideo
import dev.g000sha256.tdl.dto.ChatActionUploadingVideoNote
import dev.g000sha256.tdl.dto.ChatActionUploadingVoiceNote
import dev.g000sha256.tdl.dto.ChatActionWatchingAnimations
import dev.g000sha256.tdl.dto.ChatFolderInfo
import dev.g000sha256.tdl.dto.ChatListArchive
import dev.g000sha256.tdl.dto.ChatListFolder
import dev.g000sha256.tdl.dto.ChatListMain
import dev.g000sha256.tdl.dto.ChatMember
import dev.g000sha256.tdl.dto.ChatMemberStatusAdministrator
import dev.g000sha256.tdl.dto.ChatMemberStatusBanned
import dev.g000sha256.tdl.dto.ChatMemberStatusCreator
import dev.g000sha256.tdl.dto.ChatMemberStatusRestricted
import dev.g000sha256.tdl.dto.ChatTypeBasicGroup
import dev.g000sha256.tdl.dto.ChatTypePrivate
import dev.g000sha256.tdl.dto.ChatTypeSecret
import dev.g000sha256.tdl.dto.ChatTypeSupergroup
import dev.g000sha256.tdl.dto.ConnectionState
import dev.g000sha256.tdl.dto.ConnectionStateConnecting
import dev.g000sha256.tdl.dto.ConnectionStateConnectingToProxy
import dev.g000sha256.tdl.dto.ConnectionStateReady
import dev.g000sha256.tdl.dto.ConnectionStateUpdating
import dev.g000sha256.tdl.dto.ConnectionStateWaitingForNetwork
import dev.g000sha256.tdl.dto.DraftMessage
import dev.g000sha256.tdl.dto.DraftMessageContentText
import dev.g000sha256.tdl.dto.File
import dev.g000sha256.tdl.dto.FormattedText
import dev.g000sha256.tdl.dto.InlineKeyboardButtonTypeCallback
import dev.g000sha256.tdl.dto.InlineKeyboardButtonTypeCopyText
import dev.g000sha256.tdl.dto.InlineKeyboardButtonTypeLoginUrl
import dev.g000sha256.tdl.dto.InlineKeyboardButtonTypeSwitchInline
import dev.g000sha256.tdl.dto.InlineKeyboardButtonTypeUrl
import dev.g000sha256.tdl.dto.InlineKeyboardButtonTypeUser
import dev.g000sha256.tdl.dto.InlineKeyboardButtonTypeWebApp
import dev.g000sha256.tdl.dto.InputMessageReplyToMessage
import dev.g000sha256.tdl.dto.InputMessageText
import dev.g000sha256.tdl.dto.KeyboardButtonTypeRequestLocation
import dev.g000sha256.tdl.dto.KeyboardButtonTypeRequestPhoneNumber
import dev.g000sha256.tdl.dto.KeyboardButtonTypeWebApp
import dev.g000sha256.tdl.dto.Message
import dev.g000sha256.tdl.dto.MessageAnimation
import dev.g000sha256.tdl.dto.MessageAudio
import dev.g000sha256.tdl.dto.MessageContact
import dev.g000sha256.tdl.dto.MessageContent
import dev.g000sha256.tdl.dto.MessageDocument
import dev.g000sha256.tdl.dto.MessageLocation
import dev.g000sha256.tdl.dto.MessageOriginChannel
import dev.g000sha256.tdl.dto.MessageOriginChat
import dev.g000sha256.tdl.dto.MessageOriginHiddenUser
import dev.g000sha256.tdl.dto.MessageOriginUser
import dev.g000sha256.tdl.dto.MessagePhoto
import dev.g000sha256.tdl.dto.MessagePoll
import dev.g000sha256.tdl.dto.MessageReplyToMessage
import dev.g000sha256.tdl.dto.MessageSender
import dev.g000sha256.tdl.dto.MessageSenderChat
import dev.g000sha256.tdl.dto.MessageSenderUser
import dev.g000sha256.tdl.dto.MessageSendingStateFailed
import dev.g000sha256.tdl.dto.MessageSendingStatePending
import dev.g000sha256.tdl.dto.MessageSticker
import dev.g000sha256.tdl.dto.MessageText
import dev.g000sha256.tdl.dto.MessageVideo
import dev.g000sha256.tdl.dto.MessageVideoNote
import dev.g000sha256.tdl.dto.MessageVoiceNote
import dev.g000sha256.tdl.dto.Poll
import dev.g000sha256.tdl.dto.PollTypeQuiz
import dev.g000sha256.tdl.dto.ReactionTypeEmoji
import dev.g000sha256.tdl.dto.ReplyMarkup
import dev.g000sha256.tdl.dto.ReplyMarkupInlineKeyboard
import dev.g000sha256.tdl.dto.ReplyMarkupShowKeyboard
import dev.g000sha256.tdl.dto.ScopeNotificationSettings
import dev.g000sha256.tdl.dto.Session
import dev.g000sha256.tdl.dto.Sticker
import dev.g000sha256.tdl.dto.StickerFormatTgs
import dev.g000sha256.tdl.dto.StickerFormatWebm
import dev.g000sha256.tdl.dto.StickerSet
import dev.g000sha256.tdl.dto.Story
import dev.g000sha256.tdl.dto.StoryContentPhoto
import dev.g000sha256.tdl.dto.StoryContentUnsupported
import dev.g000sha256.tdl.dto.StoryContentVideo
import dev.g000sha256.tdl.dto.TextEntityTypeBlockQuote
import dev.g000sha256.tdl.dto.TextEntityTypeBold
import dev.g000sha256.tdl.dto.TextEntityTypeBotCommand
import dev.g000sha256.tdl.dto.TextEntityTypeCashtag
import dev.g000sha256.tdl.dto.TextEntityTypeCode
import dev.g000sha256.tdl.dto.TextEntityTypeEmailAddress
import dev.g000sha256.tdl.dto.TextEntityTypeExpandableBlockQuote
import dev.g000sha256.tdl.dto.TextEntityTypeHashtag
import dev.g000sha256.tdl.dto.TextEntityTypeItalic
import dev.g000sha256.tdl.dto.TextEntityTypeMention
import dev.g000sha256.tdl.dto.TextEntityTypeMentionName
import dev.g000sha256.tdl.dto.TextEntityTypePhoneNumber
import dev.g000sha256.tdl.dto.TextEntityTypePre
import dev.g000sha256.tdl.dto.TextEntityTypePreCode
import dev.g000sha256.tdl.dto.TextEntityTypeSpoiler
import dev.g000sha256.tdl.dto.TextEntityTypeStrikethrough
import dev.g000sha256.tdl.dto.TextEntityTypeTextUrl
import dev.g000sha256.tdl.dto.TextEntityTypeUnderline
import dev.g000sha256.tdl.dto.TextEntityTypeUrl
import dev.g000sha256.tdl.dto.User
import dev.g000sha256.tdl.dto.UserFullInfo
import dev.g000sha256.tdl.dto.UserPrivacySettingRuleAllowAll
import dev.g000sha256.tdl.dto.UserPrivacySettingRuleAllowContacts
import dev.g000sha256.tdl.dto.UserPrivacySettingRules
import dev.g000sha256.tdl.dto.UserStatusEmpty
import dev.g000sha256.tdl.dto.UserStatusLastMonth
import dev.g000sha256.tdl.dto.UserStatusLastWeek
import dev.g000sha256.tdl.dto.UserStatusOffline
import dev.g000sha256.tdl.dto.UserStatusOnline
import dev.g000sha256.tdl.dto.UserStatusRecently
import dev.g000sha256.tdl.dto.UserTypeBot
import java.util.Calendar

internal object TdBase64 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    fun encode(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val out = StringBuilder((bytes.size + 2) / 3 * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0
            out.append(ALPHABET[b0 ushr 2])
            out.append(ALPHABET[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            out.append(if (hasB1) ALPHABET[((b1 and 0x0F) shl 2) or (b2 ushr 6)] else '=')
            out.append(if (hasB2) ALPHABET[b2 and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    fun decode(encoded: String): ByteArray {
        val clean = encoded.filter { !it.isWhitespace() }
        if (clean.isEmpty()) return ByteArray(0)
        val out = ArrayList<Byte>(clean.length * 3 / 4)
        var i = 0
        while (i + 3 < clean.length) {
            val c0 = ALPHABET.indexOf(clean[i]).coerceAtLeast(0)
            val c1 = ALPHABET.indexOf(clean[i + 1]).coerceAtLeast(0)
            val ch2 = clean[i + 2]
            val ch3 = clean[i + 3]
            val c2 = if (ch2 == '=') 0 else ALPHABET.indexOf(ch2).coerceAtLeast(0)
            val c3 = if (ch3 == '=') 0 else ALPHABET.indexOf(ch3).coerceAtLeast(0)
            out.add(((c0 shl 2) or (c1 ushr 4)).toByte())
            if (ch2 != '=') out.add((((c1 and 0x0F) shl 4) or (c2 ushr 2)).toByte())
            if (ch3 != '=') out.add((((c2 and 0x03) shl 6) or c3).toByte())
            i += 4
        }
        return out.toByteArray()
    }
}

internal object TdLibDtoMappers {

    fun completedFilePath(file: File?): String? =
        file?.takeIf { it.local.isDownloadingCompleted && it.local.path.isNotBlank() }?.local?.path

    fun mapConnectionState(state: ConnectionState): TdLibConnectionState = when (state) {
        is ConnectionStateWaitingForNetwork -> TdLibConnectionState.WAITING_FOR_NETWORK
        is ConnectionStateConnecting -> TdLibConnectionState.CONNECTING
        is ConnectionStateConnectingToProxy -> TdLibConnectionState.CONNECTING_TO_PROXY
        is ConnectionStateUpdating -> TdLibConnectionState.UPDATING
        is ConnectionStateReady -> TdLibConnectionState.READY
    }

    fun mapCodeDeliveryMethod(type: AuthenticationCodeType): String = when (type) {
        is AuthenticationCodeTypeTelegramMessage -> "Telegram App Message"
        is AuthenticationCodeTypeSms -> "SMS"
        is AuthenticationCodeTypeSmsWord -> "SMS Word"
        is AuthenticationCodeTypeSmsPhrase -> "SMS Phrase"
        is AuthenticationCodeTypeCall -> "Phone Call"
        is AuthenticationCodeTypeFlashCall -> "Flash Call"
        is AuthenticationCodeTypeMissedCall -> "Missed Call"
        is AuthenticationCodeTypeFragment -> "Fragment"
        is AuthenticationCodeTypeFirebaseAndroid -> "Firebase Android Verification"
        is AuthenticationCodeTypeFirebaseIos -> "Firebase iOS Verification"
    }

    fun mapCodeLength(type: AuthenticationCodeType): Int = when (type) {
        is AuthenticationCodeTypeTelegramMessage -> type.length
        is AuthenticationCodeTypeSms -> type.length
        is AuthenticationCodeTypeCall -> type.length
        is AuthenticationCodeTypeMissedCall -> type.length
        is AuthenticationCodeTypeFragment -> type.length
        is AuthenticationCodeTypeFirebaseAndroid -> type.length
        is AuthenticationCodeTypeFirebaseIos -> type.length
        is AuthenticationCodeTypeSmsWord,
        is AuthenticationCodeTypeSmsPhrase,
        is AuthenticationCodeTypeFlashCall -> 0
    }

    fun mapIsTextCode(type: AuthenticationCodeType): Boolean = when (type) {
        is AuthenticationCodeTypeSmsWord,
        is AuthenticationCodeTypeSmsPhrase -> true
        else -> false
    }

    fun mapCodeDeliveryInstruction(
        type: AuthenticationCodeType,
        phoneMasked: String
    ): String = when (type) {
        is AuthenticationCodeTypeTelegramMessage ->
            "Telegram sent a ${type.length}-digit code as a message inside the official Telegram app for $phoneMasked."
        is AuthenticationCodeTypeSms ->
            "Telegram sent a ${type.length}-digit code by SMS to $phoneMasked."
        is AuthenticationCodeTypeSmsWord -> {
            val hint = type.firstLetter.takeIf { it.isNotBlank() }?.let { " starting with \"$it\"" }.orEmpty()
            "Telegram sent a secret word by SMS to $phoneMasked$hint. Enter that word below."
        }
        is AuthenticationCodeTypeSmsPhrase -> {
            val hint = type.firstWord.takeIf { it.isNotBlank() }?.let { " starting with \"$it\"" }.orEmpty()
            "Telegram sent a secret phrase by SMS to $phoneMasked$hint. Enter that phrase below."
        }
        is AuthenticationCodeTypeCall ->
            "Telegram is placing a phone call to $phoneMasked to dictate a ${type.length}-digit code."
        is AuthenticationCodeTypeFlashCall -> {
            val pattern = type.pattern.takeIf { it.isNotBlank() }?.let { " matching pattern $it" }.orEmpty()
            "Telegram is placing a flash call to $phoneMasked$pattern. Enter the incoming phone number as the code."
        }
        is AuthenticationCodeTypeMissedCall -> {
            val prefix = type.phoneNumberPrefix.takeIf { it.isNotBlank() }?.let { " starting with $it" }.orEmpty()
            "Telegram is placing a missed call to $phoneMasked$prefix. Enter the last ${type.length} digits of the calling number."
        }
        is AuthenticationCodeTypeFragment -> {
            val urlNote = type.url.takeIf { it.isNotBlank() }?.let { " Open $it to retrieve it." }.orEmpty()
            "Telegram sent a ${type.length}-digit code via Fragment for $phoneMasked.$urlNote"
        }
        is AuthenticationCodeTypeFirebaseAndroid ->
            "Telegram sent a ${type.length}-digit verification code via Firebase Android for $phoneMasked."
        is AuthenticationCodeTypeFirebaseIos ->
            "Telegram sent a ${type.length}-digit verification code via Firebase iOS for $phoneMasked."
    }

    fun formatNoResendExplanation(deliveryMethod: String): String =
        "Delivered via $deliveryMethod. Telegram does not offer another resend option for this login attempt."

    fun mapChat(
        chat: Chat,
        usersById: Map<Long, User>,
        archivedChatIds: Set<Long> = emptySet(),
        canPostChannelOverride: Boolean? = null
    ): TdLibChat {
        val rawPrivateUserId = when (val t = chat.type) {
            is ChatTypePrivate -> t.userId
            is ChatTypeSecret -> t.userId
            else -> null
        }
        val peerUser = rawPrivateUserId?.let { usersById[it] }
        val isBot = peerUser?.type is UserTypeBot
        val isSecret = chat.type is ChatTypeSecret

        val chatType = when (val t = chat.type) {
            is ChatTypeSecret -> ChatType.SECRET
            is ChatTypePrivate -> if (isBot) ChatType.BOT else ChatType.PRIVATE
            is ChatTypeBasicGroup -> ChatType.GROUP
            is ChatTypeSupergroup -> if (t.isChannel) ChatType.CHANNEL else ChatType.GROUP
        }

        val subtitle = when (val t = chat.type) {
            is ChatTypeSecret -> "End-to-End Encrypted Secret Chat"
            is ChatTypePrivate -> {
                val username = peerUser?.usernames?.activeUsernames?.firstOrNull()
                when {
                    isBot && !username.isNullOrBlank() -> "@$username · Bot"
                    isBot -> "Telegram Bot"
                    !username.isNullOrBlank() -> "@$username · Private"
                    peerUser != null && peerUser.phoneNumber.isNotBlank() -> "+${peerUser.phoneNumber} · Private"
                    else -> "Telegram Private Chat"
                }
            }
            is ChatTypeBasicGroup -> "Telegram Group"
            is ChatTypeSupergroup -> if (t.isChannel) "Telegram Channel" else "Telegram Supergroup"
        }

        val hasArchiveList = chat.positions.any { it.list is ChatListArchive } ||
            chat.chatLists.any { it is ChatListArchive } ||
            archivedChatIds.contains(chat.id)

        val mainPos = chat.positions.firstOrNull { it.list is ChatListMain }
            ?: chat.positions.firstOrNull { it.list is ChatListArchive }
            ?: chat.positions.firstOrNull()

        val lastMsg = chat.lastMessage
        val previewText = lastMsg?.let { describeMessageContent(it.content) }.orEmpty()
        val isMuted = chat.notificationSettings.muteFor > 0
        val isChannel = (chat.type as? ChatTypeSupergroup)?.isChannel == true

        val chatPhotoPath = completedFilePath(chat.photo?.small)
            ?: completedFilePath(chat.photo?.big)
            ?: completedFilePath(peerUser?.profilePhoto?.small)
            ?: completedFilePath(peerUser?.profilePhoto?.big)

        val draftInput = chat.draftMessage?.content as? DraftMessageContentText
        val draftText = draftInput?.text?.text?.takeIf { it.isNotBlank() }
        val draftReplyToId = (chat.draftMessage?.replyTo as? InputMessageReplyToMessage)?.messageId?.takeIf { it > 0L }
        val folderIds = buildSet {
            chat.positions.forEach { pos ->
                if (pos.order > 0L && pos.list is ChatListFolder) {
                    add((pos.list as ChatListFolder).chatFolderId)
                }
            }
            chat.chatLists.forEach { list ->
                if (list is ChatListFolder) {
                    add(list.chatFolderId)
                }
            }
        }

        return TdLibChat(
            id = chat.id,
            title = chat.title,
            chatType = chatType,
            subtitle = subtitle,
            lastMessagePreview = previewText,
            lastMessageDateSec = lastMsg?.date ?: 0,
            unreadCount = if (chat.unreadCount > 0) chat.unreadCount else if (chat.isMarkedAsUnread) 1 else 0,
            lastReadInboxMessageId = chat.lastReadInboxMessageId,
            lastReadOutboxMessageId = chat.lastReadOutboxMessageId,
            isPinned = mainPos?.isPinned == true,
            isArchived = hasArchiveList,
            isMuted = isMuted,
            isSecret = isSecret,
            isBot = isBot,
            secretChatId = (chat.type as? ChatTypeSecret)?.secretChatId,
            basicGroupId = (chat.type as? ChatTypeBasicGroup)?.basicGroupId,
            supergroupId = (chat.type as? ChatTypeSupergroup)?.supergroupId,
            isChannel = isChannel,
            canPostMessages = canPostChannelOverride ?: (!isChannel || chat.permissions.canSendBasicMessages),
            order = mainPos?.order ?: 0L,
            privateUserId = rawPrivateUserId,
            photoPath = chatPhotoPath,
            draftText = draftText,
            draftReplyToMessageId = draftReplyToId,
            messageAutoDeleteTimeSec = chat.messageAutoDeleteTime,
            folderIds = folderIds,
            hasProtectedContent = chat.hasProtectedContent
        )
    }

    fun mapChatAction(
        action: ChatAction,
        senderName: String?,
        isGroup: Boolean
    ): String? {
        val verb = when (action) {
            is ChatActionCancel -> return null
            is ChatActionTyping -> "typing..."
            is ChatActionRecordingVoiceNote -> "recording voice..."
            is ChatActionUploadingVoiceNote -> "sending voice..."
            is ChatActionRecordingVideo, is ChatActionRecordingVideoNote -> "recording video..."
            is ChatActionUploadingVideo, is ChatActionUploadingVideoNote -> "sending video..."
            is ChatActionUploadingPhoto -> "sending photo..."
            is ChatActionUploadingDocument -> "sending file..."
            is ChatActionChoosingSticker -> "choosing sticker..."
            is ChatActionChoosingLocation -> "sharing location..."
            is ChatActionChoosingContact -> "sharing contact..."
            is ChatActionStartPlayingGame -> "playing a game..."
            is ChatActionWatchingAnimations -> "watching animations..."
            else -> "typing..."
        }
        val cleanSender = senderName?.trim()?.takeIf { it.isNotBlank() }
        return if (isGroup && cleanSender != null) "$cleanSender is $verb" else verb
    }

    fun mapSticker(
        sticker: Sticker,
        downloadedPaths: Map<Int, String> = emptyMap()
    ): TdLibStickerItem {
        val fileId = sticker.sticker.id
        val thumbId = sticker.thumbnail?.file?.id
        val localPath = completedFilePath(sticker.sticker) ?: downloadedPaths[fileId]
        val thumbLocalPath = completedFilePath(sticker.thumbnail?.file) ?: thumbId?.let { downloadedPaths[it] }
        return TdLibStickerItem(
            fileId = fileId,
            emoji = sticker.emoji,
            width = sticker.width,
            height = sticker.height,
            thumbnailFileId = thumbId,
            localPath = localPath,
            thumbnailLocalPath = thumbLocalPath,
            isAnimatedTgs = sticker.format is StickerFormatTgs,
            isVideoWebm = sticker.format is StickerFormatWebm
        )
    }

    fun mapStickerSet(
        set: StickerSet,
        downloadedPaths: Map<Int, String> = emptyMap()
    ): TdLibStickerSetUi = TdLibStickerSetUi(
        id = set.id,
        title = set.title.ifBlank { set.name },
        name = set.name,
        stickers = set.stickers.map { mapSticker(it, downloadedPaths) }
    )

    fun mapAnimation(
        animation: Animation,
        downloadedPaths: Map<Int, String> = emptyMap()
    ): TdLibAnimationUi {
        val fileId = animation.animation.id
        val thumbId = animation.thumbnail?.file?.id
        return TdLibAnimationUi(
            fileId = fileId,
            durationSec = animation.duration,
            width = animation.width,
            height = animation.height,
            mimeType = animation.mimeType,
            thumbnailFileId = thumbId,
            thumbnailLocalPath = completedFilePath(animation.thumbnail?.file) ?: thumbId?.let { downloadedPaths[it] },
            localPath = completedFilePath(animation.animation) ?: downloadedPaths[fileId]
        )
    }

    fun mapChatFolder(info: ChatFolderInfo): TdLibChatFolderUi = TdLibChatFolderUi(
        id = info.id,
        title = info.name.text.text.ifBlank { "Folder #${info.id}" }
    )

    fun mapMessage(
        message: Message,
        usersById: Map<Long, User>,
        chatsById: Map<Long, Chat>,
        lastReadOutboxMessageId: Long
    ): TdLibMessage {
        val senderName = if (message.isOutgoing) {
            "You"
        } else {
            resolveSenderName(message.senderId, usersById, chatsById)
        }

        val (sendState, sendError) = when (val ss = message.sendingState) {
            is MessageSendingStatePending -> TdLibMessageSendState.SENDING to null
            is MessageSendingStateFailed -> TdLibMessageSendState.FAILED to ss.error.message
            null -> TdLibMessageSendState.SENT to null
        }

        val reply = message.replyTo as? MessageReplyToMessage
        val replySnippet = reply?.content?.let { describeMessageContent(it) }
        val replySender = reply?.origin?.let { origin ->
            when (origin) {
                is MessageOriginUser -> resolveUserName(usersById[origin.senderUserId]) ?: "User"
                is MessageOriginChat -> chatsById[origin.senderChatId]?.title ?: "Chat"
                is MessageOriginChannel -> chatsById[origin.chatId]?.title ?: "Channel"
                is MessageOriginHiddenUser -> origin.senderName
            }
        } ?: if (reply != null) "Reply" else null

        val forwardLabel = message.forwardInfo?.origin?.let { origin ->
            when (origin) {
                is MessageOriginUser -> resolveUserName(usersById[origin.senderUserId]) ?: "Telegram User"
                is MessageOriginChat -> chatsById[origin.senderChatId]?.title ?: "Group"
                is MessageOriginChannel -> chatsById[origin.chatId]?.title ?: "Channel"
                is MessageOriginHiddenUser -> origin.senderName
            }
        }

        val reactions = message.interactionInfo?.reactions?.reactions
            ?.mapNotNull { r ->
                val emoji = (r.type as? ReactionTypeEmoji)?.emoji ?: return@mapNotNull null
                MessageReactionUi(emoji = emoji, count = r.totalCount, isChosen = r.isChosen)
            }
            .orEmpty()

        val extracted = extractTextAndMedia(message.content)
        val entities = extractTextEntities(message.content)
        val inlineRows = mapInlineKeyboard(message.replyMarkup)
        val mappedPoll = (message.content as? MessagePoll)?.poll?.let(::mapPoll)
        val isReadByPeer = message.isOutgoing &&
            sendState == TdLibMessageSendState.SENT &&
            lastReadOutboxMessageId > 0L &&
            message.id <= lastReadOutboxMessageId

        val chatProtected = chatsById[message.chatId]?.hasProtectedContent == true || !message.canBeSaved
        return TdLibMessage(
            id = message.id,
            chatId = message.chatId,
            senderName = senderName,
            isOutgoing = message.isOutgoing,
            text = extracted.first,
            dateSec = message.date,
            editDateSec = message.editDate,
            isPinned = message.isPinned,
            reactions = reactions,
            sendState = sendState,
            sendError = sendError,
            isReadByPeer = isReadByPeer,
            replyToMessageId = reply?.messageId,
            replyToSender = replySender,
            replyToSnippet = replySnippet,
            forwardFromLabel = forwardLabel,
            media = extracted.second,
            textEntities = entities,
            inlineKeyboardRows = inlineRows,
            poll = mappedPoll,
            viaBotUserId = message.viaBotUserId,
            isScheduled = message.schedulingState != null,
            hasProtectedContent = chatProtected
        )
    }

    fun mapBotInfo(botUserId: Long, fullInfo: UserFullInfo?, hasMainWebApp: Boolean = false): BotChatInfoUi? {
        val info = fullInfo?.botInfo ?: return null
        val menuUrl = info.menuButton?.url?.takeIf { it.isNotBlank() }
        val menuText = info.menuButton?.text?.takeIf { it.isNotBlank() }
        val commands = info.commands
            .filter { it.command.isNotBlank() }
            .map { cmd ->
                BotCommandUi(
                    command = cmd.command.removePrefix("/"),
                    description = cmd.description
                )
            }
        return BotChatInfoUi(
            botUserId = botUserId,
            shortDescription = info.shortDescription,
            description = info.description,
            commands = commands,
            menuButtonText = menuText,
            menuButtonUrl = menuUrl,
            hasMainWebApp = hasMainWebApp
        )
    }

    fun mapReplyKeyboard(replyMarkup: ReplyMarkup?): BotReplyKeyboardUi? {
        val show = replyMarkup as? ReplyMarkupShowKeyboard ?: return null
        val rows = show.rows.mapNotNull { row ->
            val mappedRow = row.map { btn ->
                when (val t = btn.type) {
                    is KeyboardButtonTypeWebApp -> BotReplyButtonUi(text = btn.text, webAppUrl = t.url)
                    is KeyboardButtonTypeRequestPhoneNumber -> BotReplyButtonUi(text = btn.text, requestPhone = true)
                    is KeyboardButtonTypeRequestLocation -> BotReplyButtonUi(text = btn.text, requestLocation = true)
                    else -> BotReplyButtonUi(text = btn.text)
                }
            }
            mappedRow.takeIf { it.isNotEmpty() }
        }
        if (rows.isEmpty()) return null
        return BotReplyKeyboardUi(
            rows = rows,
            isOneTime = show.oneTime,
            placeholder = show.inputFieldPlaceholder.takeIf { it.isNotBlank() }
        )
    }

    fun mapInlineKeyboard(replyMarkup: ReplyMarkup?): List<List<MessageInlineButtonUi>> {
        val inline = replyMarkup as? ReplyMarkupInlineKeyboard ?: return emptyList()
        return inline.rows.mapNotNull { row ->
            val mappedRow = row.map { btn ->
                when (val t = btn.type) {
                    is InlineKeyboardButtonTypeCallback -> MessageInlineButtonUi(
                        text = btn.text,
                        kind = InlineButtonKind.CALLBACK,
                        callbackDataBase64 = TdBase64.encode(t.data)
                    )
                    is InlineKeyboardButtonTypeUrl -> MessageInlineButtonUi(
                        text = btn.text,
                        kind = InlineButtonKind.URL,
                        url = t.url
                    )
                    is InlineKeyboardButtonTypeWebApp -> MessageInlineButtonUi(
                        text = btn.text,
                        kind = InlineButtonKind.WEB_APP,
                        url = t.url
                    )
                    is InlineKeyboardButtonTypeSwitchInline -> MessageInlineButtonUi(
                        text = btn.text,
                        kind = InlineButtonKind.SWITCH_INLINE,
                        switchInlineQuery = t.query
                    )
                    is InlineKeyboardButtonTypeCopyText -> MessageInlineButtonUi(
                        text = btn.text,
                        kind = InlineButtonKind.COPY_TEXT,
                        copyText = t.text
                    )
                    is InlineKeyboardButtonTypeUser -> MessageInlineButtonUi(
                        text = btn.text,
                        kind = InlineButtonKind.USER,
                        userId = t.userId
                    )
                    is InlineKeyboardButtonTypeLoginUrl -> MessageInlineButtonUi(
                        text = btn.text,
                        kind = InlineButtonKind.LOGIN_URL,
                        url = t.url
                    )
                    else -> MessageInlineButtonUi(
                        text = btn.text,
                        kind = InlineButtonKind.UNSUPPORTED
                    )
                }
            }
            mappedRow.takeIf { it.isNotEmpty() }
        }
    }

    fun mapPoll(poll: Poll): MessagePollUi = MessagePollUi(
        id = poll.id,
        question = poll.question.text,
        options = poll.options.map { opt ->
            PollOptionUi(
                id = opt.id,
                text = opt.text.text,
                voterCount = opt.voterCount,
                votePercentage = opt.votePercentage,
                isChosen = opt.isChosen
            )
        },
        totalVoterCount = poll.totalVoterCount,
        allowsMultipleAnswers = poll.allowsMultipleAnswers,
        isClosed = poll.isClosed,
        isAnonymous = poll.isAnonymous,
        isQuiz = poll.type is PollTypeQuiz
    )

    private fun extractTextEntities(content: MessageContent): List<MessageTextEntityUi> {
        val formatted: FormattedText = when (content) {
            is MessageText -> content.text
            is MessagePhoto -> content.caption
            is MessageVideo -> content.caption
            is MessageAnimation -> content.caption
            is MessageAudio -> content.caption
            is MessageDocument -> content.caption
            is MessageVoiceNote -> content.caption
            else -> return emptyList()
        }
        return formatted.entities.mapNotNull { entity ->
            if (entity.length <= 0) return@mapNotNull null
            when (val t = entity.type) {
                is TextEntityTypeUrl -> MessageTextEntityUi(entity.offset, entity.length, TextEntityKind.URL)
                is TextEntityTypeTextUrl -> MessageTextEntityUi(entity.offset, entity.length, TextEntityKind.TEXT_URL, url = t.url)
                is TextEntityTypeMention -> MessageTextEntityUi(entity.offset, entity.length, TextEntityKind.MENTION)
                is TextEntityTypeMentionName -> MessageTextEntityUi(entity.offset, entity.length, TextEntityKind.MENTION, userId = t.userId)
                is TextEntityTypeBotCommand -> MessageTextEntityUi(entity.offset, entity.length, TextEntityKind.BOT_COMMAND)
                is TextEntityTypeHashtag -> MessageTextEntityUi(entity.offset, entity.length, TextEntityKind.HASHTAG)
                is TextEntityTypeCashtag -> MessageTextEntityUi(entity.offset, entity.length, TextEntityKind.CASHTAG)
                is TextEntityTypeEmailAddress -> MessageTextEntityUi(entity.offset, entity.length, TextEntityKind.EMAIL)
                is TextEntityTypePhoneNumber -> MessageTextEntityUi(entity.offset, entity.length, TextEntityKind.PHONE_NUMBER)
                is TextEntityTypeBold -> MessageTextEntityUi(entity.offset, entity.length, TextEntityKind.BOLD)
                is TextEntityTypeItalic -> MessageTextEntityUi(entity.offset, entity.length, TextEntityKind.ITALIC)
                is TextEntityTypeCode -> MessageTextEntityUi(entity.offset, entity.length, TextEntityKind.CODE)
                is TextEntityTypePre,
                is TextEntityTypePreCode -> MessageTextEntityUi(entity.offset, entity.length, TextEntityKind.PRE)
                is TextEntityTypeStrikethrough -> MessageTextEntityUi(entity.offset, entity.length, TextEntityKind.STRIKETHROUGH)
                is TextEntityTypeUnderline -> MessageTextEntityUi(entity.offset, entity.length, TextEntityKind.UNDERLINE)
                is TextEntityTypeSpoiler -> MessageTextEntityUi(entity.offset, entity.length, TextEntityKind.SPOILER)
                is TextEntityTypeBlockQuote,
                is TextEntityTypeExpandableBlockQuote -> MessageTextEntityUi(entity.offset, entity.length, TextEntityKind.BLOCKQUOTE)
                else -> null
            }
        }
    }

    fun mapContact(user: User, blockedUserIds: Set<Long> = emptySet()): TdLibContact {
        val fullName = listOf(user.firstName, user.lastName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { "Telegram User #${user.id}" }
        val statusLabel = when {
            user.type is UserTypeBot -> "Bot"
            user.status is UserStatusOnline -> "Online"
            user.status is UserStatusRecently -> "Last seen recently"
            user.status is UserStatusLastWeek -> "Last seen within a week"
            user.status is UserStatusLastMonth -> "Last seen within a month"
            user.status is UserStatusOffline -> "Offline"
            else -> "Telegram Contact"
        }
        return TdLibContact(
            userId = user.id,
            displayName = fullName,
            username = user.usernames?.activeUsernames?.firstOrNull(),
            phoneNumber = user.phoneNumber,
            statusLabel = statusLabel,
            isBot = user.type is UserTypeBot,
            isBlocked = blockedUserIds.contains(user.id),
            photoPath = completedFilePath(user.profilePhoto?.small)
                ?: completedFilePath(user.profilePhoto?.big)
        )
    }

    fun mapUserStatus(user: User): Pair<String, Boolean> = when {
        user.type is UserTypeBot -> "bot" to false
        user.status is UserStatusOnline -> "online" to true
        user.status is UserStatusRecently -> "last seen recently" to false
        user.status is UserStatusLastWeek -> "last seen within a week" to false
        user.status is UserStatusLastMonth -> "last seen within a month" to false
        user.status is UserStatusOffline -> {
            val wasOnline = (user.status as UserStatusOffline).wasOnline
            val formatted = formatUnixTimestamp(wasOnline)
            (if (formatted.isNotBlank()) "last seen $formatted" else "offline") to false
        }
        else -> "last seen a long time ago" to false
    }

    fun formatBirthdate(birthdate: Birthdate?): String? {
        if (birthdate == null || birthdate.day <= 0 || birthdate.month !in 1..12) return null
        val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val monthName = months[birthdate.month - 1]
        return if (birthdate.year > 0) {
            "$monthName ${birthdate.day}, ${birthdate.year}"
        } else {
            "$monthName ${birthdate.day}"
        }
    }

    fun formatBirthdateWithAge(
        birthdate: Birthdate?,
        nowCal: Calendar = Calendar.getInstance()
    ): String? {
        val base = formatBirthdate(birthdate) ?: return null
        val bd = birthdate ?: return base
        if (bd.year <= 1900) return base
        val currentYear = nowCal.get(Calendar.YEAR)
        val currentMonth = nowCal.get(Calendar.MONTH) + 1
        val currentDay = nowCal.get(Calendar.DAY_OF_MONTH)
        var age = currentYear - bd.year
        if (currentMonth < bd.month || (currentMonth == bd.month && currentDay < bd.day)) {
            age -= 1
        }
        return if (age in 1..130) {
            "$base ($age years old)"
        } else {
            base
        }
    }

    fun extractStoryPreviewFile(story: Story): File? = when (val content = story.content) {
        is StoryContentPhoto -> content.photo.sizes.lastOrNull()?.photo ?: content.photo.sizes.firstOrNull()?.photo
        is StoryContentVideo -> content.video.thumbnail?.file
        else -> null
    }

    fun extractStoryVideoFile(story: Story): File? = when (val content = story.content) {
        is StoryContentVideo -> content.video.video
        else -> null
    }

    fun mapStory(
        story: Story,
        downloadedPaths: Map<Int, String> = emptyMap(),
        latestFilesById: Map<Int, File> = emptyMap(),
        isLive: Boolean = false
    ): TdLibProfileStoryUi {
        val rawPreviewFile = extractStoryPreviewFile(story)
        val rawVideoFile = extractStoryVideoFile(story)
        val previewFile = rawPreviewFile?.let { latestFilesById[it.id] ?: it }
        val videoFile = rawVideoFile?.let { latestFilesById[it.id] ?: it }
        val videoContent = (story.content as? StoryContentVideo)?.video
        val localPath = completedFilePath(previewFile) ?: previewFile?.id?.let { downloadedPaths[it] }
        val videoLocalPath = completedFilePath(videoFile) ?: videoFile?.id?.let { downloadedPaths[it] }
        val isUnsupported = story.content is StoryContentUnsupported
        val kind = when (story.content) {
            is StoryContentVideo -> ProfileStoryMediaKind.VIDEO
            is StoryContentUnsupported -> ProfileStoryMediaKind.UNSUPPORTED
            else -> ProfileStoryMediaKind.PHOTO
        }
        return TdLibProfileStoryUi(
            storyId = story.id,
            chatId = story.posterChatId,
            mediaKind = kind,
            previewLocalPath = localPath,
            mediaFileId = previewFile?.id,
            videoFileId = videoFile?.id,
            videoLocalPath = videoLocalPath,
            durationSec = videoContent?.duration?.toInt()?.coerceAtLeast(0) ?: 0,
            width = videoContent?.width ?: 0,
            height = videoContent?.height ?: 0,
            caption = story.caption.text,
            dateSec = story.date,
            isPostedToProfile = story.isPostedToChatPage,
            canTogglePosted = story.canToggleIsPostedToChatPage,
            isUnsupported = isUnsupported,
            isLive = isLive
        )
    }

    fun mapPeerProfile(
        user: User,
        fullInfo: UserFullInfo?,
        isContact: Boolean,
        isBlocked: Boolean,
        photoPath: String?
    ): TdLibPeerProfile {
        val (statusLabel, isOnline) = mapUserStatus(user)
        val usernames = user.usernames?.activeUsernames?.toList().orEmpty()
        val rawPhone = user.phoneNumber.trim()
        val formattedPhone = when {
            rawPhone.isBlank() -> ""
            rawPhone.startsWith("+") -> rawPhone
            else -> "+$rawPhone"
        }
        val displayName = resolveUserName(user) ?: "Telegram User #${user.id}"
        val botType = user.type as? UserTypeBot
        val botInfo = fullInfo?.botInfo
        val verifLabel = fullInfo?.botVerification?.customDescription?.text?.takeIf { it.isNotBlank() }
            ?: botInfo?.verificationParameters?.organizationName?.takeIf { it.isNotBlank() }
        val menuUrl = botInfo?.menuButton?.url?.takeIf { it.isNotBlank() }
        val menuText = botInfo?.menuButton?.text?.takeIf { it.isNotBlank() }
        return TdLibPeerProfile(
            userId = user.id,
            firstName = user.firstName,
            lastName = user.lastName,
            displayName = displayName,
            username = usernames.firstOrNull(),
            allUsernames = usernames,
            phoneNumber = formattedPhone,
            bio = fullInfo?.bio?.text.orEmpty(),
            birthdateLabel = formatBirthdateWithAge(fullInfo?.birthdate),
            statusLabel = statusLabel,
            isOnline = isOnline,
            isBot = botType != null,
            isVerified = user.verificationStatus?.isVerified == true,
            isPremium = user.isPremium,
            isContact = isContact || user.isContact,
            isMutualContact = user.isMutualContact,
            isBlocked = isBlocked || (fullInfo?.blockList != null),
            canBeCalled = fullInfo?.canBeCalled == true,
            groupInCommonCount = fullInfo?.groupInCommonCount ?: 0,
            photoPath = photoPath
                ?: completedFilePath(user.profilePhoto?.big)
                ?: completedFilePath(user.profilePhoto?.small),
            botDescription = botInfo?.shortDescription?.takeIf { it.isNotBlank() }
                ?: botInfo?.description?.takeIf { it.isNotBlank() },
            hasMainWebApp = botType?.hasMainWebApp == true,
            botActiveUsers = botType?.activeUserCount ?: 0,
            botVerificationLabel = verifLabel,
            affiliateCommissionPermille = botInfo?.affiliateProgram?.parameters?.commissionPerMille ?: 0,
            botPrivacyPolicyUrl = botInfo?.privacyPolicyUrl?.takeIf { it.isNotBlank() },
            botMenuButtonText = menuText,
            botMenuButtonUrl = menuUrl,
            botCanJoinGroups = botType?.canJoinGroups == true
        )
    }

    fun mapChatMember(member: ChatMember, usersById: Map<Long, User>): TdLibChatMemberUi {
        val uid = (member.memberId as? MessageSenderUser)?.userId ?: 0L
        val user = usersById[uid]
        val displayName = resolveUserName(user) ?: "Member #$uid"
        val username = user?.usernames?.activeUsernames?.firstOrNull()
        return when (member.status) {
            is ChatMemberStatusCreator -> TdLibChatMemberUi(
                userId = uid,
                displayName = displayName,
                username = username,
                roleLabel = "Owner",
                isCreator = true,
                isAdmin = true
            )
            is ChatMemberStatusAdministrator -> TdLibChatMemberUi(
                userId = uid,
                displayName = displayName,
                username = username,
                roleLabel = "Admin",
                isAdmin = true
            )
            is ChatMemberStatusRestricted -> TdLibChatMemberUi(
                userId = uid,
                displayName = displayName,
                username = username,
                roleLabel = "Restricted",
                isRestricted = true
            )
            is ChatMemberStatusBanned -> TdLibChatMemberUi(
                userId = uid,
                displayName = displayName,
                username = username,
                roleLabel = "Banned",
                isBanned = true
            )
            else -> TdLibChatMemberUi(
                userId = uid,
                displayName = displayName,
                username = username,
                roleLabel = "Member"
            )
        }
    }

    fun mapSession(session: Session): TdLibActiveSessionUi = TdLibActiveSessionUi(
        id = session.id,
        deviceModel = session.deviceModel.ifBlank { "Telegram Device" },
        platform = session.platform,
        systemVersion = session.systemVersion,
        applicationName = session.applicationName,
        applicationVersion = session.applicationVersion,
        ipAddress = session.ipAddress,
        location = session.location.ifBlank { "Unknown location" },
        isCurrent = session.isCurrent,
        lastActiveLabel = if (session.isCurrent) "Active now" else formatUnixTimestamp(session.lastActiveDate).ifBlank { "Recent" }
    )

    fun mapPrivacyRules(rules: UserPrivacySettingRules): TdLibPrivacyRuleLevel {
        val list = rules.rules
        return when {
            list.any { it is UserPrivacySettingRuleAllowAll } -> TdLibPrivacyRuleLevel.EVERYBODY
            list.any { it is UserPrivacySettingRuleAllowContacts } -> TdLibPrivacyRuleLevel.MY_CONTACTS
            else -> TdLibPrivacyRuleLevel.NOBODY
        }
    }

    fun mapScopeNotification(
        scope: TdLibNotificationScope,
        settings: ScopeNotificationSettings
    ): TdLibScopeNotificationConfig = TdLibScopeNotificationConfig(
        scope = scope,
        isMuted = settings.muteFor > 0,
        showPreview = settings.showPreview,
        disablePinned = settings.disablePinnedMessageNotifications,
        disableMentions = settings.disableMentionNotifications
    )

    fun mapFileToMedia(file: File, previous: TdLibMediaAttachment): TdLibMediaAttachment {
        if (previous.thumbnailFileId == file.id) {
            return previous.copy(
                thumbnailLocalPath = completedFilePath(file) ?: previous.thumbnailLocalPath
            )
        }
        val total = maxOf(file.expectedSize, file.size, previous.expectedSizeBytes)
        return previous.copy(
            expectedSizeBytes = total,
            localPath = completedFilePath(file) ?: previous.localPath,
            isDownloadingActive = file.local.isDownloadingActive,
            isDownloadingCompleted = file.local.isDownloadingCompleted,
            downloadedBytes = file.local.downloadedSize,
            isUploadingActive = file.remote.isUploadingActive,
            isUploadingCompleted = file.remote.isUploadingCompleted,
            uploadedBytes = file.remote.uploadedSize
        )
    }

    private fun resolveSenderName(
        sender: MessageSender,
        usersById: Map<Long, User>,
        chatsById: Map<Long, Chat>
    ): String = when (sender) {
        is MessageSenderUser -> resolveUserName(usersById[sender.userId]) ?: "User #${sender.userId}"
        is MessageSenderChat -> chatsById[sender.chatId]?.title ?: "Channel #${sender.chatId}"
    }

    fun resolveUserName(user: User?): String? {
        if (user == null) return null
        return listOf(user.firstName, user.lastName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .takeIf { it.isNotBlank() }
            ?: user.usernames?.activeUsernames?.firstOrNull()?.let { "@$it" }
    }

    fun describeMessageContent(content: MessageContent): String = when (content) {
        is MessageText -> content.text.text
        is MessagePhoto -> content.caption.text.ifBlank { "[Photo]" }
        is MessageVideo -> content.caption.text.ifBlank { "[Video] ${content.video.fileName}".trim() }
        is MessageAnimation -> content.caption.text.ifBlank { "[GIF]" }
        is MessageVideoNote -> "[Video message · ${content.videoNote.duration}s]"
        is MessageSticker -> "${content.sticker.emoji} [Sticker]".trim()
        is MessageAudio -> content.caption.text.ifBlank { "[Audio] ${content.audio.fileName}".trim() }
        is MessageDocument -> content.caption.text.ifBlank { "[Document] ${content.document.fileName}".trim() }
        is MessageVoiceNote -> content.caption.text.ifBlank { "[Voice message · ${content.voiceNote.duration}s]" }
        is MessageLocation -> "[Location: ${content.location.latitude}, ${content.location.longitude}]"
        is MessageContact -> "[Contact: ${content.contact.firstName} ${content.contact.lastName}]".trim()
        is MessagePoll -> "[Poll] ${content.poll.question.text}"
        else -> "[${content::class.simpleName?.removePrefix("Message") ?: "Message"}]"
    }

    private fun extractTextAndMedia(content: MessageContent): Pair<String, TdLibMediaAttachment?> = when (content) {
        is MessageText -> content.text.text to null
        is MessagePhoto -> {
            val bestSize = content.photo.sizes.lastOrNull()
            val previewThumb = content.photo.sizes.firstOrNull()?.photo
            val media = bestSize?.photo?.let { f ->
                fromFile(
                    file = f,
                    kind = AttachmentKind.IMAGE,
                    name = "photo_${f.id}.jpg",
                    mime = "image/jpeg",
                    thumbFile = previewThumb
                )
            }
            content.caption.text to media
        }
        is MessageVideo -> {
            val v = content.video
            val media = fromFile(
                file = v.video,
                kind = AttachmentKind.VIDEO,
                name = v.fileName.ifBlank { "video_${v.video.id}.mp4" },
                mime = v.mimeType.ifBlank { "video/mp4" },
                voiceDuration = v.duration.takeIf { it > 0 },
                thumbFile = v.thumbnail?.file,
                supportsStreaming = v.supportsStreaming,
                videoWidth = v.width,
                videoHeight = v.height
            )
            content.caption.text to media
        }
        is MessageAnimation -> {
            val anim = content.animation
            val media = fromFile(
                file = anim.animation,
                kind = AttachmentKind.VIDEO,
                name = anim.fileName.ifBlank { "gif_${anim.animation.id}.mp4" },
                mime = anim.mimeType.ifBlank { "video/mp4" },
                voiceDuration = anim.duration.takeIf { it > 0 },
                thumbFile = anim.thumbnail?.file,
                isAnimation = true
            )
            content.caption.text to media
        }
        is MessageVideoNote -> {
            val vn = content.videoNote
            val media = fromFile(
                file = vn.video,
                kind = AttachmentKind.VIDEO,
                name = "videonote_${vn.video.id}.mp4",
                mime = "video/mp4",
                voiceDuration = vn.duration.takeIf { it > 0 },
                thumbFile = vn.thumbnail?.file
            )
            "" to media
        }
        is MessageSticker -> {
            val st = content.sticker
            val format = st.format
            val media = when (format) {
                is StickerFormatWebm -> fromFile(
                    file = st.sticker,
                    kind = AttachmentKind.VIDEO,
                    name = "sticker_${st.sticker.id}.webm",
                    mime = "video/webm",
                    thumbFile = st.thumbnail?.file,
                    isSticker = true
                )
                is StickerFormatTgs -> fromFile(
                    file = st.thumbnail?.file ?: st.sticker,
                    kind = AttachmentKind.IMAGE,
                    name = "sticker_${st.sticker.id}.webp",
                    mime = "image/webp",
                    thumbFile = st.thumbnail?.file,
                    isSticker = true
                )
                else -> fromFile(
                    file = st.sticker,
                    kind = AttachmentKind.IMAGE,
                    name = "sticker_${st.sticker.id}.webp",
                    mime = "image/webp",
                    thumbFile = st.thumbnail?.file,
                    isSticker = true
                )
            }
            st.emoji to media
        }
        is MessageAudio -> {
            val a = content.audio
            val media = fromFile(
                file = a.audio,
                kind = AttachmentKind.AUDIO,
                name = a.fileName.ifBlank { a.title.ifBlank { "audio_${a.audio.id}.mp3" } },
                mime = a.mimeType.ifBlank { "audio/mpeg" },
                voiceDuration = a.duration
            )
            content.caption.text to media
        }
        is MessageDocument -> {
            val d = content.document
            val media = fromFile(
                file = d.document,
                kind = AttachmentKind.DOCUMENT,
                name = d.fileName.ifBlank { "document_${d.document.id}" },
                mime = d.mimeType.ifBlank { "application/octet-stream" }
            )
            content.caption.text to media
        }
        is MessageVoiceNote -> {
            val vn = content.voiceNote
            val media = fromFile(
                file = vn.voice,
                kind = AttachmentKind.VOICE,
                name = "voice_${vn.voice.id}.ogg",
                mime = vn.mimeType.ifBlank { "audio/ogg" },
                voiceDuration = vn.duration
            )
            content.caption.text to media
        }
        is MessageLocation -> "Location: ${content.location.latitude}, ${content.location.longitude}" to null
        is MessageContact -> "Contact: ${content.contact.firstName} ${content.contact.lastName} (${content.contact.phoneNumber})".trim() to null
        is MessagePoll -> "" to null
        else -> describeMessageContent(content) to null
    }

    private fun fromFile(
        file: File,
        kind: AttachmentKind,
        name: String,
        mime: String,
        voiceDuration: Int? = null,
        thumbFile: File? = null,
        isSticker: Boolean = false,
        isAnimation: Boolean = false,
        supportsStreaming: Boolean = false,
        videoWidth: Int = 0,
        videoHeight: Int = 0
    ): TdLibMediaAttachment {
        val total = maxOf(file.expectedSize, file.size)
        return TdLibMediaAttachment(
            fileId = file.id,
            kind = kind,
            fileName = name,
            mimeType = mime,
            expectedSizeBytes = total,
            localPath = completedFilePath(file),
            isDownloadingActive = file.local.isDownloadingActive,
            isDownloadingCompleted = file.local.isDownloadingCompleted,
            downloadedBytes = file.local.downloadedSize,
            isUploadingActive = file.remote.isUploadingActive,
            isUploadingCompleted = file.remote.isUploadingCompleted,
            uploadedBytes = file.remote.uploadedSize,
            voiceDurationSec = voiceDuration,
            thumbnailFileId = thumbFile?.id,
            thumbnailLocalPath = completedFilePath(thumbFile),
            isSticker = isSticker,
            isAnimation = isAnimation,
            supportsStreaming = supportsStreaming,
            videoWidth = videoWidth,
            videoHeight = videoHeight
        )
    }
}
