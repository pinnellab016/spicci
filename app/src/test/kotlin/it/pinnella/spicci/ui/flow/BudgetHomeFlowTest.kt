package it.pinnella.spicci.ui.flow

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.down
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.up
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.testContainer
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.domain.model.Budget
import it.pinnella.spicci.domain.money.KeypadKey
import it.pinnella.spicci.domain.money.NO_BREAK_SPACE
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.ui.budget.BudgetTags
import it.pinnella.spicci.ui.components.keypadTag
import it.pinnella.spicci.ui.expense.ExpenseEditorTags
import it.pinnella.spicci.ui.home.BudgetCardTags
import it.pinnella.spicci.ui.home.HomeTags
import it.pinnella.spicci.ui.navigation.AppScaffold
import it.pinnella.spicci.ui.settings.SettingsTags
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

/** M3 on the real screens: Monthly budget, the budget card and the month selector of the Home. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-port")
class BudgetHomeFlowTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var container: AppContainer
    private val today = LocalDate.of(2026, 11, 15)
    private var categoryId = 0L

    /** The space before € is a no-break space on screen. */
    private fun euro(text: String) = text.replace(" €", "${NO_BREAK_SPACE}€")

    @Before
    fun setUp() {
        val clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneId.of("Europe/Rome"))
        container = testContainer(clock)
        categoryId = runBlocking {
            (container.categoryRepository.create("Alimentari", 4, "cart") as CreateCategoryResult.Created).id
        }
    }

    @After
    fun tearDown() {
        container.database.close()
    }

    private fun launchApp() {
        compose.setContent { SpicciTheme { AppScaffold(container) } }
    }

    private fun typeAmount(keys: String) = keys.forEach { char ->
        val key = if (char == ',') KeypadKey.Comma else KeypadKey.Digit(char.digitToInt())
        compose.onNodeWithTag(keypadTag(key)).performClick()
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

    /** The month changes after the database answers: wait for the title. */
    private fun waitForMonth(title: String) {
        compose.waitUntilAtLeastOneExists(hasTestTag(HomeTags.MONTH_TITLE) and hasText(title), 5_000)
        compose.waitForIdle()
    }

    /** The amount sits inside a block read as one by screen readers: wait for the card, then look inside. */
    private fun waitForCard() = waitForTag(BudgetCardTags.CARD)

    private fun addExpense(cents: Long, date: LocalDate) = runBlocking {
        container.expenseRepository.add(ExpenseDraft(cents, date, categoryId), today, createdAtMillis = date.toEpochDay())
    }

    @Test
    fun budgetFromSettingsReachesTheHome() {
        launchApp()
        compose.onNodeWithText("Impostazioni").performClick()
        waitForTag(SettingsTags.BUDGET)
        compose.onNodeWithTag(SettingsTags.BUDGET).assertTextContains("Non impostato")
        compose.onNodeWithTag(SettingsTags.BUDGET).performClick()

        waitForTag(BudgetTags.SAVE)
        compose.onNodeWithTag(BudgetTags.NOTE)
            .assertTextContains("La modifica vale da novembre 2026. I mesi passati mantengono il loro budget.")
        typeAmount("1400")
        compose.onNodeWithTag(BudgetTags.SAVE).performClick()

        waitForText(euro("1.400,00 €"))
        compose.onNodeWithTag(SettingsTags.BUDGET).assertTextContains(euro("1.400,00 €"))
        assertEquals(listOf(Budget(YearMonth.of(2026, 11), 140_000)), runBlocking { container.budgetRepository.observeAll().first() })

        compose.onNodeWithText("Home").performClick()
        waitForCard()
        compose.onNodeWithTag(BudgetCardTags.SPENT, useUnmergedTree = true).assertTextEquals(euro("0,00 €"))
        compose.onNodeWithTag(BudgetCardTags.BUDGET).assertTextEquals(euro("di 1.400,00 € di budget"))
        // 15 November: 16 days left, today included; 1.400,00 / 16 = 87,50 €.
        compose.onNodeWithTag(BudgetCardTags.DAYS_LEFT)
            .assertTextContains(euro("Restano 16 giorni · 87,50 € al giorno"))
    }

    @Test
    fun homeWithoutBudgetOpensTheBudgetPage() {
        launchApp()
        waitForTag(BudgetCardTags.SET_BUDGET)
        compose.onNodeWithText("Nessun budget impostato").assertExists()
        compose.onNodeWithTag(BudgetCardTags.SET_BUDGET).performClick()
        waitForTag(BudgetTags.SAVE)

        // Save without an amount: the page says what to do and stays open.
        compose.onNodeWithTag(BudgetTags.SAVE).performClick()
        compose.onNodeWithTag(BudgetTags.MESSAGE).assertTextEquals("Scrivi un importo maggiore di zero.")
        typeAmount("10")
        compose.onNodeWithTag(BudgetTags.SAVE).performClick()

        waitForCard()
        // The card can show for a moment without a budget, before the saved one arrives from the database.
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag(BudgetCardTags.BUDGET).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(BudgetCardTags.BUDGET).assertTextEquals(euro("di 10,00 € di budget"))
    }

    @Test
    fun overBudgetIsSaidWithTextNotOnlyColour() {
        runBlocking { container.budgetRepository.setFromCurrentMonth(1_000, today) }
        addExpense(1_830, today)
        launchApp()
        waitForTag(BudgetCardTags.OVER)
        compose.onNodeWithTag(BudgetCardTags.OVER).assertTextContains(euro("Budget superato di 8,30 €"))
        compose.onNodeWithTag(BudgetCardTags.SPENT, useUnmergedTree = true).assertTextEquals(euro("18,30 €"))
        // F23: the residual is never written as a figure.
        compose.onNodeWithText("−", substring = true).assertDoesNotExist()
        // The days left stay (F11); the amount per day goes (rule 11).
        compose.onNodeWithTag(BudgetCardTags.DAYS_LEFT).assertTextEquals("Restano 16 giorni")
        compose.onNodeWithText("al giorno", substring = true).assertDoesNotExist()
    }

    @Test
    fun monthSelectorGoesBackWithoutLimitAndForwardUpToTheCurrentMonth() {
        addExpense(4_500, LocalDate.of(2026, 10, 31))
        launchApp()
        waitForTag(HomeTags.MONTH_TITLE)
        compose.onNodeWithTag(HomeTags.MONTH_TITLE).assertTextEquals("Novembre 2026")
        compose.onNodeWithTag(HomeTags.NEXT_MONTH).assertIsNotEnabled()

        compose.onNodeWithTag(HomeTags.PREVIOUS_MONTH).performClick()
        waitForMonth("Ottobre 2026")
        waitForText(euro("45,00 €"))
        compose.onNodeWithTag(HomeTags.NEXT_MONTH).assertIsEnabled()
        // A past month without a budget: what was spent, no button to set one.
        compose.onNodeWithText("Nessun budget per questo mese").assertExists()
        compose.onNodeWithTag(BudgetCardTags.SET_BUDGET).assertDoesNotExist()

        compose.onNodeWithTag(HomeTags.PREVIOUS_MONTH).performClick()
        waitForMonth("Settembre 2026")
        waitForText("Nessuna spesa a settembre")
        compose.onNodeWithText("Nessuna spesa a settembre").assertExists()

        compose.onNodeWithTag(HomeTags.NEXT_MONTH).performClick()
        waitForMonth("Ottobre 2026")
        compose.onNodeWithTag(HomeTags.NEXT_MONTH).performClick()
        waitForMonth("Novembre 2026")
        compose.onNodeWithTag(HomeTags.NEXT_MONTH).assertIsNotEnabled()
    }

    @Test
    fun swipingSidewaysMovesBetweenMonthsAndStopsAtTheCurrentOne() {
        addExpense(4_500, LocalDate.of(2026, 10, 31))
        launchApp()
        waitForMonth("Novembre 2026")
        // Forward from the current month: nothing happens.
        compose.onRoot().performTouchInput { swipeLeft() }
        compose.waitForIdle()
        compose.onNodeWithTag(HomeTags.MONTH_TITLE).assertTextEquals("Novembre 2026")

        // A finger moving to the right goes back.
        compose.onRoot().performTouchInput { swipeRight() }
        waitForMonth("Ottobre 2026")
        waitForText(euro("45,00 €"))
        compose.onRoot().performTouchInput { swipeRight() }
        waitForMonth("Settembre 2026")
        // A finger moving to the left goes forward again.
        compose.onRoot().performTouchInput { swipeLeft() }
        waitForMonth("Ottobre 2026")
    }

    @Test
    fun aSlowDragPastAThirdOrADecidedFlickChangesTheMonthAShorterOneDoesNot() {
        addExpense(4_500, LocalDate.of(2026, 10, 31))
        launchApp()
        waitForMonth("Novembre 2026")
        // Slow and short of a third of the screen: the content springs back.
        compose.onRoot().performTouchInput { swipeRight(startX = left + 10f, endX = left + 10f + width * 0.25f, durationMillis = 1500) }
        compose.waitForIdle()
        compose.onNodeWithTag(HomeTags.MONTH_TITLE).assertTextEquals("Novembre 2026")
        waitForTag(BudgetCardTags.CARD)
        // Fast but tiny, less than a sixth: a twitch of the finger, nothing changes.
        compose.onRoot().performTouchInput { swipeRight(startX = centerX, endX = centerX + width * 0.1f, durationMillis = 40) }
        compose.waitForIdle()
        compose.onNodeWithTag(HomeTags.MONTH_TITLE).assertTextEquals("Novembre 2026")
        waitForTag(BudgetCardTags.CARD)
        // Towards a later month than the current one: it resists and comes back.
        compose.onRoot().performTouchInput { swipeLeft(startX = right - 10f, endX = left + 10f, durationMillis = 300) }
        compose.waitForIdle()
        compose.onNodeWithTag(HomeTags.MONTH_TITLE).assertTextEquals("Novembre 2026")
        waitForTag(BudgetCardTags.CARD)

        // Slow, past a third of the screen: the previous month comes in.
        compose.onRoot().performTouchInput { swipeRight(startX = left + 10f, endX = left + 10f + width * 0.4f, durationMillis = 1500) }
        waitForMonth("Ottobre 2026")
        waitForText(euro("45,00 €"))
        // A decided flick over a quarter of the screen: one more month back.
        compose.onRoot().performTouchInput { swipeRight(startX = left + 10f, endX = left + 10f + width * 0.25f, durationMillis = 60) }
        waitForMonth("Settembre 2026")
    }

    @Test
    fun theMonthShownStaysAfterNewExpenseAndAnExpenseOfTodayDoesNotMoveIt() {
        addExpense(4_500, LocalDate.of(2026, 10, 31))
        launchApp()
        waitForTag(HomeTags.PREVIOUS_MONTH)
        compose.onNodeWithTag(HomeTags.PREVIOUS_MONTH).performClick()
        waitForMonth("Ottobre 2026")

        // Open New expense and close it.
        compose.onNodeWithTag(HomeTags.ADD_EXPENSE).performClick()
        waitForTag(ExpenseEditorTags.SAVE)
        compose.onNodeWithTag("close").performClick()
        waitForTag(HomeTags.MONTH_TITLE)
        compose.onNodeWithTag(HomeTags.MONTH_TITLE).assertTextEquals("Ottobre 2026")

        // Save an expense of today (November): the Home stays on October.
        compose.onNodeWithTag(HomeTags.ADD_EXPENSE).performClick()
        waitForTag(ExpenseEditorTags.SAVE)
        typeAmount("7")
        compose.onNodeWithTag("category_$categoryId").performClick()
        compose.onNodeWithTag(ExpenseEditorTags.SAVE).performClick()
        waitForTag(HomeTags.MONTH_TITLE)
        compose.onNodeWithTag(HomeTags.MONTH_TITLE).assertTextEquals("Ottobre 2026")
        compose.onNodeWithText(euro("7,00 €")).assertDoesNotExist()

        compose.onNodeWithTag(HomeTags.NEXT_MONTH).performClick()
        waitForText(euro("7,00 €"))
    }
}
