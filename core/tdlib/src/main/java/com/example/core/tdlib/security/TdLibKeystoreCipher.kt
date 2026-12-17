package com.example.core.tdlib.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Authenticated symmetric cipher abstraction used by the `:core:tdlib` module to wrap
 * per-account database keys and sensitive local database fields.
 */
interface TdLibCipher {
    fun encryptBytes(plaintext: ByteArray): ByteArray
    fun decryptBytes(encoded: ByteArray): ByteArray?
    fun encryptString(plaintext: String): String
    fun decryptString(encodedBase64: String): String?
    fun isAvailable(): Boolean
}

/**
 * Thread-safe Android Keystore AES-256-GCM cipher.
 *
 * Uses a module-scoped key alias with randomized IVs (12-byte GCM nonce) and a 128-bit
 * authentication tag. Serializes key lookup/generation so concurrent callers on first launch
 * cannot race creating the Keystore entry.
 */
@Singleton
class AndroidKeystoreTdLibCipher internal constructor(
    private val keyAlias: String
) : TdLibCipher {

    @Inject
    constructor() : this(keyAlias = DEFAULT_KEY_ALIAS)

    private val keyLock = Any()

    private val keyStore: KeyStore by lazy {
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    }

    override fun encryptBytes(plaintext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext)
        return ByteBuffer.allocate(Int.SIZE_BYTES + iv.size + ciphertext.size)
            .putInt(iv.size)
            .put(iv)
            .put(ciphertext)
            .array()
    }

    override fun decryptBytes(encoded: ByteArray): ByteArray? {
        if (encoded.size <= Int.SIZE_BYTES + MIN_IV_BYTES) return null
        return runCatching {
            val buffer = ByteBuffer.wrap(encoded)
            val ivSize = buffer.int
            require(ivSize in MIN_IV_BYTES..MAX_IV_BYTES) { "Invalid IV size." }
            require(buffer.remaining() > GCM_TAG_BYTES) { "Truncated ciphertext." }
            val iv = ByteArray(ivSize)
            buffer.get(iv)
            val ciphertext = ByteArray(buffer.remaining())
            buffer.get(ciphertext)

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(ciphertext)
        }.getOrNull()
    }

    override fun encryptString(plaintext: String): String {
        if (plaintext.isEmpty()) return ""
        val bytes = plaintext.toByteArray(Charsets.UTF_8)
        return try {
            Base64.encodeToString(encryptBytes(bytes), Base64.NO_WRAP)
        } finally {
            bytes.fill(0)
        }
    }

    override fun decryptString(encodedBase64: String): String? {
        if (encodedBase64.isEmpty()) return null
        val decoded = runCatching { Base64.decode(encodedBase64, Base64.NO_WRAP) }.getOrNull()
            ?: return null
        val plaintext = decryptBytes(decoded) ?: return null
        return try {
            String(plaintext, Charsets.UTF_8)
        } finally {
            plaintext.fill(0)
        }
    }

    override fun isAvailable(): Boolean = runCatching {
        getOrCreateSecretKey()
        true
    }.getOrDefault(false)

    private fun getOrCreateSecretKey(): SecretKey = synchronized(keyLock) {
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_SIZE_BITS)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        generator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val DEFAULT_KEY_ALIAS = "black_messenger_tdlib_module_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_SIZE_BITS = 256
        private const val GCM_TAG_BITS = 128
        private const val GCM_TAG_BYTES = GCM_TAG_BITS / 8
        private const val MIN_IV_BYTES = 12
        private const val MAX_IV_BYTES = 16
    }
}
