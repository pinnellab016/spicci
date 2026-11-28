package it.pinnella.spicci.domain.money

/**
 * Italian euro format with the symbol after the number: 1234567 -> "12.345,67 €".
 * Integer arithmetic only. The space before € is a no-break space ([NO_BREAK_SPACE]), so the
 * symbol never wraps to a line of its own. Negative amounts (a negative residual) start with the
 * typographic minus [MINUS_SIGN], as in the mockups: "−412,60 €".
 */
fun formatEuro(cents: Long): String {
    // Split before taking the absolute value, so Long.MIN_VALUE cannot overflow.
    val euros = cents / 100
    val rest = cents % 100
    val sign = if (cents < 0) MINUS_SIGN.toString() else ""
    val euroDigits = euros.toString().removePrefix("-")
    val restDigits = (if (rest < 0) -rest else rest).toString().padStart(2, '0')
    return "$sign${groupThousands(euroDigits)},$restDigits$EURO_SUFFIX"
}

/** U+00A0: keeps the euro symbol on the same line as the number. */
const val NO_BREAK_SPACE: Char = '\u00A0'

/** U+2212, the minus sign of the mockups (not the hyphen "-"). */
const val MINUS_SIGN: Char = '\u2212'

/** What follows every amount on screen: a no-break space and the euro symbol. */
internal const val EURO_SUFFIX: String = "\u00A0€"

/** "1234567" -> "1.234.567". Expects digits only. */
internal fun groupThousands(digits: String): String {
    val firstGroup = digits.length % 3
    val builder = StringBuilder()
    digits.forEachIndexed { index, char ->
        if (index > 0 && (index - firstGroup) % 3 == 0) builder.append('.')
        builder.append(char)
    }
    return builder.toString()
}
