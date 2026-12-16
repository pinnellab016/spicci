package it.pinnella.spicci.domain.calc

import it.pinnella.spicci.domain.model.PaymentGroup
import it.pinnella.spicci.domain.model.PaymentMethod
import it.pinnella.spicci.domain.model.PaymentMethodType
import it.pinnella.spicci.domain.validation.normalizeName

/** What a payment method is, to pick its icon (decided after M5: different icons, no icon stored). */
enum class PaymentMethodKind { Cash, Transfer, Card, App, Other }

/** What separates the words of a name: "Fondo (cash)" has the word "cash". */
private val NotInAWord = Regex("[^\\p{L}\\p{N}]+")

/**
 * The kind of a payment method, from its name: a method has no icon of its own in the database, so the
 * icon follows the name. Case and outer spaces are ignored; a name that says nothing known is
 * [PaymentMethodKind.Other]. Renaming a method can change its icon, never its group (F25), which is stored:
 * the name decides the group only once, for data written before 1.2.0 ([upgradePaymentMethods]).
 */
fun paymentMethodKind(name: String): PaymentMethodKind {
    val text = normalizeName(name)
    val words = text.split(NotInAWord)
    fun has(vararg parts: String) = parts.any { text.contains(it) }
    return when {
        // "cash" only as a whole word: "Carta cashback" is a card.
        has("contant", "monet", "banconot", "spicci") || "cash" in words -> PaymentMethodKind.Cash
        has("bonific", "iban", "sepa") -> PaymentMethodKind.Transfer
        has(
            "carta", "card", "bancomat", "credito", "debito", "visa", "mastercard", "maestro", "amex",
            "american express", "postepay", "prepagata",
        ) -> PaymentMethodKind.Card
        has("satispay", "paypal") || "pay" in words -> PaymentMethodKind.App
        else -> PaymentMethodKind.Other
    }
}

/**
 * The kind of [method], for its icon (F25): the generic electronic one is always an app; a cash method whose name
 * says nothing known is still cash.
 */
fun paymentMethodKind(method: PaymentMethod): PaymentMethodKind {
    if (method.type == PaymentMethodType.ElectronicGeneric) return PaymentMethodKind.App
    val kind = paymentMethodKind(method.name)
    return if (kind == PaymentMethodKind.Other && method.type.group == PaymentGroup.Cash) PaymentMethodKind.Cash else kind
}

/**
 * The method New expense proposes (docs/SPEC.md, F18, changed after M6): always cash, the first active method (by
 * position) of the cash group (F25). Null when there is none: then no method is proposed.
 */
fun defaultPaymentMethodId(methods: List<PaymentMethod>): Long? =
    methods.filter { !it.archived }
        .sortedBy { it.position }
        .firstOrNull { it.type.group == PaymentGroup.Cash }
        ?.id
