package com.example

import androidx.room.Entity
import com.example.core.data.local.BmChatFolderEntity
import com.example.core.data.local.BmCustomChatEntity
import com.example.core.data.local.BmCustomMessageEntity
import com.example.core.data.local.BmFolderChatRefEntity
import com.example.core.data.local.RoomTelegramLocalCacheStore
import com.example.core.data.local.TgAccountCacheEntity
import com.example.core.data.local.TgCacheDao
import com.example.core.data.local.TgChatCacheEntity
import com.example.core.data.local.TgMessageCacheEntity
import com.example.core.data.local.TgUserCacheEntity
import com.example.core.data.local.UploadTaskEntity
import com.example.core.security.InMemoryMultiAccountStore
import com.example.tdlib.TdLibChat
import com.example.tdlib.TdLibMessage
import com.example.tdlib.TelegramRepository
import dev.g000sha256.tdl.dto.AuthorizationStateClosed
import dev.g000sha256.tdl.dto.AuthorizationStateLoggingOut
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import dev.g000sha256.tdl.dto.MessageText
import dev.g000sha256.tdl.dto.FormattedText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class RoomSchemaIsolationTest {

    @Test
    fun `tg cache mirrors multi-account TDLib chats and cascades deletion per account without affecting other accounts`() = runTest {
        val fakeDao = InMemoryFkEnforcingTgCacheDao()
        val cacheStore = RoomTelegramLocalCacheStore(fakeDao)

        val driver1 = FakeTdLibSessionDriver().apply {
            meUser = TdLibTestFactories.makeUser(101L, "Account", "One", "acct1", "8801711111111")
            chatsById[10L] = TdLibTestFactories.makeChat(10L, "Private Thread One", unreadCount = 2)
        }
        val driver2 = FakeTdLibSessionDriver().apply {
            meUser = TdLibTestFactories.makeUser(202L, "Account", "Two", "acct2", "8801822222222")
            chatsById[20L] = TdLibTestFactories.makeChat(20L, "Work Thread Two", unreadCount = 4)
        }
        val driverQueue = ArrayDeque(listOf(driver1, driver2, FakeTdLibSessionDriver()))

        val env = FakeTdLibEnvironmentProvider()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = env,
            driverFactory = FakeTdLibSessionDriverFactory { driverQueue.removeFirst() },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            accountStore = InMemoryMultiAccountStore(keyProvider),
            localCacheStore = cacheStore
        )

        // Log in Account 1 & open chat 10L
        repo.initializeClient()
        driver1.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver1.emitAuthState(AuthorizationStateReady())
        val acct1Id = repo.activeAccountId.value

        driver1.historyByChatAndFromId[10L to 0L] = listOf(
            TdLibTestFactories.makeMessage(
                id = 500L,
                chatId = 10L,
                senderUserId = 101L,
                isOutgoing = true,
                text = "Hello from Acct 1"
            )
        )
        assertTrue(repo.openChat(10L).isSuccess)

        // Switch to Account 2 & log in
        assertTrue(repo.startAddAccount().isSuccess)
        val acct2Id = repo.activeAccountId.value
        driver2.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver2.emitAuthState(AuthorizationStateReady())

        // Verify both accounts exist in isolated tg_* rows
        assertEquals(listOf("Private Thread One"), fakeDao.chatsFor(acct1Id).map { it.title })
        assertEquals(listOf("Hello from Acct 1"), fakeDao.messagesFor(acct1Id, 10L).map { it.textBody })
        assertEquals(listOf("Work Thread Two"), fakeDao.chatsFor(acct2Id).map { it.title })

        // Verify Account 2 update does not mark Account 1 active
        assertFalse(fakeDao.account(acct1Id)!!.isActive)
        assertTrue(fakeDao.account(acct2Id)!!.isActive)

        // Remove inactive Account 1 -> cascades Account 1 rows only
        assertTrue(repo.removeAccount(acct1Id).isSuccess)
        assertNull(fakeDao.account(acct1Id))
        assertTrue(fakeDao.chatsFor(acct1Id).isEmpty())
        assertTrue(fakeDao.messagesFor(acct1Id, 10L).isEmpty())

        // Account 2 stays intact
        assertEquals(listOf("Work Thread Two"), fakeDao.chatsFor(acct2Id).map { it.title })

        // Remove Account 2 via logout -> closed
        assertTrue(repo.removeAccount(acct2Id).isSuccess)
        driver2.emitAuthState(AuthorizationStateLoggingOut())
        driver2.emitAuthState(AuthorizationStateClosed())
        assertNull(fakeDao.account(acct2Id))
        assertTrue(fakeDao.chatsFor(acct2Id).isEmpty())

        scope.cancel()
    }

    @Test
    fun `RoomTelegramLocalCacheStore creates missing parent rows before inserting messages so FK constraints never fail`() = runTest {
        val fakeDao = InMemoryFkEnforcingTgCacheDao()
        val store = RoomTelegramLocalCacheStore(fakeDao)

        // Even if upsertMessages fires before account or chat cache rows are inserted, parent rows are created safely.
        store.upsertMessages(
            accountId = "acct_race",
            chatId = 999L,
            messages = listOf(
                TdLibMessage(
                    id = 1L,
                    chatId = 999L,
                    senderName = "Alice",
                    isOutgoing = false,
                    text = "Hi",
                    dateSec = 1700000000
                )
            )
        )

        assertEquals(1, fakeDao.messagesFor("acct_race", 999L).size)
        assertEquals(1, fakeDao.chatsFor("acct_race").size)

        // Upserting the full chat summary updates the chat without deleting its child messages.
        store.upsertChats(
            accountId = "acct_race",
            chats = listOf(
                TdLibChat(
                    id = 999L,
                    title = "Alice",
                    chatType = com.example.core.model.ChatType.PRIVATE,
                    subtitle = "@alice",
                    lastMessagePreview = "Hi",
                    lastMessageDateSec = 1700000000,
                    unreadCount = 1
                )
            )
        )
        assertEquals("Alice", fakeDao.chatsFor("acct_race").single().title)
        assertEquals(1, fakeDao.messagesFor("acct_race", 999L).size)
    }

    @Test
    fun `exported Room v5 schema enforces tg_ and bm_ naming prefixes and zero cross-system foreign keys`() {
        val schemaFile = listOf(
            File("schemas/com.example.core.data.local.BlackMessengerDatabase/5.json"),
            File("app/schemas/com.example.core.data.local.BlackMessengerDatabase/5.json")
        ).firstOrNull { it.exists() }
        requireNotNull(schemaFile) { "Expected exported Room v5 schema JSON to exist." }

        val root = Json.parseToJsonElement(schemaFile.readText()).jsonObject
        val entities = root["database"]!!.jsonObject["entities"]!!.jsonArray
        val tableNames = entities.map { it.jsonObject["tableName"]!!.jsonPrimitive.content }.toSet()

        assertEquals(
            setOf(
                "tg_accounts",
                "tg_users",
                "tg_chats",
                "tg_messages",
                "bm_custom_chats",
                "bm_custom_messages",
                "bm_chat_folders",
                "bm_folder_chat_refs",
                "bm_upload_tasks",
                "bm_video_library",
                "bm_video_playback",
                "bm_video_folders"
            ),
            tableNames
        )

        val tgTables = tableNames.filter { it.startsWith("tg_") }.toSet()
        val bmEntities = entities.filter {
            it.jsonObject["tableName"]!!.jsonPrimitive.content.startsWith("bm_")
        }
        bmEntities.forEach { entityObj ->
            val name = entityObj.jsonObject["tableName"]!!.jsonPrimitive.content
            val fks = entityObj.jsonObject["foreignKeys"]?.jsonArray.orEmpty()
            val fkTargets = fks.map { it.jsonObject["table"]!!.jsonPrimitive.content }
            assertTrue(
                "BLACK table $name must not reference tg_* tables via hard foreign keys",
                fkTargets.none { it in tgTables }
            )
        }
    }

    @Test
    fun `offline startup hydrates cached tg_chats and tg_messages before TDLib AuthorizationStateReady`() = runTest {
        val fakeDao = InMemoryFkEnforcingTgCacheDao()
        val cacheStore = RoomTelegramLocalCacheStore(fakeDao)
        val env = FakeTdLibEnvironmentProvider()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val accountStore = InMemoryMultiAccountStore(keyProvider)
        val activeAccountId = accountStore.getActiveAccountId()

        cacheStore.upsertAccountCache(
            TgAccountCacheEntity(
                accountId = activeAccountId,
                tgUserId = 777L,
                displayName = "Cached User",
                phoneMasked = "+8801***99",
                username = "cached_user",
                profilePhotoPath = null,
                unreadTotal = 2,
                isActive = true
            )
        )
        cacheStore.upsertChats(
            accountId = activeAccountId,
            chats = listOf(
                TdLibChat(
                    id = 88L,
                    title = "Saved Offline Chat",
                    chatType = com.example.core.model.ChatType.PRIVATE,
                    subtitle = "@offline",
                    lastMessagePreview = "Cached hello",
                    lastMessageDateSec = 1700001000,
                    unreadCount = 2
                )
            )
        )
        cacheStore.upsertMessages(
            accountId = activeAccountId,
            chatId = 88L,
            messages = listOf(
                TdLibMessage(
                    id = 9001L,
                    chatId = 88L,
                    senderName = "Offline Peer",
                    isOutgoing = false,
                    text = "Cached hello",
                    dateSec = 1700001000
                )
            )
        )

        val driver = FakeTdLibSessionDriver()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = env,
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            accountStore = accountStore,
            localCacheStore = cacheStore
        )

        // Before TDLib emits AuthorizationStateReady, cached chats and messages hydrate immediately
        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
        assertEquals(listOf("Saved Offline Chat"), repo.chats.value.map { it.title })

        repo.hydrateCachedMessages(88L)
        assertEquals(listOf("Cached hello"), repo.messagesByChat.value[88L]?.map { it.text })

        scope.cancel()
    }

    /**
     * In-memory DAO enforcing SQLite Foreign Key constraints on insert/upsert and CASCADE on delete.
     */
    private class InMemoryFkEnforcingTgCacheDao : TgCacheDao {
        private val accountRows = linkedMapOf<String, TgAccountCacheEntity>()
        private val userRows = linkedMapOf<Pair<String, Long>, TgUserCacheEntity>()
        private val chatRows = linkedMapOf<Pair<String, Long>, TgChatCacheEntity>()
        private val messageRows = linkedMapOf<Triple<String, Long, Long>, TgMessageCacheEntity>()
        private val tick = MutableStateFlow(0)

        fun account(id: String): TgAccountCacheEntity? = accountRows[id]
        fun chatsFor(accountId: String): List<TgChatCacheEntity> = chatRows.values.filter { it.accountId == accountId }
        fun messagesFor(accountId: String, chatId: Long): List<TgMessageCacheEntity> =
            messageRows.values.filter { it.accountId == accountId && it.chatId == chatId }

        override suspend fun getAccount(accountId: String): TgAccountCacheEntity? = accountRows[accountId]

        override fun observeAccounts(): Flow<List<TgAccountCacheEntity>> =
            tick.map { accountRows.values.toList() }

        override suspend fun insertAccountIfMissing(account: TgAccountCacheEntity) {
            if (!accountRows.containsKey(account.accountId)) {
                accountRows[account.accountId] = account
                tick.value++
            }
        }

        override suspend fun upsertAccount(account: TgAccountCacheEntity) {
            accountRows[account.accountId] = account
            tick.value++
        }

        override suspend fun markActiveAccount(activeAccountId: String) {
            accountRows.keys.toList().forEach { id ->
                accountRows[id] = accountRows[id]!!.copy(isActive = id == activeAccountId)
            }
            tick.value++
        }

        override suspend fun deleteAccountCascade(accountId: String) {
            accountRows.remove(accountId)
            userRows.keys.removeAll { it.first == accountId }
            chatRows.keys.removeAll { it.first == accountId }
            messageRows.keys.removeAll { it.first == accountId }
            tick.value++
        }

        override fun observeUsers(accountId: String): Flow<List<TgUserCacheEntity>> =
            tick.map { userRows.values.filter { it.accountId == accountId } }

        override fun observeContacts(accountId: String): Flow<List<TgUserCacheEntity>> =
            tick.map { userRows.values.filter { it.accountId == accountId && it.isContact } }

        override suspend fun upsertUsers(users: List<TgUserCacheEntity>) {
            users.forEach { u ->
                require(accountRows.containsKey(u.accountId)) { "FK violation: missing tg_accounts(${u.accountId})" }
                userRows[u.accountId to u.userId] = u
            }
            tick.value++
        }

        override fun observeChats(accountId: String): Flow<List<TgChatCacheEntity>> =
            tick.map { chatsFor(accountId) }

        override suspend fun getChatsSnapshot(accountId: String): List<TgChatCacheEntity> =
            chatsFor(accountId).sortedWith(
                compareByDescending<TgChatCacheEntity> { it.isPinned }
                    .thenByDescending { it.orderRank }
                    .thenByDescending { it.lastMessageDateSec }
            )

        override suspend fun insertChatIfMissing(chat: TgChatCacheEntity) {
            require(accountRows.containsKey(chat.accountId)) { "FK violation: missing tg_accounts(${chat.accountId})" }
            val key = chat.accountId to chat.chatId
            if (!chatRows.containsKey(key)) {
                chatRows[key] = chat
                tick.value++
            }
        }

        override suspend fun upsertChats(chats: List<TgChatCacheEntity>) {
            chats.forEach { c ->
                require(accountRows.containsKey(c.accountId)) { "FK violation: missing tg_accounts(${c.accountId})" }
                chatRows[c.accountId to c.chatId] = c
            }
            tick.value++
        }

        override suspend fun deleteChat(accountId: String, chatId: Long) {
            chatRows.remove(accountId to chatId)
            messageRows.keys.removeAll { it.first == accountId && it.second == chatId }
            tick.value++
        }

        override fun observeMessagesForChat(accountId: String, chatId: Long): Flow<List<TgMessageCacheEntity>> =
            tick.map { messagesFor(accountId, chatId) }

        override suspend fun getMessagesSnapshot(accountId: String, chatId: Long): List<TgMessageCacheEntity> =
            messagesFor(accountId, chatId).sortedBy { it.messageId }

        override suspend fun searchMessagesInChat(
            accountId: String,
            chatId: Long,
            query: String,
            limit: Int
        ): List<TgMessageCacheEntity> = messagesFor(accountId, chatId)
            .filter { it.textBody.contains(query, ignoreCase = true) }
            .take(limit)

        override suspend fun searchMessagesAcrossChats(
            accountId: String,
            query: String,
            limit: Int
        ): List<TgMessageCacheEntity> = messageRows.values
            .filter { it.accountId == accountId && it.textBody.contains(query, ignoreCase = true) }
            .sortedByDescending { it.dateSec }
            .take(limit)

        override suspend fun upsertMessages(messages: List<TgMessageCacheEntity>) {
            messages.forEach { m ->
                require(chatRows.containsKey(m.accountId to m.chatId)) {
                    "FK violation: missing tg_chats(${m.accountId}, ${m.chatId})"
                }
                messageRows[Triple(m.accountId, m.chatId, m.messageId)] = m
            }
            tick.value++
        }

        override suspend fun deleteMessages(accountId: String, chatId: Long, messageIds: List<Long>) {
            messageIds.forEach { id -> messageRows.remove(Triple(accountId, chatId, id)) }
            tick.value++
        }
    }
}
