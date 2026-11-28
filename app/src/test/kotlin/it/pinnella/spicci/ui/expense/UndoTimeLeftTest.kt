package it.pinnella.spicci.ui.expense

import org.junit.Assert.assertEquals
import org.junit.Test

class UndoTimeLeftTest {
    private val window = UNDO_WINDOW_MILLIS

    @Test
    fun fullWindowRightAfterTheDeletion() {
        assertEquals(10_000L, undoTimeLeft(deletedAtMillis = 1_000, nowMillis = 1_000, windowMillis = window))
    }

    @Test
    fun timeSpentElsewhereIsSubtracted() {
        // Six seconds in New expense: four left when back on the Home.
        assertEquals(4_000L, undoTimeLeft(deletedAtMillis = 1_000, nowMillis = 7_000, windowMillis = window))
    }

    @Test
    fun windowOverMeansFinal() {
        assertEquals(0L, undoTimeLeft(deletedAtMillis = 1_000, nowMillis = 11_000, windowMillis = window))
        assertEquals(-5_000L, undoTimeLeft(deletedAtMillis = 1_000, nowMillis = 16_000, windowMillis = window))
    }

    @Test
    fun clockMovedBackDoesNotStretchTheWindow() {
        assertEquals(10_000L, undoTimeLeft(deletedAtMillis = 50_000, nowMillis = 20_000, windowMillis = window))
    }

    @Test
    fun longerAccessibilityTimeoutIsUsed() {
        assertEquals(25_000L, undoTimeLeft(deletedAtMillis = 0, nowMillis = 5_000, windowMillis = 30_000))
    }
}
