package it.pinnella.spicci.domain.calc

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class MostUsedTest {
    private data class Item(val id: Long, val position: Int)

    private fun order(items: List<Item>, usage: Map<Long, Usage>) =
        orderByUse(items, usage, id = Item::id, position = Item::position).map { it.id }

    @Test
    fun windowIsNinetyDaysTodayIncluded() {
        assertEquals(LocalDate.of(2026, 8, 18), mostUsedWindowStart(LocalDate.of(2026, 11, 15)))
        // 18 August .. 15 November: 14 + 30 + 31 + 15 = 90 days.
        assertEquals(89L, LocalDate.of(2026, 11, 15).toEpochDay() - LocalDate.of(2026, 8, 18).toEpochDay())
        // Across a leap day: 1 March 2028 minus 89 days is 3 December 2027.
        assertEquals(LocalDate.of(2027, 12, 3), mostUsedWindowStart(LocalDate.of(2028, 3, 1)))
    }

    @Test
    fun moreExpensesInTheWindowComeFirst() {
        val items = listOf(Item(1, 0), Item(2, 1), Item(3, 2))
        val usage = mapOf(1L to Usage(1, 50), 2L to Usage(5, 10), 3L to Usage(3, 20))
        assertEquals(listOf(2L, 3L, 1L), order(items, usage))
    }

    @Test
    fun tieOnCountGoesToTheMostRecentUse() {
        val items = listOf(Item(1, 0), Item(2, 1), Item(3, 2))
        val usage = mapOf(1L to Usage(2, 100), 2L to Usage(2, 300), 3L to Usage(2, 200))
        assertEquals(listOf(2L, 3L, 1L), order(items, usage))
    }

    @Test
    fun unusedInTheWindowButUsedEarlierComesBeforeNeverUsed() {
        val items = listOf(Item(1, 0), Item(2, 1), Item(3, 2))
        // 3 has old expenses only (count 0 in the window), 1 and 2 were never used.
        val usage = mapOf(3L to Usage(0, 5))
        assertEquals(listOf(3L, 1L, 2L), order(items, usage))
    }

    @Test
    fun thenPositionThenId() {
        val items = listOf(Item(7, 2), Item(4, 0), Item(5, 1), Item(6, 1))
        assertEquals(listOf(4L, 5L, 6L, 7L), order(items, emptyMap()))
    }

    @Test
    fun emptyListStaysEmpty() {
        assertEquals(emptyList<Long>(), order(emptyList(), mapOf(1L to Usage(3, 3))))
    }
}
