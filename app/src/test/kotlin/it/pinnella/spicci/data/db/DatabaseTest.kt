package it.pinnella.spicci.data.db

import android.content.Context
import androidx.room3.Room
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import it.pinnella.spicci.data.DefaultPaymentMethods
import it.pinnella.spicci.data.TestMethodNames
import it.pinnella.spicci.data.inMemoryDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DatabaseTest {
    private lateinit var db: AppDatabase

    @Before
    fun createDb() {
        db = inMemoryDatabase()
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun newDatabaseHasTheDefaultPaymentMethodsWithTheirTypes() = runTest {
        val methods = db.paymentMethodDao().getAll()
        assertEquals(DefaultPaymentMethods, methods.map { it.name })
        assertEquals(listOf("cash", "electronic_generic", "electronic", "electronic", "electronic"), methods.map { it.type })
        assertEquals(listOf(0, 1, 2, 3, 4), methods.map { it.position })
        assertTrue(methods.none { it.archived })
    }

    @Test
    fun seedRunsOnlyWhenTheFileIsCreated() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "seed-test.db"
        context.deleteDatabase(name)
        fun open() = Room.databaseBuilder<AppDatabase>(context, context.getDatabasePath(name).absolutePath)
            .setDriver(BundledSQLiteDriver())
            .addCallback(SeedCallback(TestMethodNames))
            .build()

        val first = open()
        assertEquals(5, first.paymentMethodDao().getAll().size)
        first.close()

        val second = open()
        assertEquals(5, second.paymentMethodDao().getAll().size)
        second.close()
        context.deleteDatabase(name)
    }

    @Test
    fun categoryWithExpensesCannotBeDeleted() = runTest {
        val categoryId = db.categoryDao().insert(category("Casa"))
        db.expenseDao().insert(expense(categoryId))

        assertConstraintFails { db.useWriterConnection { it.executeSQL("DELETE FROM category WHERE id = $categoryId") } }
        assertEquals(1, db.categoryDao().observeAll().first().size)
    }

    @Test
    fun categoryWithoutExpensesCanBeDeleted() = runTest {
        val categoryId = db.categoryDao().insert(category("Casa"))
        db.useWriterConnection { it.executeSQL("DELETE FROM category WHERE id = $categoryId") }
        assertEquals(0, db.categoryDao().count())
    }

    @Test
    fun expenseNeedsAnExistingCategory() = runTest {
        assertConstraintFails { db.expenseDao().insert(expense(categoryId = 999)) }
    }

    @Test
    fun subcategoryMustBelongToTheExpenseCategory() = runTest {
        val food = db.categoryDao().insert(category("Alimentari"))
        val fun_ = db.categoryDao().insert(category("Svago", position = 1))
        db.useWriterConnection {
            it.executeSQL("INSERT INTO subcategory (id, categoryId, name, position, archived) VALUES (10, $food, 'Mercato', 0, 0)")
        }

        // Right pair: accepted.
        db.expenseDao().insert(expense(food).copy(subcategoryId = 10))
        // Subcategory of another category: rejected by the composite foreign key.
        assertConstraintFails { db.expenseDao().insert(expense(fun_).copy(subcategoryId = 10)) }
    }

    @Test
    fun usedPaymentMethodCannotBeDeleted() = runTest {
        val categoryId = db.categoryDao().insert(category("Casa"))
        val cash = db.paymentMethodDao().getAll().first().id
        db.expenseDao().insert(expense(categoryId).copy(paymentMethodId = cash))

        assertConstraintFails { db.useWriterConnection { it.executeSQL("DELETE FROM payment_method WHERE id = $cash") } }
    }

    @Test
    fun deletingACategoryDeletesItsUnusedSubcategories() = runTest {
        val food = db.categoryDao().insert(category("Alimentari"))
        db.useWriterConnection {
            it.executeSQL("INSERT INTO subcategory (categoryId, name, position, archived) VALUES ($food, 'Mercato', 0, 0)")
            it.executeSQL("DELETE FROM category WHERE id = $food")
        }
        val left = db.useWriterConnection { connection ->
            connection.usePrepared("SELECT COUNT(*) FROM subcategory") { it.step(); it.getLong(0) }
        }
        assertEquals(0L, left)
    }

    private suspend fun assertConstraintFails(block: suspend () -> Unit) {
        try {
            block()
            fail("Expected a constraint failure")
        } catch (e: SQLiteException) {
            assertTrue(e.message.orEmpty(), e.message.orEmpty().contains("constraint", ignoreCase = true))
        }
    }

    private fun category(name: String, position: Int = 0) =
        CategoryEntity(name = name, colorIndex = 0, iconKey = "cart", position = position)

    private fun expense(categoryId: Long) =
        ExpenseEntity(amountCents = 100, dateEpochDay = 20_000, categoryId = categoryId, createdAt = 1)
}
