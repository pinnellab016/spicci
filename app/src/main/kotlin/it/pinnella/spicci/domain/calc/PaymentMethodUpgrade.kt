package it.pinnella.spicci.domain.calc

import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.domain.model.PaymentMethodType
import it.pinnella.spicci.domain.validation.normalizeName

/** A payment method as written up to 1.1.1, without its type. */
data class UntypedPaymentMethod(val id: Long, val name: String, val position: Int, val archived: Boolean)

/**
 * F25: gives a type to the payment methods written before 1.2.0. Used both by the database migration 1 -> 2
 * and by the import of version 1 backups, so the same data always becomes the same methods. It describes a
 * passage of the past: never change it after 1.2.0 is out.
 *
 * - Cash when the name says cash ([paymentMethodKind]), electronic otherwise, archived ones included.
 * - The generic electronic method is added; an active one already called [genericName] becomes it.
 * - [payPalName] is added unless a method, even archived, already mentions it.
 * - Every old method keeps its id, so no expense changes. New ones take the first free ids.
 * - Active positions are numbered 0…n-1 again: cash, generic, electronic, each in the old order.
 */
fun upgradePaymentMethods(old: List<UntypedPaymentMethod>, genericName: String, payPalName: String): List<PaymentMethod> {
    val generic = old.firstOrNull { !it.archived && normalizeName(it.name) == normalizeName(genericName) }
    val typed = old.map { method ->
        val type = when {
            method === generic -> PaymentMethodType.ElectronicGeneric
            paymentMethodKind(method.name) == PaymentMethodKind.Cash -> PaymentMethodType.Cash
            else -> PaymentMethodType.Electronic
        }
        val name = if (method === generic) genericName else method.name
        PaymentMethod(method.id, name, type, method.position, method.archived)
    }.toMutableList()

    fun add(name: String, type: PaymentMethodType) {
        val used = typed.map { it.id }.toSet()
        val id = generateSequence(1L) { it + 1 }.first { it !in used }
        typed += PaymentMethod(id, name, type, position = Int.MAX_VALUE, archived = false)
    }
    if (generic == null) add(genericName, PaymentMethodType.ElectronicGeneric)
    if (old.none { normalizeName(it.name).contains(normalizeName(payPalName)) }) add(payPalName, PaymentMethodType.Electronic)

    val (archived, active) = typed.partition { it.archived }
    // sortedWith is stable: equal positions (old data) keep the order they came in.
    return active.sortedWith(compareBy({ groupOrder(it.type) }, { it.position }))
        .mapIndexed { position, method -> method.copy(position = position) } + archived
}

private fun groupOrder(type: PaymentMethodType): Int = when (type) {
    PaymentMethodType.Cash -> 0
    PaymentMethodType.ElectronicGeneric -> 1
    PaymentMethodType.Electronic -> 2
}
