package it.pinnella.spicci.data.repo

import androidx.room3.withWriteTransaction
import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.data.db.PaymentMethodEntity
import it.pinnella.spicci.domain.model.Expense
import it.pinnella.spicci.domain.model.PaymentMethod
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
 * "Metodi di pagamento"): deleted only if never used, otherwise archived.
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
        list.map { PaymentMethod(id = it.id, name = it.name, position = it.position, archived = it.archived) }
    }

    /** A new method at the end of the active list. */
    suspend fun create(name: String): CreatePaymentMethodResult {
        require(name.isNotBlank()) { "Payment method name is blank" }
        return db.withWriteTransaction {
            if (!methods.isFree(name)) {
                CreatePaymentMethodResult.NameTaken
            } else {
                val id = dao.insert(PaymentMethodEntity(name = name.trim(), position = methods.nextPosition()))
                CreatePaymentMethodResult.Created(id)
            }
        }
    }

    suspend fun rename(id: Long, name: String): ItemChange = db.withWriteTransaction {
        dao.get(id)?.let { methods.rename(it.toRow(), name) } ?: ItemChange.NotFound
    }

    suspend fun archive(id: Long): ItemChange = db.withWriteTransaction {
        dao.get(id)?.let { methods.archive(it.toRow()) } ?: ItemChange.NotFound
    }

    suspend fun restore(id: Long): ItemChange = db.withWriteTransaction {
        dao.get(id)?.let { methods.restore(it.toRow()) } ?: ItemChange.NotFound
    }

    /** Only a method never used; [waitingForUndo] (the expense whose "Annulla" is offered) counts as a use. */
    suspend fun delete(id: Long, waitingForUndo: Expense?): ItemChange = db.withWriteTransaction {
        when {
            dao.get(id) == null -> ItemChange.NotFound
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
}

private fun PaymentMethodEntity.toRow() = ListRow(id = id, name = name, position = position, archived = archived)
