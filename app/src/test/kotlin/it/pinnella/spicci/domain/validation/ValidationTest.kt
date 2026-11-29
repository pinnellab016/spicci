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

    @Test
    fun subcategoryMustBelongToTheChosenCategory() {
        val draft = ExpenseDraft(100, today, categoryId = 1, subcategoryId = 10)
        assertEquals(emptySet<ExpenseError>(), validateExpenseDraft(draft, today, subcategoryOwnerId = 1))
        assertEquals(
            setOf(ExpenseError.SubcategoryNotInCategory),
            validateExpenseDraft(draft, today, subcategoryOwnerId = 2),
        )
        // Unknown subcategory.
        assertEquals(
            setOf(ExpenseError.SubcategoryNotInCategory),
            validateExpenseDraft(draft, today, subcategoryOwnerId = null),
        )
        // Subcategory without a category.
        assertEquals(
            setOf(ExpenseError.CategoryMissing, ExpenseError.SubcategoryNotInCategory),
            validateExpenseDraft(draft.copy(categoryId = null), today, subcategoryOwnerId = 1),
        )
    }

    @Test
    fun noSubcategoryNeedsNoOwner() {
        assertEquals(
            emptySet<ExpenseError>(),
            validateExpenseDraft(ExpenseDraft(100, today, 1, paymentMethodId = 3, note = "pizza"), today),
        )
    }

    @Test
    fun noteIsOneTrimmedLineOrNothing() {
        assertEquals(null, normalizeNote(null))
        assertEquals(null, normalizeNote(""))
        assertEquals(null, normalizeNote("   "))
        assertEquals(null, normalizeNote("\n\r\n"))
        assertEquals("pizza", normalizeNote("  pizza "))
        assertEquals("pizza con amici", normalizeNote("pizza\ncon amici"))
        assertEquals("a b", normalizeNote("a\r\n\r\nb"))
    }

    @Test
    fun namesInOneListMustBeDistinct() {
        assertTrue(areNamesDistinct(emptyList()))
        assertTrue(areNamesDistinct(listOf("Mercato", "Supermercato")))
        assertFalse(areNamesDistinct(listOf("Mercato", " mercato ")))
    }

    @Test
    fun budgetAmountIsPositiveAndWithinTheKeypadLimit() {
        assertFalse(isValidBudgetAmount(null))
        assertFalse(isValidBudgetAmount(0))
        assertFalse(isValidBudgetAmount(-100))
        assertTrue(isValidBudgetAmount(1))
        assertTrue(isValidBudgetAmount(99_999_999))
        assertFalse(isValidBudgetAmount(100_000_000))
    }
}
