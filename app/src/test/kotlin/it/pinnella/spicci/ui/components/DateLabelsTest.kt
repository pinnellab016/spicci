package it.pinnella.spicci.ui.components

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class DateLabelsTest {
    @Test
    fun shortDateIsLowerCaseItalian() {
        assertEquals("dom 15 nov", formatShortDate(LocalDate.of(2026, 11, 15)))
        assertEquals("sab 14 nov", formatShortDate(LocalDate.of(2026, 11, 14)))
        assertEquals("ven 1 gen", formatShortDate(LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun monthTitleIsCapitalised() {
        assertEquals("Novembre 2026", formatMonthTitle(YearMonth.of(2026, 11)))
        assertEquals("Gennaio 2027", formatMonthTitle(YearMonth.of(2027, 1)))
    }

    @Test
    fun pickerMillisRoundTripWithoutTimeZones() {
        listOf(
            LocalDate.of(2026, 10, 31),
            LocalDate.of(2026, 11, 1),
            LocalDate.of(1970, 1, 1),
            LocalDate.of(1969, 12, 31),
            LocalDate.of(2028, 2, 29),
        ).forEach { date ->
            assertEquals(date, pickerMillisToDate(date.toPickerMillis()))
            // Any moment of that UTC day maps back to the same day.
            assertEquals(date, pickerMillisToDate(date.toPickerMillis() + MILLIS_PER_DAY - 1))
        }
    }
}
