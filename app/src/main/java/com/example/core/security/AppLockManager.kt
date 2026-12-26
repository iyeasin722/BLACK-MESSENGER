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

        private const val BASE64_ALPHABET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

        private fun encodeBase64(bytes: ByteArray): String {
            if (bytes.isEmpty()) return ""
            val out = StringBuilder(((bytes.size * 4) + 2) / 3)
            var i = 0
            while (i < bytes.size) {
                val b0 = bytes[i].toInt() and 0xFF
                val hasB1 = i + 1 < bytes.size
                val hasB2 = i + 2 < bytes.size
                val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
                val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0
                val triple = (b0 shl 16) or (b1 shl 8) or b2
                out.append(BASE64_ALPHABET[(triple ushr 18) and 0x3F])
                out.append(BASE64_ALPHABET[(triple ushr 12) and 0x3F])
                if (hasB1) out.append(BASE64_ALPHABET[(triple ushr 6) and 0x3F])
                if (hasB2) out.append(BASE64_ALPHABET[triple and 0x3F])
                i += 3
            }
            return out.toString()
        }

        private fun decodeBase64(encoded: String): ByteArray {
            val clean = encoded.trim().trimEnd('=')
            if (clean.isEmpty()) return ByteArray(0)
            val out = ByteArray((clean.length * 3) / 4)
            var outIdx = 0
            var buffer = 0
            var bits = 0
            for (ch in clean) {
                val v = BASE64_ALPHABET.indexOf(ch)
                require(v >= 0) { "Invalid Base64 character" }
                buffer = (buffer shl 6) or v
                bits += 6
                if (bits >= 8) {
                    bits -= 8
                    out[outIdx++] = ((buffer ushr bits) and 0xFF).toByte()
                }
            }
            return if (outIdx == out.size) out else out.copyOf(outIdx)
        }
    }
}
