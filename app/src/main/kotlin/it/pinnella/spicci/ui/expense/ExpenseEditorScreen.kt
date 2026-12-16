package it.pinnella.spicci.ui.expense

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.calc.PaymentMethodGroups
import it.pinnella.spicci.domain.model.Category
import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.domain.model.Subcategory
import it.pinnella.spicci.domain.money.KeypadKey
import it.pinnella.spicci.domain.validation.ExpenseError
import it.pinnella.spicci.ui.components.AmountKeypad
import it.pinnella.spicci.ui.components.CategoryBadge
import it.pinnella.spicci.ui.components.ChoiceChip
import it.pinnella.spicci.ui.components.IconChip
import it.pinnella.spicci.ui.components.SpicciTopBar
import it.pinnella.spicci.ui.components.SubcategoryNameDialog
import it.pinnella.spicci.ui.components.WithItalianLocale
import it.pinnella.spicci.ui.components.formatShortDate
import it.pinnella.spicci.ui.components.paymentMethodIcon
import it.pinnella.spicci.ui.components.pickerMillisToDate
import it.pinnella.spicci.ui.components.toPickerMillis
import it.pinnella.spicci.ui.theme.AmountStyles
import it.pinnella.spicci.ui.theme.Radius
import it.pinnella.spicci.ui.theme.Spacing
import java.time.LocalDate
import kotlinx.coroutines.flow.drop

/** Test tags, also resource ids for Maestro. */
object ExpenseEditorTags {
    const val AMOUNT = "amount"
    const val DATE_CHIP = "date_chip"
    const val METHOD_CHIP = "method_chip"
    const val METHOD_NONE = "method_none"
    const val NEW_CATEGORY = "new_category"
    const val ADD_SUBCATEGORY = "add_subcategory"
    const val NOTE = "note"
    const val SAVE = "save_expense"
    const val DUPLICATE = "duplicate_expense"
    const val DELETE = "delete_expense"
    const val MESSAGE = "editor_message"
    fun category(id: Long) = "category_$id"
    fun subcategory(id: Long) = "subcategory_$id"
    fun method(id: Long) = "method_$id"
}

@Composable
fun ExpenseEditorScreen(
    viewModel: ExpenseEditorViewModel,
    onClose: () -> Unit,
    onNewCategory: () -> Unit,
    /** Edit only: opens a copy of this expense. */
    onDuplicate: (() -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) onClose() }
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshToday()
        onPauseOrDispose { }
    }
    ExpenseEditorContent(
        state = state,
        actions = EditorActions(
            onKey = viewModel::onKey,
            onSelectCategory = viewModel::selectCategory,
            onSelectSubcategory = viewModel::selectSubcategory,
            onAddSubcategory = viewModel::openSubcategoryDialog,
            onSelectPaymentMethod = viewModel::selectPaymentMethod,
            onNoteChange = viewModel::onNoteChange,
            onSelectDate = viewModel::selectDate,
            onSave = viewModel::save,
            onClose = onClose,
            onNewCategory = onNewCategory,
            onDuplicate = onDuplicate,
            onDelete = viewModel::delete,
        ),
    )
    state.subcategoryDialog?.let { dialog ->
        SubcategoryNameDialog(
            name = dialog.name,
            error = when {
                dialog.nameTaken -> stringResource(R.string.subcategory_name_taken)
                dialog.failed -> stringResource(R.string.subcategory_error_create_failed)
                else -> null
            },
            busy = dialog.saving,
            onNameChange = viewModel::onSubcategoryNameChange,
            onConfirm = viewModel::confirmSubcategory,
            onDismiss = viewModel::dismissSubcategoryDialog,
        )
    }
}

/** What the user can do on the editor; grouped so the content stays testable without a ViewModel. */
class EditorActions(
    val onKey: (KeypadKey) -> Unit,
    val onSelectCategory: (Long) -> Unit,
    val onSelectSubcategory: (Long) -> Unit,
    val onAddSubcategory: () -> Unit,
    val onSelectPaymentMethod: (Long?) -> Unit,
    val onNoteChange: (String) -> Unit,
    val onSelectDate: (LocalDate) -> Unit,
    val onSave: () -> Unit,
    val onClose: () -> Unit,
    val onNewCategory: () -> Unit,
    val onDuplicate: (() -> Unit)?,
    val onDelete: () -> Unit,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpenseEditorContent(state: ExpenseEditorUiState, actions: EditorActions) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var noteFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val isEdit = state.mode is EditorMode.Edit
    // While the phone keyboard is up for the note, the app keypad steps aside.
    val showKeypad = !(noteFocused && WindowInsets.isImeVisible)

    Column(Modifier.fillMaxSize()) {
        SpicciTopBar(
            title = stringResource(if (isEdit) R.string.edit_expense_title else R.string.new_expense_title),
            onClose = actions.onClose,
            actions = if (isEdit) {
                {
                    EditActions(
                        enabled = !state.saving && !state.loading && !state.expenseGone,
                        onDuplicate = actions.onDuplicate,
                        onDelete = actions.onDelete,
                    )
                }
            } else {
                null
            },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = Spacing.s4),
            verticalArrangement = Arrangement.spacedBy(Spacing.s4),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.s4),
            ) {
                AmountAndChips(
                    state = state,
                    onAmountClick = { focusManager.clearFocus() },
                    onDateClick = { showDatePicker = true },
                    onSelectPaymentMethod = actions.onSelectPaymentMethod,
                )
                CategoryRow(
                    categories = state.categories,
                    selectedId = state.selectedCategoryId,
                    onSelect = actions.onSelectCategory,
                    onNewCategory = actions.onNewCategory,
                )
                if (state.selectedCategoryId != null) {
                    SubcategoryChips(
                        subcategories = state.subcategories,
                        selectedId = state.selectedSubcategoryId,
                        canAdd = state.canAddSubcategory,
                        onSelect = actions.onSelectSubcategory,
                        onAdd = actions.onAddSubcategory,
                    )
                }
                NoteField(
                    note = state.note,
                    noteRevision = state.noteRevision,
                    onNoteChange = actions.onNoteChange,
                    onFocusChange = { noteFocused = it },
                    onDone = { focusManager.clearFocus() },
                )
            }
            Column(
                modifier = Modifier.padding(horizontal = Spacing.s4),
                verticalArrangement = Arrangement.spacedBy(Spacing.s2),
            ) {
                EditorMessage(state)
                if (showKeypad) {
                    AmountKeypad(
                        onKey = { key ->
                            focusManager.clearFocus()
                            actions.onKey(key)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Button(
                onClick = actions.onSave,
                enabled = !state.saving && !state.loading && !state.expenseGone,
                shape = RoundedCornerShape(Radius.xl),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .padding(horizontal = Spacing.s4)
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag(ExpenseEditorTags.SAVE),
            ) {
                Text(
                    stringResource(if (isEdit) R.string.edit_expense_save else R.string.new_expense_save),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }

    if (showDatePicker) WithItalianLocale {
        ExpenseDatePicker(
            date = state.date,
            today = state.today,
            onConfirm = { date ->
                showDatePicker = false
                actions.onSelectDate(date)
            },
            onDismiss = { showDatePicker = false },
        )
    }
}

@Composable
private fun EditActions(enabled: Boolean, onDuplicate: (() -> Unit)?, onDelete: () -> Unit) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant.let { if (enabled) it else it.copy(alpha = 0.38f) }
    Row {
        if (onDuplicate != null) {
            IconButton(
                onClick = onDuplicate,
                enabled = enabled,
                modifier = Modifier.testTag(ExpenseEditorTags.DUPLICATE),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_duplicate),
                    contentDescription = stringResource(R.string.edit_expense_duplicate),
                    tint = tint,
                )
            }
        }
        IconButton(
            onClick = onDelete,
            enabled = enabled,
            modifier = Modifier.testTag(ExpenseEditorTags.DELETE),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_delete),
                contentDescription = stringResource(R.string.edit_expense_delete),
                tint = tint,
            )
        }
    }
}

@Composable
private fun AmountAndChips(
    state: ExpenseEditorUiState,
    onAmountClick: () -> Unit,
    onDateClick: () -> Unit,
    onSelectPaymentMethod: (Long?) -> Unit,
) {
    val amountText = state.amount.displayText()
    val amountDescription = stringResource(R.string.new_expense_amount_description, amountText)
    val dateText = dateChipText(state.date, state.today)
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
                .clickable(onClick = onAmountClick, indication = null, interactionSource = null)
                .testTag(ExpenseEditorTags.AMOUNT)
                .semantics {
                    contentDescription = amountDescription
                    liveRegion = LiveRegionMode.Polite
                },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
            IconChip(
                label = dateText,
                icon = R.drawable.ic_calendar,
                onClick = onDateClick,
                description = stringResource(R.string.new_expense_date_description, dateText),
                modifier = Modifier.testTag(ExpenseEditorTags.DATE_CHIP),
            )
            PaymentMethodChip(
                methods = state.paymentMethods,
                selected = state.selectedPaymentMethod,
                onSelect = onSelectPaymentMethod,
            )
        }
    }
}

@Composable
private fun PaymentMethodChip(
    methods: PaymentMethodGroups,
    selected: PaymentMethod?,
    onSelect: (Long?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val none = stringResource(R.string.new_expense_payment_method_none)
    val select = { id: Long? ->
        open = false
        onSelect(id)
    }
    Box {
        IconChip(
            label = selected?.name ?: stringResource(R.string.new_expense_no_payment_method),
            icon = selected?.let { paymentMethodIcon(it) } ?: R.drawable.ic_cat_card,
            onClick = { open = true },
            description = stringResource(R.string.new_expense_payment_method_description, selected?.name ?: none),
            modifier = Modifier.testTag(ExpenseEditorTags.METHOD_CHIP),
        )
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(Radius.sm),
            // The menu is a popup window: test tags must become resource ids here too, for Maestro.
            modifier = Modifier
                .widthIn(min = 274.dp)
                .semantics { testTagsAsResourceId = true },
        ) {
            // F25, nuova-spesa-pagamento.html: cash, then "Pagamento elettronico" with its methods indented, then none.
            methods.cash.forEach { MethodMenuItem(it, selected, onSelect = select) }
            if (methods.cash.isNotEmpty()) MenuDivider()
            methods.generic?.let { MethodMenuItem(it, selected, isHeading = true, onSelect = select) }
            methods.electronic.forEach { MethodMenuItem(it, selected, indented = true, onSelect = select) }
            MenuDivider()
            MethodMenuItem(
                label = none,
                icon = R.drawable.ic_remove,
                checked = selected == null,
                tag = ExpenseEditorTags.METHOD_NONE,
                onClick = { select(null) },
            )
        }
    }
}

@Composable
private fun MenuDivider() = HorizontalDivider(
    modifier = Modifier.padding(vertical = Spacing.s1),
    color = MaterialTheme.colorScheme.outlineVariant,
)

@Composable
private fun MethodMenuItem(
    method: PaymentMethod,
    selected: PaymentMethod?,
    onSelect: (Long?) -> Unit,
    isHeading: Boolean = false,
    indented: Boolean = false,
) = MethodMenuItem(
    label = method.name,
    icon = paymentMethodIcon(method),
    checked = method.id == selected?.id,
    tag = ExpenseEditorTags.method(method.id),
    isHeading = isHeading,
    indented = indented,
    onClick = { onSelect(method.id) },
)

@Composable
private fun MethodMenuItem(
    label: String,
    @DrawableRes icon: Int,
    checked: Boolean,
    tag: String,
    onClick: () -> Unit,
    isHeading: Boolean = false,
    indented: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val content = if (checked) colors.onSecondaryContainer else colors.onSurface
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (checked || isHeading) FontWeight.Medium else FontWeight.Normal,
            )
        },
        onClick = onClick,
        leadingIcon = {
            Icon(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
        },
        trailingIcon = if (checked) {
            {
                Icon(painter = painterResource(R.drawable.ic_check), contentDescription = null, modifier = Modifier.size(20.dp))
            }
        } else {
            null
        },
        colors = MenuDefaults.itemColors(textColor = content, leadingIconColor = content, trailingIconColor = content),
        contentPadding = PaddingValues(start = if (indented) 40.dp else Spacing.s4, end = Spacing.s4),
        modifier = Modifier
            .background(if (checked) colors.secondaryContainer else Color.Transparent)
            .semantics { this.selected = checked }
            .testTag(tag),
    )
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
            .testTag(ExpenseEditorTags.category(category.id)),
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
            .testTag(ExpenseEditorTags.NEW_CATEGORY),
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
private fun SubcategoryChips(
    subcategories: List<Subcategory>,
    selectedId: Long?,
    canAdd: Boolean,
    onSelect: (Long) -> Unit,
    onAdd: () -> Unit,
) {
    FlowRow(
        modifier = Modifier.padding(horizontal = Spacing.s4),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        subcategories.forEach { subcategory ->
            ChoiceChip(
                label = subcategory.name,
                selected = subcategory.id == selectedId,
                onClick = { onSelect(subcategory.id) },
                modifier = Modifier.testTag(ExpenseEditorTags.subcategory(subcategory.id)),
            )
        }
        if (canAdd) {
            IconChip(
                label = stringResource(R.string.new_expense_add_subcategory),
                icon = R.drawable.ic_add,
                onClick = onAdd,
                description = stringResource(R.string.new_expense_add_subcategory_description),
                modifier = Modifier.testTag(ExpenseEditorTags.ADD_SUBCATEGORY),
            )
        }
    }
}

/** One-line note on a filled 48 dp field, as in the mockup. Uses the phone keyboard. */
@Composable
private fun NoteField(
    note: String,
    noteRevision: Int,
    onNoteChange: (String) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    onDone: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(R.string.new_expense_note_description)
    val fieldState = rememberTextFieldState(note)
    val currentOnNoteChange by rememberUpdatedState(onNoteChange)
    // The ViewModel owns the note (Edit fills it after reading the expense): follow it, and report typing.
    // Only a note set from outside (Edit/Duplicate prefill) goes into the field: pushing back every
    // change would race with fast typing and drop characters.
    LaunchedEffect(noteRevision) {
        if (fieldState.text.toString() != note) fieldState.setTextAndPlaceCursorAtEnd(note)
    }
    LaunchedEffect(fieldState) {
        // The first value is the field's starting text, which came from the ViewModel: sending it back
        // late could overwrite a note loaded in the meantime (Edit, Duplicate) with an empty one.
        snapshotFlow { fieldState.text.toString() }.drop(1).collect { currentOnNoteChange(it) }
    }
    BasicTextField(
        state = fieldState,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Done,
        ),
        onKeyboardAction = { onDone() },
        modifier = Modifier
            .padding(horizontal = Spacing.s4)
            .fillMaxWidth()
            .onFocusChanged { onFocusChange(it.isFocused) }
            .semantics { contentDescription = description }
            .testTag(ExpenseEditorTags.NOTE),
        decorator = TextFieldDecorator { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(colors.surfaceContainerHigh, RoundedCornerShape(Radius.sm))
                    .padding(horizontal = Spacing.s4),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (fieldState.text.isEmpty()) {
                    Text(
                        text = stringResource(R.string.new_expense_note_placeholder),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurfaceVariant,
                    )
                }
                innerTextField()
            }
        },
    )
}

/** One message at a time above the keypad, in the order the user meets the fields. */
@Composable
private fun EditorMessage(state: ExpenseEditorUiState) {
    val errors = state.errors
    val text = when {
        state.expenseGone -> stringResource(R.string.edit_expense_gone)
        state.saveFailed -> stringResource(R.string.new_expense_error_save_failed)
        state.deleteFailed -> stringResource(R.string.edit_expense_error_delete_failed)
        ExpenseError.AmountNotPositive in errors -> stringResource(R.string.new_expense_error_amount)
        state.archivedCategoryName != null ->
            stringResource(R.string.new_expense_archived_category, state.archivedCategoryName)
        ExpenseError.CategoryMissing in errors -> stringResource(R.string.new_expense_error_category)
        ExpenseError.SubcategoryNotInCategory in errors -> stringResource(R.string.new_expense_error_subcategory)
        ExpenseError.DateInFuture in errors -> stringResource(R.string.new_expense_error_future_date)
        else -> null
    } ?: return
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(ExpenseEditorTags.MESSAGE)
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
