package it.pinnella.spicci.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.repo.CategoryRepository
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.data.repo.PaymentMethodRepository
import it.pinnella.spicci.domain.calc.DayGroup
import it.pinnella.spicci.domain.calc.groupByDay
import it.pinnella.spicci.domain.model.Category
import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.domain.model.Subcategory
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val month: YearMonth,
    val today: LocalDate,
    /** Days of the month with expenses, newest first. */
    val days: List<DayGroup> = emptyList(),
    /** Every category by id, archived included, to draw each expense row. */
    val categories: Map<Long, Category> = emptyMap(),
    /** Every subcategory and payment method by id, archived included, for the second line of a row. */
    val subcategories: Map<Long, Subcategory> = emptyMap(),
    val paymentMethods: Map<Long, PaymentMethod> = emptyMap(),
    /** False until the first read from the database, so the empty state does not flash. */
    val loaded: Boolean = false,
)

/** Home of M2: the current month's expenses grouped by day. Budget card and month selector arrive in M3. */
class HomeViewModel(
    expenses: ExpenseRepository,
    categories: CategoryRepository,
    paymentMethods: PaymentMethodRepository,
    private val clock: Clock,
) : ViewModel() {

    private val today = MutableStateFlow(LocalDate.now(clock))

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HomeUiState> = today
        .flatMapLatest { day ->
            val month = YearMonth.from(day)
            combine(
                expenses.observeMonth(month),
                categories.observeAll(),
                categories.observeAllSubcategories(),
                paymentMethods.observeAll(),
            ) { monthExpenses, allCategories, allSubcategories, allMethods ->
                HomeUiState(
                    month = month,
                    today = day,
                    days = groupByDay(monthExpenses),
                    categories = allCategories.associateBy { it.id },
                    subcategories = allSubcategories.associateBy { it.id },
                    paymentMethods = allMethods.associateBy { it.id },
                    loaded = true,
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState(month = YearMonth.from(today.value), today = today.value),
        )

    /** Called when the screen comes back to the foreground: the day (or month) may have changed. */
    fun refreshToday() {
        today.value = LocalDate.now(clock)
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    container.expenseRepository,
                    container.categoryRepository,
                    container.paymentMethodRepository,
                    container.clock,
                )
            }
        }
    }
}
