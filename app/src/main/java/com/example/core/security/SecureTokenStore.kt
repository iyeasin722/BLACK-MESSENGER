package com.example.core.security

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.core.model.SystemMode
import com.example.core.model.ThemePreference
import com.example.core.model.UserProfilePrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class BlackSessionTokens(
    val accessToken: String,
    val refreshToken: String,
    val username: String,
    val userId: String
)

interface TdLibEncryptionKeyProvider {
    suspend fun getOrCreateTdLibDbEncryptionKey(): ByteArray
    suspend fun clearTdLibEncryptionKey()
}

@Singleton
class SecureTokenStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val cryptoManager: KeystoreCryptoManager
) : TdLibEncryptionKeyProvider {

    val onboardingCompletedFlow: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_ONBOARDING_DONE] ?: false
    }

    val themePreferenceFlow: Flow<ThemePreference> = dataStore.data.map { prefs ->
        val raw = prefs[KEY_THEME] ?: ThemePreference.DARK.name
        runCatching { ThemePreference.valueOf(raw) }.getOrDefault(ThemePreference.DARK)
    }

    val activeModeFlow: Flow<SystemMode> = dataStore.data.map { prefs ->
        val raw = prefs[KEY_ACTIVE_MODE] ?: SystemMode.BLACK.name
        runCatching { SystemMode.valueOf(raw) }.getOrDefault(SystemMode.BLACK)
    }

    val blackBaseUrlFlow: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_BLACK_BASE_URL] ?: DEFAULT_BLACK_API_URL
    }

    val blackUsernameFlow: Flow<String?> = dataStore.data.map { prefs ->
        prefs[KEY_BLACK_USERNAME]
    }

    val userProfilePrefsFlow: Flow<UserProfilePrefs> = dataStore.data.map { prefs ->
        UserProfilePrefs(
            displayName = prefs[KEY_PROFILE_NAME] ?: "Yeasin Ali",
            bio = prefs[KEY_PROFILE_BIO] ?: "Building BLACK MESSENGER · Powered by Yeasin XYZ",
            readReceiptsEnabled = prefs[KEY_PRIVACY_READ_RECEIPTS] ?: true,
            privacyShieldEnabled = prefs[KEY_PRIVACY_SHIELD] ?: true,
            messageAlertsEnabled = prefs[KEY_NOTIF_MESSAGES] ?: true,
            uploadNotificationsEnabled = prefs[KEY_NOTIF_UPLOADS] ?: true,
            inAppSoundsEnabled = prefs[KEY_NOTIF_SOUNDS] ?: true
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[KEY_ONBOARDING_DONE] = completed }
    }

    suspend fun setThemePreference(preference: ThemePreference) {
        dataStore.edit { it[KEY_THEME] = preference.name }
    }

    suspend fun setActiveMode(mode: SystemMode) {
        dataStore.edit { it[KEY_ACTIVE_MODE] = mode.name }
    }

    suspend fun updateProfile(displayName: String, bio: String) {
        dataStore.edit { prefs ->
            prefs[KEY_PROFILE_NAME] = displayName.trim().ifBlank { "Yeasin Ali" }
            prefs[KEY_PROFILE_BIO] = bio.trim()
        }
    }

    suspend fun updatePrivacySettings(readReceipts: Boolean, privacyShield: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_PRIVACY_READ_RECEIPTS] = readReceipts
            prefs[KEY_PRIVACY_SHIELD] = privacyShield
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

    suspend fun setBlackBaseUrl(httpsUrl: String) {
        require(httpsUrl.startsWith("https://")) {
            "Only HTTPS endpoints are permitted for BLACK Backend connections."
        }
        dataStore.edit { it[KEY_BLACK_BASE_URL] = httpsUrl.trimEnd('/') }
    }

    suspend fun saveBlackSession(tokens: BlackSessionTokens) {
        val encAccess = cryptoManager.encrypt(tokens.accessToken)
        val encRefresh = cryptoManager.encrypt(tokens.refreshToken)
        dataStore.edit { prefs ->
            prefs[KEY_BLACK_ACCESS_ENC] = encAccess
            prefs[KEY_BLACK_REFRESH_ENC] = encRefresh
            prefs[KEY_BLACK_USERNAME] = tokens.username
            prefs[KEY_BLACK_USER_ID] = tokens.userId
        }
    }

    suspend fun getBlackSession(): BlackSessionTokens? {
        val prefs = dataStore.data.first()
        val encAccess = prefs[KEY_BLACK_ACCESS_ENC] ?: return null
        val encRefresh = prefs[KEY_BLACK_REFRESH_ENC] ?: return null
        val username = prefs[KEY_BLACK_USERNAME] ?: return null
        val userId = prefs[KEY_BLACK_USER_ID] ?: return null

        val access = cryptoManager.decrypt(encAccess) ?: return null
        val refresh = cryptoManager.decrypt(encRefresh) ?: return null
        return BlackSessionTokens(
            accessToken = access,
            refreshToken = refresh,
            username = username,
            userId = userId
        )
    }

    override suspend fun getOrCreateTdLibDbEncryptionKey(): ByteArray {
        val prefs = dataStore.data.first()
        val encryptedB64 = prefs[KEY_TDLIB_DB_KEY_ENC]
        if (!encryptedB64.isNullOrBlank()) {
            val decrypted = cryptoManager.decrypt(encryptedB64)
            if (!decrypted.isNullOrBlank()) {
                val decoded = runCatching {
                    android.util.Base64.decode(decrypted, android.util.Base64.NO_WRAP)
                }.getOrNull()
                if (decoded != null && decoded.size == 32) {
                    return decoded
                }
            }
        }
        val freshKey = ByteArray(32)
        java.security.SecureRandom().nextBytes(freshKey)
        val rawB64 = android.util.Base64.encodeToString(freshKey, android.util.Base64.NO_WRAP)
        val sealed = cryptoManager.encrypt(rawB64)
        dataStore.edit { it[KEY_TDLIB_DB_KEY_ENC] = sealed }
        return freshKey
    }

    override suspend fun clearTdLibEncryptionKey() {
        dataStore.edit { it.remove(KEY_TDLIB_DB_KEY_ENC) }
    }

    suspend fun clearBlackSession() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_BLACK_ACCESS_ENC)
            prefs.remove(KEY_BLACK_REFRESH_ENC)
            prefs.remove(KEY_BLACK_USERNAME)
            prefs.remove(KEY_BLACK_USER_ID)
        }
    }

    private companion object {
        val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_completed")
        val KEY_THEME = stringPreferencesKey("theme_preference")
        val KEY_ACTIVE_MODE = stringPreferencesKey("active_system_mode")
        val KEY_BLACK_BASE_URL = stringPreferencesKey("black_base_url")
        val KEY_BLACK_ACCESS_ENC = stringPreferencesKey("black_access_enc")
        val KEY_BLACK_REFRESH_ENC = stringPreferencesKey("black_refresh_enc")
        val KEY_BLACK_USERNAME = stringPreferencesKey("black_username")
        val KEY_BLACK_USER_ID = stringPreferencesKey("black_user_id")
        val KEY_TDLIB_DB_KEY_ENC = stringPreferencesKey("tdlib_db_encryption_key_enc")
        val KEY_PROFILE_NAME = stringPreferencesKey("profile_display_name")
        val KEY_PROFILE_BIO = stringPreferencesKey("profile_bio")
        val KEY_PRIVACY_READ_RECEIPTS = booleanPreferencesKey("privacy_read_receipts")
        val KEY_PRIVACY_SHIELD = booleanPreferencesKey("privacy_shield")
        val KEY_NOTIF_MESSAGES = booleanPreferencesKey("notif_messages")
        val KEY_NOTIF_UPLOADS = booleanPreferencesKey("notif_uploads")
        val KEY_NOTIF_SOUNDS = booleanPreferencesKey("notif_sounds")
        const val DEFAULT_BLACK_API_URL = "https://api.blackmessenger.example.com"
    }
}
