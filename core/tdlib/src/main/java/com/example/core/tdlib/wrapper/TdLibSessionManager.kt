package com.example.core.tdlib.wrapper

import android.content.Context
import com.example.core.tdlib.config.TdLibConfig
import com.example.core.tdlib.config.TdLibStorageLayout
import com.example.core.tdlib.database.TelegramModeDatabase
import com.example.core.tdlib.database.TelegramModeSecureStore
import com.example.core.tdlib.security.TdLibKeyStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates Telegram Mode account sessions across [TdLibCoroutineClient],
 * [TdLibStorageLayout], [TdLibKeyStore], and [TelegramModeSecureStore].
 */
@Singleton
class TdLibSessionManager @Inject constructor(
    private val client: TdLibCoroutineClient,
    private val storageLayout: TdLibStorageLayout,
    private val keyStore: TdLibKeyStore,
    private val secureStore: TelegramModeSecureStore
) {
    val activeAccountId: StateFlow<String> get() = client.activeAccountId
    val authStatus: StateFlow<TdLibAuthStatus> get() = client.authStatus
    val connectionStatus: StateFlow<TdLibConnectionStatus> get() = client.connectionStatus

    fun observeSessions(): Flow<List<TdLibSessionRecord>> = secureStore.observeSessions()

    fun observeActiveSession(): Flow<TdLibSessionRecord?> = secureStore.observeActiveSession()

    suspend fun startSession(
        config: TdLibConfig,
        accountId: String = TdLibStorageLayout.DEFAULT_ACCOUNT_ID,
        forceRestart: Boolean = false
    ): TdLibCallResult<Unit> {
        val cleanAccountId = accountId.trim().ifEmpty { TdLibStorageLayout.DEFAULT_ACCOUNT_ID }
        val result = client.start(config = config, accountId = cleanAccountId, forceRestart = forceRestart)
        if (result is TdLibCallResult.Success) {
            val now = System.currentTimeMillis()
            val existing = secureStore.getSession(cleanAccountId)
            val dirs = storageLayout.resolve(cleanAccountId)
            secureStore.upsertSession(
                TdLibSessionRecord(
                    accountId = cleanAccountId,
                    tdUserId = existing?.tdUserId ?: 0L,
                    phoneNumber = existing?.phoneNumber.orEmpty(),
                    displayName = existing?.displayName.orEmpty(),
                    username = existing?.username,
                    authState = client.authStatus.value::class.java.simpleName,
                    dbDirName = dirs.directoryKey,
                    isActive = true,
                    createdAtEpochMs = existing?.createdAtEpochMs ?: now,
                    updatedAtEpochMs = now
                )
            )
            secureStore.setActiveSession(cleanAccountId, now)
        }
        return result
    }

    suspend fun switchSession(
        accountId: String,
        config: TdLibConfig
    ): TdLibCallResult<Unit> = startSession(config = config, accountId = accountId, forceRestart = true)

    suspend fun recordAuthorizedSession(
        accountId: String,
        tdUserId: Long,
        phoneNumber: String,
        displayName: String,
        username: String?
    ) {
        val cleanAccountId = accountId.trim().ifEmpty { TdLibStorageLayout.DEFAULT_ACCOUNT_ID }
        val now = System.currentTimeMillis()
        val existing = secureStore.getSession(cleanAccountId)
        val dirs = storageLayout.resolve(cleanAccountId)
        secureStore.upsertSession(
            TdLibSessionRecord(
                accountId = cleanAccountId,
                tdUserId = tdUserId,
                phoneNumber = phoneNumber,
                displayName = displayName,
                username = username,
                authState = AUTH_STATE_READY,
                dbDirName = dirs.directoryKey,
                isActive = true,
                createdAtEpochMs = existing?.createdAtEpochMs ?: now,
                updatedAtEpochMs = now
            )
        )
        secureStore.setActiveSession(cleanAccountId, now)
    }

    suspend fun updateSessionAuthState(accountId: String, authState: String) {
        val cleanAccountId = accountId.trim().ifEmpty { TdLibStorageLayout.DEFAULT_ACCOUNT_ID }
        secureStore.updateSessionAuthState(cleanAccountId, authState, System.currentTimeMillis())
    }

    suspend fun logOutAndWipe(accountId: String = client.activeAccountId.value): TdLibCallResult<Unit> {
        val cleanAccountId = accountId.trim().ifEmpty { TdLibStorageLayout.DEFAULT_ACCOUNT_ID }
        val logoutResult = if (client.activeAccountId.value == cleanAccountId) {
            val res = client.logOut()
            client.close()
            res
        } else {
            TdLibCallResult.Success(Unit)
        }
        wipeAccountLocalData(cleanAccountId)
        return logoutResult
    }

    suspend fun wipeAccountLocalData(accountId: String) {
        val cleanAccountId = accountId.trim().ifEmpty { TdLibStorageLayout.DEFAULT_ACCOUNT_ID }
        secureStore.deleteSession(cleanAccountId)
        keyStore.clearKey(cleanAccountId)
        storageLayout.deleteAccountDirectories(cleanAccountId)
    }

    suspend fun wipeAllLocalData(context: Context) {
        client.close()
        val knownAccounts = secureStore.getAllAccountIds()
        secureStore.clearAll()
        keyStore.clearAllKeys()
        storageLayout.deleteAccountDirectories(TdLibStorageLayout.DEFAULT_ACCOUNT_ID)
        knownAccounts.forEach { storageLayout.deleteAccountDirectories(it) }
        storageLayout.clearStagingDir()
        TelegramModeDatabase.wipeFiles(context)
    }

    companion object {
        const val AUTH_STATE_READY = "Ready"
    }
}
