package it.pinnella.spicci.ui.category

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.pinnella.spicci.R
import it.pinnella.spicci.ui.components.CategoryBadge
import it.pinnella.spicci.ui.components.CategoryIcon
import it.pinnella.spicci.ui.components.ChoiceChip
import it.pinnella.spicci.ui.components.ConfirmDeleteDialog
import it.pinnella.spicci.ui.components.IconChip
import it.pinnella.spicci.ui.components.SubcategoryNameDialog
import it.pinnella.spicci.ui.components.SpicciTopBar
import it.pinnella.spicci.ui.components.categoryColor
import it.pinnella.spicci.ui.theme.Radius
import it.pinnella.spicci.ui.theme.Spacing
import it.pinnella.spicci.ui.theme.spicciColors

/** Test tags, also resource ids for Maestro. */
object NewCategoryTags {
    const val NAME = "category_name"
    const val CREATE = "create_category"
    const val ADD_SUBCATEGORY = "add_subcategory"
    const val ARCHIVE = "edit_category_archive"
    const val RESTORE = "edit_category_restore"
    const val DELETE = "edit_category_delete"
    const val MESSAGE = "edit_category_message"
    fun subcategory(index: Int) = "new_subcategory_$index"
    fun color(index: Int) = "color_$index"
    fun icon(key: String) = "icon_$key"
}

@Composable
fun NewCategoryScreen(
    viewModel: NewCategoryViewModel,
    onCreated: (Long) -> Unit,
    onClose: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.createdId) { state.createdId?.let(onCreated) }
    LaunchedEffect(state.closed) { if (state.closed) onClose() }
    NewCategoryContent(
        state = state,
        onNameChange = viewModel::onNameChange,
        onSelectColor = viewModel::selectColor,
        onSelectIcon = viewModel::selectIcon,
        onAddSubcategory = viewModel::openSubcategoryDialog,
        onRemoveSubcategory = viewModel::removeSubcategory,
        onCreate = viewModel::create,
        onClose = onClose,
        onArchive = viewModel::archive,
        onRestore = viewModel::restore,
        onDelete = viewModel::askDelete,
    )
    if (state.confirmingDelete) {
        ConfirmDeleteDialog(
            name = state.storedName,
            text = stringResource(R.string.edit_category_delete_confirm),
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::cancelDelete,
        )
    }
    state.subcategoryDraft?.let { name ->
        SubcategoryNameDialog(
            name = name,
            error = if (state.subcategoryTaken) stringResource(R.string.subcategory_name_taken) else null,
            busy = false,
            onNameChange = viewModel::onSubcategoryNameChange,
            onConfirm = viewModel::confirmSubcategory,
            onDismiss = viewModel::dismissSubcategoryDialog,
        )
    }
}

@Composable
fun NewCategoryContent(
    state: NewCategoryUiState,
    onNameChange: (String) -> Unit,
    onSelectColor: (Int) -> Unit,
    onSelectIcon: (String) -> Unit,
    onAddSubcategory: () -> Unit,
    onRemoveSubcategory: (Int) -> Unit,
    onCreate: () -> Unit,
    onClose: () -> Unit,
    onArchive: () -> Unit = {},
    onRestore: () -> Unit = {},
    onDelete: () -> Unit = {},
) {
    val focusRequester = remember { FocusRequester() }
    // A new category starts from its name; Edit opens without the keyboard.
    LaunchedEffect(Unit) { if (!state.editing) focusRequester.requestFocus() }

    Column(Modifier.fillMaxSize()) {
        SpicciTopBar(
            title = stringResource(if (state.editing) R.string.edit_category_title else R.string.new_category_title),
            onClose = onClose,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.s4, end = Spacing.s4, top = Spacing.s1, bottom = Spacing.s4),
            verticalArrangement = Arrangement.spacedBy(Spacing.s6),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
            ) {
                CategoryBadge(colorIndex = state.colorIndex, iconKey = state.iconKey, size = 56.dp, iconSize = 24.dp)
                OutlinedTextField(
                    value = state.name,
                    onValueChange = onNameChange,
                    label = { Text(stringResource(R.string.new_category_name)) },
                    singleLine = true,
                    isError = state.nameTaken || state.createFailed,
                    supportingText = when {
                        state.nameTaken -> {
                            { Text(stringResource(R.string.new_category_name_taken)) }
                        }
                        state.createFailed -> {
                            { Text(stringResource(R.string.new_category_error_create_failed)) }
                        }
                        else -> null
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    shape = RoundedCornerShape(Radius.sm),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .testTag(NewCategoryTags.NAME),
                )
            }
            Section(title = stringResource(R.string.new_category_color)) {
                ColorGrid(selected = state.colorIndex, onSelect = onSelectColor)
            }
            Section(title = stringResource(R.string.new_category_icon)) {
                IconGrid(selected = state.iconKey, onSelect = onSelectIcon)
            }
            if (state.editing) {
                EditCategoryActions(state = state, onArchive = onArchive, onRestore = onRestore, onDelete = onDelete)
            } else {
                Section(title = stringResource(R.string.new_category_subcategories), spacing = Spacing.s2) {
                    SubcategoryList(names = state.subcategories, onAdd = onAddSubcategory, onRemove = onRemoveSubcategory)
                }
            }
        }
        Button(
            onClick = onCreate,
            enabled = state.canCreate,
            shape = RoundedCornerShape(Radius.xl),
            modifier = Modifier
                .padding(start = Spacing.s4, end = Spacing.s4, bottom = Spacing.s4)
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .testTag(NewCategoryTags.CREATE),
        ) {
            Text(
                stringResource(if (state.editing) R.string.edit_category_save else R.string.new_category_create),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

/** Edit category: the archived note, Archivia or Ripristina, Elimina (only without expenses), and what went wrong. */
@Composable
private fun EditCategoryActions(
    state: NewCategoryUiState,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s2)) {
        if (state.archived) {
            Text(
                text = stringResource(R.string.edit_category_archived),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        state.problem?.let { problem ->
            Text(
                text = stringResource(
                    when (problem) {
                        EditCategoryProblem.RestoreNameTaken -> R.string.categories_restore_taken
                        EditCategoryProblem.HasExpenses -> R.string.edit_category_has_expenses
                        EditCategoryProblem.Failed -> R.string.list_failed
                        EditCategoryProblem.Gone -> R.string.edit_category_gone
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .testTag(NewCategoryTags.MESSAGE)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (state.loaded && state.problem != EditCategoryProblem.Gone) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                if (state.archived) {
                    OutlinedButton(
                        onClick = onRestore,
                        enabled = !state.saving,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.testTag(NewCategoryTags.RESTORE),
                    ) { Text(stringResource(R.string.list_restore)) }
                } else {
                    OutlinedButton(
                        onClick = onArchive,
                        enabled = !state.saving,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.testTag(NewCategoryTags.ARCHIVE),
                    ) { Text(stringResource(R.string.list_archive)) }
                }
                if (state.canDelete) {
                    TextButton(
                        onClick = onDelete,
                        enabled = !state.saving,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag(NewCategoryTags.DELETE),
                    ) { Text(stringResource(R.string.list_delete)) }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, spacing: Dp = Spacing.s3, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
    }
}

/** Five columns, items centred in equal cells, 12 dp between rows (mockup grid). */
@Composable
private fun <T> FiveColumnGrid(items: List<T>, cell: @Composable (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s3)) {
        items.chunked(5).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s3)) {
                rowItems.forEach { item ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { cell(item) }
                }
                repeat(5 - rowItems.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ColorGrid(selected: Int, onSelect: (Int) -> Unit) {
    val names = stringArrayResource(R.array.category_color_names)
    val ringColor = MaterialTheme.colorScheme.primary
    FiveColumnGrid(items = (0..9).toList()) { index ->
        val isSelected = index == selected
        Box(
            modifier = Modifier
                .size(44.dp)
                .then(
                    if (isSelected) {
                        Modifier.drawBehind {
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
                .clip(CircleShape)
                .background(categoryColor(index))
                .clickable(role = Role.RadioButton, onClick = { onSelect(index) })
                .semantics {
                    contentDescription = names[index]
                    this.selected = isSelected
                }
                .testTag(NewCategoryTags.color(index)),
            contentAlignment = Alignment.Center,
        ) {
            if (isSelected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = MaterialTheme.spicciColors.onCategory,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun IconGrid(selected: String, onSelect: (String) -> Unit) {
    FiveColumnGrid(items = CategoryIcon.entries) { icon ->
        val isSelected = icon.key == selected
        val label = stringResource(icon.label)
        val colors = MaterialTheme.colorScheme
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .then(
                    if (isSelected) {
                        Modifier.background(colors.secondaryContainer)
                    } else {
                        Modifier.border(1.dp, colors.outlineVariant, CircleShape)
                    },
                )
                .clickable(role = Role.RadioButton, onClick = { onSelect(icon.key) })
                .semantics {
                    contentDescription = label
                    this.selected = isSelected
                }
                .testTag(NewCategoryTags.icon(icon.key)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon.drawable),
                contentDescription = null,
                tint = if (isSelected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Subcategories typed so far (tap one to take it away) and the "Aggiungi" chip. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubcategoryList(names: List<String>, onAdd: () -> Unit, onRemove: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
        names.forEachIndexed { index, name ->
            val removeLabel = stringResource(R.string.new_category_remove_subcategory, name)
            ChoiceChip(
                label = name,
                selected = true,
                onClick = { onRemove(index) },
                trailingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                modifier = Modifier
                    .semantics { contentDescription = removeLabel }
                    .testTag(NewCategoryTags.subcategory(index)),
            )
        }
        IconChip(
            label = stringResource(R.string.new_expense_add_subcategory),
            icon = R.drawable.ic_add,
            onClick = onAdd,
            description = stringResource(R.string.new_expense_add_subcategory_description),
            modifier = Modifier.testTag(NewCategoryTags.ADD_SUBCATEGORY),
        )
    }
}
