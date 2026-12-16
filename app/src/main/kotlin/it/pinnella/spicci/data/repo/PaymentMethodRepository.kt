package it.pinnella.spicci.data.repo

import androidx.room3.withWriteTransaction
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.db.PaymentMethodEntity
import it.pinnella.spicci.domain.model.Expense
import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.domain.model.PaymentMethodType
import it.pinnella.spicci.domain.validation.ListItem
import it.pinnella.spicci.domain.validation.canDeleteItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

sealed interface CreatePaymentMethodResult {
    data class Created(val id: Long) : CreatePaymentMethodResult

    /** Another active method already has this name (case and outer spaces ignored). */
    data object NameTaken : CreatePaymentMethodResult
}

/**
 * F18: the editable list of payment methods, with the same rules as the categories (docs/SPEC.md,
 * "Metodi di pagamento"): deleted only if never used, otherwise archived. F25: every method is in one of two
 * groups; the generic electronic one is fixed ([ItemChange.Fixed]) and only [reorder] may give it a new position.
 */
class PaymentMethodRepository(private val db: AppDatabase) {
    private val dao = db.paymentMethodDao()
    private val expenseDao = db.expenseDao()

    private val methods = ManagedList(
        activeInOrder = { dao.activeInOrder().map { it.toRow() } },
        setName = { id, name -> dao.setName(id, name) },
        setArchived = { id, archived, position -> dao.setArchived(id, archived, position) },
        setPosition = { id, position -> dao.setPosition(id, position) },
    )

    /** Every payment method, archived included, ordered by position. */
    fun observeAll(): Flow<List<PaymentMethod>> = dao.observeAll().map { list ->
        list.map {
            PaymentMethod(id = it.id, name = it.name, type = it.methodType(), position = it.position, archived = it.archived)
        }
    }

    /** A new method of [group] at the end of the active list. */
    suspend fun create(name: String, group: PaymentGroup): CreatePaymentMethodResult {
        require(name.isNotBlank()) { "Payment method name is blank" }
        return db.withWriteTransaction {
            if (!methods.isFree(name)) {
                CreatePaymentMethodResult.NameTaken
            } else {
                val id = dao.insert(
                    PaymentMethodEntity(
                        name = name.trim(),
                        type = PaymentMethodType.of(group).key,
                        position = methods.nextPosition(),
                    ),
                )
                CreatePaymentMethodResult.Created(id)
            }
        }
    }

    suspend fun rename(id: Long, name: String): ItemChange = change(id) { methods.rename(it.toRow(), name) }

    /** F25: moves a method to [group], at the end of the active list; its expenses move with it in the reports. */
    suspend fun setGroup(id: Long, group: PaymentGroup): ItemChange = change(id) { method ->
        if (method.methodType().group != group) {
            // An archived method keeps its position, which nothing reads.
            val position = if (method.archived) method.position else methods.nextPosition()
            dao.setType(id, PaymentMethodType.of(group).key, position)
            methods.renumber()
        }
        ItemChange.Done
    }

    suspend fun archive(id: Long): ItemChange = change(id) { methods.archive(it.toRow()) }

    suspend fun restore(id: Long): ItemChange = change(id) { methods.restore(it.toRow()) }

    /** Only a method never used; [waitingForUndo] (the expense whose "Annulla" is offered) counts as a use. */
    suspend fun delete(id: Long, waitingForUndo: Expense?): ItemChange = change(id) {
        when {
            !canDeleteItem(ListItem.PaymentMethod(id), expenseDao.countForPaymentMethod(id), waitingForUndo) ->
                ItemChange.HasExpenses
            else -> {
                dao.delete(id)
                methods.renumber()
                ItemChange.Done
            }
        }
    }

    /** [orderedIds] is the whole active list in its new order. False if the list changed meanwhile. */
    suspend fun reorder(orderedIds: List<Long>): Boolean = db.withWriteTransaction { methods.reorder(orderedIds) }

    /** Every change the user makes to one method goes through here: the generic one is refused. */
    private suspend fun change(id: Long, action: suspend (PaymentMethodEntity) -> ItemChange): ItemChange =
        db.withWriteTransaction {
            val method = dao.get(id)
            when {
                method == null -> ItemChange.NotFound
                method.methodType() == PaymentMethodType.ElectronicGeneric -> ItemChange.Fixed
                else -> action(method)
            }
        }
}

/** The stored text is always one the app wrote; anything else would be a bug and counts as electronic. */
private fun PaymentMethodEntity.methodType(): PaymentMethodType =
    PaymentMethodType.fromKey(type) ?: PaymentMethodType.Electronic

private fun PaymentMethodEntity.toRow() = ListRow(id = id, name = name, position = position, archived = archived)
