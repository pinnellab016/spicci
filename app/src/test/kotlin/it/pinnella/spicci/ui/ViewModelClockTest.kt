package it.pinnella.spicci.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.inMemoryDatabase
import it.pinnella.spicci.data.repo.BudgetRepository
import it.pinnella.spicci.data.repo.CategoryRepository
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.domain.money.KeypadKey
import it.pinnella.spicci.data.repo.PaymentMethodRepository
import it.pinnella.spicci.ui.expense.EditorMode
import it.pinnella.spicci.ui.expense.ExpenseEditorViewModel
import it.pinnella.spicci.ui.expense.RecentlyDeleted
import it.pinnella.spicci.ui.home.HomeViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A clock the test can move forward, as the real one does while a screen stays open. */
private class MovableClock(var now: Instant, private val zone: ZoneId) : Clock() {
    override fun getZone(): ZoneId = zone
    override fun withZone(zone: ZoneId): Clock = MovableClock(now, zone)
    override fun instant(): Instant = now
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ViewModelClockTest {
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepository
    private lateinit var categories: CategoryRepository
    private var categoryId = 0L
    private val rome = ZoneId.of("Europe/Rome")

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = inMemoryDatabase()
        expenses = ExpenseRepository(db)
        categories = CategoryRepository(db)
        categoryId = runBlocking { (categories.create("Casa", 0, "home") as CreateCategoryResult.Created).id }
    }

    private val created = mutableListOf<ViewModel>()

    @After
    fun tearDown() {
        // Stop the ViewModels' database readers before closing the database, so nothing leaks into later tests.
        created.forEach { it.viewModelScope.cancel() }
        db.close()
        Dispatchers.resetMain()
    }

    private fun <T : ViewModel> T.tracked(): T = also { created += it }

    private fun newExpense(clock: Clock) = ExpenseEditorViewModel(
        EditorMode.New, expenses, categories, PaymentMethodRepository(db), RecentlyDeleted(), clock, SavedStateHandle(),
    ).tracked()

    private fun newHome(clock: Clock) = HomeViewModel(
        expenses, categories, PaymentMethodRepository(db), BudgetRepository(db), clock, SavedStateHandle(),
    )

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!condition()) {
            check(System.currentTimeMillis() < deadline) { "Condition not met in time" }
            Thread.sleep(10)
        }
    }

    private fun draft(viewModel: ExpenseEditorViewModel) {
        viewModel.onKey(KeypadKey.Digit(1))
        viewModel.onKey(KeypadKey.Digit(2))
        viewModel.selectCategory(categoryId)
    }

    @Test
    fun draftLeftOpenAcrossMidnightIsSavedWithTheNewToday() {
        // 23:58 on 30 November in Rome.
        val clock = MovableClock(Instant.parse("2026-11-30T22:58:00Z"), rome)
        val viewModel = newExpense(clock)
        draft(viewModel)
        assertEquals(LocalDate.of(2026, 11, 30), viewModel.uiState.value.date)

        clock.now = Instant.parse("2026-12-01T07:00:00Z")
        viewModel.save()

        waitUntil { viewModel.uiState.value.done }
        val december = runBlocking { expenses.observeMonth(YearMonth.of(2026, 12)).first() }
        assertEquals(listOf(LocalDate.of(2026, 12, 1)), december.map { it.date })
    }

    @Test
    fun resumeAfterMidnightMovesTheDefaultDate() {
        val clock = MovableClock(Instant.parse("2026-11-30T22:58:00Z"), rome)
        val viewModel = newExpense(clock)
        clock.now = Instant.parse("2026-12-01T07:00:00Z")
        viewModel.refreshToday()
        assertEquals(LocalDate.of(2026, 12, 1), viewModel.uiState.value.date)
        assertEquals(LocalDate.of(2026, 12, 1), viewModel.uiState.value.today)
    }

    @Test
    fun pickedDateStaysAcrossMidnight() {
        val clock = MovableClock(Instant.parse("2026-11-30T22:58:00Z"), rome)
        val viewModel = newExpense(clock)
        draft(viewModel)
        viewModel.selectDate(LocalDate.of(2026, 11, 28))

        clock.now = Instant.parse("2026-12-01T07:00:00Z")
        viewModel.refreshToday()
        viewModel.save()

        waitUntil { viewModel.uiState.value.done }
        val november = runBlocking { expenses.observeMonth(YearMonth.of(2026, 11)).first() }
        assertEquals(listOf(LocalDate.of(2026, 11, 28)), november.map { it.date })
    }

    @Test
    fun futureDateCannotBePicked() {
        val clock = MovableClock(Instant.parse("2026-11-15T10:00:00Z"), rome)
        val viewModel = newExpense(clock)
        viewModel.selectDate(LocalDate.of(2026, 11, 16))
        assertEquals(LocalDate.of(2026, 11, 15), viewModel.uiState.value.date)
    }

    /** Criterion 5 on the Home: the same instant is November in Rome and October in Los Angeles. */
    @Test
    fun homeMonthFollowsTheClockZoneAndExpensesKeepTheirDay() {
        runBlocking {
            expenses.add(
                it.pinnella.spicci.domain.validation.ExpenseDraft(3100, LocalDate.of(2026, 10, 31), categoryId),
                today = LocalDate.of(2026, 10, 31),
                createdAtMillis = 1,
            )
            expenses.add(
                it.pinnella.spicci.domain.validation.ExpenseDraft(100, LocalDate.of(2026, 11, 1), categoryId),
                today = LocalDate.of(2026, 11, 1),
                createdAtMillis = 2,
            )
        }
        val instant = Instant.parse("2026-10-31T23:30:00Z")

        val inRome = newHome(Clock.fixed(instant, rome)).tracked()
        val inRomeState = runBlocking { inRome.uiState.first { it.loaded } }
        assertEquals(YearMonth.of(2026, 11), inRomeState.month)
        assertEquals(listOf(LocalDate.of(2026, 11, 1)), inRomeState.days.map { it.date })
        assertEquals(listOf(100L), inRomeState.days.map { it.totalCents })

        val inLosAngeles = newHome(Clock.fixed(instant, ZoneId.of("America/Los_Angeles"))).tracked()
        val inLosAngelesState = runBlocking { inLosAngeles.uiState.first { it.loaded } }
        assertEquals(YearMonth.of(2026, 10), inLosAngelesState.month)
        assertEquals(listOf(LocalDate.of(2026, 10, 31)), inLosAngelesState.days.map { it.date })
        assertEquals(listOf(3100L), inLosAngelesState.days.map { it.totalCents })
    }
}
