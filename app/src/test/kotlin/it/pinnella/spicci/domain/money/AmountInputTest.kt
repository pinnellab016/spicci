package it.pinnella.spicci.domain.money

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AmountInputTest {

    private fun type(keys: String, from: AmountInput = AmountInput()): AmountInput =
        keys.fold(from) { input, char ->
            input.press(
                when (char) {
                    ',' -> KeypadKey.Comma
                    '<' -> KeypadKey.Backspace
                    else -> KeypadKey.Digit(char.digitToInt())
                },
            )
        }

    @Test
    fun emptyInputHasNoAmount() {
        assertNull(AmountInput().toCents())
        assertEquals("0\u00A0€", AmountInput().displayText())
    }

    @Test
    fun integersAndDecimalsBecomeCents() {
        assertEquals(1800L, type("18").toCents())
        assertEquals(1830L, type("18,3").toCents())
        assertEquals(1830L, type("18,30").toCents())
        assertEquals(1805L, type("18,05").toCents())
        assertEquals(1800L, type("18,").toCents())
        assertEquals(5L, type("0,05").toCents())
        assertEquals(1L, type("0,01").toCents())
    }

    @Test
    fun atMostTwoDecimals() {
        val input = type("1,999")
        assertEquals("1,99", input.text)
        assertEquals(199L, input.toCents())
    }

    @Test
    fun onlyOneComma() {
        assertEquals("1,5", type("1,,5").text)
        assertEquals("1,5", type("1,5,").text)
    }

    @Test
    fun commaFirstBecomesZeroComma() {
        assertEquals("0,", type(",").text)
        assertEquals(50L, type(",5").toCents())
    }

    @Test
    fun noLeadingZeros() {
        assertEquals("5", type("05").text)
        assertEquals("0", type("000").text)
        assertEquals(0L, type("0").toCents())
        assertEquals("0,05", type("0,05").text)
    }

    @Test
    fun backspaceRemovesOneCharacterAtATime() {
        assertEquals("18,", type("18,3<").text)
        assertEquals("18", type("18,3<<").text)
        assertEquals("", type("18<<").text)
        assertEquals("", type("<").text)
        assertEquals("0", type(",<").text)
    }

    @Test
    fun capIsSixIntegerDigits() {
        assertEquals("999999", type("9999999").text)
        assertEquals(AmountInput.MAX_CENTS, type("999999,99").toCents())
        assertEquals(AmountInput.MAX_CENTS, type("9999999,999").toCents())
        assertEquals("100000", type("1000000").text)
    }

    @Test
    fun displayGroupsThousandsAndKeepsTypedDecimals() {
        assertEquals("18\u00A0€", type("18").displayText())
        assertEquals("18,3\u00A0€", type("18,3").displayText())
        assertEquals("18,30\u00A0€", type("18,30").displayText())
        assertEquals("0,\u00A0€", type(",").displayText())
        assertEquals("1.234,5\u00A0€", type("1234,5").displayText())
        assertEquals("999.999,99\u00A0€", type("999999,99").displayText())
    }

    @Test
    fun wellFormedRule() {
        assertTrue(AmountInput.isWellFormed(""))
        assertTrue(AmountInput.isWellFormed("0,"))
        assertTrue(AmountInput.isWellFormed("12,34"))
        assertFalse(AmountInput.isWellFormed("012"))
        assertFalse(AmountInput.isWellFormed("1,234"))
        assertFalse(AmountInput.isWellFormed(",5"))
        assertFalse(AmountInput.isWellFormed("1.5"))
        assertFalse(AmountInput.isWellFormed("1234567"))
        assertFalse(AmountInput.isWellFormed("-5"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun malformedTextIsRejected() {
        AmountInput("12,345")
    }

    @Test
    fun storedAmountBecomesKeypadTextWithTwoDecimals() {
        assertEquals("18,30", AmountInput.fromCents(1830)?.text)
        assertEquals("5,00", AmountInput.fromCents(500)?.text)
        assertEquals("0,05", AmountInput.fromCents(5)?.text)
        assertEquals("999999,99", AmountInput.fromCents(AmountInput.MAX_CENTS)?.text)
        assertEquals(1830L, AmountInput.fromCents(1830)?.toCents())
        assertEquals(AmountInput.MAX_CENTS, AmountInput.fromCents(AmountInput.MAX_CENTS)?.toCents())
    }

    @Test
    fun amountsTheKeypadCannotTypeHaveNoText() {
        assertEquals(null, AmountInput.fromCents(0))
        assertEquals(null, AmountInput.fromCents(-100))
        assertEquals(null, AmountInput.fromCents(AmountInput.MAX_CENTS + 1))
    }
}
