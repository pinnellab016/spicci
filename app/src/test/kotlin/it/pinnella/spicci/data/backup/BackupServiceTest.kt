package it.pinnella.spicci.data.backup

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import it.pinnella.spicci.data.TestMethodNames
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.db.BudgetEntity
import it.pinnella.spicci.data.db.CategoryEntity
import it.pinnella.spicci.data.db.ExpenseEntity
import it.pinnella.spicci.data.db.PaymentMethodEntity
import it.pinnella.spicci.data.db.SubcategoryEntity
import it.pinnella.spicci.data.inMemoryDatabase
import it.pinnella.spicci.data.prefs.LastExportStore
import it.pinnella.spicci.data.repo.BudgetRepository
import it.pinnella.spicci.data.repo.CategoryRepository
import it.pinnella.spicci.data.repo.CreateCategoryResult
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.data.sql
import it.pinnella.spicci.data.testPreferences
import it.pinnella.spicci.domain.validation.ExpenseDraft
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileDescriptor
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Every table, ids and creation moments included: what "identical data" means for criterion 9. */
private data class Tables(
    val categories: List<CategoryEntity>,
    val subcategories: List<SubcategoryEntity>,
    val paymentMethods: List<PaymentMethodEntity>,
    val budgets: List<BudgetEntity>,
    val expenses: List<ExpenseEntity>,
)

@RunWith(RobolectricTestRunner::class)
class BackupServiceTest {
    private val clock = Clock.fixed(Instant.parse("2026-11-29T10:15:30.789123Z"), ZoneId.of("Europe/Rome"))
    private lateinit var db: AppDatabase
    private lateinit var lastExport: LastExportStore
    private lateinit var service: BackupService
    private val opened = mutableListOf<AppDatabase>()

    @Before
    fun setUp() {
        db = newDatabase()
        lastExport = LastExportStore(testPreferences())
        service = BackupService(db, lastExport, clock, appVersion = "0.5.0", methodNames = TestMethodNames)
    }

    @After
    fun tearDown() {
        opened.forEach { it.close() }
    }

    private fun newDatabase(): AppDatabase = inMemoryDatabase().also { opened += it }

    private fun tables(database: AppDatabase = db): Tables = runBlocking {
        val dao = database.backupDao()
        Tables(dao.categories(), dao.subcategories(), dao.paymentMethods(), dao.budgets(), dao.expenses())
    }

    private fun lastExportMillis(): Long? = runBlocking { lastExport.lastExportMillis.first() }

    /** Data entered through the app's repositories, plus what M5 screens will make (archived rows). */
    private fun fillThroughTheApp() = runBlocking {
        val categories = CategoryRepository(db)
        val expenses = ExpenseRepository(db)
        val groceries = (categories.create("Alimentari", 4, "cart", listOf("Supermercato", "Mercato")) as CreateCategoryResult.Created).id
        val leisure = (categories.create("Svago", 9, "star", listOf("Cinema")) as CreateCategoryResult.Created).id
        val old = (categories.create("Palestra", 2, "fitness", listOf("Corsi")) as CreateCategoryResult.Created).id
        val subs = db.backupDao().subcategories()
        val supermarket = subs.first { it.name == "Supermercato" }.id
        val courses = subs.first { it.name == "Corsi" }.id
        val today = LocalDate.of(2026, 11, 29)
        expenses.add(ExpenseDraft(1_250, LocalDate.of(2026, 11, 16), groceries, supermarket, 2, "Pane e latte"), today, millis("2026-11-16T09:00:00.123Z"))
        expenses.add(ExpenseDraft(900, LocalDate.of(2026, 11, 13), leisure, null, null, null), today, millis("2026-11-13T20:31:07.456Z"))
        expenses.add(ExpenseDraft(4_000, LocalDate.of(2026, 8, 3), old, courses, 3, "Iscrizione"), today, millis("2026-08-03T07:00:00.999Z"))
        expenses.add(ExpenseDraft(99_999_999, LocalDate.of(2026, 10, 31), groceries, null, 1, null), today, millis("2026-10-31T23:59:59.001Z"))
        // Archived category, subcategory and method (no screen for them until M5).
        db.sql("UPDATE category SET archived = 1 WHERE id = $old")
        db.sql("UPDATE subcategory SET archived = 1 WHERE name = 'Mercato'")
        db.sql("UPDATE payment_method SET archived = 1 WHERE name = 'Bonifico'")
        val budgets = BudgetRepository(db)
        budgets.setFromCurrentMonth(100_000, LocalDate.of(2026, 8, 1))
        budgets.setFromCurrentMonth(120_000, LocalDate.of(2026, 10, 1))
        budgets.setFromCurrentMonth(140_000, LocalDate.of(2026, 11, 1))
    }

    private fun exportToBytes(target: AppDatabase = db, store: LastExportStore = lastExport): ByteArray = runBlocking {
        val out = ByteArrayOutputStream()
        val result = BackupService(target, store, clock, "0.5.0", TestMethodNames).export { out }
        assertTrue("Export failed", result is ExportResult.Done)
        out.toByteArray()
    }

    private fun check(bytes: ByteArray): ImportCheck = runBlocking { service.check { ByteArrayInputStream(bytes) } }

    private fun importBytes(bytes: ByteArray): Boolean = runBlocking {
        val check = service.check { ByteArrayInputStream(bytes) }
        check is ImportCheck.Ready && service.import(check.file)
    }

    // --- Criterion 9: export, empty database, import: identical tables ---

    @Test
    fun roundTripGivesIdenticalTables() {
        fillThroughTheApp()
        val before = tables()
        val bytes = exportToBytes()

        // A new install: empty database (only the seeded methods), another preferences file.
        val fresh = newDatabase()
        val freshStore = LastExportStore(testPreferences())
        val freshService = BackupService(fresh, freshStore, clock, "0.5.0", TestMethodNames)
        val ready = runBlocking { freshService.check { ByteArrayInputStream(bytes) } }
        assertTrue("$ready", ready is ImportCheck.Ready)
        assertTrue(runBlocking { freshService.import((ready as ImportCheck.Ready).file) })

        val after = tables(fresh)
        assertEquals(before, after)
        // Milliseconds of createdAt are back, not rounded to the second.
        assertEquals(123L, after.expenses.first { it.amountCents == 1_250L }.createdAt % 1000)
        assertEquals(listOf(true), after.categories.filter { it.name == "Palestra" }.map { it.archived })
        // The last export of the new install is the moment of the file (to the millisecond).
        assertEquals(Instant.parse("2026-11-29T10:15:30.789Z").toEpochMilli(), runBlocking { freshStore.lastExportMillis.first() })
    }

    @Test
    fun roundTripOfTheSampleFile() {
        val sample = sampleBackup()
        assertTrue(runBlocking { service.import(sample) })
        val bytes = exportToBytes()
        val decoded = (decodeBackup(bytes, TestMethodNames) as DecodeResult.Decoded).file
        // The same file back, except for the moment and version of the new export.
        assertEquals(sample.copy(exportedAt = decoded.exportedAt, appVersion = decoded.appVersion), decoded)
    }

    @Test
    fun importReplacesEverythingAndDoesNotSeedTheDefaultMethods() {
        fillThroughTheApp()
        val sample = sampleBackup()
        assertTrue(runBlocking { service.import(sample) })
        val after = tables()
        assertEquals(listOf("Contanti", "Carta", "Pagamento elettronico", "Satispay"), after.paymentMethods.map { it.name })
        assertEquals(sample.expenses.map { it.id }, after.expenses.map { it.id })
        assertEquals(sample.categories.map { it.id }, after.categories.map { it.id })
        assertEquals(listOf(202609, 202611, 202701), after.budgets.map { it.validFromMonth })
    }

    @Test
    fun emptyFileImportsAndEmptiesTheApp() {
        fillThroughTheApp()
        val check = check(encodeBackup(emptyBackup()))
        assertTrue(check is ImportCheck.Ready)
        assertEquals(0, (check as ImportCheck.Ready).file.expenses.size)
        assertTrue(runBlocking { service.import(check.file) })
        // The generic electronic method is in every valid file (F25): it is all that is left.
        val generic = PaymentMethodEntity(3, "Pagamento elettronico", "electronic_generic", position = 1, archived = false)
        assertEquals(Tables(emptyList(), emptyList(), listOf(generic), emptyList(), emptyList()), tables())
    }

    @Test
    fun exportWithoutExpensesIsAllowed() {
        val decoded = (decodeBackup(exportToBytes(), TestMethodNames) as DecodeResult.Decoded).file
        assertEquals(0, decoded.counts.expenses)
        assertEquals(0L, decoded.expensesTotalCents)
        assertEquals(5, decoded.counts.paymentMethods)
    }

    /** New ids after an import continue above the imported ones: no clash with the file's ids. */
    @Test
    fun newExpensesAfterAnImportGetFreshIds() = runBlocking {
        service.import(sampleBackup())
        val id = ExpenseRepository(db).add(ExpenseDraft(500, LocalDate.of(2026, 11, 29), 1), LocalDate.of(2026, 11, 29), 1)
        assertTrue("id $id", id > 9)
    }

    // --- Export ---

    @Test
    fun exportWritesTheFileAndThenTheDate() {
        fillThroughTheApp()
        assertNull(lastExportMillis())
        val bytes = exportToBytes()
        val file = (decodeBackup(bytes, TestMethodNames) as DecodeResult.Decoded).file
        // Milliseconds only: the microseconds of the clock are dropped, so the file reads back identical.
        assertEquals(Instant.parse("2026-11-29T10:15:30.789Z"), file.exportedAt)
        assertEquals(file.exportedAt.toEpochMilli(), lastExportMillis())
        assertEquals("0.5.0", file.appVersion)
        assertEquals(4, file.counts.expenses)
        assertEquals(1_250L + 900 + 4_000 + 99_999_999, file.expensesTotalCents)
    }

    @Test
    fun fileNameHasTodaysDate() {
        assertEquals("spicci-backup-2026-11-29.json", service.fileName())
        val lateEvening = Clock.fixed(Instant.parse("2026-11-29T23:30:00Z"), ZoneId.of("Europe/Rome"))
        assertEquals("spicci-backup-2026-11-30.json", BackupService(db, lastExport, lateEvening, "x", TestMethodNames).fileName())
    }

    @Test
    fun failedOpenLeavesTheDateUnchanged() = runBlocking {
        lastExport.set(1_000L)
        val result = service.export { throw IOException("no space") }
        assertEquals(ExportResult.Failed, result)
        assertEquals(1_000L, lastExportMillis())
    }

    @Test
    fun writeFailingHalfWayLeavesTheDateUnchanged() = runBlocking {
        fillThroughTheApp()
        val broken = object : OutputStream() {
            var written = 0
            override fun write(b: Int) {
                if (++written > 100) throw IOException("disk full")
            }
        }
        assertEquals(ExportResult.Failed, service.export { broken })
        assertNull(lastExportMillis())
    }

    /** Data that would not import back (here a budget of 0 written behind the app's back) is never written. */
    @Test
    fun dataThatWouldNotImportBackIsNotWritten() = runBlocking {
        db.sql("INSERT INTO budget (validFromMonth, amountCents) VALUES (202611, 0)")
        var opened = false
        val result = service.export {
            opened = true
            ByteArrayOutputStream()
        }
        assertTrue(result is ExportResult.NotExportable)
        // The reason names the row to blame.
        assertTrue((result as ExportResult.NotExportable).reason.contains("BudgetOutOfRange"))
        assertFalse(opened)
        assertNull(lastExportMillis())
    }

    /**
     * Cloud providers often give a pipe, which cannot be synced to disk (SyncFailedException). The
     * bytes are written all the same: the export is done and the date moves on. A file stream on an
     * invalid descriptor fails the sync in the same way.
     */
    @Test
    fun streamThatCannotBeSyncedStillExports() = runBlocking {
        fillThroughTheApp()
        val received = ByteArrayOutputStream()
        val pipeLike = object : FileOutputStream(FileDescriptor()) {
            override fun write(b: Int) = received.write(b)

            override fun write(b: ByteArray) = received.write(b, 0, b.size)

            override fun write(b: ByteArray, off: Int, len: Int) = received.write(b, off, len)

            override fun flush() = Unit

            override fun close() = Unit
        }
        val result = service.export { pipeLike }
        assertTrue(result is ExportResult.Done)
        assertArrayEquals(encodeBackup((result as ExportResult.Done).file), received.toByteArray())
        assertEquals(result.file.exportedAt.toEpochMilli(), lastExportMillis())
    }

    @Test
    fun exportTruncatesALongerFile() = runBlocking {
        val target = File.createTempFile("spicci-backup-", ".json").apply { deleteOnExit() }
        target.writeText("x".repeat(200_000))
        // The app's own opener, with the "wt" mode of the content resolver.
        val documents = BackupDocuments.of(ApplicationProvider.getApplicationContext<Context>().contentResolver)
        val result = service.export { documents.openForWriting(Uri.fromFile(target)) }
        assertTrue(result is ExportResult.Done)
        val written = target.readBytes()
        assertTrue(decodeBackup(written, TestMethodNames) is DecodeResult.Decoded)
        assertArrayEquals(encodeBackup((result as ExportResult.Done).file), written)
    }

    // --- Files of 1.1.1 (schema version 1) ---

    @Test
    fun aVersion1FileIsImportedWithTheSameExpensesAndExportedAsVersion2() {
        fillThroughTheApp()
        assertTrue(importBytes(version1Json().bytes()))
        val sample = sampleBackup()
        val imported = tables()
        assertEquals(sample.expenses.map { listOf(it.id, it.amountCents, it.paymentMethodId) }, imported.expenses.sortedBy { it.id }.map { listOf(it.id, it.amountCents, it.paymentMethodId) })
        assertEquals(setOf("cash", "electronic", "electronic_generic"), imported.paymentMethods.map { it.type }.toSet())
        assertEquals(5, imported.paymentMethods.size)
        // From here on it is a version 2 backup like any other.
        val again = exportToBytes()
        assertTrue(importBytes(again))
        assertEquals(imported, tables())
    }

    // --- Criterion 10: refused files, data untouched ---

    private fun assertRefusedAndUntouched(bytes: ByteArray, expected: (ImportCheck) -> Boolean = { it is ImportCheck.Invalid }) {
        val before = tables()
        val dateBefore = lastExportMillis()
        val check = check(bytes)
        assertTrue("Unexpected $check", expected(check))
        assertEquals(before, tables())
        assertEquals(dateBefore, lastExportMillis())
    }

    private fun validJson(): JsonObject = Json.parseToJsonElement(encodeBackup(sampleBackup()).decodeToString()).jsonObject

    private fun JsonObject.with(key: String, value: kotlinx.serialization.json.JsonElement?): JsonObject =
        JsonObject(toMutableMap().apply { if (value == null) remove(key) else put(key, value) })

    private fun JsonObject.withRow(table: String, index: Int = 0, change: (JsonObject) -> JsonObject): JsonObject {
        val rows = (getValue(table) as JsonArray).toMutableList()
        rows[index] = change(rows[index].jsonObject)
        return with(table, JsonArray(rows))
    }

    private fun JsonObject.bytes() = toString().toByteArray()

    @Test
    fun everyDamagedFileIsRefusedWithoutTouchingTheData() {
        fillThroughTheApp()
        lastExport.let { runBlocking { it.set(42L) } }
        val good = encodeBackup(sampleBackup())
        val json = validJson()
        val damaged: Map<String, ByteArray> = mapOf(
            "truncated" to good.copyOf(good.size / 2),
            "not JSON" to "ciao".toByteArray(),
            "unknown key" to json.with("conti", JsonArray(emptyList())).bytes(),
            "missing key" to json.with("budgets", null).bytes(),
            "wrong format" to json.with("format", JsonPrimitive("excel")).bytes(),
            "count wrong" to json.with("counts", json.getValue("counts").jsonObject.with("expenses", JsonPrimitive(5))).bytes(),
            "total wrong" to json.with("expensesTotalCents", JsonPrimitive(1)).bytes(),
            "duplicate id" to json.withRow("expenses", 1) { it.with("id", JsonPrimitive(1)) }.bytes(),
            "missing category" to json.withRow("expenses") { it.with("categoryId", JsonPrimitive(99)) }.bytes(),
            "missing method" to json.withRow("expenses") { it.with("paymentMethodId", JsonPrimitive(99)) }.bytes(),
            "subcategory of another category" to json.withRow("expenses") { it.with("subcategoryId", JsonPrimitive(2)) }.bytes(),
            "amount 0" to amountFile(0),
            "amount negative" to amountFile(-1_250),
            "amount over the limit" to amountFile(100_000_000),
            "amount with decimals" to json.withRow("expenses") { it.with("amountCents", JsonPrimitive(12.5)) }.bytes(),
            "amount as text" to json.withRow("expenses") { it.with("amountCents", JsonPrimitive("1250")) }.bytes(),
            "budget 0" to budgetFile(0),
            "budget over the limit" to budgetFile(100_000_000),
            "budget twice in a month" to json.withRow("budgets", 1) { it.with("validFrom", JsonPrimitive("2026-09")) }.bytes(),
            "non-existent date" to json.withRow("expenses") { it.with("date", JsonPrimitive("2026-02-30")) }.bytes(),
            "non-existent month" to json.withRow("budgets") { it.with("validFrom", JsonPrimitive("2026-13")) }.bytes(),
            "colorIndex 10" to json.withRow("categories") { it.with("colorIndex", JsonPrimitive(10)) }.bytes(),
            "active names repeated" to json.withRow("categories") { it.with("name", JsonPrimitive("svago")) }.bytes(),
            "unknown method type" to json.withRow("paymentMethods") { it.with("type", JsonPrimitive("crypto")) }.bytes(),
            "no generic method" to json.withRow("paymentMethods", 2) { it.with("type", JsonPrimitive("electronic")) }.bytes(),
            "two generic methods" to json.withRow("paymentMethods", 1) { it.with("type", JsonPrimitive("electronic_generic")) }.bytes(),
            "generic method archived" to json.withRow("paymentMethods", 2) { it.with("archived", JsonPrimitive(true)) }.bytes(),
            "version 1 with types" to json.with("schemaVersion", JsonPrimitive(1)).bytes(),
            "version 1, count wrong" to version1Json().let {
                it.with("counts", it.getValue("counts").jsonObject.with("paymentMethods", JsonPrimitive(5)))
            }.bytes(),
            "note on two lines" to json.withRow("expenses") { it.with("note", JsonPrimitive("Pane\nlatte")) }.bytes(),
        )
        for ((name, bytes) in damaged) {
            val before = tables()
            val check = check(bytes)
            assertTrue("$name: $check", check is ImportCheck.Invalid)
            assertEquals(name, before, tables())
            assertEquals(name, 42L, lastExportMillis())
        }
    }

    /** A valid file with one changed amount, counts and total kept consistent: only the amount is wrong. */
    private fun amountFile(cents: Long): ByteArray {
        val sample = sampleBackup()
        return encodeBackup(sample.copy(expenses = sample.expenses.mapIndexed { i, e -> if (i == 0) e.copy(amountCents = cents) else e }).withCountsAndTotal())
    }

    private fun budgetFile(cents: Long): ByteArray {
        val sample = sampleBackup()
        return encodeBackup(sample.copy(budgets = sample.budgets.mapIndexed { i, b -> if (i == 0) b.copy(amountCents = cents) else b }))
    }

    @Test
    fun newerVersionIsRefusedWithItsOwnOutcome() {
        fillThroughTheApp()
        assertRefusedAndUntouched(validJson().with("schemaVersion", JsonPrimitive(3)).bytes()) { it == ImportCheck.NewerVersion }
    }

    @Test
    fun fileOverTheSizeLimitIsRefusedWithoutReadingItAll() {
        fillThroughTheApp()
        var read = 0L
        val endless = object : InputStream() {
            override fun read(): Int = ' '.code.also { read++ }
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                b.fill(' '.code.toByte(), off, off + len)
                read += len
                return len
            }
        }
        val before = tables()
        val check = runBlocking { service.check { endless } }
        assertEquals(ImportCheck.TooLarge, check)
        assertEquals(before, tables())
        assertTrue("read $read bytes", read <= MAX_BACKUP_BYTES + 64 * 1024)
    }

    @Test
    fun sizeLimitIsTenMegabytesExactly() {
        assertEquals(MAX_BACKUP_BYTES, readAtMost(ByteArrayInputStream(ByteArray(MAX_BACKUP_BYTES)), MAX_BACKUP_BYTES)?.size)
        assertNull(readAtMost(ByteArrayInputStream(ByteArray(MAX_BACKUP_BYTES + 1)), MAX_BACKUP_BYTES))
    }

    @Test
    fun unreadableFile() {
        val check = runBlocking { service.check { throw IOException("gone") } }
        assertEquals(ImportCheck.Unreadable, check)
    }

    /** Criterion 10: an error half way through the write transaction rolls everything back. */
    @Test
    fun errorInTheMiddleOfTheImportChangesNothing() = runBlocking {
        fillThroughTheApp()
        lastExport.set(42L)
        val before = tables()
        // Categories, subcategories, methods, budgets and some expenses are already written when this fires.
        db.sql("CREATE TRIGGER fail_mid_import BEFORE INSERT ON expense WHEN NEW.id = 7 BEGIN SELECT RAISE(ABORT, 'injected'); END")
        val sample = sampleBackup()
        assertEquals(emptyList<BackupIssue>(), validateBackup(sample))
        assertFalse(service.import(sample))
        assertEquals(before, tables())
        assertEquals(42L, lastExportMillis())
        // Once the cause is gone, the same file imports.
        db.sql("DROP TRIGGER fail_mid_import")
        assertTrue(service.import(sample))
    }

    @Test
    fun importRefusesAFileThatWasNotValidated() = runBlocking {
        fillThroughTheApp()
        val before = tables()
        val sample = sampleBackup()
        val bad = sample.copy(expenses = sample.expenses.map { it.copy(categoryId = 99) })
        assertFalse(service.import(bad))
        assertEquals(before, tables())
    }

    @Test
    fun dateAfterImportIsTheFilesMoment() = runBlocking {
        lastExport.set(1L)
        val sample = sampleBackup().copy(exportedAt = Instant.parse("2026-11-03T18:30:00.250Z"))
        assertTrue(service.import(sample))
        assertEquals(Instant.parse("2026-11-03T18:30:00.250Z").toEpochMilli(), lastExportMillis())
    }
}
