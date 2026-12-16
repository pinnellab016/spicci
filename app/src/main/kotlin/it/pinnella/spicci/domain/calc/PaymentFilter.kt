package it.pinnella.spicci.domain.calc

import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.domain.model.PaymentMethodType

/** F26: which expenses a report counts, by payment method. */
sealed interface PaymentFilter {
    /** Every expense, the ones without a method included. */
    data object All : PaymentFilter

    data class Group(val group: PaymentGroup) : PaymentFilter

    data class Method(val id: Long) : PaymentFilter

    companion object {
        private const val METHOD_PREFIX = "method:"

        /** The text of a filter, for the saved state and the navigation key; null for [All]. */
        fun toKey(filter: PaymentFilter): String? = when (filter) {
            All -> null
            is Group -> filter.group.name
            is Method -> METHOD_PREFIX + filter.id
        }

        /** [All] for a text [toKey] never wrote. */
        fun fromKey(key: String?): PaymentFilter {
            if (key == null) return All
            PaymentGroup.entries.firstOrNull { it.name == key }?.let { return Group(it) }
            return key.removePrefix(METHOD_PREFIX).takeIf { it != key }?.toLongOrNull()?.let(::Method) ?: All
        }
    }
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

/** The group [filter] is about: its own, or the one of its method. Null for no filter, and for a method that is gone. */
fun filterGroup(filter: PaymentFilter, methods: List<PaymentMethod>): PaymentGroup? = when (filter) {
    PaymentFilter.All -> null
    is PaymentFilter.Group -> filter.group
    is PaymentFilter.Method -> methods.firstOrNull { it.id == filter.id }?.type?.group
}

/**
 * The methods that narrow [group] to one, in the order of the filter: active, archived (their expenses are in the
 * total of the group), the generic one last. Empty when the group has a single method: there is nothing to narrow.
 */
fun filterChoices(group: PaymentGroup, methods: List<PaymentMethod>): List<PaymentMethod> =
    methods.filter { it.type.group == group }
        .sortedWith(compareBy({ it.type == PaymentMethodType.ElectronicGeneric }, { it.archived }, { it.position }))
        .takeIf { it.size > 1 }
        .orEmpty()
