package it.pinnella.spicci.ui.expense

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.model.Category
import it.pinnella.spicci.domain.money.KeypadKey
import it.pinnella.spicci.domain.validation.ExpenseError
import it.pinnella.spicci.ui.components.AmountKeypad
import it.pinnella.spicci.ui.components.CategoryBadge
import it.pinnella.spicci.ui.components.SpicciTopBar
import it.pinnella.spicci.ui.components.WithItalianLocale
import it.pinnella.spicci.ui.components.formatShortDate
import it.pinnella.spicci.ui.components.pickerMillisToDate
import it.pinnella.spicci.ui.components.toPickerMillis
import it.pinnella.spicci.ui.theme.AmountStyles
import it.pinnella.spicci.ui.theme.Radius
import it.pinnella.spicci.ui.theme.Spacing
import java.time.LocalDate

/** Test tags, also resource ids for Maestro. */
object NewExpenseTags {
    const val AMOUNT = "amount"
    const val DATE_CHIP = "date_chip"
    const val NEW_CATEGORY = "new_category"
    const val SAVE = "save_expense"
    fun category(id: Long) = "category_$id"
}

@Composable
fun NewExpenseScreen(
    viewModel: NewExpenseViewModel,
    onClose: () -> Unit,
    onNewCategory: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { if (state.saved) onClose() }
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshToday()
        onPauseOrDispose { }
    }
    NewExpenseContent(
        state = state,
        onKey = viewModel::onKey,
        onSelectCategory = viewModel::selectCategory,
        onSelectDate = viewModel::selectDate,
        onSave = viewModel::save,
        onClose = onClose,
        onNewCategory = onNewCategory,
    )
}

@Composable
fun NewExpenseContent(
    state: NewExpenseUiState,
    onKey: (KeypadKey) -> Unit,
    onSelectCategory: (Long) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    onNewCategory: () -> Unit,
) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        SpicciTopBar(title = stringResource(R.string.new_expense_title), onClose = onClose)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = Spacing.s4),
            verticalArrangement = Arrangement.spacedBy(Spacing.s4),
        ) {
            AmountAndDate(state = state, onDateClick = { showDatePicker = true })
            CategoryRow(
                categories = state.categories,
                selectedId = state.selectedCategoryId,
                onSelect = onSelectCategory,
                onNewCategory = onNewCategory,
            )
            Spacer(Modifier.weight(1f))
            Column(
                modifier = Modifier.padding(horizontal = Spacing.s4),
                verticalArrangement = Arrangement.spacedBy(Spacing.s2),
            ) {
                ErrorText(state.errors, state.saveFailed)
                AmountKeypad(onKey = onKey, modifier = Modifier.fillMaxWidth())
            }
            Button(
                onClick = onSave,
                enabled = !state.saving,
                shape = RoundedCornerShape(Radius.xl),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .padding(horizontal = Spacing.s4)
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag(NewExpenseTags.SAVE),
            ) {
                Text(stringResource(R.string.new_expense_save), style = MaterialTheme.typography.titleMedium)
            }
        }
    }

    if (showDatePicker) WithItalianLocale {
        ExpenseDatePicker(
            date = state.date,
            today = state.today,
            onConfirm = { date ->
                showDatePicker = false
                onSelectDate(date)
            },
            onDismiss = { showDatePicker = false },
        )
    }
}

@Composable
private fun AmountAndDate(state: NewExpenseUiState, onDateClick: () -> Unit) {
    val amountText = state.amount.displayText()
    val amountDescription = stringResource(R.string.new_expense_amount_description, amountText)
    val dateText = dateChipText(state.date, state.today)
    val dateDescription = stringResource(R.string.new_expense_date_description, dateText)
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        Text(
            text = amountText,
            style = AmountStyles.display,
            color = if (state.amount.text.isEmpty()) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            modifier = Modifier
                .padding(horizontal = Spacing.s4)
                .testTag(NewExpenseTags.AMOUNT)
                .semantics {
                    contentDescription = amountDescription
                    liveRegion = LiveRegionMode.Polite
                },
        )
        AssistChip(
            onClick = onDateClick,
            label = { Text(dateText, style = MaterialTheme.typography.labelLarge) },
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.ic_calendar),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            shape = RoundedCornerShape(Radius.sm),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = AssistChipDefaults.assistChipColors(
                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                leadingIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            modifier = Modifier
                .testTag(NewExpenseTags.DATE_CHIP)
                .semantics { contentDescription = dateDescription },
        )
    }
}

@Composable
private fun dateChipText(date: LocalDate, today: LocalDate): String = when (date) {
    today -> stringResource(R.string.new_expense_date_today)
    today.minusDays(1) -> stringResource(R.string.new_expense_date_yesterday)
    else -> formatShortDate(date)
}

@Composable
private fun CategoryRow(
    categories: List<Category>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    onNewCategory: () -> Unit,
) {
    val listState = rememberLazyListState()
    // Bring the selected category into view, for example the one just created at the end of the row.
    LaunchedEffect(selectedId, categories) {
        val index = categories.indexOfFirst { it.id == selectedId }
        if (index >= 0) {
            val visible = listState.layoutInfo.visibleItemsInfo.any { info ->
                info.index == index &&
                    info.offset >= 0 &&
                    info.offset + info.size <= listState.layoutInfo.viewportEndOffset
            }
            if (!visible) listState.animateScrollToItem(index)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s2)) {
        Text(
            text = stringResource(R.string.new_expense_category),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.s4),
        )
        LazyRow(
            state = listState,
            // Vertical room for the selection ring, which is drawn outside the circle.
            contentPadding = PaddingValues(horizontal = Spacing.s4, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s5),
        ) {
            items(categories, key = { it.id }) { category ->
                CategoryItem(
                    category = category,
                    selected = category.id == selectedId,
                    onClick = { onSelect(category.id) },
                )
            }
            item(key = "new") { NewCategoryItem(onClick = onNewCategory) }
        }
    }
}

@Composable
private fun CategoryItem(category: Category, selected: Boolean, onClick: () -> Unit) {
    val ringColor = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .width(64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected }
            .testTag(NewExpenseTags.category(category.id)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CategoryBadge(
            colorIndex = category.colorIndex,
            iconKey = category.iconKey,
            size = 48.dp,
            iconSize = 22.dp,
            iconOverride = if (selected) R.drawable.ic_check else null,
            modifier = if (selected) {
                Modifier.drawBehind {
                    // 3 dp gap, then a 2 dp ring, as in the mockup.
                    drawCircle(
                        color = ringColor,
                        radius = size.minDimension / 2 + 4.dp.toPx(),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            } else {
                Modifier
            },
        )
        Text(
            text = category.name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NewCategoryItem(onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(NewExpenseTags.NEW_CATEGORY),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .dashedCircleBorder(MaterialTheme.colorScheme.outline),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = stringResource(R.string.new_expense_new_category),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private fun Modifier.dashedCircleBorder(color: Color): Modifier = drawBehind {
    val strokeWidth = 1.dp.toPx()
    drawCircle(
        color = color,
        radius = size.minDimension / 2 - strokeWidth / 2,
        style = Stroke(
            width = strokeWidth,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
        ),
    )
}

@Composable
private fun ErrorText(errors: Set<ExpenseError>, saveFailed: Boolean) {
    // One message at a time, in the order the user meets the fields.
    val message = when {
        saveFailed -> R.string.new_expense_error_save_failed
        ExpenseError.AmountNotPositive in errors -> R.string.new_expense_error_amount
        ExpenseError.CategoryMissing in errors -> R.string.new_expense_error_category
        ExpenseError.DateInFuture in errors -> R.string.new_expense_error_future_date
        else -> null
    } ?: return
    Text(
        text = stringResource(message),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun ExpenseDatePicker(
    date: LocalDate,
    today: LocalDate,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val lastSelectableDay = today.toEpochDay()
    val selectableDates = remember(today) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                pickerMillisToDate(utcTimeMillis).toEpochDay() <= lastSelectableDay

            override fun isSelectableYear(year: Int): Boolean = year <= today.year
        }
    }
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = date.toPickerMillis(),
        selectableDates = selectableDates,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = pickerState.selectedDateMillis
                    if (millis == null) onDismiss() else onConfirm(pickerMillisToDate(millis))
                },
            ) { Text(stringResource(R.string.date_picker_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.date_picker_cancel)) }
        },
    ) {
        // The dialog window has its own configuration: Italian again inside it.
        WithItalianLocale { DatePicker(state = pickerState) }
    }
}
