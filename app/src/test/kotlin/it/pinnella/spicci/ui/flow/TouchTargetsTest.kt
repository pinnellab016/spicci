package it.pinnella.spicci.ui.flow

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.down
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.dp
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.testContainer
import it.pinnella.spicci.domain.model.Budget
import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.money.KeypadKey
import it.pinnella.spicci.domain.money.NO_BREAK_SPACE
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.ui.budget.BudgetTags
import it.pinnella.spicci.ui.components.keypadTag
import it.pinnella.spicci.ui.deletion.DeleteExpensesTags
import it.pinnella.spicci.ui.expense.ExpenseEditorTags
import it.pinnella.spicci.ui.home.BudgetCardTags
import it.pinnella.spicci.ui.home.HomeTags
import it.pinnella.spicci.ui.navigation.AppScaffold
import it.pinnella.spicci.ui.report.ReportTags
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * M7 accessibility: on the main screens every touchable element has a name for TalkBack and at least 48 dp
 * in height and width. Exceptions are written here with their reason, never skipped silently.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-port")
class TouchTargetsTest {
    // Outer rule: the database closes only after the compose rule has disposed the screens.
    @get:Rule(order = 0)
    val closeDatabase = object : ExternalResource() {
        override fun after() = container.database.close()
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private lateinit var container: AppContainer
    private val today = LocalDate.of(2026, 11, 15)

    @Before
    fun setUp() {
        val clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneId.of("Europe/Rome"))
        container = testContainer(clock)
        runBlocking {
            val category = (container.categoryRepository.create("Alimentari", 4, "cart", listOf("Mercato")) as CreateCategoryResult.Created).id
            container.expenseRepository.add(ExpenseDraft(1_250, today, category), today, 1L)
            container.expenseRepository.add(ExpenseDraft(900, today.minusMonths(1), category), today, 2L)
            container.budgetRepository.setFromCurrentMonth(100_000, today)
        }
        compose.setContent { SpicciTheme { AppScaffold(container) } }
    }

    private fun checkScreen(screen: String, exceptions: (String) -> Boolean = { false }) {
        compose.waitForIdle()
        val problems = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().mapNotNull { node ->
            val config = node.config
            val tag = config.getOrNull(SemanticsProperties.TestTag).orEmpty()
            val named = !config.getOrNull(SemanticsProperties.ContentDescription).isNullOrEmpty() ||
                !config.getOrNull(SemanticsProperties.Text).isNullOrEmpty() ||
                node.children.isNotEmpty()
            val density = compose.density.density
            // touchBoundsInRoot: Material buttons extend their touch area to 48 dp around a smaller drawing.
            val width = node.touchBoundsInRoot.width / density
            val height = node.touchBoundsInRoot.height / density
            when {
                exceptions(tag) -> null
                !named -> "$screen: $tag has no name"
                width < 48f || height < 48f -> "$screen: $tag is ${width}x$height dp"
                else -> null
            }
        }
        assertTrue(problems.joinToString(", "), problems.isEmpty())
    }

    @Test
    fun home() = checkScreen("Home")

    @Test
    fun report() {
        compose.onNodeWithTag("tab_report").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(ReportTags.TOTAL), 5_000)
        checkScreen("Categorie")
        compose.onNodeWithTag(ReportTags.filterGroup(PaymentGroup.Electronic)).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(ReportTags.FILTER_ALL_OF_GROUP), 5_000)
        // The chips past the edge of the screen are measured once scrolled into view.
        checkScreen("Categorie con filtro") { it.startsWith("report_filter_method_") }
        compose.onNodeWithTag(ReportTags.FILTER_ALL).performClick()
        compose.onNodeWithTag(ReportTags.TAB_TREND).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(ReportTags.TREND_CHART), 5_000)
        checkScreen("Andamento")
        compose.onNodeWithTag(ReportTags.TAB_MONTHS).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(ReportTags.MONTHS_CHART), 5_000)
        // The 12 bars of Mesi are about 27 dp wide on a phone (a slot of the chart): too many for 48 dp each.
        // The drag along the chart (MonthsTab) chooses a bar without a precise tap.
        checkScreen("Mesi") { it.startsWith("report_month_bar_") }
    }

    @Test
    fun settings() {
        compose.onNodeWithTag("tab_settings").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(SettingsTags.BUDGET), 5_000)
        checkScreen("Impostazioni")
    }

    @Test
    fun newExpense() {
        compose.onNodeWithTag(HomeTags.ADD_EXPENSE).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(ExpenseEditorTags.SAVE), 5_000)
        checkScreen("Nuova spesa")
    }

    @Test
    fun deleteExpenses() {
        compose.onNodeWithTag("tab_settings").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(SettingsTags.DELETE_EXPENSES), 5_000)
        compose.onNodeWithTag(SettingsTags.DELETE_EXPENSES).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(DeleteExpensesTags.ALL), 5_000)
        checkScreen("Elimina spese")
    }
}
