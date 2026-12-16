package it.pinnella.spicci.ui

import androidx.lifecycle.SavedStateHandle
import it.pinnella.spicci.data.DefaultPaymentMethods
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.inMemoryDatabase
import it.pinnella.spicci.data.repo.CategoryRepository
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.repo.CreateSubcategoryResult
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.data.repo.PaymentMethodRepository
import it.pinnella.spicci.data.sql
import it.pinnella.spicci.domain.money.KeypadKey
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.domain.validation.ExpenseError
import it.pinnella.spicci.ui.expense.EditorMode
import it.pinnella.spicci.ui.expense.ExpenseEditorUiState
import it.pinnella.spicci.ui.expense.ExpenseEditorViewModel
import it.pinnella.spicci.ui.expense.RecentlyDeleted
import it.pinnella.spicci.ui.expense.deleteExpenseWithUndo
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The expense editor in its three modes, on a real in-memory Room and a fixed clock. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ExpenseEditorViewModelTest {
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepository
    private lateinit var categories: CategoryRepository
    private lateinit var methods: PaymentMethodRepository
    private lateinit var recentlyDeleted: RecentlyDeleted
    private var food = 0L
    private var fun_ = 0L
    private var cash = 0L
    private var card = 0L

    private val today = LocalDate.of(2026, 11, 15)
    private val clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneId.of("Europe/Rome"))

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = inMemoryDatabase()
        expenses = ExpenseRepository(db)
        categories = CategoryRepository(db)
        methods = PaymentMethodRepository(db)
        recentlyDeleted = RecentlyDeleted()
        runBlocking {
            food = (categories.create("Alimentari", 4, "cart") as CreateCategoryResult.Created).id
            fun_ = (categories.create("Svago", 9, "star") as CreateCategoryResult.Created).id
            val all = methods.observeAll().first()
            cash = all[0].id
            card = all.first { it.name == "Carta" }.id
        }
    }

    private val created = mutableListOf<ExpenseEditorViewModel>()

    @After
    fun tearDown() {
        // Stop the ViewModels' database readers before closing the database, so nothing leaks into later tests.
        stopViewModels(created)
        db.close()
        Dispatchers.resetMain()
    }

    private fun editor(mode: EditorMode, savedState: SavedStateHandle = SavedStateHandle()) =
        ExpenseEditorViewModel(mode, expenses, categories, methods, recentlyDeleted, clock, savedState)
            .also { created += it }

    private fun ExpenseEditorViewModel.waitFor(condition: (ExpenseEditorUiState) -> Boolean): ExpenseEditorUiState {
        val deadline = System.currentTimeMillis() + 5_000
        while (!condition(uiState.value)) {
            check(System.currentTimeMillis() < deadline) { "Condition not met in time: ${uiState.value}" }
            Thread.sleep(10)
        }
        return uiState.value
    }

    private fun ExpenseEditorViewModel.type(text: String) = text.forEach { char ->
        onKey(if (char == ',') KeypadKey.Comma else KeypadKey.Digit(char.digitToInt()))
    }

    private fun sub(categoryId: Long, name: String) = runBlocking {
        (categories.createSubcategory(categoryId, name) as CreateSubcategoryResult.Created).id
    }

    private fun stored(
        cents: Long,
        categoryId: Long = food,
        date: LocalDate = today,
        createdAt: Long = 1,
        subcategoryId: Long? = null,
        methodId: Long? = null,
        note: String? = null,
    ) = runBlocking {
        expenses.add(ExpenseDraft(cents, date, categoryId, subcategoryId, methodId, note), today, createdAt)
    }

    private fun month() = runBlocking { expenses.observeMonth(YearMonth.from(today)).first() }

    // --- New expense ---

    @Test
    fun newExpenseSavesTheOptionalFields() {
        val market = sub(food, "Mercato")
        val vm = editor(EditorMode.New)
        vm.waitFor { it.categories.isNotEmpty() }
        vm.type("18,3")
        vm.selectCategory(food)
        vm.selectSubcategory(market)
        vm.selectPaymentMethod(card)
        vm.onNoteChange("  spesa grossa ")
        vm.save()
        vm.waitFor { it.done }

        val saved = month().single()
        assertEquals(1830L, saved.amountCents)
        assertEquals(market, saved.subcategoryId)
        assertEquals(card, saved.paymentMethodId)
        assertEquals("spesa grossa", saved.note)
    }

    @Test
    fun subcategoriesShownAreThoseOfTheSelectedCategory() {
        val market = sub(food, "Mercato")
        val cinema = sub(fun_, "Cinema")
        val vm = editor(EditorMode.New)
        vm.waitFor { it.categories.isNotEmpty() }
        assertTrue(vm.uiState.value.subcategories.isEmpty())
        vm.selectCategory(food)
        assertEquals(listOf(market), vm.waitFor { it.subcategories.isNotEmpty() }.subcategories.map { it.id })
        vm.selectCategory(fun_)
        assertEquals(listOf(cinema), vm.waitFor { s -> s.subcategories.any { it.id == cinema } }.subcategories.map { it.id })
    }

    @Test
    fun changingCategoryClearsTheSubcategory() {
        val market = sub(food, "Mercato")
        val vm = editor(EditorMode.New)
        vm.waitFor { it.categories.isNotEmpty() }
        vm.selectCategory(food)
        vm.selectSubcategory(market)
        assertEquals(market, vm.uiState.value.selectedSubcategoryId)
        // Tapping the same category again keeps it.
        vm.selectCategory(food)
        assertEquals(market, vm.uiState.value.selectedSubcategoryId)
        vm.selectCategory(fun_)
        assertNull(vm.uiState.value.selectedSubcategoryId)
    }

    @Test
    fun tappingTheSelectedSubcategoryClearsIt() {
        val market = sub(food, "Mercato")
        val vm = editor(EditorMode.New)
        vm.selectCategory(food)
        vm.selectSubcategory(market)
        vm.selectSubcategory(market)
        assertNull(vm.uiState.value.selectedSubcategoryId)
    }

    @Test
    fun subcategoryAddedOnTheFlyIsSelectedAndKept() {
        val vm = editor(EditorMode.New)
        vm.waitFor { it.categories.isNotEmpty() }
        vm.selectCategory(food)
        vm.waitFor { it.canAddSubcategory }
        vm.openSubcategoryDialog()
        vm.onSubcategoryNameChange("Mercato")
        vm.confirmSubcategory()
        val state = vm.waitFor { it.subcategoryDialog == null && it.selectedSubcategoryId != null }
        val createdSub = runBlocking { categories.observeAllSubcategories().first().single() }
        assertEquals(food, createdSub.categoryId)
        assertEquals(createdSub.id, state.selectedSubcategoryId)
        assertEquals(listOf(createdSub.id), vm.waitFor { it.subcategories.isNotEmpty() }.subcategories.map { it.id })
    }

    @Test
    fun subcategoryWithATakenNameIsExplained() {
        sub(food, "Mercato")
        val vm = editor(EditorMode.New)
        vm.waitFor { it.categories.isNotEmpty() }
        vm.selectCategory(food)
        vm.waitFor { it.canAddSubcategory }
        vm.openSubcategoryDialog()
        vm.onSubcategoryNameChange(" MERCATO")
        vm.confirmSubcategory()
        assertTrue(vm.waitFor { it.subcategoryDialog?.nameTaken == true }.subcategoryDialog != null)
        assertEquals(1, runBlocking { categories.observeAllSubcategories().first().size })
    }

    @Test
    fun cashIsProposedWhateverWasUsedLast() {
        stored(100, methodId = cash, createdAt = 1)
        stored(100, methodId = card, createdAt = 2)
        val vm = editor(EditorMode.New)
        assertEquals(cash, vm.waitFor { it.selectedPaymentMethod != null }.selectedPaymentMethod?.id)

        vm.type("5")
        vm.selectCategory(food)
        vm.save()
        vm.waitFor { it.done }
        assertEquals(cash, month().maxBy { it.id }.paymentMethodId)
    }

    @Test
    fun choosingAnotherMethodWinsOverCash() {
        val vm = editor(EditorMode.New)
        vm.waitFor { it.selectedPaymentMethod != null }
        vm.selectPaymentMethod(card)
        assertEquals(card, vm.uiState.value.selectedPaymentMethod?.id)
        vm.type("5")
        vm.selectCategory(food)
        vm.save()
        vm.waitFor { it.done }
        assertEquals(card, month().maxBy { it.id }.paymentMethodId)
    }

    @Test
    fun choosingNoneWinsOverCash() {
        val vm = editor(EditorMode.New)
        vm.waitFor { it.selectedPaymentMethod != null }
        vm.selectPaymentMethod(null)
        assertNull(vm.uiState.value.selectedPaymentMethod)
        vm.type("5")
        vm.selectCategory(food)
        vm.save()
        vm.waitFor { it.done }
        assertNull(month().maxBy { it.id }.paymentMethodId)
    }

    @Test
    fun withoutAnActiveCashMethodNoneIsProposed() {
        runBlocking { db.sql("UPDATE payment_method SET archived = 1 WHERE id = $cash") }
        val vm = editor(EditorMode.New)
        assertNull(vm.waitFor { it.paymentMethods.inOrder.isNotEmpty() }.selectedPaymentMethod)
    }

    @Test
    fun withoutHistoryCashIsProposed() {
        val vm = editor(EditorMode.New)
        val state = vm.waitFor { it.selectedPaymentMethod != null }
        assertEquals(cash, state.selectedPaymentMethod?.id)
        assertEquals(DefaultPaymentMethods, state.paymentMethods.inOrder.map { it.name })
    }

    @Test
    fun archivedMethodsAreNotOffered() {
        runBlocking { db.sql("UPDATE payment_method SET archived = 1 WHERE id = $card") }
        val vm = editor(EditorMode.New)
        assertEquals(DefaultPaymentMethods - "Carta", vm.waitFor { it.paymentMethods.inOrder.isNotEmpty() }.paymentMethods.inOrder.map { it.name })
    }

    @Test
    fun categoriesComeMostUsedFirst() {
        stored(100, categoryId = fun_, createdAt = 1)
        val vm = editor(EditorMode.New)
        assertEquals(listOf(fun_, food), vm.waitFor { it.categories.size == 2 }.categories.map { it.id })
    }

    @Test
    fun draftSurvivesTheProcessThroughSavedState() {
        val market = sub(food, "Mercato")
        val saved = SavedStateHandle()
        val first = editor(EditorMode.New, saved)
        first.type("7")
        first.selectCategory(food)
        first.selectSubcategory(market)
        first.selectPaymentMethod(null)
        first.onNoteChange("bar")

        val again = editor(EditorMode.New, saved)
        val state = again.waitFor { it.categories.isNotEmpty() }
        assertEquals("7", state.amount.text)
        assertEquals(food, state.selectedCategoryId)
        assertEquals(market, state.selectedSubcategoryId)
        assertNull(state.selectedPaymentMethod)
        assertEquals("bar", state.note)
    }

    // --- Edit ---

    @Test
    fun editStartsFromTheStoredExpense() {
        val market = sub(food, "Mercato")
        val id = stored(1830, date = today.minusDays(4), subcategoryId = market, methodId = cash, note = "pane")
        val vm = editor(EditorMode.Edit(id))
        val state = vm.waitFor { !it.loading && it.categories.isNotEmpty() }
        assertEquals("18,30", state.amount.text)
        assertEquals(today.minusDays(4), state.date)
        assertEquals(food, state.selectedCategoryId)
        assertEquals(market, state.selectedSubcategoryId)
        assertEquals(cash, state.selectedPaymentMethod?.id)
        assertEquals("pane", state.note)
    }

    @Test
    fun editSavesInPlace() {
        val id = stored(1000, createdAt = 99)
        val vm = editor(EditorMode.Edit(id))
        vm.waitFor { !it.loading }
        vm.onKey(KeypadKey.Backspace) // "10,00" -> "10,0"
        vm.onKey(KeypadKey.Digit(5)) // "10,05"
        vm.selectCategory(fun_)
        vm.save()
        vm.waitFor { it.done }

        val saved = month().single()
        assertEquals(id, saved.id)
        assertEquals(99L, saved.createdAt)
        assertEquals(1005L, saved.amountCents)
        assertEquals(fun_, saved.categoryId)
    }

    @Test
    fun inEditTheFirstDigitStartsANewAmount() {
        val id = stored(1830)
        val vm = editor(EditorMode.Edit(id))
        vm.waitFor { !it.loading }
        assertEquals("18,30", vm.uiState.value.amount.text)
        vm.type("25")
        // "25", not "18,3025": no need to delete the old amount first.
        assertEquals("25", vm.uiState.value.amount.text)
        vm.save()
        vm.waitFor { it.done }
        assertEquals(2500L, month().single().amountCents)
    }

    @Test
    fun inEditACommaFirstStartsFromZero() {
        val id = stored(1830)
        val vm = editor(EditorMode.Edit(id))
        vm.waitFor { !it.loading }
        vm.type(",5")
        assertEquals("0,5", vm.uiState.value.amount.text)
    }

    @Test
    fun inEditTheBackspaceCorrectsTheShownAmount() {
        val id = stored(1830)
        val vm = editor(EditorMode.Edit(id))
        vm.waitFor { !it.loading }
        vm.onKey(KeypadKey.Backspace)
        assertEquals("18,3", vm.uiState.value.amount.text)
        // After the first key the keypad works as usual.
        vm.type("5")
        assertEquals("18,35", vm.uiState.value.amount.text)
    }

    @Test
    fun inDuplicateTheFirstDigitAlsoStartsANewAmount() {
        val original = stored(4500)
        val vm = editor(EditorMode.Duplicate(original))
        vm.waitFor { !it.loading }
        vm.type("47")
        assertEquals("47", vm.uiState.value.amount.text)
    }

    @Test
    fun newExpenseKeepsTyping() {
        val vm = editor(EditorMode.New)
        vm.type("18")
        vm.type("3")
        assertEquals("183", vm.uiState.value.amount.text)
    }

    @Test
    fun replaceOnFirstKeySurvivesTheProcess() {
        val id = stored(1830)
        val saved = SavedStateHandle()
        editor(EditorMode.Edit(id), saved).waitFor { !it.loading }
        // The process dies before any key: the restored screen still replaces on the first digit.
        val again = editor(EditorMode.Edit(id), saved)
        again.waitFor { !it.loading }
        again.type("9")
        // Not read at once: the lists may be arriving on another thread, and the screen state follows just after them.
        again.waitFor { it.amount.text == "9" }
    }

    @Test
    fun editDoesNotProposeTheLastMethodOverTheExpensesOwn() {
        val id = stored(1000, methodId = null, createdAt = 1)
        stored(500, methodId = card, createdAt = 2)
        val vm = editor(EditorMode.Edit(id))
        vm.waitFor { !it.loading && it.paymentMethods.inOrder.isNotEmpty() }
        assertNull(vm.uiState.value.selectedPaymentMethod)
    }

    @Test
    fun editKeepsAnArchivedCategoryVisibleAndSelected() {
        val id = stored(1000, categoryId = fun_)
        runBlocking { db.sql("UPDATE category SET archived = 1 WHERE id = $fun_") }
        val vm = editor(EditorMode.Edit(id))
        val state = vm.waitFor { !it.loading && it.categories.isNotEmpty() }
        assertEquals(listOf(fun_, food), state.categories.map { it.id })
        assertEquals(fun_, state.selectedCategoryId)
        assertFalse(state.canAddSubcategory)

        vm.save()
        vm.waitFor { it.done }
        assertEquals(fun_, month().single().categoryId)
    }

    @Test
    fun editLetsTheUserGoBackToTheArchivedCategory() {
        val id = stored(1000, categoryId = fun_)
        runBlocking { db.sql("UPDATE category SET archived = 1 WHERE id = $fun_") }
        val vm = editor(EditorMode.Edit(id))
        vm.waitFor { !it.loading && it.categories.isNotEmpty() }
        vm.selectCategory(food)
        // Still offered after picking another one, so the change can be undone on screen.
        assertEquals(listOf(fun_, food), vm.uiState.value.categories.map { it.id })
        vm.selectCategory(fun_)
        assertEquals(fun_, vm.uiState.value.selectedCategoryId)
    }

    @Test
    fun prefilledNoteReachesTheFieldOnce() {
        val id = stored(1000, note = "pane")
        val vm = editor(EditorMode.Edit(id))
        val prefilled = vm.waitFor { !it.loading }
        assertEquals("pane", prefilled.note)
        assertEquals(1, prefilled.noteRevision)
        // Typing does not bump the revision: the field is not overwritten while the user types.
        vm.onNoteChange("pane e latte")
        assertEquals(1, vm.uiState.value.noteRevision)
        assertEquals("pane e latte", vm.uiState.value.note)
    }

    @Test
    fun saveBeforeTheFirstReadLeavesTheSubcategoryCheckToTheRepository() {
        val market = sub(food, "Mercato")
        val saved = SavedStateHandle(
            mapOf("amount" to "3", "categoryId" to food, "subcategoryId" to market),
        )
        val vm = editor(EditorMode.New, saved)
        vm.save()
        vm.waitFor { it.done || it.saveFailed || it.errors.isNotEmpty() }
        assertTrue(vm.uiState.value.errors.isEmpty())
        vm.waitFor { it.done }
        assertEquals(market, month().single().subcategoryId)
    }

    @Test
    fun editKeepsAnArchivedSubcategoryAndMethod() {
        val market = sub(food, "Mercato")
        val id = stored(1000, subcategoryId = market, methodId = card)
        runBlocking {
            db.sql("UPDATE subcategory SET archived = 1 WHERE id = $market")
            db.sql("UPDATE payment_method SET archived = 1 WHERE id = $card")
        }
        val vm = editor(EditorMode.Edit(id))
        val state = vm.waitFor { !it.loading && it.paymentMethods.inOrder.isNotEmpty() }
        assertEquals(listOf(market), state.subcategories.map { it.id })
        assertEquals(market, state.selectedSubcategoryId)
        assertEquals(card, state.selectedPaymentMethod?.id)
        // Archived, it still shows in its own group.
        assertTrue(card in state.paymentMethods.electronic.map { it.id })
    }

    @Test
    fun editCanMoveTheExpenseToAnotherMonth() {
        val id = stored(1000)
        val vm = editor(EditorMode.Edit(id))
        vm.waitFor { !it.loading }
        vm.selectDate(LocalDate.of(2026, 10, 31))
        vm.save()
        vm.waitFor { it.done }
        assertTrue(month().isEmpty())
        val october = runBlocking { expenses.observeMonth(YearMonth.of(2026, 10)).first() }
        assertEquals(listOf(id), october.map { it.id })
    }

    @Test
    fun editOfAMissingExpenseSaysSoAndSavesNothing() {
        val vm = editor(EditorMode.Edit(999))
        val state = vm.waitFor { it.expenseGone }
        assertFalse(state.loading)
        assertFalse(state.done)
        vm.type("5")
        vm.save()
        vm.delete()
        assertTrue(month().isEmpty())
        assertFalse(vm.uiState.value.saving)
    }

    @Test
    fun editOfAnExpenseDeletedMeanwhileDoesNotSaveOrRecreateIt() {
        // Edit open, then the same expense deleted elsewhere (the Home long press): Save writes nothing.
        val id = stored(1830, note = "pane")
        val vm = editor(EditorMode.Edit(id))
        vm.waitFor { !it.loading }
        runBlocking { deleteExpenseWithUndo(id, expenses, recentlyDeleted, clock) }
        vm.type("20")
        vm.save()
        val state = vm.waitFor { it.expenseGone }
        assertFalse(state.done)
        assertTrue(month().isEmpty())
        assertNull(runBlocking { expenses.get(id) })
        // Annulla still puts back the original, untouched.
        val entry = recentlyDeleted.entry.value!!
        runBlocking { expenses.restore(recentlyDeleted.take(entry)!!.expense) }
        assertEquals(1830L, runBlocking { expenses.get(id) }!!.amountCents)
    }

    @Test
    fun duplicateOfAMissingExpenseSaysSo() {
        assertFalse(editor(EditorMode.Duplicate(999)).waitFor { it.expenseGone }.done)
    }

    @Test
    fun deleteRemovesAtOnceAndKeepsTheExpenseForUndo() {
        val market = sub(food, "Mercato")
        val id = stored(1830, createdAt = 1_700_000_000_000, subcategoryId = market, methodId = card, note = "x")
        val before = runBlocking { expenses.get(id) }
        val vm = editor(EditorMode.Edit(id))
        vm.waitFor { !it.loading }
        vm.delete()
        vm.waitFor { it.done }

        assertTrue(month().isEmpty())
        val entry = recentlyDeleted.entry.value!!
        assertEquals(before, entry.expense)
        assertEquals(clock.millis(), entry.deletedAtMillis)

        // Annulla: the very same expense comes back.
        runBlocking { expenses.restore(recentlyDeleted.take(entry)!!.expense) }
        assertEquals(before, runBlocking { expenses.get(id) })
        assertNull(recentlyDeleted.entry.value)
    }

    @Test
    fun undoCanBeUsedOnlyOnce() {
        val id = stored(1000)
        val removed = runBlocking { expenses.delete(id)!! }
        recentlyDeleted.remember(removed, deletedAtMillis = 0)
        val entry = recentlyDeleted.entry.value!!
        assertEquals(entry, recentlyDeleted.take(entry))
        assertNull(recentlyDeleted.take(entry))
    }

    @Test
    fun aNewDeletionReplacesTheOneToUndo() {
        val first = runBlocking { expenses.delete(stored(1000))!! }
        val second = runBlocking { expenses.delete(stored(2000))!! }
        recentlyDeleted.remember(first, 0)
        val firstEntry = recentlyDeleted.entry.value!!
        recentlyDeleted.remember(second, 1)
        assertNull(recentlyDeleted.take(firstEntry))
        assertEquals(second, recentlyDeleted.entry.value?.expense)
        // Expiry of the old entry does not touch the new one.
        recentlyDeleted.forget(firstEntry)
        assertEquals(second, recentlyDeleted.entry.value?.expense)
    }

    // --- Duplicate (F19) ---

    @Test
    fun duplicateTakesTodaysDateAndSavesANewExpense() {
        val market = sub(food, "Mercato")
        val original = stored(4500, date = LocalDate.of(2026, 10, 3), createdAt = 5, subcategoryId = market, methodId = cash, note = "affitto")
        val vm = editor(EditorMode.Duplicate(original))
        val state = vm.waitFor { !it.loading && it.categories.isNotEmpty() }
        assertEquals(today, state.date)
        assertEquals("45,00", state.amount.text)
        assertEquals(food, state.selectedCategoryId)
        assertEquals(market, state.selectedSubcategoryId)
        assertEquals(cash, state.selectedPaymentMethod?.id)
        assertEquals("affitto", state.note)

        vm.save()
        vm.waitFor { it.done }
        val copy = month().single()
        assertTrue(copy.id != original)
        assertEquals(today, copy.date)
        assertEquals(4500L, copy.amountCents)
        assertEquals(clock.millis(), copy.createdAt)
        // The original is untouched.
        assertEquals(LocalDate.of(2026, 10, 3), runBlocking { expenses.get(original) }!!.date)
    }

    @Test
    fun duplicateCanBeChangedBeforeSaving() {
        val original = stored(4500, date = LocalDate.of(2026, 10, 3))
        val vm = editor(EditorMode.Duplicate(original))
        vm.waitFor { !it.loading }
        vm.onKey(KeypadKey.Backspace)
        vm.onKey(KeypadKey.Backspace)
        vm.onKey(KeypadKey.Digit(5)) // "45,00" -> "45,5"
        vm.selectDate(today.minusDays(1))
        vm.save()
        vm.waitFor { it.done }
        val copy = month().single()
        assertEquals(4550L, copy.amountCents)
        assertEquals(today.minusDays(1), copy.date)
    }

    @Test
    fun duplicateOfAnArchivedCategoryAsksForAnActiveOne() {
        val market = sub(fun_, "Cinema")
        val original = stored(900, categoryId = fun_, subcategoryId = market)
        runBlocking { db.sql("UPDATE category SET archived = 1 WHERE id = $fun_") }
        val vm = editor(EditorMode.Duplicate(original))
        val state = vm.waitFor { !it.loading && it.categories.isNotEmpty() }
        assertNull(state.selectedCategoryId)
        assertNull(state.selectedSubcategoryId)
        assertEquals("Svago", state.archivedCategoryName)
        assertEquals(listOf(food), state.categories.map { it.id })

        vm.save()
        assertTrue(ExpenseError.CategoryMissing in vm.uiState.value.errors)
        vm.selectCategory(food)
        assertNull(vm.uiState.value.archivedCategoryName)
        vm.save()
        vm.waitFor { it.done }
        assertEquals(food, month().maxBy { it.id }.categoryId)
    }

    @Test
    fun duplicateWithAnArchivedMethodProposesCash() {
        val original = stored(900, methodId = card, createdAt = 1)
        stored(100, methodId = cash, createdAt = 2)
        runBlocking { db.sql("UPDATE payment_method SET archived = 1 WHERE id = $card") }
        val vm = editor(EditorMode.Duplicate(original))
        assertEquals(cash, vm.waitFor { !it.loading && it.selectedPaymentMethod != null }.selectedPaymentMethod?.id)
    }

    @Test
    fun duplicateIsReadOnceThenTheDraftWins() {
        val original = stored(900)
        val saved = SavedStateHandle()
        val first = editor(EditorMode.Duplicate(original), saved)
        first.waitFor { !it.loading }
        first.onKey(KeypadKey.Backspace)
        first.onKey(KeypadKey.Backspace)
        first.onKey(KeypadKey.Backspace) // "9,00" -> "9"
        first.onKey(KeypadKey.Digit(1)) // "91"

        val again = editor(EditorMode.Duplicate(original), saved)
        assertEquals("91", again.waitFor { !it.loading }.amount.text)
    }
}
