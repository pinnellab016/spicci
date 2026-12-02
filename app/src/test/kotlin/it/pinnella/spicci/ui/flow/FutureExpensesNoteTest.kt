package it.pinnella.spicci.ui.flow

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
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
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.rules.ExternalResource
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** M7: the Home says how many expenses are dated after the current month (decided with the user). */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-port")
class FutureExpensesNoteTest {
    // Outer rule: the database closes only after the compose rule has disposed the screens.
    @get:Rule(order = 0)
    val closeDatabase = object : ExternalResource() {
        override fun after() = container.database.close()
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private lateinit var container: AppContainer
    private val today = LocalDate.of(2026, 11, 15)
    private var categoryId = 0L

    @Before
    fun setUp() {
        val clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneId.of("Europe/Rome"))
        container = testContainer(clock)
        categoryId = runBlocking {
            (container.categoryRepository.create("Alimentari", 4, "cart") as CreateCategoryResult.Created).id
        }
    }

    private fun add(date: LocalDate) = runBlocking {
        // An import can bring dates after today: they go in validated against their own day.
        container.expenseRepository.add(ExpenseDraft(1_000, date, categoryId), maxOf(today, date), 1L)
    }

    private fun launch() {
        compose.setContent { SpicciTheme { AppScaffold(container) } }
    }

    @Test
    fun noNoteWithoutFutureExpenses() {
        add(today)
        launch()
        compose.waitUntilAtLeastOneExists(hasTestTag(HomeTags.LIST), 5_000)
        compose.onAllNodesWithTag(HomeTags.FUTURE_NOTE).assertCountEquals(0)
    }

    @Test
    fun expensesLaterThisMonthAreNotFutureMonths() {
        add(today)
        add(LocalDate.of(2026, 11, 30))
        launch()
        compose.waitUntilAtLeastOneExists(hasTestTag(HomeTags.LIST), 5_000)
        compose.onAllNodesWithTag(HomeTags.FUTURE_NOTE).assertCountEquals(0)
    }

    @Test
    fun theNoteCountsExpensesOfLaterMonths() {
        add(today)
        add(LocalDate.of(2026, 12, 1))
        launch()
        compose.waitUntilAtLeastOneExists(hasTestTag(HomeTags.FUTURE_NOTE), 5_000)
        compose.onNodeWithTag(HomeTags.FUTURE_NOTE).assertTextContains("1 spesa con data nei mesi futuri", substring = true)
        add(LocalDate.of(2027, 3, 9))
        compose.waitUntilAtLeastOneExists(hasText("2 spese con data nei mesi futuri", substring = true), 5_000)
    }

    @Test
    fun theNoteAlsoShowsWhenTheCurrentMonthIsEmpty() {
        add(LocalDate.of(2027, 1, 5))
        launch()
        compose.waitUntilAtLeastOneExists(hasTestTag(HomeTags.FUTURE_NOTE), 5_000)
        compose.onNodeWithTag(HomeTags.EMPTY).assertExists()
    }
}
