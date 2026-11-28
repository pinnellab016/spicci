package it.pinnella.spicci.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class ExpenseDetailsTest {
    @Test
    fun subcategoryAndMethodInThisOrder() {
        assertEquals(listOf("Supermercato", "Carta"), expenseDetailParts("Supermercato", "Carta", "nota"))
    }

    @Test
    fun onlyThePartsTheExpenseHas() {
        assertEquals(listOf("Supermercato"), expenseDetailParts("Supermercato", null, null))
        assertEquals(listOf("Carta"), expenseDetailParts(null, "Carta", "nota"))
    }

    @Test
    fun noteOnlyWithoutSubcategoryAndMethod() {
        assertEquals(listOf("Caffè con Luca"), expenseDetailParts(null, null, "Caffè con Luca"))
    }

    @Test
    fun nothingMeansOneLine() {
        assertEquals(emptyList<String>(), expenseDetailParts(null, null, null))
        assertEquals(emptyList<String>(), expenseDetailParts(null, null, "  "))
    }
}
