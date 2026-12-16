package it.pinnella.spicci.domain.calc

import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.domain.model.PaymentMethodType

/** F25: payment methods as every page shows them, each group in the order it was given. */
data class PaymentMethodGroups(
    val cash: List<PaymentMethod> = emptyList(),
    /** "Pagamento elettronico" without saying which. Null only until the methods are loaded. */
    val generic: PaymentMethod? = null,
    /** The electronic methods, the generic one left out. */
    val electronic: List<PaymentMethod> = emptyList(),
) {
    /** Cash, generic, electronic: the one order of New expense, of Payment methods and of the report filter. */
    val inOrder: List<PaymentMethod> get() = cash + listOfNotNull(generic) + electronic
}

fun paymentMethodGroups(methods: List<PaymentMethod>): PaymentMethodGroups = PaymentMethodGroups(
    cash = methods.filter { it.type.group == PaymentGroup.Cash },
    generic = methods.firstOrNull { it.type == PaymentMethodType.ElectronicGeneric },
    electronic = methods.filter { it.type == PaymentMethodType.Electronic },
)
