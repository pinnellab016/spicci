package it.pinnella.spicci.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.repo.BudgetRepository
import it.pinnella.spicci.data.repo.CategoryRepository
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.data.repo.PaymentMethodRepository
import it.pinnella.spicci.domain.calc.MonthPickerRange
import it.pinnella.spicci.domain.calc.monthPickerRange
import it.pinnella.spicci.domain.calc.pickedMonthKey
import it.pinnella.spicci.domain.calc.DayGroup
import it.pinnella.spicci.domain.calc.MonthSummary
import it.pinnella.spicci.domain.calc.budgetFor
import it.pinnella.spicci.domain.calc.groupByDay
import it.pinnella.spicci.domain.calc.millisUntilNextDay
import it.pinnella.spicci.domain.calc.monthSummary
import it.pinnella.spicci.domain.calc.spentCents
import it.pinnella.spicci.domain.model.Category
import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.domain.model.Subcategory
import it.pinnella.spicci.ui.components.MonthNeighbors
import it.pinnella.spicci.ui.expense.RecentlyDeleted
import it.pinnella.spicci.ui.expense.deleteExpenseWithUndo
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    /** The month shown: the current one unless the user went back with the month selector. */
    val month: YearMonth,
    val today: LocalDate,
    /** Days of the month with expenses, newest first. */
    val days: List<DayGroup> = emptyList(),
    /** Budget card: spent, residual, days and allowance. Null until loaded. */
    val summary: MonthSummary? = null,
    /** Every category by id, archived included, to draw each expense row. */
    val categories: Map<Long, Category> = emptyMap(),
    /** Every subcategory and payment method by id, archived included, for the second line of a row. */
    val subcategories: Map<Long, Subcategory> = emptyMap(),
    val paymentMethods: Map<Long, PaymentMethod> = emptyMap(),
    /** False until the first read from the database, so the empty state does not flash. */
    val loaded: Boolean = false,
    /** Expenses dated after the current month (an import or a time-zone change can bring them): in no total yet. */
    val futureCount: Int = 0,
    /** Elimina from the long-press menu did not reach the database. */
    val deleteFailed: Boolean = false,
) {
    /** The forward arrow stops at the current month (F5). */
    val canGoForward: Boolean get() = month < YearMonth.from(today)
    val isPastMonth: Boolean get() = month < YearMonth.from(today)
}

/**
 * Home (F4, F5, F11): the expenses of the month shown, grouped by day, with the budget card.
 *
 * The month the user picked is kept in [SavedStateHandle] (it survives a configuration change, the
 * process being killed and a trip to New expense). "No month picked" means the current month, so
 * the Home moves on by itself at midnight at the end of a month; a past month stays where it is.
 */
class HomeViewModel(
    private val expenses: ExpenseRepository,
    private val categories: CategoryRepository,
    private val paymentMethods: PaymentMethodRepository,
    private val budgets: BudgetRepository,
    private val clock: Clock,
    private val savedState: SavedStateHandle,
    private val recentlyDeleted: RecentlyDeleted,
) : ViewModel() {

    private val deleteFailed = MutableStateFlow(false)
    private val today = MutableStateFlow(LocalDate.now(clock))
    private val pickedMonth = savedState.getStateFlow<String?>(KEY_MONTH, null)

    private val monthAndDay = combine(today, pickedMonth) { day, picked ->
        day to shownMonth(picked?.let(YearMonth::parse), YearMonth.from(day))
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HomeUiState> = monthAndDay
        .flatMapLatest { (day, month) -> monthState(day, month) }
        .combine(deleteFailed) { state, failed -> state.copy(deleteFailed = failed) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = initialState(),
        )

    /**
     * The months next to the one shown, ready for the swipe: while the finger drags, the month that comes in is
     * already on screen. No month after the current one.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val neighbors: StateFlow<MonthNeighbors<HomeUiState>> = monthAndDay
        .flatMapLatest { (day, month) ->
            val next = month.plusMonths(1)
            combine(
                monthState(day, month.minusMonths(1)),
                if (next <= YearMonth.from(day)) monthState(day, next) else flowOf(null),
            ) { previous, following -> MonthNeighbors(previous, following) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonthNeighbors(null, null))

    /** Everything the Home shows for [month]. Spent comes from the same totals per (day, category) as the reports (criterion 8). */
    private fun monthState(day: LocalDate, month: YearMonth): Flow<HomeUiState> {
        val monthExpenses = combine(
            expenses.observeMonth(month),
            expenses.observeDayCategoryTotals(month, month),
            expenses.observeCountAfter(YearMonth.from(day)),
        ) { list, totals, future -> Triple(list, spentCents(totals), future) }
        return combine(
            monthExpenses,
            budgets.observeAll(),
            categories.observeAll(),
            categories.observeAllSubcategories(),
            paymentMethods.observeAll(),
        ) { (list, spent, future), allBudgets, allCategories, allSubcategories, allMethods ->
            HomeUiState(
                month = month,
                today = day,
                days = groupByDay(list),
                summary = monthSummary(month, day, spent, budgetFor(month, allBudgets)),
                categories = allCategories.associateBy { it.id },
                subcategories = allSubcategories.associateBy { it.id },
                paymentMethods = allMethods.associateBy { it.id },
                loaded = true,
                futureCount = future,
            )
        }
    }

    private fun initialState(): HomeUiState {
        val day = today.value
        return HomeUiState(month = shownMonth(pickedMonth.value?.let(YearMonth::parse), YearMonth.from(day)), today = day)
    }

    private fun currentShownMonth(): YearMonth =
        shownMonth(pickedMonth.value?.let(YearMonth::parse), YearMonth.from(today.value))

    /** F22: what the month picker offers, from the year of the oldest expense to the current month. */
    val pickerRange: StateFlow<MonthPickerRange> = combine(today, expenses.observeFirstDate()) { day, first -> monthPickerRange(first, day) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), monthPickerRange(null, today.value))

    /** F22: a month chosen in the picker. */
    fun showMonth(month: YearMonth) {
        savedState[KEY_MONTH] = pickedMonthKey(month, YearMonth.from(today.value))
    }

    fun previousMonth() {
        savedState[KEY_MONTH] = currentShownMonth().minusMonths(1).toString()
    }

    /** Forward up to the current month; there the Home goes back to following "today". */
    fun nextMonth() {
        val current = YearMonth.from(today.value)
        val next = currentShownMonth().plusMonths(1)
        savedState[KEY_MONTH] = if (next >= current) null else next.toString()
    }

    /**
     * Elimina from the long-press menu (F3): the same code as Edit expense, so the expense is
     * deleted at once and "Annulla" is offered for about 10 seconds.
     */
    fun delete(id: Long) {
        deleteFailed.value = false
        viewModelScope.launch {
            try {
                deleteExpenseWithUndo(id, expenses,recentlyDeleted, clock)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                deleteFailed.value = true
            }
        }
    }

    fun dismissDeleteFailed() {
        deleteFailed.value = false
    }

    /** Called when the screen comes back to the foreground and at midnight: the day (or month) may have changed. */
    fun refreshToday() {
        today.value = LocalDate.now(clock)
    }

    /** How long until the next day starts, for the midnight refresh while the Home stays open. */
    fun millisUntilTomorrow(): Long = millisUntilNextDay(clock.instant(), clock.zone)

    companion object {
        internal const val KEY_MONTH = "month"

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    container.expenseRepository,
                    container.categoryRepository,
                    container.paymentMethodRepository,
                    container.budgetRepository,
                    container.clock,
                    createSavedStateHandle(),
                    container.recentlyDeleted,
                )
            }
        }
    }
}

/**
 * The month to show: the one picked, or the current one when none is picked. A picked month that
 * is not before the current one (the clock went back, for example after a time zone change) is
 * shown as the current one, so the Home never shows a month after today's.
 */
internal fun shownMonth(picked: YearMonth?, current: YearMonth): YearMonth =
    if (picked == null || picked >= current) current else picked
