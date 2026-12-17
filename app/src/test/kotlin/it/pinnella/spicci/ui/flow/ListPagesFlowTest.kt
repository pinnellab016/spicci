package it.pinnella.spicci.ui.flow

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.DefaultPaymentMethods
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.testContainer
import it.pinnella.spicci.domain.calc.defaultPaymentMethodId
import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.model.PaymentMethodType
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.ui.category.CategoriesTags
import it.pinnella.spicci.ui.category.NewCategoryTags
import it.pinnella.spicci.ui.components.ManagedListTags
import it.pinnella.spicci.ui.expense.ExpenseEditorTags
import it.pinnella.spicci.ui.expense.UndoTags
import it.pinnella.spicci.ui.home.HomeTags
import it.pinnella.spicci.ui.navigation.AppScaffold
import it.pinnella.spicci.ui.payment.PaymentMethodsTags
import it.pinnella.spicci.ui.settings.SettingsTags
import it.pinnella.spicci.ui.theme.SpicciTheme
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** M5 on the real screens: long press on the Home, Settings, Categorie, Edit category, Payment methods. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-port")
class ListPagesFlowTest {
    // Outer rule: the database closes only after the compose rule has disposed the screens, so no
    // flow of a still-open page reads a closed database.
    @get:Rule(order = 0)
    val closeDatabase = object : ExternalResource() {
        override fun after() = container.database.close()
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private lateinit var container: AppContainer
    private val today = LocalDate.of(2026, 11, 15)
    private var food = 0L
    private var home = 0L
    private var health = 0L

    @Before
    fun setUp() {
        val clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneId.of("Europe/Rome"))
        container = testContainer(clock)
        runBlocking {
            val categories = container.categoryRepository
            food = (categories.create("Alimentari", 4, "cart", listOf("Mercato", "Supermercato")) as CreateCategoryResult.Created).id
            home = (categories.create("Casa", 8, "home") as CreateCategoryResult.Created).id
            health = (categories.create("Salute", 5, "heart") as CreateCategoryResult.Created).id
        }
    }

    private fun launchApp() {
        compose.setContent { SpicciTheme { AppScaffold(container) } }
    }

    private fun waitForTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), 5_000)

    private fun waitForText(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), 5_000)

    private fun stored(cents: Long, categoryId: Long = food, methodId: Long? = null, createdAt: Long = 1): Long = runBlocking {
        container.expenseRepository.add(
            ExpenseDraft(cents, today.minusDays(3), categoryId, paymentMethodId = methodId, note = "pane"),
            today,
            createdAt,
        )
    }

    private fun expenses() = runBlocking { container.database.backupDao().expenses() }

    private fun activeCategoryIds() = runBlocking {
        container.categoryRepository.observeAll().first().filter { !it.archived }.map { it.id }
    }

    private fun methods() = runBlocking { container.paymentMethodRepository.observeAll().first() }

    private fun waitUntil(condition: () -> Boolean) = compose.waitUntil(5_000) { condition() }

    private fun openSettingsPage(rowTag: String) {
        compose.onNodeWithTag("tab_settings").performClick()
        waitForTag(rowTag)
        compose.onNodeWithTag(rowTag).performClick()
    }

    // --- Long press on a Home row (docs/SPEC.md, "Tocco lungo su una spesa") ---

    @Test
    fun longPressDeleteRemovesAtOnceAndAnnullaPutsItBack() {
        val id = stored(1_830)
        val before = expenses().single()
        launchApp()
        waitForTag(HomeTags.expense(id))
        compose.onNodeWithTag(HomeTags.expense(id)).performTouchInput { longClick() }
        waitForTag(HomeTags.MENU_DELETE)
        compose.onNodeWithTag(HomeTags.MENU_DELETE).performClick()

        waitForTag(UndoTags.SNACKBAR)
        assertTrue(expenses().isEmpty())
        compose.onNodeWithTag(UndoTags.UNDO).performClick()
        waitUntil { expenses().isNotEmpty() }
        assertEquals(before, expenses().single())
    }

    @Test
    fun longPressDuplicateOpensACopyDatedToday() {
        val id = stored(1_830)
        launchApp()
        waitForTag(HomeTags.expense(id))
        compose.onNodeWithTag(HomeTags.expense(id)).performTouchInput { longClick() }
        waitForTag(HomeTags.MENU_DUPLICATE)
        compose.onNodeWithTag(HomeTags.MENU_DUPLICATE).performClick()

        waitForText("Nuova spesa")
        compose.waitUntilAtLeastOneExists(hasTestTag(ExpenseEditorTags.SAVE), 5_000)
        waitUntil { compose.onAllNodesWithText("18,30", substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(ExpenseEditorTags.SAVE).performClick()
        waitForTag(HomeTags.LIST)
        waitUntil { expenses().size == 2 }
        val copy = expenses().first { it.id != id }
        assertEquals(1_830L, copy.amountCents)
        assertEquals(today.toEpochDay(), copy.dateEpochDay)
        assertEquals("pane", copy.note)
    }

    @Test
    fun aNormalTapStillOpensEdit() {
        val id = stored(1_830)
        launchApp()
        waitForTag(HomeTags.expense(id))
        compose.onNodeWithTag(HomeTags.expense(id)).performClick()
        waitForText("Modifica spesa")
        compose.onNodeWithTag(HomeTags.MENU_DELETE).assertDoesNotExist()
    }

    @Test
    fun theRowOffersDuplicaAndEliminaAsAccessibilityActions() {
        val id = stored(1_830)
        launchApp()
        waitForTag(HomeTags.expense(id))
        compose.onNodeWithTag(HomeTags.expense(id)).performCustomAccessibilityActionWithLabel("Elimina spesa")
        waitForTag(UndoTags.SNACKBAR)
        assertTrue(expenses().isEmpty())
        compose.onNodeWithTag(UndoTags.UNDO).performClick()
        waitUntil { expenses().isNotEmpty() }

        waitForTag(HomeTags.expense(id))
        compose.onNodeWithTag(HomeTags.expense(id)).performCustomAccessibilityActionWithLabel("Duplica spesa")
        waitForText("Nuova spesa")
    }

    // --- Settings ---

    @Test
    fun settingsShowCountsMethodsAndVersion() {
        runBlocking { container.categoryRepository.archive(health) }
        launchApp()
        compose.onNodeWithTag("tab_settings").performClick()
        waitForTag(SettingsTags.CATEGORIES)
        compose.onNodeWithText("2 categorie, 2 sottocategorie").assertIsDisplayed()
        compose.onNodeWithText("Contanti, Pagamento elettronico, Carta, Bonifico, PayPal").assertIsDisplayed()
        compose.onNodeWithText("Versione 0.5.0-test · dati solo su questo telefono").assertIsDisplayed()
    }

    @Test
    fun settingsListTheMethodsInTheOrderOfNewExpense() {
        runBlocking { container.paymentMethodRepository.create("Buoni", PaymentGroup.Cash) }
        launchApp()
        compose.onNodeWithTag("tab_settings").performClick()
        waitForText("Contanti, Buoni, Pagamento elettronico, Carta, Bonifico, PayPal")
    }

    // --- Categorie ---

    @Test
    fun moveDownAndUpFromTheAccessibilityActions() {
        launchApp()
        openSettingsPage(SettingsTags.CATEGORIES)
        waitForTag(CategoriesTags.category(food))
        compose.onNodeWithTag(CategoriesTags.category(food)).performCustomAccessibilityActionWithLabel("Sposta giù")
        waitUntil { activeCategoryIds() == listOf(home, food, health) }
        compose.onNodeWithTag(CategoriesTags.category(health)).performCustomAccessibilityActionWithLabel("Sposta su")
        waitUntil { activeCategoryIds() == listOf(home, health, food) }
    }

    @Test
    fun theFirstRowHasNoMoveUpAndTheLastNoMoveDown() {
        launchApp()
        openSettingsPage(SettingsTags.CATEGORIES)
        waitForTag(CategoriesTags.category(food))
        val first = compose.onNodeWithTag(CategoriesTags.category(food)).fetchSemanticsNode()
        val last = compose.onNodeWithTag(CategoriesTags.category(health)).fetchSemanticsNode()
        val labels = { node: androidx.compose.ui.semantics.SemanticsNode ->
            node.config.getOrElse(androidx.compose.ui.semantics.SemanticsActions.CustomActions) { emptyList() }.map { it.label }
        }
        assertEquals(listOf("Sposta giù"), labels(first))
        assertEquals(listOf("Sposta su"), labels(last))
    }

    @Test
    fun subcategoriesExpandAndReorderInsideTheirCategory() {
        launchApp()
        openSettingsPage(SettingsTags.CATEGORIES)
        waitForTag(CategoriesTags.expand(food))
        compose.onNodeWithTag(CategoriesTags.expand(food)).performClick()
        val subs = runBlocking { container.categoryRepository.observeAllSubcategories().first() }
        val market = subs.first { it.name == "Mercato" }.id
        val superMarket = subs.first { it.name == "Supermercato" }.id
        waitForTag(CategoriesTags.subcategory(market))
        compose.onNodeWithTag(CategoriesTags.subcategory(market)).performCustomAccessibilityActionWithLabel("Sposta giù")
        waitUntil {
            runBlocking { container.categoryRepository.observeAllSubcategories().first() }
                .filter { it.categoryId == food }.sortedBy { it.position }.map { it.id } == listOf(superMarket, market)
        }
    }

    @Test
    fun archiveFromEditCategoryThenRestoreAtTheEnd() {
        launchApp()
        openSettingsPage(SettingsTags.CATEGORIES)
        waitForTag(CategoriesTags.category(food))
        compose.onNodeWithTag(CategoriesTags.category(food)).performClick()
        waitForTag(NewCategoryTags.ARCHIVE)
        compose.onNodeWithText("Modifica categoria").assertIsDisplayed()
        compose.onNodeWithTag(NewCategoryTags.ARCHIVE).performClick()

        waitForTag(CategoriesTags.restoreCategory(food))
        compose.onNodeWithText("Archiviate").assertIsDisplayed()
        assertEquals(listOf(home, health), activeCategoryIds())
        compose.onNodeWithTag(CategoriesTags.restoreCategory(food)).performScrollTo().performClick()
        waitUntil { activeCategoryIds() == listOf(home, health, food) }
    }

    @Test
    fun restoreWithANameTakenSaysWhatToDo() {
        runBlocking {
            container.categoryRepository.archive(home)
            container.categoryRepository.create("casa", 1, "home")
        }
        launchApp()
        openSettingsPage(SettingsTags.CATEGORIES)
        waitForTag(CategoriesTags.restoreCategory(home))
        compose.onNodeWithTag(CategoriesTags.restoreCategory(home)).performScrollTo().performClick()
        waitForText("Esiste già una categoria attiva con questo nome: rinominala prima.")
        assertTrue(runBlocking { container.categoryRepository.get(home) }!!.archived)
    }

    @Test
    fun eliminaOnlyWithoutExpensesAndAfterConfirmation() {
        stored(1_000, categoryId = home)
        launchApp()
        openSettingsPage(SettingsTags.CATEGORIES)
        waitForTag(CategoriesTags.category(home))
        compose.onNodeWithTag(CategoriesTags.category(home)).performClick()
        waitForTag(NewCategoryTags.ARCHIVE)
        compose.waitForIdle()
        compose.onNodeWithTag(NewCategoryTags.DELETE).assertDoesNotExist()
        compose.onNodeWithTag("close").performClick()

        waitForTag(CategoriesTags.category(health))
        compose.onNodeWithTag(CategoriesTags.category(health)).performClick()
        waitForTag(NewCategoryTags.DELETE)
        compose.onNodeWithTag(NewCategoryTags.DELETE).performClick()
        waitForTag(ManagedListTags.CONFIRM_DELETE)
        compose.onNodeWithTag(ManagedListTags.CONFIRM_DELETE).performClick()
        waitUntil { runBlocking { container.categoryRepository.get(health) } == null }
        waitForTag(CategoriesTags.category(food))
        // The list follows the database a moment later: wait for the row to go instead of checking at once.
        compose.waitUntilDoesNotExist(hasTestTag(CategoriesTags.category(health)), 5_000)
    }

    @Test
    fun noEliminaWhileTheOnlyExpenseWaitsForUndo() {
        val id = stored(1_000, categoryId = health)
        launchApp()
        waitForTag(HomeTags.expense(id))
        compose.onNodeWithTag(HomeTags.expense(id)).performCustomAccessibilityActionWithLabel("Elimina spesa")
        waitForTag(UndoTags.SNACKBAR)
        openSettingsPage(SettingsTags.CATEGORIES)
        waitForTag(CategoriesTags.category(health))
        compose.onNodeWithTag(CategoriesTags.category(health)).performClick()
        waitForTag(NewCategoryTags.ARCHIVE)
        compose.waitForIdle()
        compose.onNodeWithTag(NewCategoryTags.DELETE).assertDoesNotExist()
    }

    @Test
    fun anArchivedCategoryLeavesNewExpense() {
        runBlocking { container.categoryRepository.archive(home) }
        launchApp()
        compose.onNodeWithTag(HomeTags.ADD_EXPENSE).performClick()
        waitForTag(ExpenseEditorTags.category(food))
        compose.onNodeWithTag(ExpenseEditorTags.category(home)).assertDoesNotExist()
    }

    @Test
    fun editCategoryChangesNameColourAndIcon() {
        launchApp()
        openSettingsPage(SettingsTags.CATEGORIES)
        waitForTag(CategoriesTags.category(home))
        compose.onNodeWithTag(CategoriesTags.category(home)).performClick()
        waitForTag(NewCategoryTags.NAME)
        waitUntil {
            compose.onAllNodesWithText("Casa").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(NewCategoryTags.NAME).performTextReplacement("Casa e bollette")
        compose.onNodeWithTag(NewCategoryTags.color(2)).performClick()
        compose.onNodeWithTag(NewCategoryTags.icon("bolt")).performScrollTo().performClick()
        compose.onNodeWithTag(NewCategoryTags.CREATE).performClick()
        waitForTag(CategoriesTags.category(food))
        val stored = runBlocking { container.categoryRepository.get(home) }!!
        assertEquals("Casa e bollette", stored.name)
        assertEquals(2, stored.colorIndex)
        assertEquals("bolt", stored.iconKey)
    }

    // --- Payment methods ---

    @Test
    fun defaultMethodIsMarkedAndANewMethodGoesAtTheEnd() {
        // Cash is the default, whatever the last expense used (F18, changed after M6).
        val card = methods().first { it.name == "Carta" }.id
        stored(1_000, methodId = card)
        launchApp()
        openSettingsPage(SettingsTags.PAYMENT_METHODS)
        compose.waitUntilAtLeastOneExists(hasText("Predefinito", substring = true), 5_000)
        compose.onNodeWithText("Predefinito: proposto a ogni nuova spesa", useUnmergedTree = true).assertIsDisplayed()

        compose.onNodeWithTag(PaymentMethodsTags.ADD).performClick()
        waitForTag(ManagedListTags.DIALOG_NAME)
        compose.onNodeWithTag(ManagedListTags.DIALOG_NAME).performTextReplacement("Satispay")
        compose.onNodeWithTag(ManagedListTags.DIALOG_SAVE).performClick()
        waitUntil { methods().any { it.name == "Satispay" } }
        assertEquals(DefaultPaymentMethods + "Satispay", methods().map { it.name })
    }

    @Test
    fun aUsedMethodCanOnlyBeArchivedAndThenRestored() {
        val card = methods().first { it.name == "Carta" }.id
        stored(1_000, methodId = card)
        launchApp()
        openSettingsPage(SettingsTags.PAYMENT_METHODS)
        waitForTag(PaymentMethodsTags.method(card))
        compose.onNodeWithTag(PaymentMethodsTags.method(card)).performClick()
        waitForTag(ManagedListTags.DIALOG_ARCHIVE)
        compose.waitForIdle()
        compose.onNodeWithTag(ManagedListTags.DIALOG_DELETE).assertDoesNotExist()
        compose.onNodeWithTag(ManagedListTags.DIALOG_ARCHIVE).performClick()
        waitForTag(PaymentMethodsTags.restore(card))
        assertTrue(methods().first { it.id == card }.archived)
        compose.onNodeWithTag(PaymentMethodsTags.restore(card)).performScrollTo().performClick()
        waitUntil { !methods().first { it.id == card }.archived }
        assertEquals(DefaultPaymentMethods - "Carta" + "Carta", methods().filter { !it.archived }.sortedBy { it.position }.map { it.name })
    }

    @Test
    fun aMethodNeverUsedCanBeDeleted() {
        val transfer = methods().first { it.name == "Bonifico" }.id
        launchApp()
        openSettingsPage(SettingsTags.PAYMENT_METHODS)
        waitForTag(PaymentMethodsTags.method(transfer))
        compose.onNodeWithTag(PaymentMethodsTags.method(transfer)).performClick()
        waitForTag(ManagedListTags.DIALOG_DELETE)
        compose.onNodeWithTag(ManagedListTags.DIALOG_DELETE).performClick()
        waitForTag(ManagedListTags.CONFIRM_DELETE)
        compose.onNodeWithTag(ManagedListTags.CONFIRM_DELETE).performClick()
        waitUntil { methods().none { it.id == transfer } }
        assertNull(methods().firstOrNull { it.name == "Bonifico" })
    }

    /** F25: the group is chosen in the dialog; the generic method is there but cannot be touched. */
    @Test
    fun aMethodChangesGroupAndTheGenericOneIsFixed() {
        val (cash, generic, card) = methods().map { it.id }
        launchApp()
        openSettingsPage(SettingsTags.PAYMENT_METHODS)
        waitForTag(PaymentMethodsTags.method(generic))
        compose.onNodeWithTag(PaymentMethodsTags.method(generic))
            .assertTextContains("Generico, sempre disponibile")
            .assertHasNoClickAction()
        compose.onNodeWithTag(PaymentMethodsTags.handle(generic), useUnmergedTree = true).assertDoesNotExist()

        compose.onNodeWithTag(PaymentMethodsTags.method(card)).performClick()
        waitForTag(PaymentMethodsTags.GROUP_ELECTRONIC)
        compose.onNodeWithTag(PaymentMethodsTags.GROUP_ELECTRONIC).assertIsSelected()
        compose.onNodeWithTag(PaymentMethodsTags.GROUP_CASH).performClick()
        compose.onNodeWithTag(PaymentMethodsTags.GROUP_CASH).assertIsSelected()
        compose.onNodeWithTag(ManagedListTags.DIALOG_SAVE).performClick()
        // Name and group are two writes, with a step on the main thread between them: let it run.
        waitUntil {
            compose.waitForIdle()
            methods().first { it.id == card }.type == PaymentMethodType.Cash
        }
        compose.waitForIdle()
        // Now the second of the cash section: it can go before Contanti, which stops being the one proposed.
        compose.onNodeWithTag(PaymentMethodsTags.method(card)).performCustomAccessibilityActionWithLabel("Sposta su")
        waitUntil { defaultPaymentMethodId(methods()) == card }
        compose.onNodeWithTag(PaymentMethodsTags.note(card), useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(PaymentMethodsTags.note(cash), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun methodsMoveWithTheAccessibilityActions() {
        val (cash, generic, card, transfer, payPal) = methods().map { it.id }
        launchApp()
        openSettingsPage(SettingsTags.PAYMENT_METHODS)
        waitForTag(PaymentMethodsTags.method(transfer))
        compose.onNodeWithTag(PaymentMethodsTags.method(transfer)).performCustomAccessibilityActionWithLabel("Sposta su")
        waitUntil { methods().filter { !it.archived }.sortedBy { it.position }.map { it.id } == listOf(cash, generic, transfer, card, payPal) }
        assertFalse(methods().any { it.archived })
        assertNotNull(methods().first { it.id == card })
    }
}
