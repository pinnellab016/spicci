package it.pinnella.spicci.ui.expense

import it.pinnella.spicci.domain.model.Expense
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The expense just deleted, kept in memory at app level so "Annulla" can put it back
 * (docs/PIANO-TECNICO.md, section 9). Only the latest deletion can be undone: a new one replaces it.
 */
class RecentlyDeleted {
    /** [deletedAtMillis] comes from the app clock and starts the 10-second undo window. */
    data class Entry(val expense: Expense, val deletedAtMillis: Long)

    private val _entry = MutableStateFlow<Entry?>(null)
    val entry: StateFlow<Entry?> = _entry.asStateFlow()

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
     * After an import the old data is gone: an "Annulla" left from before would put an expense of
     * the old data among the new one (or fail on its references). The snackbar goes away with it.
     */
    fun clear() {
        _entry.value = null
    }
}
