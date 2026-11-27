package it.pinnella.spicci.domain.money

import org.junit.Assert.assertEquals
import org.junit.Test

class EuroTest {
    @Test
    fun formatsCentsWithCommaAndSymbolAfter() {
        assertEquals("0,00 €", formatEuro(0))
        assertEquals("0,05 €", formatEuro(5))
        assertEquals("0,50 €", formatEuro(50))
        assertEquals("1,00 €", formatEuro(100))
        assertEquals("18,30 €", formatEuro(1830))
        assertEquals("999,99 €", formatEuro(99_999))
    }

    @Test
    fun groupsThousandsWithDots() {
        assertEquals("1.000,00 €", formatEuro(100_000))
        assertEquals("1.234,56 €", formatEuro(123_456))
        assertEquals("12.345,67 €", formatEuro(1_234_567))
        assertEquals("123.456,78 €", formatEuro(12_345_678))
        assertEquals("1.000.000,00 €", formatEuro(100_000_000))
    }

    @Test
    fun negativeAmountsKeepTheMinusInFront() {
        assertEquals("-0,05 €", formatEuro(-5))
        assertEquals("-1,00 €", formatEuro(-100))
        assertEquals("-412,60 €", formatEuro(-41_260))
        assertEquals("-1.234,56 €", formatEuro(-123_456))
    }

    @Test
    fun extremesDoNotOverflow() {
        assertEquals("92.233.720.368.547.758,07 €", formatEuro(Long.MAX_VALUE))
        assertEquals("-92.233.720.368.547.758,08 €", formatEuro(Long.MIN_VALUE))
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
}
