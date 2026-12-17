package it.pinnella.spicci.ui.payment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import it.pinnella.spicci.AppContainer
import it.pinnella.spicci.data.repo.CreatePaymentMethodResult
import it.pinnella.spicci.data.repo.ExpenseRepository
import it.pinnella.spicci.data.repo.ItemChange
import it.pinnella.spicci.data.repo.PaymentMethodRepository
import it.pinnella.spicci.domain.calc.PaymentMethodGroups
import it.pinnella.spicci.domain.calc.defaultPaymentMethodId
import it.pinnella.spicci.domain.calc.paymentMethodGroups
import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.domain.model.PaymentMethodType
import it.pinnella.spicci.domain.validation.ListItem
import it.pinnella.spicci.ui.components.ItemDialogLogic
import it.pinnella.spicci.ui.components.ItemDialogState
import it.pinnella.spicci.ui.expense.RecentlyDeleted
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A message on the page itself (not in the dialog). */
enum class PaymentMethodsMessage { RestoreTaken, Failed }

data class PaymentMethodsUiState(
    /** Active methods by group (F25), in their order: the lists the user reorders, and the order of New expense. */
    val active: PaymentMethodGroups = PaymentMethodGroups(),
    /** Section "Archiviati". */
    val archived: List<PaymentMethod> = emptyList(),
    /** F18: the method New expense proposes ("Predefinito"), the same rule as New expense: [defaultPaymentMethodId]. */
    val defaultId: Long? = null,
    val dialog: ItemDialogState? = null,
    val message: PaymentMethodsMessage? = null,
    /** Bumped when a reorder was refused (the list changed meanwhile): the page drops the order it showed. */
    val revision: Int = 0,
    val loaded: Boolean = false,
)

/** Metodi di pagamento (F18): reorder, rename, archive, restore, delete if never used, add. */
class PaymentMethodsViewModel(
    private val methods: PaymentMethodRepository,
    expenses: ExpenseRepository,
    recentlyDeleted: RecentlyDeleted,
    clock: Clock,
) : ViewModel() {

    private val message = MutableStateFlow<PaymentMethodsMessage?>(null)
    private val revision = MutableStateFlow(0)

    private val dialogLogic = ItemDialogLogic(
        scope = viewModelScope,
        itemOf = { ListItem.PaymentMethod(it) },
        countUsing = expenses::countUsing,
        waitingForUndo = { recentlyDeleted.waiting(clock.millis()) },
        create = { dialog ->
            when (methods.create(dialog.name, checkNotNull(dialog.group))) {
                is CreatePaymentMethodResult.Created -> ItemChange.Done
                CreatePaymentMethodResult.NameTaken -> ItemChange.NameTaken
            }
        },
        rename = methods::rename,
        archive = methods::archive,
        restore = methods::restore,
        delete = methods::delete,
        setGroup = methods::setGroup,
    )

    val uiState: StateFlow<PaymentMethodsUiState> = combine(
        methods.observeAll(),
        dialogLogic.state,
        message,
        revision,
    ) { all, dialog, shownMessage, shownRevision ->
        PaymentMethodsUiState(
            active = paymentMethodGroups(all.filter { !it.archived }),
            archived = all.filter { it.archived },
            defaultId = defaultPaymentMethodId(all),
            dialog = dialog,
            message = shownMessage,
            revision = shownRevision,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PaymentMethodsUiState())

    /** [orderedIds]: every active method, cash, generic and electronic, in the new order (drag handle, "Sposta su", "Sposta giù"). */
    fun reorder(orderedIds: List<Long>) = write {
        if (!methods.reorder(orderedIds)) revision.value++
    }

    /** "Ripristina" on the row of an archived method. */
    fun restore(id: Long) = write {
        if (methods.restore(id) == ItemChange.NameTaken) message.value = PaymentMethodsMessage.RestoreTaken
    }

    /** The generic electronic method is fixed: it has no dialog. */
    fun open(method: PaymentMethod) {
        if (method.type == PaymentMethodType.ElectronicGeneric) return
        message.value = null
        dialogLogic.openExisting(method.id, method.name, method.archived, method.type.group)
    }

    /** Electronic is proposed: there is little to add to cash. */
    fun openNew() {
        message.value = null
        dialogLogic.openNew(group = PaymentGroup.Electronic)
    }

    fun onDialogNameChange(name: String) = dialogLogic.onNameChange(name)
    fun onDialogGroupChange(group: PaymentGroup) = dialogLogic.onGroupChange(group)
    fun confirmDialog() = dialogLogic.confirm()
    fun archiveFromDialog() = dialogLogic.archive()
    fun restoreFromDialog() = dialogLogic.restore()
    fun askDelete() = dialogLogic.askDelete()
    fun cancelDelete() = dialogLogic.cancelDelete()
    fun confirmDelete() = dialogLogic.confirmDelete()
    fun dismissDialog() = dialogLogic.dismiss()

    private fun write(action: suspend () -> Unit) {
        message.value = null
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message.value = PaymentMethodsMessage.Failed
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                PaymentMethodsViewModel(
                    methods = container.paymentMethodRepository,
                    expenses = container.expenseRepository,
                    recentlyDeleted = container.recentlyDeleted,
                    clock = container.clock,
                )
            }
        }
    }
}
