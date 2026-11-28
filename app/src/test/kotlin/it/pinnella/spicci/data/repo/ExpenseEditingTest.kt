package it.pinnella.spicci.data.repo

import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.inMemoryDatabase
import it.pinnella.spicci.data.sql
import it.pinnella.spicci.domain.calc.Usage
import it.pinnella.spicci.domain.calc.orderByUse
import it.pinnella.spicci.domain.model.Category
import it.pinnella.spicci.domain.validation.ExpenseDraft
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** M2 on a real in-memory Room: optional fields, edit, delete and undo, most used, last method. */
@RunWith(RobolectricTestRunner::class)
class ExpenseEditingTest {
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepository
    private lateinit var categories: CategoryRepository
    private var food = 0L
    private var fun_ = 0L
    private var cash = 0L
    private var card = 0L
    private var transfer = 0L

    private val today = LocalDate.of(2026, 11, 15)

    @Before
    fun setUp() = runTest {
        db = inMemoryDatabase()
        expenses = ExpenseRepository(db)
        categories = CategoryRepository(db)
        food = (categories.create("Alimentari", 4, "cart") as CreateCategoryResult.Created).id
        fun_ = (categories.create("Svago", 9, "star") as CreateCategoryResult.Created).id
        val methods = PaymentMethodRepository(db).observeAll().first()
        cash = methods[0].id
        card = methods[1].id
        transfer = methods[2].id
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun sub(categoryId: Long, name: String) =
        (categories.createSubcategory(categoryId, name) as CreateSubcategoryResult.Created).id

    private suspend fun add(
        cents: Long,
        categoryId: Long = food,
        date: LocalDate = today,
        createdAt: Long = 1,
        subcategoryId: Long? = null,
        methodId: Long? = null,
        note: String? = null,
    ) = expenses.add(ExpenseDraft(cents, date, categoryId, subcategoryId, methodId, note), today, createdAt)

    // --- Optional fields (F2) ---

    @Test
    fun optionalFieldsAreStored() = runTest {
        val market = sub(food, "Mercato")
        val id = add(1830, subcategoryId = market, methodId = card, note = "  frutta\ne verdura ")
        val saved = expenses.get(id)!!
        assertEquals(market, saved.subcategoryId)
        assertEquals(card, saved.paymentMethodId)
        assertEquals("frutta e verdura", saved.note)
    }

    @Test
    fun blankNoteIsStoredAsNothing() = runTest {
        val id = add(100, note = "   ")
        assertNull(expenses.get(id)!!.note)
    }

    @Test(expected = IllegalArgumentException::class)
    fun subcategoryOfAnotherCategoryIsRefused() = runTest {
        val cinema = sub(fun_, "Cinema")
        add(100, categoryId = food, subcategoryId = cinema)
    }

    @Test(expected = IllegalArgumentException::class)
    fun unknownSubcategoryIsRefused() = runTest {
        add(100, subcategoryId = 999)
    }

    @Test
    fun refusedSubcategoryLeavesNothingBehind() = runTest {
        val cinema = sub(fun_, "Cinema")
        runCatching { add(100, categoryId = food, subcategoryId = cinema) }
        assertEquals(0, expenses.observeMonth(YearMonth.from(today)).first().size)
    }

    // --- Subcategories ---

    @Test
    fun subcategoryNameIsUniqueAmongTheActiveOnesOfItsCategory() = runTest {
        sub(food, "Mercato")
        assertEquals(CreateSubcategoryResult.NameTaken, categories.createSubcategory(food, " mercato "))
        // The same name in another category is fine.
        assertTrue(categories.createSubcategory(fun_, "Mercato") is CreateSubcategoryResult.Created)
    }

    @Test
    fun archivedSubcategoryFreesItsName() = runTest {
        val old = sub(food, "Mercato")
        db.sql("UPDATE subcategory SET archived = 1 WHERE id = $old")
        assertTrue(categories.createSubcategory(food, "Mercato") is CreateSubcategoryResult.Created)
    }

    @Test
    fun subcategoriesGoAtTheEndOfTheirCategory() = runTest {
        sub(food, "Mercato")
        sub(fun_, "Cinema")
        sub(food, "Panetteria")
        val ofFood = categories.observeAllSubcategories().first().filter { it.categoryId == food }
        assertEquals(listOf("Mercato" to 0, "Panetteria" to 1), ofFood.map { it.name to it.position })
    }

    @Test
    fun categoryIsCreatedWithItsSubcategoriesInOneGo() = runTest {
        val result = categories.create("Animali", 3, "pets", listOf(" Veterinario ", "Cibo"))
        val id = (result as CreateCategoryResult.Created).id
        val subs = categories.observeAllSubcategories().first().filter { it.categoryId == id }
        assertEquals(listOf("Veterinario", "Cibo"), subs.map { it.name })
        assertEquals(listOf(0, 1), subs.map { it.position })
    }

    @Test
    fun categoryWithATakenNameCreatesNoSubcategories() = runTest {
        val before = categories.observeAllSubcategories().first().size
        assertEquals(CreateCategoryResult.NameTaken, categories.create("svago", 0, "star", listOf("Cinema")))
        assertEquals(before, categories.observeAllSubcategories().first().size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun repeatedSubcategoryNamesAreRefused() = runTest {
        categories.create("Animali", 3, "pets", listOf("Cibo", "cibo "))
    }

    // --- Edit (F3) ---

    @Test
    fun editKeepsIdAndCreationMoment() = runTest {
        val id = add(1000, createdAt = 42, methodId = cash, note = "vecchia")
        val market = sub(food, "Mercato")
        val changed = expenses.update(
            id,
            ExpenseDraft(2500, today.minusDays(3), food, market, card, "nuova"),
            today,
        )
        assertTrue(changed)
        val saved = expenses.get(id)!!
        assertEquals(42L, saved.createdAt)
        assertEquals(2500L, saved.amountCents)
        assertEquals(today.minusDays(3), saved.date)
        assertEquals(market, saved.subcategoryId)
        assertEquals(card, saved.paymentMethodId)
        assertEquals("nuova", saved.note)
    }

    @Test
    fun editCanMoveAnExpenseToAnotherMonth() = runTest {
        val id = add(1000)
        expenses.update(id, ExpenseDraft(1000, LocalDate.of(2026, 10, 31), food), today)
        assertEquals(0, expenses.observeMonth(YearMonth.of(2026, 11)).first().size)
        assertEquals(listOf(id), expenses.observeMonth(YearMonth.of(2026, 10)).first().map { it.id })
    }

    @Test
    fun editCanClearTheOptionalFields() = runTest {
        val market = sub(food, "Mercato")
        val id = add(1000, subcategoryId = market, methodId = cash, note = "x")
        expenses.update(id, ExpenseDraft(1000, today, food), today)
        val saved = expenses.get(id)!!
        assertNull(saved.subcategoryId)
        assertNull(saved.paymentMethodId)
        assertNull(saved.note)
    }

    @Test
    fun editOfADeletedExpenseChangesNothing() = runTest {
        val id = add(1000)
        expenses.delete(id)
        assertFalse(expenses.update(id, ExpenseDraft(2000, today, food), today))
        assertNull(expenses.get(id))
    }

    @Test(expected = IllegalArgumentException::class)
    fun editToAFutureDateIsRefused() = runTest {
        val id = add(1000)
        expenses.update(id, ExpenseDraft(1000, today.plusDays(1), food), today)
    }

    @Test(expected = IllegalArgumentException::class)
    fun editWithASubcategoryOfAnotherCategoryIsRefused() = runTest {
        val market = sub(food, "Mercato")
        val id = add(1000, subcategoryId = market)
        // Category changed, subcategory left behind: refused.
        expenses.update(id, ExpenseDraft(1000, today, fun_, market), today)
    }

    @Test
    fun editKeepsAnArchivedCategory() = runTest {
        val id = add(1000)
        db.sql("UPDATE category SET archived = 1 WHERE id = $food")
        assertTrue(expenses.update(id, ExpenseDraft(1500, today, food), today))
        assertEquals(1500L, expenses.get(id)!!.amountCents)
    }

    // --- Delete and undo (F3) ---

    @Test
    fun undoPutsBackTheIdenticalExpense() = runTest {
        val market = sub(food, "Mercato")
        val id = add(1830, date = today.minusDays(2), createdAt = 1_700_000_000_123, subcategoryId = market, methodId = card, note = "pane")
        val before = expenses.get(id)!!

        val removed = expenses.delete(id)
        assertEquals(before, removed)
        assertNull(expenses.get(id))

        expenses.restore(removed!!)
        assertEquals(before, expenses.get(id))
    }

    @Test
    fun undoAfterAnotherExpenseKeepsBothAndTheOldId() = runTest {
        val first = add(1000, createdAt = 1)
        val removed = expenses.delete(first)!!
        // The user saves another expense before tapping Annulla.
        val second = add(2000, createdAt = 2)
        assertTrue(second > first)

        expenses.restore(removed)
        val month = expenses.observeMonth(YearMonth.from(today)).first()
        assertEquals(setOf(first, second), month.map { it.id }.toSet())
        assertEquals(removed, expenses.get(first))
    }

    @Test
    fun deletingTwiceReturnsNothingTheSecondTime() = runTest {
        val id = add(1000)
        assertEquals(id, expenses.delete(id)?.id)
        assertNull(expenses.delete(id))
    }

    // --- Most used (F9) ---

    @Test
    fun categoryUsageCountsTheLastNinetyDaysOnly() = runTest {
        // Window for 15 November: 18 August .. 15 November.
        add(100, categoryId = fun_, date = LocalDate.of(2026, 8, 18), createdAt = 10) // first day: counts
        add(100, categoryId = fun_, date = LocalDate.of(2026, 8, 17), createdAt = 11) // day before: does not
        add(100, categoryId = food, date = today, createdAt = 5)

        val usage = expenses.observeCategoryUsage(today).first()
        assertEquals(Usage(recentCount = 1, lastCreatedAt = 11), usage[fun_])
        assertEquals(Usage(recentCount = 1, lastCreatedAt = 5), usage[food])
    }

    @Test
    fun categoriesAreOfferedMostUsedFirst() = runTest {
        val home = (categories.create("Casa", 0, "home") as CreateCategoryResult.Created).id
        // Svago: 2 recent expenses; Casa: 2 recent, entered later; Alimentari: 1 recent but many old ones.
        add(100, categoryId = fun_, createdAt = 1)
        add(100, categoryId = fun_, createdAt = 2)
        add(100, categoryId = home, createdAt = 3)
        add(100, categoryId = home, createdAt = 4)
        add(100, categoryId = food, createdAt = 5)
        repeat(5) { add(100, categoryId = food, date = LocalDate.of(2026, 1, 10), createdAt = 0) }

        val ordered = orderByUse(
            categories.observeActive().first(),
            expenses.observeCategoryUsage(today).first(),
            Category::id,
            Category::position,
        )
        assertEquals(listOf(home, fun_, food), ordered.map { it.id })
    }

    @Test
    fun subcategoryUsageIgnoresExpensesWithoutSubcategory() = runTest {
        val market = sub(food, "Mercato")
        val bakery = sub(food, "Panetteria")
        add(100, subcategoryId = market, createdAt = 1)
        add(100, subcategoryId = market, createdAt = 2)
        add(100, subcategoryId = bakery, createdAt = 3)
        add(100, createdAt = 4)

        val usage = expenses.observeSubcategoryUsage(today).first()
        assertEquals(setOf(market, bakery), usage.keys)
        assertEquals(Usage(2, 2), usage[market])
        assertEquals(Usage(1, 3), usage[bakery])
    }

    @Test
    fun usageFollowsDeletionsAndUndo() = runTest {
        val id = add(100, categoryId = fun_, createdAt = 7)
        val removed = expenses.delete(id)!!
        assertNull(expenses.observeCategoryUsage(today).first()[fun_])
        expenses.restore(removed)
        assertEquals(Usage(1, 7), expenses.observeCategoryUsage(today).first()[fun_])
    }

    // --- Last used payment method (F18) ---

    @Test
    fun noExpenseWithAMethodMeansNoProposal() = runTest {
        add(100)
        assertNull(expenses.observeLastUsedPaymentMethodId().first())
    }

    @Test
    fun lastMethodIsTheOneOfTheMostRecentlyCreatedExpense() = runTest {
        add(100, methodId = cash, createdAt = 10)
        // Entered later but dated earlier: creation moment decides, not the date.
        add(100, methodId = transfer, date = today.minusDays(20), createdAt = 30)
        add(100, methodId = card, createdAt = 20)
        // The newest expense has no method: it is skipped.
        add(100, createdAt = 40)
        assertEquals(transfer, expenses.observeLastUsedPaymentMethodId().first())
    }

    @Test
    fun archivedMethodIsSkipped() = runTest {
        add(100, methodId = cash, createdAt = 10)
        add(100, methodId = card, createdAt = 20)
        db.sql("UPDATE payment_method SET archived = 1 WHERE id = $card")
        assertEquals(cash, expenses.observeLastUsedPaymentMethodId().first())
        db.sql("UPDATE payment_method SET archived = 1 WHERE id = $cash")
        assertNull(expenses.observeLastUsedPaymentMethodId().first())
    }

    @Test
    fun sameCreationMomentFallsBackToTheHigherId() = runTest {
        add(100, methodId = cash, createdAt = 10)
        add(100, methodId = card, createdAt = 10)
        assertEquals(card, expenses.observeLastUsedPaymentMethodId().first())
    }
}
