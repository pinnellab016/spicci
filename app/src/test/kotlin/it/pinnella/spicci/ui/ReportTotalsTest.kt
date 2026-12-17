package it.pinnella.spicci.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.inMemoryDatabase
import it.pinnella.spicci.data.repo.BudgetRepository
import it.pinnella.spicci.data.repo.CategoryRepository
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.data.repo.PaymentMethodRepository
import it.pinnella.spicci.domain.calc.PaymentFilter
import it.pinnella.spicci.domain.calc.categoryBreakdown
import it.pinnella.spicci.domain.calc.cumulativeByDay
import it.pinnella.spicci.domain.calc.methodIdsFor
import it.pinnella.spicci.domain.calc.monthlyComparison
import it.pinnella.spicci.domain.calc.spentCents
import it.pinnella.spicci.domain.calc.subcategoryTotals
import it.pinnella.spicci.domain.calc.totalCents
import it.pinnella.spicci.domain.calc.totalsByCategory
import it.pinnella.spicci.domain.calc.totalsByDay
import it.pinnella.spicci.domain.calc.totalsByMonth
import it.pinnella.spicci.domain.calc.totalsIn
import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.ui.expense.RecentlyDeleted
import it.pinnella.spicci.ui.home.HomeViewModel
import it.pinnella.spicci.ui.report.CategoryExpensesViewModel
import it.pinnella.spicci.ui.report.ReportViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.random.Random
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

/**
 * Criterion 8: for the same month the Home, the three reports and Spese di categoria show the same
 * total, equal to a raw sum of the expenses. Random data (fixed seed) with archived categories,
 * subcategories and methods, and expenses dated after today (rule 10: an import can bring them).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ReportTotalsTest {
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepository
    private lateinit var categories: CategoryRepository
    private lateinit var methods: PaymentMethodRepository
    private lateinit var budgets: BudgetRepository
    private val created = mutableListOf<ViewModel>()
    private val zone = ZoneId.of("Europe/Rome")
    private val today = LocalDate.of(2026, 11, 15)
    private val current = YearMonth.from(today)
    private val clock = Clock.fixed(today.atTime(12, 0).atZone(zone).toInstant(), zone)
    private val months = (12 downTo 0).map { current.minusMonths(it.toLong()) }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = inMemoryDatabase()
        expenses = ExpenseRepository(db)
        categories = CategoryRepository(db)
        methods = PaymentMethodRepository(db)
        budgets = BudgetRepository(db)
    }

    @After
    fun tearDown() {
        stopViewModels(created)
        db.close()
        Dispatchers.resetMain()
    }

    private fun fillRandomly(seed: Int) = runBlocking {
        val random = Random(seed)
        val ids = listOf(
            categories.create("Alimentari", 4, "cart", listOf("Mercato", "Supermercato")),
            categories.create("Casa", 8, "home", listOf("Affitto")),
            categories.create("Svago", 2, "star"),
            categories.create("Salute", 5, "heart", listOf("Farmacia")),
        ).map { (it as CreateCategoryResult.Created).id }
        val subcategories = categories.observeAllSubcategories().first().groupBy({ it.categoryId }, { it.id })
        val methodIds = methods.observeAll().first().map { it.id }
        budgets.setFromCurrentMonth(140_000, LocalDate.of(2026, 3, 1))
        budgets.setFromCurrentMonth(90_000, LocalDate.of(2026, 9, 1))
        var createdAt = 1L
        repeat(400) {
            val month = months[random.nextInt(months.size)]
            val date = month.atDay(1 + random.nextInt(month.lengthOfMonth()))
            val category = ids[random.nextInt(ids.size)]
            val sub = subcategories[category]?.takeIf { random.nextBoolean() }?.let { it[random.nextInt(it.size)] }
            val method = methodIds.takeIf { random.nextBoolean() }?.let { it[random.nextInt(it.size)] }
            val cents = 1L + random.nextLong(99_999_999L)
            // A date after today goes in as an import would: validated against its own day.
            expenses.add(ExpenseDraft(cents, date, category, sub, method), maxOf(today, date), createdAt++)
        }
        // Archived after use: their expenses still count everywhere (rule 9).
        categories.archive(ids[0])
        categories.archiveSubcategory(subcategories.getValue(ids[1]).single())
        methods.archive(methodIds[1])
    }

    private fun homeSpent(month: YearMonth): Long = runBlocking {
        val savedState = SavedStateHandle(mapOf(HomeViewModel.KEY_MONTH to month.toString().takeIf { month != current }))
        val viewModel = HomeViewModel(expenses, categories, methods, budgets, clock, savedState, RecentlyDeleted())
        created += viewModel
        withTimeout(5_000) { viewModel.uiState.first { it.loaded && it.month == month } }.summary!!.spentCents
    }

    /** What the three report tabs and Spese di categoria show for [month], read from the real ViewModels. */
    private fun screensTotals(month: YearMonth): List<Pair<String, Long>> = runBlocking {
        val state = buildMap<String, Any?> {
            if (month != current) put(ReportViewModel.KEY_MONTH, month.toString())
            put(ReportViewModel.KEY_BAR, month.toString())
        }
        val report = ReportViewModel(expenses, categories, methods, budgets, clock, SavedStateHandle(state))
        created += report
        val shown = withTimeout(5_000) { report.categoriesState.first { it.loaded && it.month == month } }
        val trend = withTimeout(5_000) { report.trendState.first { it.loaded && it.month == month } }
        val result = mutableListOf(
            "Categorie (totale)" to shown.totalCents,
            "Categorie (righe)" to shown.rows.sumOf { it.share.amountCents },
            "Andamento" to trend.spentCents,
        )
        // Mesi: only the 12 bars can be chosen; the oldest month of the test has none.
        if (month >= current.minusMonths(11)) {
            val months = withTimeout(5_000) { report.monthsState.first { it.loaded && it.selected == month } }
            result += "Mesi (barra)" to months.selectedBar!!.totalCents
            result += "Mesi (variazione)" to months.deltas.sumOf { it.currentCents }
        }
        shown.rows.forEach { row ->
            val details = CategoryExpensesViewModel(row.share.categoryId, month, expenses, categories, methods)
            created += details
            val page = withTimeout(5_000) { details.uiState.first { it.loaded } }
            assertEquals("Spese di categoria, $month", row.share.amountCents, page.totalCents)
            assertEquals("Elenco, $month", row.share.amountCents, totalCents(page.expenses))
            assertEquals("Sottocategorie, $month", row.share.amountCents, page.subcategories.sumOf { it.amountCents })
            assertEquals("Quota, $month", row.share, page.share)
        }
        result
    }

    private fun report(filter: PaymentFilter, month: YearMonth): ReportViewModel {
        val state = mapOf(
            ReportViewModel.KEY_MONTH to month.toString().takeIf { month != current },
            ReportViewModel.KEY_BAR to month.toString(),
        )
        return ReportViewModel(expenses, categories, methods, budgets, clock, SavedStateHandle(state)).also {
            created += it
            it.selectFilter(filter)
        }
    }

    /**
     * F26: the three tabs and Spese di categoria count the same expenses with every filter, the groups split the total
     * together with the expenses without a method, and no budget shows.
     */
    @Test
    fun everyFilterGivesTheSameTotalOnEveryScreen() = runBlocking {
        fillRandomly(seed = 5)
        val all = methods.observeAll().first()
        val filters = PaymentGroup.entries.map { PaymentFilter.Group(it) } + all.map { PaymentFilter.Method(it.id) }
        listOf(current, current.minusMonths(3)).forEach { month ->
            val ofMonth = db.backupDao().expenses().filter { YearMonth.from(LocalDate.ofEpochDay(it.dateEpochDay)) == month }
            filters.forEach { filter ->
                val ids = methodIdsFor(filter, all)!!
                val expected = ofMonth.filter { it.paymentMethodId in ids }.sumOf { it.amountCents }
                val report = report(filter, month)
                val shown = withTimeout(5_000) { report.categoriesState.first { it.loaded && it.filtered } }
                val trend = withTimeout(5_000) { report.trendState.first { it.loaded && it.filtered } }
                val bars = withTimeout(5_000) { report.monthsState.first { it.loaded && it.filtered } }
                assertEquals("Categorie, $filter", expected, shown.totalCents)
                assertEquals("Andamento, $filter", expected, trend.spentCents)
                assertEquals("Mesi, $filter", expected, bars.selectedBar!!.totalCents)
                assertNull(trend.budgetCents)
                assertNull(trend.paceTodayCents)
                assertNull(trend.summary!!.dailyAllowanceCents)
                assertTrue(bars.bars.all { it.budgetCents == null })
                shown.rows.forEach { row ->
                    val details = CategoryExpensesViewModel(row.share.categoryId, month, expenses, categories, methods, filter)
                    created += details
                    val page = withTimeout(5_000) { details.uiState.first { it.loaded } }
                    assertEquals(row.share, page.share)
                    assertEquals(row.share.amountCents, totalCents(page.expenses))
                    assertTrue(page.expenses.all { it.paymentMethodId in ids })
                }
            }
            val groups = PaymentGroup.entries.sumOf { group ->
                report(PaymentFilter.Group(group), month).categoriesState.first { it.loaded && it.filtered }.totalCents
            }
            val without = ofMonth.filter { it.paymentMethodId == null }.sumOf { it.amountCents }
            assertEquals(homeSpent(month), groups + without)
        }
    }

    @Test
    fun aFilterFollowsTheMethodsAndTuttiBringsTheBudgetBack() = runBlocking {
        fillRandomly(seed = 6)
        val card = methods.observeAll().first().first { it.name == "Bonifico" }
        val report = report(PaymentFilter.Group(PaymentGroup.Cash), current)
        val before = withTimeout(5_000) { report.trendState.first { it.loaded && it.filtered } }.spentCents
        val moved = db.backupDao().expenses()
            .filter { it.paymentMethodId == card.id && YearMonth.from(LocalDate.ofEpochDay(it.dateEpochDay)) == current }
            .sumOf { it.amountCents }
        assertTrue(moved > 0)
        // The method goes to the other group: its expenses follow it, on the page already open.
        methods.setGroup(card.id, PaymentGroup.Cash)
        withTimeout(5_000) { report.trendState.first { it.spentCents == before + moved } }
        report.selectFilter(PaymentFilter.All)
        val whole = withTimeout(5_000) { report.trendState.first { it.loaded && !it.filtered } }
        assertEquals(90_000L, whole.budgetCents)
        assertEquals(homeSpent(current), whole.spentCents)
    }

    /** Android may close the app in the background: opened again, it keeps the month but not the filter (SPEC, F26). */
    @Test
    fun aReportOpenedAgainStartsFromTutti() = runBlocking {
        fillRandomly(seed = 8)
        val month = current.minusMonths(1)
        val saved = SavedStateHandle()
        fun open() = ReportViewModel(expenses, categories, methods, budgets, clock, saved).also { created += it }
        val closed = open()
        closed.showMonth(month)
        closed.selectFilter(PaymentFilter.Group(PaymentGroup.Cash))
        withTimeout(5_000) { closed.categoriesState.first { it.loaded && it.filtered && it.month == month } }
        val reopened = open()
        val shown = withTimeout(5_000) { reopened.categoriesState.first { it.loaded && it.month == month } }
        assertFalse(shown.filtered)
        assertEquals(homeSpent(month), shown.totalCents)
        assertFalse(withTimeout(5_000) { reopened.filterState.first() }.active)
    }

    @Test
    fun aFilterOnAMethodThatIsGoneCountsEverything() = runBlocking {
        fillRandomly(seed = 7)
        val report = report(PaymentFilter.Method(999), current)
        assertEquals(homeSpent(current), withTimeout(5_000) { report.categoriesState.first { it.loaded } }.totalCents)
        assertFalse(report.filterState.first().active)
    }

    private fun assertEveryTotalAgrees(month: YearMonth) = runBlocking {
        val raw = db.backupDao().expenses()
            .filter { YearMonth.from(LocalDate.ofEpochDay(it.dateEpochDay)) == month }
            .sumOf { it.amountCents }
        val positions = categories.observeAll().first().associate { it.id to it.position }
        val subPositions = categories.observeAllSubcategories().first().associate { it.id to it.position }

        val monthTotals = expenses.observeDayCategoryTotals(month, month).first()
        val categorie = categoryBreakdown(totalsByCategory(monthTotals), positions).sumOf { it.amountCents }
        val andamento = cumulativeByDay(month, totalsByDay(monthTotals), today).last().cumulativeCents
        // Mesi reads 13 months at once (the 12 bars and the month before the first).
        val yearTotals = expenses.observeDayCategoryTotals(current.minusMonths(12), current).first()
        val mesi = monthlyComparison(current, totalsByMonth(yearTotals), budgets.observeAll().first())
            .singleOrNull { it.month == month }?.totalCents ?: spentCents(totalsIn(month, yearTotals))
        val speseDiCategoria = categoryBreakdown(totalsByCategory(monthTotals), positions).sumOf { share ->
            val list = expenses.observeCategoryMonth(share.categoryId, month).first()
            assertEquals(share.amountCents, totalCents(list))
            assertEquals(share.amountCents, subcategoryTotals(list, subPositions).sumOf { it.amountCents })
            totalCents(list)
        }

        val expected = mapOf("raw" to raw)
        listOf(
            "Home" to homeSpent(month),
            "Categorie" to categorie,
            "Andamento" to andamento,
            "Mesi" to mesi,
            "Spese di categoria" to speseDiCategoria,
            "Mesi per categoria" to totalsByCategory(totalsIn(month, yearTotals)).values.sum(),
        ).plus(screensTotals(month))
            .forEach { (name, total) -> assertEquals("$name, $month", expected.getValue("raw"), total) }
    }

    @Test
    fun homeReportsAndCategoryDetailsAgreeOnEveryMonth() {
        fillRandomly(seed = 8)
        // The data must really contain what the test is about.
        runBlocking {
            val all = db.backupDao().expenses()
            check(all.any { it.dateEpochDay > today.toEpochDay() }) { "No expense after today" }
            check(categories.observeAll().first().any { it.archived }) { "No archived category" }
        }
        months.forEach(::assertEveryTotalAgrees)
    }

    @Test
    fun theyAgreeWithOtherRandomDataToo() {
        fillRandomly(seed = 2026)
        months.forEach(::assertEveryTotalAgrees)
    }

    @Test
    fun aBudgetChangedMidMonthLeavesPastMonthsAlone() {
        fillRandomly(seed = 8)
        fun bars() = runBlocking {
            val yearTotals = expenses.observeDayCategoryTotals(current.minusMonths(11), current).first()
            monthlyComparison(current, totalsByMonth(yearTotals), budgets.observeAll().first())
        }
        val before = bars()
        runBlocking { budgets.setFromCurrentMonth(50_000, today) }
        val after = bars()
        assertEquals(before.dropLast(1), after.dropLast(1))
        assertEquals(50_000L, after.last().budgetCents)
    }
}
