package it.pinnella.spicci.ui.report

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.calc.CategoryShare
import it.pinnella.spicci.ui.components.MONTH_TRANSITION_MS
import it.pinnella.spicci.ui.theme.AmountStyles
import it.pinnella.spicci.ui.theme.Spacing
import java.time.YearMonth

/** Test tags of the reports, also resource ids for Maestro. */
object ReportTags {
    const val TAB_CATEGORIES = "report_tab_categories"
    const val TAB_TREND = "report_tab_trend"
    const val TAB_MONTHS = "report_tab_months"
    const val MONTH_TITLE = "report_month_title"
    const val PREVIOUS_MONTH = "report_month_previous"
    const val NEXT_MONTH = "report_month_next"
    const val TOTAL = "report_total"
    const val SUBTITLE = "report_subtitle"
    const val EMPTY = "report_empty"
    const val TREND_CHART = "report_trend_chart"
    const val TREND_QUOTA = "report_trend_quota"
    const val TREND_OVER = "report_trend_over"
    const val MONTHS_CHART = "report_months_chart"
    const val MONTHS_PARTIAL = "report_months_partial"
    const val MONTHS_VERSUS = "report_months_versus"
    fun category(id: Long) = "report_category_$id"
    fun categoryAmount(id: Long) = "report_category_amount_$id"
    fun monthBar(month: YearMonth) = "report_month_bar_$month"
    fun delta(categoryId: Long) = "report_delta_$categoryId"
}

/** The month of Categorie and Andamento: the title with the arrows on its sides (the mockups' 48 dp row). Forward stops at the current month. */
@Composable
fun ReportMonthSelector(title: String, canGoForward: Boolean, onPrevious: () -> Unit, onNext: () -> Unit, modifier: Modifier = Modifier) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = onPrevious, modifier = Modifier.testTag(ReportTags.PREVIOUS_MONTH)) {
            Icon(painterResource(R.drawable.ic_chevron_left), stringResource(R.string.report_previous_month), tint = tint)
        }
        // The title fades from one month to the next, with the content below sliding.
        Crossfade(targetState = title, animationSpec = tween(MONTH_TRANSITION_MS), modifier = Modifier.weight(1f), label = "title") { shown ->
            Text(
                text = shown,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(ReportTags.MONTH_TITLE)
                    .semantics {
                        heading()
                        // Read aloud when the arrows change the month.
                        liveRegion = LiveRegionMode.Polite
                    },
            )
        }
        IconButton(onClick = onNext, enabled = canGoForward, modifier = Modifier.testTag(ReportTags.NEXT_MONTH)) {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = stringResource(R.string.report_next_month),
                tint = if (canGoForward) tint else tint.copy(alpha = 0.38f),
            )
        }
    }
}

/** The big figure of a report (32/40, the mockups); it shrinks rather than being cut at large font scales. */
@Composable
fun ReportAmount(text: String, modifier: Modifier = Modifier) {
    BasicText(
        text = text,
        style = AmountStyles.display.copy(
            fontSize = 32.sp,
            lineHeight = 40.sp,
            color = MaterialTheme.colorScheme.onSurface,
        ),
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 32.sp),
        modifier = modifier,
    )
}

/** The total with a line of explanation under it. */
@Composable
fun ReportHeadline(amount: String, caption: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        ReportAmount(amount, Modifier.testTag(ReportTags.TOTAL))
        Text(
            text = caption,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(ReportTags.SUBTITLE),
        )
    }
}

/** 6 dp track with a coloured fill: [fraction] is the exact share (0..1), never the rounded percent. A non-zero share always shows. */
@Composable
fun ShareBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        if (fraction > 0f) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .widthIn(min = 6.dp)
                    .fillMaxWidth(fraction)
                    .clip(RoundedCornerShape(3.dp))
                    .background(color),
            )
        }
    }
}

/** "66%", or "<1%" for a share that is not zero but rounds to zero (rule 6). */
@Composable
fun percentText(share: CategoryShare): String =
    if (share.belowOnePercent) stringResource(R.string.report_percent_below_one, 1)
    else stringResource(R.string.report_percent, share.percent)

/** Text shown instead of a chart or list when the month has no expenses. */
@Composable
fun ReportEmptyText(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = Spacing.s8, start = Spacing.s6, end = Spacing.s6),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            modifier = Modifier.testTag(ReportTags.EMPTY),
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}
