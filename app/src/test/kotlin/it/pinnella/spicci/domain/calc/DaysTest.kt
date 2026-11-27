package it.pinnella.spicci.domain.calc

import it.pinnella.spicci.domain.model.Expense
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DaysTest {

    @Test
    fun dayRangeCoversTheWholeMonth() {
        assertEquals(LocalDate.of(2026, 11, 1)..LocalDate.of(2026, 11, 30), YearMonth.of(2026, 11).dayRange())
        assertEquals(LocalDate.of(2026, 12, 1)..LocalDate.of(2026, 12, 31), YearMonth.of(2026, 12).dayRange())
        assertEquals(LocalDate.of(2026, 2, 1)..LocalDate.of(2026, 2, 28), YearMonth.of(2026, 2).dayRange())
        assertEquals(LocalDate.of(2028, 2, 1)..LocalDate.of(2028, 2, 29), YearMonth.of(2028, 2).dayRange())
    }

    @Test
    fun dayRangeEndsAreIncludedAndNeighboursExcluded() {
        val range = YearMonth.of(2026, 10).dayRange()
        assertTrue(LocalDate.of(2026, 10, 1) in range)
        assertTrue(LocalDate.of(2026, 10, 31) in range)
        assertTrue(LocalDate.of(2026, 9, 30) !in range)
        assertTrue(LocalDate.of(2026, 11, 1) !in range)
    }

    @Test
    fun noExpensesNoGroups() {
        assertEquals(emptyList<DayGroup>(), groupByDay(emptyList()))
    }

    @Test
    fun groupsByDayNewestFirstWithTotals() {
        val expenses = listOf(
            expense(id = 1, cents = 1830, day = 15, createdAt = 100),
            expense(id = 2, cents = 520, day = 15, createdAt = 300),
            expense(id = 3, cents = 6000, day = 14, createdAt = 200),
            expense(id = 4, cents = 900, day = 13, createdAt = 50),
            expense(id = 5, cents = 1400, day = 14, createdAt = 250),
        )

        val groups = groupByDay(expenses)

        assertEquals(listOf(15, 14, 13), groups.map { it.date.dayOfMonth })
        assertEquals(listOf(2350L, 7400L, 900L), groups.map { it.totalCents })
        // Within a day, the most recently created first.
        assertEquals(listOf(2L, 1L), groups[0].expenses.map { it.id })
        assertEquals(listOf(5L, 3L), groups[1].expenses.map { it.id })
    }

    @Test
    fun sameCreationMomentFallsBackToHigherId() {
        val groups = groupByDay(
            listOf(
                expense(id = 7, cents = 100, day = 1, createdAt = 10),
                expense(id = 9, cents = 100, day = 1, createdAt = 10),
                expense(id = 8, cents = 100, day = 1, createdAt = 10),
            ),
        )
        assertEquals(listOf(9L, 8L, 7L), groups.single().expenses.map { it.id })
    }

    @Test
    fun creationMomentDoesNotMoveAnExpenseToAnotherDay() {
        // Created on the 16th (late entry) but dated the 15th: it belongs to the 15th.
        val groups = groupByDay(
            listOf(
                expense(id = 1, cents = 100, day = 16, createdAt = 1),
                expense(id = 2, cents = 200, day = 15, createdAt = 2),
            ),
        )
        assertEquals(listOf(16, 15), groups.map { it.date.dayOfMonth })
        assertEquals(listOf(100L, 200L), groups.map { it.totalCents })
    }

    private fun expense(id: Long, cents: Long, day: Int, createdAt: Long) = Expense(
        id = id,
        amountCents = cents,
        date = LocalDate.of(2026, 11, day),
        categoryId = 1,
        subcategoryId = null,
        paymentMethodId = null,
        note = null,
        createdAt = createdAt,
    )
}
