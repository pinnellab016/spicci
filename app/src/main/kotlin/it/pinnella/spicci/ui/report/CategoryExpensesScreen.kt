package it.pinnella.spicci.ui.report

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.calc.fractionOf
import it.pinnella.spicci.domain.model.Expense
import it.pinnella.spicci.domain.money.formatEuro
import it.pinnella.spicci.ui.components.CategoryBadge
import it.pinnella.spicci.ui.components.SpicciTopBar
import it.pinnella.spicci.ui.components.categoryColor
import it.pinnella.spicci.ui.components.formatDayMonth
import it.pinnella.spicci.ui.components.formatMonthTitle
import it.pinnella.spicci.ui.home.expenseDetailParts
import it.pinnella.spicci.ui.home.expenseNote
import it.pinnella.spicci.ui.theme.Spacing

object CategoryExpensesTags {
    const val TOTAL = "category_expenses_total"
    const val LIST = "category_expenses_list"
    const val EMPTY = "category_expenses_empty"
    const val FILTER = "category_expenses_filter"
    fun subcategory(id: Long?) = "category_expenses_sub_${id ?: "none"}"
    fun expense(id: Long) = "category_expenses_expense_$id"
    fun note(id: Long) = "category_expenses_note_$id"
}

/** Spese di categoria (F12), spese-di-categoria.html. Tapping an expense opens Modifica spesa, as from the Home. */
@Composable
fun CategoryExpensesScreen(
    viewModel: CategoryExpensesViewModel,
    onBack: () -> Unit,
    onExpenseClick: (Long) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CategoryExpensesContent(state, onBack, onExpenseClick)
}

@Composable
fun CategoryExpensesContent(state: CategoryExpensesState, onBack: () -> Unit, onExpenseClick: (Long) -> Unit) {
    val category = state.category
    Column(Modifier.fillMaxSize()) {
        SpicciTopBar(title = category?.name.orEmpty(), onBack = onBack)
        if (!state.loaded || category == null) return@Column
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag(CategoryExpensesTags.LIST),
            contentPadding = PaddingValues(start = Spacing.s4, end = Spacing.s4, top = Spacing.s1, bottom = Spacing.s4),
        ) {
            item(key = "header") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s4)) {
                    CategoryBadge(colorIndex = category.colorIndex, iconKey = category.iconKey, size = 56.dp, iconSize = 20.dp)
                    val month = formatMonthTitle(state.month)
                    Column {
                        ReportHeadline(
                            amount = formatEuro(state.totalCents),
                            caption = state.share?.let { stringResource(R.string.category_expenses_subtitle, month, percentText(it)) }
                                ?: stringResource(R.string.category_expenses_subtitle_month_only, month),
                        )
                        // F26: the page counts less than the whole category, and says so.
                        filterName(state.filter)?.let { name ->
                            Text(
                                text = stringResource(R.string.category_expenses_filter, name),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag(CategoryExpensesTags.FILTER),
                            )
                        }
                    }
                }
            }
            if (state.expenses.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(
                            if (state.filter.active) R.string.category_expenses_empty_filtered else R.string.category_expenses_empty,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = Spacing.s5)
                            .testTag(CategoryExpensesTags.EMPTY),
                    )
                }
                return@LazyColumn
            }
            // A category without subcategories would only repeat its own total.
            if (state.subcategories.any { it.subcategoryId != null }) {
                item(key = "subcategories") {
                    Column(Modifier.padding(top = Spacing.s5)) {
                        SectionLabel(stringResource(R.string.category_expenses_subcategories))
                        state.subcategories.forEach { sub ->
                            val name = sub.subcategoryId?.let { state.subcategoryNames[it]?.name }
                                ?: stringResource(R.string.category_expenses_no_subcategory)
                            SubcategoryRow(
                                name = name,
                                amount = formatEuro(sub.amountCents),
                                fraction = fractionOf(sub.amountCents, state.totalCents),
                                tag = CategoryExpensesTags.subcategory(sub.subcategoryId),
                                color = categoryColor(category.colorIndex),
                            )
                        }
                    }
                }
            }
            item(key = "expenses-label") {
                SectionLabel(stringResource(R.string.category_expenses_list), Modifier.padding(top = Spacing.s5))
            }
            items(state.expenses, key = { it.id }) { expense ->
                ExpenseLine(expense, state, onClick = { onExpenseClick(expense.id) })
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
private fun SubcategoryRow(name: String, amount: String, fraction: Float, tag: String, color: androidx.compose.ui.graphics.Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.s2)
            .semantics(mergeDescendants = true) { }
            .testTag(tag),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = amount,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        ShareBar(fraction, color)
    }
}

@Composable
private fun ExpenseLine(expense: Expense, state: CategoryExpensesState, onClick: () -> Unit) {
    val details = expenseDetailParts(
        subcategoryName = expense.subcategoryId?.let { state.subcategoryNames[it]?.name },
        paymentMethodName = expense.paymentMethodId?.let { state.paymentMethods[it]?.name },
    ).joinToString(stringResource(R.string.home_row_details_separator))
    val note = expenseNote(expense.note)
    // The note (F20) has a line of its own under the details; "Nessun dettaglio" only when there is nothing at all.
    val shownDetails = details.ifEmpty { if (note == null) stringResource(R.string.category_expenses_no_details) else "" }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClickLabel = stringResource(R.string.category_expenses_open), role = Role.Button, onClick = onClick)
            // The same gap above and below every row, also when the note adds a third line.
            .padding(vertical = Spacing.s2)
            .testTag(CategoryExpensesTags.expense(expense.id)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
    ) {
        Text(
            text = formatDayMonth(expense.date),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(48.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            if (shownDetails.isNotEmpty()) {
                Text(
                    text = shownDetails,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (note != null) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag(CategoryExpensesTags.note(expense.id)),
                )
            }
        }
        Text(
            text = formatEuro(expense.amountCents),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
