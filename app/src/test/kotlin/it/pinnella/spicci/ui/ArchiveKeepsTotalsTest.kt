package it.pinnella.spicci.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.inMemoryDatabase
import it.pinnella.spicci.data.repo.BudgetRepository
import it.pinnella.spicci.data.repo.CategoryRepository
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.data.repo.ItemChange
import it.pinnella.spicci.data.repo.PaymentMethodRepository
import it.pinnella.spicci.domain.calc.totalCents
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.ui.expense.RecentlyDeleted
import it.pinnella.spicci.ui.home.HomeViewModel
import java.time.Clock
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
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Criterion 7 and rule 9: archiving a category, a subcategory or a payment method changes no total.
 * Compared before and after: the Home of the current month and of two past months, the month
 * lists, and a raw sum of every expense in the database.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ArchiveKeepsTotalsTest {
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepository
    private lateinit var categories: CategoryRepository
    private lateinit var methods: PaymentMethodRepository
    private lateinit var budgets: BudgetRepository
    private val created = mutableListOf<ViewModel>()
    private val today = LocalDate.of(2026, 11, 15)
    private val clock = Clock.fixed(today.atTime(12, 0).atZone(ZoneId.of("Europe/Rome")).toInstant(), ZoneId.of("Europe/Rome"))
    private val months = listOf(YearMonth.of(2026, 9), YearMonth.of(2026, 10), YearMonth.of(2026, 11))

    private var food = 0L
    private var home = 0L
    private var market = 0L
    private var card = 0L

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = inMemoryDatabase()
        expenses = ExpenseRepository(db)
        categories = CategoryRepository(db)
        methods = PaymentMethodRepository(db)
        budgets = BudgetRepository(db)
        runBlocking {
            food = (categories.create("Alimentari", 4, "cart", listOf("Mercato", "Supermercato")) as CreateCategoryResult.Created).id
            home = (categories.create("Casa", 8, "home") as CreateCategoryResult.Created).id
            market = categories.observeAllSubcategories().first().first { it.name == "Mercato" }.id
            card = methods.observeAll().first().first { it.name == "Carta" }.id
            budgets.setFromCurrentMonth(140_000, LocalDate.of(2026, 9, 1))
            var createdAt = 1L
            // Every month: expenses of each category, with and without subcategory and method.
            months.forEach { month ->
                listOf(1, 10, 15).forEach { day ->
                    val date = month.atDay(day)
                    expenses.add(ExpenseDraft(1_830L + day, date, food, market, card), today, createdAt++)
                    expenses.add(ExpenseDraft(4_999L, date, food), today, createdAt++)
                    expenses.add(ExpenseDraft(12_000L + day, date, home, paymentMethodId = card), today, createdAt++)
                }
            }
        }
    }

    @After
    fun tearDown() {
        stopViewModels(created)
        db.close()
        Dispatchers.resetMain()
    }

    private data class Totals(val homeSpent: Map<YearMonth, Long>, val lists: Map<YearMonth, Long>, val raw: Long)

    private fun totals(): Totals = runBlocking {
        val homeSpent = months.associateWith { month ->
            val savedState = SavedStateHandle(mapOf(HomeViewModel.KEY_MONTH to month.toString().takeIf { month != YearMonth.from(today) }))
            val viewModel = HomeViewModel(expenses, categories, methods, budgets, clock, savedState, RecentlyDeleted())
            created += viewModel
            withTimeout(5_000) { viewModel.uiState.first { it.loaded && it.month == month } }.summary!!.spentCents
        }
        val lists = months.associateWith { totalCents(expenses.observeMonth(it).first()) }
        val raw = db.backupDao().expenses().sumOf { it.amountCents }
        Totals(homeSpent, lists, raw)
    }

    private fun assertUnchanged(before: Totals) {
        val after = totals()
        assertEquals(before, after)
        months.forEach { assertEquals(before.lists[it], after.homeSpent[it]) }
        assertEquals(before.raw, after.lists.values.sum())
    }

    @Test
    fun archivingACategoryChangesNoTotal() {
        val before = totals()
        assertEquals(ItemChange.Done, runBlocking { categories.archive(food) })
        assertUnchanged(before)
    }

    @Test
    fun archivingASubcategoryChangesNoTotal() {
        val before = totals()
        assertEquals(ItemChange.Done, runBlocking { categories.archiveSubcategory(market) })
        assertUnchanged(before)
    }

    @Test
    fun archivingAPaymentMethodChangesNoTotal() {
        val before = totals()
        assertEquals(ItemChange.Done, runBlocking { methods.archive(card) })
        assertUnchanged(before)
    }

    @Test
    fun archivingAllThreeAndRestoringChangesNoTotal() {
        val before = totals()
        runBlocking {
            categories.archiveSubcategory(market)
            categories.archive(food)
            methods.archive(card)
        }
        assertUnchanged(before)
        runBlocking {
            categories.restore(food)
            methods.restore(card)
        }
        assertUnchanged(before)
    }
}
