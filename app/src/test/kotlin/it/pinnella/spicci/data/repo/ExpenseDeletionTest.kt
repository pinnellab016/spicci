package it.pinnella.spicci.data.repo

import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.inMemoryDatabase
import it.pinnella.spicci.domain.calc.DeletionPeriod
import it.pinnella.spicci.domain.calc.MonthCount
import it.pinnella.spicci.domain.calc.YearCount
import it.pinnella.spicci.domain.validation.ExpenseDraft
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** F21: deleting the expenses of a month, a year or everything; nothing else is touched. */
@RunWith(RobolectricTestRunner::class)
class ExpenseDeletionTest {
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepository
    private lateinit var categories: CategoryRepository
    private lateinit var budgets: BudgetRepository
    private var category = 0L
    private val today = LocalDate.of(2027, 3, 15)

    @Before
    fun setUp() = runTest {
        db = inMemoryDatabase()
        expenses = ExpenseRepository(db)
        categories = CategoryRepository(db)
        budgets = BudgetRepository(db)
        category = (categories.create("Casa", 0, "home") as CreateCategoryResult.Created).id
        budgets.setFromCurrentMonth(100_000, LocalDate.of(2026, 1, 1))
        var created = 0L
        // 2025: Dec (2 expenses); 2026: Jan (1), Feb (2, last day included), Dec (1); 2027: Jan (1).
        listOf(
            LocalDate.of(2025, 12, 1), LocalDate.of(2025, 12, 31),
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28),
            LocalDate.of(2026, 12, 31),
            LocalDate.of(2027, 1, 1),
        ).forEach { expenses.add(ExpenseDraft(1_000, it, category), today, ++created) }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun left(): List<LocalDate> = db.backupDao().expenses().map { LocalDate.ofEpochDay(it.dateEpochDay) }.sorted()

    @Test
    fun periodsListOnlyMonthsAndYearsWithExpenses() = runTest {
        val periods = expenses.observePeriods().first()
        assertEquals(7, periods.total)
        assertEquals(
            listOf(
                MonthCount(YearMonth.of(2027, 1), 1), MonthCount(YearMonth.of(2026, 12), 1), MonthCount(YearMonth.of(2026, 2), 2),
                MonthCount(YearMonth.of(2026, 1), 1), MonthCount(YearMonth.of(2025, 12), 2),
            ),
            periods.months,
        )
        assertEquals(listOf(YearCount(2027, 1), YearCount(2026, 4), YearCount(2025, 2)), periods.years)
    }

    @Test
    fun deletingAMonthKeepsTheNeighbours() = runTest {
        val deleted = expenses.deletePeriod(DeletionPeriod.Month(YearMonth.of(2026, 2)))
        assertEquals(2, deleted)
        assertEquals(5, left().size)
        assertEquals(false, LocalDate.of(2026, 2, 1) in left())
        assertEquals(true, LocalDate.of(2026, 1, 1) in left())
    }

    @Test
    fun deletingAYearTakesItsFirstAndLastDay() = runTest {
        assertEquals(4, expenses.deletePeriod(DeletionPeriod.Year(2026)))
        assertEquals(listOf(LocalDate.of(2025, 12, 1), LocalDate.of(2025, 12, 31), LocalDate.of(2027, 1, 1)), left())
    }

    @Test
    fun deletingEverythingLeavesCategoriesAndBudgets() = runTest {
        assertEquals(7, expenses.deletePeriod(DeletionPeriod.All))
        assertEquals(emptyList<LocalDate>(), left())
        assertEquals(1, categories.observeAll().first().size)
        assertEquals(1, budgets.observeAll().first().size)
        assertEquals(0, expenses.observePeriods().first().total)
    }

    @Test
    fun aPeriodWithoutExpensesDeletesNothing() = runTest {
        assertEquals(0, expenses.deletePeriod(DeletionPeriod.Month(YearMonth.of(2030, 5))))
        assertEquals(7, left().size)
    }

    @Test
    fun totalsOfTheOtherMonthsAreUnchanged() = runTest {
        val before = expenses.observeDayCategoryTotals(YearMonth.of(2026, 1), YearMonth.of(2026, 1)).first()
        expenses.deletePeriod(DeletionPeriod.Month(YearMonth.of(2026, 2)))
        assertEquals(before, expenses.observeDayCategoryTotals(YearMonth.of(2026, 1), YearMonth.of(2026, 1)).first())
    }
}
