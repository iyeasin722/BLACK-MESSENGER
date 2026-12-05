package com.example.core.security

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.core.model.ThemePreference
import com.example.core.model.UserProfilePrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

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

    val permissionsCompletedFlow: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_PERMISSIONS_DONE] ?: false
    }

    val themePreferenceFlow: Flow<ThemePreference> = dataStore.data.map { prefs ->
        val raw = prefs[KEY_THEME] ?: ThemePreference.DARK.name
        runCatching { ThemePreference.valueOf(raw) }.getOrDefault(ThemePreference.DARK)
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

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[KEY_ONBOARDING_DONE] = completed }
    }

    suspend fun setPermissionsCompleted(completed: Boolean) {
        dataStore.edit { it[KEY_PERMISSIONS_DONE] = completed }
    }

    suspend fun setThemePreference(preference: ThemePreference) {
        dataStore.edit { it[KEY_THEME] = preference.name }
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

    private companion object {
        val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_completed")
        val KEY_PERMISSIONS_DONE = booleanPreferencesKey("permissions_step_completed")
        val KEY_THEME = stringPreferencesKey("theme_preference")
        val KEY_TDLIB_DB_KEY_ENC = stringPreferencesKey("tdlib_db_encryption_key_enc")
        val KEY_PROFILE_NAME = stringPreferencesKey("profile_display_name")
        val KEY_PROFILE_BIO = stringPreferencesKey("profile_bio")
        val KEY_NOTIF_MESSAGES = booleanPreferencesKey("notif_messages")
        val KEY_NOTIF_UPLOADS = booleanPreferencesKey("notif_uploads")
        val KEY_NOTIF_SOUNDS = booleanPreferencesKey("notif_sounds")
    }
}
