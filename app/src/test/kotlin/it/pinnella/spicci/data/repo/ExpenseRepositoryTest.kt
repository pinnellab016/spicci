package it.pinnella.spicci.data.repo

import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.inMemoryDatabase
import it.pinnella.spicci.domain.calc.groupByDay
import it.pinnella.spicci.domain.model.DayCategoryTotal
import it.pinnella.spicci.domain.money.formatEuro
import it.pinnella.spicci.domain.validation.ExpenseDraft
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.TimeZone
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ExpenseRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepository
    private var categoryId = 0L

    private val november = YearMonth.of(2026, 11)
    private val today = LocalDate.of(2026, 11, 30)

    @Before
    fun setUp() = runTest {
        db = inMemoryDatabase()
        expenses = ExpenseRepository(db)
        categoryId = (CategoryRepository(db).create("Alimentari", 4, "cart") as CreateCategoryResult.Created).id
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun monthIncludesFirstAndLastDayOnly() = runTest {
        add(1000, LocalDate.of(2026, 10, 31))
        add(200, LocalDate.of(2026, 11, 1))
        add(30, LocalDate.of(2026, 11, 30))
        add(4, LocalDate.of(2026, 12, 1), today = LocalDate.of(2026, 12, 1))

        assertEquals(listOf(30L, 200L), expenses.observeMonth(november).first().map { it.amountCents })
        assertEquals(listOf(1000L), expenses.observeMonth(YearMonth.of(2026, 10)).first().map { it.amountCents })
        assertEquals(listOf(4L), expenses.observeMonth(YearMonth.of(2026, 12)).first().map { it.amountCents })
    }

    @Test(expected = IllegalArgumentException::class)
    fun zeroAmountIsRefused() = runTest {
        add(0, today)
    }

    @Test(expected = IllegalArgumentException::class)
    fun futureDateIsRefused() = runTest {
        add(100, today.plusDays(1))
    }

    @Test
    fun savedExpenseComesBackIdentical() = runTest {
        val id = add(1830, LocalDate.of(2026, 11, 15), createdAt = 1_763_200_000_123)
        val saved = expenses.observeMonth(november).first().single()
        assertEquals(id, saved.id)
        assertEquals(1830L, saved.amountCents)
        assertEquals(LocalDate.of(2026, 11, 15), saved.date)
        assertEquals(categoryId, saved.categoryId)
        assertEquals(1_763_200_000_123L, saved.createdAt)
        assertEquals(null, saved.subcategoryId)
        assertEquals(null, saved.paymentMethodId)
        assertEquals(null, saved.note)
    }

    /**
     * Acceptance criterion 4: totals match a manual calculation on 50 expenses to the cent.
     * The expected values below were added up by hand, group by group, not computed by code.
     */
    @Test
    fun fiftyExpensesAddUpToTheHandWrittenTotal() = runTest {
        // Group A, two per day from the 1st to the 5th: 14.084 cents.
        //   1st 1250+399 = 1649, 2nd 2000+1 = 2001, 3rd 99+4550 = 4649, 4th 1000+785 = 1785, 5th 3333+667 = 4000
        val groupA = listOf(1250L, 399L, 2000L, 1L, 99L, 4550L, 1000L, 785L, 3333L, 667L)
        // Group B, two per day from the 6th to the 10th: 10+20+...+100 = 550 cents.
        val groupB = listOf(10L, 20L, 30L, 40L, 50L, 60L, 70L, 80L, 90L, 100L)
        // Group C, two per day from the 11th to the 15th: 12345+6789 = 19134, plus 909 x 4 = 3636 -> 22.770 cents.
        val groupC = listOf(12_345L, 6_789L, 101L, 202L, 303L, 404L, 505L, 606L, 707L, 808L)
        // Group D, two per day from the 16th to the 20th: 2599 x 5 = 12995, plus 1 x 5 -> 13.000 cents.
        val groupD = listOf(2_599L, 1L, 2_599L, 1L, 2_599L, 1L, 2_599L, 1L, 2_599L, 1L)
        // Group E, one per day from the 21st to the 30th: 199.804 cents.
        val groupE = listOf(99_999L, 50_000L, 25_000L, 12_500L, 6_250L, 3_125L, 1_563L, 781L, 391L, 195L)

        (groupA + groupB + groupC + groupD).forEachIndexed { index, cents ->
            add(cents, LocalDate.of(2026, 11, 1 + index / 2), createdAt = index.toLong())
        }
        groupE.forEachIndexed { index, cents ->
            add(cents, LocalDate.of(2026, 11, 21 + index), createdAt = 100L + index)
        }
        // Outside the month: must not count.
        add(77_777, LocalDate.of(2026, 10, 31))

        val month = expenses.observeMonth(november).first()
        val days = groupByDay(month)

        assertEquals(50, month.size)
        assertEquals(30, days.size)
        // 14.084 + 550 + 22.770 + 13.000 + 199.804 = 250.208 cents
        assertEquals(250_208L, days.sumOf { it.totalCents })
        assertEquals(250_208L, month.sumOf { it.amountCents })
        assertEquals("2.502,08\u00A0€", formatEuro(days.sumOf { it.totalCents }))

        val byDay = days.associate { it.date.dayOfMonth to it.totalCents }
        assertEquals(1_649L, byDay[1])
        assertEquals(2_001L, byDay[2])
        assertEquals(4_649L, byDay[3])
        assertEquals(1_785L, byDay[4])
        assertEquals(4_000L, byDay[5])
        assertEquals(30L, byDay[6])
        assertEquals(19_134L, byDay[11])
        assertEquals(2_600L, byDay[20])
        assertEquals(99_999L, byDay[21])
        assertEquals(195L, byDay[30])
        assertEquals("999,99\u00A0€", formatEuro(byDay.getValue(21)))
    }

    /**
     * Acceptance criterion 5: an expense of the 31st and one of the 1st stay in their months
     * when the phone's time zone changes between writing and reading.
     */
    @Test
    fun timeZoneChangeDoesNotMoveExpensesBetweenMonths() = runTest {
        val original = TimeZone.getDefault()
        try {
            // Written in Rome, 30 minutes after midnight on 1 November (still 31 October in UTC).
            TimeZone.setDefault(TimeZone.getTimeZone("Europe/Rome"))
            val romeClock = Clock.fixed(Instant.parse("2026-10-31T23:30:00Z"), ZoneId.of("Europe/Rome"))
            val romeToday = LocalDate.now(romeClock)
            assertEquals(LocalDate.of(2026, 11, 1), romeToday)
            add(3100, LocalDate.of(2026, 10, 31), today = romeToday, createdAt = romeClock.millis())
            add(100, romeToday, today = romeToday, createdAt = romeClock.millis())

            // Read on the other side of the world, where it is still 31 October / already 2 November.
            for (zone in listOf("Pacific/Pago_Pago", "Pacific/Kiritimati", "America/Los_Angeles", "UTC")) {
                TimeZone.setDefault(TimeZone.getTimeZone(zone))
                val october = expenses.observeMonth(YearMonth.of(2026, 10)).first()
                val novemberExpenses = expenses.observeMonth(november).first()
                assertEquals(zone, listOf(LocalDate.of(2026, 10, 31)), october.map { it.date })
                assertEquals(zone, listOf(3100L), october.map { it.amountCents })
                assertEquals(zone, listOf(LocalDate.of(2026, 11, 1)), novemberExpenses.map { it.date })
                assertEquals(zone, listOf(100L), novemberExpenses.map { it.amountCents })
            }
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun totalsPerDayAndCategoryCoverTheMonthRangeAndIncludeArchived() = runTest {
        val categories = CategoryRepository(db)
        val other = (categories.create("Casa", 8, "home") as CreateCategoryResult.Created).id
        add(1, LocalDate.of(2026, 9, 30))
        add(10, LocalDate.of(2026, 10, 1))
        add(20, LocalDate.of(2026, 10, 1))
        expenses.add(ExpenseDraft(300, LocalDate.of(2026, 10, 1), other), today, 0)
        add(4_000, LocalDate.of(2026, 11, 30))
        add(50_000, LocalDate.of(2026, 12, 1), today = LocalDate.of(2026, 12, 1))
        categories.archive(categoryId)

        val totals = expenses.observeDayCategoryTotals(YearMonth.of(2026, 10), november).first()
        assertEquals(
            setOf(
                DayCategoryTotal(LocalDate.of(2026, 10, 1), categoryId, 30),
                DayCategoryTotal(LocalDate.of(2026, 10, 1), other, 300),
                DayCategoryTotal(LocalDate.of(2026, 11, 30), categoryId, 4_000),
            ),
            totals.toSet(),
        )
        assertEquals(3, totals.size)
        assertEquals(listOf(DayCategoryTotal(LocalDate.of(2026, 12, 1), categoryId, 50_000)),
            expenses.observeDayCategoryTotals(YearMonth.of(2026, 12), YearMonth.of(2026, 12)).first())
    }

    @Test
    fun expensesOfACategoryInAMonthNewestFirst() = runTest {
        val categories = CategoryRepository(db)
        val other = (categories.create("Casa", 8, "home") as CreateCategoryResult.Created).id
        val sub = (categories.createSubcategory(categoryId, "Mercato") as CreateSubcategoryResult.Created).id
        add(1, LocalDate.of(2026, 10, 31))
        val early = add(2, LocalDate.of(2026, 11, 1), createdAt = 5)
        val late = expenses.add(ExpenseDraft(3, LocalDate.of(2026, 11, 20), categoryId, sub), today, 1)
        val sameDayNewer = add(4, LocalDate.of(2026, 11, 20), createdAt = 2)
        expenses.add(ExpenseDraft(5, LocalDate.of(2026, 11, 20), other), today, 3)
        categories.archiveSubcategory(sub)

        val list = expenses.observeCategoryMonth(categoryId, november).first()
        assertEquals(listOf(sameDayNewer, late, early), list.map { it.id })
        assertEquals(sub, list[1].subcategoryId)
    }

    private suspend fun add(
        cents: Long,
        date: LocalDate,
        today: LocalDate = this.today,
        createdAt: Long = 0,
    ): Long = expenses.add(ExpenseDraft(cents, date, categoryId), today, createdAt)
}
