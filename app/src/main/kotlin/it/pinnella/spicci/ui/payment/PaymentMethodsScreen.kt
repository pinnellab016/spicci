package it.pinnella.spicci.ui.payment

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
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.calc.moved
import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.ui.components.ArchivedRow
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
    const val LAST_USED = "payment_method_last_used"
    fun method(id: Long) = "payment_method_row_$id"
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

/** metodi-di-pagamento.html: active methods by drag handle, help text, then "Archiviati". */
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
                lastUsedId = state.lastUsedId,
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

@Composable
private fun ActiveMethods(
    methods: List<PaymentMethod>,
    revision: Int,
    lastUsedId: Long?,
    onOpen: (PaymentMethod) -> Unit,
    onReorder: (List<Long>) -> Unit,
) {
    // The order shown at once after a drop, until the database sends the same order back.
    var order by remember(methods, revision) { mutableStateOf(methods) }
    val move = { from: Int, to: Int ->
        val next = order.moved(from, to)
        if (next != order) {
            order = next
            onReorder(next.map { it.id })
        }
    }
    val editLabel = stringResource(R.string.payment_methods_edit)
    ReorderableColumn(list = order, onSettle = { from, to -> move(from, to) }) { index, method, isDragging ->
        key(method.id) {
            ReorderableItem {
                Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = if (isDragging) 4.dp else 0.dp) {
                    val moves = moveActions(index, order.size) { to -> move(index, to) }
                    MethodRow(
                        method = method,
                        lastUsed = method.id == lastUsedId,
                        handle = {
                            DragHandle(
                                modifier = Modifier
                                    .draggableHandle()
                                    .testTag(PaymentMethodsTags.handle(method.id)),
                                iconSize = 20.dp,
                            )
                        },
                        modifier = Modifier
                            .clickable(onClickLabel = editLabel) { onOpen(method) }
                            .semantics { customActions = moves },
                    )
                }
            }
        }
    }
}

@Composable
private fun MethodRow(
    method: PaymentMethod,
    lastUsed: Boolean,
    handle: @Composable () -> Unit,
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
                painter = painterResource(paymentMethodIcon(method.name)),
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
            if (lastUsed) {
                Text(
                    text = stringResource(R.string.payment_methods_last_used),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 16.sp),
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.testTag(PaymentMethodsTags.LAST_USED),
                )
            }
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}
