package com.example.tdlib

import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Gateway contract for official Telegram TDLib MTProto integration.
 *
 * STRICT RULES:
 * - Never uses Telegram Bot API as a substitute for a user MTProto client.
 * - Never fakes Telegram login or fabricates Telegram chats/messages.
 * - Keeps Telegram sessions and encrypted local database completely isolated from BLACK Mode.
 */
interface TdLibClientGateway {
    val authState: StateFlow<TdLibAuthState>
    val connectionState: StateFlow<TdLibConnectionState>
    val environmentReport: StateFlow<TdLibEnvironmentReport>

    suspend fun initializeClient()
    suspend fun submitPhoneNumber(phoneE164: String): Result<Unit>
    suspend fun submitAuthenticationCode(otpCode: String): Result<Unit>
    suspend fun resendAuthenticationCode(): Result<Unit>
    suspend fun registerUser(firstName: String, lastName: String): Result<Unit>
    suspend fun submitTwoFactorPassword(password: String): Result<Unit>
    suspend fun resetSession()
}

@Singleton
class TdLibClientGatewayImpl @Inject constructor(
    private val telegramRepository: TelegramRepository
) : TdLibClientGateway {

    override val authState: StateFlow<TdLibAuthState> = telegramRepository.authState
    override val connectionState: StateFlow<TdLibConnectionState> = telegramRepository.connectionState
    override val environmentReport: StateFlow<TdLibEnvironmentReport> = telegramRepository.environmentReport

    override suspend fun initializeClient() = telegramRepository.initializeClient()

    override suspend fun submitPhoneNumber(phoneE164: String): Result<Unit> =
        telegramRepository.submitPhoneNumber(phoneE164)

    override suspend fun submitAuthenticationCode(otpCode: String): Result<Unit> =
        telegramRepository.submitAuthenticationCode(otpCode)

    override suspend fun resendAuthenticationCode(): Result<Unit> =
        telegramRepository.resendAuthenticationCode()

    override suspend fun registerUser(firstName: String, lastName: String): Result<Unit> =
        telegramRepository.registerUser(firstName, lastName)

    override suspend fun submitTwoFactorPassword(password: String): Result<Unit> =
        telegramRepository.submitTwoFactorPassword(password)

    override suspend fun resetSession() {
        telegramRepository.resetSession()
    }
}
