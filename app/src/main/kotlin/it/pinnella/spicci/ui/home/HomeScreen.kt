package it.pinnella.spicci.ui.home

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.calc.DayGroup
import it.pinnella.spicci.domain.calc.MonthSummary
import it.pinnella.spicci.domain.model.Category
import it.pinnella.spicci.domain.model.Expense
import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.domain.model.Subcategory
import it.pinnella.spicci.domain.money.formatEuro
import it.pinnella.spicci.ui.components.CategoryBadge
import it.pinnella.spicci.ui.components.MONTH_TRANSITION_MS
import it.pinnella.spicci.ui.components.MonthPickerHost
import it.pinnella.spicci.ui.components.MonthPicking
import it.pinnella.spicci.ui.components.SpicciTopBar
import it.pinnella.spicci.ui.components.MonthTitle
import it.pinnella.spicci.ui.components.MonthNeighbors
import it.pinnella.spicci.ui.components.MonthTransition
import it.pinnella.spicci.ui.components.TodayRefreshEffect
import it.pinnella.spicci.ui.components.monthSwipe
import it.pinnella.spicci.ui.components.rememberMonthSwipe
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
    const val OPEN_PICKER = "home_calendar"
    const val MONTH_TITLE = "month_title"
    const val PREVIOUS_MONTH = "month_previous"
    const val NEXT_MONTH = "month_next"
    const val FUTURE_NOTE = "home_future_note"
    fun note(id: Long) = "expense_note_$id"
    fun dayTotal(date: LocalDate) = "day_total_$date"
    fun expense(id: Long) = "expense_$id"
    const val MENU_DUPLICATE = "expense_menu_duplicate"
    const val MENU_DELETE = "expense_menu_delete"
}

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onAddExpense: () -> Unit,
    onExpenseClick: (Long) -> Unit,
    onSetBudget: () -> Unit,
    /** Duplica from the long-press menu: New expense filled with a copy dated today (F19). */
    onDuplicateExpense: (Long) -> Unit = {},
    /** The undo snackbar is up: the + button moves above it, as in home-spesa-eliminata.html. */
    snackbarShown: Boolean = false,
    /** Placed on the + button: the New expense page grows from where it is. */
    addButtonModifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // While the Home stays open, "today" moves on at midnight too: at the end of a month the
    // current month follows (a past month picked by the user stays).
    TodayRefreshEffect(viewModel, viewModel::refreshToday, viewModel::millisUntilTomorrow)
    val neighbors by viewModel.neighbors.collectAsStateWithLifecycle()
    val pickerRange by viewModel.pickerRange.collectAsStateWithLifecycle()
    HomeContent(
        state = state,
        neighbors = neighbors,
        onAddExpense = onAddExpense,
        onExpenseClick = onExpenseClick,
        onPreviousMonth = viewModel::previousMonth,
        onNextMonth = viewModel::nextMonth,
        onSetBudget = onSetBudget,
        snackbarShown = snackbarShown,
        onDuplicateExpense = onDuplicateExpense,
        onDeleteExpense = viewModel::delete,
        picking = MonthPicking(state.month, pickerRange, viewModel::showMonth),
        addButtonModifier = addButtonModifier,
    )
    if (state.deleteFailed) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteFailed,
            text = { Text(stringResource(R.string.home_delete_failed)) },
            confirmButton = {
                TextButton(onClick = viewModel::dismissDeleteFailed) { Text(stringResource(R.string.action_ok)) }
            },
        )
    }
}

@Composable
fun HomeContent(
    state: HomeUiState,
    onAddExpense: () -> Unit,
    onExpenseClick: (Long) -> Unit,
    onPreviousMonth: () -> Unit = {},
    onNextMonth: () -> Unit = {},
    onSetBudget: () -> Unit = {},
    snackbarShown: Boolean = false,
    onDuplicateExpense: (Long) -> Unit = {},
    onDeleteExpense: (Long) -> Unit = {},
    /** The months next to the one shown, for the swipe. */
    neighbors: MonthNeighbors<HomeUiState> = MonthNeighbors(null, null),
    /** F22, F24: the title and the calendar icon open the month picker; null in tests and screenshots that do not need it. */
    picking: MonthPicking? = null,
    addButtonModifier: Modifier = Modifier,
) {
    // 48 dp snackbar plus 16 dp gap.
    val fabLift by animateDpAsState(if (snackbarShown) 64.dp else 0.dp, label = "fabLift")
    val swipe = rememberMonthSwipe(state.canGoForward, onPreviousMonth, onNextMonth)
    Box(Modifier.fillMaxSize().monthSwipe(swipe)) {
        Column(Modifier.fillMaxSize()) {
            MonthPickerHost(picking) { openPicker ->
                SpicciTopBar(
                    title = stringResource(R.string.app_name),
                    actions = {
                        if (openPicker != null) {
                            IconButton(onClick = openPicker, modifier = Modifier.testTag(HomeTags.OPEN_PICKER)) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_calendar),
                                    contentDescription = stringResource(R.string.month_picker_open),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                )
                MonthSelector(
                    title = formatMonthTitle(state.month),
                    canGoForward = state.canGoForward,
                    onPrevious = onPreviousMonth,
                    onNext = onNextMonth,
                    onOpenPicker = openPicker,
                )
            }
            // Expenses dated after the current month are in no total: say so, in text and icon (decided in M7).
            if (state.loaded && !state.canGoForward && state.futureCount > 0) FutureExpensesNote(state.futureCount)
            MonthTransition(state, monthOf = { it.month }, modifier = Modifier.weight(1f), swipe = swipe, neighbors = neighbors) { shown ->
                HomeBody(shown, onExpenseClick, onSetBudget, onDuplicateExpense, onDeleteExpense)
            }
        }
        FloatingActionButton(
            onClick = onAddExpense,
            shape = RoundedCornerShape(Radius.md),
            containerColor = MaterialTheme.spicciColors.accent,
            contentColor = MaterialTheme.spicciColors.onAccent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(start = Spacing.s4, end = Spacing.s4, top = Spacing.s4, bottom = Spacing.s4 + fabLift)
                .then(addButtonModifier)
                .testTag(HomeTags.ADD_EXPENSE),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = stringResource(R.string.home_add_expense),
            )
        }
    }
}

/** What is under the month selector: the budget card with the list, or with the empty month. */
@Composable
private fun HomeBody(
    state: HomeUiState,
    onExpenseClick: (Long) -> Unit,
    onSetBudget: () -> Unit,
    onDuplicateExpense: (Long) -> Unit,
    onDeleteExpense: (Long) -> Unit,
) {
    val summary = state.summary
    when {
        !state.loaded || summary == null -> Unit
        state.days.isEmpty() -> Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = Spacing.s4, end = Spacing.s4, top = Spacing.s1),
        ) {
            BudgetCard(summary = summary, onSetBudget = onSetBudget)
            EmptyMonth(
                monthIndex = state.month.monthValue - 1,
                isPast = state.isPastMonth,
                modifier = Modifier.weight(1f),
            )
        }
        else -> ExpenseList(
            state = state,
            summary = summary,
            onExpenseClick = onExpenseClick,
            onSetBudget = onSetBudget,
            onDuplicate = onDuplicateExpense,
            onDelete = onDeleteExpense,
        )
    }
}

/** F5: the title of the month with the arrows on its sides, as in home.html. Forward stops at the current month. */
@Composable
private fun MonthSelector(title: String, canGoForward: Boolean, onPrevious: () -> Unit, onNext: () -> Unit, onOpenPicker: (() -> Unit)?) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = Spacing.s2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s1),
    ) {
        IconButton(onClick = onPrevious, modifier = Modifier.testTag(HomeTags.PREVIOUS_MONTH)) {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_left),
                contentDescription = stringResource(R.string.home_previous_month),
                tint = tint,
            )
        }
        MonthTitle(title, MaterialTheme.typography.titleMedium, HomeTags.MONTH_TITLE, onOpenPicker, Modifier.weight(1f))
        IconButton(
            onClick = onNext,
            enabled = canGoForward,
            modifier = Modifier.testTag(HomeTags.NEXT_MONTH),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = stringResource(R.string.home_next_month),
                tint = if (canGoForward) tint else tint.copy(alpha = 0.38f),
            )
        }
    }
}

@Composable
private fun EmptyMonth(monthIndex: Int, isPast: Boolean, modifier: Modifier = Modifier) {
    val monthWithPreposition = stringArrayResource(R.array.month_with_preposition)[monthIndex]
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = Spacing.s6, end = Spacing.s6, bottom = 96.dp)
            .testTag(HomeTags.EMPTY),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.s2, Alignment.CenterVertically),
    ) {
        Text(
            text = stringResource(
                if (isPast) R.string.home_empty_past_title else R.string.home_empty_title,
                monthWithPreposition,
            ),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (!isPast) {
            Text(
                text = stringResource(R.string.home_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ExpenseList(
    state: HomeUiState,
    summary: MonthSummary,
    onExpenseClick: (Long) -> Unit,
    onSetBudget: () -> Unit,
    onDuplicate: (Long) -> Unit,
    onDelete: (Long) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(HomeTags.LIST),
        // Bottom room so the + button never covers the last row.
        contentPadding = PaddingValues(start = Spacing.s4, end = Spacing.s4, top = Spacing.s1, bottom = 88.dp),
    ) {
        // The card scrolls with the list, so the rows keep the screen at large font sizes.
        item(key = "budget") {
            BudgetCard(summary = summary, onSetBudget = onSetBudget, modifier = Modifier.padding(bottom = Spacing.s4))
        }
        state.days.forEachIndexed { index, day ->
            item(key = "day_${day.date}") {
                if (index > 0) Spacer(Modifier.height(Spacing.s4))
                DayHeader(day = day, today = state.today)
            }
            items(day.expenses, key = { it.id }) { expense ->
                ExpenseRow(
                    expense = expense,
                    category = state.categories[expense.categoryId],
                    subcategory = expense.subcategoryId?.let(state.subcategories::get),
                    paymentMethod = expense.paymentMethodId?.let(state.paymentMethods::get),
                    onClick = { onExpenseClick(expense.id) },
                    onDuplicate = { onDuplicate(expense.id) },
                    onDelete = { onDelete(expense.id) },
                )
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
private fun ExpenseRow(
    expense: Expense,
    category: Category?,
    subcategory: Subcategory?,
    paymentMethod: PaymentMethod?,
    onClick: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val details = expenseDetailParts(subcategory?.name, paymentMethod?.name)
        .joinToString(stringResource(R.string.home_row_details_separator))
    // Long press (docs/SPEC.md, "Tocco lungo su una spesa"): Duplica and Elimina without going through Edit.
    var menuOpen by remember { mutableStateOf(false) }
    val duplicateAction = stringResource(R.string.home_row_duplicate_action)
    val deleteAction = stringResource(R.string.home_row_delete_action)
    Box {
        ExpenseRowContent(
            expense = expense,
            category = category,
            details = details,
            note = expenseNote(expense.note),
            modifier = Modifier
                .combinedClickable(
                    onClickLabel = stringResource(R.string.home_row_edit),
                    role = Role.Button,
                    onLongClickLabel = stringResource(R.string.home_row_more),
                    onLongClick = { menuOpen = true },
                    onClick = onClick,
                )
                // The same two actions for screen readers and switch access, straight from the row.
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(duplicateAction) { onDuplicate(); true },
                        CustomAccessibilityAction(deleteAction) { onDelete(); true },
                    )
                }
                .testTag(HomeTags.expense(expense.id)),
        )
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            // The menu is a window of its own: test tags must become resource ids here too, for Maestro.
            modifier = Modifier.semantics { testTagsAsResourceId = true },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.home_row_duplicate)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_duplicate), contentDescription = null) },
                onClick = {
                    menuOpen = false
                    onDuplicate()
                },
                modifier = Modifier.testTag(HomeTags.MENU_DUPLICATE),
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.home_row_delete)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) },
                onClick = {
                    menuOpen = false
                    onDelete()
                },
                modifier = Modifier.testTag(HomeTags.MENU_DELETE),
            )
        }
    }
}

@Composable
private fun ExpenseRowContent(expense: Expense, category: Category?, details: String, note: String?, modifier: Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            // The same gap above and below every row, also when the note adds a third line.
            .padding(vertical = Spacing.s2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s3),
    ) {
        CategoryBadge(
            colorIndex = category?.colorIndex ?: 0,
            iconKey = category?.iconKey.orEmpty(),
            size = 36.dp,
            iconSize = 20.dp,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = category?.name.orEmpty(),
                style = MaterialTheme.typography.titleMedium.copy(
                    lineHeight = if (details.isEmpty()) AmountStyles.list.lineHeight else 20.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (details.isNotEmpty()) {
                Text(
                    text = details,
                    // 13/16 as in the mockup row subtitle.
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 16.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // F20: the note on a line of its own, one line with an ellipsis, only when there is one.
            if (note != null) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 16.sp, fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag(HomeTags.note(expense.id)),
                )
            }
        }
        Text(
            text = formatEuro(expense.amountCents),
            style = AmountStyles.list,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** "N spese in mesi futuri": a plain note under the month title, read as one sentence. */
@Composable
private fun FutureExpensesNote(count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.s4)
            .semantics(mergeDescendants = true) { }
            .testTag(HomeTags.FUTURE_NOTE),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_info),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = pluralStringResource(R.plurals.home_future_expenses, count, count),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
