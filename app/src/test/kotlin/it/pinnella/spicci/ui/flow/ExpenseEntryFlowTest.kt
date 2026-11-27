package it.pinnella.spicci.ui.flow

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.semantics.SemanticsProperties
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.inMemoryDatabase
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.domain.money.KeypadKey
import it.pinnella.spicci.ui.category.NewCategoryTags
import it.pinnella.spicci.ui.components.keypadTag
import it.pinnella.spicci.ui.expense.NewExpenseTags
import it.pinnella.spicci.ui.home.HomeTags
import it.pinnella.spicci.ui.navigation.AppScaffold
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

/** Acceptance criteria 2 and 3 on the real screens, real ViewModels and an in-memory Room database. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
// Espresso 3.5 (brought in by ui-test-junit4) calls InputManager.getInstance(), gone in API 37:
// Compose UI tests run on API 35, the fallback foreseen in docs/PIANO-TECNICO.md.
// Screen size of the mockups (390 x 844 dp).
@Config(sdk = [35], qualifiers = "w390dp-h844dp-port")
class ExpenseEntryFlowTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var container: AppContainer
    private val today = LocalDate.of(2026, 11, 15)

    @Before
    fun setUp() {
        val clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneId.of("Europe/Rome"))
        container = AppContainer(inMemoryDatabase(), clock)
    }

    @After
    fun tearDown() {
        container.database.close()
    }

    private fun launchApp() {
        compose.setContent { SpicciTheme { AppScaffold(container) } }
    }

    private fun typeAmount(keys: String) {
        keys.forEach { char ->
            val key = if (char == ',') KeypadKey.Comma else KeypadKey.Digit(char.digitToInt())
            compose.onNodeWithTag(keypadTag(key)).performClick()
        }
    }

    private fun waitForTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), 5_000)
    private fun waitForText(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), 5_000)

    private fun savedExpenses() = runBlocking { container.expenseRepository.observeMonth(YearMonth.from(today)).first() }

    @Test
    fun twoTapsAfterTheAmount() {
        val id = runBlocking {
            (container.categoryRepository.create("Alimentari", 4, "cart") as CreateCategoryResult.Created).id
        }
        launchApp()
        compose.onNodeWithTag(HomeTags.ADD_EXPENSE).performClick()
        waitForTag(NewExpenseTags.category(id))
        typeAmount("18,3")

        // The two taps: category and Save.
        compose.onNodeWithTag(NewExpenseTags.category(id)).performClick()
        compose.onNodeWithTag(NewExpenseTags.SAVE).performClick()

        waitForTag(HomeTags.LIST)
        val saved = savedExpenses().single()
        assertEquals(1830L, saved.amountCents)
        assertEquals(today, saved.date)
        assertEquals(id, saved.categoryId)
        // Day total and expense row.
        compose.onAllNodesWithText("18,30 €").assertCountEquals(2)
        compose.onNodeWithTag(HomeTags.dayTotal(today), useUnmergedTree = true).assertTextEquals("18,30 €")
        compose.onNodeWithText("Alimentari").assertIsDisplayed()
        compose.onNodeWithText("Oggi · dom 15 nov").assertIsDisplayed()
    }

    @Test
    fun firstLaunchCreatesACategoryWithoutLeavingTheEntry() {
        launchApp()
        waitForTag(HomeTags.EMPTY)
        compose.onNodeWithText("Ancora nessuna spesa a novembre").assertIsDisplayed()

        compose.onNodeWithTag(HomeTags.ADD_EXPENSE).performClick()
        waitForTag(NewExpenseTags.NEW_CATEGORY)
        typeAmount("18,3")
        compose.onNodeWithTag(NewExpenseTags.NEW_CATEGORY).performClick()

        waitForTag(NewCategoryTags.NAME)
        compose.onNodeWithTag(NewCategoryTags.NAME).performTextInput("Alimentari")
        compose.onNodeWithTag(NewCategoryTags.color(4)).performClick()
        compose.onNodeWithTag(NewCategoryTags.CREATE).performClick()

        // Back in New expense: the draft is intact and the new category is selected.
        // Wait for New category to be gone (its name field also shows "Alimentari").
        compose.waitUntilDoesNotExist(hasTestTag(NewCategoryTags.NAME), 5_000)
        waitForTag(NewExpenseTags.AMOUNT)
        compose.waitUntilAtLeastOneExists(hasTestTag(NewExpenseTags.category(1)), 5_000)
        compose.onNodeWithTag(NewExpenseTags.AMOUNT)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Text, listOf(androidx.compose.ui.text.AnnotatedString("18,3 €"))))
        val categoryId = runBlocking { container.categoryRepository.observeActive().first().single().id }
        compose.onNodeWithTag(NewExpenseTags.category(categoryId)).assertIsSelected()

        compose.onNodeWithTag(NewExpenseTags.SAVE).performClick()

        waitForTag(HomeTags.LIST)
        val saved = savedExpenses().single()
        assertEquals(1830L, saved.amountCents)
        assertEquals(categoryId, saved.categoryId)
        val category = runBlocking { container.categoryRepository.observeAll().first().single() }
        assertEquals(4, category.colorIndex)
        // Day total and expense row.
        compose.onAllNodesWithText("18,30 €").assertCountEquals(2)
        compose.onNodeWithTag(HomeTags.dayTotal(today), useUnmergedTree = true).assertTextEquals("18,30 €")
    }

    @Test
    fun saveWithoutAmountOrCategoryExplainsWhatIsMissing() {
        val id = runBlocking {
            (container.categoryRepository.create("Casa", 0, "home") as CreateCategoryResult.Created).id
        }
        launchApp()
        compose.onNodeWithTag(HomeTags.ADD_EXPENSE).performClick()
        waitForTag(NewExpenseTags.SAVE)

        compose.onNodeWithTag(NewExpenseTags.SAVE).performClick()
        compose.onNodeWithText("Scrivi un importo maggiore di zero.").assertIsDisplayed()

        typeAmount("0")
        compose.onNodeWithTag(NewExpenseTags.SAVE).performClick()
        compose.onNodeWithText("Scrivi un importo maggiore di zero.").assertIsDisplayed()

        typeAmount("5")
        compose.onNodeWithText("Scegli una categoria.").assertIsDisplayed()

        compose.onNodeWithTag(NewExpenseTags.category(id)).performClick()
        compose.onNodeWithTag(NewExpenseTags.SAVE).performClick()
        waitForTag(HomeTags.LIST)
        assertEquals(listOf(500L), savedExpenses().map { it.amountCents })
    }

    @Test
    fun duplicateCategoryNameIsExplained() {
        runBlocking { container.categoryRepository.create("Casa", 0, "home") }
        launchApp()
        compose.onNodeWithTag(HomeTags.ADD_EXPENSE).performClick()
        waitForTag(NewExpenseTags.NEW_CATEGORY)
        compose.onNodeWithTag(NewExpenseTags.NEW_CATEGORY).performClick()
        waitForTag(NewCategoryTags.NAME)
        compose.onNodeWithTag(NewCategoryTags.NAME).performTextInput(" casa ")
        compose.onNodeWithTag(NewCategoryTags.CREATE).performClick()

        waitForText("Hai già una categoria con questo nome. Scegline un altro.")
        assertEquals(1, runBlocking { container.categoryRepository.count() })
    }

    @Test
    fun closingNewExpenseSavesNothing() {
        launchApp()
        compose.onNodeWithTag(HomeTags.ADD_EXPENSE).performClick()
        waitForTag(NewExpenseTags.SAVE)
        typeAmount("12")
        compose.onNodeWithTag("close").performClick()
        waitForTag(HomeTags.EMPTY)
        assertEquals(0, savedExpenses().size)

        // Reopened: a fresh, empty draft.
        compose.onNodeWithTag(HomeTags.ADD_EXPENSE).performClick()
        waitForTag(NewExpenseTags.AMOUNT)
        compose.onNodeWithTag(NewExpenseTags.AMOUNT).assertTextEquals("0 €")
    }

    @Test
    fun newExpenseReopensEmptyAfterSaving() {
        val id = runBlocking {
            (container.categoryRepository.create("Casa", 0, "home") as CreateCategoryResult.Created).id
        }
        launchApp()
        compose.onNodeWithTag(HomeTags.ADD_EXPENSE).performClick()
        waitForTag(NewExpenseTags.category(id))
        typeAmount("7")
        compose.onNodeWithTag(NewExpenseTags.category(id)).performClick()
        compose.onNodeWithTag(NewExpenseTags.SAVE).performClick()
        waitForTag(HomeTags.LIST)

        compose.onNodeWithTag(HomeTags.ADD_EXPENSE).performClick()
        waitForTag(NewExpenseTags.category(id))
        compose.onNodeWithTag(NewExpenseTags.AMOUNT).assertTextEquals("0 €")
        compose.onNodeWithTag(NewExpenseTags.category(id)).assertIsNotSelected()
        compose.onNodeWithText("Oggi").assertIsDisplayed()
        assertEquals(1, savedExpenses().size)
    }
}
