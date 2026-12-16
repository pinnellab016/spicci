package it.pinnella.spicci.ui.report

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.calc.shareBarFraction
import it.pinnella.spicci.domain.calc.PaymentFilter
import it.pinnella.spicci.domain.money.formatEuro
import it.pinnella.spicci.ui.components.MonthPicking
import it.pinnella.spicci.ui.components.CategoryBadge
import it.pinnella.spicci.ui.components.MonthNeighbors
import it.pinnella.spicci.ui.components.MonthTransition
import it.pinnella.spicci.ui.components.categoryColor
import it.pinnella.spicci.ui.components.monthSwipe
import it.pinnella.spicci.ui.components.rememberMonthSwipe
import it.pinnella.spicci.ui.components.formatMonthTitle
import it.pinnella.spicci.ui.theme.Spacing
import java.time.YearMonth

/** Categorie (F12), report-categorie.html: the month's total and one row per category with spending, highest first. */
@Composable
fun CategoriesTab(
    state: CategoriesReportState,
    /** The months next to the one shown, for the swipe. */
    neighbors: MonthNeighbors<CategoriesReportState> = MonthNeighbors(null, null),
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    /** F22: the month picker of the title; null in tests and screenshots that do not need it. */
    picking: MonthPicking? = null,
    /** F26: the filter by payment method, with its chips under the month. */
    filter: ReportFilterState = ReportFilterState(),
    onFilter: (PaymentFilter) -> Unit = {},
    onCategoryClick: (categoryId: Long, month: YearMonth) -> Unit,
) {
    val swipe = rememberMonthSwipe(state.canGoForward, onPreviousMonth, onNextMonth)
    Column(Modifier.fillMaxSize().monthSwipe(swipe)) {
        ReportMonthSelector(
            formatMonthTitle(state.month), state.canGoForward, onPreviousMonth, onNextMonth,
            modifier = Modifier.padding(horizontal = Spacing.s4),
            picking = picking,
        )
        ReportFilter(filter, onFilter, hidesBudget = false, modifier = Modifier.padding(bottom = if (filter.active) Spacing.s3 else Spacing.s1))
        val page = Modifier.weight(1f).padding(horizontal = Spacing.s4)
        MonthTransition(state, monthOf = { it.month }, modifier = page, swipe = swipe, neighbors = neighbors) { shown ->
            CategoriesBody(shown, onCategoryClick)
        }
    }
}

/** What is under the month selector: the total and a row per category, or the text of an empty month. */
@Composable
private fun CategoriesBody(state: CategoriesReportState, onCategoryClick: (categoryId: Long, month: YearMonth) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Spacing.s4),
        verticalArrangement = Arrangement.spacedBy(Spacing.s3),
    ) {
        if (!state.loaded) return@LazyColumn
        if (state.rows.isEmpty()) {
            item(key = "empty") {
                val month = stringArrayResource(R.array.month_with_preposition)[state.month.monthValue - 1]
                ReportEmptyText(stringResource(if (state.filtered) R.string.report_empty_month_filtered else R.string.report_empty_month, month))
            }
            return@LazyColumn
        }
        item(key = "total") {
            ReportHeadline(
                amount = formatEuro(state.totalCents),
                caption = pluralStringResource(
                    R.plurals.report_categories_summary,
                    state.rows.size,
                    stringArrayResource(R.array.month_with_preposition)[state.month.monthValue - 1],
                    state.rows.size,
                ),
            )
        }
        items(state.rows, key = { it.share.categoryId }) { row ->
            CategoryRowItem(row, state.totalCents) { onCategoryClick(row.share.categoryId, state.month) }
        }
    }
}

@Composable
private fun CategoryRowItem(row: CategoryRow, monthTotalCents: Long, onClick: () -> Unit) {
    val share = row.share
    val category = row.category
    val color = categoryColor(category?.colorIndex ?: 0)
    val amount = formatEuro(share.amountCents)
    val percent = percentText(share)
    val description = stringResource(R.string.report_category_row_description, category?.name.orEmpty(), amount, percent)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .testTag(ReportTags.category(share.categoryId))
            .clickable(role = Role.Button, onClick = onClick)
            // One sentence per row for the screen reader; the bar adds nothing the numbers do not say.
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
    ) {
        CategoryBadge(
            colorIndex = category?.colorIndex ?: 0,
            iconKey = category?.iconKey.orEmpty(),
            size = 40.dp,
            iconSize = 20.dp,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.s2)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = category?.name.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = amount,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag(ReportTags.categoryAmount(share.categoryId)),
                )
                Text(
                    text = stringResource(R.string.report_percent_after_amount, percent),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ShareBar(fraction = shareBarFraction(share, monthTotalCents), color = color)
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
