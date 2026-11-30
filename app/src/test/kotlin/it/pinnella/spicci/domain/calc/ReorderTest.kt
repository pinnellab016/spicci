package it.pinnella.spicci.domain.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ReorderTest {
    private val list = listOf("a", "b", "c", "d")

    @Test
    fun movingDownShiftsTheOthersUp() {
        assertEquals(listOf("b", "c", "a", "d"), list.moved(0, 2))
    }

    @Test
    fun movingUpShiftsTheOthersDown() {
        assertEquals(listOf("d", "a", "b", "c"), list.moved(3, 0))
    }

    @Test
    fun oneStepUpAndDownAsTheAccessibilityActions() {
        assertEquals(listOf("a", "c", "b", "d"), list.moved(2, 1))
        assertEquals(listOf("a", "c", "b", "d"), list.moved(1, 2))
    }

    @Test
    fun sameIndexOrOutOfRangeLeavesTheListAsItIs() {
        assertSame(list, list.moved(1, 1))
        assertSame(list, list.moved(-1, 2))
        assertSame(list, list.moved(0, 4))
        assertSame(emptyList<String>(), emptyList<String>().moved(0, 0))
    }

    @Test
    fun positionsAreZeroToNMinusOneInTheGivenOrder() {
        assertEquals(mapOf(7L to 0, 3L to 1, 9L to 2), positionsFor(listOf(7L, 3L, 9L)))
        assertEquals(emptyMap<Long, Int>(), positionsFor(emptyList()))
    }

    @Test(expected = IllegalArgumentException::class)
    fun aRepeatedIdIsRefused() {
        positionsFor(listOf(1L, 2L, 1L))
    }
}
