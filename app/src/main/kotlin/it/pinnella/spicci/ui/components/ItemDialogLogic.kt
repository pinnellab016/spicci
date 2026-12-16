package it.pinnella.spicci.ui.components

import it.pinnella.spicci.data.repo.ItemChange
import it.pinnella.spicci.domain.model.Expense
import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.validation.ListItem
import it.pinnella.spicci.domain.validation.canDeleteItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The dialog of one subcategory or payment method, or of a new one. */
data class ItemDialogState(
    /** Null for a new item. */
    val id: Long?,
    val name: String,
    val archived: Boolean = false,
    /** Elimina is offered only for an item without expenses (an expense waiting for "Annulla" counts). */
    val canDelete: Boolean = false,
    val problem: ItemProblem? = null,
    val busy: Boolean = false,
    /** "Eliminare X?" is up. */
    val confirmingDelete: Boolean = false,
    /** A new subcategory: the category it goes into. */
    val parentId: Long? = null,
    /** F25, payment methods only: the group chosen in the dialog. */
    val group: PaymentGroup? = null,
    /** The name as stored: the title of "Eliminare X?" and the base to know if the name was changed. */
    val storedName: String = "",
    /** The count of expenses is done: [canDelete] is final. */
    val deleteChecked: Boolean = false,
    /** Which opening of the dialog this is. */
    val session: Int = 0,
)

/**
 * What the dialog of a subcategory or payment method does, shared by the Categories and the Payment
 * methods pages. Every write goes to the repository, which checks names and expenses again inside
 * its transaction; this class only keeps the dialog state.
 */
class ItemDialogLogic(
    private val scope: CoroutineScope,
    private val itemOf: (id: Long) -> ListItem,
    private val countUsing: suspend (ListItem) -> Int,
    /** The expense whose "Annulla" is still offered now, or null. */
    private val waitingForUndo: () -> Expense?,
    /** Gets the dialog as it was confirmed: the name, and the category or the group it goes into. */
    private val create: suspend (ItemDialogState) -> ItemChange,
    private val rename: suspend (id: Long, name: String) -> ItemChange,
    private val archive: suspend (id: Long) -> ItemChange,
    private val restore: suspend (id: Long) -> ItemChange,
    private val delete: suspend (id: Long, waitingForUndo: Expense?) -> ItemChange,
    /** F25, payment methods only. Does nothing when the item is already in that group. */
    private val setGroup: suspend (id: Long, group: PaymentGroup) -> ItemChange = { _, _ -> ItemChange.Done },
) {
    private val _state = MutableStateFlow<ItemDialogState?>(null)
    val state: StateFlow<ItemDialogState?> = _state.asStateFlow()

    /** Bumped at each opening: a late result of a closed dialog must not reach the next one. */
    private var session = 0

    fun openNew(parentId: Long? = null, group: PaymentGroup? = null) {
        _state.value = ItemDialogState(
            id = null, name = "", parentId = parentId, group = group, deleteChecked = true, session = ++session,
        )
    }

    /** Opens an existing item; Elimina appears once the count of its expenses says it can be deleted. */
    fun openExisting(id: Long, name: String, archived: Boolean, group: PaymentGroup? = null) {
        val opened = ++session
        _state.value = ItemDialogState(
            id = id, name = name, storedName = name, archived = archived, group = group, session = opened,
        )
        scope.launch {
            val item = itemOf(id)
            val deletable = try {
                canDeleteItem(item, countUsing(item), waitingForUndo())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
            _state.update { if (it?.session == opened) it.copy(canDelete = deletable, deleteChecked = true) else it }
        }
    }

    fun onNameChange(name: String) = _state.update { it?.copy(name = name, problem = null) }

    fun onGroupChange(group: PaymentGroup) = _state.update { if (it == null || it.busy) it else it.copy(group = group) }

    fun dismiss() {
        _state.value = null
    }

    /** Creates the new item, or saves name and group of the existing one. */
    fun confirm() {
        val current = _state.value ?: return
        if (current.name.isBlank()) return
        run(current, onNameTaken = ItemProblem.NameTaken) {
            if (current.id == null) create(current) else rename(current.id, current.name).thenGroup(current.id, current)
        }
    }

    /** Archivia, keeping a name typed (or a group chosen) and not yet saved (an active item cannot take a name in use). */
    fun archive() = existing(onNameTaken = ItemProblem.NameTaken) { id -> renamedThen(id) { archive(id) } }

    /**
     * Ripristina, after saving a name typed and not yet saved: renaming and restoring an item whose
     * name is now used by an active one is a single step.
     */
    fun restore() = existing(onNameTaken = ItemProblem.RestoreNameTaken) { id -> renamedThen(id) { restore(id) } }

    fun askDelete() = _state.update { if (it?.canDelete == true) it.copy(confirmingDelete = true) else it }

    fun cancelDelete() = _state.update { it?.copy(confirmingDelete = false) }

    /** Elimina: the item goes, with whatever was typed in the field. */
    fun confirmDelete() = existing(onNameTaken = ItemProblem.NameTaken) { id -> delete(id, waitingForUndo()) }

    /** The group comes last: a refused [action] must not move the item, and its expenses in the reports, to another group. */
    private suspend fun renamedThen(id: Long, action: suspend () -> ItemChange): ItemChange {
        val current = _state.value ?: return ItemChange.NotFound
        if (current.name.isNotBlank() && current.name.trim() != current.storedName) {
            val renamed = rename(id, current.name)
            if (renamed != ItemChange.Done) return renamed
            _state.update { if (it?.session == current.session) it.copy(storedName = current.name.trim()) else it }
        }
        return action().thenGroup(id, current)
    }

    /** After a change that went well, the group chosen in the dialog. */
    private suspend fun ItemChange.thenGroup(id: Long, confirmed: ItemDialogState): ItemChange =
        if (this == ItemChange.Done && confirmed.group != null) setGroup(id, confirmed.group) else this

    private fun existing(onNameTaken: ItemProblem, action: suspend (Long) -> ItemChange) {
        val current = _state.value ?: return
        val id = current.id ?: return
        run(current.copy(confirmingDelete = false), onNameTaken) { action(id) }
    }

    private fun run(current: ItemDialogState, onNameTaken: ItemProblem, action: suspend () -> ItemChange) {
        if (current.busy) return
        _state.value = current.copy(busy = true, problem = null)
        scope.launch {
            val result = try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            _state.update { state ->
                // The dialog was closed (and maybe another opened) meanwhile: nothing to show.
                if (state?.session != current.session) return@update state
                when (result) {
                    ItemChange.Done, ItemChange.NotFound, ItemChange.Fixed -> null
                    ItemChange.NameTaken -> state.copy(busy = false, problem = onNameTaken)
                    ItemChange.HasExpenses -> state.copy(busy = false, canDelete = false, problem = ItemProblem.HasExpenses)
                    null -> state.copy(busy = false, problem = ItemProblem.Failed)
                }
            }
        }
    }
}
