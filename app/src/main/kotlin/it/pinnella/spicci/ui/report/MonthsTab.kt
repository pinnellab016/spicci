package it.pinnella.spicci.ui.report

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.calc.CategoryDelta
import it.pinnella.spicci.domain.calc.MonthBar
import it.pinnella.spicci.domain.calc.MonthsChartGeometry
import it.pinnella.spicci.domain.calc.PaymentFilter
import it.pinnella.spicci.domain.money.formatEuro
import it.pinnella.spicci.domain.money.formatSignedEuro
import it.pinnella.spicci.domain.money.formatWholeEuros
import it.pinnella.spicci.ui.components.CategoryBadge
import it.pinnella.spicci.ui.components.formatMonthInSentence
import it.pinnella.spicci.ui.components.formatMonthNameCapitalized
import it.pinnella.spicci.ui.components.formatMonthShort
import it.pinnella.spicci.ui.components.formatMonthName
import it.pinnella.spicci.ui.components.formatMonthTitle
import it.pinnella.spicci.ui.components.LimitedFontScale
import it.pinnella.spicci.ui.theme.Spacing
import java.time.YearMonth

/** Mesi (F14), report-mesi.html: the last 12 months against their budgets, and the change per category of the month chosen. */
@Composable
fun MonthsTab(
    state: MonthsReportState,
    onSelectMonth: (YearMonth) -> Unit,
    /** F26: the filter by payment method, with its chips at the top. */
    filter: ReportFilterState = ReportFilterState(),
    onFilter: (PaymentFilter) -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = Spacing.s1, bottom = Spacing.s4),
    ) {
        ReportFilter(filter, onFilter, hidesBudget = true, modifier = Modifier.padding(bottom = if (filter.active) Spacing.s3 else Spacing.s1))
        MonthsBody(state, onSelectMonth)
    }
}

@Composable
private fun MonthsBody(state: MonthsReportState, onSelectMonth: (YearMonth) -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = Spacing.s4),
        verticalArrangement = Arrangement.spacedBy(Spacing.s3),
    ) {
        val geometry = state.geometry
        val bar = state.selectedBar
        if (!state.loaded || geometry == null || bar == null) return@Column
        if (!state.hasExpenses) {
            ReportEmptyText(stringResource(if (state.filtered) R.string.report_empty_months_filtered else R.string.report_empty_months))
            return@Column
        }
        ReportHeadline(amount = formatEuro(bar.totalCents), caption = monthsCaption(bar))
        MonthsChart(state, geometry, onSelectMonth)
        PartialNote(state)
        Deltas(state, bar)
    }
}

/** "Ottobre 2026 · 62,40 € sopra il budget"; without a budget, or exactly on it, only the month. */
@Composable
private fun monthsCaption(bar: MonthBar): String {
    val title = formatMonthTitle(bar.month)
    val difference = bar.differenceFromBudgetCents
    return when {
        difference == null || difference == 0L -> title
        difference > 0 -> stringResource(R.string.report_months_over, title, formatEuro(difference))
        else -> stringResource(R.string.report_months_under, title, formatEuro(-difference))
    }
}

@Composable
private fun monthsDescription(state: MonthsReportState, bar: MonthBar): String {
    val parts = mutableListOf(
        stringResource(R.string.report_months_chart_description, formatMonthInSentence(bar.month), formatEuro(bar.totalCents)),
    )
    bar.budgetCents?.let { parts += stringResource(R.string.report_months_chart_budget, formatEuro(it)) }
    parts += stringResource(R.string.report_months_chart_partial, formatMonthName(state.current))
    return parts.joinToString(stringResource(R.string.report_description_separator_strong))
}

@Composable
private fun MonthsChart(state: MonthsReportState, geometry: MonthsChartGeometry, onSelect: (YearMonth) -> Unit) =
    // Twelve month names side by side overlap beyond 1,2 times the font size; the chart has its own text description.
    LimitedFontScale(max = 1.2f) { MonthsChartContent(state, geometry, onSelect) }

@Composable
private fun MonthsChartContent(state: MonthsReportState, geometry: MonthsChartGeometry, onSelect: (YearMonth) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val selectedBar = checkNotNull(state.selectedBar)
    val axisStyle = TextStyle(fontSize = 10.sp, color = colors.onSurfaceVariant)
    val selectedLabelStyle = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
    val scale = geometry.scaleMaxCents
    // The left label is the budget of the chosen month when it has one, otherwise the top of the scale.
    val topLabel = formatWholeEuros(selectedBar.budgetCents ?: scale)
    val axisLabels = listOf("0", topLabel)
    val axisWidthPx = axisLabels.maxOf { measurer.measure(it, axisStyle).size.width }
    val axisWidth: Dp = with(density) { axisWidthPx.toDp() } + 6.dp
    val description = monthsDescription(state, selectedBar)
    val end = 8.dp

    Box(Modifier.fillMaxWidth().height(192.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag(ReportTags.MONTHS_CHART)
                .semantics { contentDescription = description },
        ) {
            val left = axisWidth.toPx()
            val right = size.width - end.toPx()
            val labelHeight = measurer.measure("ott", axisStyle).size.height
            val top = 20.dp.toPx()
            val bottom = size.height - labelHeight - 8.dp.toPx()
            val plotHeight = bottom - top
            val slot = (right - left) / geometry.bars.size
            val barWidth = slot * 0.7f
            fun y(fraction: Float) = bottom - fraction * plotHeight

            drawLine(colors.outlineVariant, Offset(left, bottom), Offset(right, bottom), strokeWidth = 1.dp.toPx())

            geometry.bars.forEachIndexed { index, bar ->
                val source = state.bars[index]
                val isSelected = source.month == state.selected
                val barLeft = left + index * slot + (slot - barWidth) / 2
                val height = bar.heightFraction * plotHeight
                if (height > 0f) {
                    val topLeft = Offset(barLeft, bottom - height)
                    val corner = CornerRadius(4.dp.toPx())
                    if (source.partial) {
                        // The current month is not over (rule 8): a dashed outline, filled lightly only when chosen.
                        if (isSelected) drawRoundRect(colors.primary.copy(alpha = 0.35f), topLeft, Size(barWidth, height), corner)
                        drawRoundRect(
                            colors.primary, topLeft, Size(barWidth, height), corner,
                            style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))),
                        )
                    } else {
                        drawRoundRect(if (isSelected) colors.primary else colors.outline, topLeft, Size(barWidth, height), corner)
                    }
                }
                val label = measurer.measure(formatMonthShort(source.month), if (isSelected) selectedLabelStyle else axisStyle)
                drawText(label, topLeft = Offset(barLeft + barWidth / 2 - label.size.width / 2f, bottom + 8.dp.toPx() - 2.dp.toPx()))
            }

            // Each month against its own budget (criterion 6): one dashed run for months sharing the same value.
            var runStart = 0
            while (runStart < geometry.bars.size) {
                val fraction = geometry.bars[runStart].budgetFraction
                var runEnd = runStart
                while (runEnd + 1 < geometry.bars.size && state.bars[runEnd + 1].budgetCents == state.bars[runStart].budgetCents) runEnd++
                if (fraction != null) {
                    drawLine(
                        colors.onSurfaceVariant,
                        Offset(left + runStart * slot, y(fraction)),
                        Offset(left + (runEnd + 1) * slot, y(fraction)),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                    )
                }
                runStart = runEnd + 1
            }

            val zero = measurer.measure("0", axisStyle)
            drawText(zero, topLeft = Offset(left - 6.dp.toPx() - zero.size.width, bottom - zero.size.height / 2f))
            val topFraction = if (selectedBar.budgetCents != null) geometry.bars[state.bars.indexOf(selectedBar)].budgetFraction ?: 1f else 1f
            val topText = measurer.measure(topLabel, axisStyle)
            drawText(topText, topLeft = Offset(left - 6.dp.toPx() - topText.size.width, y(topFraction) - topText.size.height / 2f))
        }
        // One touch target per month, over the bars: the chart is read and operated bar by bar.
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = axisWidth, end = end)
                // Twelve bars on a phone are about 27 dp wide each, under the 48 dp of a touch: dragging a finger
                // along the chart chooses the bar under it, so a precise tap is never needed (M7, decided with the user).
                .pointerInput(state.bars) {
                    detectHorizontalDragGestures { change, _ ->
                        val index = (change.position.x / (size.width / state.bars.size)).toInt().coerceIn(0, state.bars.lastIndex)
                        onSelect(state.bars[index].month)
                    }
                },
        ) {
            state.bars.forEach { bar ->
                val isSelected = bar.month == state.selected
                val name = formatMonthInSentence(bar.month)
                val total = formatEuro(bar.totalCents)
                val text = stringResource(if (isSelected) R.string.report_month_bar_selected else R.string.report_month_bar, name, total) +
                    if (bar.partial) stringResource(R.string.report_month_bar_partial) else ""
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(role = Role.Button) { onSelect(bar.month) }
                        .semantics { contentDescription = text; selected = isSelected }
                        .testTag(ReportTags.monthBar(bar.month)),
                )
            }
        }
    }
}

@Composable
private fun PartialNote(state: MonthsReportState) {
    Row(
        modifier = Modifier
            .semantics(mergeDescendants = true) { }
            .testTag(ReportTags.MONTHS_PARTIAL),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        val color = MaterialTheme.colorScheme.primary
        Canvas(Modifier.size(14.dp, 10.dp)) {
            drawRoundRect(
                color, cornerRadius = CornerRadius(3.dp.toPx()),
                style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))),
            )
        }
        Text(
            text = stringResource(
                R.string.report_months_partial_note,
                formatMonthNameCapitalized(state.current),
                state.today.dayOfMonth,
                state.current.lengthOfMonth(),
            ),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Deltas(state: MonthsReportState, bar: MonthBar) {
    val previous = bar.month.minusMonths(1)
    val title = stringResource(
        if (bar.partial) R.string.report_months_versus_partial else R.string.report_months_versus,
        formatMonthNameCapitalized(bar.month),
        formatMonthName(previous),
    )
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .semantics { heading() }
                .testTag(ReportTags.MONTHS_VERSUS),
        )
        if (state.deltas.isEmpty()) {
            Text(
                text = stringResource(R.string.report_months_no_changes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.s2),
            )
        }
        state.deltas.forEach { delta -> DeltaRow(delta, state) }
    }
}

@Composable
private fun DeltaRow(delta: CategoryDelta, state: MonthsReportState) {
    val category = state.categories[delta.categoryId]
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .semantics(mergeDescendants = true) { }
            .testTag(ReportTags.delta(delta.categoryId)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
    ) {
        CategoryBadge(colorIndex = category?.colorIndex ?: 0, iconKey = category?.iconKey.orEmpty(), size = 36.dp, iconSize = 20.dp)
        Text(
            text = category?.name.orEmpty(),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = formatEuro(delta.currentCents),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
            )
            // The sign is always written and the icon always drawn: the change is never told by colour.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(
                    painter = painterResource(
                        when {
                            delta.unchanged -> R.drawable.ic_trend_flat
                            delta.deltaCents > 0 -> R.drawable.ic_trend_up
                            else -> R.drawable.ic_trend_down
                        },
                    ),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = if (delta.unchanged) stringResource(R.string.report_delta_unchanged) else formatSignedEuro(delta.deltaCents),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal, letterSpacing = 0.sp, fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
