package it.pinnella.spicci.data.repo

import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.inMemoryDatabase
import it.pinnella.spicci.data.sql
import it.pinnella.spicci.domain.calc.budgetFor
import it.pinnella.spicci.domain.calc.monthSummary
import it.pinnella.spicci.domain.model.Budget
import it.pinnella.spicci.domain.validation.ExpenseDraft
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BudgetRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var budgets: BudgetRepository

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        budgets = BudgetRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun noBudgetAtFirst() = runTest {
        assertEquals(emptyList<Budget>(), budgets.observeAll().first())
    }

    @Test
    fun savingWritesTheRowOfTheCurrentMonth() = runTest {
        budgets.setFromCurrentMonth(140_000, today = LocalDate.of(2026, 11, 15))
        assertEquals(listOf(Budget(YearMonth.of(2026, 11), 140_000)), budgets.observeAll().first())
    }

    @Test
    fun savingAgainInTheSameMonthReplacesIt() = runTest {
        budgets.setFromCurrentMonth(140_000, today = LocalDate.of(2026, 11, 1))
        budgets.setFromCurrentMonth(120_000, today = LocalDate.of(2026, 11, 30))
        assertEquals(listOf(Budget(YearMonth.of(2026, 11), 120_000)), budgets.observeAll().first())
    }

    /** Criterion 6: changing the budget in the middle of a month leaves every past month as it was. */
    @Test
    fun changingTheBudgetMidMonthDoesNotTouchPastMonths() = runTest {
        val categoryId = (CategoryRepository(db).create("Casa", 0, "home") as CreateCategoryResult.Created).id
        val expenses = ExpenseRepository(db)
        expenses.add(ExpenseDraft(95_000, LocalDate.of(2026, 9, 10), categoryId), LocalDate.of(2026, 9, 10), 1)
        expenses.add(ExpenseDraft(110_000, LocalDate.of(2026, 10, 20), categoryId), LocalDate.of(2026, 10, 20), 2)

        budgets.setFromCurrentMonth(100_000, today = LocalDate.of(2026, 9, 1))
        val october = YearMonth.of(2026, 10)
        val before = budgetFor(october, budgets.observeAll().first())

        // 15 November: the budget goes up to 1.400 €.
        budgets.setFromCurrentMonth(140_000, today = LocalDate.of(2026, 11, 15))
        val all = budgets.observeAll().first()

        assertEquals(100_000L, before)
        assertEquals(100_000L, budgetFor(YearMonth.of(2026, 9), all))
        assertEquals(100_000L, budgetFor(october, all))
        assertEquals(140_000L, budgetFor(YearMonth.of(2026, 11), all))
        assertNull(budgetFor(YearMonth.of(2026, 8), all))

        // October stays 100 € over its own budget, as before the change.
        val octoberSpent = expenses.observeMonth(october).first().sumOf { it.amountCents }
        val summary = monthSummary(october, LocalDate.of(2026, 11, 15), octoberSpent, budgetFor(october, all))
        assertEquals(-10_000L, summary.residualCents)
    }

    @Test
    fun theFirstDayOfAMonthStartsANewRow() = runTest {
        budgets.setFromCurrentMonth(140_000, today = LocalDate.of(2026, 11, 30))
        budgets.setFromCurrentMonth(150_000, today = LocalDate.of(2026, 12, 1))
        assertEquals(
            listOf(Budget(YearMonth.of(2026, 11), 140_000), Budget(YearMonth.of(2026, 12), 150_000)),
            budgets.observeAll().first(),
        )
    }

    @Test
    fun onlyPositiveAmountsWithinTheKeypadLimit() = runTest {
        val today = LocalDate.of(2026, 11, 15)
        for (refused in listOf(0L, -1L, 100_000_000L)) {
            val error = runCatching { budgets.setFromCurrentMonth(refused, today) }.exceptionOrNull()
            assertTrue("$refused accepted", error is IllegalArgumentException)
        }
        assertEquals(emptyList<Budget>(), budgets.observeAll().first())
        budgets.setFromCurrentMonth(99_999_999, today)
        assertEquals(listOf(Budget(YearMonth.of(2026, 11), 99_999_999)), budgets.observeAll().first())
    }

    /** A value of January 2027 (moved clock or import): saving in November 2026 removes it. */
    @Test
    fun savingRemovesTheValuesOfLaterMonths() = runTest {
        db.sql("INSERT INTO budget (validFromMonth, amountCents) VALUES (202610, 100000), (202612, 90000), (202701, 80000)")
        budgets.setFromCurrentMonth(140_000, today = LocalDate.of(2026, 11, 20))
        val all = budgets.observeAll().first()
        assertEquals(listOf(Budget(YearMonth.of(2026, 10), 100_000), Budget(YearMonth.of(2026, 11), 140_000)), all)
        assertEquals(100_000L, budgetFor(YearMonth.of(2026, 10), all))
        assertEquals(140_000L, budgetFor(YearMonth.of(2026, 12), all))
        assertEquals(140_000L, budgetFor(YearMonth.of(2027, 1), all))
    }

    @Test
    fun monthKeyIsYearAndMonth() {
        assertEquals(202611, monthKey(YearMonth.of(2026, 11)))
        assertEquals(202701, monthKey(YearMonth.of(2027, 1)))
        assertEquals(YearMonth.of(2026, 12), monthFromKey(202612))
        assertEquals(YearMonth.of(2028, 2), monthFromKey(monthKey(YearMonth.of(2028, 2))))
    }
}
