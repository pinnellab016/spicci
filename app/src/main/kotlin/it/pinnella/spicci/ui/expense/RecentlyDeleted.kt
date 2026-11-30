package it.pinnella.spicci.ui.expense

import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.domain.model.Expense
import java.time.Clock
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * The expense just deleted, kept in memory at app level so "Annulla" can put it back
 * (docs/PIANO-TECNICO.md, section 9). Only the latest deletion can be undone: a new one replaces it.
 */
class RecentlyDeleted {
    /** [deletedAtMillis] comes from the app clock and starts the 10-second undo window. */
    data class Entry(val expense: Expense, val deletedAtMillis: Long)

    private val _entry = MutableStateFlow<Entry?>(null)
    val entry: StateFlow<Entry?> = _entry.asStateFlow()

    /**
     * Length of the undo window: [UNDO_WINDOW_MILLIS], or longer when the phone asks for longer
     * timeouts (accessibility). Set by the snackbar, which knows the phone's setting.
     */
    @Volatile
    var windowMillis: Long = UNDO_WINDOW_MILLIS

    fun remember(expense: Expense, deletedAtMillis: Long) {
        _entry.value = Entry(expense, deletedAtMillis)
    }

    /** Hands [entry] over for undo, once: a second tap or an expired entry gets null. */
    fun take(entry: Entry): Entry? = if (_entry.compareAndSet(entry, null)) entry else null

    /** The undo window of [entry] is over: the deletion stays. */
    fun forget(entry: Entry) {
        _entry.compareAndSet(entry, null)
    }

    /**
     * The expense whose "Annulla" is still offered at [nowMillis], or null. An entry whose window
     * is over is forgotten here, even if no snackbar was on screen to end it (the user was on a
     * full-screen page): from then on it can no longer come back, so it stops counting as an
     * expense of its category, subcategory and method (docs/SPEC.md, "Gestione di categorie e metodi").
     */
    fun waiting(nowMillis: Long): Expense? {
        val current = _entry.value ?: return null
        if (undoTimeLeft(current.deletedAtMillis, nowMillis, windowMillis) > 0) return current.expense
        forget(current)
        return null
    }

    /**
     * After an import the old data is gone: an "Annulla" left from before would put an expense of
     * the old data among the new one (or fail on its references). The snackbar goes away with it.
     */
    fun clear() {
        _entry.value = null
    }
}

/**
 * F3: deletes expense [id] at once and leaves it to [recentlyDeleted] for "Annulla". The one path
 * for every deletion of an expense: Edit expense and the long press on the Home both call it.
 * Not cancellable: once deleted, the expense must reach the undo holder even if the screen goes.
 * Returns false when the expense no longer exists (nothing deleted).
 */
suspend fun deleteExpenseWithUndo(
    id: Long,
    expenses: ExpenseRepository,
    recentlyDeleted: RecentlyDeleted,
    clock: Clock,
): Boolean = withContext(NonCancellable) {
    val deleted = expenses.delete(id) ?: return@withContext false
    recentlyDeleted.remember(deleted, deletedAtMillis = clock.millis())
    true
}
