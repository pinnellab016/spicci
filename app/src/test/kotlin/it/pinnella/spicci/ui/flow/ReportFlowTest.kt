package it.pinnella.spicci.ui.flow

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.testContainer
import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.money.NO_BREAK_SPACE
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.ui.expense.ExpenseEditorTags
import it.pinnella.spicci.ui.navigation.AppScaffold
import it.pinnella.spicci.ui.report.CategoryExpensesTags
import it.pinnella.spicci.ui.report.ReportTags
import it.pinnella.spicci.ui.theme.SpicciTheme
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** M6 on the real screens: the three report tabs and Spese di categoria. Today is 15 November 2026. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-port")
class ReportFlowTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var container: AppContainer
    private val today = LocalDate.of(2026, 11, 15)
    private var casa = 0L
    private var alimentari = 0L
    private var supermercato = 0L
    private var mercato = 0L

    /** The space before € is a no-break space on screen. */
    private fun euro(text: String) = text.replace(" €", "${NO_BREAK_SPACE}€")

    @Before
    fun setUp() {
        val clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneId.of("Europe/Rome"))
        container = testContainer(clock)
        runBlocking {
            casa = (container.categoryRepository.create("Casa", 8, "home") as CreateCategoryResult.Created).id
            val created = container.categoryRepository.create("Alimentari", 4, "cart", listOf("Supermercato", "Mercato"))
            alimentari = (created as CreateCategoryResult.Created).id
            val subs = container.categoryRepository.observeAllSubcategories().first()
            supermercato = subs.first { it.name == "Supermercato" }.id
            mercato = subs.first { it.name == "Mercato" }.id
            // October had a budget of 1.200,00 €; from November it is 1.400,00 €.
            container.budgetRepository.setFromCurrentMonth(120_000, LocalDate.of(2026, 10, 10))
            container.budgetRepository.setFromCurrentMonth(140_000, today)
            // October: 770,00 €.
            add(65_000, LocalDate.of(2026, 10, 5), casa)
            add(12_000, LocalDate.of(2026, 10, 10), alimentari)
            // November: 808,30 €.
            add(65_000, LocalDate.of(2026, 11, 1), casa)
            add(12_180, LocalDate.of(2026, 11, 10), alimentari, supermercato)
            add(2_450, LocalDate.of(2026, 11, 12), alimentari, mercato)
            add(1_200, LocalDate.of(2026, 11, 8), alimentari)
        }
    }

    @After
    fun tearDown() {
        container.database.close()
    }

    private suspend fun add(cents: Long, date: LocalDate, category: Long, sub: Long? = null) {
        container.expenseRepository.add(ExpenseDraft(cents, date, category, sub), today, createdAtMillis = date.toEpochDay())
    }

    private fun launchApp() {
        compose.setContent { SpicciTheme { AppScaffold(container) } }
    }

    /** The change of month slides for a moment: wait for the animation, or two months would be on screen. */
    private fun waitForTag(tag: String) {
        compose.waitUntilAtLeastOneExists(hasTestTag(tag), 5_000)
        compose.waitForIdle()
    }
    private fun waitForText(text: String) {
        compose.waitUntilAtLeastOneExists(hasText(text, substring = true), 5_000)
        compose.waitForIdle()
    }

    private fun openReport() {
        launchApp()
        compose.onNodeWithTag("tab_report").performClick()
        waitForTag(ReportTags.TAB_CATEGORIES)
    }

    @Test
    fun categoriesShowTheMonthByAmountWithPercentages() {
        openReport()
        waitForText(euro("808,30 €"))
        compose.onNodeWithTag(ReportTags.MONTH_TITLE).assertTextEquals("Novembre 2026")
        compose.onNodeWithTag(ReportTags.SUBTITLE).assertTextEquals("Speso a novembre in 2 categorie")
        compose.onNodeWithTag(ReportTags.categoryAmount(casa), useUnmergedTree = true).assertTextEquals(euro("650,00 €"))
        compose.onNodeWithTag(ReportTags.categoryAmount(alimentari), useUnmergedTree = true).assertTextEquals(euro("158,30 €"))
        // 650,00 / 808,30 = 80,4%; 158,30 / 808,30 = 19,6%: simple rounding, so 80 and 20.
        compose.onNodeWithTag(ReportTags.category(casa)).assertContentDescriptionContains("80% del totale", substring = true)
        compose.onNodeWithTag(ReportTags.category(alimentari)).assertContentDescriptionContains("20% del totale", substring = true)
        // The forward arrow stops at the current month.
        compose.onNodeWithTag(ReportTags.NEXT_MONTH).assertIsNotEnabled()
    }

    @Test
    fun aPastMonthChangesTheTotalAndAnEmptyMonthSaysSo() {
        openReport()
        waitForText(euro("808,30 €"))
        compose.onNodeWithTag(ReportTags.PREVIOUS_MONTH).performClick()
        waitForText(euro("770,00 €"))
        compose.onNodeWithTag(ReportTags.MONTH_TITLE).assertTextEquals("Ottobre 2026")
        compose.onNodeWithTag(ReportTags.NEXT_MONTH).assertIsEnabled()
        compose.onNodeWithTag(ReportTags.PREVIOUS_MONTH).performClick()
        waitForTag(ReportTags.EMPTY)
        compose.onNodeWithTag(ReportTags.EMPTY).assertTextEquals("Nessuna spesa a settembre")
    }

    @Test
    fun swipingSidewaysMovesTheMonthOfCategoriesAndTrendButNotOfMonths() {
        openReport()
        waitForText(euro("808,30 €"))
        compose.onRoot().performTouchInput { swipeRight() }
        waitForText(euro("770,00 €"))
        compose.onNodeWithTag(ReportTags.MONTH_TITLE).assertTextEquals("Ottobre 2026")
        compose.onRoot().performTouchInput { swipeLeft() }
        waitForText(euro("808,30 €"))
        compose.onNodeWithTag(ReportTags.MONTH_TITLE).assertTextEquals("Novembre 2026")
        compose.onRoot().performTouchInput { swipeLeft() }
        compose.waitForIdle()
        compose.onNodeWithTag(ReportTags.MONTH_TITLE).assertTextEquals("Novembre 2026")

        // Andamento follows the same month.
        compose.onNodeWithTag(ReportTags.TAB_TREND).performClick()
        waitForTag(ReportTags.TREND_CHART)
        compose.onRoot().performTouchInput { swipeRight() }
        waitForText(euro("770,00 €"))
        compose.onNodeWithTag(ReportTags.SUBTITLE).assertTextEquals("Speso a ottobre")

        // Mesi has no month selector: a swipe changes nothing there.
        compose.onNodeWithTag(ReportTags.TAB_MONTHS).performClick()
        waitForTag(ReportTags.MONTHS_CHART)
        compose.onRoot().performTouchInput { swipeRight() }
        compose.waitForIdle()
        compose.onNodeWithTag(ReportTags.MONTHS_VERSUS).assertTextEquals("Ottobre rispetto a settembre")
    }

    @Test
    fun aCategoryOpensItsSubcategoriesAndExpensesAndAnExpenseOpensTheEditor() {
        openReport()
        waitForText(euro("808,30 €"))
        compose.onNodeWithTag(ReportTags.category(alimentari)).performClick()
        waitForTag(CategoryExpensesTags.LIST)
        // Same amount as its row in Categorie (criterion 8); 158,30 / 808,30 = 19,6%.
        compose.onNodeWithTag(ReportTags.TOTAL).assertTextEquals(euro("158,30 €"))
        compose.onNodeWithTag(ReportTags.SUBTITLE).assertTextEquals("Novembre 2026 · 20% del totale")
        compose.onNodeWithTag(CategoryExpensesTags.subcategory(supermercato)).assertTextContains(euro("121,80 €"), substring = true)
        compose.onNodeWithTag(CategoryExpensesTags.subcategory(mercato)).assertTextContains(euro("24,50 €"), substring = true)
        compose.onNodeWithTag(CategoryExpensesTags.subcategory(null)).assertTextContains(euro("12,00 €"), substring = true)
        // The bottom bar stays, with Report selected.
        compose.onNodeWithTag("tab_report").assertExists()

        val expenseId = runBlocking {
            container.expenseRepository.observeCategoryMonth(alimentari, YearMonth.of(2026, 11)).first()
        }.first { it.amountCents == 2_450L }.id
        compose.onNodeWithTag(CategoryExpensesTags.expense(expenseId)).performClick()
        waitForTag(ExpenseEditorTags.SAVE)
    }

    @Test
    fun trendShowsTheSpentAgainstThePaceAndTheAmountPerDay() {
        openReport()
        compose.onNodeWithTag(ReportTags.TAB_TREND).performClick()
        waitForTag(ReportTags.TREND_CHART)
        compose.onNodeWithTag(ReportTags.TOTAL).assertTextEquals(euro("808,30 €"))
        compose.onNodeWithTag(ReportTags.SUBTITLE).assertTextEquals("Speso al giorno 15 di 30")
        // 1.400,00 € × 15 / 30 = 700,00 €.
        waitForText(euro("Ritmo uniforme: 700,00 € a oggi"))
        waitForText(euro("Budget: 1.400,00 €"))
        // (1.400,00 − 808,30) / 16 days = 36,98 €.
        compose.onNodeWithTag(ReportTags.TREND_QUOTA).assertTextContains(euro("Per restare nel budget: 36,98 € al giorno per 16 giorni, oggi incluso."))
    }

    @Test
    fun trendOverTheBudgetSaysSoInsteadOfTheAmountPerDay() {
        runBlocking { add(80_000, LocalDate.of(2026, 11, 14), casa) }
        openReport()
        compose.onNodeWithTag(ReportTags.TAB_TREND).performClick()
        waitForTag(ReportTags.TREND_OVER)
        // 1.608,30 − 1.400,00 = 208,30 €, as on the Home.
        compose.onNodeWithTag(ReportTags.TREND_OVER).assertTextContains(euro("Budget superato di 208,30 €"))
        compose.onNodeWithTag(ReportTags.TREND_QUOTA).assertDoesNotExist()
    }

    @Test
    fun trendOfAPastMonthHasNoAmountPerDay() {
        openReport()
        compose.onNodeWithTag(ReportTags.TAB_TREND).performClick()
        waitForTag(ReportTags.TREND_CHART)
        compose.onNodeWithTag(ReportTags.PREVIOUS_MONTH).performClick()
        waitForText(euro("770,00 €"))
        compose.onNodeWithTag(ReportTags.SUBTITLE).assertTextEquals("Speso a ottobre")
        compose.onNodeWithTag(ReportTags.TREND_QUOTA).assertDoesNotExist()
        compose.onNodeWithTag(ReportTags.TREND_OVER).assertDoesNotExist()
    }

    @Test
    fun monthsOpenOnTheLastFinishedMonthAndATapChoosesAnother() {
        openReport()
        compose.onNodeWithTag(ReportTags.TAB_MONTHS).performClick()
        waitForTag(ReportTags.MONTHS_CHART)
        compose.onNodeWithTag(ReportTags.TOTAL).assertTextEquals(euro("770,00 €"))
        // October's own budget is 1.200,00 €: 430,00 € under.
        compose.onNodeWithTag(ReportTags.SUBTITLE).assertTextEquals(euro("Ottobre 2026 · 430,00 € sotto il budget"))
        compose.onNodeWithTag(ReportTags.MONTHS_VERSUS).assertTextEquals("Ottobre rispetto a settembre")
        compose.onNodeWithTag(ReportTags.delta(casa)).assertTextContains(euro("+650,00 €"), substring = true)
        compose.onNodeWithTag(ReportTags.MONTHS_PARTIAL).assertTextEquals("Novembre è parziale: 15 giorni su 30")

        // The current month can be chosen too; then the change is marked partial.
        compose.onNodeWithTag(ReportTags.monthBar(YearMonth.of(2026, 11))).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(ReportTags.MONTHS_VERSUS) and hasText("Novembre (parziale) rispetto a ottobre"), 5_000)
        compose.onNodeWithTag(ReportTags.TOTAL).assertTextEquals(euro("808,30 €"))
        compose.onNodeWithTag(ReportTags.SUBTITLE).assertTextEquals(euro("Novembre 2026 · 591,70 € sotto il budget"))
        compose.onNodeWithTag(ReportTags.delta(casa)).assertTextContains("invariato", substring = true)
        // 158,30 − 120,00 = +38,30 €.
        compose.onNodeWithTag(ReportTags.delta(alimentari)).assertTextContains(euro("+38,30 €"), substring = true)
    }

    @Test
    fun theTabAndTheMonthSurviveAGoToACategoryAndBack() {
        openReport()
        waitForText(euro("808,30 €"))
        compose.onNodeWithTag(ReportTags.PREVIOUS_MONTH).performClick()
        waitForText(euro("770,00 €"))
        compose.onNodeWithTag(ReportTags.category(casa)).performClick()
        waitForTag(CategoryExpensesTags.LIST)
        compose.onNodeWithTag(ReportTags.SUBTITLE).assertTextContains("Ottobre 2026", substring = true)
        compose.onNodeWithTag("back").performClick()
        waitForTag(ReportTags.MONTH_TITLE)
        compose.onNodeWithTag(ReportTags.MONTH_TITLE).assertTextEquals("Ottobre 2026")
        assertEquals(1, compose.onAllNodesWithTag(ReportTags.TOTAL).fetchSemanticsNodes().size)
    }

    // --- F26: the filter by payment method ---

    private fun methodId(name: String) = runBlocking { container.paymentMethodRepository.observeAll().first().first { it.name == name }.id }

    /** On top of the 808,30 € without a method: 20,00 € in cash, 30,00 € by card, 5,00 € electronic without saying which. */
    private fun addPaidExpenses() = runBlocking {
        listOf("Contanti" to 2_000L, "Carta" to 3_000L, "Pagamento elettronico" to 500L).forEach { (name, cents) ->
            container.expenseRepository.add(
                ExpenseDraft(cents, today, alimentari, paymentMethodId = methodId(name)), today, createdAtMillis = cents,
            )
        }
    }

    private fun waitForTotal(text: String) {
        compose.waitUntilAtLeastOneExists(hasTestTag(ReportTags.TOTAL) and hasText(euro(text)), 5_000)
        compose.waitForIdle()
    }

    @Test
    fun theFilterNarrowsByGroupAndThenByMethodOnEveryTab() {
        addPaidExpenses()
        openReport()
        waitForTotal("863,30 €")
        compose.onNodeWithTag(ReportTags.FILTER_ALL).assertIsSelected()
        compose.onNodeWithTag(ReportTags.FILTER_NOTE).assertDoesNotExist()

        compose.onNodeWithTag(ReportTags.filterGroup(PaymentGroup.Electronic)).performClick()
        waitForTotal("35,00 €")
        compose.onNodeWithTag(ReportTags.FILTER_NOTE).assertTextEquals("Le spese senza metodo di pagamento sono solo in Tutti.")
        compose.onNodeWithTag(ReportTags.FILTER_ALL_OF_GROUP).assertIsSelected()
        val generic = ReportTags.filterMethod(methodId("Pagamento elettronico"))
        compose.onNodeWithTag(generic).performScrollTo().assertTextEquals("Non specificato").performClick()
        waitForTotal("5,00 €")
        compose.onNodeWithTag(ReportTags.filterGroup(PaymentGroup.Electronic)).assertIsSelected()
        compose.onNodeWithTag(ReportTags.FILTER_ALL_OF_GROUP).assertIsNotSelected()

        // The same filter on the other tabs, where the budget goes away.
        compose.onNodeWithTag(ReportTags.TAB_TREND).performClick()
        waitForTotal("5,00 €")
        compose.onNodeWithTag(ReportTags.FILTER_NOTE)
            .assertTextEquals("Senza confronto con il budget. Le spese senza metodo di pagamento sono solo in Tutti.")
        compose.onNodeWithTag(ReportTags.TREND_QUOTA).assertDoesNotExist()
        compose.onAllNodesWithText("Budget:", substring = true).assertCountEquals(0)
        // Mesi opens on the last complete month: November has to be tapped.
        compose.onNodeWithTag(ReportTags.TAB_MONTHS).performClick()
        waitForTotal("0,00 €")
        compose.onNodeWithTag(ReportTags.monthBar(YearMonth.of(2026, 11))).performClick()
        waitForTotal("5,00 €")
        compose.onNodeWithTag(ReportTags.SUBTITLE).assertTextEquals("Novembre 2026")

        compose.onNodeWithTag(ReportTags.FILTER_ALL).performClick()
        waitForTotal("863,30 €")
        compose.onNodeWithTag(ReportTags.SUBTITLE).assertTextContains("sotto il budget", substring = true)
    }

    @Test
    fun cashAloneHasNoSecondRowAndTheCategoryPageKeepsTheFilter() {
        addPaidExpenses()
        openReport()
        waitForTotal("863,30 €")
        compose.onNodeWithTag(ReportTags.filterGroup(PaymentGroup.Cash)).performClick()
        waitForTotal("20,00 €")
        compose.onNodeWithTag(ReportTags.FILTER_ALL_OF_GROUP).assertDoesNotExist()
        compose.onNodeWithTag(ReportTags.category(casa)).assertDoesNotExist()
        compose.onNodeWithTag(ReportTags.category(alimentari)).performClick()
        waitForTag(CategoryExpensesTags.FILTER)
        compose.onNodeWithTag(CategoryExpensesTags.FILTER).assertTextEquals("Pagamento: Contanti")
        compose.onNodeWithTag(ReportTags.TOTAL).assertTextEquals(euro("20,00 €"))
        // Its only cash expense goes: the page does not deny the ones paid in other ways.
        val cashExpense = runBlocking {
            container.expenseRepository.observeCategoryMonth(alimentari, YearMonth.from(today), setOf(methodId("Contanti"))).first().single()
        }
        runBlocking { container.expenseRepository.delete(cashExpense.id) }
        waitForText("Nessuna spesa in questo mese con questo filtro.")
        runBlocking { container.expenseRepository.restore(cashExpense) }
        waitForTag(CategoryExpensesTags.expense(cashExpense.id))
        // Back on the report the filter is still there.
        compose.onNodeWithTag("back").performClick()
        waitForTotal("20,00 €")
        compose.onNodeWithTag(ReportTags.filterGroup(PaymentGroup.Cash)).assertIsSelected()
        // An empty month says it is the filter.
        compose.onNodeWithTag(ReportTags.PREVIOUS_MONTH).performClick()
        waitForText("Nessuna spesa a ottobre con questo filtro")
    }

    /** The chips scroll under the finger: the month changes only when the drag starts elsewhere. */
    @Test
    fun scrollingTheChipsDoesNotChangeTheMonth() {
        runBlocking {
            listOf("Satispay", "Carta prepagata", "Buoni pasto").forEach {
                container.paymentMethodRepository.create(it, PaymentGroup.Electronic)
            }
        }
        addPaidExpenses()
        openReport()
        compose.onNodeWithTag(ReportTags.filterGroup(PaymentGroup.Electronic)).performClick()
        waitForTotal("35,00 €")
        compose.onNodeWithTag(ReportTags.filterMethod(methodId("Carta"))).performTouchInput { swipeLeft(startX = right, endX = left - 600f) }
        compose.waitForIdle()
        compose.onNodeWithTag(ReportTags.filterMethod(methodId("Carta"))).performTouchInput { swipeRight(startX = left, endX = right + 600f) }
        compose.waitForIdle()
        compose.onNodeWithTag(ReportTags.MONTH_TITLE).assertTextEquals("Novembre 2026")
    }
}
