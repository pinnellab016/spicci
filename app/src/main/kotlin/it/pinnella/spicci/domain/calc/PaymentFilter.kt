package it.pinnella.spicci.domain.calc

import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.model.PaymentMethod

/** F26: which expenses a report counts, by payment method. */
sealed interface PaymentFilter {
    /** Every expense, the ones without a method included. */
    data object All : PaymentFilter

    data class Group(val group: PaymentGroup) : PaymentFilter

    data class Method(val id: Long) : PaymentFilter
}

/**
 * The ids of the methods [filter] lets through, archived ones included (like rule 9, archiving never changes a
 * total). Null means no filter at all, which also lets through the expenses without a method: they belong to no group.
 */
fun methodIdsFor(filter: PaymentFilter, methods: List<PaymentMethod>): Set<Long>? = when (filter) {
    PaymentFilter.All -> null
    is PaymentFilter.Group -> methods.filter { it.type.group == filter.group }.map { it.id }.toSet()
    is PaymentFilter.Method -> setOf(filter.id)
}
