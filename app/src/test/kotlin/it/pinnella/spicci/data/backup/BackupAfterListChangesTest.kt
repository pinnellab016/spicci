package it.pinnella.spicci.data.backup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import it.pinnella.spicci.data.TestMethodNames
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.inMemoryDatabase
import it.pinnella.spicci.data.prefs.LastExportStore
import it.pinnella.spicci.data.repo.CategoryRepository
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.repo.CreatePaymentMethodResult
import it.pinnella.spicci.data.repo.CreateSubcategoryResult
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.data.repo.ItemChange
import it.pinnella.spicci.data.repo.PaymentMethodRepository
import it.pinnella.spicci.data.testPreferences
import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.validation.ExpenseDraft
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Saving the date fails; reading works. As a full disk or a broken preferences file would do. */
internal class DateNotSaved(private val real: DataStore<Preferences>) : DataStore<Preferences> {
    override val data: Flow<Preferences> = real.data
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        throw IOException("preferences not writable")
}

/**
 * M5 and the backup: whatever the list pages can do must stay exportable (validateBackup), and the
 * file must import back identical (criterion 9). Also: an export whose date cannot be saved is
 * still an export.
 */
@RunWith(RobolectricTestRunner::class)
class BackupAfterListChangesTest {
    private val clock = Clock.fixed(Instant.parse("2026-11-30T09:00:00Z"), ZoneId.of("Europe/Rome"))
    private val today = LocalDate.of(2026, 11, 30)
    private val opened = mutableListOf<AppDatabase>()
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = inMemoryDatabase().also { opened += it }
    }

    @After
    fun tearDown() {
        opened.forEach { it.close() }
    }

    private fun export(database: AppDatabase, store: LastExportStore = LastExportStore(testPreferences())): Pair<ExportResult, ByteArray> =
        runBlocking {
            val out = ByteArrayOutputStream()
            BackupService(database, store, clock, "0.6.0", TestMethodNames).export { out } to out.toByteArray()
        }

    @Test
    fun aSequenceOfListChangesStaysExportableAndComesBackIdentical() = runBlocking {
        val categories = CategoryRepository(db)
        val methods = PaymentMethodRepository(db)
        val expenses = ExpenseRepository(db)

        // Create.
        val food = (categories.create("Alimentari", 4, "cart", listOf("Mercato", "Supermercato")) as CreateCategoryResult.Created).id
        val home = (categories.create("Casa", 8, "home") as CreateCategoryResult.Created).id
        val gym = (categories.create("Palestra", 2, "fitness", listOf("Corsi")) as CreateCategoryResult.Created).id
        val bills = (categories.createSubcategory(home, "Bollette") as CreateSubcategoryResult.Created).id
        val satispay = (methods.create(" Satispay ", PaymentGroup.Electronic) as CreatePaymentMethodResult.Created).id
        val subs = categories.observeAllSubcategories().first()
        val market = subs.first { it.name == "Mercato" }.id
        val courses = subs.first { it.name == "Corsi" }.id
        val allMethods = methods.observeAll().first()
        val cash = allMethods.first { it.name == "Contanti" }.id
        val transfer = allMethods.first { it.name == "Bonifico" }.id
        expenses.add(ExpenseDraft(1_830, today, food, market, satispay, "Frutta"), today, 1_000)
        expenses.add(ExpenseDraft(4_000, today.minusMonths(2), gym, courses, cash), today, 2_000)
        expenses.add(ExpenseDraft(12_050, today, home, bills, null), today, 3_000)

        // Rename (with spaces and another case), archive, restore, reorder.
        assertEquals(ItemChange.Done, categories.update(home, "  CASA e bollette ", 6, "bolt"))
        assertEquals(ItemChange.Done, categories.renameSubcategory(market, " mercato rionale "))
        assertEquals(ItemChange.Done, methods.rename(satispay, "Satispay app"))
        assertEquals(ItemChange.Done, categories.archive(gym))
        assertEquals(ItemChange.Done, categories.archiveSubcategory(market))
        assertEquals(ItemChange.Done, methods.archive(cash))
        assertEquals(ItemChange.Done, methods.archive(transfer))
        assertEquals(ItemChange.Done, methods.restore(transfer))
        assertTrue(categories.reorder(listOf(home, food)))
        assertTrue(methods.reorder(methods.observeAll().first().filter { !it.archived }.map { it.id }.reversed()))

        // Delete what has no expenses.
        val subOfFood = categories.observeAllSubcategories().first().first { it.name == "Supermercato" }.id
        assertEquals(ItemChange.Done, categories.deleteSubcategory(subOfFood, waitingForUndo = null))
        val empty = (categories.create("Vuota", 1, "tag", listOf("Niente")) as CreateCategoryResult.Created).id
        assertEquals(ItemChange.Done, categories.delete(empty, waitingForUndo = null))

        // Then archived items renamed with the names of active ones: allowed, the names are unique among active ones.
        assertEquals(ItemChange.Done, categories.update(gym, "Alimentari", 2, "fitness"))
        assertEquals(ItemChange.Done, categories.renameSubcategory(market, "Supermercato"))
        assertEquals(ItemChange.Done, methods.rename(cash, "Bonifico"))
        assertTrue(categories.createSubcategory(food, "Supermercato") is CreateSubcategoryResult.Created)

        // The export passes the import checks and writes the file.
        val (result, bytes) = export(db)
        assertTrue("Export refused: $result", result is ExportResult.Done)
        val file = (result as ExportResult.Done).file
        assertTrue(validateBackup(file).isEmpty())

        // Into an empty database: every table identical, ids included.
        val other = inMemoryDatabase().also { opened += it }
        val service = BackupService(other, LastExportStore(testPreferences()), clock, "0.6.0", TestMethodNames)
        val check = service.check { ByteArrayInputStream(bytes) }
        assertTrue("Import check: $check", check is ImportCheck.Ready)
        assertTrue(service.import((check as ImportCheck.Ready).file))
        val a = db.backupDao()
        val b = other.backupDao()
        assertEquals(a.categories(), b.categories())
        assertEquals(a.subcategories(), b.subcategories())
        assertEquals(a.paymentMethods(), b.paymentMethods())
        assertEquals(a.budgets(), b.budgets())
        assertEquals(a.expenses(), b.expenses())
        // And the second export of the imported data is the same file.
        assertArrayEquals(bytes, export(other).second)
    }

    @Test
    fun anExportWhoseDateCannotBeSavedIsStillDoneAndKeepsTheFile() = runBlocking {
        val id = (CategoryRepository(db).create("Casa", 0, "home") as CreateCategoryResult.Created).id
        ExpenseRepository(db).add(ExpenseDraft(500, today, id), today, 1)
        val preferences = testPreferences()
        val readable = LastExportStore(preferences)
        readable.set(1_000L)
        val (result, bytes) = export(db, LastExportStore(DateNotSaved(preferences)))
        assertTrue(result is ExportResult.Done)
        assertTrue(bytes.isNotEmpty())
        // The date keeps its previous value, as after an import whose date could not be saved.
        assertEquals(1_000L, readable.lastExportMillis.first())
    }
}
