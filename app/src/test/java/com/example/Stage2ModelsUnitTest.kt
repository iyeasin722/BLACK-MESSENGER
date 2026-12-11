package com.example

import com.example.tdlib.CountryCodeCatalog
import com.example.tdlib.TdLibAuthErrorKind
import com.example.tdlib.TdLibCallCapabilityStatus
import com.example.tdlib.parseTdLibAuthError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage2ModelsUnitTest {

    @Test
    fun `country code catalog defaults to Bangladesh and formats E164 phone numbers cleanly`() {
        val bd = CountryCodeCatalog.defaultCountry
        assertEquals("+880", bd.dialCode)
        assertEquals("BD", bd.iso2)

        assertEquals("+8801712345678", CountryCodeCatalog.validateAndFormatE164(bd, "01712-345678").getOrThrow())
        assertEquals("+8801712345678", CountryCodeCatalog.validateAndFormatE164(bd, "+8801712345678").getOrThrow())
        assertTrue(CountryCodeCatalog.validateAndFormatE164(bd, "1234").isFailure)
        assertTrue(CountryCodeCatalog.validateAndFormatE164(bd, "").isFailure)
    }

    @Test
    fun `tdlib auth error parser maps rate limit, invalid code, invalid password, and network errors`() {
        val flood = parseTdLibAuthError("Too Many Requests: retry after 45")
        assertEquals(TdLibAuthErrorKind.RATE_LIMIT, flood.kind)
        assertEquals(45, flood.retryAfterSeconds)

        val invalidCode = parseTdLibAuthError("400: PHONE_CODE_INVALID")
        assertEquals(TdLibAuthErrorKind.INVALID_CODE, invalidCode.kind)

        val invalidPass = parseTdLibAuthError("400: PASSWORD_HASH_INVALID")
        assertEquals(TdLibAuthErrorKind.INVALID_PASSWORD, invalidPass.kind)

        val network = parseTdLibAuthError("Network connection timeout")
        assertEquals(TdLibAuthErrorKind.NETWORK, network.kind)
    }

    @Test
    fun `call capability status reports active native NTgCalls engine`() {
        val status = TdLibCallCapabilityStatus()
        assertTrue(status.isSupported)
        assertTrue(status.hasNativeVoipEngine)
        assertTrue(status.hasSignalingDtos)
        assertTrue(status.artifactCoordinates.contains("ntgcalls"))
        assertTrue(status.technicalBlocker.contains("NTgCalls"))
    }
}
