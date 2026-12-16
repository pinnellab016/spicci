package it.pinnella.spicci.data.db

import android.content.Context
import androidx.room3.Room
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import it.pinnella.spicci.data.TestMethodNames
import it.pinnella.spicci.data.backup.BackupService
import it.pinnella.spicci.data.backup.ExportResult
import it.pinnella.spicci.data.prefs.LastExportStore
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.data.repo.monthKey
import it.pinnella.spicci.data.testPreferences
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The file of a 1.1.1 phone opened by 1.2.0. The version 1 file is built from the exported schema 1.json, and
 * Room itself compares the migrated file with version 2 on opening: a difference would throw.
 */
@RunWith(RobolectricTestRunner::class)
class Migration1To2Test {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val file: File = context.getDatabasePath("migration-test.db")
    private var opened: AppDatabase? = null

    @Before
    fun createFolder() {
        file.parentFile!!.mkdirs()
        deleteFile()
    }

    @After
    fun tearDown() {
        opened?.close()
        deleteFile()
    }

    private fun deleteFile() = listOf("", "-wal", "-shm", "-journal", ".lck").forEach { File(file.path + it).delete() }

    private fun <T> raw(block: (SQLiteConnection) -> T): T {
        val connection = BundledSQLiteDriver().open(file.path)
        return try {
            block(connection)
        } finally {
            connection.close()
        }
    }

    private fun createVersion1(vararg statements: String) = raw { connection ->
        val schema = Json.parseToJsonElement(File("schemas/it.pinnella.spicci.data.db.AppDatabase/1.json").readText())
            .jsonObject.getValue("database").jsonObject
        for (entity in schema.getValue("entities").jsonArray.map { it.jsonObject }) {
            val table = entity.text("tableName")
            val indices = entity["indices"]?.jsonArray.orEmpty().map { it.jsonObject }
            (listOf(entity) + indices).forEach { connection.execSQL(it.text("createSql").replace("\${TABLE_NAME}", table)) }
        }
        schema.getValue("setupQueries").jsonArray.forEach { connection.execSQL(it.jsonPrimitive.content) }
        connection.execSQL("PRAGMA user_version = 1")
        statements.forEach { connection.execSQL(it) }
    }

    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content

    private fun open(migration: Migration = Migration1To2(TestMethodNames)): AppDatabase =
        Room.databaseBuilder<AppDatabase>(context, file.path)
            .setDriver(BundledSQLiteDriver())
            .addCallback(SeedCallback(TestMethodNames))
            .addMigrations(migration)
            .build().also { opened = it }

    private fun day(text: String) = LocalDate.parse(text).toEpochDay()

    private val usedPhone = arrayOf(
        "INSERT INTO category VALUES (1, 'Alimentari', 4, 'cart', 0, 0), (2, 'Palestra', 2, 'fitness', 1, 1)",
        "INSERT INTO subcategory VALUES (1, 1, 'Mercato', 0, 0)",
        // Renamed cash, an archived method with expenses, one added by the user, id 3 deleted in the past.
        "INSERT INTO payment_method VALUES (1, 'Contanti casa', 1, 0), (2, 'Carta cashback', 0, 0), (4, 'Satispay', 2, 0), (5, 'Bonifico', 7, 1)",
        "INSERT INTO budget VALUES (${monthKey(YearMonth.of(2026, 11))}, 140000)",
        "INSERT INTO expense VALUES " +
            "(1, 1250, ${day("2026-11-16")}, 1, 1, 1, 'Pane', 1000), (2, 900, ${day("2026-11-16")}, 1, NULL, 2, NULL, 2000), " +
            "(3, 4000, ${day("2026-11-03")}, 2, NULL, 5, NULL, 3000), (8, 77, ${day("2026-11-01")}, 1, NULL, NULL, NULL, 4000), " +
            "(9, 99999999, ${day("2026-10-31")}, 1, NULL, 4, NULL, 5000)",
    )

    private val expenseRows = { connection: SQLiteConnection ->
        connection.prepare("SELECT * FROM expense ORDER BY id").use { row ->
            buildList { while (row.step()) add((0 until row.getColumnCount()).map { if (row.isNull(it)) null else row.getText(it) }) }
        }
    }

    @Test
    fun methodsGetATypeAndNoExpenseChanges() {
        createVersion1(*usedPhone)
        val before = raw(expenseRows)
        val db = open()
        runBlocking {
            assertEquals(
                setOf(
                    PaymentMethodEntity(1, "Contanti casa", "cash", 0, false),
                    PaymentMethodEntity(3, "Pagamento elettronico", "electronic_generic", 1, false),
                    PaymentMethodEntity(2, "Carta cashback", "electronic", 2, false),
                    PaymentMethodEntity(4, "Satispay", "electronic", 3, false),
                    PaymentMethodEntity(6, "PayPal", "electronic", 4, false),
                    PaymentMethodEntity(5, "Bonifico", "electronic", 7, true),
                ),
                db.backupDao().paymentMethods().toSet(),
            )
            val november = YearMonth.of(2026, 11)
            val totals = ExpenseRepository(db).observeDayCategoryTotals(november, november).first()
            assertEquals(1_250L + 900 + 4_000 + 77, totals.sumOf { it.amountCents })
            assertEquals(listOf(2, 1, 1), listOf(db.backupDao().categories(), db.backupDao().subcategories(), db.backupDao().budgets()).map { it.size })
        }
        db.close()
        assertEquals(before, raw(expenseRows))
        raw { connection ->
            connection.prepare("PRAGMA foreign_key_check").use { assertTrue("Broken reference", !it.step()) }
            connection.prepare("PRAGMA integrity_check").use { it.step(); assertEquals("ok", it.getText(0)) }
            connection.prepare("PRAGMA user_version").use { it.step(); assertEquals(2L, it.getLong(0)) }
        }
    }

    @Test
    fun theMigratedFileOpensAgainAndItsBackupIsValid() {
        createVersion1(*usedPhone)
        runBlocking { open().backupDao().expenses() }
        opened!!.close()
        val db = open()
        val clock = Clock.fixed(Instant.parse("2026-12-16T10:00:00Z"), ZoneId.of("Europe/Rome"))
        val result = runBlocking {
            assertEquals(6, db.backupDao().paymentMethods().size)
            BackupService(db, LastExportStore(testPreferences()), clock, "1.2.0", TestMethodNames).export { ByteArrayOutputStream() }
        }
        assertTrue("$result", result is ExportResult.Done)
    }

    @Test
    fun aPhoneWithoutExpensesGetsTheSameMethodsAsANewInstall() {
        createVersion1("INSERT INTO payment_method VALUES (1, 'Contanti', 0, 0), (2, 'Carta', 1, 0), (3, 'Bonifico', 2, 0)")
        val methods = runBlocking { open().backupDao().paymentMethods() }.sortedBy { it.position }
        assertEquals(
            listOf("Contanti" to "cash", "Pagamento elettronico" to "electronic_generic", "Carta" to "electronic", "Bonifico" to "electronic", "PayPal" to "electronic"),
            methods.map { it.name to it.type },
        )
    }

    @Test
    fun aFailureHalfwayLeavesTheOldFileAsItWas() {
        createVersion1(*usedPhone)
        val before = raw(expenseRows)
        val failing = object : Migration(1, 2) {
            override suspend fun migrate(connection: SQLiteConnection) {
                Migration1To2(TestMethodNames).migrate(connection)
                error("stopped halfway")
            }
        }
        val db = open(failing)
        try {
            runBlocking { db.backupDao().expenses() }
            fail("The migration should have failed")
        } catch (e: IllegalStateException) {
            assertTrue("$e", generateSequence<Throwable>(e) { it.cause }.any { it.message == "stopped halfway" })
        }
        db.close()
        assertEquals(before, raw(expenseRows))
        raw { connection ->
            connection.prepare("PRAGMA user_version").use { it.step(); assertEquals(1L, it.getLong(0)) }
            connection.prepare("SELECT * FROM payment_method").use { assertEquals(listOf("id", "name", "position", "archived"), it.getColumnNames()) }
        }
        // The next opening, with a migration that works, still finds everything.
        assertEquals(5, runBlocking { open().backupDao().expenses() }.size)
    }
}
