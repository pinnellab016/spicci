package it.pinnella.spicci.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.prefs.LastExportStore
import it.pinnella.spicci.data.repo.BudgetRepository
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.domain.calc.BackupStatus
import it.pinnella.spicci.domain.calc.backupStatus
import it.pinnella.spicci.domain.calc.budgetFor
import java.time.Clock
import java.time.YearMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class SettingsUiState(
    /** The budget in force this month, or null when none is set ("Non impostato"). */
    val budgetCents: Long? = null,
    /** F17: last export and the 30-day warning. */
    val backup: BackupStatus = BackupStatus(lastExport = null, daysSinceExport = null, overdue = false),
    val loaded: Boolean = false,
)

/** Settings of M4: "Budget mensile" and "Backup". Categories, methods and information arrive in M5. */
class SettingsViewModel(
    budgets: BudgetRepository,
    expenses: ExpenseRepository,
    lastExport: LastExportStore,
    private val clock: Clock,
) : ViewModel() {
    private val now = MutableStateFlow(clock.instant())

    val uiState: StateFlow<SettingsUiState> = combine(
        now,
        budgets.observeAll(),
        expenses.observeFirstCreatedAt(),
        lastExport.lastExportMillis,
    ) { instant, all, firstCreatedAt, lastExportAt ->
        SettingsUiState(
            budgetCents = budgetFor(YearMonth.from(instant.atZone(clock.zone)), all),
            backup = backupStatus(firstCreatedAt, lastExportAt, instant, clock.zone),
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    /** Back to the foreground: a new day or month may have started. */
    fun refreshToday() {
        now.value = clock.instant()
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    budgets = container.budgetRepository,
                    expenses = container.expenseRepository,
                    lastExport = container.lastExportStore,
                    clock = container.clock,
                )
            }
        }
    }
}
