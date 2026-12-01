package it.pinnella.spicci.domain.money

import org.junit.Assert.assertEquals
import org.junit.Test

class EuroTest {
    @Test
    fun formatsCentsWithCommaAndSymbolAfter() {
        assertEquals("0,00\u00A0€", formatEuro(0))
        assertEquals("0,05\u00A0€", formatEuro(5))
        assertEquals("0,50\u00A0€", formatEuro(50))
        assertEquals("1,00\u00A0€", formatEuro(100))
        assertEquals("18,30\u00A0€", formatEuro(1830))
        assertEquals("999,99\u00A0€", formatEuro(99_999))
    }

    @Test
    fun groupsThousandsWithDots() {
        assertEquals("1.000,00\u00A0€", formatEuro(100_000))
        assertEquals("1.234,56\u00A0€", formatEuro(123_456))
        assertEquals("12.345,67\u00A0€", formatEuro(1_234_567))
        assertEquals("123.456,78\u00A0€", formatEuro(12_345_678))
        assertEquals("1.000.000,00\u00A0€", formatEuro(100_000_000))
    }

    @Test
    fun negativeAmountsStartWithTheMinusSign() {
        assertEquals("\u22120,05\u00A0€", formatEuro(-5))
        assertEquals("\u22121,00\u00A0€", formatEuro(-100))
        assertEquals("\u2212412,60\u00A0€", formatEuro(-41_260))
        assertEquals("\u22121.234,56\u00A0€", formatEuro(-123_456))
    }

    @Test
    fun usesNoBreakSpaceAndTypographicMinus() {
        val text = formatEuro(-1830)
        assertEquals('−', text.first())
        assertEquals(' ', text[text.length - 2])
        assertEquals(false, text.contains(' '))
        assertEquals(false, text.contains('-'))
        assertEquals(' ', AmountInput("18,3").displayText().let { it[it.length - 2] })
    }

    @Test
    fun extremesDoNotOverflow() {
        assertEquals("92.233.720.368.547.758,07\u00A0€", formatEuro(Long.MAX_VALUE))
        assertEquals("\u221292.233.720.368.547.758,08\u00A0€", formatEuro(Long.MIN_VALUE))
    }

    @Test
    fun groupThousandsHandlesEveryLength() {
        assertEquals("0", groupThousands("0"))
        assertEquals("12", groupThousands("12"))
        assertEquals("123", groupThousands("123"))
        assertEquals("1.234", groupThousands("1234"))
        assertEquals("12.345", groupThousands("12345"))
        assertEquals("123.456", groupThousands("123456"))
        assertEquals("1.234.567", groupThousands("1234567"))
    }

    @Test
    fun wholeEurosRoundHalfUpAndGroupThousands() {
        assertEquals("0", formatWholeEuros(0))
        assertEquals("0", formatWholeEuros(49))
        assertEquals("1", formatWholeEuros(50))
        assertEquals("700", formatWholeEuros(70_000))
        assertEquals("1.400", formatWholeEuros(140_000))
        assertEquals("1.463", formatWholeEuros(146_250))
        assertEquals("999.999", formatWholeEuros(99_999_949))
    }

    @Test
    fun signedEuroAlwaysWritesPlusOrMinus() {
        assertEquals("+38,20${NO_BREAK_SPACE}€", formatSignedEuro(3_820))
        assertEquals("${MINUS_SIGN}21,50${NO_BREAK_SPACE}€", formatSignedEuro(-2_150))
        assertEquals("0,00${NO_BREAK_SPACE}€", formatSignedEuro(0))
    }
}
