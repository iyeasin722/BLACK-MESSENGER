package com.example.core.security

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.core.model.ThemePreference
import com.example.core.model.UserProfilePrefs
import com.example.core.tdlib.config.TdLibStorageLayout
import com.example.tdlib.TdLibEnvironmentProvider
import com.example.tdlib.TelegramAccountSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

interface TdLibEncryptionKeyProvider {
    suspend fun getOrCreateTdLibDbEncryptionKey(): ByteArray
    suspend fun clearTdLibEncryptionKey()
}

interface MultiAccountStore {
    val accountsFlow: Flow<List<TelegramAccountSummary>>
    val activeAccountIdFlow: Flow<String>
    suspend fun getActiveAccountId(): String
    suspend fun setActiveAccountId(accountId: String)
    suspend fun upsertAccount(account: TelegramAccountSummary)
    suspend fun removeAccount(accountId: String)
    suspend fun getOrCreateDbKeyForAccount(accountId: String): ByteArray
    suspend fun clearDbKeyForAccount(accountId: String)
}

interface AppLockPayloadStore {
    val appLockHashEncFlow: Flow<String?>
    val autoLockOnBackgroundFlow: Flow<Boolean>
    suspend fun setAppLockPayload(plainSaltAndHash: String)
    suspend fun getDecryptedAppLockPayload(): String?
    suspend fun clearAppLockPayload()
    suspend fun setAutoLockOnBackground(enabled: Boolean)
}

internal class InMemoryMultiAccountStore(
    private val keyProvider: TdLibEncryptionKeyProvider
) : MultiAccountStore {
    private val _accounts = MutableStateFlow<List<TelegramAccountSummary>>(emptyList())
    private val _activeAccountId = MutableStateFlow(TdLibEnvironmentProvider.DEFAULT_ACCOUNT_ID)

    override val accountsFlow: Flow<List<TelegramAccountSummary>> = _accounts.asStateFlow()
    override val activeAccountIdFlow: Flow<String> = _activeAccountId.asStateFlow()

    override suspend fun getActiveAccountId(): String = _activeAccountId.value

    override suspend fun setActiveAccountId(accountId: String) {
        _activeAccountId.value = accountId
    }

    override suspend fun upsertAccount(account: TelegramAccountSummary) {
        val current = _accounts.value.toMutableList()
        val existingIdx = current.indexOfFirst {
            it.accountId == account.accountId || (account.userId != 0L && it.userId == account.userId)
        }
        if (existingIdx >= 0) {
            current[existingIdx] = account
        } else {
            current.add(account)
        }
        _accounts.value = current
    }

    override suspend fun removeAccount(accountId: String) {
        _accounts.value = _accounts.value.filterNot { it.accountId == accountId }
    }

    override suspend fun getOrCreateDbKeyForAccount(accountId: String): ByteArray =
        keyProvider.getOrCreateTdLibDbEncryptionKey()

    override suspend fun clearDbKeyForAccount(accountId: String) {
        keyProvider.clearTdLibEncryptionKey()
    }
}

@Singleton
class SecureTokenStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val cryptoManager: KeystoreCryptoManager
) : TdLibEncryptionKeyProvider, MultiAccountStore, AppLockPayloadStore {

    private val accountJson = Json { ignoreUnknownKeys = true }
    private val keyMutex = Mutex()

    val onboardingCompletedFlow: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_ONBOARDING_DONE] ?: false
    }

    val permissionsCompletedFlow: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_PERMISSIONS_DONE] ?: false
    }

    val themePreferenceFlow: Flow<ThemePreference> = dataStore.data.map { prefs ->
        val raw = prefs[KEY_THEME] ?: ThemePreference.DARK.name
        runCatching { ThemePreference.valueOf(raw) }.getOrDefault(ThemePreference.DARK)
    }

    override val appLockHashEncFlow: Flow<String?> = dataStore.data.map { prefs ->
        prefs[KEY_APP_LOCK_HASH_ENC]?.takeIf { it.isNotBlank() }
    }

    override val autoLockOnBackgroundFlow: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_AUTO_LOCK_BG] ?: true
    }

    val userProfilePrefsFlow: Flow<UserProfilePrefs> = dataStore.data.map { prefs ->
        UserProfilePrefs(
            displayName = prefs[KEY_PROFILE_NAME] ?: "Yeasin Ali",
            bio = prefs[KEY_PROFILE_BIO] ?: "Your App. Telegram's Infrastructure.",
            messageAlertsEnabled = prefs[KEY_NOTIF_MESSAGES] ?: true,
            uploadNotificationsEnabled = prefs[KEY_NOTIF_UPLOADS] ?: true,
            inAppSoundsEnabled = prefs[KEY_NOTIF_SOUNDS] ?: true
        )
    }

    override val accountsFlow: Flow<List<TelegramAccountSummary>> = dataStore.data.map { prefs ->
        val raw = prefs[KEY_SAVED_ACCOUNTS_JSON].orEmpty()
        if (raw.isBlank()) {
            emptyList()
        } else {
            runCatching { accountJson.decodeFromString<List<TelegramAccountSummary>>(raw) }
                .getOrDefault(emptyList())
        }
    }

    override val activeAccountIdFlow: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_ACTIVE_ACCOUNT_ID]?.takeIf { it.isNotBlank() }
            ?: TdLibEnvironmentProvider.DEFAULT_ACCOUNT_ID
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[KEY_ONBOARDING_DONE] = completed }
    }

    suspend fun setPermissionsCompleted(completed: Boolean) {
        dataStore.edit { it[KEY_PERMISSIONS_DONE] = completed }
    }

    suspend fun setThemePreference(preference: ThemePreference) {
        dataStore.edit { it[KEY_THEME] = preference.name }
    }

    override suspend fun setAppLockPayload(plainSaltAndHash: String) {
        val sealed = cryptoManager.encrypt(plainSaltAndHash)
        dataStore.edit { it[KEY_APP_LOCK_HASH_ENC] = sealed }
    }

    override suspend fun getDecryptedAppLockPayload(): String? {
        val sealed = appLockHashEncFlow.first() ?: return null
        return cryptoManager.decrypt(sealed)?.takeIf { it.isNotBlank() }
    }

    override suspend fun clearAppLockPayload() {
        dataStore.edit { it.remove(KEY_APP_LOCK_HASH_ENC) }
    }

    override suspend fun setAutoLockOnBackground(enabled: Boolean) {
        dataStore.edit { it[KEY_AUTO_LOCK_BG] = enabled }
    }

    suspend fun updateProfile(displayName: String, bio: String) {
        dataStore.edit { prefs ->
            prefs[KEY_PROFILE_NAME] = displayName.trim().ifBlank { "Yeasin Ali" }
            prefs[KEY_PROFILE_BIO] = bio.trim()
        }
    }

    suspend fun updateNotificationSettings(
        messageAlerts: Boolean,
        uploadAlerts: Boolean,
        inAppSounds: Boolean
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_NOTIF_MESSAGES] = messageAlerts
            prefs[KEY_NOTIF_UPLOADS] = uploadAlerts
            prefs[KEY_NOTIF_SOUNDS] = inAppSounds
        }
    }

    override suspend fun getActiveAccountId(): String = activeAccountIdFlow.first()

    override suspend fun setActiveAccountId(accountId: String) {
        val cleaned = accountId.ifBlank { TdLibEnvironmentProvider.DEFAULT_ACCOUNT_ID }
        dataStore.edit { it[KEY_ACTIVE_ACCOUNT_ID] = cleaned }
    }

    override suspend fun upsertAccount(account: TelegramAccountSummary) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_SAVED_ACCOUNTS_JSON]?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { accountJson.decodeFromString<List<TelegramAccountSummary>>(raw) }
                    .getOrDefault(emptyList())
            }?.toMutableList() ?: mutableListOf()

            val existingIdx = current.indexOfFirst {
                it.accountId == account.accountId || (account.userId != 0L && it.userId == account.userId)
            }
            if (existingIdx >= 0) {
                current[existingIdx] = account
            } else {
                current.add(account)
            }
            prefs[KEY_SAVED_ACCOUNTS_JSON] = accountJson.encodeToString(current)
        }
    }

    override suspend fun removeAccount(accountId: String) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_SAVED_ACCOUNTS_JSON]?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { accountJson.decodeFromString<List<TelegramAccountSummary>>(raw) }
                    .getOrDefault(emptyList())
            }.orEmpty()
            val updated = current.filterNot { it.accountId == accountId }
            prefs[KEY_SAVED_ACCOUNTS_JSON] = accountJson.encodeToString(updated)
        }
    }

    override suspend fun getOrCreateTdLibDbEncryptionKey(): ByteArray =
        getOrCreateKeyForPreference(KEY_TDLIB_DB_KEY_ENC)

    override suspend fun clearTdLibEncryptionKey() {
        keyMutex.withLock {
            dataStore.edit { it.remove(KEY_TDLIB_DB_KEY_ENC) }
        }
    }

    override suspend fun getOrCreateDbKeyForAccount(accountId: String): ByteArray =
        getOrCreateKeyForPreference(dbKeyPreferenceFor(accountId))

    override suspend fun clearDbKeyForAccount(accountId: String) {
        val prefKey = dbKeyPreferenceFor(accountId)
        keyMutex.withLock {
            dataStore.edit { it.remove(prefKey) }
        }
    }

    private fun dbKeyPreferenceFor(accountId: String): Preferences.Key<String> {
        val normalized = TdLibStorageLayout.sanitizeAccountDirectoryKey(accountId)
        return if (normalized == TdLibEnvironmentProvider.DEFAULT_ACCOUNT_ID) {
            KEY_TDLIB_DB_KEY_ENC
        } else {
            stringPreferencesKey("tdlib_db_encryption_key_enc_$normalized")
        }
    }

    private suspend fun getOrCreateKeyForPreference(prefKey: Preferences.Key<String>): ByteArray =
        keyMutex.withLock {
            val prefs = dataStore.data.first()
            val encryptedB64 = prefs[prefKey]
            if (!encryptedB64.isNullOrBlank()) {
                val decrypted = cryptoManager.decrypt(encryptedB64)
                if (!decrypted.isNullOrBlank()) {
                    val decoded = runCatching {
                        android.util.Base64.decode(decrypted, android.util.Base64.NO_WRAP)
                    }.getOrNull()
                    if (decoded != null) {
                        if (decoded.size == 32) {
                            return@withLock decoded
                        }
                        decoded.fill(0)
                    }
                }
            }
            val freshKey = ByteArray(32)
            java.security.SecureRandom().nextBytes(freshKey)
            try {
                val rawB64 = android.util.Base64.encodeToString(freshKey, android.util.Base64.NO_WRAP)
                val sealed = cryptoManager.encrypt(rawB64)
                dataStore.edit { it[prefKey] = sealed }
                freshKey
            } catch (t: Throwable) {
                freshKey.fill(0)
                throw t
            }
        }

    private companion object {
        val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_completed")
        val KEY_PERMISSIONS_DONE = booleanPreferencesKey("permissions_step_completed")
        val KEY_THEME = stringPreferencesKey("theme_preference")
        val KEY_TDLIB_DB_KEY_ENC = stringPreferencesKey("tdlib_db_encryption_key_enc")
        val KEY_ACTIVE_ACCOUNT_ID = stringPreferencesKey("active_tdlib_account_id")
        val KEY_SAVED_ACCOUNTS_JSON = stringPreferencesKey("saved_tdlib_accounts_json")
        val KEY_PROFILE_NAME = stringPreferencesKey("profile_display_name")
        val KEY_PROFILE_BIO = stringPreferencesKey("profile_bio")
        val KEY_NOTIF_MESSAGES = booleanPreferencesKey("notif_messages")
        val KEY_NOTIF_UPLOADS = booleanPreferencesKey("notif_uploads")
        val KEY_NOTIF_SOUNDS = booleanPreferencesKey("notif_sounds")
        val KEY_APP_LOCK_HASH_ENC = stringPreferencesKey("app_lock_passcode_hash_enc")
        val KEY_AUTO_LOCK_BG = booleanPreferencesKey("app_lock_auto_bg")
    }
}
