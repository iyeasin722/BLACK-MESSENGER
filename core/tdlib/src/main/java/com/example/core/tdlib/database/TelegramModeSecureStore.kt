package com.example.core.tdlib.database

import com.example.core.tdlib.database.dao.TdChatDraftDao
import com.example.core.tdlib.database.dao.TdFileTransferDao
import com.example.core.tdlib.database.dao.TdSessionDao
import com.example.core.tdlib.database.dao.TdSyncCursorDao
import com.example.core.tdlib.database.entity.TdChatDraftEntity
import com.example.core.tdlib.database.entity.TdFileTransferEntity
import com.example.core.tdlib.database.entity.TdSessionEntity
import com.example.core.tdlib.database.entity.TdSyncCursorEntity
import com.example.core.tdlib.security.EncryptedPayloadCodec
import com.example.core.tdlib.wrapper.TdLibDraftRecord
import com.example.core.tdlib.wrapper.TdLibFileTransferRecord
import com.example.core.tdlib.wrapper.TdLibSessionRecord
import com.example.core.tdlib.wrapper.TdLibSyncCursorRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository facade over [TelegramModeDatabase] that transparently encrypts and decrypts
 * sensitive fields (phone numbers and draft text) using [EncryptedPayloadCodec].
 */
interface TelegramModeSecureStore {
    fun observeSessions(): Flow<List<TdLibSessionRecord>>
    fun observeActiveSession(): Flow<TdLibSessionRecord?>
    suspend fun getSession(accountId: String): TdLibSessionRecord?
    suspend fun getAllAccountIds(): List<String>
    suspend fun upsertSession(record: TdLibSessionRecord)
    suspend fun setActiveSession(accountId: String, updatedAtEpochMs: Long)
    suspend fun updateSessionAuthState(accountId: String, authState: String, updatedAtEpochMs: Long)
    suspend fun deleteSession(accountId: String)

    fun observeSyncCursors(accountId: String): Flow<List<TdLibSyncCursorRecord>>
    suspend fun getSyncCursor(accountId: String, chatListType: String): TdLibSyncCursorRecord?
    suspend fun upsertSyncCursor(record: TdLibSyncCursorRecord)

    fun observeDrafts(accountId: String): Flow<List<TdLibDraftRecord>>
    fun observeDraft(accountId: String, chatId: Long): Flow<TdLibDraftRecord?>
    suspend fun getDraft(accountId: String, chatId: Long): TdLibDraftRecord?
    suspend fun upsertDraft(record: TdLibDraftRecord)
    suspend fun deleteDraft(accountId: String, chatId: Long)

    fun observeFileTransfers(accountId: String): Flow<List<TdLibFileTransferRecord>>
    fun observeFileTransfersByStatus(accountId: String, status: String): Flow<List<TdLibFileTransferRecord>>
    suspend fun upsertFileTransfer(record: TdLibFileTransferRecord)
    suspend fun deleteFileTransfer(accountId: String, fileId: Int)

    suspend fun clearAll()
}

@Singleton
class RoomTelegramModeSecureStore @Inject constructor(
    private val sessionDao: TdSessionDao,
    private val syncCursorDao: TdSyncCursorDao,
    private val chatDraftDao: TdChatDraftDao,
    private val fileTransferDao: TdFileTransferDao,
    private val codec: EncryptedPayloadCodec
) : TelegramModeSecureStore {

    override fun observeSessions(): Flow<List<TdLibSessionRecord>> =
        sessionDao.observeAll().map { list -> list.map { it.toRecord() } }

    override fun observeActiveSession(): Flow<TdLibSessionRecord?> =
        sessionDao.observeActive().map { it?.toRecord() }

    override suspend fun getSession(accountId: String): TdLibSessionRecord? =
        sessionDao.getById(accountId)?.toRecord()

    override suspend fun getAllAccountIds(): List<String> = sessionDao.getAllAccountIds()

    override suspend fun upsertSession(record: TdLibSessionRecord) {
        sessionDao.upsert(
            TdSessionEntity(
                accountId = record.accountId,
                tdUserId = record.tdUserId,
                encryptedPhone = codec.encode(record.phoneNumber),
                displayName = record.displayName,
                username = record.username,
                authState = record.authState,
                dbDirName = record.dbDirName,
                isActive = record.isActive,
                createdAtEpochMs = record.createdAtEpochMs,
                updatedAtEpochMs = record.updatedAtEpochMs
            )
        )
    }

    override suspend fun setActiveSession(accountId: String, updatedAtEpochMs: Long) {
        sessionDao.setActiveAccount(accountId, updatedAtEpochMs)
    }

    override suspend fun updateSessionAuthState(
        accountId: String,
        authState: String,
        updatedAtEpochMs: Long
    ) {
        sessionDao.updateAuthState(accountId, authState, updatedAtEpochMs)
    }

    override suspend fun deleteSession(accountId: String) {
        sessionDao.deleteById(accountId)
    }

    override fun observeSyncCursors(accountId: String): Flow<List<TdLibSyncCursorRecord>> =
        syncCursorDao.observeForAccount(accountId).map { list -> list.map { it.toRecord() } }

    override suspend fun getSyncCursor(accountId: String, chatListType: String): TdLibSyncCursorRecord? =
        syncCursorDao.getCursor(accountId, chatListType)?.toRecord()

    override suspend fun upsertSyncCursor(record: TdLibSyncCursorRecord) {
        syncCursorDao.upsert(
            TdSyncCursorEntity(
                accountId = record.accountId,
                chatListType = record.chatListType,
                lastOrder = record.lastOrder,
                lastChatId = record.lastChatId,
                isComplete = record.isComplete,
                updatedAtEpochMs = record.updatedAtEpochMs
            )
        )
    }

    override fun observeDrafts(accountId: String): Flow<List<TdLibDraftRecord>> =
        chatDraftDao.observeForAccount(accountId).map { list -> list.map { it.toRecord() } }

    override fun observeDraft(accountId: String, chatId: Long): Flow<TdLibDraftRecord?> =
        chatDraftDao.observeDraft(accountId, chatId).map { it?.toRecord() }

    override suspend fun getDraft(accountId: String, chatId: Long): TdLibDraftRecord? =
        chatDraftDao.getDraft(accountId, chatId)?.toRecord()

    override suspend fun upsertDraft(record: TdLibDraftRecord) {
        chatDraftDao.upsert(
            TdChatDraftEntity(
                accountId = record.accountId,
                chatId = record.chatId,
                encryptedText = codec.encode(record.text),
                replyToMessageId = record.replyToMessageId,
                updatedAtEpochMs = record.updatedAtEpochMs
            )
        )
    }

    override suspend fun deleteDraft(accountId: String, chatId: Long) {
        chatDraftDao.deleteDraft(accountId, chatId)
    }

    override fun observeFileTransfers(accountId: String): Flow<List<TdLibFileTransferRecord>> =
        fileTransferDao.observeForAccount(accountId).map { list -> list.map { it.toRecord() } }

    override fun observeFileTransfersByStatus(
        accountId: String,
        status: String
    ): Flow<List<TdLibFileTransferRecord>> =
        fileTransferDao.observeByStatus(accountId, status).map { list -> list.map { it.toRecord() } }

    override suspend fun upsertFileTransfer(record: TdLibFileTransferRecord) {
        fileTransferDao.upsert(
            TdFileTransferEntity(
                accountId = record.accountId,
                fileId = record.fileId,
                remoteUniqueId = record.remoteUniqueId,
                localPath = record.localPath,
                expectedSizeBytes = record.expectedSizeBytes,
                downloadedSizeBytes = record.downloadedSizeBytes,
                uploadedSizeBytes = record.uploadedSizeBytes,
                status = record.status,
                mimeType = record.mimeType,
                updatedAtEpochMs = record.updatedAtEpochMs
            )
        )
    }

    override suspend fun deleteFileTransfer(accountId: String, fileId: Int) {
        fileTransferDao.deleteTransfer(accountId, fileId)
    }

    override suspend fun clearAll() {
        fileTransferDao.deleteAll()
        chatDraftDao.deleteAll()
        syncCursorDao.deleteAll()
        sessionDao.deleteAll()
    }

    private fun TdSessionEntity.toRecord(): TdLibSessionRecord = TdLibSessionRecord(
        accountId = accountId,
        tdUserId = tdUserId,
        phoneNumber = codec.decode(encryptedPhone).orEmpty(),
        displayName = displayName,
        username = username,
        authState = authState,
        dbDirName = dbDirName,
        isActive = isActive,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs
    )

    private fun TdSyncCursorEntity.toRecord(): TdLibSyncCursorRecord = TdLibSyncCursorRecord(
        accountId = accountId,
        chatListType = chatListType,
        lastOrder = lastOrder,
        lastChatId = lastChatId,
        isComplete = isComplete,
        updatedAtEpochMs = updatedAtEpochMs
    )

    private fun TdChatDraftEntity.toRecord(): TdLibDraftRecord = TdLibDraftRecord(
        accountId = accountId,
        chatId = chatId,
        text = codec.decode(encryptedText).orEmpty(),
        replyToMessageId = replyToMessageId,
        updatedAtEpochMs = updatedAtEpochMs
    )

    private fun TdFileTransferEntity.toRecord(): TdLibFileTransferRecord = TdLibFileTransferRecord(
        accountId = accountId,
        fileId = fileId,
        remoteUniqueId = remoteUniqueId,
        localPath = localPath,
        expectedSizeBytes = expectedSizeBytes,
        downloadedSizeBytes = downloadedSizeBytes,
        uploadedSizeBytes = uploadedSizeBytes,
        status = status,
        mimeType = mimeType,
        updatedAtEpochMs = updatedAtEpochMs
    )
}

object NoOpTelegramModeSecureStore : TelegramModeSecureStore {
    override fun observeSessions(): Flow<List<TdLibSessionRecord>> = flowOf(emptyList())
    override fun observeActiveSession(): Flow<TdLibSessionRecord?> = flowOf(null)
    override suspend fun getSession(accountId: String): TdLibSessionRecord? = null
    override suspend fun getAllAccountIds(): List<String> = emptyList()
    override suspend fun upsertSession(record: TdLibSessionRecord) {}
    override suspend fun setActiveSession(accountId: String, updatedAtEpochMs: Long) {}
    override suspend fun updateSessionAuthState(accountId: String, authState: String, updatedAtEpochMs: Long) {}
    override suspend fun deleteSession(accountId: String) {}
    override fun observeSyncCursors(accountId: String): Flow<List<TdLibSyncCursorRecord>> = flowOf(emptyList())
    override suspend fun getSyncCursor(accountId: String, chatListType: String): TdLibSyncCursorRecord? = null
    override suspend fun upsertSyncCursor(record: TdLibSyncCursorRecord) {}
    override fun observeDrafts(accountId: String): Flow<List<TdLibDraftRecord>> = flowOf(emptyList())
    override fun observeDraft(accountId: String, chatId: Long): Flow<TdLibDraftRecord?> = flowOf(null)
    override suspend fun getDraft(accountId: String, chatId: Long): TdLibDraftRecord? = null
    override suspend fun upsertDraft(record: TdLibDraftRecord) {}
    override suspend fun deleteDraft(accountId: String, chatId: Long) {}
    override fun observeFileTransfers(accountId: String): Flow<List<TdLibFileTransferRecord>> = flowOf(emptyList())
    override fun observeFileTransfersByStatus(accountId: String, status: String): Flow<List<TdLibFileTransferRecord>> = flowOf(emptyList())
    override suspend fun upsertFileTransfer(record: TdLibFileTransferRecord) {}
    override suspend fun deleteFileTransfer(accountId: String, fileId: Int) {}
    override suspend fun clearAll() {}
}
