package it.pinnella.spicci.domain.money

/** A key of the app keypad. */
sealed interface KeypadKey {
    data class Digit(val value: Int) : KeypadKey {
        init {
            require(value in 0..9) { "Digit out of range: $value" }
        }
    }

    data object Comma : KeypadKey
    data object Backspace : KeypadKey
}

/**
 * What the user typed on the app keypad, as text in Italian notation: "18,3" means 18,30 €.
 *
 * Rules: digits and at most one comma; at most two decimals; no leading zeros ("05" becomes "5");
 * a comma typed first becomes "0,"; at most six integer digits, so the amount never goes over
 * [MAX_CENTS]. A key that would break a rule is ignored.
 * Invalid keys leave the input unchanged, so the text is always well formed.
 */
data class AmountInput(val text: String = "") {

    init {
        require(isWellFormed(text)) { "Malformed amount text: $text" }
    }

    fun press(key: KeypadKey): AmountInput = when (key) {
        is KeypadKey.Digit -> typeDigit(key.value)
        KeypadKey.Comma -> typeComma()
        KeypadKey.Backspace -> AmountInput(text.dropLast(1))
    }

    /** The amount in cents, or null when nothing has been typed. "12," is 1200. */
    fun toCents(): Long? {
        if (text.isEmpty()) return null
        val integerPart = text.substringBefore(',')
        val decimals = text.substringAfter(',', missingDelimiterValue = "").padEnd(2, '0')
        return integerPart.toLong() * 100 + decimals.toLong()
    }

    /**
     * The text shown above the keypad: thousands grouped and the euro symbol, decimals as typed.
     * "1234,5" -> "1.234,5 €"; empty -> "0 €". Same no-break space before € as [formatEuro].
     */
    fun displayText(): String {
        val integerPart = text.substringBefore(',').ifEmpty { "0" }
        val decimalPart = if (',' in text) "," + text.substringAfter(',') else ""
        return "${groupThousands(integerPart)}$decimalPart$EURO_SUFFIX"
    }

    private fun typeDigit(digit: Int): AmountInput {
        val candidate = if (text == "0") digit.toString() else text + digit
        return if (isWellFormed(candidate)) AmountInput(candidate) else this
    }

    private fun typeComma(): AmountInput = when {
        ',' in text -> this
        text.isEmpty() -> AmountInput("0,")
        else -> AmountInput("$text,")
    }

    companion object {
        /** 999.999,99 €: the largest amount the keypad accepts (six integer digits). */
        const val MAX_CENTS: Long = 99_999_999

        private val WELL_FORMED = Regex("""^$|^(0|[1-9][0-9]{0,5})(,[0-9]{0,2})?$""")

        fun isWellFormed(text: String): Boolean = WELL_FORMED.matches(text)

        /**
         * The keypad text of a stored amount, always with two decimals: 1830 -> "18,30", 500 -> "5,00".
         * Null when the amount cannot be typed on the keypad (not positive, or over [MAX_CENTS]).
         */
        fun fromCents(cents: Long): AmountInput? {
            if (cents <= 0 || cents > MAX_CENTS) return null
            return AmountInput("${cents / 100},${(cents % 100).toString().padStart(2, '0')}")
        }
    }
}
