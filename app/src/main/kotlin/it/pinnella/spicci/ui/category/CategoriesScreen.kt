package it.pinnella.spicci.ui.category

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.calc.moved
import it.pinnella.spicci.domain.model.Subcategory
import it.pinnella.spicci.ui.components.ArchivedRow
import it.pinnella.spicci.ui.components.CategoryBadge
import it.pinnella.spicci.ui.components.ConfirmDeleteDialog
import it.pinnella.spicci.ui.components.DragHandle
import it.pinnella.spicci.ui.components.ItemDialog
import it.pinnella.spicci.ui.components.ItemDialogState
import it.pinnella.spicci.ui.components.ItemProblem
import it.pinnella.spicci.ui.components.ListSectionHeader
import it.pinnella.spicci.ui.components.ManagedListTags
import it.pinnella.spicci.ui.components.SpicciTopBar
import it.pinnella.spicci.ui.components.moveActions
import it.pinnella.spicci.ui.theme.Spacing
import sh.calvin.reorderable.ReorderableColumn

/** Test tags, also resource ids for Maestro. */
object CategoriesTags {
    const val ADD = "categories_add"
    const val LIST = "categories_list"
    const val EMPTY = "categories_empty"
    fun category(id: Long) = "category_row_$id"
    fun expand(id: Long) = "category_expand_$id"
    fun handle(id: Long) = "category_handle_$id"
    fun subcategory(id: Long) = "subcategory_row_$id"
    fun addSubcategory(categoryId: Long) = "add_subcategory_$categoryId"
    fun restoreCategory(id: Long) = "restore_category_$id"
    fun restoreSubcategory(id: Long) = "restore_subcategory_$id"
}

@Composable
fun CategoriesScreen(
    viewModel: CategoriesViewModel,
    onBack: () -> Unit,
    onNewCategory: () -> Unit,
    onEditCategory: (Long) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CategoriesContent(
        state = state,
        actions = CategoriesActions(
            onBack = onBack,
            onNewCategory = onNewCategory,
            onEditCategory = onEditCategory,
            onReorderCategories = viewModel::reorderCategories,
            onReorderSubcategories = viewModel::reorderSubcategories,
            onRestoreCategory = viewModel::restoreCategory,
            onRestoreSubcategory = viewModel::restoreSubcategory,
            onOpenSubcategory = viewModel::openSubcategory,
            onAddSubcategory = viewModel::addSubcategory,
        ),
    )
    state.dialog?.let { dialog ->
        SubcategoryDialog(
            dialog = dialog,
            onNameChange = viewModel::onDialogNameChange,
            onConfirm = viewModel::confirmDialog,
            onArchive = viewModel::archiveFromDialog,
            onRestore = viewModel::restoreFromDialog,
            onDelete = viewModel::askDelete,
            onDismiss = viewModel::dismissDialog,
        )
        if (dialog.confirmingDelete) {
            ConfirmDeleteDialog(
                name = dialog.storedName,
                text = stringResource(R.string.subcategory_delete_confirm),
                onConfirm = viewModel::confirmDelete,
                onDismiss = viewModel::cancelDelete,
            )
        }
    }
}

class CategoriesActions(
    val onBack: () -> Unit,
    val onNewCategory: () -> Unit,
    val onEditCategory: (Long) -> Unit,
    val onReorderCategories: (List<Long>) -> Unit,
    val onReorderSubcategories: (categoryId: Long, List<Long>) -> Unit,
    val onRestoreCategory: (Long) -> Unit,
    val onRestoreSubcategory: (Long) -> Unit,
    val onOpenSubcategory: (Subcategory) -> Unit,
    val onAddSubcategory: (categoryId: Long) -> Unit,
)

/** categorie.html: active categories by drag handle, subcategories that expand, then "Archiviate". */
@Composable
fun CategoriesContent(state: CategoriesUiState, actions: CategoriesActions) {
    // Categories whose subcategories are open; kept across rotation and process death.
    var expanded by rememberSaveable { mutableStateOf(longArrayOf()) }
    Column(Modifier.fillMaxSize()) {
        SpicciTopBar(
            title = stringResource(R.string.categories_title),
            onBack = actions.onBack,
            actions = {
                IconButton(onClick = actions.onNewCategory, modifier = Modifier.testTag(CategoriesTags.ADD)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = stringResource(R.string.categories_new),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
        if (!state.loaded) return@Column
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = Spacing.s1, bottom = Spacing.s4)
                .testTag(CategoriesTags.LIST),
            verticalArrangement = Arrangement.spacedBy(Spacing.s4),
        ) {
            state.message?.let { ListMessage(it) }
            if (state.active.isEmpty() && state.archived.isEmpty()) {
                Text(
                    text = stringResource(R.string.categories_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = Spacing.s4)
                        .testTag(CategoriesTags.EMPTY),
                )
            }
            ActiveCategories(
                entries = state.active,
                expanded = expanded.toSet(),
                revision = state.revision,
                onToggle = { id ->
                    expanded = if (id in expanded) expanded.filter { it != id }.toLongArray() else expanded + id
                },
                actions = actions,
            )
            if (state.archived.isNotEmpty()) {
                Column(
                    modifier = Modifier.padding(horizontal = Spacing.s4),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s1),
                ) {
                    ListSectionHeader(stringResource(R.string.categories_archived))
                    val editLabel = stringResource(R.string.categories_edit)
                    state.archived.forEach { category ->
                        ArchivedRow(
                            name = category.name,
                            note = stringResource(R.string.categories_archived_note),
                            onRestore = { actions.onRestoreCategory(category.id) },
                            onClick = { actions.onEditCategory(category.id) },
                            clickLabel = editLabel,
                            restoreTag = CategoriesTags.restoreCategory(category.id),
                            modifier = Modifier.testTag(CategoriesTags.category(category.id)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListMessage(message: CategoriesMessage) {
    Text(
        text = stringResource(
            when (message) {
                CategoriesMessage.CategoryRestoreTaken -> R.string.categories_restore_taken
                CategoriesMessage.SubcategoryRestoreTaken -> R.string.subcategory_restore_taken
                CategoriesMessage.Failed -> R.string.list_failed
            },
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier
            .padding(horizontal = Spacing.s4)
            .testTag(ManagedListTags.MESSAGE)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun ActiveCategories(
    entries: List<CategoryEntry>,
    expanded: Set<Long>,
    revision: Int,
    onToggle: (Long) -> Unit,
    actions: CategoriesActions,
) {
    // The order shown at once after a drop, until the database sends the same order back.
    var order by remember(entries, revision) { mutableStateOf(entries) }
    val move = { from: Int, to: Int ->
        val next = order.moved(from, to)
        if (next != order) {
            order = next
            actions.onReorderCategories(next.map { it.category.id })
        }
    }
    ReorderableColumn(list = order, onSettle = { from, to -> move(from, to) }) { index, entry, isDragging ->
        key(entry.category.id) {
            ReorderableItem {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = if (isDragging) 4.dp else 0.dp,
                ) {
                    Column {
                        CategoryRow(
                            entry = entry,
                            expanded = entry.category.id in expanded,
                            onToggle = { onToggle(entry.category.id) },
                            onClick = { actions.onEditCategory(entry.category.id) },
                            handle = {
                                DragHandle(
                                    modifier = Modifier
                                        .draggableHandle()
                                        .testTag(CategoriesTags.handle(entry.category.id)),
                                    iconSize = 20.dp,
                                )
                            },
                            moves = moveActions(index, order.size) { to -> move(index, to) },
                        )
                        if (entry.category.id in expanded) {
                            Subcategories(entry = entry, revision = revision, actions = actions)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(
    entry: CategoryEntry,
    expanded: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    handle: @Composable () -> Unit,
    moves: List<CustomAccessibilityAction>,
) {
    val colors = MaterialTheme.colorScheme
    val category = entry.category
    val count = entry.subcategories.size
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClickLabel = stringResource(R.string.categories_edit), onClick = onClick)
            .semantics { customActions = moves }
            .padding(start = Spacing.s1, end = 2.dp)
            .testTag(CategoriesTags.category(category.id)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        handle()
        CategoryBadge(colorIndex = category.colorIndex, iconKey = category.iconKey, size = 40.dp, iconSize = 20.dp)
        Spacer(Modifier.width(Spacing.s3))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = Spacing.s2),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = category.name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (count == 0) {
                    stringResource(R.string.categories_no_subcategories)
                } else {
                    pluralStringResource(R.plurals.categories_subcategory_count, count, count)
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 16.sp),
                color = colors.onSurfaceVariant,
            )
        }
        IconButton(onClick = onToggle, modifier = Modifier.testTag(CategoriesTags.expand(category.id))) {
            Icon(
                painter = painterResource(if (expanded) R.drawable.ic_expand_less else R.drawable.ic_expand_more),
                contentDescription = stringResource(
                    if (expanded) R.string.categories_collapse else R.string.categories_expand,
                    category.name,
                ),
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** The subcategories of an open category: active ones (reorderable), archived ones, "Aggiungi sottocategoria". */
@Composable
private fun Subcategories(entry: CategoryEntry, revision: Int, actions: CategoriesActions) {
    val categoryId = entry.category.id
    var order by remember(entry.subcategories, revision) { mutableStateOf(entry.subcategories) }
    val move = { from: Int, to: Int ->
        val next = order.moved(from, to)
        if (next != order) {
            order = next
            actions.onReorderSubcategories(categoryId, next.map { it.id })
        }
    }
    val editLabel = stringResource(R.string.categories_edit_subcategory)
    ReorderableColumn(list = order, onSettle = { from, to -> move(from, to) }) { index, subcategory, isDragging ->
        key(subcategory.id) {
            ReorderableItem {
                Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = if (isDragging) 4.dp else 0.dp) {
                    val moves = moveActions(index, order.size) { to -> move(index, to) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clickable(onClickLabel = editLabel) { actions.onOpenSubcategory(subcategory) }
                            .semantics { customActions = moves }
                            .padding(start = SubcategoryIndent)
                            .testTag(CategoriesTags.subcategory(subcategory.id)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = subcategory.name,
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        DragHandle(modifier = Modifier.draggableHandle(), iconSize = 18.dp)
                    }
                }
            }
        }
    }
    entry.archivedSubcategories.forEach { subcategory ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clickable(onClickLabel = editLabel) { actions.onOpenSubcategory(subcategory) }
                .padding(start = SubcategoryIndent, end = Spacing.s2)
                .testTag(CategoriesTags.subcategory(subcategory.id)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = subcategory.name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.subcategory_archived_note),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 16.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(
                onClick = { actions.onRestoreSubcategory(subcategory.id) },
                modifier = Modifier.testTag(CategoriesTags.restoreSubcategory(subcategory.id)),
            ) { Text(stringResource(R.string.list_restore), style = MaterialTheme.typography.labelLarge) }
        }
    }
    TextButton(
        onClick = { actions.onAddSubcategory(categoryId) },
        modifier = Modifier
            .padding(start = SubcategoryIndent - Spacing.s3)
            .height(44.dp)
            .testTag(CategoriesTags.addSubcategory(categoryId)),
    ) {
        Icon(painter = painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Spacing.s2))
        Text(stringResource(R.string.categories_add_subcategory), style = MaterialTheme.typography.labelLarge)
    }
}

/** 84 dp from the content edge (16 dp), as in categorie.html: under the category name. */
private val SubcategoryIndent = 100.dp

@Composable
private fun SubcategoryDialog(
    dialog: ItemDialogState,
    onNameChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isNew = dialog.id == null
    ItemDialog(
        title = stringResource(if (isNew) R.string.subcategory_dialog_title else R.string.subcategory_dialog_edit_title),
        name = dialog.name,
        confirmLabel = stringResource(if (isNew) R.string.subcategory_dialog_confirm else R.string.list_save),
        message = when (dialog.problem) {
            ItemProblem.NameTaken -> stringResource(R.string.subcategory_name_taken)
            ItemProblem.RestoreNameTaken -> stringResource(R.string.subcategory_restore_taken)
            ItemProblem.HasExpenses -> stringResource(R.string.subcategory_has_expenses)
            ItemProblem.Failed -> stringResource(R.string.list_failed)
            null -> null
        },
        busy = dialog.busy,
        onNameChange = onNameChange,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        archived = dialog.archived,
        canDelete = dialog.canDelete,
        onArchive = if (isNew) null else onArchive,
        onRestore = if (isNew) null else onRestore,
        onDelete = if (isNew) null else onDelete,
    )
}
