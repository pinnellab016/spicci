package it.pinnella.spicci.data.repo

import it.pinnella.spicci.data.TestMethodNames
import it.pinnella.spicci.data.backup.BackupService
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.inMemoryDatabase
import it.pinnella.spicci.data.prefs.LastExportStore
import it.pinnella.spicci.data.testPreferences
import it.pinnella.spicci.debug.SampleData
import it.pinnella.spicci.domain.calc.PaymentFilter
import it.pinnella.spicci.domain.calc.methodIdsFor
import it.pinnella.spicci.domain.model.DayCategoryTotal
import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.model.PaymentMethod
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** F26 on the 5.000 sample expenses: the filtered totals are exact parts of the unfiltered ones (criterion 8). */
@RunWith(RobolectricTestRunner::class)
class FilteredTotalsTest {
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepository
    private lateinit var methods: List<PaymentMethod>
    private val zone = ZoneId.of("Europe/Rome")
    private val today = LocalDate.of(2026, 11, 15)
    private val to = YearMonth.from(today)
    private val from = to.minusMonths(36)

    @Before
    fun setUp() = runBlocking {
        db = inMemoryDatabase()
        val clock = Clock.fixed(today.atTime(12, 0).atZone(zone).toInstant(), zone)
        val service = BackupService(db, LastExportStore(testPreferences()), clock, "test", TestMethodNames)
        check(service.import(SampleData.backup(today, clock.instant())))
        expenses = ExpenseRepository(db)
        methods = PaymentMethodRepository(db).observeAll().first()
    }

    @After
    fun tearDown() = db.close()

    private fun totals(filter: PaymentFilter): List<DayCategoryTotal> =
        runBlocking { expenses.observeDayCategoryTotals(from, to, methodIdsFor(filter, methods)).first() }

    private fun sum(vararg parts: List<DayCategoryTotal>) =
        parts.toList().flatten().groupBy { it.date to it.categoryId }.mapValues { (_, rows) -> rows.sumOf { it.amountCents } }

    private fun withoutMethod(): List<DayCategoryTotal> = runBlocking {
        db.backupDao().expenses().filter { it.paymentMethodId == null }
            .map { DayCategoryTotal(LocalDate.ofEpochDay(it.dateEpochDay), it.categoryId, it.amountCents) }
    }

    @Test
    fun cashElectronicAndWithoutMethodGiveTheWholeDayByDayAndCategoryByCategory() {
        val cash = totals(PaymentFilter.Group(PaymentGroup.Cash))
        val electronic = totals(PaymentFilter.Group(PaymentGroup.Electronic))
        val none = withoutMethod()
        assertTrue(cash.isNotEmpty() && electronic.isNotEmpty() && none.isNotEmpty())
        assertEquals(sum(totals(PaymentFilter.All)), sum(cash, electronic, none))
        assertEquals(runBlocking { db.backupDao().expenses().sumOf { it.amountCents } }, totals(PaymentFilter.All).sumOf { it.amountCents })
    }

    @Test
    fun theSingleMethodsGiveTheirGroupArchivedIncluded() {
        for (group in PaymentGroup.entries) {
            val single = methods.filter { it.type.group == group }.map { totals(PaymentFilter.Method(it.id)) }
            assertEquals(sum(totals(PaymentFilter.Group(group))), sum(*single.toTypedArray()))
        }
        val archived = methods.single { it.archived }
        assertTrue(totals(PaymentFilter.Method(archived.id)).isNotEmpty())
    }

    @Test
    fun categoryExpensesMatchTheTotalOfTheirRow() = runBlocking {
        for (filter in listOf(PaymentFilter.All, PaymentFilter.Group(PaymentGroup.Cash), PaymentFilter.Group(PaymentGroup.Electronic))) {
            val ids = methodIdsFor(filter, methods)
            val rows = expenses.observeDayCategoryTotals(to, to, ids).first().groupBy { it.categoryId }
            assertTrue(rows.isNotEmpty())
            for ((category, totals) in rows) {
                assertEquals(totals.sumOf { it.amountCents }, expenses.observeCategoryMonth(category, to, ids).first().sumOf { it.amountCents })
            }
        }
    }

    @Test
    fun noMethodsMeansNoExpensesAndNotAllOfThem() = runBlocking {
        assertTrue(expenses.observeDayCategoryTotals(from, to, emptySet()).first().isEmpty())
        val category = db.backupDao().categories().first().id
        assertTrue(expenses.observeCategoryMonth(category, to, emptySet()).first().isEmpty())
    }

    @Test
    fun theFilteredTotalsOfAllTheMonthsComeInUnderOneSecond() {
        val filter = PaymentFilter.Group(PaymentGroup.Electronic)
        val millis = (1..3).minOf {
            val start = System.nanoTime()
            totals(filter)
            (System.nanoTime() - start) / 1_000_000
        }
        assertTrue("$millis ms", millis < 1_000)
    }
}
