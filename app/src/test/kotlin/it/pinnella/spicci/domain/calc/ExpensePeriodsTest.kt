package it.pinnella.spicci.domain.calc

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpensePeriodsTest {
    private fun day(y: Int, m: Int, d: Int, n: Int) = DayCount(LocalDate.of(y, m, d), n)

    @Test
    fun noExpensesNoPeriods() {
        assertEquals(ExpensePeriods.Empty, expensePeriods(emptyList()))
    }

    @Test
    fun monthsAndYearsAreSummedAndSortedNewestFirst() {
        val periods = expensePeriods(
            listOf(day(2025, 12, 31, 2), day(2026, 1, 1, 1), day(2026, 1, 31, 3), day(2026, 3, 5, 4), day(2025, 12, 1, 5)),
        )
        assertEquals(15, periods.total)
        assertEquals(
            listOf(MonthCount(YearMonth.of(2026, 3), 4), MonthCount(YearMonth.of(2026, 1), 4), MonthCount(YearMonth.of(2025, 12), 7)),
            periods.months,
        )
        assertEquals(listOf(YearCount(2026, 8), YearCount(2025, 7)), periods.years)
    }

    @Test
    fun aMonthWithoutExpensesIsNotListed() {
        val periods = expensePeriods(listOf(day(2026, 1, 10, 1), day(2026, 3, 10, 1), day(2026, 5, 10, 0)))
        assertEquals(listOf(YearMonth.of(2026, 3), YearMonth.of(2026, 1)), periods.months.map { it.month })
    }

    @Test
    fun monthRangeCoversTheFirstAndTheLastDay() {
        val february = DeletionPeriod.Month(YearMonth.of(2028, 2)).epochDayRange()
        assertEquals(LocalDate.of(2028, 2, 1).toEpochDay(), february.first)
        assertEquals(LocalDate.of(2028, 2, 29).toEpochDay(), february.last)
        val other = DeletionPeriod.Month(YearMonth.of(2027, 2)).epochDayRange()
        assertEquals(LocalDate.of(2027, 2, 28).toEpochDay(), other.last)
    }

    @Test
    fun yearRangeRunsFromJanuaryFirstToDecemberThirtyFirst() {
        val range = DeletionPeriod.Year(2026).epochDayRange()
        assertEquals(LocalDate.of(2026, 1, 1).toEpochDay(), range.first)
        assertEquals(LocalDate.of(2026, 12, 31).toEpochDay(), range.last)
    }

    @Test
    fun allCoversEveryDay() {
        val range = DeletionPeriod.All.epochDayRange()
        assertTrue(LocalDate.of(1900, 1, 1).toEpochDay() in range)
        assertTrue(LocalDate.of(2999, 12, 31).toEpochDay() in range)
    }

    @Test
    fun theWordForTheWholeArchive() {
        assertTrue(isDeleteAllConfirmed("ELIMINA"))
        assertTrue(isDeleteAllConfirmed("  elimina "))
        assertFalse(isDeleteAllConfirmed(""))
        assertFalse(isDeleteAllConfirmed("ELIMIN"))
        assertFalse(isDeleteAllConfirmed("elimina tutto"))
    }
}
