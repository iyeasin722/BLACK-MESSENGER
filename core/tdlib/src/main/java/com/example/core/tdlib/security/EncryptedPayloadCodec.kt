package com.example.core.tdlib.security

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Versioned envelope codec used to encrypt sensitive string columns (such as phone numbers
 * and unsent message drafts) before writing them to `TelegramModeDatabase`.
 *
 * Empty strings remain empty; tampered, truncated, or malformed values return `null` on decode
 * rather than surfacing raw ciphertext or throwing an uncaught exception.
 */
@Singleton
class EncryptedPayloadCodec @Inject constructor(
    private val cipher: TdLibCipher
) {
    fun encode(plaintext: String): String {
        if (plaintext.isEmpty()) return ""
        return "$PREFIX_V1${cipher.encryptString(plaintext)}"
    }

    fun decode(stored: String): String? {
        if (stored.isEmpty()) return ""
        if (!stored.startsWith(PREFIX_V1)) return null
        val payload = stored.removePrefix(PREFIX_V1)
        if (payload.isEmpty()) return null
        return cipher.decryptString(payload)
    }

    fun isEncryptedEnvelope(stored: String): Boolean = stored.startsWith(PREFIX_V1)

    companion object {
        const val PREFIX_V1 = "v1:"
    }
}
