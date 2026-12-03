package it.pinnella.spicci.ui.navigation

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

class AddExpenseTransitionTest {
    private val button = Rect(left = 300f, top = 700f, right = 356f, bottom = 756f)
    private val page = Size(400f, 800f)

    @Test
    fun theShapeStartsOnTheButtonAndEndsOnTheWholePage() {
        assertEquals(button, AddExpenseTransition.shape(button, page, 0f))
        assertEquals(Rect(0f, 0f, 400f, 800f), AddExpenseTransition.shape(button, page, 1f))
    }

    @Test
    fun halfWayTheShapeIsHalfWayAlongTheDiagonal() {
        val shape = AddExpenseTransition.shape(button, page, 0.5f)
        assertEquals(150f, shape.left, 0.01f)
        assertEquals(350f, shape.top, 0.01f)
        assertEquals(378f, shape.right, 0.01f)
        assertEquals(778f, shape.bottom, 0.01f)
    }

    @Test
    fun thePageAppearsOnlyFromHalfOfTheWay() {
        assertEquals(0f, AddExpenseTransition.pageAlpha(0f), 0f)
        assertEquals(0f, AddExpenseTransition.pageAlpha(0.5f), 0f)
        assertEquals(0.5f, AddExpenseTransition.pageAlpha(0.75f), 0.001f)
        assertEquals(1f, AddExpenseTransition.pageAlpha(1f), 0f)
    }

    @Test
    fun thePlusSignIsGoneAfterTheFirstQuarter() {
        assertEquals(1f, AddExpenseTransition.plusAlpha(0f), 0f)
        assertEquals(0f, AddExpenseTransition.plusAlpha(0.25f), 0f)
        assertEquals(0f, AddExpenseTransition.plusAlpha(0.8f), 0f)
    }
}
