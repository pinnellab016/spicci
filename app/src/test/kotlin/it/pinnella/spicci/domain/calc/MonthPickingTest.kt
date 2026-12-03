package it.pinnella.spicci.domain.calc

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonthPickingTest {
    private val today = LocalDate.of(2026, 11, 15)

    @Test
    fun withoutExpensesOnlyTheCurrentYear() {
        assertEquals(2026..2026, monthPickerRange(null, today).years)
    }

    @Test
    fun yearsGoBackToTheOldestExpense() {
        assertEquals(2023..2026, monthPickerRange(LocalDate.of(2023, 12, 31), today).years)
    }

    @Test
    fun anExpenseAfterTodayDoesNotAddYears() {
        // An import can bring dates after today (rule 10): the picker still stops at the current month.
        assertEquals(2026..2026, monthPickerRange(LocalDate.of(2027, 2, 1), today).years)
    }

    @Test
    fun monthsAfterTheCurrentOneCannotBePicked() {
        val range = monthPickerRange(LocalDate.of(2025, 3, 1), today)
        assertTrue(range.canPick(YearMonth.of(2026, 11)))
        assertTrue(range.canPick(YearMonth.of(2025, 1)))
        assertFalse(range.canPick(YearMonth.of(2026, 12)))
        assertFalse(range.canPick(YearMonth.of(2024, 12)))
    }

    @Test
    fun theCurrentMonthIsKeptAsFollowToday() {
        assertNull(pickedMonthKey(YearMonth.of(2026, 11), YearMonth.of(2026, 11)))
        assertNull(pickedMonthKey(YearMonth.of(2027, 1), YearMonth.of(2026, 11)))
        assertEquals("2025-04", pickedMonthKey(YearMonth.of(2025, 4), YearMonth.of(2026, 11)))
    }
}
