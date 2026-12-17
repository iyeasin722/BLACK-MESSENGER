package com.example.core.tdlib.wrapper

/**
 * Typed outcome returned by Kotlin wrappers in `:core:tdlib`.
 */
sealed interface TdLibCallResult<out T> {
    data class Success<T>(val value: T) : TdLibCallResult<T>

    data class Failure(
        val code: Int,
        val message: String,
        val retryAfterSeconds: Int? = null,
        val cause: Throwable? = null
    ) : TdLibCallResult<Nothing>
}

enum class TdLibConnectionStatus {
    UNKNOWN,
    WAITING_FOR_NETWORK,
    CONNECTING_TO_PROXY,
    CONNECTING,
    UPDATING,
    READY
}

/**
 * Authorization state machine for a TDLib session driven by real TDLib updates.
 */
sealed interface TdLibAuthStatus {
    data object Uninitialized : TdLibAuthStatus

    data class EnvironmentIncomplete(
        val missingFields: List<String>,
        val detail: String
    ) : TdLibAuthStatus

    data object WaitTdlibParameters : TdLibAuthStatus

    data object WaitPhoneNumber : TdLibAuthStatus

    data class WaitCode(
        val phoneNumberMasked: String,
        val deliveryType: String,
        val timeoutSeconds: Int,
        val canResend: Boolean
    ) : TdLibAuthStatus

    data class WaitEmailAddress(
        val allowAppleId: Boolean,
        val allowGoogleId: Boolean
    ) : TdLibAuthStatus

    data class WaitEmailCode(
        val emailPattern: String,
        val length: Int,
        val allowAppleId: Boolean,
        val allowGoogleId: Boolean
    ) : TdLibAuthStatus

    data class WaitRegistration(
        val termsOfServiceText: String
    ) : TdLibAuthStatus

    data class WaitPassword(
        val hint: String?,
        val hasRecoveryEmailAddress: Boolean,
        val recoveryEmailPattern: String?
    ) : TdLibAuthStatus

    data class Ready(
        val userId: Long,
        val displayName: String,
        val phoneNumberMasked: String,
        val username: String?
    ) : TdLibAuthStatus

    data object LoggingOut : TdLibAuthStatus

    data object Closing : TdLibAuthStatus

    data object Closed : TdLibAuthStatus

    data class Error(
        val message: String,
        val code: Int? = null
    ) : TdLibAuthStatus
}

data class TdLibSessionRecord(
    val accountId: String,
    val tdUserId: Long,
    val phoneNumber: String,
    val displayName: String,
    val username: String?,
    val authState: String,
    val dbDirName: String,
    val isActive: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

data class TdLibSyncCursorRecord(
    val accountId: String,
    val chatListType: String,
    val lastOrder: Long,
    val lastChatId: Long,
    val isComplete: Boolean,
    val updatedAtEpochMs: Long
)

data class TdLibDraftRecord(
    val accountId: String,
    val chatId: Long,
    val text: String,
    val replyToMessageId: Long?,
    val updatedAtEpochMs: Long
)

data class TdLibFileTransferRecord(
    val accountId: String,
    val fileId: Int,
    val remoteUniqueId: String,
    val localPath: String,
    val expectedSizeBytes: Long,
    val downloadedSizeBytes: Long,
    val uploadedSizeBytes: Long,
    val status: String,
    val mimeType: String,
    val updatedAtEpochMs: Long
)
