package it.pinnella.spicci.ui.payment

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.calc.moved
import it.pinnella.spicci.domain.calc.PaymentMethodGroups
import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.ui.components.ArchivedRow
import it.pinnella.spicci.ui.components.ChoiceChip
import it.pinnella.spicci.ui.components.ConfirmDeleteDialog
import it.pinnella.spicci.ui.components.DragHandle
import it.pinnella.spicci.ui.components.ItemDialog
import it.pinnella.spicci.ui.components.ItemProblem
import it.pinnella.spicci.ui.components.ListSectionHeader
import it.pinnella.spicci.ui.components.ManagedListTags
import it.pinnella.spicci.ui.components.SpicciTopBar
import it.pinnella.spicci.ui.components.moveActions
import it.pinnella.spicci.ui.components.paymentMethodIcon
import it.pinnella.spicci.ui.theme.Spacing
import sh.calvin.reorderable.ReorderableColumn

/** Test tags, also resource ids for Maestro. */
object PaymentMethodsTags {
    const val ADD = "payment_methods_add"
    const val GROUP_CASH = "payment_method_group_cash"
    const val GROUP_ELECTRONIC = "payment_method_group_electronic"
    fun method(id: Long) = "payment_method_row_$id"
    fun note(id: Long) = "payment_method_note_$id"
    fun handle(id: Long) = "payment_method_handle_$id"
    fun restore(id: Long) = "restore_payment_method_$id"
}

@Composable
fun PaymentMethodsScreen(viewModel: PaymentMethodsViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    PaymentMethodsContent(
        state = state,
        onBack = onBack,
        onAdd = viewModel::openNew,
        onOpen = viewModel::open,
        onRestore = viewModel::restore,
        onReorder = viewModel::reorder,
    )
    state.dialog?.let { dialog ->
        val isNew = dialog.id == null
        ItemDialog(
            title = stringResource(
                if (isNew) R.string.payment_method_dialog_new_title else R.string.payment_method_dialog_title,
            ),
            name = dialog.name,
            confirmLabel = stringResource(if (isNew) R.string.payment_method_add else R.string.list_save),
            message = when (dialog.problem) {
                ItemProblem.NameTaken -> stringResource(R.string.payment_method_name_taken)
                ItemProblem.RestoreNameTaken -> stringResource(R.string.payment_method_restore_taken)
                ItemProblem.HasExpenses -> stringResource(R.string.payment_method_has_expenses)
                ItemProblem.Failed -> stringResource(R.string.list_failed)
                null -> null
            },
            busy = dialog.busy,
            onNameChange = viewModel::onDialogNameChange,
            onConfirm = viewModel::confirmDialog,
            onDismiss = viewModel::dismissDialog,
            archived = dialog.archived,
            canDelete = dialog.canDelete,
            onArchive = if (isNew) null else viewModel::archiveFromDialog,
            onRestore = if (isNew) null else viewModel::restoreFromDialog,
            onDelete = if (isNew) null else viewModel::askDelete,
            options = { GroupChoice(selected = dialog.group, enabled = !dialog.busy, onSelect = viewModel::onDialogGroupChange) },
        )
        if (dialog.confirmingDelete) {
            ConfirmDeleteDialog(
                name = dialog.storedName,
                text = stringResource(R.string.payment_method_delete_confirm),
                onConfirm = viewModel::confirmDelete,
                onDismiss = viewModel::cancelDelete,
            )
        }
    }
}

/** F25: the group of the method in the dialog, as two chips of which one is always chosen. */
@Composable
private fun GroupChoice(selected: PaymentGroup?, enabled: Boolean, onSelect: (PaymentGroup) -> Unit) {
    Column {
        Text(
            text = stringResource(R.string.payment_method_group),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
            PaymentGroup.entries.forEach { group ->
                ChoiceChip(
                    label = stringResource(
                        when (group) {
                            PaymentGroup.Cash -> R.string.payment_group_cash
                            PaymentGroup.Electronic -> R.string.payment_group_electronic_short
                        },
                    ),
                    selected = group == selected,
                    onClick = { if (enabled) onSelect(group) },
                    modifier = Modifier.testTag(
                        when (group) {
                            PaymentGroup.Cash -> PaymentMethodsTags.GROUP_CASH
                            PaymentGroup.Electronic -> PaymentMethodsTags.GROUP_ELECTRONIC
                        },
                    ),
                )
            }
        }
    }
}

/** metodi-di-pagamento.html: the two groups, each ordered by its drag handles, help text, then "Archiviati". */
@Composable
fun PaymentMethodsContent(
    state: PaymentMethodsUiState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (PaymentMethod) -> Unit,
    onRestore: (Long) -> Unit,
    onReorder: (List<Long>) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        SpicciTopBar(
            title = stringResource(R.string.payment_methods_title),
            onBack = onBack,
            actions = {
                IconButton(onClick = onAdd, modifier = Modifier.testTag(PaymentMethodsTags.ADD)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = stringResource(R.string.payment_methods_new),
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
                .padding(top = Spacing.s1, bottom = Spacing.s4),
            verticalArrangement = Arrangement.spacedBy(Spacing.s4),
        ) {
            state.message?.let { message ->
                Text(
                    text = stringResource(
                        when (message) {
                            PaymentMethodsMessage.RestoreTaken -> R.string.payment_method_restore_taken
                            PaymentMethodsMessage.Failed -> R.string.list_failed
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
            ActiveMethods(
                methods = state.active,
                revision = state.revision,
                defaultId = state.defaultId,
                onOpen = onOpen,
                onReorder = onReorder,
            )
            Text(
                text = stringResource(R.string.payment_methods_help),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.s4),
            )
            if (state.archived.isNotEmpty()) {
                Column(
                    modifier = Modifier.padding(horizontal = Spacing.s4),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s1),
                ) {
                    ListSectionHeader(stringResource(R.string.payment_methods_archived))
                    val editLabel = stringResource(R.string.payment_methods_edit)
                    state.archived.forEach { method ->
                        ArchivedRow(
                            name = method.name,
                            note = stringResource(R.string.payment_methods_archived_note),
                            onRestore = { onRestore(method.id) },
                            onClick = { onOpen(method) },
                            clickLabel = editLabel,
                            restoreTag = PaymentMethodsTags.restore(method.id),
                            modifier = Modifier.testTag(PaymentMethodsTags.method(method.id)),
                        )
                    }
                }
            }
        }
    }
}

/** F25: cash, then "Pagamento elettronico" with the fixed generic method first. */
@Composable
private fun ActiveMethods(
    methods: PaymentMethodGroups,
    revision: Int,
    defaultId: Long?,
    onOpen: (PaymentMethod) -> Unit,
    onReorder: (List<Long>) -> Unit,
) {
    // The order shown at once after a drop, until the database sends the same order back. One state for the two
    // groups: a move in one never sends back an old order of the other.
    var order by remember(methods, revision) { mutableStateOf(methods) }
    val reorder = { next: PaymentMethodGroups ->
        if (next != order) {
            order = next
            onReorder(next.inOrder.map { it.id })
        }
    }
    MethodSection(title = stringResource(R.string.payment_group_cash)) {
        if (order.cash.isEmpty()) {
            Text(
                text = stringResource(R.string.payment_group_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.s4, vertical = Spacing.s2),
            )
        }
        ReorderableMethods(order.cash, defaultId, onOpen) { reorder(order.copy(cash = it)) }
    }
    MethodSection(title = stringResource(R.string.payment_group_electronic)) {
        order.generic?.let { GenericRow(it) }
        ReorderableMethods(order.electronic, defaultId, onOpen) { reorder(order.copy(electronic = it)) }
    }
}

@Composable
private fun MethodSection(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(horizontal = Spacing.s4)
                .semantics { heading() },
        )
        content()
    }
}

@Composable
private fun ReorderableMethods(
    methods: List<PaymentMethod>,
    defaultId: Long?,
    onOpen: (PaymentMethod) -> Unit,
    onOrder: (List<PaymentMethod>) -> Unit,
) {
    val editLabel = stringResource(R.string.payment_methods_edit)
    ReorderableColumn(list = methods, onSettle = { from, to -> onOrder(methods.moved(from, to)) }) { index, method, isDragging ->
        key(method.id) {
            ReorderableItem {
                Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = if (isDragging) 4.dp else 0.dp) {
                    val moves = moveActions(index, methods.size) { to -> onOrder(methods.moved(index, to)) }
                    MethodRow(
                        method = method,
                        note = if (method.id == defaultId) stringResource(R.string.payment_methods_default) else null,
                        handle = {
                            DragHandle(
                                modifier = Modifier
                                    .draggableHandle()
                                    .testTag(PaymentMethodsTags.handle(method.id)),
                                iconSize = 20.dp,
                            )
                        },
                        endIcon = R.drawable.ic_chevron_right,
                        modifier = Modifier
                            .clickable(onClickLabel = editLabel) { onOpen(method) }
                            .semantics { customActions = moves },
                    )
                }
            }
        }
    }
}

/** "Pagamento elettronico" without saying which: always there, no handle, a padlock instead of the arrow. */
@Composable
private fun GenericRow(method: PaymentMethod) = MethodRow(
    method = method,
    note = stringResource(R.string.payment_methods_generic_note),
    handle = { Spacer(Modifier.width(44.dp)) },
    endIcon = R.drawable.ic_lock,
    modifier = Modifier.semantics(mergeDescendants = true) { },
)

@Composable
private fun MethodRow(
    method: PaymentMethod,
    /** Second line: the proposed method, or the generic one. */
    note: String?,
    handle: @Composable () -> Unit,
    @DrawableRes endIcon: Int,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = Spacing.s1, end = Spacing.s4)
            .testTag(PaymentMethodsTags.method(method.id)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        handle()
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(colors.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(paymentMethodIcon(method)),
                contentDescription = null,
                tint = colors.onSecondaryContainer,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(Spacing.s3))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = Spacing.s2),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = method.name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (note != null) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 16.sp),
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.testTag(PaymentMethodsTags.note(method.id)),
                )
            }
        }
        Icon(
            painter = painterResource(endIcon),
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}
