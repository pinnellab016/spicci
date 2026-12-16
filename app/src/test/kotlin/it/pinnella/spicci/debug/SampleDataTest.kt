package it.pinnella.spicci.debug

import it.pinnella.spicci.data.TestMethodNames
import it.pinnella.spicci.data.backup.DecodeResult
import it.pinnella.spicci.data.backup.decodeBackup
import it.pinnella.spicci.data.backup.encodeBackup
import it.pinnella.spicci.data.backup.validateBackup
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleDataTest {
    private val today = LocalDate.of(2026, 11, 15)
    private val at = Instant.parse("2026-11-15T10:00:00Z")

    @Test
    fun theSampleFileIsValidAndHasTheAgreedShape() {
        val file = SampleData.backup(today, at)
        assertEquals(emptyList<Any>(), validateBackup(file))
        assertEquals(SampleData.EXPENSE_COUNT, file.expenses.size)
        val months = file.expenses.map { YearMonth.from(it.date) }.toSet()
        assertEquals(SampleData.MONTHS, months.size)
        assertEquals(YearMonth.from(today), months.max())
        assertTrue("An expense after today", file.expenses.none { it.date.isAfter(today) })
        assertTrue(file.categories.any { it.archived })
        assertTrue(file.subcategories.any { it.archived })
        assertTrue(file.paymentMethods.any { it.archived })
        // Archived items are really used: their expenses count everywhere (rule 9).
        val archivedCategories = file.categories.filter { it.archived }.map { it.id }.toSet()
        assertTrue(file.expenses.any { it.categoryId in archivedCategories })
        assertTrue(file.expenses.any { it.paymentMethodId == null })
    }

    @Test
    fun sameDayGivesTheSameFile() {
        assertEquals(SampleData.backup(today, at), SampleData.backup(today, at))
    }

    /**
     * Not a check: writes the file the Maestro flow 10 imports on the release APK (the release has no
     * "Dati di prova"). Dates run up to the day the test runs, so the file suits the phone right away.
     */
    @Test
    fun writesTheFileForMaestro() {
        val file = SampleData.backup(LocalDate.now(), Instant.now().let { Instant.ofEpochMilli(it.toEpochMilli()) }, "maestro")
        val bytes = encodeBackup(file)
        assertEquals(DecodeResult.Decoded(file), decodeBackup(bytes, TestMethodNames))
        File("build/maestro").apply { mkdirs() }.resolve("spicci-5000.json").writeBytes(bytes)
    }
}
