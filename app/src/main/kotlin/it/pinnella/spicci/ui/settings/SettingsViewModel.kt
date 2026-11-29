package it.pinnella.spicci.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.repo.BudgetRepository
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
    val loaded: Boolean = false,
)

/** Settings of M3: only the "Budget mensile" row. Categories, methods and backup arrive in M4 and M5. */
class SettingsViewModel(budgets: BudgetRepository, private val clock: Clock) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now(clock))

    val uiState: StateFlow<SettingsUiState> = combine(month, budgets.observeAll()) { current, all ->
        SettingsUiState(budgetCents = budgetFor(current, all), loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    /** Back to the foreground: a new month may have started. */
    fun refreshToday() {
        month.value = YearMonth.now(clock)
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { SettingsViewModel(container.budgetRepository, container.clock) }
        }
    }
}
