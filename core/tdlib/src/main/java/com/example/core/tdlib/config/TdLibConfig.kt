package com.example.core.tdlib.config

/**
 * TDLib internal log verbosity level (`0` = fatal only, `5` = verbose).
 * Keep at [ERRORS] or [FATAL] in production builds so sensitive payload metadata is not logged.
 */
enum class TdLibLogLevel(val nativeValue: Int) {
    FATAL(0),
    ERRORS(1),
    WARNINGS(2),
    INFO(3),
    DEBUG(4),
    VERBOSE(5)
}

/**
 * Result of validating a [TdLibConfig] before initializing a TDLib client instance.
 */
sealed interface TdLibConfigValidationResult {
    data object Valid : TdLibConfigValidationResult

    data class Invalid(val missingOrInvalidFields: List<String>) : TdLibConfigValidationResult
}

/**
 * Immutable configuration supplied to TDLib's `setTdlibParameters`.
 */
data class TdLibConfig(
    val apiId: Int,
    val apiHash: String,
    val systemLanguageCode: String = "en",
    val deviceModel: String = "Android",
    val systemVersion: String = "Android",
    val applicationVersion: String = "1.0",
    val useTestDc: Boolean = false,
    val useFileDatabase: Boolean = true,
    val useChatInfoDatabase: Boolean = true,
    val useMessageDatabase: Boolean = true,
    val useSecretChats: Boolean = true,
    val logLevel: TdLibLogLevel = TdLibLogLevel.ERRORS
) {
    fun validate(): TdLibConfigValidationResult {
        val issues = buildList {
            if (apiId <= 0) add("TELEGRAM_API_ID")
            val trimmedHash = apiHash.trim()
            if (trimmedHash.isEmpty() || trimmedHash.startsWith(PLACEHOLDER_PREFIX, ignoreCase = true)) {
                add("TELEGRAM_API_HASH")
            }
            if (systemLanguageCode.isBlank()) add("systemLanguageCode")
            if (deviceModel.isBlank()) add("deviceModel")
            if (systemVersion.isBlank()) add("systemVersion")
            if (applicationVersion.isBlank()) add("applicationVersion")
        }
        return if (issues.isEmpty()) {
            TdLibConfigValidationResult.Valid
        } else {
            TdLibConfigValidationResult.Invalid(issues)
        }
    }

    /**
     * Redacts `apiHash` from default string output to prevent accidental credential logging.
     */
    override fun toString(): String =
        "TdLibConfig(apiIdConfigured=${apiId > 0}, apiHashConfigured=${apiHash.isNotBlank()}, " +
            "systemLanguageCode='$systemLanguageCode', deviceModel='$deviceModel', " +
            "applicationVersion='$applicationVersion', useTestDc=$useTestDc, logLevel=$logLevel)"

    companion object {
        private const val PLACEHOLDER_PREFIX = "REPLACE_WITH"
        private val E164_REGEX = Regex("^\\+[1-9][0-9]{6,14}$")

        /**
         * Normalizes spaces/dashes and validates strict E.164 format (`+` followed by 7-15 digits).
         * Returns `null` when the phone number is invalid.
         */
        fun sanitizePhoneE164(raw: String): String? {
            val compact = raw.trim().replace(Regex("[\\s()-]"), "")
            return compact.takeIf { E164_REGEX.matches(it) }
        }

        /**
         * Masks the middle digits of a phone number for safe display and diagnostics.
         */
        fun maskPhone(raw: String): String {
            val trimmed = raw.trim()
            return when {
                trimmed.length >= 6 -> "${trimmed.take(4)}***${trimmed.takeLast(2)}"
                trimmed.isEmpty() -> ""
                else -> "***"
            }
        }
    }
}
