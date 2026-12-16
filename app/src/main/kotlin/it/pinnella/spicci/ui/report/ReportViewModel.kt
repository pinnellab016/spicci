package it.pinnella.spicci.ui.report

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
import it.pinnella.spicci.domain.calc.CategoryDelta
import it.pinnella.spicci.domain.calc.CategoryShare
import it.pinnella.spicci.domain.calc.MonthBar
import it.pinnella.spicci.domain.calc.MonthSummary
import it.pinnella.spicci.domain.calc.MonthsChartGeometry
import it.pinnella.spicci.domain.calc.PaymentFilter
import it.pinnella.spicci.domain.calc.TrendChartGeometry
import it.pinnella.spicci.domain.calc.budgetFor
import it.pinnella.spicci.domain.calc.categoryBreakdown
import it.pinnella.spicci.domain.calc.categoryDeltas
import it.pinnella.spicci.domain.calc.comparisonSelection
import it.pinnella.spicci.domain.calc.cumulativeByDay
import it.pinnella.spicci.domain.calc.millisUntilNextDay
import it.pinnella.spicci.domain.calc.monthSummary
import it.pinnella.spicci.domain.calc.monthlyComparison
import it.pinnella.spicci.domain.calc.monthsChartGeometry
import it.pinnella.spicci.domain.calc.spentCents
import it.pinnella.spicci.domain.calc.totalsByCategory
import it.pinnella.spicci.domain.calc.totalsByDay
import it.pinnella.spicci.domain.calc.totalsByMonth
import it.pinnella.spicci.domain.calc.totalsIn
import it.pinnella.spicci.domain.calc.trendChartGeometry
import it.pinnella.spicci.domain.calc.uniformPaceCents
import it.pinnella.spicci.domain.model.Budget
import it.pinnella.spicci.domain.model.Category
import it.pinnella.spicci.ui.components.MonthNeighbors
import it.pinnella.spicci.ui.home.shownMonth
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

enum class ReportTab { Categories, Trend, Months }

/** One row of the Categorie report. [category] is null only if the database lost it (never expected). */
data class CategoryRow(val share: CategoryShare, val category: Category?)

data class CategoriesReportState(
    val month: YearMonth,
    val canGoForward: Boolean,
    val totalCents: Long = 0,
    /** Categories with expenses in the month, highest first (F12). Empty: the month has no expenses. */
    val rows: List<CategoryRow> = emptyList(),
    /** F26: only some payment methods are counted. */
    val filtered: Boolean = false,
    /** False until the first read from the database, so the empty text does not flash. */
    val loaded: Boolean = false,
)

data class TrendReportState(
    val month: YearMonth,
    val canGoForward: Boolean,
    /** The month is the current one: the curve stops at today. */
    val isCurrent: Boolean,
    val daysInMonth: Int,
    /** The last day of the curve: today in the current month, the last day of a past month. */
    val shownDay: Int,
    val spentCents: Long = 0,
    val budgetCents: Long? = null,
    /** Rule 5, only in the current month with a budget: what an even pace gives by today. */
    val paceTodayCents: Long? = null,
    /** Null until loaded. */
    val geometry: TrendChartGeometry? = null,
    /** The same summary as the Home: overrun and the amount per day to stay in the budget. */
    val summary: MonthSummary? = null,
    /** F26: only some payment methods are counted, and there is no budget. */
    val filtered: Boolean = false,
    val loaded: Boolean = false,
)

data class MonthsReportState(
    val current: YearMonth,
    val today: LocalDate,
    /** The 12 bars, oldest first. */
    val bars: List<MonthBar> = emptyList(),
    val geometry: MonthsChartGeometry? = null,
    val selected: YearMonth,
    /** F14: the categories of the selected month or the month before, with their change. */
    val deltas: List<CategoryDelta> = emptyList(),
    val categories: Map<Long, Category> = emptyMap(),
    /** F26: only some payment methods are counted, and there is no budget. */
    val filtered: Boolean = false,
    val loaded: Boolean = false,
) {
    val selectedBar: MonthBar? get() = bars.firstOrNull { it.month == selected }

    /** No expense in any of the 12 months: a text instead of an empty chart. */
    val hasExpenses: Boolean get() = bars.any { it.totalCents > 0 }
}

/** What one month of Categorie or Andamento reads. [methodIds]: see methodIdsFor. */
private data class MonthQuery(val day: LocalDate, val month: YearMonth, val methodIds: Set<Long>?)

/**
 * The Report tab (F12, F13, F14). Every total comes from the totals per (day, category), the same query
 * as the Home (criterion 8), and archived categories are never filtered out (rule 9). Only the tab on
 * screen is read from the database.
 *
 * The month of Categorie and Andamento is the user's own pick, kept in [SavedStateHandle] under
 * [KEY_MONTH] ("no pick" follows today, as in the Home); the month chosen in Mesi under [KEY_BAR].
 *
 * F26: the filter by payment method, under [KEY_FILTER], is one for the three tabs. With a filter on, no budget is
 * shown, because the budget is about every expense.
 */
class ReportViewModel(
    private val expenses: ExpenseRepository,
    private val categories: CategoryRepository,
    private val paymentMethods: PaymentMethodRepository,
    private val budgets: BudgetRepository,
    private val clock: Clock,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private val today = MutableStateFlow(LocalDate.now(clock))
    private val pickedMonth = savedState.getStateFlow<String?>(KEY_MONTH, null)
    private val pickedBar = savedState.getStateFlow<String?>(KEY_BAR, null)
    private val tabIndex = savedState.getStateFlow(KEY_TAB, 0)

    val tab: StateFlow<ReportTab> = tabIndex
        .map { ReportTab.entries.getOrElse(it) { ReportTab.Categories } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ReportTab.entries.getOrElse(tabIndex.value) { ReportTab.Categories })

    /** Today and the month shown by Categorie and Andamento. */
    private val monthAndDay = combine(today, pickedMonth) { day, picked ->
        day to shownMonth(picked?.let(YearMonth::parse), YearMonth.from(day))
    }.distinctUntilChanged()

    private val pickedFilter = savedState.getStateFlow<String?>(KEY_FILTER, null).map(PaymentFilter::fromKey)

    val filterState: StateFlow<ReportFilterState> = combine(pickedFilter, paymentMethods.observeAll(), ::reportFilterState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialFilter())

    /** The methods counted; null without a filter. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val methodIds: Flow<Set<Long>?> = pickedFilter.flatMapLatest(paymentMethods::observeIdsFor).distinctUntilChanged()

    private val monthQuery: Flow<MonthQuery> = combine(monthAndDay, methodIds) { (day, month), ids -> MonthQuery(day, month, ids) }

    @OptIn(ExperimentalCoroutinesApi::class)
    val categoriesState: StateFlow<CategoriesReportState> = monthQuery
        .flatMapLatest(::categoriesFor)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialCategories())

    /** The months next to the one of Categorie, ready for the swipe (see [MonthNeighbors]). */
    val categoriesNeighbors: StateFlow<MonthNeighbors<CategoriesReportState>> = neighborsOf(::categoriesFor)

    @OptIn(ExperimentalCoroutinesApi::class)
    val trendState: StateFlow<TrendReportState> = monthQuery
        .flatMapLatest(::trendFor)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialTrend())

    /** The months next to the one of Andamento, ready for the swipe (see [MonthNeighbors]). */
    val trendNeighbors: StateFlow<MonthNeighbors<TrendReportState>> = neighborsOf(::trendFor)

    /** F26: with a filter the reports look as they do without a budget. */
    private fun budgetsFor(methodIds: Set<Long>?): Flow<List<Budget>> =
        if (methodIds == null) budgets.observeAll() else flowOf(emptyList())

    private fun categoriesFor(query: MonthQuery): Flow<CategoriesReportState> {
        val (day, month, ids) = query
        return combine(expenses.observeDayCategoryTotals(month, month, ids), categories.observeAll()) { totals, all ->
            val byCategory = totalsByCategory(totals)
            val byId = all.associateBy { it.id }
            CategoriesReportState(
                month = month,
                canGoForward = month < YearMonth.from(day),
                totalCents = spentCents(totals),
                rows = categoryBreakdown(byCategory, all.associate { it.id to it.position })
                    .map { CategoryRow(it, byId[it.categoryId]) },
                filtered = ids != null,
                loaded = true,
            )
        }
    }

    private fun trendFor(query: MonthQuery): Flow<TrendReportState> {
        val (day, month, ids) = query
        return combine(expenses.observeDayCategoryTotals(month, month, ids), budgetsFor(ids)) { totals, allBudgets ->
            val budget = budgetFor(month, allBudgets)
            val points = cumulativeByDay(month, totalsByDay(totals), day)
            val shownDay = points.last().day
            val isCurrent = month == YearMonth.from(day)
            TrendReportState(
                month = month,
                canGoForward = month < YearMonth.from(day),
                isCurrent = isCurrent,
                daysInMonth = month.lengthOfMonth(),
                shownDay = shownDay,
                spentCents = spentCents(totals),
                budgetCents = budget,
                paceTodayCents = if (isCurrent && budget != null) uniformPaceCents(budget, shownDay, month.lengthOfMonth()) else null,
                geometry = trendChartGeometry(month, points, budget),
                summary = monthSummary(month, day, spentCents(totals), budget),
                filtered = ids != null,
                loaded = true,
            )
        }
    }

    /** The month before the one shown and the one after (none after the current month), read with [stateOf]. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> neighborsOf(stateOf: (MonthQuery) -> Flow<T>): StateFlow<MonthNeighbors<T>> =
        monthQuery
            .flatMapLatest { query ->
                val next = query.month.plusMonths(1)
                combine(
                    stateOf(query.copy(month = query.month.minusMonths(1))),
                    if (next <= YearMonth.from(query.day)) stateOf(query.copy(month = next)) else flowOf(null),
                ) { previous, following -> MonthNeighbors(previous, following) }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonthNeighbors(null, null))

    @OptIn(ExperimentalCoroutinesApi::class)
    val monthsState: StateFlow<MonthsReportState> = combine(today, pickedBar, methodIds) { day, picked, ids ->
        Triple(day, picked?.let(YearMonth::parse), ids)
    }
        .distinctUntilChanged()
        .flatMapLatest { (day, picked, ids) ->
            val current = YearMonth.from(day)
            val selected = comparisonSelection(picked, current)
            // 13 months: the 12 bars and the month before the first, for the change of the oldest bar.
            combine(
                expenses.observeDayCategoryTotals(current.minusMonths(12), current, ids),
                budgetsFor(ids),
                categories.observeAll(),
            ) { totals, allBudgets, all ->
                val bars = monthlyComparison(current, totalsByMonth(totals), allBudgets)
                MonthsReportState(
                    current = current,
                    today = day,
                    bars = bars,
                    geometry = monthsChartGeometry(bars),
                    selected = selected,
                    deltas = categoryDeltas(
                        current = totalsByCategory(totalsIn(selected, totals)),
                        previous = totalsByCategory(totalsIn(selected.minusMonths(1), totals)),
                        positions = all.associate { it.id to it.position },
                    ),
                    categories = all.associateBy { it.id },
                    filtered = ids != null,
                    loaded = true,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialMonths())

    private fun initialCategories(): CategoriesReportState {
        val (day, month) = currentMonthAndDay()
        return CategoriesReportState(month = month, canGoForward = month < YearMonth.from(day))
    }

    private fun initialTrend(): TrendReportState {
        val (day, month) = currentMonthAndDay()
        val isCurrent = month == YearMonth.from(day)
        return TrendReportState(
            month = month,
            canGoForward = !isCurrent,
            isCurrent = isCurrent,
            daysInMonth = month.lengthOfMonth(),
            shownDay = if (isCurrent) day.dayOfMonth else month.lengthOfMonth(),
        )
    }

    private fun initialMonths(): MonthsReportState {
        val day = today.value
        val current = YearMonth.from(day)
        return MonthsReportState(current, day, selected = comparisonSelection(pickedBar.value?.let(YearMonth::parse), current))
    }

    private fun currentMonthAndDay(): Pair<LocalDate, YearMonth> {
        val day = today.value
        return day to shownMonth(pickedMonth.value?.let(YearMonth::parse), YearMonth.from(day))
    }

    private fun initialFilter(): ReportFilterState =
        reportFilterState(PaymentFilter.fromKey(savedState[KEY_FILTER]), emptyList())

    /** F26: a tap on a chip of the filter. */
    fun selectFilter(filter: PaymentFilter) {
        savedState[KEY_FILTER] = PaymentFilter.toKey(filter)
    }

    fun selectTab(tab: ReportTab) {
        savedState[KEY_TAB] = tab.ordinal
    }

    /** F22: what the month picker offers, from the year of the oldest expense to the current month. */
    val pickerRange: StateFlow<MonthPickerRange> = combine(today, expenses.observeFirstDate()) { day, first -> monthPickerRange(first, day) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), monthPickerRange(null, today.value))

    /** F22: a month chosen in the picker (Categorie and Andamento share it). */
    fun showMonth(month: YearMonth) {
        savedState[KEY_MONTH] = pickedMonthKey(month, YearMonth.from(today.value))
    }

    fun previousMonth() {
        savedState[KEY_MONTH] = currentMonthAndDay().second.minusMonths(1).toString()
    }

    /** Forward up to the current month; there the report goes back to following "today". */
    fun nextMonth() {
        val current = YearMonth.from(today.value)
        val next = currentMonthAndDay().second.plusMonths(1)
        savedState[KEY_MONTH] = if (next >= current) null else next.toString()
    }

    /** Mesi: a tap on a bar. */
    fun selectBar(month: YearMonth) {
        savedState[KEY_BAR] = month.toString()
    }

    /** Called when the screen comes back to the foreground and at midnight: the day (or month) may have changed. */
    fun refreshToday() {
        today.value = LocalDate.now(clock)
    }

    /** How long until the next day starts, for the midnight refresh while the report stays open. */
    fun millisUntilTomorrow(): Long = millisUntilNextDay(clock.instant(), clock.zone)

    companion object {
        internal const val KEY_MONTH = "report_month"
        internal const val KEY_BAR = "report_bar"
        internal const val KEY_TAB = "report_tab"
        internal const val KEY_FILTER = "report_filter"

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ReportViewModel(
                    container.expenseRepository,
                    container.categoryRepository,
                    container.paymentMethodRepository,
                    container.budgetRepository,
                    container.clock,
                    createSavedStateHandle(),
                )
            }
        }
    }
}
