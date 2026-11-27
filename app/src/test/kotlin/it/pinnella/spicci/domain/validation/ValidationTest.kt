package it.pinnella.spicci.domain.validation

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidationTest {
    private val today = LocalDate.of(2026, 11, 15)

    @Test
    fun completeDraftIsValid() {
        assertEquals(emptySet<ExpenseError>(), validateExpenseDraft(ExpenseDraft(1830, today, 1), today))
        assertEquals(emptySet<ExpenseError>(), validateExpenseDraft(ExpenseDraft(1, today, 1), today))
    }

    @Test
    fun amountMustBeGreaterThanZero() {
        assertEquals(setOf(ExpenseError.AmountNotPositive), validateExpenseDraft(ExpenseDraft(null, today, 1), today))
        assertEquals(setOf(ExpenseError.AmountNotPositive), validateExpenseDraft(ExpenseDraft(0, today, 1), today))
        assertEquals(setOf(ExpenseError.AmountNotPositive), validateExpenseDraft(ExpenseDraft(-100, today, 1), today))
    }

    @Test
    fun categoryIsRequired() {
        assertEquals(setOf(ExpenseError.CategoryMissing), validateExpenseDraft(ExpenseDraft(100, today, null), today))
    }

    @Test
    fun pastDatesAreAcceptedFutureDatesAreNot() {
        assertEquals(emptySet<ExpenseError>(), validateExpenseDraft(ExpenseDraft(100, today.minusDays(1), 1), today))
        assertEquals(emptySet<ExpenseError>(), validateExpenseDraft(ExpenseDraft(100, LocalDate.of(2020, 2, 29), 1), today))
        assertEquals(setOf(ExpenseError.DateInFuture), validateExpenseDraft(ExpenseDraft(100, today.plusDays(1), 1), today))
    }

    @Test
    fun allErrorsAtOnce() {
        assertEquals(
            setOf(ExpenseError.AmountNotPositive, ExpenseError.CategoryMissing, ExpenseError.DateInFuture),
            validateExpenseDraft(ExpenseDraft(null, today.plusDays(1), null), today),
        )
    }

    @Test
    fun namesIgnoreCaseAndOuterSpaces() {
        val active = listOf("Casa", "Svago")
        assertFalse(isNameAvailable("casa", active))
        assertFalse(isNameAvailable("  CASA  ", active))
        assertFalse(isNameAvailable("Svago\t", active))
        assertTrue(isNameAvailable("Case", active))
        assertTrue(isNameAvailable("Ca sa", active))
        assertTrue(isNameAvailable("Casa", emptyList()))
    }

    @Test
    fun nameComparisonUsesItalianLowerCase() {
        assertFalse(isNameAvailable("CAFFÈ", listOf("caffè")))
        assertFalse(isNameAvailable("ÌTALIA", listOf("ìtalia")))
        assertEquals("città", normalizeName("  CITTÀ "))
    }
}
