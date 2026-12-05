package com.example.tdlib

import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Gateway contract for official Telegram TDLib MTProto integration.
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
    suspend fun requestPasswordRecovery(): Result<String>
    suspend fun checkPasswordRecoveryCode(code: String): Result<Unit>
    suspend fun recoverPassword(code: String, newPassword: String, newHint: String): Result<Unit>
    suspend fun uploadProfilePhoto(localPath: String): Result<Unit>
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

    override suspend fun requestPasswordRecovery(): Result<String> =
        telegramRepository.requestPasswordRecovery()

    override suspend fun checkPasswordRecoveryCode(code: String): Result<Unit> =
        telegramRepository.checkPasswordRecoveryCode(code)

    override suspend fun recoverPassword(code: String, newPassword: String, newHint: String): Result<Unit> =
        telegramRepository.recoverPassword(code, newPassword, newHint)

    override suspend fun uploadProfilePhoto(localPath: String): Result<Unit> =
        telegramRepository.uploadProfilePhotoFromPath(localPath)

    override suspend fun resetSession() {
        telegramRepository.resetSession()
    }
}
