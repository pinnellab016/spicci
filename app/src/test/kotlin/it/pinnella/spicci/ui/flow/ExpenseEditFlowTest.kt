package it.pinnella.spicci.ui.flow

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.testContainer
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.repo.CreateSubcategoryResult
import it.pinnella.spicci.domain.money.KeypadKey
import it.pinnella.spicci.domain.money.NO_BREAK_SPACE
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.ui.category.NewCategoryTags
import it.pinnella.spicci.ui.components.ChipTags
import it.pinnella.spicci.ui.components.keypadTag
import it.pinnella.spicci.ui.expense.ExpenseEditorTags
import it.pinnella.spicci.ui.expense.UNDO_WINDOW_MILLIS
import it.pinnella.spicci.ui.expense.UndoTags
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** F2, F3 and F19 on the real screens, real ViewModels and an in-memory Room database. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
// Screen size of the mockups (390 x 844 dp).
@Config(qualifiers = "w390dp-h844dp-port")
class ExpenseEditFlowTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var container: AppContainer
    private val today = LocalDate.of(2026, 11, 15)
    private var food = 0L
    private var fun_ = 0L
    private var market = 0L
    private var card = 0L

    @Before
    fun setUp() {
        val clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneId.of("Europe/Rome"))
        container = testContainer(clock)
        runBlocking {
            val categories = container.categoryRepository
            food = (categories.create("Alimentari", 4, "cart") as CreateCategoryResult.Created).id
            fun_ = (categories.create("Svago", 9, "star") as CreateCategoryResult.Created).id
            market = (categories.createSubcategory(food, "Supermercato") as CreateSubcategoryResult.Created).id
            card = container.paymentMethodRepository.observeAll().first().first { it.name == "Carta" }.id
        }
    }

    @After
    fun tearDown() {
        container.database.close()
    }

    private fun launchApp() {
        compose.setContent { SpicciTheme { AppScaffold(container) } }
    }

    private fun stored(cents: Long, date: LocalDate = today, createdAt: Long = 1): Long = runBlocking {
        container.expenseRepository.add(
            ExpenseDraft(cents, date, food, subcategoryId = market, paymentMethodId = card, note = "pane"),
            today,
            createdAt,
        )
    }

    private fun typeAmount(keys: String) = keys.forEach { char ->
        val key = if (char == ',') KeypadKey.Comma else KeypadKey.Digit(char.digitToInt())
        compose.onNodeWithTag(keypadTag(key)).performClick()
    }

    private fun waitForTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), 5_000)

    private fun month() = runBlocking { container.expenseRepository.observeMonth(YearMonth.from(today)).first() }

    @Test
    fun homeRowShowsSubcategoryAndMethod() {
        stored(1830)
        launchApp()
        waitForTag(HomeTags.LIST)
        compose.onNodeWithText("Supermercato · Carta").assertIsDisplayed()
    }

    @Test
    fun newExpenseWithSubcategoryMethodAndNote() {
        launchApp()
        compose.onNodeWithTag(HomeTags.ADD_EXPENSE).performClick()
        waitForTag(ExpenseEditorTags.category(food))
        typeAmount("12")
        compose.onNodeWithTag(ExpenseEditorTags.category(food)).performClick()
        waitForTag(ExpenseEditorTags.subcategory(market))
        compose.onNodeWithTag(ExpenseEditorTags.subcategory(market)).performClick()
        compose.onNodeWithTag(ExpenseEditorTags.METHOD_CHIP).performClick()
        waitForTag(ExpenseEditorTags.method(card))
        compose.onNodeWithTag(ExpenseEditorTags.method(card)).performClick()
        compose.onNodeWithTag(ExpenseEditorTags.NOTE).performTextInput("frutta")
        compose.onNodeWithTag(ExpenseEditorTags.SAVE).performClick()

        waitForTag(HomeTags.LIST)
        val saved = month().single()
        assertEquals(1200L, saved.amountCents)
        assertEquals(market, saved.subcategoryId)
        assertEquals(card, saved.paymentMethodId)
        assertEquals("frutta", saved.note)
    }

    @Test
    fun subcategoryAddedFromNewExpense() {
        launchApp()
        compose.onNodeWithTag(HomeTags.ADD_EXPENSE).performClick()
        waitForTag(ExpenseEditorTags.category(fun_))
        typeAmount("9")
        compose.onNodeWithTag(ExpenseEditorTags.category(fun_)).performClick()
        waitForTag(ExpenseEditorTags.ADD_SUBCATEGORY)
        compose.onNodeWithTag(ExpenseEditorTags.ADD_SUBCATEGORY).performClick()
        waitForTag(ChipTags.NAME_FIELD)
        compose.onNodeWithTag(ChipTags.NAME_FIELD).performTextInput("Cinema")
        compose.onNodeWithTag(ChipTags.NAME_CONFIRM).performClick()

        compose.waitUntilDoesNotExist(hasTestTag(ChipTags.NAME_FIELD), 5_000)
        compose.waitUntilAtLeastOneExists(hasText("Cinema"), 5_000)
        compose.onNodeWithTag(ExpenseEditorTags.SAVE).performClick()
        waitForTag(HomeTags.LIST)
        val cinema = runBlocking { container.categoryRepository.observeAllSubcategories().first() }
            .single { it.name == "Cinema" }
        assertEquals(fun_, cinema.categoryId)
        assertEquals(cinema.id, month().single().subcategoryId)
    }

    @Test
    fun newCategoryWithSubcategories() {
        launchApp()
        compose.onNodeWithTag(HomeTags.ADD_EXPENSE).performClick()
        waitForTag(ExpenseEditorTags.NEW_CATEGORY)
        compose.onNodeWithTag(ExpenseEditorTags.NEW_CATEGORY).performClick()
        waitForTag(NewCategoryTags.NAME)
        compose.onNodeWithTag(NewCategoryTags.NAME).performTextInput("Animali")

        compose.onNodeWithTag(NewCategoryTags.ADD_SUBCATEGORY).performClick()
        waitForTag(ChipTags.NAME_FIELD)
        compose.onNodeWithTag(ChipTags.NAME_FIELD).performTextInput("Veterinario")
        compose.onNodeWithTag(ChipTags.NAME_CONFIRM).performClick()
        compose.waitUntilDoesNotExist(hasTestTag(ChipTags.NAME_FIELD), 5_000)
        waitForTag(NewCategoryTags.subcategory(0))

        // The same name again is refused, the dialog explains why.
        compose.onNodeWithTag(NewCategoryTags.ADD_SUBCATEGORY).performClick()
        waitForTag(ChipTags.NAME_FIELD)
        compose.onNodeWithTag(ChipTags.NAME_FIELD).performTextInput(" veterinario")
        compose.onNodeWithTag(ChipTags.NAME_CONFIRM).performClick()
        compose.waitUntilAtLeastOneExists(
            hasText("Questa categoria ha già una sottocategoria con questo nome."),
            5_000,
        )
        compose.onNodeWithText("Annulla").performClick()
        compose.waitUntilDoesNotExist(hasTestTag(ChipTags.NAME_FIELD), 5_000)

        compose.onNodeWithTag(NewCategoryTags.CREATE).performClick()
        compose.waitUntilDoesNotExist(hasTestTag(NewCategoryTags.NAME), 5_000)
        val animals = runBlocking { container.categoryRepository.observeAll().first() }.single { it.name == "Animali" }
        val subs = runBlocking { container.categoryRepository.observeAllSubcategories().first() }
            .filter { it.categoryId == animals.id }
        assertEquals(listOf("Veterinario"), subs.map { it.name })
        // Back in New expense: the new category is selected and its subcategory offered.
        waitForTag(ExpenseEditorTags.subcategory(subs.single().id))
        compose.onNodeWithTag(ExpenseEditorTags.category(animals.id)).assertIsSelected()
    }

    @Test
    fun editFromTheHomeRow() {
        val id = stored(1830, createdAt = 77)
        launchApp()
        waitForTag(HomeTags.expense(id))
        compose.onNodeWithTag(HomeTags.expense(id)).performClick()

        waitForTag(ExpenseEditorTags.DELETE)
        compose.onNodeWithText("Modifica spesa").assertIsDisplayed()
        compose.onNodeWithText("Salva modifiche").assertIsDisplayed()
        compose.onNodeWithTag(ExpenseEditorTags.AMOUNT).assertTextEquals("18,30${NO_BREAK_SPACE}€")
        compose.onNodeWithTag(ExpenseEditorTags.category(food)).assertIsSelected()
        compose.onNodeWithTag(ExpenseEditorTags.subcategory(market)).assertIsSelected()

        // 18,30 -> 18,3 -> 18,35, and another category.
        compose.onNodeWithTag(keypadTag(KeypadKey.Backspace)).performClick()
        typeAmount("5")
        compose.onNodeWithTag(ExpenseEditorTags.category(fun_)).performClick()
        compose.onNodeWithTag(ExpenseEditorTags.SAVE).performClick()

        waitForTag(HomeTags.LIST)
        val saved = month().single()
        assertEquals(id, saved.id)
        assertEquals(77L, saved.createdAt)
        assertEquals(1835L, saved.amountCents)
        assertEquals(fun_, saved.categoryId)
        // The subcategory belonged to Alimentari: it was cleared with the category change.
        assertNull(saved.subcategoryId)
        // Spent of the month (no budget yet), day total and row.
        compose.onAllNodesWithText("18,35${NO_BREAK_SPACE}€", useUnmergedTree = true).assertCountEquals(3)
    }

    @Test
    fun editTypingANewAmountReplacesTheOldOne() {
        val id = stored(1830)
        launchApp()
        waitForTag(HomeTags.expense(id))
        compose.onNodeWithTag(HomeTags.expense(id)).performClick()
        waitForTag(ExpenseEditorTags.DELETE)
        compose.onNodeWithTag(ExpenseEditorTags.AMOUNT).assertTextEquals("18,30${NO_BREAK_SPACE}€")

        typeAmount("20")
        compose.onNodeWithTag(ExpenseEditorTags.AMOUNT).assertTextEquals("20${NO_BREAK_SPACE}€")
        compose.onNodeWithTag(ExpenseEditorTags.SAVE).performClick()

        waitForTag(HomeTags.LIST)
        assertEquals(2000L, month().single().amountCents)
    }

    @Test
    fun deleteThenUndoPutsTheExpenseBack() {
        val id = stored(1830, createdAt = 77)
        val before = runBlocking { container.expenseRepository.get(id) }
        launchApp()
        waitForTag(HomeTags.expense(id))
        compose.onNodeWithTag(HomeTags.expense(id)).performClick()
        waitForTag(ExpenseEditorTags.DELETE)
        compose.onNodeWithTag(ExpenseEditorTags.DELETE).performClick()

        // Back on the Home at once, with the snackbar.
        waitForTag(UndoTags.SNACKBAR)
        compose.onNodeWithText("Spesa eliminata").assertIsDisplayed()
        waitForTag(HomeTags.EMPTY)
        assertEquals(0, month().size)

        compose.onNodeWithTag(UndoTags.UNDO).performClick()
        waitForTag(HomeTags.expense(id))
        assertEquals(before, runBlocking { container.expenseRepository.get(id) })
        compose.waitUntilDoesNotExist(hasTestTag(UndoTags.SNACKBAR), 5_000)
    }

    @Test
    fun withoutUndoTheDeletionStaysAfterTenSeconds() {
        val id = stored(1830)
        launchApp()
        waitForTag(HomeTags.expense(id))
        compose.onNodeWithTag(HomeTags.expense(id)).performClick()
        waitForTag(ExpenseEditorTags.DELETE)
        compose.onNodeWithTag(ExpenseEditorTags.DELETE).performClick()
        waitForTag(UndoTags.SNACKBAR)

        compose.mainClock.advanceTimeBy(UNDO_WINDOW_MILLIS + 1_000)
        compose.waitUntilDoesNotExist(hasTestTag(UndoTags.SNACKBAR), 5_000)
        assertNull(container.recentlyDeleted.entry.value)
        assertEquals(0, month().size)
    }

    @Test
    fun undoStillWorksAfterOpeningNewExpense() {
        val id = stored(1830, createdAt = 1)
        launchApp()
        waitForTag(HomeTags.expense(id))
        compose.onNodeWithTag(HomeTags.expense(id)).performClick()
        waitForTag(ExpenseEditorTags.DELETE)
        compose.onNodeWithTag(ExpenseEditorTags.DELETE).performClick()
        waitForTag(UndoTags.SNACKBAR)

        // A new expense in the meantime: the snackbar steps aside on the full-screen page.
        compose.onNodeWithTag(HomeTags.ADD_EXPENSE).performClick()
        waitForTag(ExpenseEditorTags.SAVE)
        compose.onNodeWithTag(UndoTags.SNACKBAR).assertDoesNotExist()
        typeAmount("5")
        compose.onNodeWithTag(ExpenseEditorTags.category(fun_)).performClick()
        compose.onNodeWithTag(ExpenseEditorTags.SAVE).performClick()

        // Back on the Home within the window: Annulla is offered again and works.
        waitForTag(UndoTags.SNACKBAR)
        compose.onNodeWithTag(UndoTags.UNDO).performClick()
        waitForTag(HomeTags.expense(id))
        assertEquals(2, month().size)
    }

    @Test
    fun duplicateOpensACopyDatedToday() {
        val id = stored(4500, date = today.minusDays(10), createdAt = 1)
        launchApp()
        waitForTag(HomeTags.expense(id))
        compose.onNodeWithTag(HomeTags.expense(id)).performClick()
        waitForTag(ExpenseEditorTags.DUPLICATE)
        compose.onNodeWithTag(ExpenseEditorTags.DUPLICATE).performClick()

        // New expense, filled in, with today's date.
        compose.waitUntilDoesNotExist(hasTestTag(ExpenseEditorTags.DELETE), 5_000)
        compose.onNodeWithText("Nuova spesa").assertIsDisplayed()
        compose.waitUntilAtLeastOneExists(hasText("45,00${NO_BREAK_SPACE}€"), 5_000)
        compose.onNodeWithTag(ExpenseEditorTags.DATE_CHIP).assertIsDisplayed()
        compose.onNodeWithText("Oggi").assertIsDisplayed()
        compose.onNodeWithTag(ExpenseEditorTags.category(food)).assertIsSelected()

        // Change it before saving.
        compose.onNodeWithTag(keypadTag(KeypadKey.Backspace)).performClick()
        compose.onNodeWithTag(keypadTag(KeypadKey.Backspace)).performClick()
        typeAmount("5")
        compose.onNodeWithTag(ExpenseEditorTags.SAVE).performClick()

        waitForTag(HomeTags.LIST)
        val all = month().sortedBy { it.id }
        assertEquals(2, all.size)
        assertEquals(today.minusDays(10), all[0].date)
        assertEquals(4500L, all[0].amountCents)
        assertEquals(today, all[1].date)
        assertEquals(4550L, all[1].amountCents)
        assertEquals(market, all[1].subcategoryId)
        assertEquals(card, all[1].paymentMethodId)
        assertEquals("pane", all[1].note)
    }
}
