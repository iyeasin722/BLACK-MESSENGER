package com.example

import com.example.core.security.AppLockManager
import com.example.core.security.AppLockPayloadStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppLockManagerTest {

    private class InMemoryAppLockPayloadStore : AppLockPayloadStore {
        private val hashFlow = MutableStateFlow<String?>(null)
        private val autoBgFlow = MutableStateFlow(true)
        var lastStoredPayload: String? = null

        override val appLockHashEncFlow: Flow<String?> = hashFlow
        override val autoLockOnBackgroundFlow: Flow<Boolean> = autoBgFlow

        override suspend fun setAppLockPayload(plainSaltAndHash: String) {
            lastStoredPayload = plainSaltAndHash
            hashFlow.value = "sealed:$plainSaltAndHash"
        }

        override suspend fun getDecryptedAppLockPayload(): String? = lastStoredPayload

        override suspend fun clearAppLockPayload() {
            lastStoredPayload = null
            hashFlow.value = null
        }

        override suspend fun setAutoLockOnBackground(enabled: Boolean) {
            autoBgFlow.value = enabled
        }
    }

    @Test
    fun `passcode lock hashes PIN without storing plaintext, locks in background, unlocks, and disables`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val fakeStore = InMemoryAppLockPayloadStore()
        val manager = AppLockManager.createForTest(fakeStore, scope)

        try {
            assertTrue(manager.setPasscode("2580").isSuccess)
            assertTrue(manager.state.value.isEnabled)
            assertFalse(manager.state.value.isLocked)

            // Confirm plaintext PIN is never stored inside the salted PBKDF2 payload
            val stored = fakeStore.lastStoredPayload
            assertNotNull(stored)
            assertFalse(stored!!.contains("2580"))
            assertTrue(stored.contains(":"))

            // Background auto-lock engages when enabled
            manager.onAppBackgrounded()
            assertTrue(manager.state.value.isLocked)

            // Wrong PIN stays locked
            assertFalse(manager.verifyAndUnlock("1111"))
            assertTrue(manager.state.value.isLocked)

            // Correct PIN unlocks
            assertTrue(manager.verifyAndUnlock("2580"))
            assertFalse(manager.state.value.isLocked)

            // Disabling auto-lock keeps app unlocked when backgrounded
            manager.setAutoLockOnBackground(false)
            manager.onAppBackgrounded()
            assertFalse(manager.state.value.isLocked)

            // Disable requires correct current PIN
            assertTrue(manager.disablePasscode("9999").isFailure)
            assertTrue(manager.state.value.isEnabled)

            assertTrue(manager.disablePasscode("2580").isSuccess)
            assertFalse(manager.state.value.isEnabled)
            assertFalse(manager.state.value.isLocked)
        } finally {
            scope.cancel()
        }
    }
}
