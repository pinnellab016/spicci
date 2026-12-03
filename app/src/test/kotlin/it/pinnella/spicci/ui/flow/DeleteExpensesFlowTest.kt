package it.pinnella.spicci.ui.flow

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.testContainer
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.ui.deletion.DeleteExpensesTags
import it.pinnella.spicci.ui.home.HomeTags
import it.pinnella.spicci.ui.navigation.AppScaffold
import it.pinnella.spicci.ui.report.CategoryExpensesTags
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** F21 on the real screens: Settings -> Elimina spese -> confirmation -> deletion. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-port")
class DeleteExpensesFlowTest {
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
            val category = (container.categoryRepository.create("Alimentari", 4, "cart") as CreateCategoryResult.Created).id
            var created = 0L
            listOf(today, today.minusDays(1), LocalDate.of(2026, 10, 3), LocalDate.of(2025, 5, 9))
                .forEach { container.expenseRepository.add(ExpenseDraft(1_000, it, category), today, ++created) }
        }
        compose.setContent { SpicciTheme { AppScaffold(container) } }
        compose.waitUntilAtLeastOneExists(hasTestTag("tab_settings"), 5_000)
        compose.onNodeWithTag("tab_settings").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(SettingsTags.DELETE_EXPENSES), 5_000)
        compose.onNodeWithTag(SettingsTags.DELETE_EXPENSES).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(DeleteExpensesTags.ALL), 5_000)
    }

    private fun expenseCount() = runBlocking { container.database.backupDao().expenses().size }

    private fun waitForTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), 5_000)

    @Test
    fun yearsAreListedAndOnlyTheNewestIsOpen() {
        compose.onNodeWithTag(DeleteExpensesTags.yearToggle(2026)).assertTextContains("3 spese", substring = true)
        compose.onNodeWithTag(DeleteExpensesTags.yearToggle(2025)).assertTextContains("1 spesa", substring = true)
        compose.onNodeWithTag(DeleteExpensesTags.ALL).assertTextContains("4 spese", substring = true)
        // 2026 is open: its months show, with their counts. 2025 is closed: its month does not.
        compose.onNodeWithTag(DeleteExpensesTags.month(YearMonth.of(2026, 11))).assertTextContains("2 spese", substring = true)
        compose.onNodeWithTag(DeleteExpensesTags.month(YearMonth.of(2026, 10))).assertTextContains("1 spesa", substring = true)
        compose.onAllNodesWithTag(DeleteExpensesTags.month(YearMonth.of(2025, 5))).assertCountEquals(0)
    }

    @Test
    fun aYearOpensAndClosesToShowItsMonths() {
        compose.onNodeWithTag(DeleteExpensesTags.yearToggle(2025)).performClick()
        waitForTag(DeleteExpensesTags.month(YearMonth.of(2025, 5)))
        compose.onNodeWithTag(DeleteExpensesTags.yearToggle(2026)).performClick()
        compose.waitForIdle()
        compose.onAllNodesWithTag(DeleteExpensesTags.month(YearMonth.of(2026, 11))).assertCountEquals(0)
        compose.onNodeWithTag(DeleteExpensesTags.month(YearMonth.of(2025, 5))).performClick()
        waitForTag(DeleteExpensesTags.CONFIRM)
        compose.onNodeWithTag(DeleteExpensesTags.CONFIRM_DELETE).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Eliminata 1 spesa.", substring = true), 5_000)
        assertEquals(3, expenseCount())
    }

    @Test
    fun cancellingTheConfirmationDeletesNothing() {
        compose.onNodeWithTag(DeleteExpensesTags.month(YearMonth.of(2026, 11))).performClick()
        waitForTag(DeleteExpensesTags.CONFIRM)
        compose.onNodeWithTag(DeleteExpensesTags.CONFIRM_CANCEL).performClick()
        compose.waitForIdle()
        assertEquals(4, expenseCount())
        compose.onAllNodesWithTag(DeleteExpensesTags.CONFIRM).assertCountEquals(0)
    }

    @Test
    fun deletingAMonthKeepsTheRest() {
        compose.onNodeWithTag(DeleteExpensesTags.month(YearMonth.of(2026, 11))).performClick()
        waitForTag(DeleteExpensesTags.CONFIRM)
        compose.onNodeWithTag(DeleteExpensesTags.CONFIRM_DELETE).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Eliminate 2 spese.", substring = true), 5_000)
        assertEquals(2, expenseCount())
        compose.onAllNodesWithTag(DeleteExpensesTags.month(YearMonth.of(2026, 11))).assertCountEquals(0)
    }

    @Test
    fun deletingAYearKeepsTheOtherYear() {
        compose.onNodeWithTag(DeleteExpensesTags.year(2026)).performClick()
        waitForTag(DeleteExpensesTags.CONFIRM)
        compose.onNodeWithTag(DeleteExpensesTags.CONFIRM_DELETE).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Eliminate 3 spese.", substring = true), 5_000)
        assertEquals(1, expenseCount())
    }

    @Test
    fun theWholeArchiveWantsTheWordTyped() {
        compose.onNodeWithTag(DeleteExpensesTags.ALL).performClick()
        waitForTag(DeleteExpensesTags.CONFIRM)
        compose.onNodeWithTag(DeleteExpensesTags.CONFIRM_DELETE).assertIsNotEnabled()
        compose.onNodeWithTag(DeleteExpensesTags.CONFIRM_WORD).performTextInput("ELIMIN")
        compose.onNodeWithTag(DeleteExpensesTags.CONFIRM_DELETE).assertIsNotEnabled()
        compose.onNodeWithTag(DeleteExpensesTags.CONFIRM_WORD).performTextInput("A")
        compose.onNodeWithTag(DeleteExpensesTags.CONFIRM_DELETE).assertIsEnabled()
        compose.onNodeWithTag(DeleteExpensesTags.CONFIRM_DELETE).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Eliminate 4 spese.", substring = true), 5_000)
        assertEquals(0, expenseCount())
        waitForTag(DeleteExpensesTags.EMPTY)
    }

    @Test
    fun theExpenseWaitingForUndoDoesNotComeBackAfterADeletion() {
        runBlocking {
            val id = container.database.backupDao().expenses().first().id
            container.recentlyDeleted.remember(container.expenseRepository.delete(id)!!, container.clock.millis())
        }
        compose.onNodeWithTag(DeleteExpensesTags.ALL).performClick()
        waitForTag(DeleteExpensesTags.CONFIRM)
        compose.onNodeWithTag(DeleteExpensesTags.CONFIRM_WORD).performTextInput("ELIMINA")
        compose.onNodeWithTag(DeleteExpensesTags.CONFIRM_DELETE).performClick()
        waitForTag(DeleteExpensesTags.EMPTY)
        assertEquals(null, container.recentlyDeleted.entry.value)
    }
}

/** F20: the note of an expense has a line of its own on the Home and in Spese di categoria. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-port")
class NoteOnRowsTest {
    @get:Rule(order = 0)
    val closeDatabase = object : ExternalResource() {
        override fun after() = container.database.close()
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private lateinit var container: AppContainer
    private val today = LocalDate.of(2026, 11, 15)
    private var withNote = 0L
    private var withoutNote = 0L
    private var category = 0L

    @Before
    fun setUp() {
        val clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneId.of("Europe/Rome"))
        container = testContainer(clock)
        runBlocking {
            category = (container.categoryRepository.create("Alimentari", 4, "cart", listOf("Mercato")) as CreateCategoryResult.Created).id
            val sub = container.categoryRepository.observeAllSubcategories().first().single().id
            val card = container.paymentMethodRepository.observeAll().first().first { it.name == "Carta" }.id
            withNote = container.expenseRepository.add(ExpenseDraft(1_830, today, category, sub, card, "Spesa del sabato"), today, 1L)
            withoutNote = container.expenseRepository.add(ExpenseDraft(500, today, category), today, 2L)
        }
        compose.setContent { SpicciTheme { AppScaffold(container) } }
    }

    @Test
    fun homeShowsTheNoteBesideSubcategoryAndMethodAndOnlyWhenThereIsOne() {
        compose.waitUntilAtLeastOneExists(hasTestTag(HomeTags.expense(withNote)), 5_000)
        compose.onNodeWithTag(HomeTags.note(withNote), useUnmergedTree = true).assertTextContains("Spesa del sabato")
        // The second line still has subcategory and method: the note does not replace them.
        compose.onNodeWithTag(HomeTags.expense(withNote)).assertTextContains("Mercato", substring = true)
        compose.onAllNodesWithTag(HomeTags.note(withoutNote), useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun theCategoryPageShowsTheNoteToo() {
        compose.waitUntilAtLeastOneExists(hasTestTag("tab_report"), 5_000)
        compose.onNodeWithTag("tab_report").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(ReportTags.category(category)), 5_000)
        compose.onNodeWithTag(ReportTags.category(category)).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag(CategoryExpensesTags.expense(withNote)), 5_000)
        compose.onNodeWithTag(CategoryExpensesTags.note(withNote), useUnmergedTree = true).assertTextContains("Spesa del sabato")
        compose.onAllNodesWithTag(CategoryExpensesTags.note(withoutNote), useUnmergedTree = true).assertCountEquals(0)
    }
}
