package com.example.tdlib

data class CountryDialEntry(
    val iso2: String,
    val name: String,
    val flagEmoji: String,
    val dialCode: String,
    val minDigits: Int,
    val maxDigits: Int,
    val exampleHint: String
)

object CountryCodeCatalog {

    val countries: List<CountryDialEntry> = listOf(
        CountryDialEntry("BD", "Bangladesh", "🇧🇩", "+880", 10, 10, "1712345678"),
        CountryDialEntry("US", "United States", "🇺🇸", "+1", 10, 10, "4155550132"),
        CountryDialEntry("GB", "United Kingdom", "🇬🇧", "+44", 10, 10, "7700900123"),
        CountryDialEntry("IN", "India", "🇮🇳", "+91", 10, 10, "9876543210"),
        CountryDialEntry("PK", "Pakistan", "🇵🇰", "+92", 10, 10, "3001234567"),
        CountryDialEntry("AE", "United Arab Emirates", "🇦🇪", "+971", 9, 9, "501234567"),
        CountryDialEntry("SA", "Saudi Arabia", "🇸🇦", "+966", 9, 9, "501234567"),
        CountryDialEntry("MY", "Malaysia", "🇲🇾", "+60", 9, 10, "123456789"),
        CountryDialEntry("SG", "Singapore", "🇸🇬", "+65", 8, 8, "81234567"),
        CountryDialEntry("ID", "Indonesia", "🇮🇩", "+62", 9, 12, "81234567890"),
        CountryDialEntry("CA", "Canada", "🇨🇦", "+1", 10, 10, "4165550199"),
        CountryDialEntry("AU", "Australia", "🇦🇺", "+61", 9, 9, "412345678"),
        CountryDialEntry("DE", "Germany", "🇩🇪", "+49", 10, 11, "15123456789"),
        CountryDialEntry("FR", "France", "🇫🇷", "+33", 9, 9, "612345678"),
        CountryDialEntry("IT", "Italy", "🇮🇹", "+39", 9, 10, "3123456789"),
        CountryDialEntry("ES", "Spain", "🇪🇸", "+34", 9, 9, "612345678"),
        CountryDialEntry("NL", "Netherlands", "🇳🇱", "+31", 9, 9, "612345678"),
        CountryDialEntry("TR", "Turkey", "🇹🇷", "+90", 10, 10, "5012345678"),
        CountryDialEntry("EG", "Egypt", "🇪🇬", "+20", 10, 10, "1001234567"),
        CountryDialEntry("NG", "Nigeria", "🇳🇬", "+234", 10, 10, "8031234567"),
        CountryDialEntry("KE", "Kenya", "🇰🇪", "+254", 9, 9, "712345678"),
        CountryDialEntry("ZA", "South Africa", "🇿🇦", "+27", 9, 9, "821234567"),
        CountryDialEntry("BR", "Brazil", "🇧🇷", "+55", 10, 11, "11987654321"),
        CountryDialEntry("MX", "Mexico", "🇲🇽", "+52", 10, 10, "5512345678"),
        CountryDialEntry("AR", "Argentina", "🇦🇷", "+54", 10, 10, "9111234567"),
        CountryDialEntry("JP", "Japan", "🇯🇵", "+81", 10, 10, "9012345678"),
        CountryDialEntry("KR", "South Korea", "🇰🇷", "+82", 9, 10, "1012345678"),
        CountryDialEntry("CN", "China", "🇨🇳", "+86", 11, 11, "13800138000"),
        CountryDialEntry("HK", "Hong Kong", "🇭🇰", "+852", 8, 8, "51234567"),
        CountryDialEntry("TW", "Taiwan", "🇹🇼", "+886", 9, 9, "912345678"),
        CountryDialEntry("TH", "Thailand", "🇹🇭", "+66", 9, 9, "812345678"),
        CountryDialEntry("VN", "Vietnam", "🇻🇳", "+84", 9, 10, "912345678"),
        CountryDialEntry("PH", "Philippines", "🇵🇭", "+63", 10, 10, "9171234567"),
        CountryDialEntry("NP", "Nepal", "🇳🇵", "+977", 10, 10, "9841234567"),
        CountryDialEntry("LK", "Sri Lanka", "🇱🇰", "+94", 9, 9, "712345678"),
        CountryDialEntry("QA", "Qatar", "🇶🇦", "+974", 8, 8, "33123456"),
        CountryDialEntry("KW", "Kuwait", "🇰🇼", "+965", 8, 8, "50123456"),
        CountryDialEntry("OM", "Oman", "🇴🇲", "+968", 8, 8, "92123456"),
        CountryDialEntry("BH", "Bahrain", "🇧🇭", "+973", 8, 8, "36123456"),
        CountryDialEntry("PL", "Poland", "🇵🇱", "+48", 9, 9, "501234567"),
        CountryDialEntry("UA", "Ukraine", "🇺🇦", "+380", 9, 9, "501234567"),
        CountryDialEntry("RU", "Russia", "🇷🇺", "+7", 10, 10, "9123456789"),
        CountryDialEntry("SE", "Sweden", "🇸🇪", "+46", 9, 9, "701234567"),
        CountryDialEntry("NO", "Norway", "🇳🇴", "+47", 8, 8, "41234567"),
        CountryDialEntry("CH", "Switzerland", "🇨🇭", "+41", 9, 9, "781234567"),
        CountryDialEntry("NZ", "New Zealand", "🇳🇿", "+64", 8, 10, "211234567")
    )

    val defaultCountry: CountryDialEntry
        get() = countries.first() // Bangladesh (+880)

    fun search(query: String): List<CountryDialEntry> {
        val q = query.trim()
        if (q.isEmpty()) return countries
        return countries.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.dialCode.contains(q, ignoreCase = true) ||
                it.iso2.contains(q, ignoreCase = true)
        }
    }

    /**
     * Looks up a country matching an exact dial code while preserving [preferred] for shared codes (e.g. +1 US/Canada).
     */
    fun findByDialCode(dialDigits: String, preferred: CountryDialEntry): CountryDialEntry? {
        val normalized = dialDigits.filter { it.isDigit() }
        if (normalized.isEmpty()) return null
        val target = "+$normalized"
        if (preferred.dialCode == target) return preferred
        return countries.firstOrNull { it.dialCode == target }
    }

    /**
     * Detects a matching country when a user pastes a full international E.164 number (e.g. +919876543210).
     * Returns null when the input doesn't start with '+' or doesn't include subscriber digits after the dial code.
     */
    fun resolveCountryFromPastedE164(
        rawInput: String,
        preferred: CountryDialEntry
    ): Pair<CountryDialEntry, String>? {
        val trimmed = rawInput.trim()
        if (!trimmed.startsWith("+")) return null
        val digits = trimmed.drop(1).filter { it.isDigit() }
        if (digits.length < 7) return null

        val match = countries
            .sortedByDescending { it.dialCode.length }
            .firstOrNull { entry ->
                val codeDigits = entry.dialCode.removePrefix("+")
                digits.startsWith(codeDigits) && digits.length > codeDigits.length + 5
            } ?: return null

        val effectiveCountry = if (match.dialCode == preferred.dialCode) preferred else match
        val nationalPart = digits.removePrefix(effectiveCountry.dialCode.removePrefix("+"))
        return effectiveCountry to nationalPart
    }

    /**
     * Validates and formats an entered subscriber number with the chosen country code into Telegram-ready E.164.
     * Supports stripping a leading trunk '0' when users enter national format (e.g. 017XXXXXXXX -> +88017XXXXXXXX).
     */
    fun validateAndFormatE164(country: CountryDialEntry, rawInput: String): Result<String> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter your phone number to continue."))
        }
        val dialDigits = country.dialCode.removePrefix("+")
        val digitsOnly = trimmed.filter { it.isDigit() }
        if (digitsOnly.isEmpty()) {
            return Result.failure(IllegalArgumentException("Phone number must contain digits only."))
        }

        // If user pasted full international number with country code prefix, strip the country code once
        val withoutDialPrefix = if (
            trimmed.startsWith("+") &&
            digitsOnly.startsWith(dialDigits) &&
            digitsOnly.length > dialDigits.length + 5
        ) {
            digitsOnly.removePrefix(dialDigits)
        } else {
            digitsOnly
        }

        val normalizedSubscriber = if (withoutDialPrefix.startsWith("0") && withoutDialPrefix.length > country.minDigits) {
            withoutDialPrefix.trimStart('0')
        } else {
            withoutDialPrefix
        }

        if (normalizedSubscriber.length !in country.minDigits..country.maxDigits) {
            val expectedRange = if (country.minDigits == country.maxDigits) {
                "${country.minDigits}"
            } else {
                "${country.minDigits}-${country.maxDigits}"
            }
            return Result.failure(
                IllegalArgumentException(
                    "Enter $expectedRange digits for ${country.name} (${country.dialCode}), e.g. ${country.exampleHint}."
                )
            )
        }

        val e164 = "+$dialDigits$normalizedSubscriber"
        val totalDigits = e164.removePrefix("+")
        if (totalDigits.length !in 7..15) {
            return Result.failure(
                IllegalArgumentException("Phone number length must satisfy Telegram E.164 format (7-15 digits).")
            )
        }
        return Result.success(e164)
    }
}
