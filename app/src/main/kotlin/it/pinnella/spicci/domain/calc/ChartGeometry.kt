package it.pinnella.spicci.domain.calc

import java.time.YearMonth

// Geometry of the report charts (docs/PIANO-TECNICO.md, "Grafici su Canvas"): every position is a
// fraction 0..1 of the drawing area, computed and tested here; the Canvas only multiplies it by its
// size (y measured from the bottom). Fractions are pixels, never money: amounts stay in Long cents.

/** [valueCents] as a fraction of [scaleMaxCents], within 0..1. A scale of 0 (nothing spent, no budget) gives 0. */
fun fractionOf(valueCents: Long, scaleMaxCents: Long): Float {
    require(valueCents >= 0 && scaleMaxCents >= 0) { "Negative value or scale: $valueCents / $scaleMaxCents" }
    if (scaleMaxCents == 0L) return 0f
    return (valueCents.toDouble() / scaleMaxCents).toFloat().coerceIn(0f, 1f)
}

/** Categorie: length of a category's bar, its share of the month (the exact share, not the rounded percent). */
fun shareBarFraction(share: CategoryShare, monthTotalCents: Long): Float = fractionOf(share.amountCents, monthTotalCents)

/** One bar of the Mesi chart. */
data class MonthBarGeometry(
    val month: YearMonth,
    /** Height of the bar, from the bottom. */
    val heightFraction: Float,
    /** Height of the dashed budget mark of this month; null when the month has no budget. */
    val budgetFraction: Float?,
)

data class MonthsChartGeometry(
    /** The amount at the top of the chart: the highest total or budget, so every bar and mark fits. */
    val scaleMaxCents: Long,
    val bars: List<MonthBarGeometry>,
)

/** Mesi (F14): bars and budget marks on one scale. A bar over its budget is simply taller than its mark. */
fun monthsChartGeometry(bars: List<MonthBar>): MonthsChartGeometry {
    val scale = bars.maxOfOrNull { maxOf(it.totalCents, it.budgetCents ?: 0L) } ?: 0L
    return MonthsChartGeometry(
        scaleMaxCents = scale,
        bars = bars.map { bar ->
            MonthBarGeometry(
                month = bar.month,
                heightFraction = fractionOf(bar.totalCents, scale),
                budgetFraction = bar.budgetCents?.let { fractionOf(it, scale) },
            )
        },
    )
}

/** One day of the Andamento curve: a flat step over the day, at the height of the cumulative total. */
data class TrendStep(
    val day: Int,
    val xStart: Float,
    val xEnd: Float,
    val yFraction: Float,
)

data class TrendChartGeometry(
    /** The amount at the top of the chart: the budget, or what was spent when that is higher. */
    val scaleMaxCents: Long,
    /** The curve: a vertical line at [TrendStep.xStart] up to the step, then flat to [TrendStep.xEnd]. */
    val steps: List<TrendStep>,
    /**
     * Height of the budget line; the uniform pace (rule 5) is the straight line from the bottom left
     * corner to the budget at the end of the month. Both are absent without a budget (rule 4).
     */
    val budgetFraction: Float?,
)

/**
 * Andamento (F13): the x axis is the whole month, day d spanning ((d−1)/n, d/n); the curve has
 * one step per point of [cumulativeByDay], so in the current month it stops at today.
 */
fun trendChartGeometry(month: YearMonth, points: List<DayPoint>, budgetCents: Long?): TrendChartGeometry {
    val days = month.lengthOfMonth()
    val spent = points.lastOrNull()?.cumulativeCents ?: 0L
    val scale = maxOf(spent, budgetCents ?: 0L)
    return TrendChartGeometry(
        scaleMaxCents = scale,
        steps = points.map { point ->
            require(point.day in 1..days) { "Day ${point.day} outside $month" }
            TrendStep(
                day = point.day,
                xStart = dayEndX(point.day - 1, days),
                xEnd = dayEndX(point.day, days),
                yFraction = fractionOf(point.cumulativeCents, scale),
            )
        },
        budgetFraction = budgetCents?.let { fractionOf(it, scale) },
    )
}

/** x of the end of [day] (0 = start of the month): where the day labels of the Andamento axis go. */
fun dayEndX(day: Int, daysInMonth: Int): Float {
    require(day in 0..daysInMonth) { "Day $day outside 0..$daysInMonth" }
    return day.toFloat() / daysInMonth
}
