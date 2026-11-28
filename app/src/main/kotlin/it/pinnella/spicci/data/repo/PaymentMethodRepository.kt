package it.pinnella.spicci.data.repo

import it.pinnella.spicci.data.db.AppDatabase
import it.pinnella.spicci.domain.model.PaymentMethod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PaymentMethodRepository(db: AppDatabase) {
    private val dao = db.paymentMethodDao()

    /** Every payment method, archived included, ordered by position. */
    fun observeAll(): Flow<List<PaymentMethod>> = dao.observeAll().map { list ->
        list.map { PaymentMethod(id = it.id, name = it.name, position = it.position, archived = it.archived) }
    }
}
