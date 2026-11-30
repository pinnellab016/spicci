package it.pinnella.spicci.domain.validation

import it.pinnella.spicci.domain.model.Expense
import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeletionTest {
    private val waiting = Expense(
        id = 9,
        amountCents = 1_830,
        date = LocalDate.of(2026, 11, 15),
        categoryId = 1,
        subcategoryId = 2,
        paymentMethodId = 3,
        note = null,
        createdAt = 0,
    )

    @Test
    fun withoutExpensesAndNoUndoItCanBeDeleted() {
        assertTrue(canDeleteItem(ListItem.Category(1), storedExpenses = 0, waitingForUndo = null))
        assertTrue(canDeleteItem(ListItem.Subcategory(2), storedExpenses = 0, waitingForUndo = null))
        assertTrue(canDeleteItem(ListItem.PaymentMethod(3), storedExpenses = 0, waitingForUndo = null))
    }

    @Test
    fun oneStoredExpenseIsEnoughToRefuse() {
        assertFalse(canDeleteItem(ListItem.Category(1), storedExpenses = 1, waitingForUndo = null))
        assertFalse(canDeleteItem(ListItem.PaymentMethod(3), storedExpenses = 12, waitingForUndo = null))
    }

    @Test
    fun anExpenseWaitingForUndoCountsAsAnExpense() {
        assertFalse(canDeleteItem(ListItem.Category(1), storedExpenses = 0, waitingForUndo = waiting))
        assertFalse(canDeleteItem(ListItem.Subcategory(2), storedExpenses = 0, waitingForUndo = waiting))
        assertFalse(canDeleteItem(ListItem.PaymentMethod(3), storedExpenses = 0, waitingForUndo = waiting))
    }

    @Test
    fun anExpenseWaitingForUndoOfOtherItemsDoesNotCount() {
        assertTrue(canDeleteItem(ListItem.Category(2), storedExpenses = 0, waitingForUndo = waiting))
        assertTrue(canDeleteItem(ListItem.Subcategory(1), storedExpenses = 0, waitingForUndo = waiting))
        assertTrue(canDeleteItem(ListItem.PaymentMethod(1), storedExpenses = 0, waitingForUndo = waiting))
    }

    @Test
    fun anExpenseWithoutSubcategoryAndMethodUsesOnlyItsCategory() {
        val plain = waiting.copy(subcategoryId = null, paymentMethodId = null)
        assertTrue(plain.uses(ListItem.Category(1)))
        assertFalse(plain.uses(ListItem.Subcategory(2)))
        assertFalse(plain.uses(ListItem.PaymentMethod(3)))
    }
}
