package it.pinnella.spicci.domain.calc

import it.pinnella.spicci.domain.validation.normalizeName

/** What a payment method is, to pick its icon (decided after M5: different icons, no icon stored). */
enum class PaymentMethodKind { Cash, Transfer, Card, App, Other }

/**
 * The kind of a payment method, from its name: a method has no icon of its own in the database (schema
 * unchanged), so the icon follows the name. Case and outer spaces are ignored; a name that says
 * nothing known is [PaymentMethodKind.Other]. Renaming a method can change its icon, never its data.
 */
fun paymentMethodKind(name: String): PaymentMethodKind {
    val text = normalizeName(name)
    val words = text.split(' ', '-', '/', '.', ',').filter { it.isNotEmpty() }
    fun has(vararg parts: String) = parts.any { text.contains(it) }
    return when {
        has("contant", "cash", "monet", "banconot", "spicci") -> PaymentMethodKind.Cash
        has("bonific", "iban", "sepa") -> PaymentMethodKind.Transfer
        has(
            "carta", "card", "bancomat", "credito", "debito", "visa", "mastercard", "maestro", "amex",
            "american express", "postepay", "prepagata",
        ) -> PaymentMethodKind.Card
        has("satispay", "paypal") || "pay" in words -> PaymentMethodKind.App
        else -> PaymentMethodKind.Other
    }
}
