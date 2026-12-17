package com.example.core.tdlib.jni

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lifecycle state of the bundled native TDLib shared library (`libtdjsonjava.so`).
 */
sealed interface NativeLibraryState {
    data object Unloaded : NativeLibraryState

    data class Loaded(
        val libraryName: String,
        val loadAttempts: Int
    ) : NativeLibraryState

    data class Failed(
        val libraryName: String,
        val reason: String,
        val causeClass: String,
        val loadAttempts: Int
    ) : NativeLibraryState
}

/**
 * Thread-safe, idempotent loader for the prebuilt TDLib JNI library (`libtdjsonjava.so`)
 * packaged by `dev.g000sha256:tdl-coroutines` (TDLib 1.8.70).
 *
 * `libtdjsonjava.so` registers its native methods via `JNI_OnLoad` / `RegisterNatives`
 * against `org.drinkless.tdlib.JsonClient`.
 */
@Singleton
class TdLibNativeLibraryLoader internal constructor(
    val libraryName: String,
    private val libraryLoader: (String) -> Unit
) {
    @Inject
    constructor() : this(
        libraryName = DEFAULT_LIBRARY_NAME,
        libraryLoader = System::loadLibrary
    )

    private val lock = Any()
    private var attempts = 0

    private val _state = MutableStateFlow<NativeLibraryState>(NativeLibraryState.Unloaded)
    val state: StateFlow<NativeLibraryState> = _state.asStateFlow()

    val isLoaded: Boolean
        get() = _state.value is NativeLibraryState.Loaded

    /**
     * Loads the native library if not already loaded. Cached failures are returned without
     * retrying `dlopen` unless [forceRetry] is `true`.
     */
    fun ensureLoaded(forceRetry: Boolean = false): Boolean = synchronized(lock) {
        when (_state.value) {
            is NativeLibraryState.Loaded -> return true
            is NativeLibraryState.Failed -> if (!forceRetry) return false
            NativeLibraryState.Unloaded -> Unit
        }
        attempts += 1
        return try {
            libraryLoader(libraryName)
            _state.value = NativeLibraryState.Loaded(
                libraryName = libraryName,
                loadAttempts = attempts
            )
            true
        } catch (t: Throwable) {
            if (t is Error && t !is LinkageError) {
                throw t
            }
            _state.value = NativeLibraryState.Failed(
                libraryName = libraryName,
                reason = t.message?.takeIf { it.isNotBlank() } ?: "Unable to load native TDLib library.",
                causeClass = t::class.java.simpleName.ifBlank { t::class.java.name },
                loadAttempts = attempts
            )
            false
        }
    }

    companion object {
        const val DEFAULT_LIBRARY_NAME = "tdjsonjava"
        const val EXPECTED_TDLIB_VERSION = "1.8.70"
    }
}
