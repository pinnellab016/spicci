package it.pinnella.spicci.domain.calc

import it.pinnella.spicci.domain.model.Budget
import it.pinnella.spicci.domain.model.DayCategoryTotal
import it.pinnella.spicci.domain.model.Expense
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportsTest {
    private val nov = YearMonth.of(2026, 11)

    private fun t(day: Int, category: Long, cents: Long, month: YearMonth = nov) =
        DayCategoryTotal(month.atDay(day), category, cents)

    // --- Sums from the totals per (day, category) ---

    @Test
    fun sumsByCategoryDayAndMonthAllAddUpToTheSpent() {
        val totals = listOf(t(1, 1, 1_000), t(1, 2, 250), t(3, 1, 40), t(30, 2, 5), t(31, 1, 7, YearMonth.of(2026, 10)))
        assertEquals(1_302L, spentCents(totals))
        assertEquals(mapOf(1L to 1_047L, 2L to 255L), totalsByCategory(totals))
        assertEquals(1_250L, totalsByDay(totals)[nov.atDay(1)])
        assertEquals(mapOf(YearMonth.of(2026, 10) to 7L, nov to 1_295L), totalsByMonth(totals))
        assertEquals(1_295L, spentCents(totalsIn(nov, totals)))
        assertEquals(0L, spentCents(emptyList()))
    }

    @Test
    fun sumsOverflowWithAnErrorNotSilently() {
        assertThrows(ArithmeticException::class.java) { spentCents(listOf(t(1, 1, Long.MAX_VALUE), t(2, 1, 1))) }
    }

    // --- Rule 6: percentages ---

    @Test
    fun percentIsRoundedHalfUp() {
        assertEquals(66, percentRounded(65_000, 98_740)) // 65,83%
        assertEquals(1, percentRounded(5, 1_000)) // 0,5% → 1
        assertEquals(0, percentRounded(4, 1_000)) // 0,4% → 0, shown as "<1%"
        assertEquals(100, percentRounded(1_000, 1_000))
        assertEquals(50, percentRounded(1, 2))
    }

    @Test
    fun percentagesAreNotCorrectedToAddUpTo100() {
        val thirds = categoryBreakdown(mapOf(1L to 100L, 2L to 100L, 3L to 100L), emptyMap())
        assertEquals(listOf(33, 33, 33), thirds.map { it.percent })
        // 12,5% + 12,5% + 75% → 13 + 13 + 75 = 101.
        val over = categoryBreakdown(mapOf(1L to 125L, 2L to 125L, 3L to 750L), emptyMap())
        assertEquals(101, over.sumOf { it.percent })
    }

    @Test
    fun aShareThatRoundsToZeroIsBelowOnePercent() {
        val shares = categoryBreakdown(mapOf(1L to 99_600L, 2L to 400L), emptyMap())
        val small = shares.single { it.categoryId == 2L }
        assertEquals(0, small.percent)
        assertTrue(small.belowOnePercent)
        assertFalse(shares.single { it.categoryId == 1L }.belowOnePercent)
        assertFalse(CategoryShare(3, 0, 0).belowOnePercent)
    }

    @Test
    fun percentRefusesAZeroTotalOrAPartOutsideIt() {
        assertThrows(IllegalArgumentException::class.java) { percentRounded(0, 0) }
        assertThrows(IllegalArgumentException::class.java) { percentRounded(2, 1) }
        assertThrows(IllegalArgumentException::class.java) { percentRounded(-1, 1) }
    }

    // --- F12: breakdown ---

    @Test
    fun breakdownIsByAmountThenPositionThenId() {
        val totals = mapOf(1L to 500L, 2L to 900L, 3L to 500L, 4L to 500L, 5L to 0L)
        // 3 and 4 share position 0 (an archived category keeps its old one): the id decides.
        val positions = mapOf(1L to 2, 2L to 1, 3L to 0, 4L to 0)
        assertEquals(listOf(2L, 3L, 4L, 1L), categoryBreakdown(totals, positions).map { it.categoryId })
    }

    @Test
    fun breakdownLeavesOutCategoriesWithoutExpensesAndIsEmptyForAnEmptyMonth() {
        assertEquals(listOf(1L), categoryBreakdown(mapOf(1L to 10L, 2L to 0L), emptyMap()).map { it.categoryId })
        assertEquals(emptyList<CategoryShare>(), categoryBreakdown(emptyMap(), emptyMap()))
    }

    @Test
    fun aCategoryWithoutAPositionGoesAfterTheOthersWithTheSameAmount() {
        assertEquals(listOf(2L, 1L), categoryBreakdown(mapOf(1L to 10L, 2L to 10L), mapOf(2L to 5)).map { it.categoryId })
    }

    // --- F13: cumulative curve ---

    @Test
    fun aPastMonthCoversEveryDay() {
        val oct = YearMonth.of(2026, 10)
        val points = cumulativeByDay(oct, mapOf(oct.atDay(2) to 100L, oct.atDay(31) to 50L), LocalDate.of(2026, 11, 15))
        assertEquals(31, points.size)
        assertEquals(DayPoint(1, 0), points[0])
        assertEquals(DayPoint(2, 100), points[1])
        assertEquals(DayPoint(30, 100), points[29])
        assertEquals(DayPoint(31, 150), points[30])
    }

    @Test
    fun theCurrentMonthStopsAtTodayAndAddsFutureDatesToToday() {
        val totals = mapOf(nov.atDay(1) to 100L, nov.atDay(15) to 20L, nov.atDay(16) to 3L, nov.atDay(30) to 4L)
        val points = cumulativeByDay(nov, totals, LocalDate.of(2026, 11, 15))
        assertEquals(15, points.size)
        assertEquals(DayPoint(14, 100), points[13])
        // The end of the curve is what the Home shows as spent.
        assertEquals(DayPoint(15, 127), points.last())
        assertEquals(totals.values.sum(), points.last().cumulativeCents)
    }

    @Test
    fun onTheLastDayOfTheMonthTheCurveIsComplete() {
        val points = cumulativeByDay(nov, mapOf(nov.atDay(30) to 9L), LocalDate.of(2026, 11, 30))
        assertEquals(30, points.size)
        assertEquals(DayPoint(30, 9), points.last())
    }

    @Test
    fun onTheFirstDayEverythingIsInOnePoint() {
        val points = cumulativeByDay(nov, mapOf(nov.atDay(1) to 1L, nov.atDay(20) to 2L), LocalDate.of(2026, 11, 1))
        assertEquals(listOf(DayPoint(1, 3)), points)
    }

    @Test
    fun aMonthAfterTodayKeepsItsWholeTotal() {
        val points = cumulativeByDay(nov, mapOf(nov.atDay(10) to 5L), LocalDate.of(2026, 10, 31))
        assertEquals(listOf(DayPoint(1, 5)), points)
    }

    @Test
    fun anEmptyMonthIsAFlatCurve() {
        val points = cumulativeByDay(nov, emptyMap(), LocalDate.of(2026, 11, 15))
        assertTrue(points.all { it.cumulativeCents == 0L })
        assertEquals(15, points.size)
    }

    @Test
    fun totalsOutsideTheMonthAreRefused() {
        assertThrows(IllegalArgumentException::class.java) {
            cumulativeByDay(nov, mapOf(LocalDate.of(2026, 10, 31) to 1L), LocalDate.of(2026, 11, 15))
        }
    }

    // --- Rule 5: uniform pace ---

    @Test
    fun uniformPaceOfThePlanExample() {
        assertEquals(70_000L, uniformPaceCents(140_000, 15, 30))
    }

    @Test
    fun uniformPaceRoundsToTheNearestCent() {
        assertEquals(33L, uniformPaceCents(100, 10, 30)) // 33,33 → 33
        assertEquals(67L, uniformPaceCents(200, 10, 30)) // 66,67 → 67
        assertEquals(1L, uniformPaceCents(1, 14, 28)) // 0,5 → 1
        assertEquals(140_000L, uniformPaceCents(140_000, 31, 31))
        assertEquals(4_516L, uniformPaceCents(140_000, 1, 31)) // 4.516,13
    }

    @Test
    fun uniformPaceRefusesImpossibleDays() {
        assertThrows(IllegalArgumentException::class.java) { uniformPaceCents(100, 0, 30) }
        assertThrows(IllegalArgumentException::class.java) { uniformPaceCents(100, 31, 30) }
        assertThrows(IllegalArgumentException::class.java) { uniformPaceCents(0, 1, 30) }
    }

    // --- F14: 12 months ---

    @Test
    fun twelveMonthsFromDecemberToNovemberAcrossTheYear() {
        val bars = monthlyComparison(nov, emptyMap(), emptyList())
        assertEquals(12, bars.size)
        assertEquals(YearMonth.of(2025, 12), bars.first().month)
        assertEquals(nov, bars.last().month)
        assertEquals(listOf(nov), bars.filter { it.partial }.map { it.month })
        assertTrue(bars.all { it.totalCents == 0L && it.budgetCents == null })
    }

    @Test
    fun eachBarHasTheBudgetOfItsOwnMonth() {
        val budgets = listOf(Budget(YearMonth.of(2026, 3), 100_000), Budget(YearMonth.of(2026, 11), 140_000))
        val totals = mapOf(YearMonth.of(2026, 2) to 5L, YearMonth.of(2026, 10) to 146_240L, nov to 140_000L)
        val bars = monthlyComparison(nov, totals, budgets).associateBy { it.month }
        assertEquals(null, bars.getValue(YearMonth.of(2026, 2)).budgetCents) // no budget: no mark
        assertEquals(null, bars.getValue(YearMonth.of(2026, 2)).differenceFromBudgetCents)
        assertFalse(bars.getValue(YearMonth.of(2026, 2)).overBudget)
        val oct = bars.getValue(YearMonth.of(2026, 10))
        assertEquals(100_000L, oct.budgetCents)
        assertTrue(oct.overBudget)
        assertEquals(46_240L, oct.differenceFromBudgetCents)
        val current = bars.getValue(nov)
        assertEquals(140_000L, current.budgetCents)
        assertFalse(current.overBudget) // equal is not over (rule 12)
        assertEquals(0L, current.differenceFromBudgetCents)
    }

    @Test
    fun aBudgetChangedThisMonthLeavesPastBarsAlone() {
        val before = listOf(Budget(YearMonth.of(2026, 1), 140_000))
        val after = before + Budget(nov, 90_000)
        val totals = mapOf(YearMonth.of(2026, 10) to 120_000L, nov to 100_000L)
        val old = monthlyComparison(nov, totals, before)
        val new = monthlyComparison(nov, totals, after)
        assertEquals(old.dropLast(1), new.dropLast(1))
        assertTrue(new.last().overBudget)
    }

    // --- F14: change per category ---

    @Test
    fun deltasIncludeCategoriesOfEitherMonthOrderedByTheChosenMonth() {
        val current = mapOf(1L to 65_000L, 2L to 41_230L, 3L to 0L)
        val previous = mapOf(1L to 65_000L, 2L to 37_410L, 4L to 2_150L)
        val deltas = categoryDeltas(current, previous, mapOf(1L to 0, 2L to 1, 4L to 2))
        assertEquals(listOf(1L, 2L, 4L), deltas.map { it.categoryId })
        assertTrue(deltas[0].unchanged)
        assertEquals(3_820L, deltas[1].deltaCents)
        // Only in the month before: present, with 0 in the chosen month and a negative change.
        assertEquals(CategoryDelta(4, 0, 2_150), deltas[2])
        assertEquals(-2_150L, deltas[2].deltaCents)
        assertFalse(deltas[2].unchanged)
    }

    @Test
    fun aCategoryOnlyInTheChosenMonthIsAWholeIncrease() {
        val deltas = categoryDeltas(mapOf(7L to 1_600L), emptyMap(), emptyMap())
        assertEquals(listOf(CategoryDelta(7, 1_600, 0)), deltas)
        assertEquals(1_600L, deltas.single().deltaCents)
    }

    @Test
    fun deltasWithTheSameAmountFollowThePosition() {
        val deltas = categoryDeltas(mapOf(1L to 5L, 2L to 5L), mapOf(3L to 9L, 4L to 1L), mapOf(1L to 3, 2L to 1, 3L to 2, 4L to 0))
        assertEquals(listOf(2L, 1L, 4L, 3L), deltas.map { it.categoryId })
    }

    @Test
    fun noDeltasForTwoEmptyMonths() {
        assertEquals(emptyList<CategoryDelta>(), categoryDeltas(emptyMap(), emptyMap(), emptyMap()))
    }

    // --- Spese di categoria ---

    private fun expense(id: Long, cents: Long, subcategory: Long?) =
        Expense(id, cents, nov.atDay(1), categoryId = 1, subcategoryId = subcategory, paymentMethodId = null, note = null, createdAt = id)

    @Test
    fun subcategoriesByAmountWithoutSubcategoryLast() {
        val expenses = listOf(
            expense(1, 1_200, null), expense(2, 6_240, 10), expense(3, 2_450, 11),
            expense(4, 5_940, 10), expense(5, 50_000, null), expense(6, 2_450, 12),
        )
        // 11 and 12 tie: 12 has the lower position (11 may be archived with an old one).
        val totals = subcategoryTotals(expenses, mapOf(10L to 0, 11L to 2, 12L to 1))
        assertEquals(
            listOf(SubcategoryTotal(10, 12_180), SubcategoryTotal(12, 2_450), SubcategoryTotal(11, 2_450), SubcategoryTotal(null, 51_200)),
            totals,
        )
        assertEquals(totalCents(expenses), totals.sumOf { it.amountCents })
    }

    @Test
    fun noSubcategoryRowWhenEveryExpenseHasOne() {
        assertEquals(listOf(SubcategoryTotal(10, 5)), subcategoryTotals(listOf(expense(1, 5, 10)), emptyMap()))
        assertEquals(emptyList<SubcategoryTotal>(), subcategoryTotals(emptyList(), emptyMap()))
    }

    // --- Mesi: which month is chosen ---

    @Test
    fun comparisonOpensOnTheLastFinishedMonth() {
        assertEquals(YearMonth.of(2026, 10), comparisonSelection(null, nov))
        assertEquals(YearMonth.of(2025, 12), comparisonSelection(null, YearMonth.of(2026, 1)))
    }

    @Test
    fun comparisonKeepsAnyOfTheTwelveBarsIncludingTheCurrentMonth() {
        assertEquals(nov, comparisonSelection(nov, nov))
        assertEquals(YearMonth.of(2025, 12), comparisonSelection(YearMonth.of(2025, 12), nov))
    }

    @Test
    fun comparisonIgnoresAMonthOutsideTheTwelveBars() {
        assertEquals(YearMonth.of(2026, 10), comparisonSelection(YearMonth.of(2025, 11), nov))
        assertEquals(YearMonth.of(2026, 10), comparisonSelection(YearMonth.of(2026, 12), nov))
    }
}
