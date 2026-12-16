package it.pinnella.spicci.ui.report

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.calc.TrendChartGeometry
import it.pinnella.spicci.domain.calc.dayEndX
import it.pinnella.spicci.domain.calc.PaymentFilter
import it.pinnella.spicci.domain.money.formatEuro
import it.pinnella.spicci.domain.money.formatWholeEuros
import it.pinnella.spicci.ui.components.MonthPicking
import it.pinnella.spicci.ui.components.MonthNeighbors
import it.pinnella.spicci.ui.components.MonthTransition
import it.pinnella.spicci.ui.components.WarningBadge
import it.pinnella.spicci.ui.components.formatMonthInSentence
import it.pinnella.spicci.ui.components.formatMonthTitle
import it.pinnella.spicci.ui.components.monthSwipe
import it.pinnella.spicci.ui.components.rememberMonthSwipe
import it.pinnella.spicci.ui.theme.Radius
import it.pinnella.spicci.ui.theme.Spacing

/** Andamento (F13), report-andamento.html: the cumulative spending against the budget and the even pace. */
@Composable
fun TrendTab(
    state: TrendReportState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    /** F22: the month picker of the title; null in tests and screenshots that do not need it. */
    picking: MonthPicking? = null,
    /** The months next to the one shown, for the swipe. */
    neighbors: MonthNeighbors<TrendReportState> = MonthNeighbors(null, null),
    /** F26: the filter by payment method, with its chips under the month. */
    filter: ReportFilterState = ReportFilterState(),
    onFilter: (PaymentFilter) -> Unit = {},
) {
    val swipe = rememberMonthSwipe(state.canGoForward, onPreviousMonth, onNextMonth)
    Column(Modifier.fillMaxSize().monthSwipe(swipe)) {
        ReportMonthSelector(
            formatMonthTitle(state.month), state.canGoForward, onPreviousMonth, onNextMonth,
            modifier = Modifier.padding(horizontal = Spacing.s4),
            picking = picking,
        )
        ReportFilter(filter, onFilter, hidesBudget = true, modifier = Modifier.padding(bottom = if (filter.active) Spacing.s3 else Spacing.s1))
        val page = Modifier.weight(1f).padding(horizontal = Spacing.s4)
        MonthTransition(state, monthOf = { it.month }, modifier = page, swipe = swipe, neighbors = neighbors) { shown ->
            TrendBody(shown)
        }
    }
}

/** What is under the month selector: the total, the chart with its legend and the amount per day. */
@Composable
private fun TrendBody(state: TrendReportState) {
    val geometry = state.geometry
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = Spacing.s4),
        verticalArrangement = Arrangement.spacedBy(Spacing.s3),
    ) {
        if (!state.loaded || geometry == null) return@Column
        val monthWithPreposition = stringArrayResource(R.array.month_with_preposition)[state.month.monthValue - 1]
        if (geometry.scaleMaxCents == 0L) {
            // Nothing spent and no budget: there is no scale to draw.
            ReportEmptyText(
                stringResource(if (state.filtered) R.string.report_empty_month_filtered else R.string.report_empty_month, monthWithPreposition),
            )
            return@Column
        }
        ReportHeadline(
            amount = formatEuro(state.spentCents),
            caption = if (state.isCurrent) {
                stringResource(R.string.report_trend_day_of, state.shownDay, state.daysInMonth)
            } else {
                stringResource(R.string.report_trend_past, monthWithPreposition)
            },
        )
        val description = trendDescription(state)
        TrendChart(state = state, geometry = geometry, description = description)
        TrendLegend(state)
        TrendCallout(state)
    }
}

@Composable
private fun trendDescription(state: TrendReportState): String {
    val parts = mutableListOf(
        stringResource(
            R.string.report_trend_chart_description,
            formatMonthInSentence(state.month),
            formatEuro(state.spentCents),
            state.shownDay,
        ),
    )
    state.paceTodayCents?.let { pace ->
        val id = when {
            state.spentCents > pace -> R.string.report_trend_chart_pace_above
            state.spentCents < pace -> R.string.report_trend_chart_pace_below
            else -> R.string.report_trend_chart_pace_equal
        }
        parts += stringResource(id, formatEuro(pace))
    }
    state.budgetCents?.let { budget ->
        val id = when {
            state.spentCents > budget -> R.string.report_trend_chart_budget_over
            state.spentCents < budget -> R.string.report_trend_chart_budget_under
            else -> R.string.report_trend_chart_budget_equal
        }
        parts += stringResource(id, formatEuro(budget))
    }
    return parts.joinToString(stringResource(R.string.report_description_separator))
}

@Composable
private fun TrendChart(state: TrendReportState, geometry: TrendChartGeometry, description: String) {
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val axisStyle = TextStyle(fontSize = 11.sp, color = colors.onSurfaceVariant)
    val boldStyle = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
    val budgetStyle = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant)
    val scale = geometry.scaleMaxCents
    val yLabels = listOf("0", formatWholeEuros(scale / 2), formatWholeEuros(scale))
    val spentLabel = formatEuro(state.spentCents)
    val budgetLabel = stringResource(R.string.report_chart_budget_label)
    val dayLabels = remember(state.daysInMonth) { listOf(1, 10, 20, state.daysInMonth).distinct() }
    val background = colors.background

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(236.dp)
            .testTag(ReportTags.TREND_CHART)
            .semantics { contentDescription = description },
    ) {
        val axisWidth = yLabels.maxOf { measurer.measure(it, axisStyle).size.width }
        val dayLabelHeight = measurer.measure("0", axisStyle).size.height
        val left = axisWidth + 6.dp.toPx()
        val right = size.width - 12.dp.toPx()
        val top = 36.dp.toPx()
        val bottom = size.height - dayLabelHeight - 8.dp.toPx()
        val plotWidth = right - left
        val plotHeight = bottom - top
        fun x(fraction: Float) = left + fraction * plotWidth
        fun y(fraction: Float) = bottom - fraction * plotHeight

        // Axes: the baseline, a dotted line halfway, and the amounts on the left.
        drawLine(colors.outlineVariant, Offset(left, bottom), Offset(right, bottom), strokeWidth = 1.dp.toPx())
        drawLine(
            colors.outlineVariant, Offset(left, y(0.5f)), Offset(right, y(0.5f)), strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx())),
        )
        listOf(0f, 0.5f, 1f).forEachIndexed { index, fraction ->
            val layout = measurer.measure(yLabels[index], axisStyle)
            drawText(layout, topLeft = Offset(left - 6.dp.toPx() - layout.size.width, y(fraction) - layout.size.height / 2f))
        }
        dayLabels.forEach { day ->
            val layout = measurer.measure(day.toString(), axisStyle)
            val centre = x(dayEndX(day, state.daysInMonth))
            drawText(layout, topLeft = Offset((centre - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width), bottom + 6.dp.toPx()))
        }

        // The budget and, along the diagonal, the even pace (rule 5): only with a budget (rule 4).
        geometry.budgetFraction?.let { budget ->
            drawLine(
                colors.outline, Offset(left, bottom), Offset(right, y(budget)), strokeWidth = 1.5.dp.toPx(),
            )
            drawLine(
                colors.onSurfaceVariant, Offset(left, y(budget)), Offset(right, y(budget)), strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
            )
            val layout = measurer.measure(budgetLabel, budgetStyle)
            drawText(layout, topLeft = Offset(right - layout.size.width, y(budget) - 4.dp.toPx() - layout.size.height))
        }

        // The curve: a step per day, up to the last day shown.
        val steps = geometry.steps
        if (steps.isNotEmpty()) {
            val path = Path().apply {
                moveTo(x(steps.first().xStart), bottom)
                steps.forEach { step ->
                    lineTo(x(step.xStart), y(step.yFraction))
                    lineTo(x(step.xEnd), y(step.yFraction))
                }
            }
            drawPath(path, colors.primary, style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round))
            val last = steps.last()
            val dot = Offset(x(last.xEnd), y(last.yFraction))
            drawCircle(colors.primary, radius = 6.dp.toPx(), center = dot)
            drawCircle(background, radius = 6.dp.toPx(), center = dot, style = Stroke(width = 2.dp.toPx()))
            val layout = measurer.measure(spentLabel, boldStyle)
            drawText(
                layout,
                topLeft = Offset(
                    (dot.x - 8.dp.toPx() - layout.size.width).coerceAtLeast(left),
                    (dot.y - 10.dp.toPx() - layout.firstBaseline).coerceAtLeast(0f),
                ),
            )
        }
    }
}

@Composable
private fun TrendLegend(state: TrendReportState) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LegendRow(stringResource(R.string.report_legend_spent)) {
            Canvas(Modifier.size(24.dp, 3.dp)) { drawRoundRect(colors.primary, cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())) }
        }
        val budget = state.budgetCents
        if (budget != null) {
            val pace = state.paceTodayCents
            LegendRow(
                if (pace != null) stringResource(R.string.report_legend_pace_today, formatEuro(pace)) else stringResource(R.string.report_legend_pace),
            ) {
                Canvas(Modifier.size(24.dp, 2.dp)) { drawRect(colors.outline) }
            }
            LegendRow(stringResource(R.string.report_legend_budget, formatEuro(budget))) {
                Canvas(Modifier.size(24.dp, 2.dp)) {
                    drawLine(
                        colors.onSurfaceVariant, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendRow(text: String, swatch: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
        swatch()
        Text(text = text, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Under the legend: what is left to spend per day to stay in the budget (current month only), or, over the
 * budget, the overrun with its icon, as in the Home. Nothing in a past month under the budget or without one.
 */
@Composable
private fun TrendCallout(state: TrendReportState) {
    val summary = state.summary ?: return
    val budget = summary.budgetCents ?: return
    if (summary.overBudget) {
        WarningBadge(
            text = stringResource(R.string.home_budget_over, formatEuro(summary.spentCents - budget)),
            modifier = Modifier.testTag(ReportTags.TREND_OVER),
        )
        return
    }
    val allowance = summary.dailyAllowanceCents ?: return
    val days = summary.remainingDays ?: return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = Spacing.s4, vertical = Spacing.s3)
            .semantics(mergeDescendants = true) { }
            .testTag(ReportTags.TREND_QUOTA),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_calendar),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = pluralStringResource(R.plurals.report_trend_to_stay, days, formatEuro(allowance), days),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
