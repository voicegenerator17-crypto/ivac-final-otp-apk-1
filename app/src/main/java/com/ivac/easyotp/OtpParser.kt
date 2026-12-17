package com.ivac.easyotp

object OtpParser {

    private val WORD_TO_DIGIT = mapOf(
        "zero" to "0",
        "oh" to "0",
        "one" to "1",
        "two" to "2",
        "three" to "3",
        "four" to "4",
        "five" to "5",
        "six" to "6",
        "seven" to "7",
        "eight" to "8",
        "nine" to "9"
    )

    /**
     * STRICT IVACBD FILTER:
     * Only matches SMS containing "IVACBD" (case-insensitive) in the message body or sender ID.
     * Completely ignores Bank, bKash, Nagad, Rocket, Google, and all other OTP messages.
     */
    fun isStrictIvacbdMessage(body: String, sender: String = ""): Boolean {
        return body.contains("ivacbd", ignoreCase = true) ||
            sender.contains("ivacbd", ignoreCase = true)
    }

    /**
     * Extracts 6-digit OTP from:
     * 1. IVACBD word format: "Six_Eight_Three_Five_Six_Three" -> "683563"
     *    (also supports hyphen, space, comma, or dot separated words)
     * 2. Standard 6-digit numeric OTP: "683563"
     * 3. Spaced/hyphenated digits: "6 8 3 5 6 3" or "6-8-3-5-6-3"
     */
    fun extractOtp(body: String): String? {
        if (body.isBlank()) return null

        // Pattern A: Underscore / hyphen / space separated English number words
        val wordPattern = Regex(
            "(?i)\\b(zero|oh|one|two|three|four|five|six|seven|eight|nine)" +
            "(?:[\\s_\\-,.]+(zero|oh|one|two|three|four|five|six|seven|eight|nine)){3,7}\\b"
        )
        val wordMatch = wordPattern.find(body)
        if (wordMatch != null) {
            val tokens = Regex("[a-zA-Z]+")
                .findAll(wordMatch.value)
                .mapNotNull { WORD_TO_DIGIT[it.value.lowercase()] }
                .toList()
            if (tokens.size >= 4) {
                return tokens.joinToString("")
            }
        }

        // Pattern B: Direct 6-digit numeric OTP
        val sixDigit = Regex("\\b(\\d{6})\\b").find(body)
        if (sixDigit != null) {
            return sixDigit.groupValues[1]
        }

        // Pattern C: Separated 6 digits like "6_8_3_5_6_3" or "6-8-3-5-6-3"
        val sepDigits = Regex("\\b(\\d(?:[\\s_\\-]+\\d){5})\\b").find(body)
        if (sepDigits != null) {
            return sepDigits.groupValues[1].replace(Regex("[^0-9]"), "")
        }

        // Pattern D: Fallback 4-8 digit numeric OTP
        val fallback = Regex("\\b(\\d{4,8})\\b").find(body)
        return fallback?.groupValues?.get(1)
    }
}
