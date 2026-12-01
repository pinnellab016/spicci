package it.pinnella.spicci.domain.calc

import it.pinnella.spicci.domain.model.Budget
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartGeometryTest {
    private val nov = YearMonth.of(2026, 11)
    private val delta = 1e-6f

    @Test
    fun fractionIsWithinZeroAndOne() {
        assertEquals(0.5f, fractionOf(70_000, 140_000), delta)
        assertEquals(1f, fractionOf(140_000, 140_000), delta)
        assertEquals(0f, fractionOf(0, 140_000), delta)
        assertEquals(1f, fractionOf(200, 100), delta) // never out of the chart
        assertThrows(IllegalArgumentException::class.java) { fractionOf(-1, 100) }
    }

    @Test
    fun aScaleOfZeroGivesZeroInsteadOfDividingByZero() {
        assertEquals(0f, fractionOf(0, 0), delta)
        val months = monthsChartGeometry(monthlyComparison(nov, emptyMap(), emptyList()))
        assertEquals(0L, months.scaleMaxCents)
        assertTrue(months.bars.all { it.heightFraction == 0f && it.budgetFraction == null })
        val trend = trendChartGeometry(nov, cumulativeByDay(nov, emptyMap(), nov.atDay(15)), budgetCents = null)
        assertEquals(0L, trend.scaleMaxCents)
        assertTrue(trend.steps.all { it.yFraction == 0f })
        assertNull(trend.budgetFraction)
    }

    @Test
    fun categoryBarIsTheExactShareNotTheRoundedPercent() {
        val share = CategoryShare(1, 65_000, percentRounded(65_000, 98_740))
        assertEquals(65_000f / 98_740f, shareBarFraction(share, 98_740), delta)
    }

    @Test
    fun aBarOverItsBudgetIsTallerThanItsMark() {
        val totals = mapOf(YearMonth.of(2026, 10) to 150_000L, nov to 50_000L)
        val chart = monthsChartGeometry(monthlyComparison(nov, totals, listOf(Budget(nov.minusMonths(2), 100_000))))
        assertEquals(150_000L, chart.scaleMaxCents)
        val oct = chart.bars.single { it.month == YearMonth.of(2026, 10) }
        assertEquals(1f, oct.heightFraction, delta)
        assertEquals(100_000f / 150_000f, oct.budgetFraction!!, delta)
        assertTrue(oct.heightFraction > oct.budgetFraction!!)
        val current = chart.bars.single { it.month == nov }
        assertTrue(current.heightFraction < current.budgetFraction!!)
        // Months before the first budget have no mark.
        assertNull(chart.bars.first().budgetFraction)
    }

    @Test
    fun aBudgetHigherThanEveryBarSetsTheScale() {
        val chart = monthsChartGeometry(monthlyComparison(nov, mapOf(nov to 10L), listOf(Budget(nov, 140_000))))
        assertEquals(140_000L, chart.scaleMaxCents)
        assertEquals(1f, chart.bars.last().budgetFraction!!, delta)
    }

    @Test
    fun trendStepsSpanTheirDayAndTheBudgetIsTheTopWhenNotExceeded() {
        val points = cumulativeByDay(nov, mapOf(nov.atDay(1) to 46_200L, nov.atDay(15) to 52_540L), nov.atDay(15))
        val chart = trendChartGeometry(nov, points, budgetCents = 140_000)
        assertEquals(140_000L, chart.scaleMaxCents)
        assertEquals(1f, chart.budgetFraction!!, delta)
        assertEquals(15, chart.steps.size)
        val first = chart.steps.first()
        assertEquals(0f, first.xStart, delta)
        assertEquals(1f / 30, first.xEnd, delta)
        assertEquals(46_200f / 140_000f, first.yFraction, delta)
        val last = chart.steps.last()
        assertEquals(0.5f, last.xEnd, delta) // the curve stops at today, half of November
        assertEquals(98_740f / 140_000f, last.yFraction, delta)
    }

    @Test
    fun overBudgetTheSpentSetsTheScale() {
        val points = cumulativeByDay(nov, mapOf(nov.atDay(3) to 200_000L), nov.atDay(15))
        val chart = trendChartGeometry(nov, points, budgetCents = 100_000)
        assertEquals(200_000L, chart.scaleMaxCents)
        assertEquals(0.5f, chart.budgetFraction!!, delta)
        assertEquals(1f, chart.steps.last().yFraction, delta)
    }

    @Test
    fun aPastMonthWithoutBudgetFillsTheWholeWidthWithoutABudgetLine() {
        val oct = YearMonth.of(2026, 10)
        val chart = trendChartGeometry(oct, cumulativeByDay(oct, mapOf(oct.atDay(31) to 5L), nov.atDay(15)), budgetCents = null)
        assertNull(chart.budgetFraction)
        assertEquals(31, chart.steps.size)
        assertEquals(1f, chart.steps.last().xEnd, delta)
        assertEquals(1f, chart.steps.last().yFraction, delta)
    }

    @Test
    fun dayLabelsSitAtTheEndOfTheirDay() {
        assertEquals(0f, dayEndX(0, 30), delta)
        assertEquals(1f / 3, dayEndX(10, 30), delta)
        assertEquals(1f, dayEndX(30, 30), delta)
        assertThrows(IllegalArgumentException::class.java) { dayEndX(31, 30) }
    }
}
