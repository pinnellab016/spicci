package it.pinnella.spicci.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.inMemoryDatabase
import it.pinnella.spicci.data.prefs.LastExportStore
import it.pinnella.spicci.data.testPreferences
import it.pinnella.spicci.data.repo.BudgetRepository
import it.pinnella.spicci.data.repo.CategoryRepository
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.data.repo.PaymentMethodRepository
import it.pinnella.spicci.domain.model.Budget
import it.pinnella.spicci.domain.money.KeypadKey
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.ui.budget.BudgetError
import it.pinnella.spicci.ui.budget.BudgetUiState
import it.pinnella.spicci.ui.budget.BudgetViewModel
import it.pinnella.spicci.ui.home.HomeUiState
import it.pinnella.spicci.ui.expense.RecentlyDeleted
import it.pinnella.spicci.ui.home.HomeViewModel
import it.pinnella.spicci.ui.home.shownMonth
import it.pinnella.spicci.ui.settings.SettingsViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A clock the test can move forward, as the real one does while a screen stays open. */
private class TestClock(var now: Instant, private val zone: ZoneId = ZoneId.of("Europe/Rome")) : Clock() {
    override fun getZone(): ZoneId = zone
    override fun withZone(zone: ZoneId): Clock = TestClock(now, zone)
    override fun instant(): Instant = now
}

/** Noon in Rome on [date]. */
private fun noon(date: LocalDate): Instant = date.atTime(12, 0).atZone(ZoneId.of("Europe/Rome")).toInstant()

/** Home, Monthly budget and Settings ViewModels on a real in-memory Room database and a clock the test sets. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class BudgetHomeViewModelTest {
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepository
    private lateinit var categories: CategoryRepository
    private lateinit var budgets: BudgetRepository
    private var categoryId = 0L
    private val created = mutableListOf<ViewModel>()

    private val october = YearMonth.of(2026, 10)
    private val november = YearMonth.of(2026, 11)
    private val december = YearMonth.of(2026, 12)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = inMemoryDatabase()
        expenses = ExpenseRepository(db)
        categories = CategoryRepository(db)
        budgets = BudgetRepository(db)
        categoryId = runBlocking { (categories.create("Casa", 0, "home") as CreateCategoryResult.Created).id }
    }

    @After
    fun tearDown() {
        stopViewModels(created)
        db.close()
        Dispatchers.resetMain()
    }

    private fun <T : ViewModel> T.tracked(): T = also { created += it }

    private fun home(clock: Clock, savedState: SavedStateHandle = SavedStateHandle()) =
        HomeViewModel(expenses, categories, PaymentMethodRepository(db), budgets, clock, savedState, RecentlyDeleted()).tracked()

    private fun budgetPage(clock: Clock, savedState: SavedStateHandle = SavedStateHandle()) =
        BudgetViewModel(budgets, clock, savedState).tracked()

    private fun HomeViewModel.awaitState(condition: (HomeUiState) -> Boolean = { true }): HomeUiState =
        runBlocking { withTimeout(5_000) { uiState.first { it.loaded && condition(it) } } }

    private fun BudgetViewModel.awaitState(condition: (BudgetUiState) -> Boolean): BudgetUiState =
        runBlocking { withTimeout(5_000) { uiState.first(condition) } }

    private fun addExpense(cents: Long, date: LocalDate, createdAt: Long = date.toEpochDay()) = runBlocking {
        expenses.add(ExpenseDraft(cents, date, categoryId), today = date, createdAtMillis = createdAt)
    }

    private fun setBudget(cents: Long, today: LocalDate) = runBlocking { budgets.setFromCurrentMonth(cents, today) }

    private fun BudgetViewModel.type(keys: String) = keys.forEach { char ->
        onKey(if (char == ',') KeypadKey.Comma else KeypadKey.Digit(char.digitToInt()))
    }

    // --- Home: budget card ---

    @Test
    fun homeControlExample() {
        setBudget(140_000, LocalDate.of(2026, 11, 1))
        addExpense(90_000, LocalDate.of(2026, 11, 3))
        addExpense(8_740, LocalDate.of(2026, 11, 15))
        val state = home(TestClock(noon(LocalDate.of(2026, 11, 15)))).awaitState()
        val summary = state.summary!!
        assertEquals(november, state.month)
        assertEquals(98_740L, summary.spentCents)
        assertEquals(41_260L, summary.residualCents)
        assertEquals(16, summary.remainingDays)
        assertEquals(2578L, summary.dailyAllowanceCents)
        assertFalse(summary.overBudget)
        assertFalse(state.canGoForward)
    }

    @Test
    fun homeWithoutBudgetShowsOnlyWhatWasSpent() {
        addExpense(2_350, LocalDate.of(2026, 11, 15))
        val summary = home(TestClock(noon(LocalDate.of(2026, 11, 15)))).awaitState().summary!!
        assertEquals(2_350L, summary.spentCents)
        assertNull(summary.budgetCents)
        assertNull(summary.dailyAllowanceCents)
    }

    @Test
    fun homeFollowsABudgetSavedWhileItIsOpen() {
        val today = LocalDate.of(2026, 11, 15)
        addExpense(146_240, today)
        val viewModel = home(TestClock(noon(today)))
        assertNull(viewModel.awaitState().summary!!.budgetCents)
        setBudget(140_000, today)
        val summary = viewModel.awaitState { it.summary?.budgetCents != null }.summary!!
        assertTrue(summary.overBudget)
        assertEquals(-6_240L, summary.residualCents)
        assertNull(summary.dailyAllowanceCents)
    }

    // --- Home: month selector (F5) ---

    @Test
    fun goingBackShowsAPastMonthWithItsOwnBudgetAndNoDays() {
        setBudget(100_000, LocalDate.of(2026, 10, 1))
        addExpense(30_000, LocalDate.of(2026, 10, 31))
        // Criterion 6: the budget changes in the middle of November.
        setBudget(140_000, LocalDate.of(2026, 11, 15))
        addExpense(5_000, LocalDate.of(2026, 11, 15))
        val viewModel = home(TestClock(noon(LocalDate.of(2026, 11, 15))))
        viewModel.awaitState()

        viewModel.previousMonth()
        val past = viewModel.awaitState { it.month == october }
        val summary = past.summary!!
        assertTrue(past.isPastMonth)
        assertTrue(past.canGoForward)
        assertEquals(listOf(LocalDate.of(2026, 10, 31)), past.days.map { it.date })
        assertEquals(30_000L, summary.spentCents)
        assertEquals(100_000L, summary.budgetCents)
        assertEquals(70_000L, summary.residualCents)
        assertNull(summary.remainingDays)
        assertNull(summary.dailyAllowanceCents)

        viewModel.nextMonth()
        val current = viewModel.awaitState { it.month == november }
        assertFalse(current.canGoForward)
        assertEquals(140_000L, current.summary!!.budgetCents)
    }

    @Test
    fun forwardStopsAtTheCurrentMonthAndBackHasNoLimit() {
        val viewModel = home(TestClock(noon(LocalDate.of(2026, 11, 15))))
        viewModel.nextMonth()
        assertEquals(november, viewModel.awaitState().month)
        repeat(14) { viewModel.previousMonth() }
        assertEquals(YearMonth.of(2025, 9), viewModel.awaitState { it.month == YearMonth.of(2025, 9) }.month)
        repeat(20) { viewModel.nextMonth() }
        assertEquals(november, viewModel.awaitState { it.month == november }.month)
    }

    @Test
    fun pickedMonthSurvivesTheViewModelBeingRecreated() {
        val clock = TestClock(noon(LocalDate.of(2026, 11, 15)))
        val savedState = SavedStateHandle()
        val first = home(clock, savedState)
        first.previousMonth()
        first.previousMonth()
        assertEquals(YearMonth.of(2026, 9), first.awaitState { it.month == YearMonth.of(2026, 9) }.month)

        // Rotation or process death: a new ViewModel with the saved state of the old one.
        val second = home(clock, SavedStateHandle(savedState.keys().associateWith { savedState.get<Any?>(it) }))
        assertEquals(YearMonth.of(2026, 9), second.awaitState().month)
    }

    @Test
    fun anExpenseSavedInAnotherMonthDoesNotMoveTheHome() {
        val today = LocalDate.of(2026, 11, 15)
        addExpense(1_000, today)
        val viewModel = home(TestClock(noon(today)))
        viewModel.awaitState { it.days.isNotEmpty() }

        // An October expense, then a 1-cent November one: once the cent shows, the October insert was seen too.
        addExpense(2_000, LocalDate.of(2026, 10, 20), createdAt = Long.MAX_VALUE / 2)
        addExpense(1, today, createdAt = Long.MAX_VALUE / 2 + 1)
        val state = viewModel.awaitState { it.summary?.spentCents == 1_001L }
        assertEquals(november, state.month)

        // And the other way round: on October, an expense of today leaves the Home on October.
        viewModel.previousMonth()
        viewModel.awaitState { it.month == october && it.summary?.spentCents == 2_000L }
        addExpense(3_000, today, createdAt = Long.MAX_VALUE / 2 + 2)
        addExpense(1, LocalDate.of(2026, 10, 21), createdAt = Long.MAX_VALUE / 2 + 3)
        val past = viewModel.awaitState { it.summary?.spentCents == 2_001L }
        assertEquals(october, past.month)
    }

    // --- Home across midnight ---

    @Test
    fun atMidnightAtTheEndOfTheMonthTheHomeMovesToTheNewMonth() {
        setBudget(140_000, LocalDate.of(2026, 11, 1))
        addExpense(98_740, LocalDate.of(2026, 11, 30))
        // 23:59 on 30 November in Rome.
        val clock = TestClock(Instant.parse("2026-11-30T22:59:00Z"))
        val viewModel = home(clock)
        val lastDay = viewModel.awaitState().summary!!
        assertEquals(1, lastDay.remainingDays)
        assertEquals(41_260L, lastDay.dailyAllowanceCents)
        assertEquals(60_050L, viewModel.millisUntilTomorrow())

        clock.now = Instant.parse("2026-11-30T23:00:01Z")
        viewModel.refreshToday()
        val state = viewModel.awaitState { it.month == december }
        assertFalse(state.canGoForward)
        assertTrue(state.days.isEmpty())
        // November's budget is still in force in December: nothing spent yet, 31 days.
        assertEquals(140_000L, state.summary!!.residualCents)
        assertEquals(31, state.summary!!.remainingDays)
        assertEquals(4516L, state.summary!!.dailyAllowanceCents)
    }

    @Test
    fun aPastMonthPickedByTheUserStaysAcrossMidnight() {
        val clock = TestClock(Instant.parse("2026-11-30T22:59:00Z"))
        val viewModel = home(clock)
        viewModel.previousMonth()
        viewModel.awaitState { it.month == october }

        clock.now = Instant.parse("2026-11-30T23:00:01Z")
        viewModel.refreshToday()
        val state = viewModel.awaitState { it.today == LocalDate.of(2026, 12, 1) }
        assertEquals(october, state.month)
        viewModel.nextMonth()
        assertEquals(november, viewModel.awaitState { it.month == november }.month)
        assertTrue(viewModel.awaitState().canGoForward)
        viewModel.nextMonth()
        assertFalse(viewModel.awaitState { it.month == december }.canGoForward)
    }

    @Test
    fun shownMonthNeverGoesPastTheCurrentOne() {
        assertEquals(november, shownMonth(null, november))
        assertEquals(october, shownMonth(october, november))
        // The clock went back (time zone change): a "picked" month that is no longer in the past.
        assertEquals(november, shownMonth(november, november))
        assertEquals(november, shownMonth(december, november))
    }

    // --- Monthly budget page (F10) ---

    @Test
    fun savingABudgetWritesTheCurrentMonth() {
        val clock = TestClock(noon(LocalDate.of(2026, 11, 15)))
        val viewModel = budgetPage(clock)
        val start = viewModel.awaitState { !it.loading }
        assertEquals("", start.amount.text)
        assertEquals(november, start.month)

        viewModel.type("1400")
        viewModel.save()
        viewModel.awaitState { it.done }
        assertEquals(listOf(Budget(november, 140_000)), runBlocking { budgets.observeAll().first() })
    }

    @Test
    fun nothingOrZeroIsRefused() {
        val viewModel = budgetPage(TestClock(noon(LocalDate.of(2026, 11, 15))))
        viewModel.awaitState { !it.loading }
        viewModel.save()
        assertEquals(BudgetError.AmountNotPositive, viewModel.uiState.value.error)
        viewModel.type("0")
        viewModel.save()
        assertEquals(BudgetError.AmountNotPositive, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.done)
        assertEquals(emptyList<Budget>(), runBlocking { budgets.observeAll().first() })
        // Typing a valid amount clears the message.
        viewModel.type("5")
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun thePageOpensWithTheBudgetInForceAndTheFirstKeyReplacesIt() {
        setBudget(140_000, LocalDate.of(2026, 10, 1))
        val viewModel = budgetPage(TestClock(noon(LocalDate.of(2026, 11, 15))))
        assertEquals("1400,00", viewModel.awaitState { !it.loading }.amount.text)
        viewModel.type("12")
        assertEquals("12", viewModel.uiState.value.amount.text)
        viewModel.type("00")
        viewModel.save()
        viewModel.awaitState { it.done }
        // October keeps its 1.400 €; November starts its own 1.200 €.
        assertEquals(
            listOf(Budget(october, 140_000), Budget(november, 120_000)),
            runBlocking { budgets.observeAll().first() },
        )
    }

    @Test
    fun backspaceAfterThePrefillCorrectsTheAmountShown() {
        setBudget(140_000, LocalDate.of(2026, 11, 1))
        val viewModel = budgetPage(TestClock(noon(LocalDate.of(2026, 11, 15))))
        viewModel.awaitState { !it.loading }
        viewModel.onKey(KeypadKey.Backspace)
        assertEquals("1400,0", viewModel.uiState.value.amount.text)
        viewModel.type("5")
        assertEquals("1400,05", viewModel.uiState.value.amount.text)
    }

    @Test
    fun aPageLeftOpenAcrossMidnightSavesIntoTheNewMonth() {
        val clock = TestClock(Instant.parse("2026-11-30T22:58:00Z"))
        val viewModel = budgetPage(clock)
        viewModel.awaitState { !it.loading }
        viewModel.type("1500")
        clock.now = Instant.parse("2026-12-01T07:00:00Z")
        assertEquals(60_000L + 50L, budgetPage(TestClock(Instant.parse("2026-11-30T22:59:00Z"))).millisUntilTomorrow())
        viewModel.refreshToday()
        assertEquals(december, viewModel.uiState.value.month)
        viewModel.save()
        viewModel.awaitState { it.done }
        assertEquals(listOf(Budget(december, 150_000)), runBlocking { budgets.observeAll().first() })
    }

    @Test
    fun typedAmountSurvivesTheViewModelBeingRecreated() {
        setBudget(140_000, LocalDate.of(2026, 11, 1))
        val clock = TestClock(noon(LocalDate.of(2026, 11, 15)))
        val savedState = SavedStateHandle()
        val first = budgetPage(clock, savedState)
        first.awaitState { !it.loading }
        first.type("9")
        val copy = SavedStateHandle(savedState.keys().associateWith { savedState.get<Any?>(it) })
        val second = budgetPage(clock, copy)
        // Not filled again with 1.400 €: the typed amount stays, and the next key adds to it.
        assertEquals("9", second.awaitState { !it.loading }.amount.text)
        second.type("5")
        assertEquals("95", second.uiState.value.amount.text)
    }

    // --- Settings ---

    @Test
    fun settingsShowTheBudgetInForceThisMonth() {
        val clock = TestClock(noon(LocalDate.of(2026, 11, 15)))
        val viewModel = SettingsViewModel(
            budgets, expenses, LastExportStore(testPreferences()), categories, PaymentMethodRepository(db), clock, "0.6.0",
        ).tracked()
        val empty = runBlocking { withTimeout(5_000) { viewModel.uiState.first { it.loaded } } }
        assertNull(empty.budgetCents)

        setBudget(100_000, LocalDate.of(2026, 10, 3))
        assertEquals(100_000L, runBlocking { withTimeout(5_000) { viewModel.uiState.first { it.budgetCents != null } } }.budgetCents)
        setBudget(140_000, LocalDate.of(2026, 11, 15))
        assertEquals(
            140_000L,
            runBlocking { withTimeout(5_000) { viewModel.uiState.first { it.budgetCents == 140_000L } } }.budgetCents,
        )
    }
}
