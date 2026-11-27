package it.pinnella.spicci.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.calc.DayGroup
import it.pinnella.spicci.domain.model.Category
import it.pinnella.spicci.domain.model.Expense
import it.pinnella.spicci.domain.money.formatEuro
import it.pinnella.spicci.ui.components.CategoryBadge
import it.pinnella.spicci.ui.components.SpicciTopBar
import it.pinnella.spicci.ui.components.formatMonthTitle
import it.pinnella.spicci.ui.components.formatShortDate
import it.pinnella.spicci.ui.theme.AmountStyles
import it.pinnella.spicci.ui.theme.Radius
import it.pinnella.spicci.ui.theme.Spacing
import it.pinnella.spicci.ui.theme.spicciColors
import java.time.LocalDate

/** Test tags, also resource ids for Maestro. */
object HomeTags {
    const val ADD_EXPENSE = "add_expense"
    const val EMPTY = "home_empty"
    const val LIST = "expense_list"
    fun dayTotal(date: LocalDate) = "day_total_$date"
}

@Composable
fun HomeScreen(viewModel: HomeViewModel, onAddExpense: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshToday()
        onPauseOrDispose { }
    }
    HomeContent(state = state, onAddExpense = onAddExpense)
}

@Composable
fun HomeContent(state: HomeUiState, onAddExpense: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SpicciTopBar(title = formatMonthTitle(state.month))
            when {
                !state.loaded -> Unit
                state.days.isEmpty() -> EmptyMonth(monthIndex = state.month.monthValue - 1)
                else -> ExpenseList(state)
            }
        }
        FloatingActionButton(
            onClick = onAddExpense,
            shape = RoundedCornerShape(Radius.md),
            containerColor = MaterialTheme.spicciColors.accent,
            contentColor = MaterialTheme.spicciColors.onAccent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(Spacing.s4)
                .testTag(HomeTags.ADD_EXPENSE),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = stringResource(R.string.home_add_expense),
            )
        }
    }
}

@Composable
private fun EmptyMonth(monthIndex: Int) {
    val monthWithPreposition = stringArrayResource(R.array.month_with_preposition)[monthIndex]
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = Spacing.s6, end = Spacing.s6, bottom = 96.dp)
            .testTag(HomeTags.EMPTY),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.s2, Alignment.CenterVertically),
    ) {
        Text(
            text = stringResource(R.string.home_empty_title, monthWithPreposition),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.home_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ExpenseList(state: HomeUiState) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(HomeTags.LIST),
        // Bottom room so the + button never covers the last row.
        contentPadding = PaddingValues(start = Spacing.s4, end = Spacing.s4, top = Spacing.s1, bottom = 88.dp),
    ) {
        state.days.forEachIndexed { index, day ->
            item(key = "day_${day.date}") {
                if (index > 0) Spacer(Modifier.height(Spacing.s4))
                DayHeader(day = day, today = state.today)
            }
            items(day.expenses, key = { it.id }) { expense ->
                ExpenseRow(expense = expense, category = state.categories[expense.categoryId])
            }
        }
    }
}

@Composable
private fun DayHeader(day: DayGroup, today: LocalDate) {
    val shortDate = formatShortDate(day.date)
    val label = when (day.date) {
        today -> stringResource(R.string.home_day_today, shortDate)
        today.minusDays(1) -> stringResource(R.string.home_day_yesterday, shortDate)
        else -> shortDate
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 20.dp)
            .padding(bottom = Spacing.s1)
            .semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = formatEuro(day.totalCents),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum", letterSpacing = 0.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(HomeTags.dayTotal(day.date)),
        )
    }
}

@Composable
private fun ExpenseRow(expense: Expense, category: Category?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
    ) {
        CategoryBadge(
            colorIndex = category?.colorIndex ?: 0,
            iconKey = category?.iconKey.orEmpty(),
            size = 36.dp,
            iconSize = 20.dp,
        )
        Text(
            text = category?.name.orEmpty(),
            style = MaterialTheme.typography.titleMedium.copy(lineHeight = AmountStyles.list.lineHeight),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = formatEuro(expense.amountCents),
            style = AmountStyles.list,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
