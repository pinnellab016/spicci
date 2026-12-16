package it.pinnella.spicci.ui.report

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.calc.PaymentFilter
import it.pinnella.spicci.ui.components.MonthPicking
import it.pinnella.spicci.ui.components.SpicciTopBar
import it.pinnella.spicci.ui.components.TodayRefreshEffect
import it.pinnella.spicci.ui.theme.Spacing
import java.time.YearMonth

/** Report (F12, F13, F14): three tabs under the top bar, as in report-categorie.html, report-andamento.html and report-mesi.html. */
@Composable
fun ReportScreen(
    viewModel: ReportViewModel,
    /** A tap on a category of Categorie: Spese di categoria for that month, with the same filter. */
    onCategoryClick: (categoryId: Long, month: YearMonth, filter: PaymentFilter) -> Unit,
) {
    val tab by viewModel.tab.collectAsStateWithLifecycle()
    val pickerRange by viewModel.pickerRange.collectAsStateWithLifecycle()
    val filter by viewModel.filterState.collectAsStateWithLifecycle()
    TodayRefreshEffect(viewModel, viewModel::refreshToday, viewModel::millisUntilTomorrow)
    Column(Modifier.fillMaxSize()) {
        SpicciTopBar(title = stringResource(R.string.report_title))
        ReportTabs(selected = tab, onSelect = viewModel::selectTab)
        when (tab) {
            ReportTab.Categories -> {
                val state = viewModel.categoriesState.collectAsStateWithLifecycle().value
                CategoriesTab(
                    state = state,
                    neighbors = viewModel.categoriesNeighbors.collectAsStateWithLifecycle().value,
                    onPreviousMonth = viewModel::previousMonth,
                    onNextMonth = viewModel::nextMonth,
                    onCategoryClick = { id, month -> onCategoryClick(id, month, filter.filter) },
                    picking = MonthPicking(state.month, pickerRange, viewModel::showMonth),
                    filter = filter,
                    onFilter = viewModel::selectFilter,
                )
            }
            ReportTab.Trend -> {
                val state = viewModel.trendState.collectAsStateWithLifecycle().value
                TrendTab(
                    state = state,
                    neighbors = viewModel.trendNeighbors.collectAsStateWithLifecycle().value,
                    onPreviousMonth = viewModel::previousMonth,
                    onNextMonth = viewModel::nextMonth,
                    picking = MonthPicking(state.month, pickerRange, viewModel::showMonth),
                    filter = filter,
                    onFilter = viewModel::selectFilter,
                )
            }
            ReportTab.Months -> MonthsTab(
                state = viewModel.monthsState.collectAsStateWithLifecycle().value,
                onSelectMonth = viewModel::selectBar,
                filter = filter,
                onFilter = viewModel::selectFilter,
            )
        }
    }
}

@Composable
private fun ReportTabs(selected: ReportTab, onSelect: (ReportTab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    PrimaryTabRow(
        selectedTabIndex = selected.ordinal,
        containerColor = colors.background,
        contentColor = colors.primary,
        indicator = {
            TabRowDefaults.PrimaryIndicator(
                modifier = Modifier.tabIndicatorOffset(selected.ordinal, matchContentSize = false),
                width = 64.dp,
                color = colors.primary,
            )
        },
        divider = { HorizontalDivider(color = colors.outlineVariant) },
    ) {
        ReportTab.entries.forEach { tab ->
            Tab(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                selectedContentColor = colors.primary,
                unselectedContentColor = colors.onSurfaceVariant,
                modifier = Modifier.testTag(
                    when (tab) {
                        ReportTab.Categories -> ReportTags.TAB_CATEGORIES
                        ReportTab.Trend -> ReportTags.TAB_TREND
                        ReportTab.Months -> ReportTags.TAB_MONTHS
                    },
                ),
            ) {
                // Own content instead of the default padding: "Andamento" must stay on one line at large font sizes.
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(horizontal = Spacing.s1),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(
                            when (tab) {
                                ReportTab.Categories -> R.string.report_tab_categories
                                ReportTab.Trend -> R.string.report_tab_trend
                                ReportTab.Months -> R.string.report_tab_months
                            },
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
