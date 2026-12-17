package com.example.core.tdlib.jni

import android.os.Build
import dev.g000sha256.tdl.TdlClient
import kotlinx.coroutines.flow.StateFlow
import java.lang.reflect.InvocationTargetException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Snapshot of the native TDLib JNI runtime environment.
 */
data class TdLibNativeDiagnostics(
    val libraryName: String,
    val expectedTdLibVersion: String,
    val state: NativeLibraryState,
    val jsonClientClassPresent: Boolean,
    val supportedAbis: List<String>
)

/**
 * Boundary wrapping the prebuilt `libtdjsonjava.so` JNI bindings and `TdlClient` factory.
 *
 * Note: `TdlClient` owns the asynchronous `JsonClient.receive` loop; this bridge intentionally
 * does not expose `receive` so callers cannot race with or starve active coroutine collectors.
 */
interface TdLibNativeBridge {
    val state: StateFlow<NativeLibraryState>

    fun ensureLoaded(forceRetry: Boolean = false): Boolean

    fun isJsonClientAvailable(): Boolean

    fun diagnostics(): TdLibNativeDiagnostics

    fun createClient(): TdlClient

    /**
     * Executes a synchronous TDLib JSON function (for example `getOption` or `setLogVerbosityLevel`)
     * via `org.drinkless.tdlib.JsonClient.execute`. Only TDLib functions explicitly marked
     * synchronous are supported by TDLib itself.
     */
    fun executeSync(requestJson: String): Result<String>
}

@Singleton
class AndroidTdLibNativeBridge internal constructor(
    private val loader: TdLibNativeLibraryLoader,
    private val clientFactory: () -> TdlClient,
    private val jsonClientClassName: String,
    private val abisProvider: () -> List<String>
) : TdLibNativeBridge {

    @Inject
    constructor(loader: TdLibNativeLibraryLoader) : this(
        loader = loader,
        clientFactory = { TdlClient.create() },
        jsonClientClassName = JSON_CLIENT_CLASS,
        abisProvider = { Build.SUPPORTED_ABIS?.toList().orEmpty() }
    )

    override val state: StateFlow<NativeLibraryState> = loader.state

    override fun ensureLoaded(forceRetry: Boolean): Boolean = loader.ensureLoaded(forceRetry)

    override fun isJsonClientAvailable(): Boolean = runCatching {
        Class.forName(jsonClientClassName, false, javaClass.classLoader)
        true
    }.getOrDefault(false)

    override fun diagnostics(): TdLibNativeDiagnostics = TdLibNativeDiagnostics(
        libraryName = loader.libraryName,
        expectedTdLibVersion = TdLibNativeLibraryLoader.EXPECTED_TDLIB_VERSION,
        state = loader.state.value,
        jsonClientClassPresent = isJsonClientAvailable(),
        supportedAbis = abisProvider()
    )

    override fun createClient(): TdlClient {
        if (!loader.ensureLoaded()) {
            throw IllegalStateException(formatLoadFailure(loader.state.value))
        }
        return clientFactory()
    }

    override fun executeSync(requestJson: String): Result<String> {
        val trimmed = requestJson.trim()
        if (trimmed.isEmpty() || !trimmed.startsWith("{") || !trimmed.endsWith("}")) {
            return Result.failure(
                IllegalArgumentException("TDLib JSON request must be a non-empty JSON object.")
            )
        }
        if (trimmed.length > MAX_SYNC_JSON_CHARS) {
            return Result.failure(
                IllegalArgumentException("TDLib JSON request exceeds the maximum allowed size.")
            )
        }
        if (!loader.ensureLoaded()) {
            return Result.failure(IllegalStateException(formatLoadFailure(loader.state.value)))
        }
        return try {
            val clazz = Class.forName(jsonClientClassName, true, javaClass.classLoader)
            val method = clazz.getDeclaredMethod(EXECUTE_METHOD_NAME, String::class.java).apply {
                isAccessible = true
            }
            val response = method.invoke(null, trimmed) as? String
            if (response.isNullOrEmpty()) {
                Result.failure(IllegalStateException("TDLib synchronous execute returned an empty response."))
            } else {
                Result.success(response)
            }
        } catch (e: InvocationTargetException) {
            val cause = e.targetException ?: e
            Result.failure(
                IllegalStateException(
                    "TDLib synchronous execute failed (${cause::class.java.simpleName}).",
                    cause
                )
            )
        } catch (t: Throwable) {
            if (t is Error && t !is LinkageError) {
                throw t
            }
            Result.failure(
                IllegalStateException(
                    "TDLib synchronous execute is unavailable (${t::class.java.simpleName}).",
                    t
                )
            )
        }
    }

    private fun formatLoadFailure(current: NativeLibraryState): String = when (current) {
        is NativeLibraryState.Failed ->
            "Native TDLib library '${current.libraryName}' failed to load (${current.causeClass}): ${current.reason}"
        NativeLibraryState.Unloaded ->
            "Native TDLib library '${loader.libraryName}' is not loaded."
        is NativeLibraryState.Loaded ->
            "Native TDLib library '${current.libraryName}' is loaded."
    }

    companion object {
        const val JSON_CLIENT_CLASS = "org.drinkless.tdlib.JsonClient"
        private const val EXECUTE_METHOD_NAME = "execute"
        private const val MAX_SYNC_JSON_CHARS = 256 * 1024
    }
}
