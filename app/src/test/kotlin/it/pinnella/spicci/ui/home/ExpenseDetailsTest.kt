package it.pinnella.spicci.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseDetailsTest {
    @Test
    fun subcategoryAndMethodInThisOrder() {
        assertEquals(listOf("Supermercato", "Carta"), expenseDetailParts("Supermercato", "Carta"))
    }

    @Test
    fun onlyThePartsTheExpenseHas() {
        assertEquals(listOf("Supermercato"), expenseDetailParts("Supermercato", null))
        assertEquals(listOf("Carta"), expenseDetailParts(null, "Carta"))
    }

    @Test
    fun nothingMeansNoSecondLine() {
        assertEquals(emptyList<String>(), expenseDetailParts(null, null))
    }

    @Test
    fun theNoteIsShownWhateverElseTheExpenseHas() {
        assertEquals("Caffè con Luca", expenseNote("Caffè con Luca"))
        assertEquals("Caffè con Luca", expenseNote("  Caffè con Luca "))
    }

    @Test
    fun noNoteWhenMissingOrBlank() {
        assertNull(expenseNote(null))
        assertNull(expenseNote(""))
        assertNull(expenseNote("   "))
    }
}
