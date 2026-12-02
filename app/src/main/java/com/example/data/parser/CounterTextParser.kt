package com.example.data.parser

/**
 * Parses the total number of displayed lines from the bottom counter text of the Vodafone RED
 * numbers page (e.g., "Showing 1 - 12 of 154", "1-12 of 154", "154 Numbers", "Total: 154").
 *
 * Strictly avoids mistaking Egyptian phone numbers (010xxxxxxxx) or prices (EGP 500) for the counter.
 */
object CounterTextParser {

    private val PHONE_NUMBER_REGEX = Regex("""\b01[0125]\d{8}\b|\b01[0125][\s-]*\d{4}[\s-]*\d{4}\b""")
    private val CURRENCY_ONLY_REGEX = Regex("""(?i)\b(egp|le|usd|ج\.?م|جنيه)\b""")

    // Highest priority: range or "of N" total patterns (excluding "Page X of Y" when standalone)
    private val RANGE_OF_TOTAL_REGEX =
        Regex("""(?i)(?:\d+\s*[-–—toإلى]+\s*\d+|\bshowing\b|\bdisplaying\b|\bعرض\b)\s*(?:of|from|out\s+of|من|/)\s*([\d,]+)""")

    private val PAGE_INDICATOR_REGEX =
        Regex("""(?i)\b(?:page|صفحة)\s*[\d,]+\s*(?:of|من|/)\s*[\d,]+\b""")

    private val OF_TOTAL_REGEX =
        Regex("""(?i)\b(?:of|out\s+of|من)\s+([\d,]+)\b""")

    private val LABELED_TOTAL_REGEX =
        Regex("""(?i)(?:\btotal\b|\bcount\b|\bresults?\b|\bnumbers?\b|\bavailable\b|\bitems?\b|إجمالي|العدد|نتيجة|أرقام|رقم)\s*[:\-]?\s*([\d,]+)""")

    private val NUMBER_BEFORE_LABEL_REGEX =
        Regex("""(?i)([\d,]+)\s*(?:\bnumbers?\b|\bresults?\b|\bavailable\b|\bitems?\b|\blines?\b|أرقام|رقم|نتيجة)""")

    private val STANDALONE_INT_REGEX = Regex("""\b([\d,]+)\b""")

    fun normalizeDigits(input: String): String {
        val builder = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '٠'..'٩' -> builder.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> builder.append(('0'.code + (ch.code - '۰'.code)).toChar())
                else -> builder.append(ch)
            }
        }
        return builder.toString()
    }

    fun parseTotalCount(rawText: String, allowStandaloneInteger: Boolean = false): Int? {
        val cleaned = normalizeDigits(rawText)
            .replace("\u00A0", " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (cleaned.isEmpty()) return null

        // Strip out phone numbers and "Page X of Y" indicators so they are never parsed as the item total
        val withoutNoise = PAGE_INDICATOR_REGEX.replace(
            PHONE_NUMBER_REGEX.replace(cleaned, " "),
            " ",
        ).trim()
        if (withoutNoise.isEmpty()) return null

        // 1. "1 - 12 of 154" / "Showing 1-12 of 154"
        RANGE_OF_TOTAL_REGEX.find(withoutNoise)?.let { match ->
            parsePositiveInt(match.groupValues[1])?.let { return it }
        }

        // 2. "of 154" / "من 154"
        OF_TOTAL_REGEX.find(withoutNoise)?.let { match ->
            parsePositiveInt(match.groupValues[1])?.let { return it }
        }

        // 3. "Total: 154" / "Results: 154" / "إجمالي 154"
        LABELED_TOTAL_REGEX.find(withoutNoise)?.let { match ->
            parsePositiveInt(match.groupValues[1])?.let { return it }
        }

        // 4. "154 Numbers" / "154 Results" / "154 رقم"
        NUMBER_BEFORE_LABEL_REGEX.find(withoutNoise)?.let { match ->
            parsePositiveInt(match.groupValues[1])?.let { return it }
        }

        // 5. Fallback for explicit user-locked selector or isolated counter badge
        if (allowStandaloneInteger && !CURRENCY_ONLY_REGEX.containsMatchIn(withoutNoise)) {
            val matches = STANDALONE_INT_REGEX.findAll(withoutNoise)
                .mapNotNull { parsePositiveInt(it.groupValues[1]) }
                .filter { it in 0..1_000_000 }
                .toList()
            if (matches.size == 1) {
                return matches.first()
            } else if (matches.size > 1) {
                // If user selected an element like "1 - 12 / 154" or "12 / 154", last number is total
                return matches.last()
            }
        }

        return null
    }

    private fun parsePositiveInt(token: String): Int? {
        val digitsOnly = token.replace(",", "").trim()
        val value = digitsOnly.toIntOrNull() ?: return null
        return if (value in 0..1_000_000) value else null
    }
}
