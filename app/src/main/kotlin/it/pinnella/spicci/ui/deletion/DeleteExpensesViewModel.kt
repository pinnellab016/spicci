package it.pinnella.spicci.ui.deletion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.domain.calc.DeletionPeriod
import it.pinnella.spicci.domain.calc.ExpensePeriods
import it.pinnella.spicci.domain.calc.isDeleteAllConfirmed
import it.pinnella.spicci.ui.expense.RecentlyDeleted
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Outcome shown on the page after a deletion. */
sealed interface DeleteMessage {
    data class Done(val count: Int) : DeleteMessage
    data object Failed : DeleteMessage
}

/** The confirmation asked before expenses are deleted: what, and how many. */
data class PendingDeletion(val period: DeletionPeriod, val count: Int)

data class DeleteExpensesUiState(
    val loaded: Boolean = false,
    val periods: ExpensePeriods = ExpensePeriods.Empty,
    val pending: PendingDeletion? = null,
    val busy: Boolean = false,
    val message: DeleteMessage? = null,
)

/**
 * "Elimina spese" (F21): deletes the expenses of a month, a year or the whole archive, for good. Asks first
 * (the page shows the confirmation with the number of expenses); the whole archive also wants the word typed.
 */
class DeleteExpensesViewModel(
    private val expenses: ExpenseRepository,
    private val recentlyDeleted: RecentlyDeleted,
) : ViewModel() {

    private data class Local(val pending: DeletionPeriod? = null, val busy: Boolean = false, val message: DeleteMessage? = null)

    private val local = MutableStateFlow(Local())

    val uiState: StateFlow<DeleteExpensesUiState> = combine(expenses.observePeriods(), local) { periods, l ->
        DeleteExpensesUiState(
            loaded = true,
            periods = periods,
            pending = l.pending?.let { PendingDeletion(it, countOf(it, periods)) },
            busy = l.busy,
            message = l.message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DeleteExpensesUiState())

    /** The user chose a period: show the confirmation. Nothing is deleted yet. */
    fun ask(period: DeletionPeriod) {
        if (local.value.busy) return
        local.update { it.copy(pending = period, message = null) }
    }

    fun cancel() {
        local.update { it.copy(pending = null) }
    }

    /** "Elimina" in the confirmation. [typed] is what the user wrote: for the whole archive it must be the word. */
    fun confirm(typed: String) {
        val period = local.value.pending ?: return
        if (local.value.busy) return
        if (period == DeletionPeriod.All && !isDeleteAllConfirmed(typed)) return
        local.update { it.copy(busy = true, pending = null, message = null) }
        // Before the deletion: no "Annulla" may put back an expense of a period that was just emptied.
        recentlyDeleted.clear()
        viewModelScope.launch {
            val message = try {
                // Not cancelled by leaving the page: the statement runs to its end, all or nothing.
                DeleteMessage.Done(withContext(NonCancellable) { expenses.deletePeriod(period) })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DeleteMessage.Failed
            }
            local.update { it.copy(busy = false, message = message) }
        }
    }

    private fun countOf(period: DeletionPeriod, periods: ExpensePeriods): Int = when (period) {
        is DeletionPeriod.Month -> periods.months.firstOrNull { it.month == period.month }?.count ?: 0
        is DeletionPeriod.Year -> periods.years.firstOrNull { it.year == period.year }?.count ?: 0
        DeletionPeriod.All -> periods.total
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { DeleteExpensesViewModel(container.expenseRepository, container.recentlyDeleted) }
        }
    }
}
