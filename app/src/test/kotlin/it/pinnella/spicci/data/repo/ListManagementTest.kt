package it.pinnella.spicci.data.repo

import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.inMemoryDatabase
import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.model.PaymentMethodType
import it.pinnella.spicci.domain.validation.ExpenseDraft
import it.pinnella.spicci.domain.validation.ListItem
import it.pinnella.spicci.ui.expense.RecentlyDeleted
import it.pinnella.spicci.ui.expense.UNDO_WINDOW_MILLIS
import it.pinnella.spicci.ui.expense.deleteExpenseWithUndo
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * F7, F8, F18 on Room: rename, archive, restore, delete and reorder of categories, subcategories
 * and payment methods (docs/SPEC.md, "Gestione di categorie e metodi").
 */
@RunWith(RobolectricTestRunner::class)
class ListManagementTest {
    private lateinit var db: AppDatabase
    private lateinit var categories: CategoryRepository
    private lateinit var methods: PaymentMethodRepository
    private lateinit var expenses: ExpenseRepository
    private val today = LocalDate.of(2026, 11, 15)

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        categories = CategoryRepository(db)
        methods = PaymentMethodRepository(db)
        expenses = ExpenseRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun category(name: String, vararg subcategories: String): Long = runBlocking {
        (categories.create(name, 0, "cart", subcategories.toList()) as CreateCategoryResult.Created).id
    }

    private fun subcategoriesOf(categoryId: Long) = runBlocking {
        categories.observeAllSubcategories().first().filter { it.categoryId == categoryId }
    }

    private fun allCategories() = runBlocking { categories.observeAll().first() }

    private fun activeCategories() = allCategories().filter { !it.archived }

    private fun allMethods() = runBlocking { methods.observeAll().first() }

    private fun activeMethods() = allMethods().filter { !it.archived }

    private fun expense(categoryId: Long, subcategoryId: Long? = null, methodId: Long? = null, createdAt: Long = 1): Long =
        runBlocking {
            expenses.add(ExpenseDraft(1_000, today, categoryId, subcategoryId, methodId), today, createdAt)
        }

    // --- Names ---

    @Test
    fun renameToTheNameOfAnotherActiveCategoryIsRefusedIgnoringCaseAndSpaces() = runBlocking {
        category("Casa")
        val food = category("Alimentari")
        assertEquals(ItemChange.NameTaken, categories.update(food, " casa ", 0, "cart"))
        assertEquals(ItemChange.NameTaken, categories.update(food, "CASA", 0, "cart"))
        assertEquals("Alimentari", categories.get(food)!!.name)
    }

    @Test
    fun aCategoryCanChangeTheCaseOfItsOwnNameColourAndIcon() = runBlocking {
        val food = category("alimentari")
        assertEquals(ItemChange.Done, categories.update(food, "  Alimentari ", 7, "restaurant"))
        val stored = categories.get(food)!!
        assertEquals("Alimentari", stored.name)
        assertEquals(7, stored.colorIndex)
        assertEquals("restaurant", stored.iconKey)
    }

    @Test
    fun restoringWithANameNowTakenIsRefusedUntilRenamed() = runBlocking {
        val gym = category("Palestra")
        categories.archive(gym)
        category("palestra ")
        assertEquals(ItemChange.NameTaken, categories.restore(gym))
        assertTrue(categories.get(gym)!!.archived)
        // An archived category may take any name, even an active one's...
        assertEquals(ItemChange.Done, categories.update(gym, "Palestra", 0, "fitness"))
        assertEquals(ItemChange.NameTaken, categories.restore(gym))
        // ...and comes back once the name is free.
        assertEquals(ItemChange.Done, categories.update(gym, "Palestra vecchia", 0, "fitness"))
        assertEquals(ItemChange.Done, categories.restore(gym))
        assertFalse(categories.get(gym)!!.archived)
    }

    @Test
    fun subcategoryNamesAreUniqueWithinTheirCategoryOnly() = runBlocking {
        val food = category("Alimentari", "Mercato", "Supermercato")
        val home = category("Casa", "Mercato")
        val market = subcategoriesOf(food).first { it.name == "Mercato" }.id
        val superMarket = subcategoriesOf(food).first { it.name == "Supermercato" }.id
        assertEquals(ItemChange.NameTaken, categories.renameSubcategory(superMarket, " MERCATO"))
        assertEquals(ItemChange.Done, categories.renameSubcategory(market, "mercato"))
        // Archived, then the same name in use: restore refused.
        categories.archiveSubcategory(market)
        assertTrue(categories.createSubcategory(food, "Mercato") is CreateSubcategoryResult.Created)
        assertEquals(ItemChange.NameTaken, categories.restoreSubcategory(market))
        // The other category is not involved.
        assertEquals(1, subcategoriesOf(home).size)
    }

    @Test
    fun methodNamesFollowTheSameRules() = runBlocking {
        assertEquals(CreatePaymentMethodResult.NameTaken, methods.create(" carta ", PaymentGroup.Electronic))
        val satispay = (methods.create(" Satispay ", PaymentGroup.Electronic) as CreatePaymentMethodResult.Created).id
        assertEquals("Satispay", allMethods().first { it.id == satispay }.name)
        val cash = allMethods().first { it.name == "Contanti" }.id
        assertEquals(ItemChange.NameTaken, methods.rename(cash, "SATISPAY"))
        methods.archive(cash)
        assertTrue(methods.create("Contanti", PaymentGroup.Cash) is CreatePaymentMethodResult.Created)
        assertEquals(ItemChange.NameTaken, methods.restore(cash))
        assertEquals(ItemChange.Done, methods.rename(cash, "Contanti vecchi"))
        assertEquals(ItemChange.Done, methods.restore(cash))
    }

    // --- Positions ---

    @Test
    fun reorderWritesZeroToNMinusOneAndLeavesArchivedOut() = runBlocking {
        val a = category("A")
        val b = category("B")
        val c = category("C")
        val d = category("D")
        categories.archive(b)
        assertTrue(categories.reorder(listOf(d, a, c)))
        assertEquals(listOf(d, a, c), activeCategories().map { it.id })
        assertEquals(listOf(0, 1, 2), activeCategories().map { it.position })
    }

    @Test
    fun reorderWithAListThatIsNotTheActiveOneChangesNothing() = runBlocking {
        val a = category("A")
        val b = category("B")
        val c = category("C")
        categories.archive(c)
        assertFalse(categories.reorder(listOf(b, a, c)))
        assertFalse(categories.reorder(listOf(b)))
        assertFalse(categories.reorder(listOf(b, b)))
        assertEquals(listOf(a, b), activeCategories().map { it.id })
        assertEquals(listOf(0, 1), activeCategories().map { it.position })
    }

    @Test
    fun archiveCloseTheGapAndRestoreGoesAtTheEnd() = runBlocking {
        val a = category("A")
        val b = category("B")
        val c = category("C")
        categories.archive(a)
        assertEquals(listOf(b to 0, c to 1), activeCategories().map { it.id to it.position })
        val d = category("D")
        categories.restore(a)
        assertEquals(listOf(b to 0, c to 1, d to 2, a to 3), activeCategories().map { it.id to it.position })
    }

    @Test
    fun subcategoriesReorderInsideTheirCategory() = runBlocking {
        val food = category("Alimentari", "Mercato", "Supermercato", "Panetteria")
        val other = category("Casa", "Bollette")
        val (market, superMarket, bakery) = subcategoriesOf(food).map { it.id }
        assertTrue(categories.reorderSubcategories(food, listOf(bakery, market, superMarket)))
        assertEquals(
            listOf(bakery to 0, market to 1, superMarket to 2),
            subcategoriesOf(food).sortedBy { it.position }.map { it.id to it.position },
        )
        // A subcategory of another category is not part of this list.
        val bills = subcategoriesOf(other).single().id
        assertFalse(categories.reorderSubcategories(food, listOf(bills, market, superMarket)))
        categories.archiveSubcategory(market)
        assertEquals(
            listOf(bakery to 0, superMarket to 1),
            subcategoriesOf(food).filter { !it.archived }.sortedBy { it.position }.map { it.id to it.position },
        )
    }

    @Test
    fun methodsReorderAndNewOnesGoAtTheEnd() = runBlocking {
        val (cash, generic, card, transfer, payPal) = activeMethods().map { it.id }
        assertTrue(methods.reorder(listOf(card, transfer, cash, payPal, generic)))
        val satispay = (methods.create("Satispay", PaymentGroup.Electronic) as CreatePaymentMethodResult.Created).id
        assertEquals(listOf(card, transfer, cash, payPal, generic, satispay), activeMethods().map { it.id })
        assertEquals(listOf(0, 1, 2, 3, 4, 5), activeMethods().map { it.position })
    }

    // --- Payment groups (F25) ---

    private fun method(id: Long) = allMethods().first { it.id == id }

    @Test
    fun aNewMethodGoesInTheChosenGroup() = runBlocking {
        val piggyBank = (methods.create("Salvadanaio", PaymentGroup.Cash) as CreatePaymentMethodResult.Created).id
        val satispay = (methods.create("Satispay", PaymentGroup.Electronic) as CreatePaymentMethodResult.Created).id
        assertEquals(PaymentMethodType.Cash, method(piggyBank).type)
        assertEquals(PaymentMethodType.Electronic, method(satispay).type)
        // A name is taken across the two groups.
        assertEquals(CreatePaymentMethodResult.NameTaken, methods.create("satispay", PaymentGroup.Cash))
    }

    @Test
    fun changingGroupMovesTheMethodToTheEndAndKeepsItsExpenses() = runBlocking {
        val food = category("Alimentari")
        val card = allMethods().first { it.name == "Carta" }.id
        val expense = expenses.add(ExpenseDraft(500, today, food, null, card), today, 1_000)
        assertEquals(ItemChange.Done, methods.setGroup(card, PaymentGroup.Cash))
        assertEquals(PaymentMethodType.Cash, method(card).type)
        assertEquals(card, activeMethods().last().id)
        assertEquals(activeMethods().indices.toList(), activeMethods().map { it.position })
        assertEquals(card, expenses.get(expense)!!.paymentMethodId)
        // The same group again: nothing moves.
        val before = allMethods()
        assertEquals(ItemChange.Done, methods.setGroup(allMethods().first { it.name == "Contanti" }.id, PaymentGroup.Cash))
        assertEquals(before, allMethods())
    }

    @Test
    fun anArchivedMethodChangesGroupAndStaysArchived() = runBlocking {
        val card = allMethods().first { it.name == "Carta" }.id
        methods.archive(card)
        val active = activeMethods()
        assertEquals(ItemChange.Done, methods.setGroup(card, PaymentGroup.Cash))
        assertTrue(method(card).archived)
        assertEquals(active, activeMethods())
        assertEquals(ItemChange.NotFound, methods.setGroup(999, PaymentGroup.Cash))
    }

    @Test
    fun theGenericElectronicMethodIsFixed() = runBlocking {
        val before = allMethods()
        val generic = before.single { it.type == PaymentMethodType.ElectronicGeneric }.id
        assertEquals(ItemChange.Fixed, methods.rename(generic, "Altro"))
        assertEquals(ItemChange.Fixed, methods.setGroup(generic, PaymentGroup.Cash))
        assertEquals(ItemChange.Fixed, methods.setGroup(generic, PaymentGroup.Electronic))
        assertEquals(ItemChange.Fixed, methods.archive(generic))
        assertEquals(ItemChange.Fixed, methods.restore(generic))
        assertEquals(ItemChange.Fixed, methods.delete(generic, waitingForUndo = null))
        assertEquals(before, allMethods())
    }

    // --- Archive (criterion 7) and deletion ---

    @Test
    fun archivingDoesNotTouchSubcategoriesAndRestoringBringsThemBackAsTheyWere() = runBlocking {
        val food = category("Alimentari", "Mercato", "Supermercato")
        val market = subcategoriesOf(food).first().id
        categories.archiveSubcategory(market)
        categories.archive(food)
        assertEquals(listOf(true, false), subcategoriesOf(food).map { it.archived })
        categories.restore(food)
        assertEquals(listOf(true, false), subcategoriesOf(food).map { it.archived })
    }

    @Test
    fun deleteIsRefusedWithExpenses() = runBlocking {
        val food = category("Alimentari", "Mercato")
        val market = subcategoriesOf(food).single().id
        val card = activeMethods().first { it.name == "Carta" }.id
        expense(food, market, card)
        assertEquals(ItemChange.HasExpenses, categories.delete(food, waitingForUndo = null))
        assertEquals(ItemChange.HasExpenses, categories.deleteSubcategory(market, waitingForUndo = null))
        assertEquals(ItemChange.HasExpenses, methods.delete(card, waitingForUndo = null))
        assertNotNull(categories.get(food))
        assertEquals(1, subcategoriesOf(food).size)
        assertEquals(5, allMethods().size)
    }

    @Test
    fun deleteIsRefusedWhileTheOnlyExpenseWaitsForUndoThenAllowedAndUndoStillWorks() = runBlocking {
        val food = category("Alimentari", "Mercato")
        val market = subcategoriesOf(food).single().id
        val card = activeMethods().first { it.name == "Carta" }.id
        val id = expense(food, market, card)
        var now = 1_000_000L
        val clock = object : Clock() {
            override fun getZone(): ZoneId = ZoneId.of("Europe/Rome")
            override fun withZone(zone: ZoneId): Clock = this
            override fun instant(): Instant = Instant.ofEpochMilli(now)
        }
        val undo = RecentlyDeleted()
        assertTrue(deleteExpenseWithUndo(id, expenses, undo, clock))

        // The database has no expense left, but "Annulla" is still offered: it counts.
        now += UNDO_WINDOW_MILLIS - 1
        assertEquals(ItemChange.HasExpenses, categories.delete(food, undo.waiting(clock.millis())))
        assertEquals(ItemChange.HasExpenses, categories.deleteSubcategory(market, undo.waiting(clock.millis())))
        assertEquals(ItemChange.HasExpenses, methods.delete(card, undo.waiting(clock.millis())))

        // Annulla, still inside the window, puts back the identical expense: nothing was deleted under it.
        val entry = undo.entry.value!!
        expenses.restore(undo.take(entry)!!.expense)
        assertEquals(food, expenses.get(id)!!.categoryId)

        // Deleted again and left to expire: from then on the items have no expenses.
        assertTrue(deleteExpenseWithUndo(id, expenses, undo, clock))
        now += UNDO_WINDOW_MILLIS
        assertEquals(ItemChange.Done, methods.delete(card, undo.waiting(clock.millis())))
        assertEquals(ItemChange.Done, categories.delete(food, undo.waiting(clock.millis())))
        assertNull(categories.get(food))
        assertTrue(subcategoriesOf(food).isEmpty())
        assertNull(undo.entry.value)

        // Undo of a later deletion still works with the remaining data.
        val home = category("Casa")
        val other = expense(home, createdAt = 2)
        assertTrue(deleteExpenseWithUndo(other, expenses, undo, clock))
        expenses.restore(undo.take(undo.entry.value!!)!!.expense)
        assertEquals(home, expenses.get(other)!!.categoryId)
    }

    @Test
    fun anUndoWaitingForAnotherCategoryDoesNotBlock() = runBlocking {
        val food = category("Alimentari")
        val home = category("Casa")
        val id = expense(home)
        val undo = RecentlyDeleted()
        val clock = Clock.fixed(Instant.ofEpochMilli(5_000), ZoneId.of("Europe/Rome"))
        deleteExpenseWithUndo(id, expenses, undo, clock)
        assertEquals(ItemChange.Done, categories.delete(food, undo.waiting(clock.millis())))
        assertEquals(ItemChange.HasExpenses, categories.delete(home, undo.waiting(clock.millis())))
    }

    @Test
    fun deletingACategoryDeletesItsSubcategoriesAndClosesTheGap() = runBlocking {
        val a = category("A")
        val b = category("B", "B1", "B2")
        val c = category("C")
        categories.archiveSubcategory(subcategoriesOf(b).first().id)
        assertEquals(ItemChange.Done, categories.delete(b, waitingForUndo = null))
        assertTrue(subcategoriesOf(b).isEmpty())
        assertEquals(listOf(a to 0, c to 1), activeCategories().map { it.id to it.position })
    }

    @Test
    fun deletingASubcategoryOrAMethodClosesTheGap() = runBlocking {
        val food = category("Alimentari", "S1", "S2", "S3")
        val (s1, s2, s3) = subcategoriesOf(food).map { it.id }
        assertEquals(ItemChange.Done, categories.deleteSubcategory(s2, waitingForUndo = null))
        assertEquals(listOf(s1 to 0, s3 to 1), subcategoriesOf(food).map { it.id to it.position })
        val (cash, generic, card, transfer, payPal) = activeMethods().map { it.id }
        assertEquals(ItemChange.Done, methods.delete(card, waitingForUndo = null))
        assertEquals(listOf(cash to 0, generic to 1, transfer to 2, payPal to 3), activeMethods().map { it.id to it.position })
    }

    @Test
    fun anArchivedItemWithoutExpensesCanBeDeleted() = runBlocking {
        val food = category("Alimentari")
        categories.archive(food)
        assertEquals(ItemChange.Done, categories.delete(food, waitingForUndo = null))
        assertEquals(ItemChange.NotFound, categories.delete(food, waitingForUndo = null))
        assertEquals(ItemChange.NotFound, categories.restore(food))
    }

    @Test
    fun countUsingCountsEachKindOfItem() = runBlocking {
        val food = category("Alimentari", "Mercato")
        val market = subcategoriesOf(food).single().id
        val card = activeMethods().first { it.name == "Carta" }.id
        expense(food, market, card)
        expense(food, null, card)
        expense(food)
        assertEquals(3, expenses.countUsing(ListItem.Category(food)))
        assertEquals(1, expenses.countUsing(ListItem.Subcategory(market)))
        assertEquals(2, expenses.countUsing(ListItem.PaymentMethod(card)))
    }
}
