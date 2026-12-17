package com.example.core.tdlib

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.core.tdlib.security.EncryptedPayloadCodec
import com.example.core.tdlib.security.TdLibDatabaseKeyManager
import com.example.core.tdlib.security.useKey
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.io.path.createTempDirectory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TdLibSecurityAndKeyManagerTest {

    private lateinit var tempDir: File

    @Before
    fun setUp() {
        tempDir = createTempDirectory("tdlib_security_test").toFile()
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun `encryptedPayloadCodec round-trips with randomized IVs and rejects tampered values`() {
        val codec = EncryptedPayloadCodec(TestAesGcmCipher())

        assertEquals("", codec.encode(""))
        assertEquals("", codec.decode(""))

        val first = codec.encode("+8801712345678")
        val second = codec.encode("+8801712345678")
        assertTrue(first.startsWith(EncryptedPayloadCodec.PREFIX_V1))
        assertFalse(first.contains("8801712345678"))
        assertNotEquals(first, second)
        assertEquals("+8801712345678", codec.decode(first))
        assertEquals("+8801712345678", codec.decode(second))

        val tampered = first.dropLast(2) + if (first.endsWith("AA")) "BB" else "AA"
        assertNull(codec.decode(tampered))
        assertNull(codec.decode("plaintext-without-version-prefix"))
        assertNull(codec.decode("v1:"))
    }

    @Test
    fun `keyManager generates 32-byte key once across concurrent callers and isolates accounts`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(tempDir, "concurrent_keys.preferences_pb")
        }
        val manager = TdLibDatabaseKeyManager(dataStore, TestAesGcmCipher())

        val concurrentKeys = (1..8).map {
            async { manager.getOrCreateKey("default") }
        }.awaitAll()

        val first = concurrentKeys.first()
        assertEquals(TdLibDatabaseKeyManager.KEY_LENGTH_BYTES, first.size)
        concurrentKeys.forEach { assertArrayEquals(first, it) }

        val secondary = manager.getOrCreateKey("acct_2")
        assertEquals(TdLibDatabaseKeyManager.KEY_LENGTH_BYTES, secondary.size)
        assertFalse(first.contentEquals(secondary))

        manager.clearKey("default")
        val rotated = manager.getOrCreateKey("default")
        assertFalse(first.contentEquals(rotated))
        assertArrayEquals(secondary, manager.getOrCreateKey("acct_2"))

        manager.clearAllKeys()
        val afterWipe = manager.getOrCreateKey("acct_2")
        assertFalse(secondary.contentEquals(afterWipe))
    }

    @Test
    fun `useKey wipes the key byte array on normal exit and when block throws`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(tempDir, "wipe_keys.preferences_pb")
        }
        val manager = TdLibDatabaseKeyManager(dataStore, TestAesGcmCipher())

        lateinit var observedNormal: ByteArray
        manager.useKey("default") { key ->
            observedNormal = key
            assertEquals(32, key.size)
            assertTrue(key.any { it != 0.toByte() })
        }
        assertTrue(observedNormal.all { it == 0.toByte() })

        lateinit var observedError: ByteArray
        val thrown = runCatching {
            manager.useKey("default") { key ->
                observedError = key
                error("boom")
            }
        }.exceptionOrNull()
        assertEquals("boom", thrown?.message)
        assertTrue(observedError.all { it == 0.toByte() })
    }
}
