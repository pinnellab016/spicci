package it.pinnella.spicci.data.repo

import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.inMemoryDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CategoryRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: CategoryRepository

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        repo = CategoryRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun noCategoriesAtStart() = runTest {
        assertEquals(0, repo.count())
        assertTrue(repo.observeActive().first().isEmpty())
    }

    @Test
    fun newCategoriesGoAtTheEndWithTrimmedName() = runTest {
        val a = repo.create("  Alimentari ", 4, "cart") as CreateCategoryResult.Created
        val b = repo.create("Svago", 9, "star") as CreateCategoryResult.Created

        val active = repo.observeActive().first()
        assertEquals(listOf(a.id, b.id), active.map { it.id })
        assertEquals(listOf("Alimentari", "Svago"), active.map { it.name })
        assertEquals(listOf(0, 1), active.map { it.position })
        assertEquals(listOf(4, 9), active.map { it.colorIndex })
        assertEquals(listOf("cart", "star"), active.map { it.iconKey })
    }

    @Test
    fun sameNameIsRejectedIgnoringCaseAndSpaces() = runTest {
        repo.create("Casa", 0, "home")
        assertEquals(CreateCategoryResult.NameTaken, repo.create("casa", 1, "home"))
        assertEquals(CreateCategoryResult.NameTaken, repo.create(" CASA ", 1, "home"))
        assertEquals(1, repo.count())
    }

    @Test
    fun archivedNamesCanBeReused() = runTest {
        val old = repo.create("Casa", 0, "home") as CreateCategoryResult.Created
        db.useWriterConnection { it.executeSQL("UPDATE category SET archived = 1 WHERE id = ${old.id}") }

        assertTrue(repo.create("Casa", 1, "home") is CreateCategoryResult.Created)
        assertEquals(1, repo.observeActive().first().size)
        assertEquals(2, repo.observeAll().first().size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankNameIsRefused() = runTest {
        repo.create("   ", 0, "home")
    }

    @Test(expected = IllegalArgumentException::class)
    fun colourOutsideTheTenIsRefused() = runTest {
        repo.create("Casa", 10, "home")
    }
}
