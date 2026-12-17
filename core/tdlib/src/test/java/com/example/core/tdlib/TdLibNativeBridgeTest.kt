package com.example.core.tdlib

import com.example.core.tdlib.jni.AndroidTdLibNativeBridge
import com.example.core.tdlib.jni.NativeLibraryState
import com.example.core.tdlib.jni.TdLibNativeLibraryLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

object FakeReflectiveJsonClient {
    @JvmStatic
    var lastRequest: String? = null

    @JvmStatic
    var nextResponse: String? = "{\"@type\":\"ok\"}"

    @JvmStatic
    var throwOnExecute: Throwable? = null

    @JvmStatic
    fun execute(request: String): String? {
        lastRequest = request
        throwOnExecute?.let { throw it }
        return nextResponse
    }
}

class TdLibNativeBridgeTest {

    @Before
    fun resetFakeJsonClient() {
        FakeReflectiveJsonClient.lastRequest = null
        FakeReflectiveJsonClient.nextResponse = "{\"@type\":\"ok\"}"
        FakeReflectiveJsonClient.throwOnExecute = null
    }

    @Test
    fun `loader starts unloaded and invokes native loader only once on success`() {
        var calls = 0
        val loader = TdLibNativeLibraryLoader("tdjsonjava") { calls += 1 }

        assertEquals(NativeLibraryState.Unloaded, loader.state.value)
        assertTrue(loader.ensureLoaded())
        assertTrue(loader.ensureLoaded())
        assertEquals(1, calls)
        assertEquals(NativeLibraryState.Loaded("tdjsonjava", 1), loader.state.value)
    }

    @Test
    fun `loader caches failure until forceRetry is requested`() {
        var calls = 0
        var shouldFail = true
        val loader = TdLibNativeLibraryLoader("tdjsonjava") {
            calls += 1
            if (shouldFail) throw UnsatisfiedLinkError("dlopen failed")
        }

        assertFalse(loader.ensureLoaded())
        assertFalse(loader.ensureLoaded())
        assertEquals(1, calls)
        val failed = loader.state.value as NativeLibraryState.Failed
        assertEquals("UnsatisfiedLinkError", failed.causeClass)
        assertEquals("dlopen failed", failed.reason)

        shouldFail = false
        assertTrue(loader.ensureLoaded(forceRetry = true))
        assertEquals(2, calls)
        assertTrue(loader.isLoaded)
    }

    @Test
    fun `createClient fails cleanly without invoking factory when native library cannot load`() {
        var factoryCalled = false
        val loader = TdLibNativeLibraryLoader("tdjsonjava") {
            throw UnsatisfiedLinkError("missing abi")
        }
        val bridge = AndroidTdLibNativeBridge(
            loader = loader,
            clientFactory = {
                factoryCalled = true
                error("should not be reached")
            },
            jsonClientClassName = FakeReflectiveJsonClient::class.java.name,
            abisProvider = { listOf("arm64-v8a") }
        )

        val thrown = runCatching { bridge.createClient() }.exceptionOrNull()
        assertTrue(thrown is IllegalStateException)
        assertFalse(factoryCalled)
        assertTrue(thrown?.message.orEmpty().contains("missing abi"))
    }

    @Test
    fun `executeSync validates JSON envelope and rejects when library is unloaded`() {
        val loader = TdLibNativeLibraryLoader("tdjsonjava") {
            throw UnsatisfiedLinkError("not available")
        }
        val bridge = AndroidTdLibNativeBridge(
            loader = loader,
            clientFactory = { error("unused") },
            jsonClientClassName = FakeReflectiveJsonClient::class.java.name,
            abisProvider = { listOf("arm64-v8a") }
        )

        assertTrue(bridge.executeSync("   ").isFailure)
        assertTrue(bridge.executeSync("not-json").isFailure)
        assertTrue(bridge.executeSync("[1,2,3]").isFailure)
        assertTrue(bridge.executeSync("{\"@type\":\"getOption\"}").isFailure)
    }

    @Test
    fun `executeSync invokes JsonClient and does not echo request payload on error`() {
        val loader = TdLibNativeLibraryLoader("tdjsonjava") { }
        val bridge = AndroidTdLibNativeBridge(
            loader = loader,
            clientFactory = { error("unused") },
            jsonClientClassName = FakeReflectiveJsonClient::class.java.name,
            abisProvider = { listOf("arm64-v8a", "armeabi-v7a") }
        )

        val ok = bridge.executeSync("{\"@type\":\"getOption\",\"name\":\"version\"}")
        assertTrue(ok.isSuccess)
        assertEquals("{\"@type\":\"ok\"}", ok.getOrNull())
        assertEquals("{\"@type\":\"getOption\",\"name\":\"version\"}", FakeReflectiveJsonClient.lastRequest)

        FakeReflectiveJsonClient.throwOnExecute = IllegalArgumentException("bad call")
        val failed = bridge.executeSync("{\"@type\":\"check\",\"secret\":\"TOP_SECRET_VALUE\"}")
        assertTrue(failed.isFailure)
        assertFalse(failed.exceptionOrNull()?.message.orEmpty().contains("TOP_SECRET_VALUE"))

        val diag = bridge.diagnostics()
        assertEquals("1.8.70", diag.expectedTdLibVersion)
        assertEquals(listOf("arm64-v8a", "armeabi-v7a"), diag.supportedAbis)
        assertTrue(diag.jsonClientClassPresent)
        assertTrue(diag.state is NativeLibraryState.Loaded)
    }
}
