package com.example.core.tdlib.security

import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.core.tdlib.config.TdLibStorageLayout
import com.example.core.tdlib.di.TdLibKeysDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages per-account 32-byte encryption keys passed to TDLib's `setTdlibParameters`.
 */
interface TdLibKeyStore {
    suspend fun getOrCreateKey(accountId: String = TdLibStorageLayout.DEFAULT_ACCOUNT_ID): ByteArray
    suspend fun clearKey(accountId: String = TdLibStorageLayout.DEFAULT_ACCOUNT_ID)
    suspend fun clearAllKeys()
}

/**
 * Acquires the account's 32-byte database encryption key, passes it to [block], and always
 * wipes the returned byte array in a `finally` block (including on exception or cancellation).
 */
suspend inline fun <T> TdLibKeyStore.useKey(
    accountId: String = TdLibStorageLayout.DEFAULT_ACCOUNT_ID,
    block: (ByteArray) -> T
): T {
    val key = getOrCreateKey(accountId)
    return try {
        require(key.size == TdLibDatabaseKeyManager.KEY_LENGTH_BYTES) {
            "TDLib database encryption key must be exactly ${TdLibDatabaseKeyManager.KEY_LENGTH_BYTES} bytes."
        }
        block(key)
    } finally {
        key.fill(0)
    }
}

/**
 * `Mutex`-guarded manager that generates 32-byte `SecureRandom` per-account keys and persists
 * them wrapped with [TdLibCipher] inside a dedicated Preferences DataStore.
 */
@Singleton
class TdLibDatabaseKeyManager @Inject constructor(
    @TdLibKeysDataStore private val dataStore: DataStore<Preferences>,
    private val cipher: TdLibCipher
) : TdLibKeyStore {

    private val keyMutex = Mutex()
    private val secureRandom = SecureRandom()

    override suspend fun getOrCreateKey(accountId: String): ByteArray = keyMutex.withLock {
        val prefKey = preferenceKeyFor(accountId)
        val encoded = dataStore.data.first()[prefKey]
        if (!encoded.isNullOrBlank()) {
            val wrapped = runCatching { Base64.decode(encoded, Base64.NO_WRAP) }.getOrNull()
            if (wrapped != null) {
                val unwrapped = cipher.decryptBytes(wrapped)
                if (unwrapped != null) {
                    if (unwrapped.size == KEY_LENGTH_BYTES) {
                        return@withLock unwrapped
                    }
                    unwrapped.fill(0)
                }
            }
        }

        val freshKey = ByteArray(KEY_LENGTH_BYTES)
        secureRandom.nextBytes(freshKey)
        try {
            val wrapped = cipher.encryptBytes(freshKey)
            val encodedWrapped = Base64.encodeToString(wrapped, Base64.NO_WRAP)
            dataStore.edit { prefs -> prefs[prefKey] = encodedWrapped }
            freshKey
        } catch (t: Throwable) {
            freshKey.fill(0)
            throw t
        }
    }

    override suspend fun clearKey(accountId: String) {
        keyMutex.withLock {
            val prefKey = preferenceKeyFor(accountId)
            dataStore.edit { prefs -> prefs.remove(prefKey) }
        }
    }

    override suspend fun clearAllKeys() {
        keyMutex.withLock {
            dataStore.edit { prefs -> prefs.clear() }
        }
    }

    private fun preferenceKeyFor(accountId: String): Preferences.Key<String> {
        val dirKey = TdLibStorageLayout.sanitizeAccountDirectoryKey(accountId)
        return if (dirKey == TdLibStorageLayout.DEFAULT_ACCOUNT_ID) {
            KEY_DEFAULT
        } else {
            stringPreferencesKey("${KEY_PREFIX}_$dirKey")
        }
    }

    companion object {
        const val KEY_LENGTH_BYTES = 32
        private const val KEY_PREFIX = "tdlib_module_db_key_enc"
        private val KEY_DEFAULT = stringPreferencesKey(KEY_PREFIX)
    }
}
