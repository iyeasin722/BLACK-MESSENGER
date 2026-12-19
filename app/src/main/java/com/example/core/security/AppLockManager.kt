package com.example.core.security

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

data class AppLockUiState(
    val isEnabled: Boolean = false,
    val isLocked: Boolean = false,
    val autoLockOnBackground: Boolean = true,
    val isInitialized: Boolean = false
)

/**
 * Manages the on-device 4-digit passcode app lock using PBKDF2-HMAC-SHA256 salted hashing
 * sealed inside Android Keystore AES-256-GCM via [SecureTokenStore].
 * Zero plaintext passcodes are persisted or logged.
 */
@Singleton
class AppLockManager private constructor(
    private val payloadStore: AppLockPayloadStore,
    private val scope: CoroutineScope
) {
    @Inject
    constructor(
        tokenStore: SecureTokenStore
    ) : this(
        payloadStore = tokenStore,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    )

    private val _state = MutableStateFlow(AppLockUiState())
    val state: StateFlow<AppLockUiState> = _state.asStateFlow()

    init {
        scope.launch {
            val enabled = payloadStore.appLockHashEncFlow.first() != null
            val autoLock = payloadStore.autoLockOnBackgroundFlow.first()
            _state.value = AppLockUiState(
                isEnabled = enabled,
                isLocked = enabled,
                autoLockOnBackground = autoLock,
                isInitialized = true
            )
        }
        scope.launch {
            payloadStore.appLockHashEncFlow.collect { enc ->
                val enabled = enc != null
                _state.value = _state.value.copy(
                    isEnabled = enabled,
                    isLocked = if (!enabled) false else _state.value.isLocked
                )
            }
        }
        scope.launch {
            payloadStore.autoLockOnBackgroundFlow.collect { autoLock ->
                _state.value = _state.value.copy(autoLockOnBackground = autoLock)
            }
        }
    }

    suspend fun setPasscode(pin: String): Result<Unit> {
        val cleaned = pin.filter { it.isDigit() }
        if (cleaned.length != PASSCODE_LENGTH) {
            return Result.failure(IllegalArgumentException("Passcode must be $PASSCODE_LENGTH digits."))
        }
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = deriveHash(cleaned.toCharArray(), salt)
        val payload = "${encodeBase64(salt)}:${encodeBase64(hash)}"
        payloadStore.setAppLockPayload(payload)
        _state.value = _state.value.copy(isEnabled = true, isLocked = false, isInitialized = true)
        return Result.success(Unit)
    }

    suspend fun verifyAndUnlock(pin: String): Boolean {
        val matched = verifyPasscodeInternal(pin)
        if (matched) {
            _state.value = _state.value.copy(isLocked = false)
        }
        return matched
    }

    suspend fun verifyPasscode(pin: String): Boolean = verifyPasscodeInternal(pin)

    suspend fun disablePasscode(currentPin: String): Result<Unit> {
        if (!verifyPasscodeInternal(currentPin)) {
            return Result.failure(IllegalArgumentException("Incorrect current passcode."))
        }
        payloadStore.clearAppLockPayload()
        _state.value = _state.value.copy(isEnabled = false, isLocked = false)
        return Result.success(Unit)
    }

    suspend fun setAutoLockOnBackground(enabled: Boolean) {
        payloadStore.setAutoLockOnBackground(enabled)
        _state.value = _state.value.copy(autoLockOnBackground = enabled)
    }

    fun lockNow() {
        if (_state.value.isEnabled) {
            _state.value = _state.value.copy(isLocked = true)
        }
    }

    fun onAppBackgrounded() {
        val current = _state.value
        if (current.isEnabled && current.autoLockOnBackground) {
            _state.value = current.copy(isLocked = true)
        }
    }

    private suspend fun verifyPasscodeInternal(pin: String): Boolean {
        val cleaned = pin.filter { it.isDigit() }
        if (cleaned.length != PASSCODE_LENGTH) return false
        val payload = payloadStore.getDecryptedAppLockPayload() ?: return false
        val parts = payload.split(":")
        if (parts.size != 2) return false
        val salt = runCatching { decodeBase64(parts[0]) }.getOrNull() ?: return false
        val expectedHash = runCatching { decodeBase64(parts[1]) }.getOrNull() ?: return false
        val actualHash = deriveHash(cleaned.toCharArray(), salt)
        return MessageDigest.isEqual(expectedHash, actualHash)
    }

    companion object {
        const val PASSCODE_LENGTH = 4
        private const val SALT_BYTES = 16
        private const val PBKDF2_ITERATIONS = 12_000
        private const val KEY_LENGTH_BITS = 256

        internal fun createForTest(
            payloadStore: AppLockPayloadStore,
            scope: CoroutineScope
        ): AppLockManager = AppLockManager(payloadStore, scope)

        private fun deriveHash(pin: CharArray, salt: ByteArray): ByteArray {
            val spec = PBEKeySpec(pin, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
            return try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        }

        private fun encodeBase64(bytes: ByteArray): String =
            Base64.getEncoder().withoutPadding().encodeToString(bytes)

        private fun decodeBase64(encoded: String): ByteArray =
            Base64.getDecoder().decode(encoded)
    }
}
