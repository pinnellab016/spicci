package it.pinnella.spicci.domain.money

/**
 * Italian euro format with the symbol after the number: 1234567 -> "12.345,67 €".
 * Integer arithmetic only. Negative amounts (a negative residual) get a leading minus sign.
 */
fun formatEuro(cents: Long): String {
    // Split before taking the absolute value, so Long.MIN_VALUE cannot overflow.
    val euros = cents / 100
    val rest = cents % 100
    val sign = if (cents < 0) "-" else ""
    val euroDigits = euros.toString().removePrefix("-")
    val restDigits = (if (rest < 0) -rest else rest).toString().padStart(2, '0')
    return "$sign${groupThousands(euroDigits)},$restDigits $EURO_SUFFIX"
}

private const val EURO_SUFFIX = "€"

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
