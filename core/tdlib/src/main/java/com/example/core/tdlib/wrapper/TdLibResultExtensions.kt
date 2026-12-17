package com.example.core.tdlib.wrapper

import dev.g000sha256.tdl.TdlResult
import kotlinx.coroutines.CancellationException

private val FLOOD_WAIT_REGEX = Regex("(?:FLOOD_WAIT_|retry after\\s+)(\\d+)", RegexOption.IGNORE_CASE)

const val TDLIB_LOCAL_ERROR_CODE = -1

/**
 * Extracts a retry delay (in seconds) from Telegram `FLOOD_WAIT_<N>` or `retry after <N>` errors.
 */
fun parseFloodWaitSeconds(message: String): Int? =
    FLOOD_WAIT_REGEX.find(message)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it >= 0 }

fun <T> TdlResult<T>.toCallResult(): TdLibCallResult<T> = when (this) {
    is TdlResult.Success -> TdLibCallResult.Success(result)
    is TdlResult.Failure -> TdLibCallResult.Failure(
        code = code,
        message = message,
        retryAfterSeconds = parseFloodWaitSeconds(message)
    )
}

fun <T> TdlResult<T>.toKotlinResult(): Result<T> = toCallResult().toKotlinResult()

fun <T> TdLibCallResult<T>.toKotlinResult(): Result<T> = when (this) {
    is TdLibCallResult.Success -> Result.success(value)
    is TdLibCallResult.Failure -> Result.failure(
        IllegalStateException("Telegram TDLib ($code): $message", cause)
    )
}

inline fun <T, R> TdLibCallResult<T>.mapSuccess(transform: (T) -> R): TdLibCallResult<R> = when (this) {
    is TdLibCallResult.Success -> TdLibCallResult.Success(transform(value))
    is TdLibCallResult.Failure -> this
}

/**
 * Executes [block] and converts recoverable failures into [TdLibCallResult.Failure],
 * always rethrowing [CancellationException] and fatal JVM [Error]s (except [LinkageError]).
 */
suspend inline fun <T> runTdLibCatching(block: () -> TdLibCallResult<T>): TdLibCallResult<T> {
    return try {
        block()
    } catch (c: CancellationException) {
        throw c
    } catch (e: Error) {
        if (e is LinkageError) {
            TdLibCallResult.Failure(
                code = TDLIB_LOCAL_ERROR_CODE,
                message = e.message ?: "Native TDLib linkage failure.",
                cause = e
            )
        } else {
            throw e
        }
    } catch (t: Throwable) {
        TdLibCallResult.Failure(
            code = TDLIB_LOCAL_ERROR_CODE,
            message = t.message ?: "TDLib operation failed.",
            retryAfterSeconds = t.message?.let(::parseFloodWaitSeconds),
            cause = t
        )
    }
}
