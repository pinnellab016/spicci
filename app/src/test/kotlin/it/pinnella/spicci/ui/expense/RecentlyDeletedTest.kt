package it.pinnella.spicci.ui.expense

import it.pinnella.spicci.domain.model.Expense
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The rule "an expense waiting for Annulla counts as an expense" lasts as long as the undo window. */
class RecentlyDeletedTest {
    private val expense = Expense(1, 500, LocalDate.of(2026, 11, 15), 1, null, null, null, 0)

    @Test
    fun nothingDeletedNothingWaiting() {
        assertNull(RecentlyDeleted().waiting(nowMillis = 1_000))
    }

    @Test
    fun waitingInsideTheWindowOnly() {
        val deleted = RecentlyDeleted()
        deleted.remember(expense, deletedAtMillis = 100_000)
        assertEquals(expense, deleted.waiting(nowMillis = 100_000))
        assertEquals(expense, deleted.waiting(nowMillis = 100_000 + UNDO_WINDOW_MILLIS - 1))
        assertNull(deleted.waiting(nowMillis = 100_000 + UNDO_WINDOW_MILLIS))
    }

    @Test
    fun anExpiredEntryIsForgottenSoItCanNoLongerBeUndone() {
        val deleted = RecentlyDeleted()
        deleted.remember(expense, deletedAtMillis = 0)
        val entry = deleted.entry.value!!
        assertNull(deleted.waiting(nowMillis = UNDO_WINDOW_MILLIS + 5))
        assertNull(deleted.entry.value)
        assertNull(deleted.take(entry))
    }

    @Test
    fun aLongerWindowAskedByThePhoneIsRespected() {
        val deleted = RecentlyDeleted()
        deleted.windowMillis = 30_000
        deleted.remember(expense, deletedAtMillis = 0)
        assertEquals(expense, deleted.waiting(nowMillis = 25_000))
        assertNull(deleted.waiting(nowMillis = 30_000))
    }

    @Test
    fun aClockMovedBackKeepsItWaitingForTheWholeWindow() {
        val deleted = RecentlyDeleted()
        deleted.remember(expense, deletedAtMillis = 50_000)
        // Earlier than the deletion (time change): the undo is still offered, so it still counts.
        assertEquals(expense, deleted.waiting(nowMillis = 40_000))
        assertNull(deleted.waiting(nowMillis = 50_000 + UNDO_WINDOW_MILLIS))
    }
}
