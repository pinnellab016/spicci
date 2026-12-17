package it.pinnella.spicci.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.inMemoryDatabase
import it.pinnella.spicci.data.repo.CategoryRepository
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.data.repo.PaymentMethodRepository
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.ui.category.CategoriesUiState
import it.pinnella.spicci.ui.category.CategoriesViewModel
import it.pinnella.spicci.ui.category.EditCategoryProblem
import it.pinnella.spicci.ui.category.NewCategoryUiState
import it.pinnella.spicci.ui.category.NewCategoryViewModel
import it.pinnella.spicci.ui.components.ItemProblem
import it.pinnella.spicci.ui.expense.RecentlyDeleted
import it.pinnella.spicci.ui.expense.UNDO_WINDOW_MILLIS
import it.pinnella.spicci.ui.expense.deleteExpenseWithUndo
import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.ui.payment.PaymentMethodsUiState
import it.pinnella.spicci.ui.payment.PaymentMethodsViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A clock the test moves forward. */
private class MillisClock(var now: Long) : Clock() {
    override fun getZone(): ZoneId = ZoneId.of("Europe/Rome")
    override fun withZone(zone: ZoneId): Clock = this
    override fun instant(): Instant = Instant.ofEpochMilli(now)
}

/** Edit category, Categorie and Payment methods ViewModels on a real in-memory Room database. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ListViewModelsTest {
    private lateinit var db: AppDatabase
    private lateinit var categories: CategoryRepository
    private lateinit var expenses: ExpenseRepository
    private lateinit var methods: PaymentMethodRepository
    private val undo = RecentlyDeleted()
    private val clock = MillisClock(Instant.parse("2026-11-15T10:00:00Z").toEpochMilli())
    private val today = LocalDate.of(2026, 11, 15)
    private val created = mutableListOf<ViewModel>()
    private var health = 0L

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = inMemoryDatabase()
        categories = CategoryRepository(db)
        expenses = ExpenseRepository(db)
        methods = PaymentMethodRepository(db)
        health = runBlocking { (categories.create("Salute", 5, "heart", listOf("Farmacia")) as CreateCategoryResult.Created).id }
    }

    @After
    fun tearDown() {
        stopViewModels(created)
        db.close()
        Dispatchers.resetMain()
    }

    private fun editor(id: Long) =
        NewCategoryViewModel(categories, expenses, undo, clock, SavedStateHandle(), id).also { created += it }

    private fun NewCategoryViewModel.await(condition: (NewCategoryUiState) -> Boolean) =
        runBlocking { withTimeout(5_000) { uiState.first(condition) } }

    private fun listPage() = CategoriesViewModel(categories, expenses, undo, clock).also { created += it }

    private fun CategoriesViewModel.await(condition: (CategoriesUiState) -> Boolean) =
        runBlocking { withTimeout(5_000) { uiState.first { it.loaded && condition(it) } } }

    private fun methodsPage() = PaymentMethodsViewModel(methods, expenses, undo, clock).also { created += it }

    private fun PaymentMethodsViewModel.await(condition: (PaymentMethodsUiState) -> Boolean) =
        runBlocking { withTimeout(5_000) { uiState.first { it.loaded && condition(it) } } }

    /** The only expense of Salute / Farmacia / Carta, deleted and waiting for "Annulla". */
    private fun onlyExpenseWaitingForUndo(): Long = runBlocking {
        val pharmacy = categories.observeAllSubcategories().first().single().id
        val card = methods.observeAll().first().first { it.name == "Carta" }.id
        val id = expenses.add(ExpenseDraft(1_000, today, health, pharmacy, card), today, 1)
        assertTrue(deleteExpenseWithUndo(id, expenses, undo, clock))
        id
    }

    @Test
    fun editCategoryOffersEliminaOnlyWithoutExpenses() {
        assertTrue(editor(health).await { it.deleteChecked }.canDelete)
        runBlocking { expenses.add(ExpenseDraft(1_000, today, health), today, 1) }
        assertFalse(editor(health).await { it.deleteChecked }.canDelete)
    }

    @Test
    fun anExpenseWaitingForUndoHidesEliminaUntilTheWindowEnds() {
        onlyExpenseWaitingForUndo()
        assertFalse(editor(health).await { it.deleteChecked }.canDelete)
        clock.now += UNDO_WINDOW_MILLIS
        assertTrue(editor(health).await { it.deleteChecked }.canDelete)
    }

    @Test
    fun subcategoryAndMethodDialogsCountTheExpenseWaitingForUndo() {
        onlyExpenseWaitingForUndo()
        val page = listPage()
        val pharmacy = page.await { it.active.isNotEmpty() }.active.single().subcategories.single()
        page.openSubcategory(pharmacy)
        val dialog = page.await { it.dialog?.deleteChecked == true }.dialog!!
        assertFalse(dialog.canDelete)
        // Elimina is not offered, and asking anyway does nothing.
        page.askDelete()
        assertFalse(page.uiState.value.dialog!!.confirmingDelete)

        val methodsPage = methodsPage()
        val card = methodsPage.await { it.loaded }.active.electronic.first { it.name == "Carta" }
        methodsPage.open(card)
        assertFalse(methodsPage.await { it.dialog?.deleteChecked == true }.dialog!!.canDelete)
        val cash = methodsPage.uiState.value.active.cash.first { it.name == "Contanti" }
        methodsPage.dismissDialog()
        methodsPage.open(cash)
        assertTrue(methodsPage.await { it.dialog?.deleteChecked == true }.dialog!!.canDelete)
    }

    @Test
    fun restoreWithATakenNameRenamesAndRestoresInOneStep() {
        val gym = runBlocking {
            val id = (categories.create("Palestra", 1, "fitness") as CreateCategoryResult.Created).id
            categories.archive(id)
            categories.create("palestra", 2, "fitness")
            id
        }
        val page = editor(gym)
        page.await { it.loaded && it.archived }
        page.restore()
        assertEquals(EditCategoryProblem.RestoreNameTaken, page.await { !it.saving && it.problem != null }.problem)
        page.onNameChange("Palestra vecchia")
        page.restore()
        assertTrue(page.await { it.closed }.closed)
        val stored = runBlocking { categories.get(gym) }!!
        assertEquals("Palestra vecchia", stored.name)
        assertFalse(stored.archived)
    }

    @Test
    fun archiveKeepsTheChangesTypedOnThePage() {
        val page = editor(health)
        page.await { it.loaded && it.deleteChecked }
        page.onNameChange("Salute e farmaci")
        page.selectColor(3)
        page.archive()
        assertTrue(page.await { it.closed }.closed)
        val stored = runBlocking { categories.get(health) }!!
        assertEquals("Salute e farmaci", stored.name)
        assertEquals(3, stored.colorIndex)
        assertTrue(stored.archived)
    }

    @Test
    fun subcategoryDialogRenamesAndRestoresInOneStep() {
        val page = listPage()
        val pharmacy = page.await { it.active.isNotEmpty() }.active.single().subcategories.single()
        runBlocking {
            categories.archiveSubcategory(pharmacy.id)
            categories.createSubcategory(health, "Farmacia")
        }
        val archived = page.await { it.active.single().archivedSubcategories.isNotEmpty() }
            .active.single().archivedSubcategories.single()
        page.openSubcategory(archived)
        page.restoreFromDialog()
        assertEquals(ItemProblem.RestoreNameTaken, page.await { it.dialog?.problem != null }.dialog!!.problem)
        page.onDialogNameChange("Farmacia di turno")
        page.restoreFromDialog()
        page.await { it.dialog == null }
        val stored = runBlocking { categories.observeAllSubcategories().first() }.first { it.id == archived.id }
        assertEquals("Farmacia di turno", stored.name)
        assertFalse(stored.archived)
    }

    // --- F25: the groups of the payment methods ---

    private fun storedMethods() = runBlocking { methods.observeAll().first() }

    @Test
    fun aNewMethodGoesIntoTheGroupChosenInTheDialog() {
        val page = methodsPage()
        page.await { it.loaded }
        page.openNew()
        assertEquals(PaymentGroup.Electronic, page.await { it.dialog != null }.dialog!!.group)
        page.onDialogNameChange("Barattolo")
        page.onDialogGroupChange(PaymentGroup.Cash)
        page.confirmDialog()
        val state = page.await { it.dialog == null && it.active.cash.size == 2 }
        assertEquals(listOf("Contanti", "Barattolo"), state.active.cash.map { it.name })
    }

    @Test
    fun saveStoresNameAndGroupTogether() {
        val page = methodsPage()
        val card = page.await { it.loaded }.active.electronic.first { it.name == "Carta" }
        page.open(card)
        assertEquals(PaymentGroup.Electronic, page.await { it.dialog != null }.dialog!!.group)
        page.onDialogNameChange("Borsellino")
        page.onDialogGroupChange(PaymentGroup.Cash)
        page.confirmDialog()
        val state = page.await { it.dialog == null && it.active.cash.size == 2 }
        assertEquals("Borsellino", state.active.cash.last().name)
        assertEquals(card.id, state.active.cash.last().id)
    }

    @Test
    fun aTakenNameLeavesTheGroupAlone() {
        val page = methodsPage()
        val card = page.await { it.loaded }.active.electronic.first { it.name == "Carta" }
        page.open(card)
        page.onDialogNameChange("Bonifico")
        page.onDialogGroupChange(PaymentGroup.Cash)
        page.confirmDialog()
        val dialog = page.await { it.dialog?.problem != null }.dialog!!
        assertEquals(ItemProblem.NameTaken, dialog.problem)
        assertEquals(PaymentGroup.Cash, dialog.group)
        assertEquals(PaymentGroup.Electronic, storedMethods().first { it.id == card.id }.type.group)
    }

    @Test
    fun archiveKeepsTheGroupChosenInTheDialog() {
        val page = methodsPage()
        val card = page.await { it.loaded }.active.electronic.first { it.name == "Carta" }
        page.open(card)
        page.onDialogGroupChange(PaymentGroup.Cash)
        page.archiveFromDialog()
        page.await { it.dialog == null && it.archived.isNotEmpty() }
        val stored = storedMethods().first { it.id == card.id }
        assertTrue(stored.archived)
        assertEquals(PaymentGroup.Cash, stored.type.group)
    }

    @Test
    fun aRefusedRestoreLeavesTheGroupAlone() {
        val page = methodsPage()
        val card = page.await { it.loaded }.active.electronic.first { it.name == "Carta" }
        runBlocking {
            methods.archive(card.id)
            methods.create("carta", PaymentGroup.Electronic)
        }
        page.open(page.await { it.archived.isNotEmpty() }.archived.single())
        page.onDialogGroupChange(PaymentGroup.Cash)
        page.restoreFromDialog()
        assertEquals(ItemProblem.RestoreNameTaken, page.await { it.dialog?.problem != null }.dialog!!.problem)
        assertEquals(PaymentGroup.Electronic, storedMethods().first { it.id == card.id }.type.group)
        // With a free name the same dialog restores it in the group chosen.
        page.onDialogNameChange("Carta vecchia")
        page.restoreFromDialog()
        page.await { it.dialog == null && it.archived.isEmpty() }
        val stored = storedMethods().first { it.id == card.id }
        assertFalse(stored.archived)
        assertEquals(PaymentGroup.Cash, stored.type.group)
    }

    @Test
    fun theGenericMethodHasNoDialog() {
        val page = methodsPage()
        page.open(page.await { it.loaded }.active.generic!!)
        assertNull(page.uiState.value.dialog)
    }

    @Test
    fun movingTheOnlyCashMethodLeavesNoDefault() {
        val page = methodsPage()
        page.open(page.await { it.loaded }.active.cash.single())
        page.onDialogGroupChange(PaymentGroup.Electronic)
        page.confirmDialog()
        val state = page.await { it.dialog == null && it.active.cash.isEmpty() }
        assertNull(state.defaultId)
        assertEquals("Contanti", state.active.electronic.last().name)
    }

    @Test
    fun aRefusedReorderMovesTheRevisionSoThePageShowsTheStoredOrder() {
        val page = listPage()
        val before = page.await { it.active.isNotEmpty() }.revision
        page.reorderCategories(listOf(health, 999))
        assertEquals(before + 1, page.await { it.revision != before }.revision)
        assertNull(page.uiState.value.message)
    }
}
